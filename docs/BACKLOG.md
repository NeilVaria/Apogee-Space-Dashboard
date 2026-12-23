# Delivery backlog and acceptance per slice

See [STATUS](STATUS.md) for current progress. Host fixture gate is already available; run before B02A. See AI_WORKFLOW for ownership. Estimates are planning ranges for active work, not promised completion; unexpected ROM/toolchain problems may dominate. Work in order of dependencies, parallelize read-only research if useful, one implementation owner at a time.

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

## Expansion delivery

Use the [bundle workflow](AI_WORKFLOW.md#expansion-bundles) and [delivery sequence](ROADMAP.md#expansion-sequence). Gemini implements each bundle and Codex reviews it. Estimates cover active implementation and targeted checks. Allow additional time for approvals, review, device soak and blocked dependencies.

| Bundle | Name | Recommended ticket order | Active time | Shared work, physical checks on ford and fallback |
|---|---|---|---|---|
| EXP-01 | Dedicated Display Experience | B10 → B11 → B13B → B12 | 4–6 h | Share display preferences and foreground navigation. Check SpaceX filtering, DST, rotation pause and manual overrides. Gate startup separately under ADR-003 after B08. Keep stock HOME and manual launch unless Neil authorizes provisioning and escape and rollback work on reboot. |
| EXP-02 | Personalised Dashboard and Schedule | B13E → B13D → B13A | 3–5 h | Reuse local filters and the bounded upcoming snapshot for period counts and widgets. Check 1024×600 fit, locked freshness and filter reset. Show gaps in coverage and empty results without extra polling. |
| EXP-03 | Mission Favourites and Alerts | B14A → B13C → B14B → B14C | 5–8 h | Establish bounded storage and stable launch IDs before pinning. Share snapshot diffs and timing rules. Check reboot, timezone, rescheduling and disappearing missions. Retain last-known facts, suppress unsafe alarms and omit invalid countdowns. |
| EXP-04 | Launch Media and History | B15A → B14D | 4–6 h | Establish shared LL2 scheduling and bounded history indexes. Verify offline search, eviction and QR decoding from the tablet. Validate the official link before encoding it. Keep cached results on quota exhaustion and hide unverified links. |
| EXP-05 | Advanced Mission Intelligence | B16A → B16C → B16B → B16D | 5–8 h | Share on-demand LL2 detail mapping, configuration IDs and provenance. Test partial payloads, offline detail and memory use. Show unknown values and distinguish planned recovery from confirmed outcomes. |
| EXP-06 | Complete SpaceX Hub | B17A → B17B → B17C | 5–8 h | Join history and booster IDs locally. Build the directory before linking flights. Test fleet search, ties and scrolling under memory pressure. Show dataset scope and as-of dates when records are incomplete. |
| EXP-07 | Rocket Encyclopaedia | B18A → B18B | 3–5 h | Reuse configuration storage, units and comparison geometry. Verify offline lookup, lazy loading and scale readability. Leave unavailable or incomparable values unplotted. |
| EXP-08 | ISS Tracking Centre | B19A → B19B | 6–10 h | Share CelesTrak elements and Java SGP4 calculations. Verify reference positions and passes, map cadence and pause when hidden. Label calculated positions, suppress unsafe predictions and distinguish geometric from visible passes. |
| EXP-09 | Daily Space Discovery | B20C → B20B → B20A | 4–7 h | Share Explore navigation and attribution. Check offline calendar gaps, SNAPI links and APOD decode/cache limits. Retain credited cached text on failure and use metadata for unsupported media. |

## Expansion traceability

Each row retains its canonical ticket, dependencies, acceptance evidence and test link. Ticket IDs in the first and dependency columns are distinct from [feature IDs](EXPANDED_REQUIREMENTS.md) in the objective. B10 counts A04 once. Tickets B11 and B12 cover R13 and R12 under shared T18, outside the 30 features. Feature B11 (QR) belongs to ticket B14D. Within B16C identify the booster before describing recovery.

Apply the [test plan](TEST_PLAN.md), [acceptance gates](ACCEPTANCE.md) and [feature contracts](FEATURE_CONTRACTS.md) in full. The release prerequisites in the roadmap apply alongside the ticket dependencies below.

| ID | Priority | Objective and requirement IDs | Depends | Acceptance evidence | Bundle |
|---|---|---|---|---|---|
| B10 | P1 | SpaceX-focused mode (`R11`, `A04`) | B05 | T17 and active filter indicator across dashboard/list; empty state safe; no extra polling | EXP-01 |
| B11 | P1 | Night schedule (`R13`) | B07 | T18 for dim/DST/manual override | EXP-01 |
| B12 | P1 | Approved default HOME/startup (`R12`) | B07,B08 | tested recovery incl. reboot, no undocumented system modifications | EXP-01 |
| B13A | P1 (V1.1) | Customisable dashboard widgets (`A01`) | B05,B07 | T19; select/order/hide cards, freshness indicator locked visible, small-screen fit | EXP-02 |
| B13B | P1 (V1.1) | Automatic screen rotation (`A02`) | B05,B07 | T20; configurable interval, pause/stop, never interrupts detail/settings, foreground-only | EXP-01 |
| B13C | P1 (V1.1) | Pinned favourite mission (`A10`) | B05,B06,B14A | T21; persists stable ID, pinned label, hold/stale/disappeared-mission honesty | EXP-03 |
| B13D | P1 (V1.1) | Weekly & monthly launch overview (`A08`) | B03,B05 | T22; next 7/30 days distinguished, precision & bounded coverage labeled | EXP-02 |
| B13E | P1 (V1.1) | Advanced launch filters (`B01`) | B03,B05 | T23; provider/rocket/country combine & clear, state retained, zero extra requests | EXP-02 |
| B14A | P1 (V1.1) | Favourites & local reminders (`B03`) | B04,B06,ADR-004,ADR-006 | T24; persisted favourites, API 22 local alarms without GMS, reschedule/reboot/tz safe | EXP-03 |
| B14B | P1 (V1.1) | Launch postponement history (`B04`) | B04,ADR-004 | T25; bounded source-observed NET/status change log with timestamps, no invented changes | EXP-03 |
| B14C | P1 (V1.1) | Launch window countdown (`B06`) | B03,B06 | T26; window start/end distinct from NET, precise valid window only, missing window honest | EXP-03 |
| B14D | P1 (V1.1) | Official webcast links & QR (`B09`,`B11`) | B06,ADR-005,ADR-008 | T27; verified official HTTPS only, no autoplay/forced browser, QR decode & unavailable state | EXP-04 |
| B15A | P1 (V1.1) | Searchable launch history (`B16`) | B04,ADR-004,ADR-005 | T28; bounded/paginated cache, local search, provider outcome only (success/failure/unknown) | EXP-04 |
| B16A | P2 (V1.2) | Mission payload info (`C02`) | B06,B09,ADR-005 | T29; supplied payload details + provenance, unknown stays unknown | EXP-05 |
| B16B | P2 (V1.2) | Rocket specifications (`C03`) | B16A,ADR-004 | T30; config-specific values, units, provenance, update date, uncertainty | EXP-05 |
| B16C | P2 (V1.2) | Booster ID & recovery (`C04`,`C05`) | B16A,ADR-004 | T31; source-linked booster ID/reuse, planned vs confirmed recovery distinct | EXP-05 |
| B16D | P2 (V1.2) | Mission updates timeline (`C11`) | B06,ADR-005 | T32; chronological bounded updates with source timestamp & cache age | EXP-05 |
| B17A | P2 (V1.2) | Starship development tracker (`D02`) | B16A,ADR-005 | T33; source-linked milestones/tests, planned vs completed, uncertain dates | EXP-06 |
| B17B | P2 (V1.2) | Falcon 9 booster directory & history (`D03`,`D04`) | B15A,B16C,ADR-004 | T34; searchable fleet subset, linked flight history, partial completeness caveats | EXP-06 |
| B17C | P2 (V1.2) | Booster reuse leaderboard & SpaceX stats (`D05`,`D09`) | B15A,B17B | T35; documented counts only, as-of date, tie handling, explicit dataset scope | EXP-06 |
| B18A | P2 (V1.3) | Rocket directory (`E01`) | B16B,ADR-004 | T36; searchable historic/operational catalogue, offline cache, lazy detail load | EXP-07 |
| B18B | P2 (V1.3) | Rocket comparison & size visual (`E03`,`E04`) | B18A | T37; equivalent units/definitions, missing data distinct, proportional labeled scale | EXP-07 |
| B19A | P2 (V1.3) | ISS tracking map (`F02`) | ADR-005,ADR-007 | T38; lightweight 2D map, SGP4 position/ground track, calc time/age/precision caveats | EXP-08 |
| B19B | P2 (V1.3) | Local ISS flyover predictions (`F03`) | B19A,ADR-007 | T39; coarse user-entered location, geometric vs visible pass distinction, stale suppression | EXP-08 |
| B20A | P2 (V1.3) | Astronomy Picture of the Day (`G01`) | ADR-005,ADR-008 | T40; credited image/caption, downsampled capped cache, video/copyright fallback, no autoplay | EXP-09 |
| B20B | P2 (V1.3) | Spaceflight news (`H01`) | ADR-005 | T41; bounded headlines, source/date/official link, cache freshness, no full-text scraping | EXP-09 |
| B20C | P2 (V1.3) | On this day in space history (`H04`) | B02 | T42; calendar-matched sourced offline text, honest missing-day state | EXP-09 |

## Ticket template
- ID / goal / linked requirement(s) / writer and reviewer / baseline / approved paths and excluded paths
- Entrypoints / allowed scope / dependency state
- Observable acceptance criteria / test IDs
- Failure cases and target hardware impact
- Changes and evidence / actual commands / status / unresolved issues
- Commit SHA (when committed) / next owner

For standalone work, if a ticket exceeds a context window or 2–3 hours, split into smaller independently testable slices, not a large "finish it all" task. Update STATUS after each standalone slice. For expansion checkpoints follow the [bundle workflow](AI_WORKFLOW.md#expansion-bundles). Prioritize a functioning vertical path over styling beyond B01.
