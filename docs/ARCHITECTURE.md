# Release-Trace architecture (D5 implementation)

```mermaid
flowchart LR
  Browser[React 18 + Vite\nlocalhost:5173] -->|Vite proxy /api and /actuator| API[Spring Boot API\nlocalhost:8080]
  CI[Authorized CI/CD caller] -->|POST /api/v1/releases with bearer JWT| API
  GitHub[GitHub webhook] -->|signed raw POST /api/v1/webhooks/github| API
  GitLab[GitLab webhook] -->|token-verified push, merge_request, pipeline| API
  CI -->|tenant-scoped pipeline, JUnit, artifact manifest evidence| API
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

D0–D4 are locally merged into `main` and were verified in WSL, including the RabbitMQ restart and malformed-message/DLQ acceptance checks. D5 is implemented on `feature/d5-ci-gitlab`; WSL Maven verification passed with 33 tests and no skips, and local GitLab push, merge-request, and pipeline webhook receipts were confirmed processed, including duplicate-delivery deduplication. D5 remains at its local feature-branch checkpoint pending review and merge approval. Document/email delivery and full frontend screens remain future work. No webhook receipt by itself means a build or deployment passed.
