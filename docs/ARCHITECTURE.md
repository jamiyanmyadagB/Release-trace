# Release-Trace architecture (H1 feedback in progress)

```mermaid
flowchart LR
  Browser[React 18 + Vite\nlocalhost:5173] -->|Vite proxy /api and /actuator| API[Spring Boot API\nSERVER_PORT, default 8080]
  CI[Authorized CI/CD caller] -->|POST /api/v1/releases with bearer JWT| API
  GitHub[GitHub webhook] -->|signed raw POST /api/v1/webhooks/github| API
  GitLab[GitLab webhook] -->|token-verified push, merge_request, pipeline| API
  CI -->|tenant-scoped pipeline, JUnit, artifact manifest evidence| API
  Browser -->|public GET and POST using one-time feedback token| API
  API -->|optional synchronous SMTP send for manual ADMIN request| Mail[Configured SMTP provider]
  API --> DB[(PostgreSQL 16\nFlyway-managed schema)]
  API -->|durable raw event| MQ[RabbitMQ 3.13\nreleasetrace.events]
  MQ --> Worker[Spring Boot worker\nworker profile]
  Worker --> DB
  API -. future document storage .-> S3[RustFS\nlocal S3 API]
```

The application is a modular monolith with a separately launched worker entrypoint from the same backend codebase. PostgreSQL, RabbitMQ, and RustFS are local dependencies only; application processes run directly from VS Code.

D2 provides authenticated, tenant-scoped endpoints to create, list, and retrieve release records. PostgreSQL enforces idempotency for the tuple `(organization, provider, repository, commit SHA, pipeline ID)`. Each public release ID has the format `RLX-` followed by 12 Crockford Base32 characters generated with `SecureRandom`. OpenAPI JSON is available at `/v3/api-docs`; Swagger UI is available at `/swagger-ui.html`.

The GitHub webhook endpoint verifies `X-Hub-Signature-256` against the unmodified request bytes. The reduced GitLab adapter verifies its configured shared token, permits only push, merge-request, and pipeline event types, checks event header/payload agreement and required provider fields, and deduplicates by GitLab event UUID. Both store unique `(provider, delivery_id)` receipts, publish persistent raw messages to a durable topic exchange, and return HTTP 202. The evidence collection queue has a durable dead-letter queue. The worker profile allows four total delivery attempts (the initial attempt plus three exponentially delayed retries), then records the failure and dead-letters the message.

The worker currently validates queued JSON and marks webhook receipts processed. It does not map a GitHub or GitLab repository to a tenant or translate provider webhooks into release records; doing so without an explicit integration mapping would invent ownership or evidence. Authenticated CI evidence routes append pipeline status, secure JUnit summary/report checksum, and artifact-manifest metadata only to a release that belongs to the caller's tenant and matches its provider, pipeline ID, and commit SHA. Artifact binaries are not uploaded by these routes. The evidence service stores JSONB payloads, SHA-256 of the exact UTF-8 JSON input, source identifiers, and incrementing versions. Identical content for the same evidence key reuses its version, changed content appends a new row, and a database trigger rejects updates/deletes.

H1 adds a Flyway-managed feedback-request table and email-delivery tracking. An ADMIN can manually request feedback for a release; recipients are notification-enabled stakeholders in the same organization. The API sends email synchronously through configured Spring Mail/SMTP and records sent/failed delivery status. Each request uses a high-entropy URL-safe token, stores only its SHA-256 hash, expires after 14 days, and permits one answer. The public GET and response endpoints are IP-rate-limited per API process. Summary endpoints are tenant-scoped and ADMIN-only. The public React route at `/feedback/{token}` loads the token-scoped view and submits a 1–5 rating, category, and optional comment; React renders server text as text, not HTML.

Observed H1 WSL backend verification passed with 36 tests, 0 failures, 0 errors, and 0 skips. The frontend `npm run check` output reached a successful production build; its chained command includes lint and typecheck. The React workspace is implemented and E2E-tested (dashboard, releases, evidence detail, feedback requests and summaries, email preview, team, audit, settings, public feedback route) with Cream/Ink themes; the manual request and summary operations remain available through the API/Swagger UI as well. Automatic requests on a `COMPLETE` transition are not implemented because release records have no lifecycle status. Real SMTP delivery has not been verified; with an empty SMTP host, delivery is recorded as failed. No Resend worker/provider or document/PDF feature is implemented. D0–D5 and H1 are locally merged into `main` (squash merge, plus Docker/Jenkins/IaC/monitoring deliverables). Nothing has been pushed.
