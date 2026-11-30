# Troubleshooting runbook

Symptom → diagnosis → fix. Every command is read-only unless the fix says otherwise.

## The API exits with `Could not resolve placeholder 'JWT_SIGNING_SECRET'`

`JWT_SIGNING_SECRET` is missing from the environment the process can see.
`application.yml` imports `./.env` **and** `../.env`, so both the repo root (host
runs from `backend/`) and container working directories are covered.

```bash
ls -l .env                       # must exist at the repo root
grep -c '^JWT_SIGNING_SECRET=' .env
openssl rand -base64 32           # paste into .env if the value is empty
```

Never paste the value into chat, a commit, or a screenshot.

## "The app signs me in, then immediately shows the sign-in screen"

Check the browser origin against `FRONTEND_ORIGIN`. Spring's CORS only allows the
exact origin, and the refresh POST returns **403** (not 401) when it differs:

- Open `http://localhost:5173` (matching the default), not `http://127.0.0.1:5173`.
- If you change ports, update `FRONTEND_ORIGIN` in `.env` and restart the API.

Same symptom after many reloads in one minute? The public rate limiter (20
requests/min per IP per path) returns 429 for `register`, `login`, `refresh` and
the webhook endpoint. Raise `PUBLIC_RATE_LIMIT_PER_MINUTE` for a test run; keep the
default in shared environments.

## Backend tests all "pass" but doctests/integration suites are skipped

`mvn verify` showing `Skipped: 16` means Testcontainers could not reach Docker and
`@Testcontainers(disabledWithoutDocker = true)` silently disabled the suites.
Docker Engine 29 requires API >= 1.40 while docker-java defaults to 1.32, so the
engine answers with an empty HTTP 400 and Testcontainers reports
"Could not find a valid Docker environment".

```bash
docker version --format 'server={{.Server.Version}} api={{.Server.APIVersion}} min={{.Server.MinAPIVersion}}'
```

`backend/src/test/resources/docker-java.properties` pins `api.version=1.44`. If the
skips return, confirm that file is on the test classpath and that Docker Desktop is
running (`docker info`). A run with `Skipped: 0` and 36 tests is the real signal.

## `mvn spring-boot:run` starts on 8080, but Jenkins needs 8080

Set `SERVER_PORT=8081` in `.env`. The Vite proxy follows the same value, so the
frontend keeps working without edits. `./scripts/setup-check.ps1` reports which
port is occupied.

## Webhook deliveries return 401 / 403

- GitHub: `X-Hub-Signature-256` must be computed over the **raw** body with the
  exact `GITHUB_WEBHOOK_SECRET`. A proxy that rewrites the body breaks it.
- GitLab: the `X-Gitlab-Token` must equal `GITLAB_WEBHOOK_TOKEN`.
- If the secret is unset, the endpoint rejects everything by design. Check
  `GET /api/v1/settings/integrations/status` (ADMIN) for configured booleans.

## Webhook accepted (202) but nothing is processed

```bash
docker compose logs rabbitmq --tail 50
# Queue depth and consumer count, straight from the broker container:
docker compose exec rabbitmq rabbitmqctl list_queues name messages consumers
# Or open the management UI at http://localhost:15672 and sign in with your own
# .env credentials. Never paste credentials into a shell one-liner you commit.
```

- Message sitting in `evidence.collection.queue` → the worker is not running
  (`mvn -Dstart-class=com.releasetrace.worker.WorkerApplication -f backend/pom.xml spring-boot:run`).
- Message in `evidence.collection.dlq` → malformed payload or repeated worker
  failure; the receipt row records the error. The DLQ is the record of what could
  not be processed — inspect before purging.
- Repeating the same delivery ID is deduplicated by design (202, no new queue entry).

## Email shows `FAILED` instead of `SENT`

Expected when SMTP is not configured: the API records a failed attempt rather than
claiming delivery. Configure `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`,
`SMTP_PASSWORD`, `MAIL_FROM`, then request feedback again. Mailtrap's sandbox
captures messages instead of delivering them; real SMTP delivery has **not** been
verified in this project.

## Feedback link says it is invalid or expired

Tokens are random, stored only as SHA-256 hashes, expire after 14 days and accept a
single response. Check the `feedback_requests` row: `status` `ANSWERED` or
`EXPIRED` both stop further submissions. Issue a new request from the Feedback
screen (ADMIN).

## Docker builds fail with `x509: certificate signed by unknown authority`

The machine's TLS interception is not trusted by the Docker daemon. This blocked
`docker.io` pulls during development. Workarounds: pull the same tag from an
allowed mirror and tag it locally, or configure Docker Desktop to trust the
corporate CA. CI runners are unaffected.

## `docker compose up` says a port is already allocated

`./scripts/setup-check.ps1` lists the offending port. Stop the other process, or
change `POSTGRES_PORT` / `RABBITMQ_PORT` / `SERVER_PORT` / `FRONTEND_PORT` in `.env`.

## Playwright E2E fails on the first navigation

- The Vite dev server and the API must both be running; the suite reuses an
  existing server on `http://localhost:5173`.
- Use `localhost`, not `127.0.0.1` (see the CORS note above).
- Rate-limit 429s show up as an unexpected sign-in screen; run the API with a
  higher `PUBLIC_RATE_LIMIT_PER_MINUTE` for a full suite.

## Reset local state

```bash
./scripts/stop-dev.ps1                   # keeps volumes
docker compose down -v                   # deletes PostgreSQL and RustFS data
```

`down -v` is destructive. Never run it against a database whose release records
you still need.
