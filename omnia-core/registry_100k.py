"""Virtual OMNIA profile registry, currently generated from the live specialist catalog (100 capability profiles per specialist).

The registry composes the registered specialist role profiles with 100
capability templates. Profiles are generated on demand; they are not independent
independent models or always-running agents.
"""
from typing import Iterator, Optional
from specialists import SPECIALISTS

CAPABILITIES = [
    "requirements analysis", "source discovery", "source verification", "data classification",
    "data cleaning", "knowledge graph construction", "system architecture", "prototype design",
    "algorithm selection", "model design", "model tuning", "model evaluation",
    "error diagnosis", "risk assessment", "workflow automation", "API integration",
    "software implementation", "code review", "code refactoring", "test planning",
    "automated testing", "performance optimization", "resource optimization", "cost estimation",
    "forecasting", "scenario comparison", "decision analysis", "report generation",
    "data visualization", "document analysis", "document generation", "multilingual translation",
    "speech transcription", "speech synthesis", "image analysis", "video analysis",
    "anomaly detection", "quality assurance", "compliance review", "audit trail generation",
    "permission management", "privacy protection", "backup planning", "recovery planning",
    "version management", "update validation", "safe deployment", "rollback planning",
    "agent coordination", "task delegation", "task prioritization", "parallel execution planning",
    "result synthesis", "independent verification", "human approval routing", "feedback analysis",
    "learning material creation", "technical documentation", "simulation design", "digital twin design",
    "monitoring dashboard design", "alert configuration", "incident response planning", "root cause analysis",
    "reliability measurement", "performance monitoring", "knowledge base curation", "context management",
    "search index design", "semantic search", "user interface design", "accessibility review",
    "mobile experience optimization", "cloud deployment planning", "edge deployment adaptation", "offline mode design",
    "energy optimization", "scaling strategy", "load balancing", "capacity planning",
    "experiment design", "hypothesis evaluation", "research synthesis", "patent discovery",
    "market sizing", "competitor analysis", "pricing analysis", "revenue scenario modeling",
    "budget planning", "supplier evaluation", "inventory optimization", "customer feedback analysis",
    "contract clause extraction", "regulatory monitoring", "risk register maintenance", "policy validation",
    "geospatial analysis", "time-series analysis", "graph data analysis", "recommendation generation"
]

def profile_count() -> int:
    return len(SPECIALISTS) * len(CAPABILITIES)

def iter_profiles(q: Optional[str] = None, category: Optional[str] = None) -> Iterator[dict]:
    needle = (q or "").casefold()
    cat = (category or "").casefold()
    for specialist_index, specialist in enumerate(SPECIALISTS):
        for capability_index, capability in enumerate(CAPABILITIES):
            row_id = specialist_index * len(CAPABILITIES) + capability_index + 1
            row = {
                "id": f"OMNIA-{row_id:06d}",
                "specialist_id": specialist["id"],
                "name": f'{specialist["name"]} — {capability}',
                "domain": specialist["domain"],
                "category": specialist["category"],
                "role": specialist["role"],
                "capability": capability,
                "description": (
                    f'{specialist["description"]} Capability focus: {capability}. '
                    "This is a declarative profile routed through configured OMNIA models; "
                    "it is not a separately trained or continuously running agent."
                ),
                "status": "profile_template"
            }
            if cat and row["category"].casefold() != cat:
                continue
            if needle and needle not in " ".join(str(v) for v in row.values()).casefold():
                continue
            yield row

def list_profiles(offset: int = 0, limit: int = 100,
                  q: Optional[str] = None, category: Optional[str] = None) -> dict:
    offset = max(0, offset)
    limit = max(1, min(limit, 500))
    total = 0
    page = []
    for row in iter_profiles(q=q, category=category):
        if total >= offset and len(page) < limit:
            page.append(row)
        total += 1
    return {"total": total, "offset": offset, "limit": limit, "profiles": page}
