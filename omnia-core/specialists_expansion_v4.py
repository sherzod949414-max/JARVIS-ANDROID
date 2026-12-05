"""Third expansion: 600 focused OMNIA specialist role profiles across 30 domains.
Profiles are declarative role configurations routed through shared configured model providers.
They are not separately trained models, autonomous processes, or proof that external integrations exist.
"""
DOMAINS = [
    [
        "FinTech",
        "Finance"
    ],
    [
        "Investment Research",
        "Finance"
    ],
    [
        "Accounting Operations",
        "Finance"
    ],
    [
        "Tax Analysis",
        "Finance"
    ],
    [
        "E-commerce Operations",
        "Business"
    ],
    [
        "Business Process Automation",
        "Business"
    ],
    [
        "Robotics Engineering",
        "Engineering"
    ],
    [
        "Internet of Things",
        "Engineering"
    ],
    [
        "Quantum Computing",
        "Science"
    ],
    [
        "Semiconductor and Chip Design",
        "Engineering"
    ],
    [
        "Telecommunications 5G and 6G",
        "Infrastructure"
    ],
    [
        "Cloud Infrastructure",
        "Infrastructure"
    ],
    [
        "Medical Imaging Analysis",
        "Healthcare"
    ],
    [
        "Genomics and Bioinformatics",
        "Science"
    ],
    [
        "Drug Discovery Research",
        "Science"
    ],
    [
        "Epidemiological Modeling",
        "Healthcare"
    ],
    [
        "Medical Device Engineering",
        "Engineering"
    ],
    [
        "Neurotechnology",
        "Science"
    ],
    [
        "Personalized AI Education",
        "Learning"
    ],
    [
        "Language Teaching and Translation",
        "Learning"
    ],
    [
        "Wellbeing Education",
        "Learning"
    ],
    [
        "Career Development",
        "Productivity"
    ],
    [
        "Academic Writing and Research",
        "Research"
    ],
    [
        "Smart Manufacturing",
        "Engineering"
    ],
    [
        "Construction and BIM",
        "Engineering"
    ],
    [
        "Supply Chain and Logistics",
        "Business"
    ],
    [
        "Energy Systems and Grids",
        "Engineering"
    ],
    [
        "Renewable Energy",
        "Engineering"
    ],
    [
        "Smart Agriculture",
        "Agriculture"
    ],
    [
        "Water Resources and Environmental Monitoring",
        "Environment"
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

EXTRA_SPECIALISTS_V4 = []
for domain, category in DOMAINS:
    slug = domain.lower().replace(" ", "_").replace("&", "and").replace("/", "_")
    for role_id, role_name, role_desc in ROLES:
        EXTRA_SPECIALISTS_V4.append({
            "id": f"v4_{slug}_{role_id}",
            "name": f"{domain} {role_name}",
            "domain": domain,
            "category": category,
            "role": role_name,
            "description": (
                f"{role_desc.capitalize()} within {domain}. "
                "Produces source-aware analysis, assumptions, risks, measurable plans and testable deliverables. "
                "Does not execute financial transactions, diagnose patients, conduct physical experiments, "
                "control infrastructure or access external accounts without separately implemented integrations "
                "and explicit user approval."
            ),
            "generation": 4,
        })

assert len(DOMAINS) == 30
assert len(ROLES) == 20
assert len(EXTRA_SPECIALISTS_V4) == 600
assert len({item["id"] for item in EXTRA_SPECIALISTS_V4}) == 600
