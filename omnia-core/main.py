import os, json, sqlite3, time
from typing import Optional
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field
import httpx

DB = os.getenv("OMNIA_DB", "omnia_memory.sqlite3")
AI_BASE_URL = os.getenv("AI_BASE_URL", "https://api.openai.com/v1")
AI_API_KEY = os.getenv("AI_API_KEY", "")
AI_MODEL = os.getenv("AI_MODEL", "gpt-4.1")

app = FastAPI(title="OMNIA Agent Core", version="0.3.0")

def db():
    c = sqlite3.connect(DB)
    c.row_factory = sqlite3.Row
    c.executescript("""
    CREATE TABLE IF NOT EXISTS memory(id INTEGER PRIMARY KEY, created REAL, kind TEXT, content TEXT);
    CREATE TABLE IF NOT EXISTS jobs(id INTEGER PRIMARY KEY, created REAL, updated REAL,
      title TEXT, status TEXT, plan TEXT, result TEXT);
    CREATE TABLE IF NOT EXISTS events(id INTEGER PRIMARY KEY, job_id INTEGER, created REAL, event TEXT);
    """)
    return c

class Chat(BaseModel):
    message: str = Field(min_length=1, max_length=12000)
    remember: bool = False
    agent: str = "general"

AGENTS = {
 "general": "General personal assistant. Be practical and concise.",
 "voice": "Help with spoken interaction, speech clarity and voice workflows.",
 "memory": "Organize user-provided information into useful, privacy-conscious notes.",
 "research": "Research questions, compare sources, distinguish facts from uncertainty.",
 "phone": "Explain Android actions and use only capabilities actually connected to this app.",
 "planner": "Break goals into ordered, realistic steps, milestones and checks.",
 "coding": "Act as a senior software engineer. Provide code, tests and debugging steps.",
 "business": "Analyze business ideas, customers, competitors, costs and risks.",
 "finance": "Explain financial concepts and analyze risk; never promise returns.",
 "documents": "Summarize user-provided document text; ask for the file if absent.",
 "calendar": "Organize schedules and draft calendar entries; do not claim to create events without integration.",
 "translator": "Translate naturally and preserve meaning, tone and formatting.",
 "creative": "Create original writing, concepts, outlines and creative content.",
 "communications": "Draft messages and emails; never send without a connected integration and approval.",
 "smarthome": "Help plan smart-home automations; do not claim device control without integration.",
 "orchestrator": "Coordinate specialist perspectives, split complex requests into workstreams and synthesize results."
}

class Note(BaseModel):
    content: str = Field(min_length=1, max_length=12000)
    kind: str = "note"
class Goal(BaseModel):
    title: str = Field(min_length=1, max_length=1000)
class JobStatus(BaseModel):
    status: str
    result: str = ""

SYSTEM = """You are OMNIA, a capable personal AI assistant. Reply in Uzbek unless asked otherwise.
Be accurate, useful and transparent. For complex goals, create ordered actionable plans.
Never claim an external action was completed unless a connected tool confirms it.
Require explicit confirmation before purchases, payments, sending messages, deleting data,
trading, or changing device/account settings. Never request passwords or secret codes.
If browsing, live data, or a tool is unavailable, state that clearly."""

async def model(messages):
    if not AI_API_KEY:
        raise HTTPException(503, "AI_API_KEY serverda sozlanmagan")
    async with httpx.AsyncClient(timeout=75) as client:
        r = await client.post(AI_BASE_URL.rstrip("/") + "/chat/completions",
          headers={"Authorization": f"Bearer {AI_API_KEY}"},
          json={"model": AI_MODEL, "messages": messages, "temperature": 0.25})
    if r.status_code >= 400:
        raise HTTPException(502, "AI provider error: " + r.text[:300])
    return r.json()["choices"][0]["message"]["content"]

@app.get("/health")
def health():
    return {"ok": True, "service": "OMNIA Agent Core", "version": "0.3.0",
            "ai_connected": bool(AI_API_KEY)}

