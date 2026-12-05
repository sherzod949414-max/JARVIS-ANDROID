# OMNIA

**OMNIA — Personal AI Platform for Android**

An extensible Android AI assistant with a central agent backend and a growing specialist capability catalog.

## Product architecture

- **OMNIA CORE** — central API, model-provider adapter, task planning and orchestration foundation.
- **OMNIA BRAIN** — model-backed reasoning interface; currently uses a configured external model provider, not a separately trained foundation model.
- **OMNIA MEMORY** — SQLite-backed memory API (deployment storage must be persistent for durable server-side memory).
- **OMNIA COMMAND** — agent and task coordination foundation.
- **OMNIA KNOWLEDGE** — knowledge and memory workflows.
- **OMNIA SIMULATOR** — scenario and decision analysis.
- **OMNIA AUTOPILOT** — approval-gated workflow planning; external actions are not executed unless an integration is implemented and approved.
- **OMNIA GUARDIAN** — security, privacy and permission-aware design.
- **OMNIA CYBER LAB** — defensive security and authorized testing only.
- **OMNIA MODEL FACTORY** — provider/model adapter direction; model training is not currently performed.
- **OMNIA OFFLINE AI** — local-model integration direction; offline inference is not yet implemented.

## Capability catalog

The backend currently exposes **94 declarative capability modules** and a directory of **3,180 specialist agent profiles** and a searchable directory of **3,180 specialist role profiles** across AI, research, cybersecurity, software engineering, business, finance, science, education, health information, legal document support, media, robotics, devices, automation and productivity.

The base specialist directory is generated from 50 domain areas × 20 professional roles, with subsequent domain-specific expansions. A separate virtual registry combines those 3,180 roles with 100 capability templates, exposing 318,000 paginated specialist-capability profiles through `GET /agent-registry?offset=0&limit=100`. Use `GET /agents?offset=0&limit=100` to browse pages, `GET /agents?q=security` to search, and `GET /agents?category=Security` to filter. Chat requests can select a specialist by its returned `id` in the `agent` field. These profiles are routed through the configured model provider; they are not 3,180 separately trained models or always-running processes.\n\nThe catalog is extensible through the module API. A catalog entry describes a capability; it does not mean the external service, hardware integration or autonomous execution is already implemented. Each integration requires code, credentials where applicable, permission checks, tests and user approval.

## Android app

- Uzbek speech input and text-to-speech support (device language engine dependent).
- Chat, task planning, memory view and web search.
- Specialist agent selection.
- Connects to the OMNIA backend using the API URL saved in app settings.

## Backend setup

See [OMNIA Core setup](OMNIA-CORE-README.md). Configure provider credentials as private server environment variables; never put API keys in the Android app or commit them.

## Build Android APK

Run GitHub Actions workflow **Build OMNIA APK** or build locally with:

```bash
gradle assembleDebug
```

## Current limitations

- The configured provider model is not an independently trained OMNIA foundation model.
- Offline local-model inference is not yet implemented.
- Android device control, email, calendar, robotics, smart-home and cloud integrations require separate connectors and explicit permissions.
- The module catalog is not a claim that all 94 capability modules are fully operational.
- High-impact actions must remain approval-gated and auditable.


### Additional specialist expansion
The catalog includes 400 further profiles across 20 domains: biometric technologies, augmented reality, virtual reality, 3D modeling and digital manufacturing, photonics and optical computing, SaaS product management, digital marketing analytics, subscription business models, freelance and remote work operations, digital asset auditing, astronomy and space data, oceanography, seismology, meteorology and climate forecasting, materials science, assistive technology, digital archives and cultural heritage, public transport analytics, emergency preparedness, and digital government services. Each domain contains 20 role configurations. These profiles provide analysis and plans; they do not imply deployed external integrations.
