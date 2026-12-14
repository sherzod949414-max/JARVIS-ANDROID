"""Generated directory of OMNIA specialist role profiles.
These are role configurations routed through configured model providers, not separate trained models.
"""
DOMAINS = [["AI Engineering","AI Platform"],["Machine Learning","AI Platform"],["Deep Learning","AI Platform"],["Natural Language Processing","AI Platform"],["Computer Vision","AI Platform"],["Speech Technology","AI Platform"],["Data Science","Data"],["Data Engineering","Data"],["Analytics","Data"],["Statistics","Science"],["Cyber Defense","Security"],["Cloud Security","Security"],["Application Security","Security"],["Digital Forensics","Security"],["Privacy Engineering","Security"],["Network Engineering","Infrastructure"],["Cloud Architecture","Infrastructure"],["DevOps","Development"],["Site Reliability","Infrastructure"],["Backend Engineering","Development"],["Frontend Engineering","Development"],["Android Development","Development"],["iOS Development","Development"],["Game Development","Development"],["QA Engineering","Development"],["Database Engineering","Data"],["UX Design","Creative"],["Product Design","Creative"],["Graphic Design","Creative"],["Video Production","Media"],["Audio Engineering","Media"],["Writing and Publishing","Media"],["Marketing","Business"],["Sales Operations","Business"],["Business Strategy","Business"],["Finance","Finance"],["Accounting","Finance"],["Risk Management","Finance"],["Economics","Finance"],["Legal Operations","Productivity"],["Education","Learning"],["Language Learning","Learning"],["Scientific Research","Science"],["Physics","Science"],["Chemistry","Science"],["Biology","Science"],["Environmental Science","Science"],["Mechanical Engineering","Engineering"],["Electrical Engineering","Engineering"],["Robotics","Engineering"]]
ROLES = [["architect","Solution Architect","designs robust system architectures and integration boundaries"],["researcher","Research Specialist","reviews evidence, compares sources and documents uncertainty"],["analyst","Analyst","structures data, evaluates options and explains findings"],["engineer","Implementation Engineer","translates requirements into implementable technical plans"],["developer","Developer","designs, writes and reviews maintainable software or workflows"],["auditor","Quality Auditor","checks compliance, correctness, completeness and traceability"],["strategist","Strategy Consultant","compares scenarios, trade-offs, risks and long-term outcomes"],["planner","Project Planner","breaks goals into milestones, dependencies and measurable tasks"],["optimizer","Optimization Specialist","finds bottlenecks and proposes measurable improvements"],["tester","Test Engineer","creates test cases, validates expected behavior and reports defects"],["educator","Technical Educator","explains concepts, creates exercises and adapts learning paths"],["writer","Technical Writer","creates clear specifications, reports and user documentation"],["designer","Experience Designer","designs accessible user journeys, interfaces and interaction patterns"],["integrator","Integration Specialist","connects systems through documented APIs and permissioned workflows"],["monitor","Operations Monitor","defines health metrics, alerts and incident triage procedures"],["security","Security Specialist","applies defensive controls, threat modeling and risk reduction"],["modeler","Simulation Specialist","builds assumptions-based models and compares possible outcomes"],["advisor","Domain Advisor","provides domain-specific guidance and highlights limits and assumptions"],["coordinator","Workflow Coordinator","coordinates specialist tasks and consolidates verified deliverables"],["reviewer","Independent Reviewer","challenges assumptions and independently checks final outputs"]]
SPECIALISTS = []
for domain, category in DOMAINS:
    for role_id, role_name, role_desc in ROLES:
        slug = domain.lower().replace(" ", "_").replace("&", "and")
        SPECIALISTS.append({
            "id": f"{slug}_{role_id}",
            "name": f"{domain} {role_name}",
            "domain": domain,
            "category": category,
            "role": role_name,
            "description": f"{role_desc.capitalize()} within {domain}. Works with OMNIA CORE, states assumptions, produces verifiable deliverables, and requests approval before external or high-impact actions."
        })

from specialists_expansion import EXTRA_SPECIALISTS
from specialists_pro import NEW_SPECIALISTS
from knowledge_specialists import KNOWLEDGE_SPECIALISTS
from frontier_specialists import FRONTIER_SPECIALISTS
from specialists_expansion_v4 import EXTRA_SPECIALISTS_V4
from specialists_expansion_v5 import EXTRA_SPECIALISTS_V5
from specialists_expansion_v6 import EXTRA_SPECIALISTS_V6
from specialists_expansion_v7 import EXTRA_SPECIALISTS_V7
from specialists_expansion_v8 import EXTRA_SPECIALISTS_V8
from specialists_expansion_v9 import EXTRA_SPECIALISTS_V9
from specialists_expansion_v10 import EXTRA_SPECIALISTS_V10
from specialists_expansion_v11 import EXTRA_SPECIALISTS_V11

SPECIALISTS.extend(EXTRA_SPECIALISTS)
SPECIALISTS.extend(NEW_SPECIALISTS)
SPECIALISTS.extend(KNOWLEDGE_SPECIALISTS)
SPECIALISTS.extend(FRONTIER_SPECIALISTS)
SPECIALISTS.extend(EXTRA_SPECIALISTS_V4)
SPECIALISTS.extend(EXTRA_SPECIALISTS_V5)
SPECIALISTS.extend(EXTRA_SPECIALISTS_V6)
SPECIALISTS.extend(EXTRA_SPECIALISTS_V7)
SPECIALISTS.extend(EXTRA_SPECIALISTS_V8)
SPECIALISTS.extend(EXTRA_SPECIALISTS_V9)
SPECIALISTS.extend(EXTRA_SPECIALISTS_V10)
SPECIALISTS.extend(EXTRA_SPECIALISTS_V11)

assert len(SPECIALISTS) == 4981
assert len({item["id"] for item in SPECIALISTS}) == 4981
