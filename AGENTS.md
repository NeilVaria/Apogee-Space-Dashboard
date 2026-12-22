# APOGEE — shared agent entry point

Read [README](README.md), [STATUS](docs/STATUS.md), the assigned [ticket](docs/BACKLOG.md), and linked canonical specs. Follow [AI_WORKFLOW](docs/AI_WORKFLOW.md) for ownership, scope lock, handoff and escalation; [GIT_WORKFLOW](docs/GIT_WORKFLOW.md) for review/ADR approval; [ACCEPTANCE](docs/ACCEPTANCE.md) for done. This file is the shared entry point for both agents; do not duplicate those rules elsewhere.

Before editing, obtain a task ID, named writer, baseline SHA, allowed paths, and approval for exceptions. Reviewers remain read-only. Stop for out-of-scope changes or conflicting specs. Update STATUS only through the assigned writer/handoff. Never report a test you did not run.

Core constraints live in [PRODUCT_REQUIREMENTS](docs/PRODUCT_REQUIREMENTS.md), [ARCHITECTURE](docs/ARCHITECTURE.md), [API_CONTRACTS](docs/API_CONTRACTS.md), [SECURITY](docs/SECURITY.md) and [DEVICE_SETUP](docs/DEVICE_SETUP.md). No destructive device operations, signing identity change, paid services, TLS bypass, or commit/push without applicable explicit authorization. No fixture masquerading as live data.

Run `python3 scripts/check_fixtures.py` after installing host-only test dependencies; once B02 exists run the actual Android checks too. Return diff, evidence, failed hypotheses, gaps and next action. Human instructions take precedence; report contradictions before changing specs.
