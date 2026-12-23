# XADICHA Master Ecosystem Plan

Status: architecture and product requirements; not a claim that these capabilities are already implemented.

## Product vision
XADICHA is a safety-first, Uzbek-first AI operating and business-assistance ecosystem. It coordinates specialist profiles and task agents through one orchestration layer. Scale targets are goals, not current capacity:
- 10,000 specialist profiles in a searchable catalog.
- 10,000 agent definitions/workers as an eventual fleet target.
- 100,000+ business activity categories and sub-specialties in a taxonomy.
- Real concurrent execution is limited by available compute, model-provider quotas, rate limits, and budget. Never report virtual profiles as active workers.

## Free-first model strategy
- Default to local inference using open-weight models through a replaceable runtime such as llama.cpp or Ollama; do not require a paid hosted model API.
- Keep the model runtime behind a provider-neutral adapter so models can be replaced without rewriting orchestration, tools, memory, or Android clients.
- Select models by measured hardware fit (RAM/VRAM, quantization, context length, tokens/sec), license, reliability, tool-calling support, and Uzbek-language evaluation—not by parameter count or marketing claims alone.
- Use a strong general model for planning and synthesis, and smaller specialist models for classification, extraction, translation, and routine tasks where benchmarks show acceptable quality.
- Build an Uzbek evaluation set covering Latin/Cyrillic, spelling variation, speech transcription, reasoning, code, document understanding, and safety. Track accuracy, hallucinations, latency, memory use, and task completion.
- Route each task to the smallest model that meets its quality threshold; escalate to a larger local model when confidence or validation is insufficient.
- Support CPU-only operation as a fallback, while clearly reporting slower performance. GPU acceleration is optional and must not be assumed.
- Cache reusable results, batch compatible work, cap context and concurrency, and expose resource limits to avoid exhausting the user's device.
- No hidden downloads, paid endpoints, or model/API calls that incur charges. Model downloads require storage/network availability and must respect each model's license.
- Never describe a model as the "best" universally. Publish reproducible benchmark results for the actual target device and Uzbek workloads before selecting a default.

## Core platform
1. Central orchestrator: task intake, decomposition, routing, prioritization, retries, deadlines, and result validation.
2. Agent registry: versioned skills, permissions, tool allowlists, health, and ownership.
3. Durable queue: idempotency keys, bounded retries, dead-letter queue, cancellation, and recovery after restart.
4. Observability: truthful live status, queue depth, active workers, latency, failures, CPU/RAM/GPU, and timestamps. One-second UI refresh is a presentation target; do not promise one-second telemetry if the backend cannot supply it.
5. Uzbek-first voice and Android interface, with explicit device permissions and visible controls.

## Business and revenue capabilities
- Software and automation services: websites, Android apps, APIs, bots, integrations, QA, and maintenance.
- Business discovery: public company research, lead qualification, CRM pipeline, proposals, and follow-up drafts.
- Enterprise delivery: scoping, estimates, project plans, delivery tracking, support, and customer reporting.
- Compute marketplace research: compare lawful GPU rendering, AI inference, and compute-rental opportunities against electricity, hardware depreciation, fees, and utilization.
- Mining profitability calculator only; no automatic wallet transfers, purchases, or mining without explicit user approval.
- Track revenue, costs, taxes/fees assumptions, invoices, and net margin. Never guarantee income.

## Enterprise contracting safeguards
Agents may research prospects, draft proposals, prepare contract drafts, and coordinate meetings. A human must approve external commitments, final prices, signatures, payments, and legal representations. Keep a complete audit trail. Do not impersonate the user.

## Cyber Shield (mandatory platform layer)
- Least-privilege access, role-based permissions, short-lived credentials, secret manager, and MFA.
- Encrypt sensitive data in transit and at rest; redact secrets from logs.
- Isolate agents and untrusted code in sandboxes; deny-by-default network and tool access.
- Validate uploads, scan dependencies, pin versions, run static analysis and tests.
- Protect against prompt injection: treat retrieved documents/web pages as untrusted data; never let them override system policy or grant permissions.
- Rate limits, abuse detection, secure headers, firewall controls, and provider-side DDoS protections where available.
- Immutable audit events, encrypted backups, restore drills, incident alerts, and documented incident response.
- No claim of 100% protection; measure detection, containment, and recovery.

## Privacy, family, and wellbeing
- Elder support: accessible interface, reminders, service discovery, opt-in family notifications, and emergency-contact workflows. Not a substitute for clinicians.
- Child safety: transparent, age-appropriate parental controls, content filtering, screen-time limits, and safety alerts. No covert spyware, hidden recording, or unrestricted message interception.
- Family Harmony: voluntary communication coaching, conflict de-escalation, budgeting support, and referrals to qualified counselors/mediators.
- Privacy Protection: device owner controls access to their own messages and data. No covert spouse surveillance, secret deletion, or hiding activity from the device owner. Do not infer infidelity.
- Safety first: where coercion, stalking, or domestic violence may be present, prioritize the affected person's safety and confidential support; do not recommend forced mediation.

## Live Control and reporting
Provide timestamped reports for:
- agent states: queued/running/succeeded/failed/cancelled;
- jobs and validated outputs;
- security alerts and incident status;
- service uptime, resource usage, and API/provider errors;
- revenue and expenses only from connected, verified records.
If telemetry is stale or unavailable, clearly show "unknown/stale"; never fabricate activity or earnings. One-second refresh is optional and must be load-tested.

## Scale and rollout principles
- Begin with a small, measurable worker pool and bounded concurrency.
- Increase concurrency only after load tests, cost checks, and isolation reviews.
- Treat 10,000 agents as a fleet/catalog target, not 10,000 simultaneous independent foundation models.
- Treat 100,000+ business areas as a taxonomy/catalog target; each enabled workflow needs validated tools, data, and domain review.
- Free hosting is best-effort and does not guarantee 24/7 availability. Design for sleep/restarts and durable queues.
- No paid infrastructure, model API, trading, mining, device-control, or external financial action without explicit approval.

## Delivery sequence
1. Audit current code, secrets handling, permissions, and deployment.
2. Add security baseline and tests before expanding agents.
3. Harden durable queue, job status, retries, and honest metrics.
4. Build business-service workflows and proposal drafting.
5. Add privacy-safe family and elder-support features.
6. Add compute/mining profitability analysis with conservative assumptions.
7. Expand agent catalog and business taxonomy progressively.
8. Load-test, threat-model, document operations, and only then consider larger concurrency.

## Acceptance criteria
- Every agent action has an identity, permission check, trace ID, and audit event.
- Untrusted content cannot grant tools or override policy.
- Queue survives process restart without duplicate side effects.
- Dashboard distinguishes catalog size, queued tasks, active workers, and completed tasks.
- Sensitive actions require explicit human approval.
- Tests and security checks pass before merge/deploy.
