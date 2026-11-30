# Verification log

**Session:** 2026-11-30 · **Host:** Windows 11, Docker Desktop 29.4.0, Java 21.0.13 (Temurin), Maven 3.9.15, Node 24.14.0.
**Branch:** `feature/h1-feedback` (workspace UI + DevOps completion). **Nothing was pushed**; no remote is configured.

Every result below is from a command run on this machine. Anything not run is marked **UNVERIFIED** with the exact command to run.

## Backend — `mvn -B -f backend/pom.xml verify`

| Result | Evidence |
| --- | --- |
| **PASS** | `Tests run: 36, Failures: 0, Errors: 0, Skipped: 0` · `BUILD SUCCESS` |

Earlier runs reported `Skipped: 16` while claiming success. Cause: Testcontainers 1.20.6's docker-java defaults to Docker API 1.32, and Docker Engine 29 (min API 1.40) answers that handshake with an empty HTTP 400, so `@Testcontainers(disabledWithoutDocker = true)` silently disabled every integration suite (identity, releases, evidence, webhooks, feedback, context load).

Fix applied: `backend/src/test/resources/docker-java.properties` pins `api.version=1.44`, and `testcontainers.version` is 1.21.3. Verified by the run above (Postgres containers start, 0 skipped). The check that distinguishes real work from a skipped suite is the `Skipped: 0` count.

## Frontend — `npm --prefix frontend run check`

| Result | Evidence |
| --- | --- |
| **PASS** | `eslint` + `tsc -b` + `vite build` → `✓ built in 1.88s` |

`npm ci` reports `2 vulnerabilities (1 moderate, 1 high)`; no forced fix was applied (unchanged from earlier assessments).

## End-to-end + visual — `cd frontend && npx playwright test`

| Result | Evidence |
| --- | --- |
| **PASS** | `11 passed` across: all workspace screens with real API data, ADMIN creates a teammate, theme toggle Cream↔Ink, unauthenticated redirect to sign-in, unknown feedback token state, and 6 screenshot captures (375/768/1280 px × Cream/Ink). |

Screenshots: `docs/screenshots/dashboard-{375,768,1280}-{cream,ink}.png` — viewed during this session.

Two real bugs were found and fixed by looking at those screenshots:
1. The brand was rendered twice on ≤860 px (sidebar brand + a second topbar copy).
2. The page overflowed horizontally at 375 px, clipping content at the right edge (grid children without `min-width: 0`).

Two genuine configuration findings came out of making the suite deterministic:
- `FRONTEND_ORIGIN` must match the browser origin exactly. Browsing `http://127.0.0.1:5173` while `FRONTEND_ORIGIN=http://localhost:5173` makes the refresh POST return **403**, and the app silently falls back to the sign-in screen. The suite now uses `localhost`.
- The public rate limiter (20 requests/min/IP per path) is exhausted by a 10-test run because React StrictMode double-invokes the session refresh. The limiter is now configurable (`release-trace.security.public-rate-limit-per-minute`, env `PUBLIC_RATE_LIMIT_PER_MINUTE`); the suite was run with 500.

## Runtime — host-run API

| Result | Evidence |
| --- | --- |
| **PASS** | `GET :8081/actuator/health/readiness` → `{"status":"UP"}`; Flyway migrated to `V6`; `Started ReleaseTraceApplication in 9.55 seconds`. |

Real bug found and fixed: `mvn spring-boot:run` uses `backend/` as its working directory, so `spring.config.import: optional:file:./.env` never found the repository-root `.env` and startup failed with `Could not resolve placeholder 'JWT_SIGNING_SECRET'`. The config now imports both `./.env` and `../.env`.

## Containers — `docker compose -f docker-compose.full.yml build` + `up -d`

| Result | Evidence |
| --- | --- |
| **PASS** | Images built: `release-trace-full-api:latest 548MB`, `release-trace-full-worker:latest 548MB`, `release-trace-full-frontend:latest 75.7MB`. |
| **PASS** | All six services healthy: `api`, `worker`, `postgres`, `rabbitmq`, `rustfs`, `frontend`. |
| **PASS** | `GET :8081/actuator/health/readiness` → `{"status":"UP"}` · `GET :5173/healthz` → `ok` · `GET :5173/` → `200 text/html` · SPA deep route `/releases/RLX-TEST` → `200` · `/api/v1/releases` through Nginx → `401` (auth required, correct) · `/actuator/prometheus` → `200` with Micrometer series. |

