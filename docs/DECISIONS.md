# Decision register

| ID | Date | Decision | Status |
|---|---|---|---|
| ADR-001 | 22 Dec 2026 | Native XML Views, Java-first, no heavy frameworks | Proposed |
| ADR-002 | 22 Dec 2026 | LL2 bounded foreground refresh, atomic offline snapshot | Proposed |
| ADR-003 | 22 Dec 2026 | Keep ROM/launcher work separate, verify hardware before changes | Proposed |

Requirements from user are documented in ASSUMPTIONS; proposals are not user approvals. ADR format: context; decision; alternatives; consequences; validation; status/date/owner. Supersede rather than erase history. Pin actual toolchain, package name and source schema in B02/B03.

## Approval rule (v1.1)
Before changing cache semantics, normalized schema, data/network boundary, lifecycle ownership, OS/device provisioning, toolchain, security policy or UI framework: open a proposed ADR (or superseding ADR) with affected specs, alternatives, migration/rollback, test evidence and reviewer. Neil must explicitly approve the decision and ticket scope before implementation; record approver/date and reference in ADR and STATUS. Emergency fixes that alter these boundaries still require approval, not silent edits. Accepted ADRs immutable except status/superseded link; keep rejected alternatives. PR checklist is a human gate; CI cannot infer human approval. All existing ADRs remain proposed until validated/approved; no claim of retroactive approval.
