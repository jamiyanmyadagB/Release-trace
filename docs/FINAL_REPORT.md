# D6 final review report

**D6 checkpoint: held pending final live audit and repackaging.** Latest user-provided Git output shows `feature/d6-hardening` at `55cd7b3 (HEAD -> feature/d6-hardening) docs(d6): finalize D6 verification report`, with `docs/FINAL_REPORT.md` modified and `docs/VERIFICATION_LOG.md` untracked at the time. The H0 rerun then passed Maven verification (33 tests, no failures/errors/skips) and frontend lint/typecheck/build; npm reported two vulnerabilities (one moderate, one high). Gitleaks was unavailable, so no clean secret-scan claim is made. The final report/log commit, final ZIP, and fresh-folder verification of that final ZIP remain unverified. Prior fresh-ext4 archive builds and runtime checks passed as described below. The Windows PowerShell setup-check completed with all listed checks `[OK]`, including Java 21 and API port 8081.

## Phase history and observed scope

D5 was locally squash-merged into `main` as `b1d2dfb` after the approved merge. In the WSL output supplied for D5, Maven reported **33 tests, 0 failures, 0 errors, 0 skipped**. The local GitLab runtime output showed push, merge-request, and pipeline webhook receipts processed, and the repeated pipeline delivery was deduplicated. Nothing was pushed.

The current backend supports tenant-scoped releases, authenticated CI evidence submissions, signed/token-verified webhook intake, durable queuing, retry/dead-letter handling, and append-only evidence checksums/versioning. The React workspace is now implemented and verified (see the H2 completion section). The worker validates queued JSON and marks webhook receipts processed; it does not map provider events into releases or normalized evidence. Artifact endpoints store manifests, not binaries. Stakeholder email and document/PDF generation are not implemented. See the [D6 risk register](D6_RISK_REGISTER.md) for the ten remaining risks.

## D6 changes made

- `scripts/setup-check.ps1` now checks the API port selected by `SERVER_PORT`, defaulting to 8080, and no longer fails solely because Jenkins owns 8080 when the API is configured for 8081.
- The Java-version parser now recognizes `openjdk 21...` as well as `java 21...` and the quoted `version "21..."` format.
- `frontend/vite.config.ts` now reads the root `.env` `SERVER_PORT` for `/api` and `/actuator` proxy targets, defaulting to 8080.
- README quickstart is five steps, uses `npm.cmd ci`, documents the Jenkins/API port arrangement, and links the new docs.
- Architecture status now reflects D5 merged locally and D6 in progress.
- Added `docs/YOUR_TURN.md`, `docs/DEMO.md`, `docs/SYLLABUS_MAPPING.md`, and `docs/D6_RISK_REGISTER.md`.
- `.gitignore` excludes local Manus artifacts and `release-trace-dev.zip`.

## Gate results

