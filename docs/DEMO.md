# Five-minute demo

This walkthrough demonstrates only the capabilities that currently exist. The React workspace is a working dashboard over the same API; Swagger remains available for raw endpoint calls. The example values are synthetic; a manually submitted `success` status is not proof that a real CI pipeline passed.

## Before the demo

1. Copy `.env.example` to `.env`, set a private `JWT_SIGNING_SECRET`, and set `SERVER_PORT=8081` if Jenkins owns 8080.
2. Start Docker Desktop and the local dependencies with `./scripts/start-dev.ps1`.
3. Start the API and worker in separate terminals, using the exact commands in the [README quickstart](../README.md#quickstart-windows--vs-code). Optionally start the Vite frontend to show the foundation screen.
4. Open `http://localhost:<SERVER_PORT>/swagger-ui.html`. Confirm readiness at `http://localhost:<SERVER_PORT>/actuator/health/readiness`.

## Walkthrough

**0:00–0:45 — Set expectations.** Open `http://localhost:5173` if the frontend is running. Point out that it reads real release records from the API and switches between Cream and Ink themes. Then open Swagger UI to show the raw endpoints behind the same data.

**0:45–1:45 — Create a local identity.** In Swagger, call `POST /api/v1/auth/register` with a new local address and the required fields: `organizationName`, `fullName`, `email`, `password` (12–128 characters), and `stakeholderType` (choose one of the values listed in Swagger). The response contains an `accessToken`; the refresh token is set as an HttpOnly cookie. Use the access token with Swagger’s **Authorize** button as a bearer token. If the account already exists, use `POST /api/v1/auth/login` instead.

**1:45–2:45 — Create a tenant-owned release.** Call `POST /api/v1/releases` with this synthetic request. If repeating the demo, change the `pipelineId` or commit SHA so you can distinguish the new record.

```json
{
  "provider": "github-actions",
  "repository": "northstar/api",
  "commitSha": "0123456789abcdef0123456789abcdef01234567",
  "pipelineId": "demo-run-4812"
}
```

Show the `releaseId` returned in the response. Release creation is scoped to the authenticated user’s organization and is idempotent for the same provider, repository, commit, and pipeline tuple.

**2:45–4:15 — Append CI evidence.** Use the returned `releaseId` in `POST /api/v1/releases/{releaseId}/evidence/pipeline`. Submit a synthetic example such as:

```json
{
  "provider": "github-actions",
  "pipelineId": "demo-run-4812",
  "commitSha": "0123456789abcdef0123456789abcdef01234567",
  "status": "success",
  "ref": "main",
  "url": "https://example.test/actions/runs/4812"
}
```

Explain that the endpoint checks provider, pipeline ID, and commit SHA against the release. Its response includes a checksum and evidence version. This is data supplied by the authenticated API caller, not an independently verified CI result. For a test-result example, call `/evidence/junit` with the same provider, pipeline ID, and SHA plus a short `reportXml` string such as `<testsuite name="demo" tests="2" failures="0" errors="0" skipped="0" time="0.02"></testsuite>`.

**4:15–5:00 — State the boundaries.** The artifact endpoint records a manifest (name, media type, size, and SHA-256); it does not upload a binary to RustFS. GitHub/GitLab webhooks are verified and queued, and the worker validates JSON and marks receipts processed; webhook payloads are not normalized into release records. The workspace UI covers the main workflows end to end; real SMTP delivery and document/PDF generation are still not implemented. Finish by showing `docs/ARCHITECTURE.md` and `docs/YOUR_TURN.md` for the system boundary and setup checklist.

## Optional engineering follow-up

For a webhook walkthrough, configure a local provider secret and tunnel as described in [`docs/YOUR_TURN.md`](YOUR_TURN.md). Use a provider test delivery or the committed fixture, then inspect the receipt status in PostgreSQL. Present `PROCESSED` only as “the worker accepted and processed the queued JSON receipt,” not as proof of build or deployment success.
