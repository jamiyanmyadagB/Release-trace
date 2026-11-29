# D6 final review report

**Checkpoint status: NOT READY TO CLAIM PASS.** D6 changes are on `feature/d6-hardening`, based on `b1d2dfb`; the initial Conventional Commit is confirmed as `8f47341`. The supplied WSL output confirms `git diff --check` exit 0, backend Maven verification exit 0, and frontend checks exit 0 in a fresh Linux-filesystem copy. The Windows PowerShell setup-check completes with `Setup check complete.` and all listed checks `[OK]`, including Java 21 and API port 8081. User-provided WSL runtime evidence confirms API and worker startup and HTTP 200 readiness/liveness responses. The three Compose dependencies were stopped without removing volumes. Gitleaks remains unavailable. Archive creation and the final zip test are still outstanding.

## Phase history and observed scope

D5 was locally squash-merged into `main` as `b1d2dfb` after the approved merge. In the WSL output supplied for D5, Maven reported **33 tests, 0 failures, 0 errors, 0 skipped**. The local GitLab runtime output showed push, merge-request, and pipeline webhook receipts processed, and the repeated pipeline delivery was deduplicated. Nothing was pushed.

The current backend supports tenant-scoped releases, authenticated CI evidence submissions, signed/token-verified webhook intake, durable queuing, retry/dead-letter handling, and append-only evidence checksums/versioning. The React app remains a foundation placeholder. The worker validates queued JSON and marks webhook receipts processed; it does not map provider events into releases or normalized evidence. Artifact endpoints store manifests, not binaries. Stakeholder email and document/PDF generation are not implemented. See the [D6 risk register](D6_RISK_REGISTER.md) for the ten remaining risks.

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
| D6 backend Maven `verify` | **PASS** | User-provided WSL result from a fresh ext4 verification copy: exit 0. The pasted summary did not include the test count. |
| D6 frontend `npm ci` and `npm run check` | **PASS** | User-provided WSL result from the same fresh ext4 verification copy: exit 0; Vite build completed. |
| D6 setup-check port behavior | **PASS** | Windows PowerShell output with `.env` set to `SERVER_PORT=8081` showed API port 8081 available. Node/npm, Docker Engine, `.env`, and all listed dependency ports also showed `[OK]`. |
| D6 active Java prerequisite | **PASS** | PowerShell output showed Temurin `openjdk 21.0.13.1`, with `C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot\bin\java.exe` first in `where.exe java`. Java 17 remains installed behind it. |
| D6 Java version parser compatibility | **PASS** | The pre-fix check falsely marked `openjdk 21...` missing. After the parser was fixed to recognize `openjdk` and `java` prefixes, the rerun reported `[OK] Java 21`. |
| D6 post-fix Windows setup-check | **PASS** | User-provided PowerShell output showed every listed check `[OK]`, including API port 8081, and ended with `Setup check complete.` |
| D6 Gitleaks scan | **UNVERIFIED** | `GITLEAKS=UNAVAILABLE` / prior exit 127; no scan completed. Do not treat this as a clean scan. |
| D6 API process startup | **PASS** | After sourcing the ext4 runtime copy's `.env`, user-provided log reported `Started ReleaseTraceApplication` and `process running`. |
| D6 API readiness/liveness | **PASS** | User-provided WSL `curl -i` results for both `/actuator/health/readiness` and `/actuator/health/liveness` were HTTP 200 with `{"status":"UP"}`. |
| D6 worker runtime startup | **PASS** | User-provided log reports a RabbitMQ connection and `Started WorkerApplication` with the process running. |
| D6 dependency cleanup | **PASS** | User-provided `docker compose stop` stopped PostgreSQL, RabbitMQ, and RustFS. `docker compose ps` showed no containers; volumes were not removed. |
| D6 API/worker process cleanup | **PASS** | User sent `kill -TERM 45728`; a subsequent process check reported `No API/worker Maven process found`. Compose dependencies are also stopped without deleting volumes. |
| Final `release-trace-dev.zip` | **UNVERIFIED — NOT GENERATED** | No archive was produced or reported yet. |
| Fresh-folder test from the final zip | **UNVERIFIED — NOT RUN** | Backend/frontend passed in a fresh copy of the working tree, not from the final zip. A fresh folder on the same PC is not a separate clean machine. |
| Remote GitHub Actions run | **UNVERIFIED / NOT RUN** | No push was made, by project rule. |
| Push or merge during D6 | **PASS — NONE ISSUED** | No D6 push or merge was issued. Do not push or merge without approval. |

