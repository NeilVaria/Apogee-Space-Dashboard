# Christmas release plan

Baseline created 22 December 2026; Christmas is Friday 25 December. Active engineering time unknown. Plan aggressively limits features; delivery is not guaranteed. ROM flashing is not included in timing. Build native app and decide OS separately.

| Window (UK) | Target | Stop / fallback |
|---|---|---|
| 22 Dec morning/afternoon | B00 inventory, B01 design, B02 scaffold, B02A fixture-fed device slice; begin B03 | If ford OS uncertain, keep it untouched; use emulator/A11 for app work |
| 22 Dec evening–23 Dec | B03–B06 core fixture and live data path; offline detail | Stop aesthetic work if core data fails |
| 24 Dec early | B07 appliance essentials, B08 physical test/soak, B09 signed release | If ford fails, test A11 release; if P0 missing, seek revised scope explicitly |
| 24 Dec evening | Freeze, physical installation, gift instructions, rollback | No high-risk ROM or toolchain changes late; no new P1 |
| 25 Dec | Gift only a verified build/device | Fallback honest prototype or existing launch website on suitable modern device; no unverified APK/ROM claim |

## Minimum giftable reduced scope (only after user approval)
Dashboard, precise-versus-uncertain schedule labels, cache/restart offline, tap details, explicit refresh state, safe fullscreen exit, physically verified runtime and APK. Focus/automatic night/boot/filter can be deferred; manual launch and dim can be documented. If no live feed works securely, clearly label demo/fixture; do not present it as gift-ready live tracker. A11 fallback retains same design with measured density. Avoid presentation of speculative ISS/booster features as committed.

## Incremental post-MVP release roadmap (spec v1.2)
All 30 expanded features in [EXPANDED_REQUIREMENTS](EXPANDED_REQUIREMENTS.md) are grouped into three incremental app releases **after** the independent App V1.0 Christmas MVP (`B00–B09`, optional `B10–B12`). Release groups are planning buckets, not promised dates; moving a ticket requires documented dependency rationale and Neil's approval. Each release must earn its device RAM, storage, and central network budget and have accepted ADRs before implementation.

| App release | Scope (feature IDs) | Tickets | Key prerequisites / ADR gates |
|---|---|---|---|
| **App V1.0** | Core Christmas MVP (`R01–R10`; optional P1 `R11–R13`) | B00–B09 (opt. B10–B12) | G0–G4 physical/release gates, ADR-001..003 |
| **App V1.1** (12 features) | Dashboard & Launches expansion: `A01`, `A02`, `A04`, `A08`, `A10`, `B01`, `B03`, `B04`, `B06`, `B09`, `B11`, `B16` | B10, B13A–B13E, B14A–B14D, B15A | V1.0 stable; ADR-004 (storage), ADR-005 (budget), ADR-006 (API 22 reminders), ADR-008 (QR) |
| **App V1.2** (10 features) | Mission depth & SpaceX hub: `C02`, `C03`, `C04`, `C05`, `C11`, `D02`, `D03`, `D04`, `D05`, `D09` | B16A–B16D, B17A–B17C | V1.1 persistence & LL2 detailed schema verified; central quota budget measured |
| **App V1.3** (8 features) | Explore & ISS Tracking: `E01`, `E03`, `E04`, `F02`, `F03`, `G01`, `H01`, `H04` | B18A–B18B, B19A–B19B, B20A–B20C | ADR-007 (SGP4/2D map), ADR-008 (APOD image cache), source terms & API 22 TLS verified per host |

## Expansion sequence

Keep the Christmas critical path through B07 → B08 → B09, including B00 physical clearance before B08. A verified V1.0 can ship independently of all nine [development bundles](BACKLOG.md#expansion-delivery). B10–B12 remain optional for V1.0. If B10 ships early, verify its A04 evidence again at C08 without counting it twice. B13B stays in V1.1 even though it shares EXP-01 with the optional enhancements.

| Release gate | Recommended sequence for one writer | Active implementation |
|---|---|---|
| V1.1 / C08 | EXP-01 → EXP-02 → EXP-03 → EXP-04 | 16–25 h including optional B10–B12 |
| V1.2 / C09 | EXP-05 → EXP-06 | 10–16 h |
| V1.3 / C10 | EXP-07 → EXP-08 → EXP-09 | 13–22 h |

Allow **39–63 active hours** for all nine with one writer. Start with SpaceX mode in EXP-01 and reuse its filter work in EXP-02. Check the storage and network decisions early so EXP-03 and EXP-04 can proceed without reworking shared services. Within EXP-05, do B16C immediately after B16A to unblock the SpaceX fleet. Start EXP-06 before the rocket directory.

### Dependency graph

Arrows show ticket prerequisites across bundles and the critical paths to the SpaceX hub and rocket catalogue. Release gates above still apply. See the [ticket matrix](BACKLOG.md#expansion-traceability) for all direct prerequisites and internal order.

```text
B05, B07, B08 ────────────────→ EXP-01 (B08 required for B12 only)
B03, B05, B07 ────────────────→ EXP-02
B03–B06 + ADR-004/006 ────────→ EXP-03
B04, B06 + ADR-004/005/008 ───→ EXP-04 (B15A) ────────────────┐
B06, B09 + ADR-004/005 ───────→ EXP-05 (B16A → B16C) ────────┴→ EXP-06
                                      (B16A → B16B) ──────────→ EXP-07
ADR-005/007 + CelesTrak ──────→ EXP-08
B02 + ADR-005/008 + sources ──→ EXP-09
```

The SpaceX integration bottleneck is B15A plus B16C → B17B → B17C. B17A can start from B16A once ADR-005 is accepted. B18A needs B16B and ADR-004, so it does not depend on completing EXP-06. EXP-08 and EXP-09 have no ticket dependency on EXP-07 or each other.

### Checkpoints and independent work

Plan one [implementation cycle](AI_WORKFLOW.md#expansion-bundles) per bundle. EXP-01, EXP-02, EXP-04 and EXP-07 fit a single cycle when prerequisites are ready. For larger or less predictable work, checkpoint EXP-03 after reminder reconciliation, EXP-05 after booster mapping, EXP-06 after the fleet join, EXP-08 after reference propagation and EXP-09 after each source. Split at these boundaries if necessary.

While waiting for a gate, prepare isolated work such as EXP-02 filter cases, EXP-07 unit conversions, EXP-08 reference vectors or EXP-09 offline citations. Keep one writer in the checkout. Parallel research may be read-only. Concurrent edits require separately assigned worktrees and disjoint paths. Serialize shared navigation, settings, cache, scheduler and resource changes, and reserve ford for one authorized operator at a time.

Use the [architecture](ARCHITECTURE.md), [platform decision](adrs/009-stock-fire-api22.md) and [performance budgets](PERFORMANCE.md) throughout. Keep native Java/XML, stock API 22, no GMS and bounded storage. Verify host terms, attribution and TLS on device before enabling each source. Share the [central request budget](FEATURE_CONTRACTS.md) across bundles, including the LL2 reservation for upcoming launches. A failed prerequisite blocks the affected work until resolved or explicitly excepted under the workflow.