| Gate | Result | Evidence / note |
|---|---|---|
| D5 Maven verify | **PASS** | User-provided WSL result: 33 tests; 0 failures, 0 errors, 0 skipped. This is the D5 result, not a D6 rerun. |
| D5 local GitLab runtime/deduplication | **PASS** | User-provided PostgreSQL output showed push, merge-request, and pipeline receipts `PROCESSED`; repeat pipeline delivery deduplicated. |
| D6 file-content review | **PASS** | Edited source and documentation files were read back successfully. This is a static content check only. |
| D6 branch/status and `git diff --check` | **PASS** | WSL output showed `feature/d6-hardening`, the expected modified/untracked D6 files, and `DIFF_EXIT=0`. No `.env` appeared in the shown status output. |
| D6 backend Maven verify | **PASS** | Fresh ZIP extraction on ext4: 33 tests, 0 failures, 0 errors, 0 skipped; Maven `BUILD SUCCESS`. |
| D6 frontend `npm ci` and `npm run check` | **PASS WITH ADVISORY** | Fresh ZIP extraction: `npm ci` and lint/typecheck/build completed; Vite build succeeded. npm reported 2 vulnerabilities (1 moderate, 1 high); no forced fix was applied. |
| D6 setup-check port behavior | **PASS** | Windows PowerShell output with `.env` set to `SERVER_PORT=8081` showed API port 8081 available. Node/npm, Docker Engine, `.env`, and all listed dependency ports also showed `[OK]`. |
| Latest H0 backend rerun (Nov. 30) | **PASS** | User-provided WSL output: `mvn -B -f backend/pom.xml verify`; 33 tests, 0 failures, 0 errors, 0 skipped; `BUILD SUCCESS`. |
| Latest H0 frontend rerun (Nov. 30) | **PASS WITH ADVISORY** | User-provided WSL output: `npm ci && npm run check`; lint, typecheck, and Vite build succeeded. npm reported 2 vulnerabilities (1 moderate, 1 high), a deprecated eslint warning, and a Tailwind no-utility-classes warning. |
| Latest H0 Gitleaks check | **UNVERIFIED** | User-provided output: `GITLEAKS=UNAVAILABLE`; no scan completed. |
| D6 active Java prerequisite | **PASS** | PowerShell output showed Temurin `openjdk 21.0.13.1`, with `C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot\bin\java.exe` first in `where.exe java`. Java 17 remains installed behind it. |
| D6 Java version parser compatibility | **PASS** | The pre-fix check falsely marked `openjdk 21...` missing. After the parser was fixed to recognize `openjdk` and `java` prefixes, the rerun reported `[OK] Java 21`. |
| D6 post-fix Windows setup-check | **PASS** | User-provided PowerShell output showed every listed check `[OK]`, including API port 8081, and ended with `Setup check complete.` |
| D6 Gitleaks scan | **UNVERIFIED** | `GITLEAKS=UNAVAILABLE` / prior exit 127; no scan completed. Do not treat this as a clean scan. |
| D6 API process startup | **PASS** | After sourcing the ext4 runtime copy's `.env`, user-provided log reported `Started ReleaseTraceApplication` and `process running`. |
| D6 API readiness/liveness | **PASS** | User-provided WSL `curl -i` results for both `/actuator/health/readiness` and `/actuator/health/liveness` were HTTP 200 with `{"status":"UP"}`. |
| D6 worker runtime startup | **PASS** | User-provided log reports a RabbitMQ connection and `Started WorkerApplication` with the process running. |
| D6 dependency cleanup | **PASS** | For the ZIP runtime test, PostgreSQL, RabbitMQ, and RustFS became healthy, then `docker compose stop` and `docker compose ps` showed no containers. Volumes were not removed. |
| D6 API/worker process cleanup | **PASS** | The ZIP test reported `API_FROM_ZIP=PASS` and `WORKER_FROM_ZIP=PASS`; afterward `APP_PROCESSES=STOPPED`. The earlier API PID 45728 was also stopped. |
| Portable ZIP from prior commit | **PASS — PRIOR VERSION ONLY** | WSL reported `FINAL_ZIP_CHECK=PASS entries=127` and `FINAL_ZIP_EXTRACT=PASS` from a fresh ext4 folder. It predates subsequent report/log changes and is not verified as the final package. |
| Fresh-folder test from prior portable ZIP | **PASS — PRIOR VERSION ONLY** | In `/home/koorkon/releasetrace-final-zip.2a2OmO`, Maven passed 33/33 tests, frontend checks/build passed (with the npm advisory above), API/worker classpaths were confirmed in that copy, and readiness/liveness both returned HTTP 200 `UP`. Those checks predate later report/log changes. |
| Remote GitHub Actions run | **UNVERIFIED / NOT RUN** | No push was made, by project rule. |
| Push or merge during D6 | **PASS — NONE ISSUED** | No D6 push or merge was issued. Do not push or merge without approval. |

## Remaining requirements to reach the final checkpoint

The API/worker processes and Compose dependencies are confirmed stopped without deleting volumes. The final branch/status audit confirmed `feature/d6-hardening`, the expected D6 paths, and `git diff --check` exit 0. Gitleaks remains UNVERIFIED because it was unavailable.

The D6 Conventional Commit `8f47341` is confirmed on `feature/d6-hardening`; the report now documents the safer archive procedure. Nothing was pushed or merged.

The D6 commit is `8f47341` (`chore(d6): harden local setup and handoff`) on `feature/d6-hardening`. The Windows PowerShell 5.1 command below was actually tried, but its ZIP used backslashes in entry paths and failed the WSL ext4 extraction test; it is recorded for traceability, not as the final packaging method. **Exact `Compress-Archive` command used:**

```powershell
Compress-Archive -Path "$stage\*" -DestinationPath "$root\release-trace-dev.zip" -Force -ErrorAction Stop
```

Create the final portable ZIP in WSL from committed `HEAD` using Python's standard `zipfile` library. Git archive staging excludes `.git` and untracked `.env`/secrets; the checks below reject tracked `.env*` files other than `.env.example`, and `.git`, `.manus`, `node_modules`, `target`, or `dist`. Gitleaks remains unavailable, so arbitrary tracked secret values are still UNVERIFIED.

