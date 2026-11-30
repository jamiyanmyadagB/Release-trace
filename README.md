# RELEASE-TRACE

Release-Trace is a development project for collecting verifiable evidence about software releases and presenting it to technical and non-technical stakeholders. Evidence must come from real integrations; missing information is reported as unavailable, never inferred as successful.

## Quickstart (Windows + VS Code)

1. Install **Java 21**, **Node.js 20+**, Maven 3.9+, and Docker Desktop; start Docker Desktop and open this folder in VS Code.
2. In PowerShell, run `Copy-Item .env.example .env` (it already sets `SERVER_PORT=8081`, because Jenkins or another tool often holds 8080; change it if you prefer 8080); then run `./scripts/setup-check.ps1`.
3. Start local dependencies with `./scripts/start-dev.ps1` (PostgreSQL, RabbitMQ, and RustFS only).
4. In one terminal, start the API with `mvn -Dstart-class=com.releasetrace.ReleaseTraceApplication -f backend/pom.xml spring-boot:run`; in a second, start the worker with `mvn -Dstart-class=com.releasetrace.worker.WorkerApplication -f backend/pom.xml spring-boot:run`.
5. In another terminal, run `cd frontend; npm.cmd ci; npm.cmd run dev`. Open <http://localhost:5173>; check API health and Swagger UI at `http://localhost:<SERVER_PORT>/actuator/health` and `http://localhost:<SERVER_PORT>/swagger-ui.html` (the template sets `SERVER_PORT=8081`). Vite's `/api` and `/actuator` proxies follow `SERVER_PORT` from the root `.env`. Stop app terminals with Ctrl+C, then run `./scripts/stop-dev.ps1` to stop dependencies.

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

Webhook receipt alone is never evidence that a build or deployment passed. The worker currently validates queued JSON and marks receipts processed; provider webhook-to-release normalization remains separate from these authenticated evidence endpoints.

## Stakeholder feedback (H1)

An organization ADMIN can manually request feedback for a release with `POST /api/v1/releases/{releaseId}/feedback-requests`. The API targets notification-enabled stakeholder accounts in that release's organization. Organization-level feedback summaries are available at `GET /api/v1/feedback/summary`; release-specific summaries are available at `GET /api/v1/releases/{releaseId}/feedback`.

Stakeholders use the public React route `/feedback/{token}`. It retrieves the release context and submits a rating (1–5), category, and optional comment through the token-scoped public API. Tokens are random URL-safe values; only SHA-256 hashes are stored. A token expires after 14 days and accepts at most one response. The public feedback endpoints are rate-limited per client address in each API process.

Email delivery uses Spring Mail settings in the ignored `.env`: `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, and `MAIL_FROM`. Set `APP_PUBLIC_URL` to the frontend origin recipients can reach; the local default is `http://localhost:5173`. With no SMTP host configured, the API records delivery as failed rather than claiming that a message was sent. Integration tests use a mocked mail sender; real SMTP delivery has not been verified.

H1 currently supports only the manual ADMIN request endpoint; there is no release `COMPLETE` lifecycle event to trigger automatic requests. The React workspace (dashboard, releases, evidence detail, feedback, email preview, team, audit, settings) and its sign-in screens are implemented; the same operations stay available through the API and Swagger UI. No Resend provider/worker or document/PDF generation has been added.

## Project map

- `backend/` — Java 21 / Spring Boot modular monolith and worker entrypoint.
- `frontend/` — React 18, Vite, TypeScript, and Tailwind UI.
- `infrastructure/` — local dependency Compose entrypoint and infrastructure notes.
- `docker-compose.yml` — PostgreSQL 16, RabbitMQ 3.13, and RustFS for local development.
- `docker-compose.full.yml` — the same dependencies plus containerized API, worker, and Nginx-served frontend.
- `backend/Dockerfile`, `backend/Dockerfile.worker`, `frontend/Dockerfile` — multi-stage, non-root images.
- `infra/monitoring/` — Prometheus scrape config and a provisioned Grafana dashboard.
- `infra/terraform/`, `infra/helm/` — deployment definitions (validated by config review only; the CLIs are not installed here).
- `Jenkinsfile` — pipeline stages for the same build, test, and package path as CI.
- `scripts/` — PowerShell and shell setup/start/stop helpers.
- `.vscode/` — recommended extensions, tasks, settings, and Java debug launches.
- `.github/workflows/` — pull-request CI checks.

## Project documents

- [Architecture](docs/ARCHITECTURE.md)
- [Your setup checklist](docs/YOUR_TURN.md)
- [Five-minute demo](docs/DEMO.md)
- [D6 risk register](docs/D6_RISK_REGISTER.md)
- [D6 final report](docs/FINAL_REPORT.md)

## Troubleshooting

- **Java version wrong:** run `java --version`; select JDK 21 in `JAVA_HOME` and `PATH`.
- **Docker unavailable:** start Docker Desktop and wait until `docker info` succeeds.
- **Port conflict:** run `./scripts/setup-check.ps1`; stop the process using the reported port or adjust the documented local port variables.
- **Dependencies not healthy:** inspect `docker compose ps` and `docker compose logs postgres rabbitmq rustfs`.
- **PowerShell blocks npm:** invoke `npm.cmd` rather than changing the machine execution policy.

## Current implementation status

D0–D5 are merged locally into `main`. H1 (stakeholder feedback) plus the workspace UI and the DevOps deliverables are on the `feature/h1-feedback` working branch; **nothing has been pushed** (no remote is configured).

Verified on this machine, 2026-11-30:

- Backend `mvn -B -f backend/pom.xml verify` → 36 tests, 0 failures, 0 errors, **0 skipped** (Testcontainers now reaches Docker; see `backend/src/test/resources/docker-java.properties`).
- Frontend `npm run check` → lint, typecheck and Vite production build all succeed.
- Playwright E2E + visual suite (`npm run e2e`) → 19 tests pass (6 functional, 12 visual screenshots across 9 screens at 375/768/1280px in Beige and Navy, plus the login and public feedback routes); screenshots in `docs/screenshots/ui-redesign/`.
- Gitleaks (worktree and full history) → no leaks found.
- API runtime: `/actuator/health/readiness` → `200 {"status":"UP"}` on port 8081; Flyway migrated to V6.
- `docker compose config -q` passes for the dependency stack, the full stack, and both monitoring combinations; the frontend image builds.

Still unverified: remote CI/Jenkins runs (nothing is pushed), `terraform validate`/`plan` and `helm template` (neither CLI is installed here), and real SMTP delivery. npm still reports one moderate and one high advisory; no forced fix was applied. The React workspace screens read only persisted API data — there is no lifecycle status, so none is displayed.
