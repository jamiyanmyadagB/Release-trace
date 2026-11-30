# Your turn: local setup and secrets

## Status update — 2026-11-30 (workspace UI + DevOps deliverables)

Everything below was run on this machine against the real stack; anything that could not run is labelled UNVERIFIED.

**Verified here:**

- `mvn -B -f backend/pom.xml verify` → 36 tests, 0 failures, 0 errors, **0 skipped**. Integration suites no longer silently skip: `backend/src/test/resources/docker-java.properties` pins `api.version=1.44` so docker-java can talk to Docker Engine 29 (which rejects its default 1.32 handshake with an empty HTTP 400).
- `npm --prefix frontend run check` → lint + typecheck + Vite build.
- Playwright: `cd frontend && npx playwright test` → 11 passing tests. Screenshots land in `docs/screenshots/` at 375/768/1280px in Cream and Ink.
- Gitleaks over the working tree and history → no leaks.
- API on 8081: `/actuator/health/readiness` = `{"status":"UP"}`, Flyway at V6.
- `docker compose config -q` for the dependency stack, full stack, and monitoring overlay; frontend image builds.

**UNVERIFIED here:** remote GitHub Actions/Jenkins runs (no remote is configured, nothing pushed), `terraform validate`/`terraform plan` and `helm template` (CLIs not installed), real SMTP delivery, and any multi-day SLO measurement.

**Running the app for UI work:**

```bash
./scripts/start-dev.ps1
mvn -Dstart-class=com.releasetrace.ReleaseTraceApplication -f backend/pom.xml spring-boot:run
cd frontend && npm.cmd ci && npm.cmd run dev      # open http://localhost:5173
```

- Browse `http://localhost:5173`, **not** `http://127.0.0.1:5173`: `FRONTEND_ORIGIN` must match exactly or the refresh POST fails with 403 and the app falls back to sign-in.
- A full Playwright run makes many `refresh` calls; raise `PUBLIC_RATE_LIMIT_PER_MINUTE` (default 20) for the API process when running the whole suite, e.g. `PUBLIC_RATE_LIMIT_PER_MINUTE=500 mvn ... spring-boot:run`.
- `DEV_SAMPLE_EVENTS=true` adds an ADMIN-only "Send sample GitHub event" card on Settings (localhost only).

**Container stack:** `docker compose -f docker-compose.full.yml up -d --build`, then <http://localhost:5173>. Monitoring: add `-f docker-compose.monitoring.yml` (Prometheus 9090, Grafana 3001). See `docs/DEPLOYMENT.md` and `docs/MONITORING.md`.

---

