# XADICHA Baseline Audit (2026-12-19)

This is a source-review snapshot of the repository's `main` branch, not a live production health check.

## Verified from source
- `README.md` describes 94 declarative capability modules.
- `README.md` describes 3,180 base specialist role profiles and a virtual registry formed from 3,180 roles × 100 capability templates = 318,000 paginated specialist-capability profiles. These are catalog entries, not 318,000 independent models or always-running agents.
- `omnia-core/main.py` on `main` declares `APP_VERSION = "0.9.0"`.
- The current in-process specialist queue worker queries one queued specialist-batch job at a time (`LIMIT 1`) and invokes the batch runner sequentially. This is not a verified 10,000-agent concurrent fleet.
- The backend uses a local SQLite database path by default (`OMNIA_DB`, default `omnia_memory.sqlite3`). Durability depends on persistent storage and backup configuration on the host.
- `README.md` says API keys belong in private server environment variables and must not be committed or embedded in the Android app.

## Not verified by this source review
- Actual live count of queued, running, completed, or failed jobs.
- Production API authentication, authorization coverage, rate limiting, and audit-log completeness across every endpoint.
- Current deployed version, uptime, persistent-disk attachment, backups, and restore success.
- Physical Android device behavior and APK installation status.
- Real revenue, mining profitability, or external business contracts.

## Immediate engineering priorities
1. Perform an endpoint-by-endpoint security audit: authentication, authorization, input validation, rate limits, CORS, secrets, and sensitive-data logging.
2. Ensure SQLite or a managed database is durable on the chosen host; test restart recovery and backups.
3. Add idempotent job claiming, bounded concurrency, dead-letter handling, and truthful job-state metrics.
4. Keep the 10,000-agent goal as a catalog/fleet target until load tests demonstrate actual concurrent capacity.
5. Add automated tests for permission boundaries and prompt-injection isolation before enabling external actions.

## Reporting rule
Dashboards must distinguish specialist profiles, virtual agent definitions, queued jobs, active workers, and completed jobs. Never present one category as another.
