import os, json, sqlite3, time, re, asyncio
from typing import Optional
from fastapi import FastAPI, HTTPException, BackgroundTasks
from pydantic import BaseModel, Field
import httpx
from modules import MODULES
from specialists import SPECIALISTS
from knowledge_specialists import KNOWLEDGE_SPECIALISTS
from registry_100k import list_profiles as list_100k_profiles, profile_count as count_100k_profiles
from knowledge import parse_search_results, research_query, openalex_record_to_knowledge

from core_agents import (CORE_SYSTEM_AGENTS, plan_task as core_plan_task,
    route_task as core_route_task, verify_output as core_verify_output,
    security_check as core_security_check, estimate_budget as core_estimate_budget,
    recovery_guidance as core_recovery_guidance, module_spec as core_module_spec)

DB = os.getenv("OMNIA_DB", "omnia_memory.sqlite3")
AI_BASE_URL = os.getenv("AI_BASE_URL", "https://api.openai.com/v1")
AI_API_KEY = os.getenv("AI_API_KEY", "")
AI_MODEL = os.getenv("AI_MODEL", "gpt-4.1")
APP_VERSION = "0.10.0"
SPECIALIST_WORKER_CONCURRENCY = max(1, min(10, int(os.getenv("SPECIALIST_WORKER_CONCURRENCY", "3"))))

app = FastAPI(title="OMNIA Unlimited Agent Core", version=APP_VERSION)

# One bounded in-process queue consumer. On restart, interrupted jobs are returned
# to the queue; SQLite persistence still depends on the host's storage lifecycle.
_worker_task = None

@app.on_event("startup")
async def start_specialist_queue_worker():
    global _worker_task
    c = db()
    try:
        c.execute("UPDATE jobs SET status='queued', updated=? WHERE status='running' AND title LIKE 'specialist-batch:%'",
                  (time.time(),))
        c.commit()
    finally:
        c.close()
    _worker_task = asyncio.create_task(_specialist_queue_worker())

@app.on_event("shutdown")
async def stop_specialist_queue_worker():
    global _worker_task
    if _worker_task:
        _worker_task.cancel()
        try:
            await _worker_task
        except asyncio.CancelledError:
            pass
        _worker_task = None

async def _specialist_queue_worker():
    """Drain bounded job slices; the shared provider semaphore serializes upstream calls."""
    while True:
        try:
            claimed = []
            c = db()
            try:
                rows = c.execute(
                    "SELECT id,plan FROM jobs WHERE title LIKE 'specialist-batch:%' AND status='queued' AND plan LIKE '%\"activated\":true%' AND updated<=? ORDER BY id LIMIT ?",
                    (time.time() - 15, SPECIALIST_WORKER_CONCURRENCY)
                ).fetchall()
                if rows:
                    ids = [row["id"] for row in rows]
                    placeholders = ",".join("?" for _ in ids)
                    c.execute("UPDATE jobs SET status='running', updated=? WHERE id IN ("+placeholders+") AND status='queued'",
                              [time.time(), *ids])
                    c.commit()
                    claimed = c.execute(
                        "SELECT id,plan FROM jobs WHERE id IN ("+placeholders+") AND status='running'",
                        ids
                    ).fetchall()
            finally:
                c.close()
            if claimed:
                await _run_specialist_batch_jobs("auto", [dict(row) for row in claimed])
            else:
                await asyncio.sleep(3)
        except asyncio.CancelledError:
            raise
        except Exception as exc:
            # A transient database/provider orchestration error must not permanently kill
            # the in-process consumer. Leave queued work for the next polling cycle.
            print("OMNIA specialist queue worker recovered from error: " + str(exc)[:300])
            await asyncio.sleep(5)

@app.get("/health")
def health():
    # This reports provider configuration, not a live upstream connectivity check.
    configured = bool(provider_configs())
    return {"status":"ok","service":"omnia-core","version":APP_VERSION,
            "ai_connected":configured,"ai_configured":configured}

@app.get("/specialists/catalog/health")
def specialist_catalog_health():
    ids = [str(p.get("id","")) for p in SPECIALISTS]
    duplicates = sorted({sid for sid in ids if ids.count(sid) > 1})
    missing = sum(1 for sid in ids if not sid)
    return {"status":"ok" if len(ids) == len(SPECIALISTS) and not duplicates and not missing else "check_required",
            "specialist_profiles":len(ids),"unique_ids":len(set(ids)),"expected_profiles":len(SPECIALISTS),
            "duplicate_ids":duplicates[:30],"missing_ids":missing,
            "execution_model":"shared configured provider adapter; specialist profiles are not separate model processes"}


DATABASE_URL = os.getenv("DATABASE_URL", "").strip()
DB_BACKEND = "postgresql" if DATABASE_URL.startswith(("postgres://", "postgresql://")) else "sqlite"

class PostgresCursor:
    def __init__(self, cursor):
        self._cursor = cursor
        self.lastrowid = None

    def execute(self, sql, params=None):
        import re
        sql = sql.replace("INSERT OR REPLACE INTO enabled_modules",
            "INSERT INTO enabled_modules")
        if sql.lstrip().upper().startswith("INSERT INTO ENABLED_MODULES"):
            sql = sql.rstrip().rstrip(";") + " ON CONFLICT(module_id) DO UPDATE SET enabled=EXCLUDED.enabled"
        match = re.match(r"\s*INSERT INTO (memory|jobs|agent_memory|ecosystem_runs)\s*\(", sql, re.I)
        if match and "RETURNING" not in sql.upper():
            sql = sql.rstrip().rstrip(";") + " RETURNING id"
        sql = sql.replace("%", "%%").replace("?", "%s")
        self._cursor.execute(sql, params or ())
        if match and "RETURNING" in sql.upper():
            row = self._cursor.fetchone()
            self.lastrowid = row["id"] if row else None
        return self

    def executemany(self, sql, rows):
        self._cursor.executemany(sql.replace("%", "%%").replace("?", "%s"), rows)
        return self

    def fetchone(self):
        return self._cursor.fetchone()

    def __iter__(self):
        return self

    def __next__(self):
        row = self.fetchone()
        if row is None:
            raise StopIteration
        return row

    def fetchall(self):
        return self._cursor.fetchall()

    @property
    def rowcount(self):
        return self._cursor.rowcount

class PostgresConnection:
    def __init__(self, url):
        import psycopg2
        from psycopg2.extras import RealDictCursor
        self._connection = psycopg2.connect(url, cursor_factory=RealDictCursor)
    def execute(self, sql, params=None):
        return PostgresCursor(self._connection.cursor()).execute(sql, params)
    def executemany(self, sql, rows):
        return PostgresCursor(self._connection.cursor()).executemany(sql, rows)
    def executescript(self, script):
        import re
        script = re.sub(r"INTEGER\s+PRIMARY\s+KEY", "BIGSERIAL PRIMARY KEY", script, flags=re.I)
        script = re.sub(r"\bREAL\b", "DOUBLE PRECISION", script, flags=re.I)
        cursor = self._connection.cursor()
        for statement in script.split(";"):
            if statement.strip():
                cursor.execute(statement)
        cursor.close()
    def commit(self):
        self._connection.commit()
    def close(self):
        self._connection.close()

def db():
    if DB_BACKEND == "postgresql":
        c = PostgresConnection(DATABASE_URL)
    else:
        c = sqlite3.connect(DB)
        c.row_factory = sqlite3.Row
    c.executescript("""
    CREATE TABLE IF NOT EXISTS memory(id INTEGER PRIMARY KEY, created REAL, kind TEXT, content TEXT);
    CREATE TABLE IF NOT EXISTS jobs(id INTEGER PRIMARY KEY, created REAL, updated REAL,
      title TEXT, status TEXT, plan TEXT, result TEXT);
    CREATE TABLE IF NOT EXISTS events(id INTEGER PRIMARY KEY, job_id INTEGER, created REAL, event TEXT);
    CREATE TABLE IF NOT EXISTS enabled_modules(module_id TEXT PRIMARY KEY, enabled REAL NOT NULL);
    CREATE TABLE IF NOT EXISTS custom_modules(id TEXT PRIMARY KEY, name TEXT NOT NULL, category TEXT NOT NULL, description TEXT NOT NULL, agent TEXT NOT NULL, created REAL NOT NULL);
    CREATE TABLE IF NOT EXISTS specialist_knowledge(id INTEGER PRIMARY KEY, agent_id TEXT NOT NULL, title TEXT NOT NULL, url TEXT NOT NULL, snippet TEXT NOT NULL, source TEXT NOT NULL, created REAL NOT NULL, UNIQUE(agent_id,url));
    CREATE TABLE IF NOT EXISTS ecosystem_runs(id INTEGER PRIMARY KEY, created REAL NOT NULL, task TEXT NOT NULL, specialists TEXT NOT NULL, result TEXT NOT NULL);
    CREATE TABLE IF NOT EXISTS agent_memory(id INTEGER PRIMARY KEY, agent_id TEXT NOT NULL, created REAL NOT NULL, content TEXT NOT NULL);
    CREATE INDEX IF NOT EXISTS idx_agent_memory ON agent_memory(agent_id, created DESC);
    """)
    return c

