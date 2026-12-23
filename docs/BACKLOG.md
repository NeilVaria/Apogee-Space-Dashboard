# Delivery backlog and acceptance per slice

All app tickets initially OPEN. Host fixture gate is already available; run before B02A. See AI_WORKFLOW for ownership. Estimates are planning ranges for active work, not promised completion; unexpected ROM/toolchain problems may dominate. Work in order of dependencies, parallelize read-only research if useful, one implementation owner at a time.

| ID | Priority | Slice / estimate | Depends | Acceptance evidence |
|---|---|---|---|---|
| B00 | P0 | Inventory + OS decision gate (30–90m, ROM work excluded) | — | sanitized device evidence, explicit OS decision, safe recovery/fallback; no flash by default |
| B01 | P0 | Design approval (30–60m) | — | dashboard/detail/settings wireframe variants, layout fit to measured dp or marked provisional, user approves direction |
| B02 | P0 | Native scaffold (1–2h) | B01 | pinned toolchain + wrapper, build and launch on API 22 (ford or emulator), landscape native screen, tests/lint commands documented; no GMS |
| B02A | P0 | Early vertical slice (45–90m, estimate) | B02, B00 preflight | Fixture-fed Java/XML dashboard → detail → back, debug-only label. On authorized ford verify install and launch, landscape, immersive exit, awake and timeout behavior, resume and one validated LL2 HTTPS probe. Return C00 evidence. Full cache/network integration later. |
| B03 | P0 | Domain + adapter fixtures (1–3h) | B02A | verify LL2 schema/status/precision fields, fake clock, T01–T06 subset passing, verified device TLS probe if available |
| B04 | P0 | Cache-first repository (1–2h) | B03 | atomic last-good cache, bounded retries, T05–T07/T11 pass in integration; no main-thread network/disk |
| B05 | P0 | Dashboard slice (2–3h) | B03,B04 | cached/live/empty/stale fixtures render R01/R03–R06, T03/T04/T08 screenshots |
| B06 | P0 | Mission detail & navigation (1–2h) | B05 | tap row, cached details, back, missing data, T09 |
| B07 | P0 | Fullscreen/settings/focus (1–2h) | B05,B06 | safe exit, dim, keep-awake, local clock, T10/T12/T16 |
| B08 | P0 | Physical validation (2–4h active + soak) | B00,B02,B02A,B03–B07 | all P0 gates, signed APK install, screenshot, offline/online, perf, real TLS, reboot recovery |
| B09 | P0 | Gift release (30–60m) | B08 | signed APK/hash, recipient card, known limitations, rollback source + test evidence |
| B10 | P1 | SpaceX-focused mode (`R11`, `A04`) | B05 | T17 and active filter indicator across dashboard/list; empty state safe; no extra polling |
| B11 | P1 | Night schedule (`R13`) | B07 | T18 for dim/DST/manual override |
| B12 | P1 | Approved default HOME/startup (`R12`) | B07,B08 | tested recovery incl. reboot, no undocumented system modifications |
| B13A | P1 (V1.1) | Customisable dashboard widgets (`A01`) | B05,B07 | T19; select/order/hide cards, freshness indicator locked visible, small-screen fit |
| B13B | P1 (V1.1) | Automatic screen rotation (`A02`) | B05,B07 | T20; configurable interval, pause/stop, never interrupts detail/settings, foreground-only |
| B13C | P1 (V1.1) | Pinned favourite mission (`A10`) | B05,B06,B14A | T21; persists stable ID, pinned label, hold/stale/disappeared-mission honesty |
| B13D | P1 (V1.1) | Weekly & monthly launch overview (`A08`) | B03,B05 | T22; next 7/30 days distinguished, precision & bounded coverage labeled |
| B13E | P1 (V1.1) | Advanced launch filters (`B01`) | B03,B05 | T23; provider/rocket/country combine & clear, state retained, zero extra requests |
| B14A | P1 (V1.1) | Favourites & local reminders (`B03`) | B04,B06,ADR-004,ADR-006 | T24; persisted favourites, API 22 local alarms without GMS, reschedule/reboot/tz safe |
| B14B | P1 (V1.1) | Launch postponement history (`B04`) | B04,ADR-004 | T25; bounded source-observed NET/status change log with timestamps, no invented changes |
| B14C | P1 (V1.1) | Launch window countdown (`B06`) | B03,B06 | T26; window start/end distinct from NET, precise valid window only, missing window honest |
| B14D | P1 (V1.1) | Official webcast links & QR (`B09`,`B11`) | B06,ADR-005,ADR-008 | T27; verified official HTTPS only, no autoplay/forced browser, QR decode & unavailable state |
| B15A | P1 (V1.1) | Searchable launch history (`B16`) | B04,ADR-004,ADR-005 | T28; bounded/paginated cache, local search, provider outcome only (success/failure/unknown) |
| B16A | P2 (V1.2) | Mission payload info (`C02`) | B06,B09,ADR-005 | T29; supplied payload details + provenance, unknown stays unknown |
| B16B | P2 (V1.2) | Rocket specifications (`C03`) | B16A,ADR-004 | T30; config-specific values, units, provenance, update date, uncertainty |
| B16C | P2 (V1.2) | Booster ID & recovery (`C04`,`C05`) | B16A,ADR-004 | T31; source-linked booster ID/reuse, planned vs confirmed recovery distinct |
| B16D | P2 (V1.2) | Mission updates timeline (`C11`) | B06,ADR-005 | T32; chronological bounded updates with source timestamp & cache age |
| B17A | P2 (V1.2) | Starship development tracker (`D02`) | B16A,ADR-005 | T33; source-linked milestones/tests, planned vs completed, uncertain dates |
| B17B | P2 (V1.2) | Falcon 9 booster directory & history (`D03`,`D04`) | B15A,B16C,ADR-004 | T34; searchable fleet subset, linked flight history, partial completeness caveats |
| B17C | P2 (V1.2) | Booster reuse leaderboard & SpaceX stats (`D05`,`D09`) | B15A,B17B | T35; documented counts only, as-of date, tie handling, explicit dataset scope |
| B18A | P2 (V1.3) | Rocket directory (`E01`) | B16B,ADR-004 | T36; searchable historic/operational catalogue, offline cache, lazy detail load |
| B18B | P2 (V1.3) | Rocket comparison & size visual (`E03`,`E04`) | B18A | T37; equivalent units/definitions, missing data distinct, proportional labeled scale |
| B19A | P2 (V1.3) | ISS tracking map (`F02`) | ADR-005,ADR-007 | T38; lightweight 2D map, SGP4 position/ground track, calc time/age/precision caveats |
| B19B | P2 (V1.3) | Local ISS flyover predictions (`F03`) | B19A,ADR-007 | T39; coarse user-entered location, geometric vs visible pass distinction, stale suppression |
| B20A | P2 (V1.3) | Astronomy Picture of the Day (`G01`) | ADR-005,ADR-008 | T40; credited image/caption, downsampled capped cache, video/copyright fallback, no autoplay |
| B20B | P2 (V1.3) | Spaceflight news (`H01`) | ADR-005 | T41; bounded headlines, source/date/official link, cache freshness, no full-text scraping |
| B20C | P2 (V1.3) | On this day in space history (`H04`) | B02 | T42; calendar-matched sourced offline text, honest missing-day state |

## Ticket template
- ID / goal / linked requirement(s) / writer and reviewer / baseline / approved paths and excluded paths
- Entrypoints / allowed scope / dependency state
- Observable acceptance criteria / test IDs
- Failure cases and target hardware impact
- Changes and evidence / actual commands / status / unresolved issues
- Commit SHA (when committed) / next owner

If a ticket exceeds a context window or 2–3 hours, split into smaller independently testable slices, not a large "finish it all" task. Update STATUS after each slice. Prioritize a functioning vertical path over styling beyond B01.
