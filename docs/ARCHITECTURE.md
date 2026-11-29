# Release-Trace architecture (D3/D4 implementation in progress)

```mermaid
flowchart LR
  Browser[React 18 + Vite\nlocalhost:5173] -->|Vite proxy /api and /actuator| API[Spring Boot API\nlocalhost:8080]
  CI[Authorized CI/CD caller] -->|POST /api/v1/releases with bearer JWT| API
  GitHub[GitHub webhook] -->|signed raw POST /api/v1/webhooks/github| API
  API --> DB[(PostgreSQL 16\nFlyway-managed schema)]
  API -->|durable raw event| MQ[RabbitMQ 3.13\nreleasetrace.events]
  MQ --> Worker[Spring Boot worker\nworker profile]
  Worker --> DB
  API -. future document storage .-> S3[RustFS\nlocal S3 API]
```

The application is a modular monolith with a separately launched worker entrypoint from the same backend codebase. PostgreSQL, RabbitMQ, and RustFS are local dependencies only; application processes run directly from VS Code.

D2 provides authenticated, tenant-scoped endpoints to create, list, and retrieve release records. PostgreSQL enforces idempotency for the tuple `(organization, provider, repository, commit SHA, pipeline ID)`. Each public release ID has the format `RLX-` followed by 12 Crockford Base32 characters generated with `SecureRandom`. OpenAPI JSON is available at `/v3/api-docs`; Swagger UI is available at `/swagger-ui.html`.

The GitHub webhook endpoint verifies `X-Hub-Signature-256` against the unmodified request bytes, stores unique `(provider, delivery_id)` receipts, publishes persistent messages to a durable topic exchange, and returns HTTP 202. The evidence collection queue has a durable dead-letter queue. The worker profile allows four total delivery attempts (the initial attempt plus three exponentially delayed retries), then records the failure and dead-letters the message.

The worker currently validates the JSON object and marks a webhook receipt processed. It does not yet map a GitHub repository to a tenant or translate provider events into release records; doing so without an integration mapping would invent ownership or evidence. The evidence service is available for an existing release record: it stores JSONB payloads, SHA-256 of the exact UTF-8 JSON input, source identifiers, and incrementing versions. Identical content for the same evidence key reuses its version, changed content appends a new row, and a database trigger rejects updates/deletes.

This branch’s D3/D4 code and tests still require execution in WSL. Provider-specific evidence normalization (GitHub CI events, JUnit results, and the reduced GitLab adapter), document/email delivery, and full frontend screens remain future work. No webhook receipt by itself means a build or deployment passed.