AGENTS = {
 "general":"General personal assistant. Be practical, accurate and concise.",
 "voice":"Spoken interaction, speech workflows and accessibility.",
 "memory":"Organize user-provided information into useful, privacy-conscious notes.",
 "research":"Research, compare sources and distinguish evidence from uncertainty.",
 "phone":"Explain Android actions and use only capabilities actually connected to this app.",
 "planner":"Break goals into ordered, realistic steps, milestones and checks.",
 "coding":"Senior software engineer: architecture, implementation, tests and debugging.",
 "business":"Analyze business models, customers, competitors, costs and risks.",
 "finance":"Financial education, scenario analysis and risk; never promise returns.",
 "documents":"Analyze provided documents; ask for missing source files.",
 "calendar":"Plan schedules; do not claim to create events without integration.",
 "translator":"Translate naturally and preserve meaning, tone and formatting.",
 "creative":"Create original writing, concepts, outlines and creative content.",
 "communications":"Draft messages and emails; never send without integration and approval.",
 "smarthome":"Plan smart-home workflows; do not claim device control without integration.",
 "orchestrator":"Coordinate specialist perspectives and synthesize verified results.",
 "cyber":"Defensive cybersecurity, authorized audits, incident response and safe lab testing only.",
 "data":"Data analysis, cleaning, statistics and visualization design.",
 "science":"Mathematics and science explanations with explicit assumptions.",
 "education":"Teach step by step and adapt explanations to learner level.",
 "health":"General health information, not diagnosis; encourage professional care when needed.",
 "legal":"General legal information and document explanation, not legal representation.",
 "travel":"Travel research and itinerary planning; verify current details when available.",
 "devices":"Connected-device planning; require explicit permission for device actions.",
 "engineering":"Engineering calculations and simulations with stated assumptions.",
 "strategist":"Compare strategies, scenarios, trade-offs and possible outcomes."
}

class Chat(BaseModel):
    message: str = Field(min_length=1, max_length=12000)
    remember: bool = False
    agent: str = "general"
    module_ids: list[str] = Field(default_factory=list, max_length=12)

class ExecuteRequest(BaseModel):
    task: str = Field(min_length=5, max_length=12000)
    max_specialists: int = Field(default=6, ge=2, le=12)

class AgentRunRequest(BaseModel):
    task: str = Field(min_length=5, max_length=12000)
    remember: bool = True


class OrchestrateRequest(BaseModel):
    task: str = Field(min_length=5, max_length=12000)
    specialist_ids: list[str] = Field(min_length=2, max_length=12)

class MultiModelRequest(BaseModel):
    prompt: str = Field(min_length=3, max_length=12000)
    provider_names: list[str] = Field(default_factory=list, max_length=4)

class OpenKnowledgeRequest(BaseModel):
    query: str = Field(min_length=2, max_length=300)
    limit: int = Field(default=8, ge=1, le=10)

class KnowledgeResearch(BaseModel):
    query: str = Field(default="", max_length=500)
    limit: int = Field(default=8, ge=1, le=10)

class KnowledgeBatchResearch(BaseModel):
    query: str = Field(min_length=2, max_length=500)
    specialist_ids: list[str] = Field(default_factory=list, max_length=40)
    limit: int = Field(default=5, ge=1, le=10)

class Note(BaseModel):
    content: str = Field(min_length=1, max_length=12000)
    kind: str = "note"

class Goal(BaseModel):
    title: str = Field(min_length=1, max_length=1000)

class JobStatus(BaseModel):
    status: str
    result: str = ""

class ModuleToggle(BaseModel):
    enabled: bool = True

class ModuleCreate(BaseModel):
    id: str = Field(min_length=3, max_length=40, pattern=r"^[a-z][a-z0-9_]*$")
    name: str = Field(min_length=2, max_length=80)
    category: str = Field(min_length=2, max_length=40)
    description: str = Field(min_length=10, max_length=500)
    agent: str = "general"

SYSTEM = """You are OMNIA, a capable personal AI assistant. Reply in Uzbek unless asked otherwise.
Be accurate, useful, transparent and practical. For complex goals, create ordered actionable plans.
Never claim an external action was completed unless a connected tool confirms it.
Require explicit confirmation before purchases, payments, sending messages, deleting data,
trading, or changing device/account settings. Never request passwords or secret codes.
Cybersecurity work must be defensive or explicitly authorized and scoped to systems the user owns
or has permission to test. Do not provide instructions for credential theft, stealth, persistence,
malware deployment or unauthorized access. If browsing, live data, or a tool is unavailable,
state that clearly. Do not claim to self-train or change your own model weights."""

def provider_configs():
    """Read provider definitions; API secrets stay in server environment variables."""
    configs = []
    if AI_API_KEY:
        configs.append({"name":"primary","base_url":AI_BASE_URL,"model":AI_MODEL,"api_key":AI_API_KEY})
    try:
        extras = json.loads(os.getenv("OMNIA_PROVIDERS", "[]"))
        if not isinstance(extras, list):
            raise ValueError("OMNIA_PROVIDERS must be a JSON array")
        for item in extras[:4]:
            if not isinstance(item, dict):
                continue
            key = os.getenv(str(item.get("api_key_env", "")), "")
            if item.get("name") and item.get("base_url") and item.get("model") and key:
                configs.append({"name":str(item["name"])[:60],"base_url":str(item["base_url"]),
                    "model":str(item["model"]),"api_key":key})
    except (ValueError, TypeError, json.JSONDecodeError):
        pass
    unique = {}
    for item in configs:
        unique[item["name"]] = item
    return list(unique.values())

# Serialize upstream model calls and honor provider cooldowns after 429 responses.
# This deliberately favors reliability over burst throughput on free/shared API quotas.
_PROVIDER_CALL_SEMAPHORE = asyncio.Semaphore(1)
_PROVIDER_COOLDOWN_UNTIL = {}
_PROVIDER_MAX_RETRIES = 2

async def call_provider(messages, provider):
    # Default language policy: reply in the user's language; Uzbek requests receive clear, natural Uzbek in Latin script.
    language_policy = {"role":"system","content":"""LANGUAGE POLICY — MUST FOLLOW. Detect the language of the latest user request and write the entire answer in that language.\n\nFor Uzbek requests: write in fluent, natural, grammatically correct Uzbek in Latin script (o‘, g‘, sh, ch; use apostrophes consistently). Use Uzbek sentence structure, natural word order, correct case endings and verb forms. Do not mix in Russian, Turkish or English sentences or filler words. Translate ordinary words into Uzbek instead of leaving them in another language. Keep a foreign technical term only when it is genuinely standard or clearer; immediately explain it in Uzbek on first use. Preserve names, code, commands, URLs, model names and exact technical identifiers unchanged. Avoid literal word-for-word translation, awkward calques, repetitive phrases and bureaucratic wording. Prefer short, clear, conversational Uzbek. Before sending, silently review the complete answer: correct grammar, replace unnecessary foreign words, check that every sentence reads naturally in Uzbek, and keep the meaning and technical accuracy intact. Do not mention this language check. If the user explicitly requests another language, follow that request instead."""}
    messages = [language_policy] + list(messages)
    provider_key = provider["name"]
    async with _PROVIDER_CALL_SEMAPHORE:
        for attempt in range(_PROVIDER_MAX_RETRIES + 1):
            cooldown = _PROVIDER_COOLDOWN_UNTIL.get(provider_key, 0) - time.time()
            if cooldown > 0:
                await asyncio.sleep(cooldown)
            async with httpx.AsyncClient(timeout=75) as client:
                r = await client.post(provider["base_url"].rstrip("/") + "/chat/completions",
                  headers={"Authorization": f"Bearer {provider['api_key']}"},
                  json={"model": provider["model"], "messages": messages, "temperature": 0.25})
            if r.status_code == 429:
                try:
                    retry_after = float(r.headers.get("retry-after", ""))
                except (TypeError, ValueError):
                    retry_after = min(5 * (2 ** attempt), 30)
                retry_after = max(1, min(retry_after, 60))
                _PROVIDER_COOLDOWN_UNTIL[provider_key] = time.time() + retry_after
                if attempt < _PROVIDER_MAX_RETRIES:
                    await asyncio.sleep(retry_after)
                    continue
            elif r.status_code in (500, 502, 503, 504) and attempt < _PROVIDER_MAX_RETRIES:
                await asyncio.sleep(min(2 ** (attempt + 1), 8))
                continue
            if r.status_code >= 400:
                # Surface safe upstream diagnostics without exposing provider credentials.
                detail = ""
                try:
                    payload = r.json()
                    error = payload.get("error", {}) if isinstance(payload, dict) else {}
                    if isinstance(error, dict):
                        detail = str(error.get("message") or error.get("code") or error.get("type") or "")
                except (ValueError, TypeError):
                    pass
                request_id = r.headers.get("x-request-id") or r.headers.get("request-id")
                suffix = ("; " + detail[:240]) if detail else ""
                if request_id:
                    suffix += "; request_id=" + request_id[:100]
                if r.status_code == 429:
                    suffix += "; retry_after=" + str(retry_after)
                raise RuntimeError("provider returned HTTP " + str(r.status_code) + suffix)
            _PROVIDER_COOLDOWN_UNTIL.pop(provider_key, None)
            try:
                payload = r.json()
                return payload["choices"][0]["message"]["content"]
            except (ValueError, KeyError, IndexError, TypeError) as exc:
                raise RuntimeError("provider returned an invalid chat-completion response") from exc

async def model(messages):
    """Use configured providers in order; surface quota exhaustion as temporary unavailability."""
    providers = provider_configs()
    if not providers:
        raise HTTPException(503, "AI_API_KEY serverda sozlanmagan")
    failures = []
    rate_limited = False
    for provider in providers:
        try:
            return await call_provider(messages, provider)
        except Exception as exc:
            message = str(exc)
            rate_limited = rate_limited or "HTTP 429" in message
            failures.append(provider["name"] + ": " + message[:320])
    status_code = 503 if rate_limited else 502
    raise HTTPException(status_code, "AI provider temporarily unavailable: " + "; ".join(failures)[:500])




