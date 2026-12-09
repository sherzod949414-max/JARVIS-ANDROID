"""Day-three additive expansion: 200 specialist role profiles across 10 new domains.

Profiles are declarative role configurations routed through OMNIA's shared
model provider; they are not separate trained models or always-running agents.
"""
from specialists_expansion_v6 import ROLES

DOMAINS_V8 = [
    ["Pharmaceutical Manufacturing and Quality", "Science"],
    ["Clinical Research Operations", "Healthcare"],
    ["Mental Health Services", "Healthcare"],
    ["Banking and Digital Payments", "Finance"],
    ["Cybersecurity Governance and Privacy", "Security"],
    ["Construction Project Delivery", "Engineering"],
    ["Logistics and Fleet Management", "Infrastructure"],
    ["Energy Markets and Grid Operations", "Energy"],
    ["Legal Research and Regulatory Compliance", "Legal"],
    ["Agricultural Machinery and Irrigation", "Engineering"],
]

EXTRA_SPECIALISTS_V8 = []
for domain, category in DOMAINS_V8:
    slug = domain.lower().replace(" ", "_").replace("&", "and").replace("/", "_")
    for role_id, role_name, role_desc in ROLES:
        EXTRA_SPECIALISTS_V8.append({
            "id": f"v8_{slug}_{role_id}",
            "name": f"{domain} {role_name}",
            "domain": domain,
            "category": category,
            "role": role_name,
            "description": (
                f"{role_desc.capitalize()} within {domain}. "
                "Produces evidence-aware analysis, explicit assumptions, "
                "risk assessments, measurable plans and testable deliverables. "
                "Does not claim live access to external systems unless an "
                "approved integration is configured."
            ),
            "generation": 8,
        })

assert len(DOMAINS_V8) == 10
assert len(ROLES) == 20
assert len(EXTRA_SPECIALISTS_V8) == 200
assert len({item["id"] for item in EXTRA_SPECIALISTS_V8}) == 200
