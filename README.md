# RELEASE-TRACE

Release-Trace is a development project for collecting verifiable evidence about software releases and presenting it to technical and non-technical stakeholders. Evidence must come from real integrations; missing information is reported as unavailable, never inferred as successful.

## Quickstart (Windows + VS Code)

1. Install **Java 21**, **Node.js 20+**, Maven 3.9+, and Docker Desktop; start Docker Desktop and open this folder in VS Code.
2. In PowerShell, run `Copy-Item .env.example .env`, then `./scripts/setup-check.ps1`.
3. Start local dependencies with `./scripts/start-dev.ps1` (PostgreSQL, RabbitMQ, RustFS only).
4. In a terminal, run `mvn -f backend/pom.xml spring-boot:run`.
5. In a second terminal, run `cd frontend; npm.cmd install; npm.cmd run dev`.
6. Open <http://localhost:5173>; check the API at <http://localhost:8080/actuator/health> and Swagger UI at <http://localhost:8080/swagger-ui.html>. Stop dependencies with `./scripts/stop-dev.ps1`.

The VS Code task **Start ALL** launches dependencies and the API, worker, and frontend in separate terminals. For a PowerShell policy that blocks `npm.ps1`, use `npm.cmd` as shown above. Do not store real credentials in `.env.example` or commit `.env`.

## Project map

- `backend/` — Java 21 / Spring Boot modular monolith and worker entrypoint.
- `frontend/` — React 18, Vite, TypeScript, and Tailwind UI.
- `infrastructure/` — local dependency Compose entrypoint and infrastructure notes.
- `docker-compose.yml` — PostgreSQL 16, RabbitMQ 3.13, and RustFS for local development.
- `scripts/` — PowerShell and shell setup/start/stop helpers.
- `.vscode/` — recommended extensions, tasks, settings, and Java debug launches.
- `.github/workflows/` — pull-request CI checks.

## Troubleshooting

- **Java version wrong:** run `java --version`; select JDK 21 in `JAVA_HOME` and `PATH`.
- **Docker unavailable:** start Docker Desktop and wait until `docker info` succeeds.
- **Port conflict:** run `./scripts/setup-check.ps1`; stop the process using the reported port or adjust the documented local port variables.
- **Dependencies not healthy:** inspect `docker compose ps` and `docker compose logs postgres rabbitmq rustfs`.
- **PowerShell blocks npm:** invoke `npm.cmd` rather than changing the machine execution policy.

## Current implementation status

The local feature branch contains the D0 foundation, D1 identity/authentication, and D2 release-core implementation. D2 adds authenticated, tenant-scoped release creation, listing, and lookup, with idempotent inserts keyed by organization, provider, repository, commit SHA, and pipeline ID. Release IDs use `RLX-` plus 12 Crockford Base32 characters generated with `SecureRandom`. The backend suite passed locally with 9 tests and 0 failures, errors, or skips. Webhook verification, evidence attachments, document/email delivery, and full frontend screens remain pending.