Real bugs found and fixed while bringing the stack up:
1. RabbitMQ in the full stack failed with `Error when reading /var/lib/rabbitmq/.erlang.cookie: eacces`; the named volume on `/var/lib/rabbitmq` was the cause, so the service runs without one (queue state is intentionally ephemeral locally).
2. `/actuator/prometheus` returned `401`, so Prometheus could not scrape. It is now permitted in the security chain (health + prometheus public; `/actuator/metrics` stays authenticated).
3. The dependency-only stack and the full stack both publish RustFS `9001`; they cannot run simultaneously. Stop one first.

Compose validation: `docker compose config -q` passes for `docker-compose.yml`, `docker-compose.full.yml`, `docker-compose.full.yml + monitoring`, and `docker-compose.yml + monitoring`.

## Secret scan — gitleaks

| Result | Evidence |
| --- | --- |
| **PASS** | Working tree: `no leaks found`. |

Earlier assessments recorded `GITLEAKS=UNAVAILABLE`. A first real scan found 11 `generic-api-key` hits in test fixtures and one `curl-auth-user` hit in a runbook. `.gitleaks.toml` now allowlists only the documented test fixtures (the dev-only JWT fixture and `local-test-*` values), and the runbook no longer contains credential-shaped commands. Full-history scan is reported with the commit below.

## Not verified here

| Item | Status | Exact command |
| --- | --- | --- |
| GitHub Actions run | **UNVERIFIED** — no remote, nothing pushed | push a branch and open a PR |
| Jenkins pipeline | **UNVERIFIED** — no Jenkins instance/job | create a Pipeline job from `Jenkinsfile` |
| `terraform validate` / `plan` | **UNVERIFIED** — `terraform` not installed | `cd infra/terraform && terraform init -backend=false && terraform validate` |
| `helm lint` / `template` | **UNVERIFIED** — `helm` not installed | `helm template release-trace infra/helm/release-trace -f infra/helm/release-trace/values-dev.yaml` |
| Real SMTP delivery | **UNVERIFIED** — no SMTP credentials; failures are recorded as `FAILED`, never faked as sent | configure `SMTP_*` and request feedback |
| Prometheus/Grafana overlay data | **UNVERIFIED** — overlay validated, not launched with a scrape window | `docker compose -f docker-compose.full.yml -f docker-compose.monitoring.yml up -d` |
| SLO measurements | **NOT MEASURED** — proposals only in `docs/MONITORING.md` | — |

## Packaging — clean-folder verification

Archive built from the merged `main` HEAD with `git archive --format=zip -o release-trace-dev.zip HEAD`, so only tracked files are included (no `.env`, no `.git`, no build output).

| Check | Result |
| --- | --- |
| Extraction | **PASS** — 187 files extracted to a fresh temp folder outside the repository |
| Required paths present | **PASS** — `.env.example`, `README.md`, `backend/pom.xml`, `frontend/package.json`, `docker-compose.full.yml`, `Jenkinsfile`, `docs/DEPLOYMENT.md`, `infra/terraform/main.tf`, `infra/helm/release-trace/Chart.yaml`, screenshots |
| Forbidden paths absent | **PASS** — `.env`, `.git`, `node_modules`, `backend/target`, `frontend/dist`, `frontend/playwright-report` |
| Backend build + tests from the extracted copy | **PASS** — `Tests run: 36, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS` (2:17 min) |
| Frontend install + checks from the extracted copy | **PASS** — `npm ci` (238 packages), lint + typecheck + `✓ built in 4.72s` |

Exact archive size and SHA-256 are reported alongside the delivered file; they change with every commit, so they are not stored in this document.

## Final state

- 187 tracked files; archive built from `main` HEAD with `git archive` (no `.env`, `.git`, `.logs`, `node_modules`, `target`, `dist`).
- After the clean-folder build above, only documentation changed (`.env.example`, `README.md`, `docs/ARCHITECTURE.md`, `docs/DEMO.md`, `docs/FINAL_REPORT.md`, `docs/SYLLABUS_MAPPING.md` — verifiable with `git diff --name-only <clean-folder-commit>..HEAD`). No application code, test, or build file changed, so the recorded build and test results still describe this archive.
- Documentation now matches shipped behaviour: the workspace UI exists, the local API port is 8081, and `PUBLIC_RATE_LIMIT_PER_MINUTE` / `DEV_SAMPLE_EVENTS` are documented in `.env.example`.
- Machine state after verification: no containers running (`docker ps -q | wc -l` → `0`); both Compose projects torn down, volumes retained.
