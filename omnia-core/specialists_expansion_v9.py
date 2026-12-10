"""Day-four additive expansion: 200 more specialist profiles across 10 domains.
These are role configurations using the shared configured model provider.
"""
from specialists_expansion_v6 import ROLES

DOMAINS_V9 = [
    ["Urban Planning and Smart Cities", "Engineering"],
    ["Water Resources and Environmental Management", "Science"],
    ["Supply Chain and Procurement", "Business"],
    ["Human Resources and Talent Development", "Business"],
    ["Public Administration and Policy", "Public Services"],
    ["Tourism and Hospitality Operations", "Business"],
    ["Food Science and Food Safety", "Science"],
    ["Telecommunications and 5G Networks", "Infrastructure"],
    ["Automotive Engineering and EV Systems", "Engineering"],
    ["Accessibility and Inclusive Design", "Creative"],
]

EXTRA_SPECIALISTS_V9 = []
for domain, category in DOMAINS_V9:
    slug = domain.lower().replace(" ", "_").replace("&", "and").replace("/", "_")
    for role_id, role_name, role_desc in ROLES:
        EXTRA_SPECIALISTS_V9.append({
            "id": f"v9_{slug}_{role_id}",
            "name": f"{domain} {role_name}",
            "domain": domain,
            "category": category,
            "role": role_name,
            "description": (
                f"{role_desc.capitalize()} within {domain}. "
                "Uses evidence-aware reasoning, explains assumptions, "
                "identifies risks and creates practical, testable deliverables. "
                "Uses OMNIA's shared provider and approved knowledge sources."
            ),
            "generation": 9,
        })

assert len(DOMAINS_V9) == 10
assert len(EXTRA_SPECIALISTS_V9) == 200
assert len({item["id"] for item in EXTRA_SPECIALISTS_V9}) == 200
