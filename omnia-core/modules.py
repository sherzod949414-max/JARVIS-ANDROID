"""OMNIA extensible capability catalog.

Modules are declarative capabilities. Installing a module registers it in the
user's workspace; it does not execute downloaded code. Integrations must be
implemented and permissioned explicitly.
"""
MODULES = [
 {"id":"research","name":"Research Lab","category":"Knowledge","description":"Internet research, source comparison and fact checking","agent":"research"},
 {"id":"coding","name":"Code Studio","category":"Development","description":"Software design, code generation, debugging and tests","agent":"coding"},
 {"id":"cyber_defense","name":"Cyber Defense","category":"Security","description":"Defensive security, audit and incident response","agent":"cyber"},
 {"id":"pentest_lab","name":"Authorized Pentest Lab","category":"Security","description":"Permission-based security testing in owned environments","agent":"cyber"},
 {"id":"business","name":"Business Strategist","category":"Business","description":"Business models, competitors and operating plans","agent":"business"},
 {"id":"finance","name":"Finance Analyst","category":"Finance","description":"Financial education, scenario analysis and risk","agent":"finance"},
 {"id":"documents","name":"Document Intelligence","category":"Productivity","description":"Document extraction, summaries and comparison","agent":"documents"},
 {"id":"translator","name":"Universal Translator","category":"Language","description":"Translation, localization and language practice","agent":"translator"},
 {"id":"creative","name":"Creative Studio","category":"Media","description":"Writing, concepts, branding and creative briefs","agent":"creative"},
 {"id":"data_lab","name":"Data Science Lab","category":"Science","description":"Data cleaning, analysis and visualization planning","agent":"data"},
 {"id":"math_lab","name":"Math & Science","category":"Science","description":"Mathematics, physics and scientific reasoning","agent":"science"},
 {"id":"education","name":"Personal Tutor","category":"Learning","description":"Adaptive lessons, quizzes and study plans","agent":"education"},
 {"id":"health_info","name":"Health Information","category":"Wellbeing","description":"General health information and appointment preparation","agent":"health"},
 {"id":"legal_info","name":"Legal Document Helper","category":"Productivity","description":"Plain-language legal information and document review","agent":"legal"},
 {"id":"travel","name":"Travel Planner","category":"Lifestyle","description":"Itineraries, logistics and travel comparisons","agent":"travel"},
 {"id":"calendar","name":"Calendar Planner","category":"Productivity","description":"Schedule planning and calendar workflow drafts","agent":"calendar"},
 {"id":"communications","name":"Communications","category":"Productivity","description":"Email and message drafting with approval before sending","agent":"communications"},
 {"id":"smart_home","name":"Smart Home","category":"Devices","description":"Plan connected-home automations","agent":"devices"},
 {"id":"robotics","name":"Robotics Lab","category":"Engineering","description":"Robot concepts, simulation and safe device workflows","agent":"engineering"},
 {"id":"engineering","name":"Engineering Studio","category":"Engineering","description":"CAD concepts, electronics and engineering calculations","agent":"engineering"},
 {"id":"devops","name":"Cloud & DevOps","category":"Development","description":"Deployment planning, server diagnostics and operations","agent":"coding"},
 {"id":"market_watch","name":"Market Watch","category":"Finance","description":"Market information monitoring and risk summaries","agent":"finance"},
 {"id":"security_guard","name":"Privacy Guardian","category":"Security","description":"Privacy checks, permission reviews and data protection","agent":"cyber"},
 {"id":"media","name":"Media Studio","category":"Media","description":"Audio/video workflows, scripts and production plans","agent":"creative"},
 {"id":"automation","name":"Automation Builder","category":"Automation","description":"Design approval-gated workflows and task automation","agent":"planner"},
 {"id":"knowledge","name":"Knowledge Vault","category":"Knowledge","description":"Organize notes, research and personal knowledge","agent":"memory"},
 {"id":"strategy","name":"Strategy Simulator","category":"Intelligence","description":"Compare scenarios, decisions and possible outcomes","agent":"strategist"},
 {"id":"language_coach","name":"Language Coach","category":"Learning","description":"Speaking practice, vocabulary and pronunciation coaching","agent":"translator"},
 {"id":"agriculture","name":"Agri Intelligence","category":"Engineering","description":"Agriculture planning and sensor-data interpretation","agent":"engineering"},
 {"id":"energy","name":"Energy Monitor","category":"Engineering","description":"Energy-use analysis and efficiency recommendations","agent":"engineering"},
 {"id":"space","name":"Space Research","category":"Science","description":"Astronomy and space-science research","agent":"science"},
]
