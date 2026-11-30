# Project coverage map

No official course syllabus was present in the repository or provided with the D6 handoff. This document is therefore a project coverage map, not a claim of formal alignment to a university syllabus. Replace or extend the topics below with the actual course outcomes when that syllabus is available.

| Learning area | Project evidence | Current status and boundary |
|---|---|---|
| Backend service design | Java 21 and Spring Boot modular monolith; REST endpoints; OpenAPI/Swagger documentation. | Implemented locally; broader production deployment is not part of this project state. |
| Identity and authorization | Registration/login, JWT access tokens, refresh-cookie flow, tenant-scoped release access. | Implemented and covered by backend tests; not a production security certification. |
| Relational data and migrations | PostgreSQL schema managed by Flyway; release uniqueness and append-only evidence constraints. | Implemented; PostgreSQL data is local Docker Compose state. |
| Event-driven processing | RabbitMQ durable exchange/queue, retries, and dead-letter queue for provider webhook receipts. | Implemented and exercised locally in prior phases; the worker validates queued JSON and marks receipts processed, but does not normalize events into releases. |
| Provider integration | GitHub HMAC signature verification; reduced GitLab shared-token verification and push, merge-request, and pipeline intake. | Webhook intake and deduplication implemented; no automatic tenant/repository mapping or provider-to-release normalization. |
| Evidence integrity | CI evidence endpoints for pipeline status, secure JUnit summaries, and artifact manifests; SHA-256 checksums, versioning, database update/delete rejection. | Implemented for authenticated API submissions. Artifact manifests do not upload binaries; a webhook receipt alone is not evidence of success. |
| Frontend engineering | React 18, TypeScript, Vite, Tailwind-related setup and a foundation screen. | Implemented: workspace dashboard, release list, interactive evidence detail, feedback request and summary flows, team management, audit log, settings, Cream/Ink themes, and a Playwright suite covering them. |
| CI and software quality | GitHub Actions workflow for Maven verify, frontend lint/typecheck/build, and Gitleaks. | Workflow is defined. No remote CI run has been reported for this local-only branch state. |
| Local DevOps environment | Docker Compose for PostgreSQL, RabbitMQ, and RustFS; PowerShell helper scripts; WSL2 development workflow. | Local setup is the target. No AWS, Azure, or GCP provisioning is in scope. |
| Object storage | RustFS S3-compatible local service in Compose. | Service is available locally, but current application routes do not upload documents or artifact binaries. |
| Notifications and stakeholder reports | SMTP placeholders in `.env.example`; planned stakeholder use. | Email sending and document/PDF report generation are not implemented. Mailtrap configuration alone does not enable them. |
| Final packaging and reproducibility | README quickstart, setup checklist, demo guide, and release zip. | D6 package and clean-folder verification are tracked in `docs/FINAL_REPORT.md`; results must be based on actual commands. |
