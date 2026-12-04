# OMNIA Unlimited Agent Core

Extensible FastAPI backend for the OMNIA Android assistant.

## Included
- OpenAI-compatible model adapter (provider URL, model and API key configured server-side)
- 25 specialist agents and 30 declarative capability modules
- Dynamic module registry: add custom capability modules through `POST /modules`; catalog persists in SQLite
- Module enable/disable registry; modules are declarative and do not execute arbitrary downloaded code
- SQLite long-term memory, search and deletion
- Plan/job tracking with event history
- Health and diagnostics endpoints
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
- `GET /health`, `GET /diagnostics`
- `GET /capabilities`, `GET /agents`
- `GET /modules`, `POST /modules` (register a custom module), `POST /modules/{module_id}/enable`, `DELETE /modules/{module_id}`
- `POST /chat` — message, agent, remember, optional enabled module IDs
- `POST /memory`, `GET /memory`, `DELETE /memory/{id}`
- `POST /plan`, `GET /jobs`, `PATCH /jobs/{id}`, `GET /jobs/{id}/events`
- `GET /search?q=...`

## Honest limits
This is an extensible application architecture, not an independently trained foundation model.
It does not train model weights, execute arbitrary plugins, or autonomously control external accounts/devices.
Each external integration needs its own implementation, permissions and explicit user approval.
For persistent production memory, configure durable storage; default local SQLite storage may be ephemeral on some hosting plans.