```bash
cd /mnt/d/7thsemester/DEVOPS_PROJECT
set -euo pipefail
test "$(git branch --show-current)" = "feature/d6-hardening"
test -z "$(git status --porcelain)" || { echo "STOP: working tree is not clean"; exit 1; }
stage="$(mktemp -d "$HOME/releasetrace-package.XXXXXX")"
git archive --format=tar HEAD | tar -xf - -C "$stage"
python3 - "$stage" "$PWD/release-trace-dev.zip" <<'PY'
from pathlib import Path
import sys
from zipfile import ZIP_DEFLATED, ZipFile

root = Path(sys.argv[1])
output = Path(sys.argv[2])
files = sorted(path for path in root.rglob('*') if path.is_file())
blocked = {'.git', '.manus', 'node_modules', 'target', 'dist'}
for path in files:
    relative = path.relative_to(root)
    if any(part in blocked for part in relative.parts):
        raise SystemExit(f'Prohibited tracked path: {relative}')
    if relative.name == '.env' or (relative.name.startswith('.env.') and relative.name != '.env.example'):
        raise SystemExit(f'Prohibited environment file: {relative}')

with ZipFile(output, 'w', compression=ZIP_DEFLATED) as archive:
    for path in files:
        archive.write(path, path.relative_to(root).as_posix())

with ZipFile(output) as archive:
    names = archive.namelist()
    required = {'.env.example', 'README.md', 'backend/pom.xml', 'frontend/package.json'}
    missing = sorted(required.difference(names))
    if missing:
        raise SystemExit(f'Missing required archive entries: {missing}')
    if any('\\' in name for name in names):
        raise SystemExit('Non-portable backslash path found in ZIP')
print(f'ZIP_CONTENT_CHECK=PASS ({len(names)} entries)')
PY
```

Extract the final ZIP into a fresh WSL ext4 directory and rerun the backend/frontend checks from that extracted folder. Update the report with observed results, commit the report update, regenerate the ZIP from that final commit, and recheck the final archive.

For the final fresh-folder test, extract `release-trace-dev.zip` into a new WSL ext4 directory. Verify `.env`, `.git`, `target`, `node_modules`, and `dist` are absent while `.env.example` is present. Follow the README quickstart from that extracted folder, rerun Maven/frontend checks, start the local services/API/worker, confirm readiness, and stop services without deleting volumes. Update the archive and this report only from observed results.

## Final decision

D6 is **not at the final checkpoint yet**. The previously built portable ZIP and fresh-ext4 tests passed, but they predate the latest report/log edits. The agent-managed terminal and its WSL fallback failed to launch; since then, user-run WSL commands passed backend verification (33 tests, 0 failures/errors/skips), frontend lint/typecheck/build, and `git diff --check` (no findings). Gitleaks remains unavailable, and npm reported 1 moderate and 1 high vulnerability. The latest user-provided Git output showed `feature/d6-hardening` at `55cd7b3`, with the report modified and verification log untracked at that time. The final documentation commit, ZIP regeneration/metadata/exclusion checks, and fresh-folder verification of that final ZIP remain UNVERIFIED.

See [VERIFICATION_LOG.md](VERIFICATION_LOG.md) for the evidence and outstanding checks.

No push or D6 merge was made.

## H2 completion — workspace UI and DevOps deliverables (2026-11-30)

This supersedes the "not at the final checkpoint" decision above for the items listed here.

- **Backend suite is genuinely green**: 36 tests, 0 failures, 0 errors, **0 skipped**. Integration suites now run because `backend/src/test/resources/docker-java.properties` pins `api.version=1.44` for docker-java against Docker Engine 29.
- **Frontend**: all nine workspace screens implemented against real APIs with loading/empty/error states, a Cream/Ink theme toggle persisted per browser, reduced-motion support, and an ADMIN-only "Send sample GitHub event" control on Settings (localhost only, gated by `DEV_SAMPLE_EVENTS`). Missing workspace CSS was written from scratch (`frontend/src/styles/workspace.css`).
- **E2E/visual**: Playwright suite, 11 passing tests, 6 screenshots in `docs/screenshots/`. Two real layout defects were found by reviewing those screenshots and fixed.
- **DevOps**: multi-stage non-root images for API and worker (`backend/Dockerfile`, `Dockerfile.worker`), Nginx frontend image, `docker-compose.full.yml`, Prometheus/Grafana overlay with provisioned datasource and dashboard, `Jenkinsfile`, GitHub Actions job for Compose validation, modular Terraform (`infra/terraform/`), Helm chart (`infra/helm/release-trace/`), and the `DEPLOYMENT`, `MONITORING` and `TROUBLESHOOTING_RUNBOOK` docs.
- **Containers verified**: all six services healthy; API readiness `UP`; frontend `/healthz` `ok`; SPA deep link 200; `/api` through Nginx 401 without a session; `/actuator/prometheus` 200 after fixing a `401` bug.
- **Secrets**: gitleaks clean on the working tree; `.gitleaks.toml` allowlists only documented test fixtures.
- **Still UNVERIFIED**: remote CI/Jenkins execution (nothing pushed), `terraform`/`helm` CLI checks (not installed), real SMTP delivery, and any measured SLO.
