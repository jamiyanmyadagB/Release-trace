# RELEASE-TRACE

Release-Trace is a development project for collecting verifiable evidence about software releases and presenting it to technical and non-technical stakeholders. Evidence must come from real integrations; missing information is reported as unavailable, never inferred as successful.

## Quickstart (Windows + VS Code)

1. Install **Java 21**, **Node.js 20+**, Maven 3.9+, and Docker Desktop; start Docker Desktop and open this folder in VS Code.
2. In PowerShell, run `Copy-Item .env.example .env`. If Jenkins owns port 8080, set `SERVER_PORT=8081` in `.env`; then run `./scripts/setup-check.ps1`.
3. Start local dependencies with `./scripts/start-dev.ps1` (PostgreSQL, RabbitMQ, and RustFS only).
4. In one terminal, start the API with `mvn -Dstart-class=com.releasetrace.ReleaseTraceApplication -f backend/pom.xml spring-boot:run`; in a second, start the worker with `mvn -Dstart-class=com.releasetrace.worker.WorkerApplication -f backend/pom.xml spring-boot:run`.
5. In another terminal, run `cd frontend; npm.cmd ci; npm.cmd run dev`. Open <http://localhost:5173>; check API health and Swagger UI at `http://localhost:<SERVER_PORT>/actuator/health` and `http://localhost:<SERVER_PORT>/swagger-ui.html` (default port: 8080). Vite's `/api` and `/actuator` proxies follow `SERVER_PORT` from the root `.env`. Stop app terminals with Ctrl+C, then run `./scripts/stop-dev.ps1` to stop dependencies.

The VS Code task **Start ALL** launches dependencies and the API, worker, and frontend in separate terminals. For a PowerShell policy that blocks `npm.ps1`, use `npm.cmd` as shown above. Do not store real credentials in `.env.example` or commit `.env`.

## Test a GitHub webhook locally

1. Set a private `GITHUB_WEBHOOK_SECRET` in your ignored `.env` file, and use the exact same value when configuring a webhook in GitHub. Do not commit either value.
2. Start the local stack and API, then expose its port with `ngrok http 8080` (or `ngrok http 8081` if `SERVER_PORT=8081` in `.env`).
3. In the GitHub repository, open **Settings → Webhooks → Add webhook**. Set the Payload URL to `https://<your-ngrok-host>/api/v1/webhooks/github`, choose `application/json`, enter the shared secret, and select the events to deliver.
4. GitHub signs the unmodified request body with `X-Hub-Signature-256` and identifies each delivery with `X-GitHub-Delivery`. Release-Trace returns HTTP 202 for a verified new delivery; duplicate delivery IDs are not queued again. Keep the tunnel URL private and stop the tunnel when testing is complete.

The GitHub endpoint accepts and queues raw payloads. The reduced GitLab adapter at `/api/v1/webhooks/gitlab` uses `GITLAB_WEBHOOK_TOKEN` and accepts only `Push Hook`, `Merge Request Hook`, and `Pipeline Hook`, with matching provider payload kinds and required repository/commit or pipeline fields. Configure GitLab's secret token to match the local environment variable. GitLab delivery UUIDs are deduplicated; accepted payloads are queued raw and are not translated into releases because no repository-to-tenant mapping is assumed.

## CI evidence API (D5)

CI callers with a bearer JWT can append evidence only to a release already owned by that caller's organization. The submitted provider, pipeline ID, and commit SHA must match the release:

- `POST /api/v1/releases/{releaseId}/evidence/pipeline` records pipeline status and metadata.
- `POST /api/v1/releases/{releaseId}/evidence/junit` accepts a JUnit XML report inside a JSON request, rejects DTD/external entities, and stores its summary and exact-report SHA-256.
- `POST /api/v1/releases/{releaseId}/evidence/artifacts` records an artifact manifest (name, media type, size, and SHA-256). It does not upload the artifact binary to RustFS.

Webhook receipt alone is never evidence that a build or deployment passed. The worker currently validates queued JSON and marks receipts processed; provider webhook-to-release normalization runs in the API when a signed webhook is accepted.

## Feedback, email activity and audit API (D6)

- `POST /api/v1/feedback/requests` (ADMIN) creates a one-time, expiring feedback link for a release and emails it to the chosen stakeholder. Only the SHA-256 hash of the token is stored.
- `GET /api/v1/feedback/public/{token}` and `POST /api/v1/feedback/public/{token}/response` are unauthenticated, single-use, and reject expired links (410) or reuse (409).
- `GET /api/v1/feedback/summary` (ADMIN) returns the organization-scoped average rating, per-release ratings, reported categories, and latest comments.
- `GET /api/v1/admin/emails` (ADMIN) returns the real delivery attempts recorded for this organization.
- `GET /api/v1/audit` (ADMIN) returns tenant-scoped audit events written on release creation, feedback answers, and routing changes.

## Project map

- `backend/` — Java 21 / Spring Boot modular monolith and worker entrypoint.
- `frontend/` — React 18, Vite, TypeScript, and Tailwind UI.
- `infrastructure/` — local dependency Compose entrypoint and infrastructure notes.
- `docker-compose.yml` — PostgreSQL 16, RabbitMQ 3.13, and RustFS for local development.
- `scripts/` — PowerShell and shell setup/start/stop helpers.
- `.vscode/` — recommended extensions, tasks, settings, and Java debug launches.
- `.github/workflows/` — pull-request CI checks.

## Project documents

- [Architecture](docs/ARCHITECTURE.md)
- [Your setup checklist](docs/YOUR_TURN.md)
- [Five-minute demo](docs/DEMO.md)
- [Project coverage map](docs/SYLLABUS_MAPPING.md) (provisional; no official course syllabus was supplied)
- [D6 risk register](docs/D6_RISK_REGISTER.md)
- [D6 final report](docs/FINAL_REPORT.md)

## Troubleshooting

- **Java version wrong:** run `java --version`; select JDK 21 in `JAVA_HOME` and `PATH`.
- **Docker unavailable:** start Docker Desktop and wait until `docker info` succeeds.
- **Port conflict:** run `./scripts/setup-check.ps1`; stop the process using the reported port or adjust the documented local port variables.
- **Dependencies not healthy:** inspect `docker compose ps` and `docker compose logs postgres rabbitmq rustfs`.
- **PowerShell blocks npm:** invoke `npm.cmd` rather than changing the machine execution policy.

## Current implementation status

The D0–D6 work is locally committed on `feature/frontend-ui-redesign`; nothing has been pushed. The frontend is a working glass UI with a responsive sidebar, Ctrl+K search, dark/light themes, release detail tabs, and live feedback, email-activity, and audit screens. Maven runs 40 tests (14 Testcontainers tests skipped when Docker is unavailable); Playwright runs 4 end-to-end checks at 375/768/1280 in both themes. Terraform `validate`/`plan` and Helm `template` pass. Signed GitHub pushes create a tenant-scoped release, feedback links are single-use, and audit events are recorded; email delivery was verified against a local Mailpit sandbox. The worker entrypoint still needs more Windows paging file than this machine has, so webhook normalization runs synchronously in the API. Real Gmail delivery needs your own SMTP credentials. See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), [`docs/YOUR_TURN.md`](docs/YOUR_TURN.md), and [`docs/DEMO.md`](docs/DEMO.md).
