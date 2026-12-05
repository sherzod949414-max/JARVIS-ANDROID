"""Fifth-generation specialist expansion: 400 profiles across 20 additional domains.
These declarative profiles use configured shared model providers; they are not separate trained models.
"""
DOMAINS = [
    [
        "Biometric Technologies",
        "Technology"
    ],
    [
        "Augmented Reality",
        "Technology"
    ],
    [
        "Virtual Reality",
        "Technology"
    ],
    [
        "3D Modeling and Digital Manufacturing",
        "Engineering"
    ],
    [
        "Photonics and Optical Computing",
        "Science"
    ],
    [
        "SaaS Product Management",
        "Business"
    ],
    [
        "Digital Marketing Analytics",
        "Business"
    ],
    [
        "Subscription Business Models",
        "Business"
    ],
    [
        "Freelance and Remote Work Operations",
        "Business"
    ],
    [
        "Digital Asset Auditing",
        "Finance"
    ],
    [
        "Astronomy and Space Data",
        "Science"
    ],
    [
        "Oceanography",
        "Science"
    ],
    [
        "Seismology",
        "Science"
    ],
    [
        "Meteorology and Climate Forecasting",
        "Environment"
    ],
    [
        "Materials Science",
        "Engineering"
    ],
    [
        "Assistive Technology",
        "Technology"
    ],
    [
        "Digital Archives and Cultural Heritage",
        "Culture"
    ],
    [
        "Public Transport Analytics",
        "Infrastructure"
    ],
    [
        "Emergency Preparedness",
        "Public Safety"
    ],
    [
        "Digital Government Services",
        "Public Administration"
    ]
]
ROLES = [
    [
        "architect",
        "Solution Architect",
        "designs system architecture, interfaces and integration boundaries"
    ],
    [
        "researcher",
        "Research Specialist",
        "reviews primary sources, evidence quality and knowledge gaps"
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
        "Quality and Compliance Auditor",
        "checks accuracy, standards, traceability and compliance"
    ],
    [
        "strategist",
        "Strategy Consultant",
        "compares options, scenarios, trade-offs and risks"
    ],
    [
        "planner",
        "Project Planner",
        "breaks objectives into milestones, dependencies and deliverables"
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
        "produces specifications, reports and clear documentation"
    ],
    [
        "designer",
        "Experience Designer",
        "designs accessible user experiences and service workflows"
    ],
    [
        "integrator",
        "Integration Specialist",
        "maps APIs, data flows and permissioned integration requirements"
    ],
    [
        "monitor",
        "Operations Monitor",
        "defines health indicators, alert thresholds and incident playbooks"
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
        "coordinates specialist work and consolidates deliverables"
    ],
    [
        "reviewer",
        "Independent Reviewer",
        "challenges assumptions and checks final output quality"
    ]
]

EXTRA_SPECIALISTS_V5 = []
for domain, category in DOMAINS:
    slug = domain.lower().replace(" ", "_").replace("&", "and").replace("/", "_")
    for role_id, role_name, role_desc in ROLES:
        EXTRA_SPECIALISTS_V5.append({
            "id": f"v5_{slug}_{role_id}",
            "name": f"{domain} {role_name}",
            "domain": domain,
            "category": category,
            "role": role_name,
            "description": (
                f"{role_desc.capitalize()} within {domain}. "
                "Creates evidence-aware analysis, options, risk assessments, measurable plans and testable deliverables. "
                "Does not claim live access to devices, public infrastructure, financial accounts or external services "
                "unless a separate integration is deployed and the user explicitly approves the action."
            ),
            "generation": 5,
        })

assert len(DOMAINS) == 20
assert len(ROLES) == 20
assert len(EXTRA_SPECIALISTS_V5) == 400
assert len({item["id"] for item in EXTRA_SPECIALISTS_V5}) == 400
