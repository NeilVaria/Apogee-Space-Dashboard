# Decision register

| ID | Date | Decision | Status |
|---|---|---|---|
| ADR-001 | 22 Dec 2026 | Native XML Views, Java-first, no heavy frameworks | Proposed |
| ADR-002 | 22 Dec 2026 | LL2 bounded foreground refresh, atomic offline snapshot | Proposed |
| ADR-003 | 22 Dec 2026 | Keep ROM/launcher work separate, verify hardware before changes | **Closed / Decided by Neil (23 Dec 2026):** Retain APOGEE as a conventional standalone Android application. `B12` automatic startup, launcher replacement, kiosk provisioning, and further Fire OS modifications are intentionally declined. |
| ADR-004 | 22 Dec 2026 | Bounded persistence, indexing, eviction & migration for V1.1–V1.3 | Accepted in `v1.3.0` (Neil, 23 Dec 2026) |
| ADR-005 | 22 Dec 2026 | Central multi-source request budget, scheduler & feature flags | Accepted in `v1.3.0` (Neil, 23 Dec 2026) |
| ADR-006 | 22 Dec 2026 | Local mission reminders without GMS (platform amendment in ADR-009) | Accepted in `v1.3.0` (Neil, 23 Dec 2026) |
| ADR-007 | 22 Dec 2026 | Lightweight Java SGP4 propagation & 2D offline ISS map | Accepted in `v1.3.0` (Neil, 23 Dec 2026) |
| ADR-008 | 22 Dec 2026 | Downsampled APOD media cache & offline webcast QR generation | Accepted in `v1.3.0` (Neil, 23 Dec 2026; `APOD`/`APOD_IMAGE` disabled while upstream NASA API returns 503) |
| [ADR-009](adrs/009-stock-fire-api22.md) | 22 Dec 2026 | Stock Fire OS, API 22 and Windows | Accepted in `v1.0.0` and `v1.3.0` (Neil, 23 Dec 2026) |

Requirements from user are documented in ASSUMPTIONS; proposals are not user approvals. ADR format: context; decision; alternatives; consequences; validation; status/date/owner. Supersede rather than erase history. Pin actual toolchain, package name and source schema in B02/B03.

## Approval rule (v1.1)
Before changing cache semantics, normalized schema, data/network boundary, lifecycle ownership, OS/device provisioning, toolchain, security policy or UI framework: open a proposed ADR (or superseding ADR) with affected specs, alternatives, migration/rollback, test evidence and reviewer. Neil must explicitly approve the decision and ticket scope before implementation; record approver/date and reference in ADR and STATUS. Emergency fixes that alter these boundaries still require approval, not silent edits. Accepted ADRs immutable except status/superseded link; keep rejected alternatives. PR checklist is a human gate; CI cannot infer human approval. All existing ADRs remain proposed until validated/approved; no claim of retroactive approval.
