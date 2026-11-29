# D6 second-review risk register

This register describes the ten most important remaining risks after the D6 documentation and local-port hardening edits. “Observed” means the current repository contains evidence for the condition; it does not claim a production incident. The current deliverable remains a local development project.

| # | Risk | Priority | Evidence and consequence | D6 disposition |
|---:|---|---|---|---|
| 1 | Stakeholder report and email workflow is not implemented. | High | SMTP settings exist, but there is no report-generation or email-delivery service. Stakeholders cannot receive the requested release documents. | Documented honestly; implementation remains future work. |
| 2 | The React app is only a foundation screen. | High | `frontend/src/App.tsx` renders a placeholder and no release dashboard, evidence views, or stakeholder workflows. | README and demo now call this out; full UI is not in D6's safe documentation/packaging scope. |
| 3 | Provider webhooks are not normalized into releases or evidence. | High | The worker parses queued JSON and marks webhook receipts processed. It does not map a repository to a tenant or write release/evidence records. | Explicitly documented; no false success claim is made. |
| 4 | GitHub webhook event intake is not an event allow-list. | Medium | The controller validates signature and header syntax but does not restrict the event name to selected supported kinds; the worker treats JSON as a generic receipt. | Remains open; avoid configuring unnecessary event types and do not interpret `PROCESSED` as CI success. |
| 5 | Artifact binaries and documents are not stored in RustFS. | High | The authenticated API accepts artifact metadata and SHA-256 only. RustFS is in Compose, but app storage integration and bucket provisioning are absent. | Documented; no binary-upload claim is made. |
| 6 | No remote CI result is available for this local-only branch state. | Medium | The GitHub Actions workflow is defined, but the branch is not pushed and no remote run has been reported. | D6 local gates must be run and reported; remote CI remains unverified until an authorized future push. |
| 7 | The CI workflow has no dependency-vulnerability/SBOM gate. | Medium | Current jobs run Maven, frontend lint/typecheck/build, and Gitleaks. They do not perform dependency vulnerability analysis. | Remains open; report it rather than adding an unreviewed scanner or claiming coverage. |
| 8 | Development credentials and deployment assumptions are not production-ready. | High | Compose defaults include development usernames/passwords; no cloud deployment or production secrets/configuration is part of this project. | Scope is explicitly local WSL2/Docker Desktop; `.env` remains ignored and docs warn against reuse. |
| 9 | SMTP health and mail functionality can be confused. | Medium | Mail variables are wired to Spring Boot's mail client, but email features are absent. With no SMTP credentials, the overall health response may show mail `DOWN` even when readiness is `UP`. | `YOUR_TURN.md` explains the distinction and Mailtrap sandbox boundary. |
| 10 | Final clean-folder/package verification has not yet been observed. | High | Maven and frontend checks returned exit 0 in a fresh ext4 copy of the working tree, but the final D6 commit, archive, exclusions, and extracted-zip run are still outstanding. | Run and record the final zip test before claiming a release PASS. |

## Safe operating interpretation

A webhook receipt marked `PROCESSED` means the worker accepted and processed queued JSON, not that the provider's pipeline passed. A submitted pipeline status is evidence supplied by an authenticated caller and must not be described as independently verified unless corroborated by a real CI integration. RustFS being healthy means the local service is up; it does not mean the application currently stores artifacts or stakeholder documents there.
