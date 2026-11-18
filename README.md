# Release-Trace

Release evidence, traced from commit to PDF. A Git push becomes an immutable,
auditable release record: **Release ID**, repository, commit, branch, status and an
exportable evidence document.

> **Day 1 of 7 — thin-slice skeleton.** Ingress, queueing and evidence storage are
> deliberately stubbed. Each following day adds one link without reshaping the
> modules that already exist.

## Pipeline

```
git push ──▶ webhook-receiver ──▶ RabbitMQ ──▶ worker ──▶ Postgres
                                                             │  (release ID + evidence)
                                                    dashboard ◀┘  live status · ledger · PDF export
```

## Repository layout

```
.
├── services/
│   ├── webhook-receiver/   FastAPI ingress (port 8000)
│   ├── worker/             queue consumer process (no consumer yet)
│   └── dashboard/          FastAPI + static UI (port 3000 → container 8000)
├── infra/
│   ├── helm/release-trace/ Kubernetes chart (Day 6)
│   └── grafana/dashboards/ observability (Day 7)
├── docs/                   architecture and runbooks
├── scripts/                local automation
├── .github/workflows/      CI: secret scan + compose smoke test
├── docker-compose.yml      local five-service stack
├── .env.example            sample environment (copy to `.env`)
└── .gitleaks.toml          secret scanning rules
```

## Day 1 surface

| Service | Host port | Endpoint | Response |
| --- | --- | --- | --- |
| webhook-receiver | 8000 | `GET /health` | `{"status": "ok", "service": "webhook-receiver"}` |
| webhook-receiver | 8000 | `POST /webhook/github` | `501` — implemented on Day 2 |
| worker | — | process only | logs readiness, exits cleanly on SIGTERM |
| dashboard | 3000 | `GET /health` | `{"status": "ok", "service": "dashboard"}` |
| dashboard | 3000 | `GET /api/status` | live `webhook-receiver` probe + `dashboard`, `rabbitmq`, `postgres`, `worker` |
| dashboard | 3000 | `GET /` | minimalist release console |

`/api/status` is honest about scope: `webhook-receiver` and `dashboard` are probed
live, while `rabbitmq`, `postgres` and `worker` report `configured` until Days 2-3
wire the real producer and consumer.

## Run it locally

```bash
cp .env.example .env
docker compose up -d --build

curl -f http://localhost:8000/health
curl -f http://localhost:3000/health

# Release console
open http://localhost:3000          # Linux: xdg-open, Windows: start

docker compose down -v
```

RabbitMQ management UI: <http://localhost:15672> (`releasetrace` / `devpassword`).

## Configuration

| Variable | Default | Used by |
| --- | --- | --- |
| `RABBITMQ_HOST` / `RABBITMQ_PORT` / `RABBITMQ_USER` / `RABBITMQ_PASSWORD` | `rabbitmq` / `5672` / `releasetrace` / `devpassword` | receiver, worker |
| `POSTGRES_HOST` / `POSTGRES_PORT` / `POSTGRES_USER` / `POSTGRES_PASSWORD` / `POSTGRES_DB` | `postgres` / `5432` / `releasetrace` / `devpassword` / `releasetrace` | worker, dashboard |
| `WEBHOOK_RECEIVER_URL` | `http://webhook-receiver:8000` | dashboard status probe |
| `PROBE_TIMEOUT_SECONDS` | `2.5` | dashboard status probe |
| `GITHUB_WEBHOOK_SECRET` | `changeme` (placeholder) | webhook receiver, Day 2 |

`.env` is git-ignored; `.env.example` holds placeholders only. CI runs `gitleaks`
over the full history, so a committed credential fails the build.

## Continuous integration

`.github/workflows/ci.yml` runs on every pull request and on pushes to `main`:

1. **secret-scan** — `gitleaks/gitleaks-action@v2` over a full-history checkout.
2. **compose-smoke** — builds the stack, waits for both health endpoints, verifies
   them with `curl -f`, then always tears down with `docker compose down -v`.

Organization-owned repositories also need a `GITLEAKS_LICENSE` secret for the
gitleaks action.

## Roadmap

| Day | Increment |
| --- | --- |
| 2 | GitHub webhook ingestion: HMAC verification, payload normalisation, RabbitMQ publish |
| 3 | Worker consumer, Postgres schema for releases and evidence |
| 4 | Evidence ledger API and release detail views |
| 5 | PDF evidence export |
| 6 | Helm chart, Kubernetes deployment |
| 7 | Grafana dashboards, SLOs and hardening |
