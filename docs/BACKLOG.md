# Delivery backlog and acceptance per slice

All app tickets initially OPEN. Host fixture gate is already available; run before B02A. See AI_WORKFLOW for ownership. Estimates are planning ranges for active work, not promised completion; unexpected ROM/toolchain problems may dominate. Work in order of dependencies, parallelize read-only research if useful, one implementation owner at a time.

| ID | Priority | Slice / estimate | Depends | Acceptance evidence |
|---|---|---|---|---|
| B00 | P0 | Inventory + OS decision gate (30–90m, ROM work excluded) | — | sanitized device evidence, explicit OS decision, safe recovery/fallback; no flash by default |
| B01 | P0 | Design approval (30–60m) | — | dashboard/detail/settings wireframe variants, layout fit to measured dp or marked provisional, user approves direction |
| B02 | P0 | Native scaffold (1–2h) | B01 | pinned toolchain + wrapper, API25 emulator launch, landscape native screen, tests/lint commands documented; no GMS |
| B02A | P0 | Early vertical slice (45–90m) | B02, B00 for physical | fixture-fed Java/XML dashboard → detail → back, debug-only label, screenshot and actual API25 install/start on verified device if authorized; emulator/A11 fallback explicitly noted; cache/network later |
| B03 | P0 | Domain + adapter fixtures (1–3h) | B02A | verify LL2 schema/status/precision fields, fake clock, T01–T06 subset passing, verified device TLS probe if available |
| B04 | P0 | Cache-first repository (1–2h) | B03 | atomic last-good cache, bounded retries, T05–T07/T11 pass in integration; no main-thread network/disk |
| B05 | P0 | Dashboard slice (2–3h) | B03,B04 | cached/live/empty/stale fixtures render R01/R03–R06, T03/T04/T08 screenshots |
| B06 | P0 | Mission detail & navigation (1–2h) | B05 | tap row, cached details, back, missing data, T09 |
| B07 | P0 | Fullscreen/settings/focus (1–2h) | B05,B06 | safe exit, dim, keep-awake, local clock, T10/T12/T16 |
| B08 | P0 | Physical validation (2–4h active + soak) | B00,B02,B02A,B03–B07 | all P0 gates, signed APK install, screenshot, offline/online, perf, real TLS, reboot recovery |
| B09 | P0 | Gift release (30–60m) | B08 | signed APK/hash, recipient card, known limitations, rollback source + test evidence |
| B10 | P1 | SpaceX filter | B05 | T17 and filter indicator; no extra polling |
| B11 | P1 | Night schedule | B07 | T18 for dim/DST/manual override |
| B12 | P1 | Approved default HOME/startup | B07,B08 | tested recovery incl. reboot, no undocumented system modifications |
| B13 | P2 | Launch history, favorite missions, schedule-change log | B09 | ADR for storage/refresh, new requirements/tests |
| B14 | P2 | Rocket/booster detail and statistics | B09 | provenance for metrics, no guessed booster identity |
| B15 | P2 | ISS/flyover/APOD/news and watch links | B09 | separate API/security/storage rights review, optional feature flags |

## Ticket template
- ID / goal / linked requirement(s) / writer and reviewer / baseline / approved paths and excluded paths
- Entrypoints / allowed scope / dependency state
- Observable acceptance criteria / test IDs
- Failure cases and target hardware impact
- Changes and evidence / actual commands / status / unresolved issues
- Commit SHA (when committed) / next owner

If a ticket exceeds a context window or 2–3 hours, split into smaller independently testable slices, not a large "finish it all" task. Update STATUS after each slice. Prioritize a functioning vertical path over styling beyond B01.