@app.get("/core/agents")
def core_agents_status():
    """List operational system-agent components and their honest execution boundaries."""
    return {"agents":CORE_SYSTEM_AGENTS,"count":len(CORE_SYSTEM_AGENTS),
            "note":"These are software components around configured model providers, not separate trained models."}

@app.post("/core/plan")
def core_plan(payload: dict):
    task=str(payload.get("task","")).strip()
    if len(task)<5 or len(task)>12000: raise HTTPException(400,"task must contain 5..12000 characters")
    return core_plan_task(task)

@app.post("/core/route")
def core_route(payload: dict):
    task=str(payload.get("task","")).strip()
    if len(task)<5 or len(task)>12000: raise HTTPException(400,"task must contain 5..12000 characters")
    limit=max(1,min(int(payload.get("limit",6)),12))
    return core_route_task(task,AGENTS,SPECIALISTS,limit)

@app.post("/core/verify")
def core_verify(payload: dict):
    output=str(payload.get("output",""))
    if len(output)>30000: raise HTTPException(400,"output is too large")
    return core_verify_output(output,bool(payload.get("require_sources",False)))

@app.post("/core/guardian/check")
def core_guardian(payload: dict):
    task=str(payload.get("task","")).strip()
    if not task or len(task)>12000: raise HTTPException(400,"task is required")
    return core_security_check(task)

@app.post("/core/recovery")
def core_recovery(payload: dict):
    operation=str(payload.get("operation","unknown"))
    attempt=int(payload.get("attempt",1))
    return core_recovery_guidance(operation,attempt,bool(payload.get("side_effecting",False)))

@app.post("/core/cost/estimate")
def core_cost(payload: dict):
    prompt=str(payload.get("prompt",""))
    if len(prompt)>12000: raise HTTPException(400,"prompt is too large")
    return core_estimate_budget(prompt,int(payload.get("requested_calls",1)))

@app.post("/core/self-builder/spec")
def core_self_builder(payload: dict):
    name=str(payload.get("name","")).strip()
    description=str(payload.get("description","")).strip()
    if len(name)<3 or len(description)<10: raise HTTPException(400,"name and a 10+ character description are required")
    try:
        return core_module_spec(name,description,str(payload.get("category","Custom")))
    except ValueError as exc:
        raise HTTPException(400,str(exc))

@app.get("/core/monitor")
def core_monitor():
    c=db()
    try:
        memory_count=c.execute("SELECT COUNT(*) n FROM memory").fetchone()["n"]
        jobs_count=c.execute("SELECT COUNT(*) n FROM jobs").fetchone()["n"]
        enabled=c.execute("SELECT COUNT(*) n FROM enabled_modules").fetchone()["n"]
    finally:
        c.close()
    providers=provider_configs()
    return {"agent":"monitoring_agent","status":"ready" if providers else "awaiting_provider_configuration",
        "ai_provider_configured":bool(providers),"provider_count":len(providers),
        "specialist_profiles":len(SPECIALISTS),"core_system_agents":len(CORE_SYSTEM_AGENTS),
        "modules_available":len(MODULES),"modules_enabled":enabled,
        "memory_records":memory_count,"jobs_recorded":jobs_count,"max_parallel_specialist_calls":4,"max_selectable_specialists":12,
        "limitations":["No live external-device control unless a connector is configured",
                       "No autonomous arbitrary code execution","Database backend: "+DB_BACKEND]}

@app.get("/core/memory/status")
def core_memory_status():
    c=db()
    try:
        row=c.execute("SELECT COUNT(*) n, MAX(created) last_created FROM memory").fetchone()
        return {"agent":"memory_manager","backend":DB_BACKEND,"records":row["n"],
                "last_saved_at":row["last_created"],"actions":["search","save","delete"],
                "privacy":"Use the existing /memory endpoints; saving is explicit."}
    finally:
        c.close()

@app.get("/models")
def list_models():
    """Expose configured model names only; never expose credentials."""
    providers = provider_configs()
    return {"configured":len(providers),
        "providers":[{"name":p["name"],"model":p["model"],"base_url":p["base_url"]} for p in providers],
        "secrets_exposed":False,
        "configuration":"Set AI_API_KEY/AI_BASE_URL/AI_MODEL for primary and OMNIA_PROVIDERS JSON for additional providers."}

@app.post("/multi-model")
async def multi_model_consult(request: MultiModelRequest):
    """Consult multiple configured OpenAI-compatible model APIs in parallel."""
    available = provider_configs()
    if not available:
        raise HTTPException(503, "No AI providers configured")
    requested = list(dict.fromkeys(request.provider_names))
    known_names = {p["name"] for p in available}
    unknown = [name for name in requested if name not in known_names]
    if unknown:
        raise HTTPException(400, "Unknown provider names: " + ", ".join(unknown))
    selected = [p for p in available if not requested or p["name"] in requested]
    if len(selected) < 2:
        raise HTTPException(400, "At least two configured providers are required")
    async def consult(provider):
        try:
            answer = await call_provider([
                {"role":"system","content":SYSTEM+"\\nAnswer independently. Mark uncertainty and do not invent sources."},
                {"role":"user","content":request.prompt}], provider)
            return {"provider":provider["name"],"model":provider["model"],"status":"ok","answer":answer}
        except Exception as exc:
            return {"provider":provider["name"],"model":provider["model"],"status":"error","error":str(exc)[:180]}
    results = await asyncio.gather(*(consult(p) for p in selected))
    return {"results":results,"successful":sum(r["status"]=="ok" for r in results),
        "notice":"Model outputs are independent AI-generated opinions, not verified facts. Cross-check claims against cited primary sources before relying on them."}

@app.get("/ecosystem")
def ecosystem():
    c = db()
    enabled = c.execute("SELECT COUNT(*) n FROM enabled_modules").fetchone()["n"]
    knowledge_agents = c.execute("SELECT COUNT(DISTINCT agent_id) n FROM specialist_knowledge").fetchone()["n"]
    knowledge_items = c.execute("SELECT COUNT(*) n FROM specialist_knowledge").fetchone()["n"]
    return {
        "name": "OMNIA ULTRA", "version": APP_VERSION, "status": "operational" if provider_configs() else "awaiting_ai_configuration",
        "core_agents": len(AGENTS), "specialists": len(SPECIALISTS), "modules_available": len(MODULES),
        "modules_enabled": enabled, "specialists_with_knowledge": knowledge_agents,
        "knowledge_sources_saved": knowledge_items, "memory": "SQLite", "orchestration": "multi-specialist model workflow",
        "integrations": {"ai_provider": bool(provider_configs()), "configured_ai_models": len(provider_configs()), "multi_model_consultation": len(provider_configs()) >= 2, "web_research": True, "android_client": True},
        "safety": ["approval required for external/high-impact actions", "cybersecurity limited to authorized defensive work"],
    }

@app.post("/orchestrate")
async def orchestrate(x: OrchestrateRequest):
    unique_ids = list(dict.fromkeys(x.specialist_ids))
    if len(unique_ids) < 2:
        raise HTTPException(400, "Choose at least two different specialists")
    profiles = {a["id"]: a for a in SPECIALISTS}
    unknown = [sid for sid in unique_ids if sid not in profiles]
    if unknown:
        raise HTTPException(404, "Unknown specialist IDs: " + ", ".join(unknown))
    async def consult(sid):
        profile = profiles[sid]
        c = db()
        try:
            rows = c.execute("SELECT title,url,snippet FROM specialist_knowledge WHERE agent_id=? ORDER BY created DESC LIMIT 5", (sid,)).fetchall()
            source_context = "\n".join(f"- {r['title']}: {r['snippet']} ({r['url']})" for r in rows)
        finally:
            c.close()
        answer = await model([
            {"role":"system","content":SYSTEM+"\nYou are acting as "+profile["name"]+". Domain: "+profile["domain"]+". Role: "+profile["role"]+". Give an independent, practical analysis. State assumptions, risks and evidence gaps. Do not claim actions were executed.\nSaved source leads:\n"+source_context},
            {"role":"user","content":x.task}
        ])
        return sid, answer
    try:
        # Bound parallel calls to protect the API and database under concurrent user load.
        semaphore = asyncio.Semaphore(1)
        async def bounded_consult(sid):
            async with semaphore:
                try:
                    return await consult(sid)
                except Exception as exc:
                    return sid, None, str(exc)[:180]
        outcomes = await asyncio.gather(*(bounded_consult(sid) for sid in unique_ids))
        reports = []
        failures = []
        for outcome in outcomes:
            if len(outcome) == 3:
                sid, _, error = outcome
                failures.append({"specialist_id":sid,"error":error})
            else:
                sid, answer = outcome
                reports.append({"specialist_id":sid,"specialist":profiles[sid]["name"],"analysis":answer})
        if len(reports) < 2:
            raise HTTPException(502, "Fewer than two specialists completed successfully")
        synthesis = await model([
            {"role":"system","content":SYSTEM+"\nYou are the OMNIA orchestration lead. Synthesize specialist reports: identify consensus, disagreements, actionable next steps, risks and what requires user approval. Clearly separate verified facts from assumptions. Mention any specialists that failed."},
            {"role":"user","content":"TASK:\n"+x.task+"\n\nSPECIALIST REPORTS:\n"+json.dumps(reports,ensure_ascii=False)+"\n\nSPECIALIST FAILURES:\n"+json.dumps(failures,ensure_ascii=False)}
        ])
    except HTTPException:
        raise
    except Exception as exc:
        raise HTTPException(502, "Orchestration failed: "+str(exc)[:250])
    c = db(); now = time.time()
    cur = c.execute("INSERT INTO ecosystem_runs(created,task,specialists,result) VALUES(?,?,?,?)",
        (now,x.task,json.dumps(unique_ids),synthesis))
    c.commit()
    return {"run_id":cur.lastrowid,"specialists":reports,"synthesis":synthesis,"execution":"analysis_only"}

