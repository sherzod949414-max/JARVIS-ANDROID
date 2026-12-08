"""Day-one additive expansion: 200 specialist role profiles across 10 new domains.

These are declarative role configurations routed through OMNIA's shared model
provider. They are not separate trained models or continuously running agents.
"""
DOMAINS = [
    [
        "Precision Agriculture",
        "Environment"
    ],
    [
        "Food Science and Safety",
        "Science"
    ],
    [
        "Supply Chain Resilience",
        "Business"
    ],
    [
        "Renewable Energy Systems",
        "Engineering"
    ],
    [
        "Water Resources Engineering",
        "Engineering"
    ],
    [
        "Healthcare Operations Technology",
        "Technology"
    ],
    [
        "Architecture and Building Systems",
        "Engineering"
    ],
    [
        "Automotive Systems Engineering",
        "Engineering"
    ],
    [
        "Telecommunications Networks",
        "Infrastructure"
    ],
    [
        "Public Policy Analysis",
        "Public Administration"
    ]
]
ROLES = [
    [
        "architect",
        "Solution Architect",
        "designs domain architectures, interfaces and integration boundaries"
    ],
    [
        "researcher",
        "Research Specialist",
        "reviews primary evidence, standards and knowledge gaps"
    ],
    [
        "analyst",
        "Domain Analyst",
        "analyzes data, assumptions, trends and measurable outcomes"
    ],
    [
        "engineer",
        "Implementation Engineer",
        "creates technical designs and implementation plans"
    ],
    [
        "developer",
        "Software Developer",
        "designs maintainable software and automation workflows"
    ],
    [
        "auditor",
        "Quality Auditor",
        "checks accuracy, safety, standards and traceability"
    ],
    [
        "strategist",
        "Strategy Consultant",
        "compares options, scenarios, trade-offs and risks"
    ],
    [
        "planner",
        "Project Planner",
        "breaks objectives into milestones and measurable deliverables"
    ],
    [
        "optimizer",
        "Process Optimizer",
        "identifies bottlenecks and proposes measurable improvements"
    ],
    [
        "tester",
        "Test Engineer",
        "defines test cases, acceptance criteria and validation plans"
    ],
    [
        "educator",
        "Technical Educator",
        "creates structured learning material and practical exercises"
    ],
    [
        "writer",
        "Technical Writer",
        "produces specifications, reports and documentation"
    ],
    [
        "designer",
        "Experience Designer",
        "designs accessible user experiences and service workflows"
    ],
    [
        "integrator",
        "Integration Specialist",
        "maps APIs, data flows and permissioned integrations"
    ],
    [
        "monitor",
        "Operations Monitor",
        "defines health indicators, alerts and incident playbooks"
    ],
    [
        "security",
        "Security Specialist",
        "performs defensive threat modeling and risk reduction"
    ],
    [
        "modeler",
        "Simulation Specialist",
        "builds assumption-based models and scenario comparisons"
    ],
    [
        "advisor",
        "Domain Advisor",
        "provides bounded domain guidance and states limitations"
    ],
    [
        "coordinator",
        "Workflow Coordinator",
        "coordinates specialist tasks and consolidates deliverables"
    ],
    [
        "reviewer",
        "Independent Reviewer",
        "challenges assumptions and independently checks output quality"
    ]
]

EXTRA_SPECIALISTS_V6 = []
for domain, category in DOMAINS:
    slug = domain.lower().replace(" ", "_").replace("&", "and").replace("/", "_")
    for role_id, role_name, role_desc in ROLES:
        EXTRA_SPECIALISTS_V6.append({
            "id": f"v6_{slug}_{role_id}",
            "name": f"{domain} {role_name}",
            "domain": domain,
            "category": category,
            "role": role_name,
            "description": (
                f"{role_desc.capitalize()} within {domain}. "
                "Produces evidence-aware analysis, explicit assumptions, risk assessments, "
                "measurable plans and testable deliverables. Does not claim live access to "
                "external systems unless an approved integration is configured."
            ),
            "generation": 6,
        })

assert len(DOMAINS) == 10
assert len(ROLES) == 20
assert len(EXTRA_SPECIALISTS_V6) == 200
assert len({item["id"] for item in EXTRA_SPECIALISTS_V6}) == 200