This is the handoff checklist for running the project on Windows with VS Code, Ubuntu/WSL2, and Docker Desktop. Start with the five-step [README quickstart](../README.md#quickstart-windows--vs-code). Do not commit `.env`, real credentials, webhook secrets, or generated access tokens.

## Before you start

- Install Java 21, Node.js 20+, Maven 3.9+, Git, and Docker Desktop. Start Docker Desktop and confirm `docker info` succeeds in the shell you will use.
- Copy the example file from the repository root: `Copy-Item .env.example .env` in PowerShell, or `cp .env.example .env` in WSL. Edit `.env` locally; it is ignored by Git.
- If Jenkins owns port 8080, set `SERVER_PORT=8081` in the root `.env`. The setup check and Vite development proxy follow this value; 8080 remains the project default.
- Run `./scripts/setup-check.ps1` from PowerShell. Start dependencies with `./scripts/start-dev.ps1`. Use `./scripts/stop-dev.ps1` to stop services without deleting their data volumes. Do not use `docker compose down -v` unless you intentionally want to erase local PostgreSQL and RustFS data.
- Run the API and worker in separate terminals as shown in the README. Use `npm.cmd` from PowerShell if `npm.ps1` is blocked by the execution policy; this avoids changing the machine-wide policy.

## Every variable in `.env.example`

The table reflects the current configuration files. “Not wired” means the variable is present as a placeholder but the current application has no code that consumes it.

| Variable | What you should set/check | Current use |
|---|---|---|
| `POSTGRES_HOST` | Keep `localhost` for the host-run API. If you change the host, update `DATABASE_URL` too. | Not read directly by the current app or Compose file. |
| `POSTGRES_PORT` | Keep `5432` unless that host port is busy. If changed, update the port in `DATABASE_URL` to match. | Compose host-port mapping. |
| `POSTGRES_USER` | Keep in sync with your local Compose database. | Used by Compose and Spring datasource configuration. |
| `POSTGRES_PASSWORD` | Local development placeholder only; choose a private value if desired and keep it in `.env`. | Used by Compose and Spring datasource configuration. |
| `POSTGRES_DB` | Keep the name aligned with the database name in `DATABASE_URL`. | Used by Compose to create the local database. |
| `DATABASE_URL` | Default: `jdbc:postgresql://localhost:5432/releasetrace`. Update it if the host, port, or database name changes. | Spring datasource URL. |
| `RABBITMQ_HOST` | Keep `localhost` while the API and worker run on the host. | Spring RabbitMQ connection. |
| `RABBITMQ_PORT` | Keep `5672` unless the host port is changed; if changed, keep the Compose mapping aligned. | Compose host-port mapping and Spring connection. |
| `RABBITMQ_MANAGEMENT_PORT` | Keep `15672` unless the management UI port is busy. | Compose management UI port mapping. |
| `RABBITMQ_USER` | Keep in sync with the local broker. | Used by Compose and Spring. |
| `RABBITMQ_PASSWORD` | Local development placeholder only; keep the same value for Compose and Spring. | Used by Compose and Spring. |
| `GITHUB_WEBHOOK_SECRET` | Replace the example string with a private random value before accepting GitHub webhooks. Configure the same secret in the GitHub webhook settings. | GitHub request-signature verification. |
| `GITLAB_WEBHOOK_TOKEN` | Replace the example string with a private random value before accepting GitLab webhooks. Configure the same token in the GitLab webhook settings. | GitLab shared-token verification. |
| `RUSTFS_ENDPOINT` | Default local API address is `http://localhost:9000`. | Not wired to application storage code yet. |
| `RUSTFS_API_PORT` | Keep `9000` unless that host port is busy. | Compose RustFS API port mapping. |
| `RUSTFS_CONSOLE_PORT` | Keep `9001` unless that host port is busy. | Compose RustFS console port mapping. |
| `RUSTFS_ACCESS_KEY` | Local development value; change it if desired, keeping the matching secret key. | Configures the RustFS container. |
| `RUSTFS_SECRET_KEY` | Local development placeholder only; use a private value for your machine. | Configures the RustFS container. |
| `RUSTFS_BUCKET` | The example names a future document bucket. | Not wired; the app does not create a bucket or upload artifact/document binaries. |
| `SERVER_PORT` | Default is `8080`. Set `8081` when Jenkins uses 8080. Use the same port for API URLs and any webhook tunnel. | Spring Boot API port and Vite `/api`/`/actuator` proxy target. |
| `FRONTEND_ORIGIN` | Keep `http://localhost:5173` for the local Vite development server. | Spring CORS allowed origin. |
| `JWT_SIGNING_SECRET` | Required to start the API. The example is explicitly local-only; before any shared environment, replace it with a private random 32-byte Base64 key. | Signs and verifies access tokens. |
| `JWT_ACCESS_TOKEN_MINUTES` | Default `15`; change only if you intentionally want another local token lifetime. | Access-token lifetime. |
| `JWT_REFRESH_TOKEN_DAYS` | Default `7`; change only if you intentionally want another local refresh lifetime. | Refresh-token lifetime and cookie age. |
| `REFRESH_COOKIE_SECURE` | Keep `false` for local HTTP. Set `true` behind HTTPS. | Adds the Secure attribute to the refresh cookie. |
| `SMTP_HOST` | Optional. For a test sandbox use the host shown in Mailtrap’s SMTP integration settings. | Spring Boot mail connection settings; not a product email feature. |
| `SMTP_PORT` | Optional. Use the port displayed for the selected Mailtrap integration; the example is `2525`. | Spring Boot mail connection settings. |
| `SMTP_USERNAME` | Optional. Copy the sandbox SMTP username from Mailtrap. | Spring Boot mail authentication settings. |
| `SMTP_PASSWORD` | Optional. Copy the sandbox SMTP password from Mailtrap; do not paste it into chat or commit it. | Spring Boot mail authentication settings. |
| `MAIL_FROM` | Keep the example or choose a local test sender. | Not wired to an email-sending service yet. |
| `DEMO_SEED_PASSWORD` | Leave blank. | Not wired; there is no automatic demo-user seeding. |

`POSTGRES_HOST`, `RUSTFS_ENDPOINT`, `RUSTFS_BUCKET`, `MAIL_FROM`, and `DEMO_SEED_PASSWORD` are intentionally called out because their presence in the example file does not mean the application uses them today. PostgreSQL port and database changes must be reflected in both the Compose-facing variables and `DATABASE_URL`.

## Generate local secrets

Run these in WSL/Ubuntu from any directory. They print random values only in your terminal; paste each into the corresponding line in the ignored `.env` file. Do not paste the values into chat, screenshots, Git issues, or commits.

```bash
openssl rand -base64 32   # JWT_SIGNING_SECRET
openssl rand -hex 32      # GITHUB_WEBHOOK_SECRET
openssl rand -hex 32      # GITLAB_WEBHOOK_TOKEN
```

For local use, set `JWT_SIGNING_SECRET` to the first output and the webhook values to the next two outputs. If a provider webhook is not being tested, its secret can remain unset and that provider will not accept authenticated deliveries. Never reuse the example development passwords or local JWT key in a shared environment.

## Mailtrap SMTP sandbox

Mailtrap’s Email Sandbox captures test messages in a sandbox and does not deliver them to real recipients. To retrieve its SMTP values, sign in, open **Sandboxes**, open the sandbox (often named **My Sandbox**), select **Integration**, choose **SMTP**, then copy Host, Port, Username, and Password into `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, and `SMTP_PASSWORD`. The exact port is displayed with the credentials. [1] [2]

These settings only configure Spring’s mail client. Release-Trace does not currently implement stakeholder notifications or an email-sending workflow, so adding Mailtrap credentials does not create that feature. Without SMTP credentials the mail health component can report `DOWN`; use `/actuator/health/readiness` to check whether the application’s required services are ready. The sandbox is for testing only; use Mailtrap’s separate live-sending setup only if a future implementation is explicitly authorized to send real email. [2]

## Webhooks, tunnel, and CI secrets

For a local GitHub test, set `GITHUB_WEBHOOK_SECRET` in `.env`, start the API, then expose the configured API port with `ngrok http 8080` or `ngrok http 8081`. In GitHub, open **Settings → Webhooks**, add the tunnel URL ending in `/api/v1/webhooks/github`, choose JSON, and enter the exact same secret. Keep the tunnel URL private and stop the tunnel after the test. The app verifies GitHub’s signature and deduplicates delivery IDs.

For GitLab, set `GITLAB_WEBHOOK_TOKEN` locally and configure the same token in the project webhook settings. The reduced adapter accepts Push Hook, Merge Request Hook, and Pipeline Hook events. The worker currently validates queued JSON and marks webhook receipts processed; it does not turn provider webhooks into release records or normalized CI evidence.

The CI workflow is defined in `.github/workflows/ci.yml`. It runs Maven verification, frontend `npm ci` plus lint/typecheck/build, and Gitleaks. A green workflow file is not evidence that a remote GitHub run occurred. At this checkpoint nothing has been pushed.

## UI redesign run note — branch audit unavailable (2026-11-30)

The required read-only branch audit could not run because the agent-managed terminal failed to create a process on all three attempts (`CreateProcessSecurityEnvironment` HRESULT `0x80070020`). No Git command executed, no source files or Git refs were changed, and the current branch, working-tree cleanliness, and existence of `feature/ui-redesign` are **UNVERIFIED**. The UI redesign stopped at the audit step as instructed.

### Baseline D6 report audit — UNVERIFIED

The branch/status and D6 report-diff audit was attempted twice through WSL. Both terminal launches failed before executing Git with `CreateProcessSecurityEnvironment` HRESULT `0x80070020`; no switch, staging, commit, or push occurred.

Exact command attempted:

```text
wsl.exe -e bash -lc "cd /mnt/d/7thsemester/DEVOPS_PROJECT && printf '\n=== STATUS ===\n' && git status --short --branch && printf '\n=== CURRENT BRANCH ===\n' && git branch --show-current && printf '\n=== BRANCHES ===\n' && git branch -vv && printf '\n=== RECENT COMMITS ===\n' && git log -4 --oneline --decorate && printf '\n=== D6 REPORT DIFF ===\n' && git diff -- docs/FINAL_REPORT.md docs/VERIFICATION_LOG.md && printf '\n=== HANDOFF DIFF ===\n' && git diff -- docs/YOUR_TURN.md"
```

Exact command attempted:

```powershell
Set-Location 'D:\7thsemester\DEVOPS_PROJECT'; Write-Output '=== STATUS ==='; git status --short --branch; Write-Output '=== CURRENT BRANCH ==='; git branch --show-current; Write-Output '=== TARGET BRANCH ==='; git branch --list feature/ui-redesign
```

## Baseline branch audit unavailable (2026-11-30)

The requested live audit and check for pending D6 report edits were attempted twice through WSL, but the terminal launcher failed before executing Git on both attempts (`CreateProcessSecurityEnvironment` HRESULT `0x80070020`). Current branch/status, pending D6 report changes, and commit state are **UNVERIFIED**. No Git switch, staging, commit, or push was performed.

Exact command attempted:

```text
wsl.exe -e bash -lc "cd /mnt/d/7thsemester/DEVOPS_PROJECT && printf '\n=== STATUS ===\n' && git status --short --branch && printf '\n=== CURRENT BRANCH ===\n' && git branch --show-current && printf '\n=== BRANCHES ===\n' && git branch -vv && printf '\n=== RECENT COMMITS ===\n' && git log -4 --oneline --decorate && printf '\n=== D6 REPORT DIFF ===\n' && git diff -- docs/FINAL_REPORT.md docs/VERIFICATION_LOG.md && printf '\n=== HANDOFF DIFF ===\n' && git diff -- docs/YOUR_TURN.md"
```

## Windows, WSL, and Docker notes

### Latest baseline branch audit — UNVERIFIED (2026-11-30)

The requested live branch/status and D6 report audit was attempted twice through WSL. Both terminal launches failed before executing Git with `CreateProcessSecurityEnvironment` HRESULT `0x80070020`. Current branch/status, pending D6 report edits, and commit state remain **UNVERIFIED**; no switch, stage, commit, or push occurred.

Exact command attempted:

```text
wsl.exe -e bash -lc "cd /mnt/d/7thsemester/DEVOPS_PROJECT && printf '\n=== STATUS ===\n' && git status --short --branch && printf '\n=== CURRENT BRANCH ===\n' && git branch --show-current && printf '\n=== BRANCHES ===\n' && git branch -vv && printf '\n=== RECENT COMMITS ===\n' && git log -4 --oneline --decorate && printf '\n=== D6 REPORT DIFF ===\n' && git diff -- docs/FINAL_REPORT.md docs/VERIFICATION_LOG.md && printf '\n=== HANDOFF DIFF ===\n' && git diff -- docs/YOUR_TURN.md"
```

- Open the same repository directory from WSL with `cd /mnt/d/7thsemester/DEVOPS_PROJECT`. Use a Linux filesystem copy (for example under `~/`) for Maven `target` builds if Windows-mounted filesystem permission errors occur.
- In PowerShell, run `npm.cmd` rather than `npm` if execution policy blocks `npm.ps1`. The project does not require changing the machine-wide execution policy.
- If Docker commands from WSL say permission denied, confirm Docker Desktop is running and that WSL integration is enabled for the Ubuntu distribution. Reopen the WSL shell after changing group or integration settings.

- Open the same repository directory from WSL with `cd /mnt/d/7thsemester/DEVOPS_PROJECT`. Use a Linux filesystem copy (for example under `~/`) for Maven `target` builds if Windows-mounted filesystem permission errors occur.
- In PowerShell, run `npm.cmd` rather than `npm` if execution policy blocks `npm.ps1`. The project does not require changing PowerShell’s machine-wide execution policy.
- If Docker commands from WSL say permission denied, confirm Docker Desktop is running and that WSL integration is enabled for the Ubuntu distribution. Reopen the WSL shell after changing group or integration settings.
- Check dependencies with `docker compose ps` and `docker compose logs postgres rabbitmq rustfs`. The Compose file uses RustFS; it does not need a private MinIO/Quay account.
- `./scripts/stop-dev.ps1` stops services but keeps named data volumes. Preserve them for another run; delete them only if you intentionally want a clean database and object store.

[1]: https://docs.mailtrap.io/email-sandbox/setup/sandbox-smtp-integration "Sandbox SMTP Integration"
[2]: https://docs.mailtrap.io/email-sandbox/overview "Email Sandbox Overview"


## Latest UI redesign audit attempt — UNVERIFIED (2026-11-30)

After the desktop checkpoint reported the environment ready, one fresh Windows terminal attempt also failed before Git executed (`CreateProcessSecurityEnvironment` HRESULT `0x80070020`; terminal session environment unavailable). No Git command output was produced, and no branch switch, staging, commit, or push occurred. Current branch/status, existence of `feature/ui-redesign`, and pending D6 edits remain **UNVERIFIED**.

Exact command attempted:

```powershell
git status --short --branch; git branch --show-current; git branch --list feature/d6-hardening feature/ui-redesign feature/h1-feedback; git log -4 --oneline --decorate; git diff --stat -- docs/FINAL_REPORT.md docs/VERIFICATION_LOG.md
```