@app.get("/ecosystem/runs")
def ecosystem_runs(limit:int=30):
    c=db(); limit=max(1,min(limit,100))
    rows=c.execute("SELECT id,created,task,specialists,result FROM ecosystem_runs ORDER BY id DESC LIMIT ?",(limit,)).fetchall()
    return [dict(r) for r in rows]

@app.get("/health")
def health():
    c=db()
    enabled=c.execute("SELECT COUNT(*) n FROM enabled_modules").fetchone()["n"]
    return {"ok":True,"service":"OMNIA Unlimited Agent Core","version":APP_VERSION,
            "ai_connected":bool(provider_configs()),"model":provider_configs()[0]["model"] if provider_configs() else None,
            "module_catalog_size":len(MODULES),"specialist_directory_size":len(SPECIALISTS),"enabled_modules":enabled}

@app.get("/diagnostics")
def diagnostics():
    c=db()
    return {"status":"ready" if provider_configs() else "needs_configuration",
      "api_key_configured":bool(provider_configs()),"provider_base_url":AI_BASE_URL,
      "model":AI_MODEL,"database":DB_BACKEND,"database_readable":True,
      "agents":len(AGENTS),"specialists":len(SPECIALISTS),"available_modules":len(MODULES),
      "enabled_modules":c.execute("SELECT COUNT(*) n FROM enabled_modules").fetchone()["n"],
      "limitations":["No autonomous arbitrary code execution","External integrations require setup and user approval",
                     "Model training is not performed by this service"]}

@app.get("/capabilities")
def capabilities():
    return {"name":"OMNIA UNLIMITED","version":APP_VERSION,
      "principles":["extensible modules","specialist agents","local-first memory API",
       "model-provider adapter","approval-gated actions","diagnostics and auditability"],
      "agents":[{"id":k,"description":v} for k,v in AGENTS.items()],
      "module_count":len(MODULES),"specialist_count":len(SPECIALISTS),"modules":MODULES}

@app.get("/agents")
def agents(q: Optional[str]=None, category: Optional[str]=None, offset: int=0, limit: int=100):
    """Paginated directory of all specialist profiles plus core agents."""
    limit=max(1,min(limit,1000)); offset=max(0,offset)
    rows=[{**item,"type":"specialist"} for item in SPECIALISTS]
    rows += [{"id":k,"name":k.replace("_"," ").title(),"category":"Core","description":v,"type":"core"} for k,v in AGENTS.items()]
    if q:
        needle=q.casefold()
        rows=[r for r in rows if needle in (r["id"]+" "+r["name"]+" "+r["description"]).casefold()]
    if category:
        rows=[r for r in rows if r["category"].casefold()==category.casefold()]
    return {"total":len(rows),"offset":offset,"limit":limit,"agents":rows[offset:offset+limit]}


@app.get("/agent-registry")
def agent_registry(q: Optional[str]=None, category: Optional[str]=None,
                   offset: int=0, limit: int=100):
    """Paginated virtual registry of 318,000 specialist-capability profiles."""
    result = list_100k_profiles(offset=offset, limit=limit, q=q, category=category)
    result["registry"] = "OMNIA-100K"
    result["generated_profile_count"] = count_100k_profiles()
    result["note"] = "Profiles are generated from specialist roles and capability templates; they are not separately trained or always-running agents."
    return result



@app.post("/knowledge/{agent_id}/openalex")
async def learn_from_openalex(agent_id: str, request: OpenKnowledgeRequest):
    """Import attributed CC-BY open-access research records into one specialist's knowledge base."""
    specialist = next((a for a in SPECIALISTS if a["id"] == agent_id), None)
    if not specialist:
        raise HTTPException(404, "Unknown specialist")
    try:
        async with httpx.AsyncClient(timeout=35, follow_redirects=True,
            headers={"User-Agent":"OMNIA-OpenKnowledge/1.0 (mailto:contact@omnia.invalid)"}) as client:
            response = await client.get("https://api.openalex.org/works", params={
                "search": request.query,
                "filter": "is_oa:true,primary_location.license:cc-by",
                "select": "id,doi,title,publication_year,authorships,primary_location,abstract_inverted_index",
                "per_page": request.limit
            })
            response.raise_for_status()
            payload = response.json()
    except Exception as exc:
        raise HTTPException(502, "OpenAlex research failed: " + str(exc)[:180])
    works = payload.get("results", [])
    records = [record for record in (openalex_record_to_knowledge(w) for w in works) if record]
    c = db(); now = time.time(); saved = 0
    for item in records:
        c.execute("""INSERT INTO specialist_knowledge(agent_id,title,url,snippet,source,created)
            VALUES(?,?,?,?,?,?) ON CONFLICT(agent_id,url) DO UPDATE SET
            title=excluded.title,snippet=excluded.snippet,source=excluded.source,created=excluded.created""",
            (agent_id,item["title"],item["url"],item["snippet"],item["source"],now))
        saved += 1
    c.commit()
    return {"agent_id":agent_id,"specialist":specialist["name"],"query":request.query,
        "found":len(works),"eligible_cc_by":len(records),"saved":saved,"items":records,
        "source":"OpenAlex","license_policy":"Only CC-BY primary open-access records are imported; author and source attribution are retained.",
        "notice":"This adds sourced reference knowledge to OMNIA's database. It does not train or change the underlying model weights."}

@app.get("/knowledge/specialists")
def knowledge_specialists():
    return {"count":len(KNOWLEDGE_SPECIALISTS),"specialists":KNOWLEDGE_SPECIALISTS,
        "research_modes":["live_web_search","source_attributed_storage","batch_refresh"],
        "note":"Search snippets are discovery leads, not verified facts. No model weights are trained."}

@app.post("/knowledge/research/batch")
async def research_knowledge_specialists(request: KnowledgeBatchResearch):
    """Run a bounded web-search refresh across the selected knowledge specialists."""
    profiles = {item["id"]: item for item in KNOWLEDGE_SPECIALISTS}
    selected_ids = list(dict.fromkeys(request.specialist_ids)) if request.specialist_ids else list(profiles)
    unknown = [sid for sid in selected_ids if sid not in profiles]
    if unknown:
        raise HTTPException(404, "Unknown knowledge specialist IDs: " + ", ".join(unknown[:10]))
    semaphore = asyncio.Semaphore(4)
    async with httpx.AsyncClient(timeout=25, follow_redirects=True,
            headers={"User-Agent":"OMNIA-KnowledgeResearch/1.0"}) as client:
        async def research_one(agent_id):
            profile = profiles[agent_id]
            query = f"{request.query} {profile['domain']} {profile['name']}"[:500]
            async with semaphore:
                try:
                    response = await client.get("https://html.duckduckgo.com/html/", params={"q":query})
                    response.raise_for_status()
                    return agent_id, query, parse_search_results(response.text, request.limit), None
                except Exception as exc:
                    return agent_id, query, [], str(exc)[:180]
        outcomes = await asyncio.gather(*(research_one(sid) for sid in selected_ids))
    c = db(); now = time.time(); summaries = []; saved_total = 0
    try:
        for agent_id, query, items, error in outcomes:
            saved = 0
            for item in items:
                c.execute("""INSERT INTO specialist_knowledge(agent_id,title,url,snippet,source,created)
                    VALUES(?,?,?,?,?,?) ON CONFLICT(agent_id,url) DO UPDATE SET
                    title=excluded.title,snippet=excluded.snippet,source=excluded.source,created=excluded.created""",
                    (agent_id,item["title"],item["url"],item["snippet"],
                     "DuckDuckGo search lead; original source not yet independently verified",now))
                saved += 1
            saved_total += saved
            summaries.append({"agent_id":agent_id,"specialist":profiles[agent_id]["name"],
                "query":query,"found":len(items),"saved":saved,"error":error})
        c.commit()
    finally:
        c.close()
    return {"requested":len(selected_ids),"completed":sum(not row["error"] for row in summaries),
        "failed":sum(bool(row["error"]) for row in summaries),"saved_total":saved_total,
        "results":summaries,"parallel_limit":4,
        "notice":"Saved search results are discovery leads, not verified facts. Check original pages, dates, authority and licenses before relying on or reproducing content."}

@app.get("/knowledge/{agent_id}")
def get_specialist_knowledge(agent_id: str, limit: int = 30):
    specialist = next((a for a in SPECIALISTS if a["id"] == agent_id), None)
    if not specialist:
        raise HTTPException(404, "Unknown specialist")
    c = db(); limit = max(1, min(limit, 100))
    rows = c.execute("SELECT title,url,snippet,source,created FROM specialist_knowledge WHERE agent_id=? ORDER BY created DESC LIMIT ?", (agent_id, limit)).fetchall()
    total = c.execute("SELECT COUNT(*) n FROM specialist_knowledge WHERE agent_id=?", (agent_id,)).fetchone()["n"]
    return {"agent_id": agent_id, "specialist": specialist["name"], "total_saved": total, "items": [dict(r) for r in rows]}

