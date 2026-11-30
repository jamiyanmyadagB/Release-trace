# Monitoring and observability

## Health endpoints

| Endpoint | Auth | Meaning |
| --- | --- | --- |
| `GET /actuator/health` | public | Aggregate status. Details hidden (`show-details: never`). |
| `GET /actuator/health/readiness` | public | `UP` only when required dependencies (DB, broker) are usable. Used by Compose, Kubernetes readiness and Nginx checks. |
| `GET /actuator/health/liveness` | public | Process liveness only. Used by Kubernetes liveness. |
| `GET /actuator/metrics` | public | Micrometer metric catalogue. |
| `GET /actuator/prometheus` | public | Prometheus exposition format (added with `micrometer-registry-prometheus`). |

Metrics carry the common tag `application="release-trace"`. Everything else
(HTTP server requests, JVM, HikariCP, Tomcat, RabbitMQ connection factory) comes
from Spring Boot's default instrumentation — no custom business counters exist yet,
so an empty dashboard on a fresh stack is expected until traffic flows.

## Local Prometheus + Grafana

```bash
docker compose -f docker-compose.full.yml -f docker-compose.monitoring.yml up -d
# Prometheus http://localhost:9090  ·  Grafana http://localhost:3001 (admin/admin)
```

- Scrape config: `infra/monitoring/prometheus/prometheus.yml` (15s interval,
  target `api:8080`, path `/actuator/prometheus`).
- Grafana is provisioned as code: datasource
  `infra/monitoring/grafana/provisioning/datasources/prometheus.yml` and the
  dashboard `.../dashboards/release-trace.json`. Nothing is clicked together, so
  `docker compose down -v` cannot destroy it and the file is reviewable in a PR.
- Dashboard panels: request rate by URI, p95 latency, JVM heap, HikariCP
  active/idle/pending connections, process uptime.

Host-run API (not in Compose)? Point Prometheus at
`host.docker.internal:8081` instead of `api:8080`, or run
`curl localhost:8081/actuator/prometheus` and paste into Prometheus's UI.

## What is monitored and what is not

- **Covered:** process liveness, dependency readiness, HTTP traffic and latency,
  JVM memory, DB connection pool pressure, uptime.
- **Not covered (honest gaps):** queue depth and DLQ size (needs a RabbitMQ
  exporter), delivery-attempt business counters (would need custom Micrometer
  counters in `FeedbackService`), and any SLO measurement over real traffic.
- **SLOs:** the proposed objectives are 99.5% availability of `/actuator/health/readiness`
  and p95 < 400 ms for `GET /api/v1/releases`. These are **proposals**, not
  measured results; nothing in this repository has produced a multi-day sample.

## Logging

- Backend logs go to stdout (container logs / terminal). Levels are configured
  under `logging.level.com.releasetrace` (default `INFO`).
- Webhook receipts, evidence rows and email attempts are persisted in PostgreSQL,
  so the audit trail survives restarts; logs are not the audit source of truth.
- Never log request bodies for auth or webhook endpoints, and never log secret
  values. The settings API exposes configured/not-configured booleans only.

## Alerting ideas (not implemented)

Queue depth > 100 for 10 min, any `FAILED` email delivery rate > 10% over 15 min,
`hikaricp_connections_pending` > 0 sustained, and readiness flapping more than
3 times in 10 min. These need the RabbitMQ exporter and business counters above
before they can be wired into Alertmanager.