@app.post("/chat")
async def chat(x: Chat):
    c = db()
    rows = c.execute("SELECT kind,content FROM memory ORDER BY id DESC LIMIT 15").fetchall()
    mem = "\n".join(f"- [{r['kind']}] {r['content']}" for r in rows)
    agent = x.agent if x.agent in AGENTS else "general"
    answer = await model([
      {"role":"system","content":SYSTEM + "\nActive specialist: " + AGENTS[agent] + ("\nRelevant memory:\n"+mem if mem else "")},
      {"role":"user","content":x.message}])
    if x.remember:
        c.execute("INSERT INTO memory(created,kind,content) VALUES(?,?,?)",
          (time.time(),"conversation",f"User: {x.message}\nOMNIA: {answer}"))
        c.commit()
    return {"answer": answer, "model": AI_MODEL}

@app.post("/memory")
def add_memory(x: Note):
    c=db(); cur=c.execute("INSERT INTO memory(created,kind,content) VALUES(?,?,?)",
      (time.time(),x.kind,x.content)); c.commit()
    return {"id":cur.lastrowid,"saved":True}

@app.get("/memory")
def get_memory(q: Optional[str]=None, limit: int=50):
    c=db(); limit=max(1,min(limit,200))
    sql="SELECT * FROM memory"; args=[]
    if q: sql+=" WHERE content LIKE ?"; args.append(f"%{q}%")
    sql+=" ORDER BY id DESC LIMIT ?"; args.append(limit)
    return [dict(r) for r in c.execute(sql,args).fetchall()]

@app.delete("/memory/{memory_id}")
def delete_memory(memory_id:int):
    c=db(); cur=c.execute("DELETE FROM memory WHERE id=?",(memory_id,)); c.commit()
    if not cur.rowcount: raise HTTPException(404,"Memory not found")
    return {"deleted":True}

@app.post("/plan")
async def create_plan(x: Goal):
    raw=await model([
      {"role":"system","content":SYSTEM+"""
Return JSON only: {"summary":"...","steps":[{"title":"...","detail":"...","needs_user_approval":false}],"risks":["..."]}.
This endpoint plans only. Do not execute any external action. Flag irreversible/external actions for approval."""},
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
def update_job(job_id:int, x:JobStatus):
    if x.status not in {"planned","in_progress","blocked","done","cancelled"}:
        raise HTTPException(400,"Invalid status")
    c=db(); now=time.time()
    cur=c.execute("UPDATE jobs SET status=?,result=?,updated=? WHERE id=?",
      (x.status,x.result,now,job_id))
    if not cur.rowcount: raise HTTPException(404,"Job not found")
    c.execute("INSERT INTO events(job_id,created,event) VALUES(?,?,?)",
      (job_id,now,"Status changed: "+x.status)); c.commit()
    return {"updated":True,"status":x.status}

@app.get("/jobs/{job_id}/events")
def job_events(job_id:int):
    c=db()
    return [dict(r) for r in c.execute("SELECT * FROM events WHERE job_id=? ORDER BY id",(job_id,)).fetchall()]


@app.get("/search")
async def web_search(q: str, limit: int = 6):
    """Fetch public web search snippets via DuckDuckGo HTML; results are untrusted input."""
    from html import unescape
    import re
    q = q.strip()[:500]
    if not q:
        raise HTTPException(400, "Search query is required")
    limit = max(1, min(limit, 10))
    try:
        async with httpx.AsyncClient(timeout=20, follow_redirects=True,
                headers={"User-Agent": "Mozilla/5.0 OMNIA/1.0"}) as client:
            response = await client.get("https://html.duckduckgo.com/html/",
                                        params={"q": q})
            response.raise_for_status()
        html_text = response.text
        blocks = re.findall(r'<div class="result__body">(.*?)</div>\s*</div>', html_text, re.S)
        results = []
        for block in blocks:
            title_match = re.search(r'class="result__a"[^>]*href="([^"]+)"[^>]*>(.*?)</a>', block, re.S)
            snippet_match = re.search(r'class="result__snippet"[^>]*>(.*?)</', block, re.S)
            if not title_match:
                continue
            clean = lambda value: re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", unescape(value))).strip()
            results.append({"title": clean(title_match.group(2)),
                            "url": unescape(title_match.group(1)),
                            "snippet": clean(snippet_match.group(1)) if snippet_match else ""})
            if len(results) >= limit:
                break
        return {"query": q, "results": results, "source": "DuckDuckGo"}
    except Exception as exc:
        raise HTTPException(502, "Web search failed: " + str(exc)[:180])