@app.post("/knowledge/{agent_id}/research")
async def research_specialist(agent_id: str, request: KnowledgeResearch):
    specialist = next((a for a in SPECIALISTS if a["id"] == agent_id), None)
    if not specialist:
        raise HTTPException(404, "Unknown specialist")
    query = research_query(specialist, request.query or None)
    try:
        async with httpx.AsyncClient(timeout=25, follow_redirects=True, headers={"User-Agent":"OMNIA-Research/1.0"}) as client:
            response = await client.get("https://html.duckduckgo.com/html/", params={"q": query})
            response.raise_for_status()
        results = parse_search_results(response.text, request.limit)
    except Exception as exc:
        raise HTTPException(502, "Research search failed: " + str(exc)[:180])
    c = db(); now = time.time(); saved = 0
    for item in results:
        c.execute("INSERT INTO specialist_knowledge(agent_id,title,url,snippet,source,created) VALUES(?,?,?,?,?,?) ON CONFLICT(agent_id,url) DO UPDATE SET title=excluded.title,snippet=excluded.snippet,source=excluded.source,created=excluded.created",
          (agent_id, item["title"], item["url"], item["snippet"], "DuckDuckGo search result; verify original page", now))
        saved += 1
    c.commit()
    return {"agent_id":agent_id,"query":query,"found":len(results),"saved":saved,"items":results,"notice":"Search snippets are discovery leads, not verified facts. Check each original source, date and license before relying on or copying its full text."}

@app.get("/modules")
def get_modules():
    c=db()
    enabled={r["module_id"] for r in c.execute("SELECT module_id FROM enabled_modules")}
    custom=[dict(r) for r in c.execute("SELECT id,name,category,description,agent FROM custom_modules")]
    catalog=MODULES+custom
    return {"total_available":len(catalog),"built_in":len(MODULES),"custom":len(custom),
      "enabled_count":len(enabled),"unlimited_mode":True,
      "modules":[{**m,"enabled":m["id"] in enabled} for m in catalog]}

@app.post("/modules")
def create_module(x:ModuleCreate):
    c=db()
    if x.id in {m["id"] for m in MODULES} or c.execute("SELECT 1 FROM custom_modules WHERE id=?",(x.id,)).fetchone():
        raise HTTPException(409,"Module ID already exists")
    agent=x.agent if x.agent in AGENTS or any(a["id"] == x.agent for a in SPECIALISTS) else "general"
    c.execute("INSERT INTO custom_modules(id,name,category,description,agent,created) VALUES(?,?,?,?,?,?)",
      (x.id,x.name.strip(),x.category.strip(),x.description.strip(),agent,time.time()))
    c.commit()
    return {"created":True,"module":{"id":x.id,"name":x.name,"category":x.category,
      "description":x.description,"agent":agent},"execution":"declarative_only"}

@app.post("/modules/{module_id}/enable")
def enable_module(module_id:str):
    c=db()
    known={m["id"] for m in MODULES}
    known.update(r["id"] for r in c.execute("SELECT id FROM custom_modules"))
    if module_id not in known:
        raise HTTPException(404,"Unknown module")
    c.execute("INSERT OR REPLACE INTO enabled_modules(module_id,enabled) VALUES(?,?)",
      (module_id,time.time())); c.commit()
    return {"module_id":module_id,"enabled":True}

@app.delete("/modules/{module_id}")
def disable_module(module_id:str):
    c=db(); cur=c.execute("DELETE FROM enabled_modules WHERE module_id=?",(module_id,)); c.commit()
    if not cur.rowcount: raise HTTPException(404,"Module is not enabled")
    return {"module_id":module_id,"enabled":False}

def find_internal_knowledge(c, query: str, agent_id: str = "", limit: int = 8):
    """Search OMNIA's own saved specialist sources and memories for relevant terms."""
    terms = [term for term in re.findall(r"[\w-]{3,}", query.casefold())[:8]]
    if not terms:
        return []
    where = " OR ".join(["LOWER(title || ' ' || snippet) LIKE ?" for _ in terms])
    params = [f"%{term}%" for term in terms]
    results = []
    specialist_filter = " AND agent_id=?" if agent_id else ""
    specialist_params = params + ([agent_id] if agent_id else [])
    rows = c.execute(
        "SELECT agent_id,title,url,snippet,source,created FROM specialist_knowledge WHERE (" + where + ")" + specialist_filter + " ORDER BY created DESC LIMIT ?",
        specialist_params + [max(1, min(limit, 12))]
    ).fetchall()
    for row in rows:
        item = dict(row)
        item["kind"] = "specialist_knowledge"
        results.append(item)
    memory_where = " OR ".join(["LOWER(content) LIKE ?" for _ in terms])
    memory_rows = c.execute(
        "SELECT 'user_memory' AS kind, content, created FROM memory WHERE (" + memory_where + ") ORDER BY created DESC LIMIT ?",
        params + [max(1, min(limit, 12))]
    ).fetchall()
    results.extend(dict(row) for row in memory_rows)
    if agent_id:
        agent_rows = c.execute(
            "SELECT 'agent_memory' AS kind, content, created FROM agent_memory WHERE agent_id=? AND (" + memory_where + ") ORDER BY created DESC LIMIT ?",
            [agent_id] + params + [max(1, min(limit, 12))]
        ).fetchall()
        results.extend(dict(row) for row in agent_rows)
    return results[:max(1, min(limit * 2, 20))]


@app.get("/knowledge/search")
def search_own_knowledge(q: str, agent_id: str = "", limit: int = 8):
    """Search saved OMNIA knowledge and memory without calling an external search engine."""
    if len(q.strip()) < 2 or len(q) > 500:
        raise HTTPException(400, "q must contain 2..500 characters")
    c = db()
    try:
        items = find_internal_knowledge(c, q, agent_id, limit)
        return {"query": q, "count": len(items), "items": items,
                "source": "OMNIA internal saved knowledge and memory"}
    finally:
        c.close()


@app.post("/chat")
async def chat(x:Chat):
    c=db()
    rows=c.execute("SELECT kind,content FROM memory ORDER BY id DESC LIMIT 15").fetchall()
    mem="\n".join(f"- [{r['kind']}] {r['content']}" for r in rows)
    agent=x.agent if x.agent in AGENTS or any(a["id"] == x.agent for a in SPECIALISTS) else "general"
    enabled={r["module_id"] for r in c.execute("SELECT module_id FROM enabled_modules")}
    selected=[m for m in x.module_ids if m in enabled]
    custom_rows=c.execute("SELECT id,name,description,agent FROM custom_modules WHERE id IN (%s)" % (",".join("?" for _ in selected) or "NULL"),selected).fetchall()
    custom_context="\n".join(f"- {r['name']}: {r['description']}" for r in custom_rows)
    module_context=("\nEnabled user-selected modules: "+", ".join(selected)+("\nModule capabilities:\n"+custom_context if custom_context else "")) if selected else ""
    specialist = next((a for a in SPECIALISTS if a["id"] == agent), None)
    agent_notes = c.execute("SELECT content FROM agent_memory WHERE agent_id=? ORDER BY id DESC LIMIT 8", (agent,)).fetchall()
    agent_note_context = "\nPersistent notes for this agent:\n" + "\n".join("- " + row["content"] for row in agent_notes) if agent_notes else ""
    knowledge_rows = c.execute("SELECT title,url,snippet FROM specialist_knowledge WHERE agent_id=? ORDER BY created DESC LIMIT 8", (agent,)).fetchall() if specialist else []
    knowledge_context = "\nSpecialist saved web research (leads; verify dates and source reliability):\n" + "\n".join(f"- {r['title']}: {r['snippet']} [Source: {r['url']}]" for r in knowledge_rows) if knowledge_rows else ""
    internal_hits = find_internal_knowledge(c, x.message, agent if specialist else "", 8)
    internal_context = "\nRelevant matches from OMNIA's own saved knowledge (use only if relevant; preserve source links):\n" + "\n".join(
        (f"- [{item.get('kind')}] {item.get('title', 'Saved note')}: {item.get('snippet', item.get('content', ''))} " +
         (f"[Source: {item.get('url')}]" if item.get("url") else ""))
        for item in internal_hits
    ) if internal_hits else ""
    specialist_prompt = (specialist["description"] + " Domain: " + specialist["domain"] + ". Role: " + specialist["role"] + ".") if specialist else AGENTS.get(agent, AGENTS["general"])
    answer=await model([
      {"role":"system","content":SYSTEM+"\nActive specialist: "+specialist_prompt+knowledge_context+internal_context+module_context+agent_note_context+("\nRelevant memory:\n"+mem if mem else "")},
      {"role":"user","content":x.message}])
    if x.remember:
        c.execute("INSERT INTO memory(created,kind,content) VALUES(?,?,?)",
          (time.time(),"conversation",f"User: {x.message}\nOMNIA: {answer}")); c.commit()
    return {"answer":answer,"model":AI_MODEL,"agent":agent,"modules_used":selected}

@app.get("/agent-memory/{agent_id}")
def get_agent_memory(agent_id: str, limit: int = 30):
    known = agent_id in AGENTS or any(item["id"] == agent_id for item in SPECIALISTS)
    if not known:
        raise HTTPException(404, "Unknown agent")
    limit = max(1, min(limit, 100))
    c = db()
    try:
        rows = c.execute("SELECT id,created,content FROM agent_memory WHERE agent_id=? ORDER BY id DESC LIMIT ?", (agent_id,limit)).fetchall()
        total = c.execute("SELECT COUNT(*) n FROM agent_memory WHERE agent_id=?", (agent_id,)).fetchone()["n"]
        return {"agent_id":agent_id,"total":total,"items":[dict(row) for row in rows]}
    finally:
        c.close()


