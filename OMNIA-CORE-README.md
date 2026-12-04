# OMNIA Agent Core (early backend)

This folder adds a first backend foundation to the Android assistant repository.

## Included
- OpenAI-compatible chat adapter
- SQLite long-term notes/conversation memory
- Memory search and deletion endpoints
- Goal-to-plan endpoint that creates tracked jobs
- Job status and event history
- Safety rules requiring explicit approval for consequential external actions

## Run on a server
```bash
cd omnia-core
python -m venv .venv
. .venv/bin/activate
pip install -r requirements.txt
export AI_API_KEY="your-server-side-secret"
uvicorn main:app --host 0.0.0.0 --port 8000
```

Then inspect `/docs` and `/health`.

## API
- `GET /health`
- `POST /chat` — `{"message":"...", "remember":false}`
- `POST /memory` — `{"content":"...", "kind":"note"}`
- `GET /memory?q=...`
- `DELETE /memory/{id}`
- `POST /plan` — `{"title":"..."}`
- `GET /jobs`
- `PATCH /jobs/{id}` — `{"status":"in_progress","result":"..."}`
- `GET /jobs/{id}/events`

## Important limits
This is source code, not a deployed server or an APK. An operator must configure a server and
provider credentials. The planner creates plans and records job state; it does not autonomously
perform external actions. Android integration, authentication, tool execution, browsing,
speech, and release APK automation remain future work. Keep API keys on the server only.
