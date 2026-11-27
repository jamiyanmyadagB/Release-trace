# Release-Trace architecture (D2 release core)

```mermaid
flowchart LR
  Browser[React 18 + Vite\nlocalhost:5173] -->|Vite proxy /api and /actuator| API[Spring Boot API\nlocalhost:8080]
  CI[Authorized CI/CD caller] -->|POST /api/v1/releases with bearer JWT| API
  API --> DB[(PostgreSQL 16\nFlyway-managed schema)]
  API --> MQ[RabbitMQ 3.13]
  Worker[Spring Boot worker\nworker profile] --> MQ
  Worker --> DB
  API -. future document storage .-> S3[RustFS\nlocal S3 API]
```

The application is a modular monolith with a separately launched worker entrypoint from the same backend codebase. PostgreSQL, RabbitMQ, and RustFS are local dependencies only; application processes run directly from VS Code.

D2 provides authenticated, tenant-scoped endpoints to create, list, and retrieve release records. PostgreSQL enforces idempotency for the tuple `(organization, provider, repository, commit SHA, pipeline ID)`. Each public release ID has the format `RLX-` followed by 12 Crockford Base32 characters generated with `SecureRandom`. OpenAPI JSON is available at `/v3/api-docs`; Swagger UI is available at `/swagger-ui.html`.

A release record currently contains metadata submitted by an authenticated caller. It is not independently attested by a connected CI/CD provider yet. Webhook/signature verification, evidence attachments, reports, stakeholder delivery, and full frontend screens remain pending. The foundation screen still contains no fabricated release data.
