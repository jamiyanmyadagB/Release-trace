# RELEASE-TRACE

Release-Trace is a development project for collecting verifiable evidence about software releases and presenting it to technical and non-technical stakeholders. Evidence must come from real integrations; missing information is reported as unavailable, never inferred as successful.

## Quickstart

1. Install **Java 21**, **Node.js 20+**, Maven 3.9+, and Docker Desktop. Start Docker Desktop.
2. Copy the environment template: `cp .env.example .env` (PowerShell: `Copy-Item .env.example .env`). The default `SERVER_PORT` is `8081` (Jenkins commonly owns 8080).
3. Start local dependencies:
   ```bash
   docker compose -f docker-compose.yml -f services/docker-compose.monitoring.yml up -d
   docker run -d --name mailpit -p 1025:1025 -p 8025:8025 axllent/mailpit:latest
   ```
   This brings up PostgreSQL 16 (5432), RabbitMQ 3.13 (5672/15672), RustFS (9000/9001), Prometheus (9090), Grafana (3000), and postgres-exporter (9187).
4. Start the API (in a new terminal):
   ```bash
   cd backend
   mvn -B spring-boot:run
   ```
   Wait for `Started ReleaseTraceApplication`. Health: `http://localhost:8081/actuator/health`.
5. Start the frontend (in another terminal):
   ```bash
   cd frontend
   npm ci
   npm run dev
   ```
   Open <http://localhost:5173>. Vite's `/api` and `/actuator` proxies follow `SERVER_PORT` from the root `.env`.
6. Verify monitoring: Prometheus targets at <http://localhost:9090/targets> (all `up`), Grafana at <http://localhost:3000> (admin/admin).
7. Stop: Ctrl+C in app terminals, then `docker compose -f docker-compose.yml -f services/docker-compose.monitoring.yml down` and `docker rm -f mailpit`.

Do not store real credentials in `.env.example` or commit `.env`.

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
- `infrastructure/` — secondary Compose entrypoint and infrastructure notes.
- `services/` — monitoring overlay (`docker-compose.monitoring.yml`).
- `infra/` — Terraform (`infra/terraform/`), Helm chart (`infra/helm/release-trace/`), Grafana provisioning (`infra/monitoring/grafana/`).
- `docker-compose.yml` — PostgreSQL 16, RabbitMQ 3.13, and RustFS for local development.
- `scripts/` — PowerShell and shell setup/start/stop helpers.
- `.vscode/` — recommended extensions, tasks, settings, and Java debug launches.
- `.github/workflows/` — pull-request CI checks.

## Project documents

- [Architecture](docs/ARCHITECTURE.md)
- [Five-minute demo](docs/DEMO.md)
- [Domain model](docs/DOMAIN.md)

## Troubleshooting

- **Java version wrong:** run `java --version`; select JDK 21 in `JAVA_HOME` and `PATH`.
- **Docker unavailable:** start Docker Desktop and wait until `docker info` succeeds.
- **Port conflict:** run `./scripts/setup-check.ps1`; stop the process using the reported port or adjust the documented local port variables.
- **Dependencies not healthy:** inspect `docker compose ps` and `docker compose logs postgres rabbitmq rustfs`.
- **PowerShell blocks npm:** invoke `npm.cmd` rather than changing the machine execution policy.

## Current implementation status

The D0–D6 work is locally committed on `feature/frontend-ui-redesign`; nothing has been pushed. The frontend is a working glass UI with a responsive sidebar, Ctrl+K search, dark/light themes, release detail tabs, and live feedback, email-activity, and audit screens. Maven runs 39 tests (13 Testcontainers tests skipped when Docker is unavailable); Playwright runs 4 end-to-end checks. Terraform `validate`/`plan` pass. Signed GitHub pushes create a tenant-scoped release, feedback links are single-use, and audit events are recorded; email delivery was verified against a local Mailpit sandbox. Terraform `validate`/`plan` and Helm `template` pass. Signed GitHub pushes create a tenant-scoped release, feedback links are single-use, and audit events are recorded; email delivery was verified against a local Mailpit sandbox. The worker entrypoint still needs more Windows paging file than this machine has, so webhook normalization runs synchronously in the API. Real Gmail delivery needs your own SMTP credentials. See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), [`docs/YOUR_TURN.md`](docs/YOUR_TURN.md), and [`docs/DEMO.md`](docs/DEMO.md).
