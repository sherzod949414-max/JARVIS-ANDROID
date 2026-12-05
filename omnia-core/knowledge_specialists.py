"""Forty specialist profiles dedicated to internet research and knowledge curation."""
GROUPS = [
    ("Internet Research", "Research", [
        ("web_researcher", "Web Researcher", "Finds relevant web sources and records source metadata."),
        ("deep_researcher", "Deep Research Agent", "Conducts structured multi-source research and identifies evidence gaps."),
        ("news_monitor", "News Monitor", "Tracks current reporting and distinguishes publication dates from event dates."),
        ("scientific_researcher", "Scientific Researcher", "Finds scientific publications and research evidence."),
        ("academic_paper_analyst", "Academic Paper Analyst", "Analyzes paper methods, limitations, results and citations."),
        ("documentation_finder", "Official Documentation Finder", "Prioritizes official manuals, standards and primary documentation."),
        ("multilingual_researcher", "Multilingual Researcher", "Searches across languages and preserves original source links."),
        ("public_data_researcher", "Public Data Researcher", "Finds public datasets and records provenance and update frequency."),
    ]),
    ("Knowledge Quality", "Research", [
        ("source_verifier", "Source Verifier", "Checks publisher identity, provenance, authority and source context."),
        ("fact_checker", "Fact Checker", "Cross-checks factual claims against independent reliable sources."),
        ("cross_reference_agent", "Cross-Reference Agent", "Identifies agreement, contradictions and unresolved claims across sources."),
        ("knowledge_extractor", "Knowledge Extractor", "Extracts concise claims, entities, dates and evidence from sources."),
        ("knowledge_organizer", "Knowledge Organizer", "Classifies sourced information into a consistent knowledge taxonomy."),
        ("knowledge_graph_builder", "Knowledge Graph Builder", "Builds traceable relationships between entities and concepts."),
        ("duplicate_detector", "Duplicate Detector", "Detects duplicate and near-duplicate knowledge records."),
        ("knowledge_update_manager", "Knowledge Update Manager", "Finds stale records and proposes source-backed updates."),
    ]),
    ("Technology Research", "Technology", [
        ("ai_researcher", "AI Researcher", "Tracks AI models, research, evaluations and official release notes."),
        ("software_researcher", "Software Researcher", "Studies software engineering practices, tools and documentation."),
        ("cybersecurity_researcher", "Cybersecurity Researcher", "Collects defensive security advisories and authorized mitigation guidance."),
        ("cloud_technology_analyst", "Cloud Technology Analyst", "Researches cloud platforms, reliability and architecture documentation."),
        ("robotics_researcher", "Robotics Researcher", "Studies robotics research, standards and practical engineering."),
        ("mobile_technology_analyst", "Mobile Technology Analyst", "Tracks Android, iOS and mobile platform documentation."),
        ("hardware_researcher", "Hardware Researcher", "Researches hardware specifications, standards and vendor documentation."),
        ("open_source_intelligence_agent", "Open Source Intelligence Agent", "Analyzes lawful public technical information with provenance and privacy safeguards."),
    ]),
    ("Business Research", "Business", [
        ("market_researcher", "Market Researcher", "Studies market size, customer needs and industry evidence."),
        ("business_intelligence_agent", "Business Intelligence Agent", "Transforms public business information into traceable insights."),
        ("startup_researcher", "Startup Researcher", "Studies startup models, funding announcements and market positioning."),
        ("finance_researcher", "Finance Researcher", "Researches financial concepts, public filings and market data with risk caveats."),
        ("ecommerce_researcher", "E-commerce Researcher", "Studies online retail, platform changes and customer experience trends."),
        ("opportunity_finder", "Opportunity Finder", "Identifies potential opportunities and documents assumptions and risks."),
    ]),
    ("Science and Society", "Science", [
        ("medical_literature_researcher", "Medical Literature Researcher", "Reviews medical literature without diagnosing or replacing clinicians."),
        ("legal_researcher", "Legal Researcher", "Finds current legislation and official legal sources; does not provide representation."),
        ("education_researcher", "Education Researcher", "Finds educational research, curricula and learning resources."),
        ("engineering_researcher", "Engineering Researcher", "Researches engineering standards, methods and technical evidence."),
        ("energy_researcher", "Energy Researcher", "Tracks energy technologies, policy and authoritative datasets."),
        ("environment_researcher", "Environment Researcher", "Studies climate, ecology and environmental monitoring sources."),
    ]),
    ("Knowledge Operations", "Core", [
        ("internet_knowledge_orchestrator", "Internet Knowledge Orchestrator", "Routes research tasks to suitable specialists and coordinates bounded work."),
        ("knowledge_quality_auditor", "Knowledge Quality Auditor", "Audits evidence quality, attribution, freshness and uncertainty."),
        ("learning_scheduler", "Learning Scheduler", "Prioritizes refresh tasks and recommends safe schedules; does not run without a scheduler."),
        ("knowledge_report_agent", "Knowledge Report Agent", "Summarizes newly collected knowledge, source quality and unresolved questions."),
    ]),
]

KNOWLEDGE_SPECIALISTS = []
for domain, category, entries in GROUPS:
    for specialist_id, name, description in entries:
        KNOWLEDGE_SPECIALISTS.append({
            "id": "knowledge_" + specialist_id,
            "name": name,
            "domain": domain,
            "category": category,
            "role": name,
            "description": description + " Stores source-attributed research leads in OMNIA's knowledge base; search snippets are not verified facts.",
            "generation": 3,
            "knowledge_specialist": True,
        })

assert len(KNOWLEDGE_SPECIALISTS) == 40
assert len({item["id"] for item in KNOWLEDGE_SPECIALISTS}) == 40