@app.post("/agent-memory/{agent_id}")
def save_agent_memory(agent_id: str, x: Note):
    known = agent_id in AGENTS or any(item["id"] == agent_id for item in SPECIALISTS)
    if not known:
        raise HTTPException(404, "Unknown agent")
    c = db()
    try:
        cur = c.execute("INSERT INTO agent_memory(agent_id,created,content) VALUES(?,?,?)",
            (agent_id,time.time(),x.content))
        c.commit()
        return {"agent_id":agent_id,"id":cur.lastrowid,"saved":True,"persistent":True}
    finally:
        c.close()


@app.post("/memory")
def add_memory(x:Note):
    c=db(); cur=c.execute("INSERT INTO memory(created,kind,content) VALUES(?,?,?)",
      (time.time(),x.kind,x.content)); c.commit()
    return {"id":cur.lastrowid,"saved":True}

@app.get("/memory")
def get_memory(q:Optional[str]=None,limit:int=50):
    c=db(); limit=max(1,min(limit,200)); sql="SELECT * FROM memory"; args=[]
    if q: sql+=" WHERE content LIKE ?"; args.append(f"%{q}%")
    sql+=" ORDER BY id DESC LIMIT ?"; args.append(limit)
    return [dict(r) for r in c.execute(sql,args).fetchall()]

@app.delete("/memory/{memory_id}")
def delete_memory(memory_id:int):
    c=db(); cur=c.execute("DELETE FROM memory WHERE id=?",(memory_id,)); c.commit()
    if not cur.rowcount: raise HTTPException(404,"Memory not found")
    return {"deleted":True}

@app.post("/plan")
async def create_plan(x:Goal):
    raw=await model([
      {"role":"system","content":SYSTEM+"""
Return JSON only: {"summary":"...","steps":[{"title":"...","detail":"...","needs_user_approval":false}],"risks":["..."]}.
This endpoint plans only. Do not execute external actions. Flag irreversible/external actions for approval."""},
      {"role":"user","content":"Maqsad: "+x.title}])
    try:
        plan=json.loads(raw)
        if not isinstance(plan.get("steps"),list): raise ValueError()
    except Exception:
        plan={"summary":"AI reja matni","steps":[{"title":"Tekshirish","detail":raw,"needs_user_approval":False}],
              "risks":["Model javobi JSON emas; qo‘lda tekshiring."]}
    c=db(); now=time.time()
    cur=c.execute("INSERT INTO jobs(created,updated,title,status,plan,result) VALUES(?,?,?,?,?,?)",
      (now,now,x.title,"planned",json.dumps(plan,ensure_ascii=False),""))
    jid=cur.lastrowid
    c.execute("INSERT INTO events(job_id,created,event) VALUES(?,?,?)",(jid,now,"Plan created; no external action executed"))
    c.commit()
    return {"job_id":jid,"status":"planned","plan":plan,"execution":"not_started"}

@app.get("/jobs")
def jobs():
    c=db()
    return [dict(r) for r in c.execute("SELECT * FROM jobs ORDER BY id DESC LIMIT 100").fetchall()]

@app.patch("/jobs/{job_id}")
def update_job(job_id:int,x:JobStatus):
    if x.status not in {"planned","in_progress","blocked","done","cancelled"}:
        raise HTTPException(400,"Invalid status")
    c=db(); now=time.time()
    cur=c.execute("UPDATE jobs SET status=?,result=?,updated=? WHERE id=?",
      (x.status,x.result,now,job_id))
    if not cur.rowcount: raise HTTPException(404,"Job not found")
    c.execute("INSERT INTO events(job_id,created,event) VALUES(?,?,?)",(job_id,now,"Status changed: "+x.status))
    c.commit(); return {"updated":True,"status":x.status}

@app.get("/jobs/{job_id}/events")
def job_events(job_id:int):
    c=db()
    return [dict(r) for r in c.execute("SELECT * FROM events WHERE job_id=? ORDER BY id",(job_id,)).fetchall()]

@app.get("/search")
async def web_search(q:str,limit:int=6):
    from html import unescape
    import re
    q=q.strip()[:500]
    if not q: raise HTTPException(400,"Search query is required")
    limit=max(1,min(limit,10))
    try:
        async with httpx.AsyncClient(timeout=20,follow_redirects=True,
             headers={"User-Agent":"Mozilla/5.0 OMNIA/1.0"}) as client:
            response=await client.get("https://html.duckduckgo.com/html/",params={"q":q})
            response.raise_for_status()
        html_text=response.text
        blocks=re.findall(r'<div class="result__body">(.*?)</div>\s*</div>',html_text,re.S)
        results=[]
        for block in blocks:
            title_match=re.search(r'class="result__a"[^>]*href="([^"]+)"[^>]*>(.*?)</a>',block,re.S)
            snippet_match=re.search(r'class="result__snippet"[^>]*>(.*?)</',block,re.S)
            if not title_match: continue
            clean=lambda value:re.sub(r"\s+"," ",re.sub(r"<[^>]+>","",unescape(value))).strip()
            results.append({"title":clean(title_match.group(2)),"url":unescape(title_match.group(1)),
              "snippet":clean(snippet_match.group(1)) if snippet_match else ""})
            if len(results)>=limit: break
        return {"query":q,"results":results,"source":"DuckDuckGo"}
    except Exception as exc:
        raise HTTPException(502,"Web search failed: "+str(exc)[:180])


async def _execute_single_model_fallback(task: str, reason: str):
    """Keep complex tasks usable when multi-specialist orchestration/provider quotas fail."""
    try:
        answer = await model([
            {"role":"system","content":SYSTEM+"\nComplete the user's task directly in Uzbek unless requested otherwise. Follow the requested format. For plans, include practical steps, assumptions, costs, revenue, net profit and risks where relevant. Show arithmetic and cross-check totals. Label estimates clearly; do not invent current market facts."},
            {"role":"user","content":task}
        ])
    except HTTPException as exc:
        raise HTTPException(status_code=exc.status_code,
            detail="Multi-specialist workflow failed ("+str(reason)[:180]+"); single-model fallback also failed: "+str(exc.detail)[:500]) from exc
    return {"run_id":None,"task":task,"selected_specialists":[],
        "specialists_failed":[{"stage":"multi_specialist_orchestration","error":str(reason)[:500]}],
        "final_result":answer,"routing":"single-model fallback after multi-specialist failure",
        "requested_team_size":None,"max_parallel_calls":1,
        "execution":"completed_single_model_fallback",
        "execution_boundary":"One configured AI model generated the deliverable; no external side effects or arbitrary code execution were performed."}


