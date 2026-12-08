"""Day-two additive expansion: 200 specialist role profiles across 10 new domains.

Profiles are declarative role configurations routed through OMNIA's shared
model provider; they are not separate trained models or always-on agents.
"""
from specialists_expansion_v6 import ROLES

DOMAINS_V7 = [
    ["Mining and Geoscience", "Engineering"],
    ["Maritime and Port Operations", "Infrastructure"],
    ["Aviation and Aerospace Systems", "Engineering"],
    ["Retail and E-commerce Operations", "Business"],
    ["Hospitality and Tourism Management", "Business"],
    ["Insurance and Actuarial Science", "Finance"],
    ["Human Resources and Workforce", "Business"],
    ["Digital Accessibility", "Technology"],
    ["Disaster Risk and Emergency Management", "Public Administration"],
    ["Cultural Heritage and Museums", "Culture"],
]

EXTRA_SPECIALISTS_V7 = []
for domain, category in DOMAINS_V7:
    slug = domain.lower().replace(" ", "_").replace("&", "and").replace("/", "_")
    for role_id, role_name, role_desc in ROLES:
        EXTRA_SPECIALISTS_V7.append({
            "id": f"v7_{slug}_{role_id}",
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
            "generation": 7,
        })

assert len(DOMAINS_V7) == 10
assert len(ROLES) == 20
assert len(EXTRA_SPECIALISTS_V7) == 200
assert len({item["id"] for item in EXTRA_SPECIALISTS_V7}) == 200
