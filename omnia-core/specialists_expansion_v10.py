"""Generation ten: 1,000 additional specialist profiles in 50 new domains.
Profiles are reusable role configurations routed through OMNIA's shared provider.
They are not separate trained models or always-on independent agents.
"""
from specialists_expansion_v6 import ROLES

DOMAINS_V10 = [
    [
        "Geospatial Intelligence and GIS",
        "Science"
    ],
    [
        "Geology and Earth Observation",
        "Science"
    ],
    [
        "Astronomy and Space Systems",
        "Science"
    ],
    [
        "Materials Science and Nanotechnology",
        "Engineering"
    ],
    [
        "Semiconductor Design and Manufacturing",
        "Engineering"
    ],
    [
        "Industrial Automation and Control",
        "Engineering"
    ],
    [
        "Civil Infrastructure and Transport",
        "Engineering"
    ],
    [
        "Railway Systems and Operations",
        "Infrastructure"
    ],
    [
        "Aviation Safety and Operations",
        "Infrastructure"
    ],
    [
        "Maritime Systems and Port Logistics",
        "Infrastructure"
    ],
    [
        "Disaster Risk Reduction and Emergency Management",
        "Public Services"
    ],
    [
        "Climate Adaptation and Resilience",
        "Environment"
    ],
    [
        "Biodiversity and Conservation",
        "Environment"
    ],
    [
        "Circular Economy and Recycling",
        "Environment"
    ],
    [
        "Carbon Accounting and Sustainability",
        "Business"
    ],
    [
        "Energy Markets and Grid Operations",
        "Energy"
    ],
    [
        "Battery Technology and Storage",
        "Engineering"
    ],
    [
        "Nuclear Engineering and Safety",
        "Engineering"
    ],
    [
        "Biotechnology and Bioinformatics",
        "Science"
    ],
    [
        "Genomics and Precision Biology",
        "Science"
    ],
    [
        "Pharmaceutical Research Operations",
        "Science"
    ],
    [
        "Medical Imaging Technology",
        "Technology"
    ],
    [
        "Clinical Data and Health Informatics",
        "Technology"
    ],
    [
        "Rehabilitation and Assistive Technology",
        "Technology"
    ],
    [
        "Mental Health Services Design",
        "Public Services"
    ],
    [
        "Epidemiology and Public Health",
        "Science"
    ],
    [
        "Medical Device Engineering",
        "Engineering"
    ],
    [
        "Veterinary Science and Animal Health",
        "Science"
    ],
    [
        "Dairy Science and Processing",
        "Science"
    ],
    [
        "Agricultural Robotics and Automation",
        "Engineering"
    ],
    [
        "Forestry and Land Management",
        "Environment"
    ],
    [
        "Fisheries and Aquaculture",
        "Environment"
    ],
    [
        "Mining Engineering and Mine Safety",
        "Engineering"
    ],
    [
        "Construction Project Controls",
        "Engineering"
    ],
    [
        "Real Estate Analytics and Valuation",
        "Business"
    ],
    [
        "Insurance Operations and Actuarial Science",
        "Finance"
    ],
    [
        "Banking Technology and Payments",
        "Finance"
    ],
    [
        "Tax Policy and Compliance",
        "Finance"
    ],
    [
        "Corporate Governance and Ethics",
        "Business"
    ],
    [
        "Entrepreneurship and Startup Operations",
        "Business"
    ],
    [
        "Customer Experience and Service Design",
        "Business"
    ],
    [
        "E-commerce Operations and Merchandising",
        "Business"
    ],
    [
        "Human Factors and Ergonomics",
        "Science"
    ],
    [
        "Technical Standards and Certification",
        "Engineering"
    ],
    [
        "Language Technology and Localization",
        "Learning"
    ],
    [
        "Digital Humanities and Archival Science",
        "Learning"
    ],
    [
        "Journalism and Media Verification",
        "Media"
    ],
    [
        "Music Technology and Acoustics",
        "Media"
    ],
    [
        "Sports Science and Performance Analytics",
        "Science"
    ],
    [
        "Child Development and Learning Support",
        "Learning"
    ]
]

EXTRA_SPECIALISTS_V10 = []
for domain, category in DOMAINS_V10:
    slug = domain.lower().replace(" ", "_").replace("&", "and").replace("/", "_")
    for role_id, role_name, role_desc in ROLES:
        EXTRA_SPECIALISTS_V10.append({
            "id": f"v10_{slug}_{role_id}",
            "name": f"{domain} {role_name}",
            "domain": domain,
            "category": category,
            "role": role_name,
            "description": (
                f"{role_desc.capitalize()} within {domain}. "
                "Uses evidence-aware reasoning, states assumptions and uncertainty, "
                "identifies safety and operational risks, and produces practical, "
                "testable deliverables in clear Uzbek when the user writes in Uzbek."
            ),
            "generation": 10,
        })

assert len(DOMAINS_V10) == 50
assert len(ROLES) == 20
assert len(EXTRA_SPECIALISTS_V10) == 1000
assert len({item["id"] for item in EXTRA_SPECIALISTS_V10}) == 1000
