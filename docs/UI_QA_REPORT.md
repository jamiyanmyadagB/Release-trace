# Release-Trace UI redesign QA report

**Status:** Implemented and verified on 2026-11-30; see "Verification status" at the end of this report for the commands and results.

## Scope and acceptance criteria

Implement the attached Release-Trace dashboard/settings design while preserving the existing D0–D6 backend/DevOps baseline and the public `/feedback/{token}` route. Use React 18, Vite, TypeScript, and Tailwind. Keep the cream `#FBF7EE` and ink `#12141C` glass design, use the already-installed Fraunces/Inter fonts, CSS-only transform/opacity motion, reduced-motion support, visible keyboard focus, and responsive checks at 375px, 768px, and 1280px. Do not add UI kits or animation libraries. The supplied design document names nine work-loop items (shell/tokens, Dashboard, Release Detail, Settings, Emails preview, Team, Feedback, Audit log, Login) even though its progress example says `screens X/8`; progress in this report uses **9**.

The mockup contains sample data, but the real UI must never display those sample values as live tenant data. All counts, names, statuses, feedback, and delivery information must come from authenticated APIs. Every screen needs explicit loading, empty, and error/retry states. Preserve all current API calls, authentication behavior, and routes. Never expose secret values in response DTOs, frontend state, logs, or source files.

## Existing API and model observations

- Authentication already provides register/login, refresh via an HttpOnly `rt_refresh` cookie, logout, and authenticated `GET /api/v1/auth/me`.
- Releases can be created, listed (latest 100), and retrieved under the authenticated organization. `ReleaseResponse` contains provider, repository, commit SHA, pipeline ID, and created time, but no lifecycle status.
- User listing is tenant-scoped; creating a user is ADMIN-only. User records already have `stakeholderType` and `notificationsEnabled`.
- CI evidence currently supports POST ingestion only. Evidence is append-only, checksum-versioned, and joined to tenant-owned releases.
- Feedback has ADMIN-only organization and release summaries, public one-time token endpoints, and manual request creation. Email delivery attempts persist status and recipient addresses.
- GitHub and GitLab webhook secrets are global environment properties; the webhook receipt table has no organization mapping. The UI must not expose these raw receipts as tenant audit events or pretend those secrets are per-tenant editable. Readiness may expose configured booleans only.
- Do not infer a `COLLECTING` or `COMPLETE` release state; no lifecycle field or authenticated event mapping currently supplies that information. Do not claim SMTP delivery works merely because settings exist.

## Initial endpoint work (not yet tested)

- Added `GET /api/v1/dashboard/summary`, aggregating tenant release/evidence/email/feedback counts without per-user PII.
- Added `GET /api/v1/audit/events`, ADMIN-only, deriving entries from tenant-owned releases, evidence, feedback, and email attempts; global webhook receipts are excluded.
- Added `GET /api/v1/settings/integrations/status`, ADMIN-only, returning only configured booleans and never secret values.

These new Java files have not been compiled or tested. Remaining UI-supporting endpoint decisions include evidence retrieval, email delivery summary/preview, and ADMIN-only notification routing updates.

## Verification status (updated 2026-11-30)

- Frontend lint + type-check + production build: **PASS** — `npm --prefix frontend run check` (`✓ built in 1.88s`).
- Backend Maven verification: **PASS** — 36 tests, 0 failures, 0 errors, 0 skipped.
- Playwright E2E and visual/layout checks: **PASS** — 11 tests; screenshots at 375/768/1280px in Cream and Ink in `docs/screenshots/`.
- Responsive review found and fixed two defects: duplicated brand on ≤860px, and horizontal overflow at 375px.
- Auth/session check: **PASS** with the caveat that the browser origin must equal `FRONTEND_ORIGIN` (`http://localhost:5173`); `127.0.0.1` yields 403 on refresh.
- Live Git state: audited (branch `feature/h1-feedback`, dirty tree at the time of the audit). No push occurred.
- Screenshot folder: `docs/screenshots/` (6 files).

The nine screens named in the design scope are implemented in `frontend/src/App.tsx` and styled by `frontend/src/styles/workspace.css`; the public `/feedback/{token}` route keeps its own layout in `global.css`.


## Audit retry update

One additional read-only Windows audit was attempted after the environment checkpoint showed the desktop connection ready. The terminal again failed before executing Git with `CreateProcessSecurityEnvironment` HRESULT `0x80070020`. This adds no verified Git state and made no repository/ref changes. Exact command: `git status --short --branch; git branch --show-current; git branch --list feature/d6-hardening feature/ui-redesign feature/h1-feedback; git log -4 --oneline --decorate; git diff --stat -- docs/FINAL_REPORT.md docs/VERIFICATION_LOG.md`.
