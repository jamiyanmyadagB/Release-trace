# Deployment guide

Release-Trace runs as two Spring Boot processes (API and worker), one Nginx-served
React bundle, and three backing services (PostgreSQL, RabbitMQ, RustFS). Nothing
here pushes or applies to a shared environment; every cluster command is a
human-approved step.

## 1. Local development (host-run apps)

```bash
cp .env.example .env                  # PowerShell: Copy-Item .env.example .env
./scripts/start-dev.ps1               # or: docker compose up -d
mvn -Dstart-class=com.releasetrace.ReleaseTraceApplication -f backend/pom.xml spring-boot:run
mvn -Dstart-class=com.releasetrace.worker.WorkerApplication -f backend/pom.xml spring-boot:run
cd frontend && npm ci && npm run dev
```

- API: `http://localhost:${SERVER_PORT}` (8081 when Jenkins owns 8080).
- Frontend: `http://localhost:5173`, proxying `/api` and `/actuator` to the API.
- Dependencies only: `docker-compose.yml` (PostgreSQL 16, RabbitMQ 3.13, RustFS).
- Stop without deleting data: `./scripts/stop-dev.ps1` or `docker compose stop`.

## 2. Full container stack

```bash
docker compose -f docker-compose.full.yml up -d --build
open http://localhost:${FRONTEND_PORT:-5173}
```

| Service | Image | Port |
| --- | --- | --- |
| api | `backend/Dockerfile` (multi-stage, non-root) | `${API_PORT:-8081}` → 8080 |
| worker | `backend/Dockerfile.worker` (same pom, worker start class) | none |
| frontend | `frontend/Dockerfile` + Nginx | `${FRONTEND_PORT:-5173}` → 80 |
| postgres / rabbitmq / rustfs | upstream images | internal + management UIs |

Both backend images share one build stage, so `docker compose build` compiles the
project once per target. The API image ships a `HEALTHCHECK` against
`/actuator/health/readiness`; the frontend against `/healthz`.

### Required configuration

| Variable | Required | Notes |
| --- | --- | --- |
| `JWT_SIGNING_SECRET` | yes | Base64 32-byte key. `openssl rand -base64 32`. The Compose fallback is local-only. |
| `DATABASE_URL` | yes (containers) | `jdbc:postgresql://postgres:5432/releasetrace` |
| `POSTGRES_*` | yes | Must match the PostgreSQL service. |
| `RABBITMQ_HOST/PORT/USER/PASSWORD` | yes | Broker connection. |
| `GITHUB_WEBHOOK_SECRET` | optional | Without it the GitHub endpoint rejects deliveries. |
| `GITLAB_WEBHOOK_TOKEN` | optional | Same for GitLab. |
| `SMTP_*`, `MAIL_FROM` | optional | Without them email delivery is recorded as `FAILED`, never faked as sent. |
| `FRONTEND_ORIGIN` | yes | Exact CORS origin, e.g. `http://localhost:5173`. |
| `DEV_SAMPLE_EVENTS` | optional | `true` exposes the ADMIN-only sample-event endpoint. Never enable in production. |
| `SERVER_PORT` | optional | Defaults to 8080. |

Migrate with Flyway on startup (`spring.flyway.enabled=true`); `ddl-auto` is
`validate`, so a schema/entity mismatch fails the boot instead of silently altering
tables.

## 3. Kubernetes

Two equivalent descriptions exist:

- Helm chart — `infra/helm/release-trace/` (`helm template`/`helm upgrade --dry-run`).
- Terraform module — `infra/terraform/modules/release-trace/` (namespace, secret,
  config map, API/worker deployments with readiness+liveness probes, service,
  optional ingress).

```bash
# Terraform: validate/plan only
cd infra/terraform && terraform init -backend=false && terraform validate
cd envs/dev && terraform init && terraform plan

# Helm: render locally, never install without approval
helm template release-trace infra/helm/release-trace -f infra/helm/release-trace/values-dev.yaml
```

Pods run non-root with a read-only root filesystem and all capabilities dropped.
Secrets are injected as environment variables from the cluster Secret; they are
never baked into images or committed.

## 4. Continuous integration / delivery

- **GitHub Actions** (`.github/workflows/ci.yml`): `backend-build-test`
  (`mvn verify`, which includes the Testcontainers integration suite),
  `frontend-lint-build` (`npm ci && npm run check`), `compose-config` (validates all
  three Compose files), and `gitleaks`.
- **Jenkins** (`Jenkinsfile`): checkout → gitleaks → backend verify → frontend check
  → Compose validation → image build → smoke test on 8081/5173 → teardown. JUnit
  results are archived from `backend/target/surefire-reports`.
- Images are `docker compose build` outputs today; publishing to a registry
  (GHCR/ECR) and pinning digests is the remaining step before a real cluster deploy.

## 5. Release and rollback

1. Merge to `main` only after CI is green and `docs/VERIFICATION_LOG.md` is updated.
2. Tag the commit; build and push images with that tag.
3. Deploy with `helm upgrade --install` or `terraform plan`/approved apply.
4. Rollback: `helm rollback release-trace <revision>`, or redeploy the previous image
   tag. Database rollbacks are **not** automated — Flyway migrations are forward-only,
   so a schema-breaking change needs an explicit expand/contract plan.

## 6. Smoke checks after any deploy

```bash
curl -fsS http://<host>:<port>/actuator/health/readiness   # {"status":"UP"}
curl -fsS http://<host>:<port>/actuator/health/liveness    # {"status":"UP"}
curl -fsS http://<frontend>/healthz                        # ok
```

Then sign in, open the dashboard, and confirm the ledger and audit screens render
persisted records rather than placeholders.