## Remaining requirements to reach the final checkpoint

The API/worker processes and Compose dependencies are confirmed stopped without deleting volumes. The final branch/status audit confirmed `feature/d6-hardening`, the expected D6 paths, and `git diff --check` exit 0. Gitleaks remains UNVERIFIED because it was unavailable.

The D6 Conventional Commit `8f47341` is confirmed on `feature/d6-hardening`; the report now documents the safer archive procedure. Nothing was pushed or merged.

The D6 commit is `8f47341` (`chore(d6): harden local setup and handoff`) on `feature/d6-hardening`; the WSL output showed a clean tree at that point. Run the following sequence from committed `HEAD` on the feature branch. It builds the staging tree from the committed Git archive, so `.git`, untracked `.env`/secrets, build outputs, dependencies, and local tooling files are not copied. It stops if prohibited output directories or `.env` files were accidentally tracked. Gitleaks remains unavailable, so this does not establish that arbitrary tracked files contain no secret values. **Record the exact `Compress-Archive` command used after running it.**

```powershell
$root = 'D:\7thsemester\DEVOPS_PROJECT'
$ErrorActionPreference = 'Stop'
$tracked = @(git -C $root ls-files)
$forbidden = $tracked | Where-Object { ($_ -match '(^|/)\.env($|\.)' -and $_ -ne '.env.example') -or $_ -match '(^|/)(\.manus|node_modules|target|dist)(/|$)' }
if ($forbidden) { throw "Remove prohibited tracked paths before packaging: $($forbidden -join ', ')" }
$stage = Join-Path $env:TEMP ("release-trace-package-" + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $stage | Out-Null
$tarPath = Join-Path $env:TEMP ("release-trace-package-" + [guid]::NewGuid().ToString('N') + '.tar')
git -C $root archive --format=tar "--output=$tarPath" HEAD
if ($LASTEXITCODE -ne 0) { throw 'git archive failed' }
tar -xf $tarPath -C $stage
if ($LASTEXITCODE -ne 0) { throw 'tar extraction failed' }
Compress-Archive -Path "$stage\*" -DestinationPath "$root\release-trace-dev.zip" -Force -ErrorAction Stop
if (-not (Test-Path (Join-Path $root 'release-trace-dev.zip'))) { throw 'Archive file was not created' }

Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::OpenRead((Join-Path $root 'release-trace-dev.zip'))
$entries = @($zip.Entries | ForEach-Object { $_.FullName })
$zip.Dispose()
$required = @('.env.example', 'README.md', 'backend/pom.xml', 'frontend/package.json')
$missing = $required | Where-Object { $_ -notin $entries }
$forbiddenEntries = $entries | Where-Object { (($_ -match '(^|/)\.env($|\.)') -and $_ -ne '.env.example') -or $_ -match '(^|/)(\.git|\.manus|node_modules|target|dist)(/|$)' }
if ($missing) { throw "Required archive entries are missing: $($missing -join ', ')" }
if ($forbiddenEntries) { throw "Prohibited archive entries found: $($forbiddenEntries -join ', ')" }
Write-Output 'ZIP_CONTENT_CHECK=PASS'
```

For the final fresh-folder test, extract `release-trace-dev.zip` into a new WSL ext4 directory. Verify `.env`, `.git`, `target`, `node_modules`, and `dist` are absent while `.env.example` is present. Follow the README quickstart from that extracted folder, rerun Maven/frontend checks, start the local services/API/worker, confirm readiness, and stop services without deleting volumes. Update the archive and this report only from observed results.

## Final decision

D6 is at a **verification hold**, not a release PASS. Backend Maven and frontend gates passed in the supplied fresh ext4 working-tree copy, the post-fix PowerShell setup-check passed, API/worker runtime smoke evidence is PASS, and both app processes and Compose dependencies are stopped. The D6 commit is confirmed; Gitleaks, archive creation, and final zip extraction test remain open. No zip link is provided because no verified zip exists yet.
