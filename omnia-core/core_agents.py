"""Deterministic, permission-aware runtime helpers for OMNIA's core system agents.

These agents are software components, not separate trained models. They provide
bounded planning, routing, verification, safety checks, recovery guidance and
operational estimates around the configured model provider.
"""
from __future__ import annotations

import re
from typing import Iterable

CORE_SYSTEM_AGENTS = [
    {"id":"chief_orchestrator","name":"Chief Orchestrator","status":"active","purpose":"Coordinates specialist analysis and returns a consolidated result."},
    {"id":"task_planner","name":"Task Planner","status":"active","purpose":"Breaks requests into ordered, dependency-aware steps."},
    {"id":"agent_router","name":"Agent Router","status":"active","purpose":"Ranks configured core agents and specialist profiles by task keywords."},
    {"id":"verifier","name":"Verifier","status":"active","purpose":"Checks output completeness, uncertainty and source traceability."},
    {"id":"memory_manager","name":"Memory Manager","status":"active","purpose":"Provides privacy-aware memory search and retention controls through existing memory APIs."},
    {"id":"security_guardian","name":"Security Guardian","status":"active","purpose":"Flags sensitive and irreversible actions for explicit approval; blocks unsafe cyber requests."},
    {"id":"recovery_agent","name":"Recovery Agent","status":"active","purpose":"Produces bounded retry and fallback guidance; never retries unsafe side effects."},
    {"id":"cost_optimizer","name":"Cost Optimizer","status":"active","purpose":"Estimates token usage and recommends bounded model-call budgets."},
    {"id":"monitoring_agent","name":"Monitoring Agent","status":"active","purpose":"Reports configured provider, catalog and concurrency health."},
    {"id":"self_builder","name":"Self Builder","status":"guarded","purpose":"Creates declarative module specifications and test plans; cannot execute generated code."},
]

KEYWORDS = {
    "coding": ("code","program","bug","android","app","api","server","database","python","kotlin","build"),
    "cyber": ("security","cyber","vulnerability","audit","malware","network","privacy","xavfsizlik"),
    "business": ("business","biznes","marketing","sales","customer","startup","bozor"),
    "finance": ("finance","money","budget","cost","invest","moliya","hisob"),
    "research": ("research","source","evidence","study","ilmiy","tadqiqot"),
    "planner": ("plan","schedule","roadmap","task","reja","loyiha"),
    "data": ("data","dataset","statistics","chart","analytics","ma'lumot"),
    "translator": ("translate","translation","language","tarjima","til"),
    "creative": ("design","image","video","audio","write","creative","dizayn"),
    "memory": ("remember","memory","note","eslab","xotira"),
}

SENSITIVE_PATTERNS = (
    r"\b(pay|purchase|buy|send|delete|transfer|trade|withdraw|publish)\b",
    r"\b(password|api key|secret|credential|account setting)\b",
    r"\b(to'lov|sotib ol|yubor|o'chir|pul o'tkaz|savdo qil)\b",
)
BLOCKED_CYBER_PATTERNS = (
    r"\b(steal credentials|credential theft|deploy ransomware|keylogger|"
    r"evade detection|persistence|unauthorized access)\b",
)

def plan_task(task: str) -> dict:
    text = re.sub(r"\s+", " ", task.strip())
    chunks = [p.strip(" .;") for p in re.split(r"(?<=[.!?])\s+|\s+(?:then|and then|keyin)\s+", text, flags=re.I) if p.strip(" .;")]
    if len(chunks) < 2:
        chunks = [f"Talab va natijani aniqlash: {text[:240]}",
                  "Kerakli mutaxassis va manbalarni tanlash",
                  "Ishni bajarish va oraliq natijani tekshirish",
                  "Yakuniy natijani tekshirish va foydalanuvchiga topshirish"]
    steps = [{"step":i+1,"task":part[:500],"requires_approval":False} for i,part in enumerate(chunks[:12])]
    steps[-1]["task"] = steps[-1]["task"] + ("; natijani mustaqil tekshirish" if "tekshir" not in steps[-1]["task"].lower() else "")
    return {"agent":"task_planner","steps":steps,"step_count":len(steps),"execution":"plan_only"}

