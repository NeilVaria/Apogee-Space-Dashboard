## Ticket / requirements / named writer / reviewer
## Baseline SHA and approved paths (exceptions + approval)
## Summary and exclusions / diff including untracked paths
## Actual tests (commands, exit codes and results)
## Hardware evidence, screenshots, performance, rejected hypotheses
## Unrun / blocked checks and risks
## ADR impact (device boundary, cache, API, toolchain, security)
- [ ] No architectural change OR proposed/superseding ADR linked, reviewer signoff and Neil approval recorded before implementation/merge
- [ ] No scope violations; full diff reviewed
- [ ] Fixture gate passed and Android checks run if scaffold exists
- [ ] STATUS/handoff updated by writer; no secrets
- [ ] Required acceptance checks passed or blockers explicitly listed

PR template is human review, not automatic approval. CI validates fixtures only until Android tasks exist.
