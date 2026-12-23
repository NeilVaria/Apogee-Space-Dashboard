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