def route_task(task: str, agents: dict, specialists: Iterable[dict], limit: int=6) -> dict:
    text = task.casefold()
    scored=[]
    for aid, description in agents.items():
        words=KEYWORDS.get(aid, ())
        score=sum(1 for word in words if word in text)
        if score:
            scored.append({"id":aid,"name":aid.replace("_"," ").title(),"score":score,"kind":"core"})
    for item in specialists:
        domain=str(item.get("domain","")).casefold()
        role=str(item.get("role","")).casefold()
        name=str(item.get("name","")).casefold()
        tokens=set(re.findall(r"[a-z0-9']{4,}", text))
        score=sum(1 for token in tokens if token in domain or token in role or token in name)
        if score:
            scored.append({"id":item["id"],"name":item["name"],"score":score,"kind":"specialist"})
    scored.sort(key=lambda x:(-x["score"],x["kind"],x["id"]))
    if not scored:
        scored=[{"id":"general","name":"General","score":1,"kind":"core"}]
    return {"agent":"agent_router","routes":scored[:max(1,min(limit,12))],"routing":"keyword_ranked_suggestions","automatic_execution":False}

def verify_output(output: str, require_sources: bool=False) -> dict:
    value=output.strip()
    urls=re.findall(r"https?://[^\s)\]]+",value)
    checks={"non_empty":bool(value),"has_uncertainty_language":bool(re.search(r"\b(uncertain|unknown|assumption|taxmin|noaniq|tekshirish kerak)\b",value,re.I)),
            "has_source_urls":bool(urls),"length_chars":len(value)}
    issues=[]
    if not value: issues.append("Output is empty")
    if require_sources and not urls: issues.append("Source URLs required but none were found")
    if len(value)<80: issues.append("Output may be too brief for a reliable deliverable")
    return {"agent":"verifier","status":"needs_review" if issues else "checks_passed","checks":checks,"issues":issues,
            "note":"Automated checks cannot prove factual correctness; human/source review may still be needed."}

def security_check(task: str) -> dict:
    text=task.casefold()
    blocked=any(re.search(p,text,re.I) for p in BLOCKED_CYBER_PATTERNS)
    approval=any(re.search(p,text,re.I) for p in SENSITIVE_PATTERNS)
    return {"agent":"security_guardian","decision":"blocked" if blocked else ("approval_required" if approval else "allow_analysis"),
            "requires_explicit_approval":approval and not blocked,
            "reason":"Potentially harmful cyber request." if blocked else ("Potential external, financial, account or destructive action; obtain explicit approval before acting." if approval else "No high-impact action keyword detected."),
            "execution":"never_performed"}

def estimate_budget(prompt: str, requested_calls: int=1) -> dict:
    calls=max(1,min(int(requested_calls),4))
    estimated_tokens=max(1,(len(prompt)+3)//4)
    return {"agent":"cost_optimizer","estimated_input_tokens_per_call":estimated_tokens,
            "call_budget":calls,"estimated_input_tokens_total":estimated_tokens*calls,
            "max_parallel_calls":4,"recommendation":"Use the smallest capable model and cap parallel specialist calls at four.",
            "estimate_only":True}

def recovery_guidance(failed_operation: str, attempt: int=1, side_effecting: bool=False) -> dict:
    attempt=max(1,min(int(attempt),3))
    if side_effecting:
        return {"agent":"recovery_agent","action":"stop_and_request_review","retry":False,
                "reason":"Do not automatically repeat a potentially side-effecting operation."}
    return {"agent":"recovery_agent","action":"retry_with_backoff" if attempt<3 else "use_fallback_or_escalate",
            "retry":attempt<3,"next_attempt":attempt+1 if attempt<3 else None,
            "reason":"Retry only bounded, idempotent work; preserve the original error for diagnostics.",
            "failed_operation":failed_operation[:160]}

def module_spec(name: str, description: str, category: str="Custom") -> dict:
    slug=re.sub(r"[^a-z0-9]+","_",name.casefold()).strip("_")[:32]
    if len(slug)<3: raise ValueError("Module name must produce an ID of at least three characters")
    return {"agent":"self_builder","manifest":{"id":slug,"name":name[:80],"category":category[:40],
            "description":description[:500],"version":"0.1.0","permissions":[],"entrypoint":None},
            "test_plan":["Validate manifest schema","Check permission declarations","Run isolated unit tests",
                         "Review security and resource limits","Require maintainer approval before activation"],
            "execution":"declarative_proposal_only","generated_code_execution":False}
