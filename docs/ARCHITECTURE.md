# Release-Trace architecture (development foundation)

```mermaid
flowchart LR
  Browser[React 18 + Vite\nlocalhost:5173] -->|Vite proxy /api and /actuator| API[Spring Boot API\nlocalhost:8080]
  API --> DB[(PostgreSQL 16\nFlyway-managed schema)]
  API --> MQ[RabbitMQ 3.13]
  Worker[Spring Boot worker\nworker profile] --> MQ
  Worker --> DB
  API -. future document storage .-> S3[RustFS\nlocal S3 API]
```

The application is a modular monolith with a separately launched worker entrypoint from the same backend codebase. PostgreSQL, RabbitMQ, and RustFS are local dependencies only; application processes run directly from VS Code. The foundation screen contains no fabricated release data. Release ingestion, evidence, identity, reports, and stakeholder delivery are not yet part of this D0 foundation.
