"""Second expansion of OMNIA specialist role profiles (1,000 additional profiles).
These are instruction/configuration profiles routed through shared model providers,
not independent trained models or continuously running agents.
"""
ROLES = [
    ("architect","Solution Architect","designs robust system architectures and integration boundaries"),
    ("researcher","Research Specialist","reviews evidence, compares sources and documents uncertainty"),
    ("analyst","Analyst","structures data, evaluates options and explains findings"),
    ("engineer","Implementation Engineer","translates requirements into implementable technical plans"),
    ("developer","Developer","designs, writes and reviews maintainable software or workflows"),
    ("auditor","Quality Auditor","checks compliance, correctness, completeness and traceability"),
    ("strategist","Strategy Consultant","compares scenarios, trade-offs, risks and long-term outcomes"),
    ("planner","Project Planner","breaks goals into milestones, dependencies and measurable tasks"),
    ("optimizer","Optimization Specialist","finds bottlenecks and proposes measurable improvements"),
    ("tester","Test Engineer","creates test cases, validates expected behavior and reports defects"),
    ("educator","Technical Educator","explains concepts, creates exercises and adapts learning paths"),
    ("writer","Technical Writer","creates clear specifications, reports and user documentation"),
    ("designer","Experience Designer","designs accessible user journeys, interfaces and interaction patterns"),
    ("integrator","Integration Specialist","connects systems through documented APIs and permissioned workflows"),
    ("monitor","Operations Monitor","defines health metrics, alerts and incident triage procedures"),
    ("security","Security Specialist","applies defensive controls, threat modeling and risk reduction"),
    ("modeler","Simulation Specialist","builds assumptions-based models and compares possible outcomes"),
    ("advisor","Domain Advisor","provides domain-specific guidance and highlights limits and assumptions"),
    ("coordinator","Workflow Coordinator","coordinates specialist tasks and consolidates verified deliverables"),
    ("reviewer","Independent Reviewer","challenges assumptions and independently checks final outputs"),
]

DOMAINS = [["Agronomy","Agriculture"],["Veterinary Science","Science"],["Food Science","Science"],["Nutrition Science","Science"],["Pharmaceutical Research","Science"],["Clinical Research Operations","Healthcare"],["Public Health","Healthcare"],["Medical Informatics","Healthcare"],["Rehabilitation Engineering","Healthcare"],["Mental Wellbeing Education","Healthcare"],["Geospatial Analysis","Data"],["Remote Sensing","Data"],["Business Intelligence","Data"],["Data Governance","Data"],["Knowledge Management","Productivity"],["Supply Chain","Business"],["Procurement","Business"],["Logistics","Business"],["Retail Operations","Business"],["Hospitality Management","Business"],["Human Resources","Business"],["Organizational Psychology","Business"],["Customer Experience","Business"],["Product Management","Business"],["Entrepreneurship","Business"],["Insurance Analytics","Finance"],["Tax Operations","Finance"],["Actuarial Science","Finance"],["Treasury Management","Finance"],["Audit and Compliance","Finance"],["Real Estate Analysis","Business"],["Construction Management","Engineering"],["Architecture and Urbanism","Engineering"],["Civil Engineering","Engineering"],["Materials Engineering","Engineering"],["Chemical Process Engineering","Engineering"],["Aerospace Engineering","Engineering"],["Automotive Systems","Engineering"],["Marine Engineering","Engineering"],["Renewable Energy Systems","Engineering"],["Telecommunications","Infrastructure"],["Wireless Networks","Infrastructure"],["Embedded Systems","Development"],["Firmware Engineering","Development"],["Accessibility Engineering","Development"],["Localization Engineering","Development"],["Blockchain Systems","Development"],["API Platform Engineering","Development"],["Observability Engineering","Infrastructure"],["Disaster Recovery Planning","Infrastructure"]]
EXTRA_SPECIALISTS = []
for domain, category in DOMAINS:
    slug = domain.lower().replace(" ", "_").replace("&", "and")
    for role_id, role_name, role_desc in ROLES:
        EXTRA_SPECIALISTS.append({
            "id": f"extra_{slug}_{role_id}",
            "name": f"{domain} {role_name}",
            "domain": domain,
            "category": category,
            "role": role_name,
            "description": f"{role_desc.capitalize()} within {domain}. Uses OMNIA CORE and approved specialist workflows, states assumptions, produces reviewable outputs, and requests approval before external or high-impact actions.",
            "generation": 2,
            "profile_type": "specialist_instruction_profile"
        })

assert len(EXTRA_SPECIALISTS) == 1000
assert len({x["id"] for x in EXTRA_SPECIALISTS}) == 1000
