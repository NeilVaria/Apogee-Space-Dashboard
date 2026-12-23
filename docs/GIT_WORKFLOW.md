# Git workflow

After extracting, inspect files then initialize local repository:
```bash
cd APOGEE
git init -b main
git add .
git diff --cached --stat
git commit -m "docs: bootstrap APOGEE development specifications"
git switch -c feat/B00-device-verification
```
Commands are examples for Neil, not executed by this ZIP. Configure Git identity locally if needed. A private GitHub remote is optional; no automatic upload. Do not publish actual device info, firmware, keys or private logs. Review .gitignore. Commit Gradle wrapper when generated, but not SDK/local.properties or signing properties.

Use short-lived branches feat/B05-dashboard, fix/B06-detail-null etc. Small commits with task ID, e.g. feat(B05): render cached upcoming launches. Before merge run documented checks and get reviewer signoff; merge only reviewed changes. Independent review tools read diff against main and requirements; no competing edits. If model creates unrelated changes, inspect and selectively revert with permission; no reset --hard or force push. If remote changes conflict, stop and resolve intentionally.

## Pull request checklist
Ticket, requirement IDs, summary, design screenshot/evidence (sanitized), test commands and actual results, unrun hardware checks, compatibility/perf/security impact, risk and rollback, documentation changes. See .github/pull_request_template.md.

CI after B02: pin Gradle wrapper/JDK, verify dependencies, assemble debug, unit tests and lint; optional API 22 emulator. No release key in routine CI. Use dependency checksums if supported and review licenses. CI cannot verify physical ford. Protect main if using remote. Release tag v1.0.0 only after C00–C07 (or owner-approved exceptions); record artifact SHA and signing certificate fingerprint (public fingerprint, not key). Preserve previous signed APK and source tag. No dirty-tree release.

## v1.1 host gate and scope lock
Run host fixture checks before merging any data/policy changes; .github/workflows/fixture-check.yml is supplied. Follow AI_WORKFLOW for baseline and allowed paths. Review full Git diff including untracked files. Require DECISIONS approval for architecture changes; PR check is manual and branch protection must be configured by Neil if desired. Android CI is not implemented before B02.