@app.post("/execute")
async def execute_task(x: ExecuteRequest):
    """Route a task to relevant specialist profiles, run their work, and synthesize a deliverable.

    This performs AI-assisted analysis and content generation only. It does not execute
    external actions, run arbitrary code, send messages, trade, or control devices.
    """
    task = x.task.strip()
    words = set(re.findall(r"[a-z0-9']{3,}", task.casefold()))
    stop = {"the","and","for","with","this","that","from","have","will","need","make","create",
            "please","what","how","you","men","uchun","bilan","qilib","kerak","menga","qanday",
            "yoki","hamda","mana","buni","shuni","menga","ber","qil"}
    words -= stop
    # Expand common Uzbek task vocabulary into the English catalog vocabulary.
    aliases = {
        "telefon":["android","phone","mobile"],"ilova":["android","mobile","app","software"],
        "dastur":["software","programming","coding","app"],"kod":["code","software","programming"],
        "biznes":["business","marketing","sales"],"moliya":["finance","budget","accounting"],
        "pul":["finance","money","budget"],"tarjima":["translation","language","translator"],
        "til":["language","translation"],"ta'lim":["education","teaching","learning"],
        "o'qish":["education","learning","study"],"sog'liq":["health","medical"],
        "tibbiyot":["medical","health","medicine"],"sayohat":["travel","tourism"],
        "xavfsizlik":["security","cybersecurity","privacy"],"kiber":["cybersecurity","security"],
        "ma'lumot":["data","analytics","database"],"statistika":["statistics","data","analytics"],
        "tadqiqot":["research","science"],"ilmiy":["research","science"],
        "dizayn":["design","creative"],"rasm":["image","design","creative"],
        "video":["video","media"],"ovoz":["audio","voice","speech"],
        "server":["server","devops","cloud"],"marketing":["marketing","business"],
        "savdo":["sales","business","commerce"],"huquq":["legal","law"],
        "qonun":["legal","law"],"muhandislik":["engineering"],"qurilish":["engineering","construction"],
        "matematika":["math","science"],"fizika":["physics","science"]
    }
    for word in list(words):
        words.update(aliases.get(word, []))
    ranked = []
    for profile in SPECIALISTS:
        fields = " ".join(str(profile.get(k,"")) for k in ("name","domain","category","role","description")).casefold()
        profile_words = set(re.findall(r"[a-z0-9']{3,}", fields))
        overlap = words & profile_words
        score = len(overlap)
        if score:
            ranked.append((score, profile))
    ranked.sort(key=lambda item: (-item[0], item[1]["id"]))
    candidates = [p for _, p in ranked[:60]]
    if not candidates:
        candidates = SPECIALISTS[:36]
    candidate_view = [{"id":p["id"],"name":p["name"],"domain":p["domain"],
                       "role":p["role"],"description":p["description"][:240]} for p in candidates]
    try:
        route_raw = await model([
            {"role":"system","content":SYSTEM+"\nYou are OMNIA's specialist dispatcher. Choose the smallest useful team for the task from the supplied candidate profiles. Return ONLY valid JSON: {\"specialist_ids\":[...],\"reason\":\"...\"}. Choose 2 to "+str(x.max_specialists)+" IDs, only from the supplied list. Prefer complementary expertise; do not invent IDs."},
            {"role":"user","content":"TASK:\n"+task+"\n\nCANDIDATES:\n"+json.dumps(candidate_view,ensure_ascii=False)}
        ])
    except HTTPException as exc:
        # A provider quota response is temporary unavailability, not a routing failure.
        # Do not immediately call the same exhausted provider again via fallback.
        if exc.status_code == 503:
            raise
        return await _execute_single_model_fallback(task, 'dispatcher failed: '+str(exc.detail)[:320])
    except Exception as exc:
        return await _execute_single_model_fallback(task, 'dispatcher failed: '+str(exc)[:320])
    try:
        match = re.search(r"\{.*\}", route_raw, re.S)
        route_data = json.loads(match.group(0)) if match else {}
        selected_ids = list(dict.fromkeys(str(v) for v in route_data.get("specialist_ids",[])))
    except (ValueError, TypeError, json.JSONDecodeError):
        selected_ids = []
    candidate_ids = {p["id"] for p in candidates}
    selected_ids = [sid for sid in selected_ids if sid in candidate_ids][:x.max_specialists]
    if len(selected_ids) < 2:
        selected_ids = [p["id"] for p in candidates[:x.max_specialists]]
    profiles = {p["id"]:p for p in SPECIALISTS}
    semaphore = asyncio.Semaphore(1)

    async def run_specialist(sid):
        profile = profiles[sid]
        async with semaphore:
            c = db()
            try:
                rows = c.execute(
                    "SELECT title,url,snippet FROM specialist_knowledge WHERE agent_id=? ORDER BY created DESC LIMIT 5",
                    (sid,)).fetchall()
                saved_context = "\\n".join(
                    f"- {row['title']}: {row['snippet']} ({row['url']})" for row in rows)
            finally:
                c.close()
            notes_db = db()
            try:
                notes = notes_db.execute("SELECT content FROM agent_memory WHERE agent_id=? ORDER BY id DESC LIMIT 8", (sid,)).fetchall()
                saved_context += "\\nPrior agent experience:\\n" + "\\n".join("- " + row["content"] for row in notes)
            finally:
                notes_db.close()
            answer = await model([
                {"role":"system","content":SYSTEM+"\nYou are the assigned OMNIA specialist: "+profile["name"]+
                 ". Domain: "+profile["domain"]+". Role: "+profile["role"]+
                 ". Produce useful task work, not merely advice about how an agent might work. "
                 "Follow the user's requested format. State assumptions, limits and risks. "
                 "Never claim external actions or code execution.\nRelevant saved knowledge:\n"+saved_context},
                {"role":"user","content":task}
            ])
            return {"specialist_id":sid,"specialist":profile["name"],"domain":profile["domain"],"work":answer}

    outcomes = await asyncio.gather(*(run_specialist(sid) for sid in selected_ids), return_exceptions=True)
    reports, failures = [], []
    for sid, outcome in zip(selected_ids, outcomes):
        if isinstance(outcome, Exception):
            failures.append({"specialist_id":sid,"error":str(outcome)[:180]})
        else:
            reports.append(outcome)
            journal = db()
            try:
                journal.execute("INSERT INTO agent_memory(agent_id,created,content) VALUES(?,?,?)", (sid,time.time(),("Completed task: "+task+"\\nDeliverable: "+outcome["work"])[:12000]))
                journal.commit()
            finally:
                journal.close()
    if len(reports) < 2:
        return await _execute_single_model_fallback(
            task, "fewer than two specialists completed: "+json.dumps(failures, ensure_ascii=False)[:700]
        )
    try:
        synthesis = await model([
            {"role":"system","content":SYSTEM+"\nYou are OMNIA's chief orchestrator. Combine the specialist work into one complete, coherent deliverable that directly addresses the task. Resolve contradictions, identify consensus and disagreements, include concrete next steps and risks, and distinguish facts from assumptions. Do not invent research citations or claim external actions. Mention failed specialists if any."},
            {"role":"user","content":"USER TASK:\n"+task+"\n\nSPECIALIST WORK:\n"+json.dumps(reports,ensure_ascii=False)+"\n\nFAILURES:\n"+json.dumps(failures,ensure_ascii=False)}
        ])
    except Exception as exc:
        return await _execute_single_model_fallback(task, 'synthesis failed: '+str(exc)[:320])
    c = db()
    try:
        now = time.time()
        cur = c.execute("INSERT INTO ecosystem_runs(created,task,specialists,result) VALUES(?,?,?,?)",
            (now,task,json.dumps(selected_ids),synthesis))
        c.commit()
        run_id = cur.lastrowid
    finally:
        c.close()
    return {"run_id":run_id,"task":task,"selected_specialists":reports,
            "specialists_failed":failures,"final_result":synthesis,
            "routing":"AI-selected from the 3,180 specialist directory",
            "requested_team_size":x.max_specialists,"max_parallel_calls":1,
            "execution":"completed_ai_workflow",
            "execution_boundary":"AI analysis and content generation completed; no external side effects or arbitrary code execution were performed."}

@app.post("/agents/{agent_id}/run")
async def run_one_specialist(agent_id: str, request: AgentRunRequest):
    """Run one catalog specialist directly, with isolated saved context and optional memory."""
    profile = next((item for item in SPECIALISTS if item["id"] == agent_id), None)
    if profile is None:
        raise HTTPException(404, "Unknown specialist ID")
    task = request.task.strip()
    safety = core_security_check(task)
    if safety["decision"] == "blocked":
        raise HTTPException(403, "Task blocked by OMNIA Security Guardian")
    c = db()
    try:
        knowledge_rows = c.execute(
            "SELECT title,url,snippet FROM specialist_knowledge WHERE agent_id=? ORDER BY created DESC LIMIT 8",
            (agent_id,)).fetchall()
        memory_rows = c.execute(
            "SELECT content FROM agent_memory WHERE agent_id=? ORDER BY id DESC LIMIT 8",
            (agent_id,)).fetchall()
    finally:
        c.close()
    context = "\\n".join(
        f"- {row['title']}: {row['snippet']} ({row['url']})" for row in knowledge_rows)
    prior = "\\n".join(f"- {row['content']}" for row in memory_rows)
    answer = await model([
        {"role":"system","content":SYSTEM+"\\nYou are the OMNIA specialist "+profile["name"]+
         ". Domain: "+profile["domain"]+". Role: "+profile["role"]+
         ". Complete the requested work directly. State assumptions, limits and risks. "
         "Do not claim external actions or arbitrary code execution.\\nAttributed knowledge:\\n"+context+
         "\\nPrior agent memory:\\n"+prior},
        {"role":"user","content":task}
    ])
    if request.remember:
        c = db()
        try:
            c.execute("INSERT INTO agent_memory(agent_id,created,content) VALUES(?,?,?)",
                (agent_id,time.time(),("Task: "+task+"\\nResult: "+answer)[:12000]))
            c.commit()
        finally:
            c.close()
    return {"agent_id":agent_id,"specialist":profile["name"],"domain":profile["domain"],
        "result":answer,"memory_saved":request.remember,
        "safety_decision":safety["decision"],"execution":"single_specialist_ai_work"}

# --- Specialist batch queue (prepares work safely; does not spend model quota until started) ---
class SpecialistBatchPrepare(BaseModel):
    task: str = Field(min_length=5, max_length=12000)
    limit: int = Field(default=1000, ge=1, le=1000)
    offset: int = Field(default=0, ge=0, le=100000)
    batch_key: Optional[str] = Field(default=None, min_length=1, max_length=80)

