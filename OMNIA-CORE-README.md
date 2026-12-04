# OMNIA Unlimited Agent Core

Extensible FastAPI backend for the OMNIA Android assistant.

## Included
- OpenAI-compatible model adapter (provider URL, model and API key configured server-side)
- 1,000 specialist role profiles across 50 domains (profiles share the configured model; they are not separately trained models)
- Separate SQLite knowledge records per specialist, with source URL, snippet and collection timestamp
- OpenAlex ingestion (`POST /knowledge/{agent_id}/openalex`) imports attributed CC-BY open-access research metadata/abstracts into the chosen specialist knowledge base; non-CC-BY records are excluded
- On-selection web research: searches for the chosen specialist and saves up to 8 discovery results; saved sources are added to that specialist's chat context
- Dynamic module registry: add custom capability modules through `POST /modules`; catalog persists in SQLite
- Module enable/disable registry; modules are declarative and do not execute arbitrary downloaded code
- SQLite long-term memory, search and deletion
- Plan/job tracking with event history
- Health and diagnostics endpoints plus an ecosystem dashboard (`GET /ecosystem`)
- Multi-specialist orchestration (`POST /orchestrate`): 2–4 specialist analyses run concurrently, then a synthesis pass combines conclusions and risks; outputs are analysis-only and persisted in run history
- Public web-search snippets via DuckDuckGo HTML
- Approval gates for consequential actions and defensive-only cybersecurity policy

## Run
```bash
cd omnia-core
python -m venv .venv
. .venv/bin/activate
pip install -r requirements.txt
export AI_API_KEY="your-server-side-secret"
uvicorn main:app --host 0.0.0.0 --port 8000
```
Never put provider API keys in the Android app or chat. Configure them as private server environment variables.

## API
- `GET /health`, `GET /diagnostics`, `GET /ecosystem`
- `POST /orchestrate` — coordinate 2–4 specialist profiles for one task and synthesize their independent analyses
- `GET /ecosystem/runs` — view saved orchestration history
- `GET /capabilities`, `GET /agents`
- `POST /knowledge/{agent_id}/research` — search the web and save source-attributed discovery results for that specialist
- `POST /knowledge/{agent_id}/openalex` — import CC-BY open-access scholarly works using `{"query":"...","limit":8}`; Android exposes this as the **OCHIQ BILIM** action after a specialist is selected
- `GET /knowledge/{agent_id}` — retrieve that specialist's saved knowledge records
- `GET /modules`, `POST /modules` (register a custom module), `POST /modules/{module_id}/enable`, `DELETE /modules/{module_id}`
- `POST /chat` — message, agent, remember, optional enabled module IDs
- `POST /memory`, `GET /memory`, `DELETE /memory/{id}`
- `POST /plan`, `GET /jobs`, `PATCH /jobs/{id}`, `GET /jobs/{id}/events`
- `GET /search?q=...`

## Knowledge collection limits
Web search results are discovery leads, not a complete or verified knowledge corpus. The current Android flow researches a specialist when the user selects it; it does not preload the entire internet or crawl all 1,000 specialists in one batch. Review original pages, publication dates, source quality and reuse licenses before relying on or copying full text. The system stores titles, URLs and short research summaries/snippets with source attribution, not entire copyrighted books or websites. The OpenAlex connector filters to CC-BY open-access copies before including abstracts. OpenAlex metadata is CC0; article text follows the individual copy's license. Search requires the deployed backend to have internet access.

## Honest limits
This is an extensible application architecture, not an independently trained foundation model.
It does not train model weights, execute arbitrary plugins, or autonomously control external accounts/devices.
Each external integration needs its own implementation, permissions and explicit user approval.
For persistent production memory, configure durable storage; default local SQLite storage may be ephemeral on some hosting plans.