@app.post("/specialists/batch/prepare")
def prepare_specialist_batch(request: SpecialistBatchPrepare):
    """Queue a non-overlapping catalog slice; batch_key makes scheduled retries idempotent."""
    task = request.task.strip()
    safety = core_security_check(task)
    if safety["decision"] == "blocked":
        raise HTTPException(403, "Task blocked by OMNIA Security Guardian")
    if request.offset + request.limit > count_100k_profiles():
        raise HTTPException(400, "Requested agent profile range exceeds the virtual catalog")
    if request.batch_key and not re.fullmatch(r"[A-Za-z0-9_-]{1,80}", request.batch_key):
        raise HTTPException(400, "batch_key may contain only letters, numbers, underscores and hyphens")
    now = time.time()
    c = db()
    try:
        if request.batch_key:
            marker = '"batch_key":"' + request.batch_key + '"'
            prior = c.execute(
                "SELECT plan FROM jobs WHERE title LIKE 'specialist-batch:%' AND plan LIKE ? LIMIT 1",
                ("%" + marker + "%",)
            ).fetchone()
            if prior:
                prior_plan = json.loads(prior["plan"])
                return {"batch_id":prior_plan["batch_id"],"queued":0,
                        "catalog_total":count_100k_profiles(),"status":"already_created",
                        "batch_key":request.batch_key,"ai_calls_made":0}
        active = c.execute(
            "SELECT id FROM jobs WHERE status IN ('prepared','queued','running') AND title LIKE 'specialist-batch:%' LIMIT 1"
        ).fetchone()
        if active:
            raise HTTPException(409, "A specialist batch is already queued")
        batch_id = str(int(now * 1000))
        selected = []
        for page_offset in range(request.offset, request.offset + request.limit, 500):
            page_size = min(500, request.offset + request.limit - page_offset)
            selected.extend(list_100k_profiles(offset=page_offset, limit=page_size)["profiles"])
        rows = [(now, now, "specialist-batch:" + batch_id + ":" + p["id"],
                 "prepared", json.dumps({"batch_id":batch_id,"batch_key":request.batch_key,"activated":False,
                 "specialist_id":p["specialist_id"],"profile_id":p["id"],
                 "profile_name":p["name"],"capability":p["capability"],
                 "catalog_offset":request.offset,"task":task},
                 ensure_ascii=False, separators=(",",":")), "") for p in selected]
        c.executemany(
            "INSERT INTO jobs(created,updated,title,status,plan,result) VALUES(?,?,?,?,?,?)", rows
        )
        c.commit()
        return {"batch_id":batch_id,"prepared":len(rows),"queued":0,"catalog_total":count_100k_profiles(),
                "catalog_offset":request.offset,"status":"prepared","batch_key":request.batch_key,
                "ai_calls_made":0,"max_parallel_calls":1,"max_in_flight_jobs":SPECIALIST_WORKER_CONCURRENCY,"note":"Prepared only: no AI calls are made until the explicit /start endpoint activates this batch. Profiles share the configured model provider; they are not independent model instances. Provider quotas and costs apply after activation."}
    finally:
        c.close()

@app.get("/specialists/batch/{batch_id}/results")
def specialist_batch_results(batch_id: str, offset: int = 0, limit: int = 20):
    """Return a small page of raw specialist responses for human quality review."""
    offset = max(0, offset)
    limit = max(1, min(limit, 50))
    c = db()
    try:
        rows = c.execute(
            "SELECT id,title,status,result,updated FROM jobs WHERE title LIKE ? ORDER BY id LIMIT ? OFFSET ?",
            ("specialist-batch:" + batch_id + ":%", limit, offset)
        ).fetchall()
        total = c.execute(
            "SELECT COUNT(*) AS n FROM jobs WHERE title LIKE ?",
            ("specialist-batch:" + batch_id + ":%",)
        ).fetchone()["n"]
        if not total:
            raise HTTPException(404, "Batch not found")
        return {"batch_id":batch_id,"total":total,"offset":offset,"limit":limit,
                "results":[{"job_id":row["id"],"specialist_id":row["title"].split(":",2)[-1],
                            "status":row["status"],"result":row["result"],"updated":row["updated"]}
                           for row in rows]}
    finally:
        c.close()


@app.get("/specialists/batch/{batch_id}")
def specialist_batch_status(batch_id: str):
    c = db()
    try:
        rows = c.execute(
            "SELECT status, COUNT(*) AS count FROM jobs WHERE title LIKE ? GROUP BY status",
            ("specialist-batch:" + batch_id + ":%",)
        ).fetchall()
        counts = {row["status"]:row["count"] for row in rows}
        total = sum(counts.values())
        if not total:
            raise HTTPException(404, "Batch not found")
        return {"batch_id":batch_id,"total":total,"by_status":counts,
                "completed":counts.get("completed",0),"failed":counts.get("failed",0),
                "prepared":counts.get("prepared",0),"queued":counts.get("queued",0)}
    finally:
        c.close()

class SpecialistBatchStart(BaseModel):
    max_jobs: int = Field(default=12, ge=1, le=12)

async def _run_specialist_batch_jobs(batch_id: str, job_rows: list):
    """Execute a bounded slice of queued specialist jobs through the shared provider."""
    profiles = {p["id"]:p for p in SPECIALISTS}
    semaphore = asyncio.Semaphore(SPECIALIST_WORKER_CONCURRENCY)

    async def run_one(row):
        job_id = row["id"]
        try:
            payload = json.loads(row["plan"])
            sid = payload["specialist_id"]
            task = payload["task"]
            profile = profiles.get(sid)
            if not profile:
                raise RuntimeError("Specialist profile no longer exists")
            async with semaphore:
                answer = await model([
                    {"role":"system","content":SYSTEM+"\nYou are OMNIA specialist "+profile["name"]+
                     ". Domain: "+profile["domain"]+". Role: "+profile["role"]+
                     ". Capability focus: "+str(payload.get("capability", "general specialist work"))+
                     ". Profile: "+str(payload.get("profile_name", profile["name"]))+
                     ". Complete the assigned task directly. State uncertainty. Do not claim external actions."},
                    {"role":"user","content":task}
                ])
            c = db()
            try:
                c.execute("UPDATE jobs SET status='completed', updated=?, result=? WHERE id=? AND status='running'",
                          (time.time(), answer[:30000], job_id))
                c.execute("INSERT INTO events(job_id,created,event) VALUES(?,?,?)",
                          (job_id,time.time(),"specialist batch task completed"))
                c.commit()
            finally:
                c.close()
        except Exception as exc:
            error_text = str(exc)[:1000]
            c = db()
            try:
                row = c.execute("SELECT plan FROM jobs WHERE id=?", (job_id,)).fetchone()
                payload = json.loads(row["plan"]) if row else {}
                attempts = int(payload.get("attempts", 0))
                transient = any(token in error_text.lower() for token in
                                ("429", "502", "503", "504", "rate limit", "timeout", "temporarily"))
                if transient and attempts < 3:
                    payload["attempts"] = attempts + 1
                    c.execute("UPDATE jobs SET status='queued', updated=?, plan=?, result=? WHERE id=? AND status='running'",
                              (time.time(), json.dumps(payload, ensure_ascii=False), error_text, job_id))
                    event = "specialist batch task retry scheduled"
                else:
                    c.execute("UPDATE jobs SET status='failed', updated=?, result=? WHERE id=? AND status='running'",
                              (time.time(), error_text, job_id))
                    event = "specialist batch task failed"
                c.execute("INSERT INTO events(job_id,created,event) VALUES(?,?,?)",
                          (job_id,time.time(),event))
                c.commit()
            finally:
                c.close()

    await asyncio.gather(*(run_one(row) for row in job_rows))

def _activate_specialist_batch_jobs(connection, batch_id: str) -> int:
    """Explicitly authorize queued model work for one prepared batch."""
    rows = connection.execute(
        "SELECT id,plan FROM jobs WHERE title LIKE ? AND status IN ('prepared','queued')",
        ("specialist-batch:" + batch_id + ":%",)
    ).fetchall()
    activated = 0
    for row in rows:
        payload = json.loads(row["plan"])
        payload["activated"] = True
        connection.execute(
            "UPDATE jobs SET status='queued', updated=?, plan=? WHERE id=? AND status IN ('prepared','queued')",
            (time.time(), json.dumps(payload, ensure_ascii=False, separators=(",",":")), row["id"])
        )
        activated += 1
    return activated


def _cancel_pending_specialist_batch_jobs(connection, batch_id: str) -> dict:
    """Cancel only jobs that have not started; running provider calls are left untouched."""
    cursor = connection.execute(
        "UPDATE jobs SET status='cancelled', updated=? WHERE title LIKE ? AND status IN ('prepared','queued')",
        (time.time(), "specialist-batch:" + batch_id + ":%")
    )
    remaining_running = connection.execute(
        "SELECT COUNT(*) AS n FROM jobs WHERE title LIKE ? AND status='running'",
        ("specialist-batch:" + batch_id + ":%",)
    ).fetchone()["n"]
    return {"cancelled": cursor.rowcount, "running": remaining_running}


@app.post("/specialists/batch/{batch_id}/cancel")
def cancel_specialist_batch(batch_id: str):
    """Stop pending work in a batch without pretending in-flight provider calls were interrupted."""
    c = db()
    try:
        total = c.execute(
            "SELECT COUNT(*) AS n FROM jobs WHERE title LIKE ?",
            ("specialist-batch:" + batch_id + ":%",)
        ).fetchone()["n"]
        if not total:
            raise HTTPException(404, "Batch not found")
        result = _cancel_pending_specialist_batch_jobs(c, batch_id)
        c.commit()
        return {"batch_id": batch_id, **result,
                "note": "Prepared and queued jobs were cancelled. Already-running model calls cannot be interrupted by this endpoint."}
    finally:
        c.close()


@app.post("/specialists/batch/{batch_id}/start")
def start_specialist_batch(batch_id: str, request: SpecialistBatchStart = SpecialistBatchStart()):
    """Explicitly activate a prepared batch; only then may the worker call the model provider."""
    c = db()
    try:
        total = c.execute(
            "SELECT COUNT(*) AS n FROM jobs WHERE title LIKE ?",
            ("specialist-batch:" + batch_id + ":%",)
        ).fetchone()["n"]
        if not total:
            raise HTTPException(404, "Batch not found")
        queued = _activate_specialist_batch_jobs(c, batch_id)
        if not queued:
            raise HTTPException(409, "No prepared jobs remain in this batch")
        c.commit()
        return {"batch_id":batch_id,"accepted":True,"queued":queued,
                "worker":"automatic queue consumer","max_parallel_calls":1,"max_in_flight_jobs":SPECIALIST_WORKER_CONCURRENCY,
                "note":"Batch explicitly activated. The worker may now call the configured AI provider; provider quotas and costs apply."}
    finally:
        c.close()

