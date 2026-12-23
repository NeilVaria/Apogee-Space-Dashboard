# APOGEE expansion · Gemini review and Fire validation

Review the isolated `feature/expansion` code at `1f11869` against `3ef4115`. Codex wrote the expansion. Gemini owns independent review and eventual physical verification. Neil owns release, device, architecture and integration decisions. This is a pre-integration audit. **No ticket has independent acceptance.**

Use [BACKLOG](BACKLOG.md), [expanded requirements](EXPANDED_REQUIREMENTS.md), [contracts](FEATURE_CONTRACTS.md), [tests](TEST_PLAN.md), [performance](PERFORMANCE.md) and [acceptance](ACCEPTANCE.md) as authoritative. [STATUS](STATUS.md) records the individual checkpoints. No Fire, emulator, live LL2, real host TLS, camera or signed expansion release evidence is available from this work.

## Review order

1. Keep B08/B09 and the Christmas APK, tag and evidence independent. Review the expansion diff read-only. Recheck C00–C07 before C08–C10. Record file and line, reproduction, severity, expected result and ticket for every finding. Do not infer correctness from passing host tests.
2. After B09 compare changes in the final release against 3ef4115. Reconcile only in a separate authorized integration worktree. Inspect overlapping application initialization, activity lifecycle, manifest permissions, cache replacement, release flags, signing and diagnostics. Preserve the verified release and rollback identity. No merge, publication, launcher changes or device action is authorized by this handoff.
3. Before enabling a source, verify its contract, terms, TLS on the actual target and request accounting under separate authorization. The expansion source allowlist in `core/flags/FeatureFlags.java` starts empty. Secondary LL2 history, webcast and updates, CelesTrak, SNAPI, APOD metadata and APOD images are offline only. Core upcoming LL2 remains unchanged and may request data on startup. Do not run it during the shared soak. Use controlled fixtures offline. Do not relabel synthetic data as live.
4. Prioritize B16A → B16C → B17B → B17C once B09 and contract prerequisites clear. B17A also needs B16A. B16B → B18A → B18B is independent of the SpaceX directory. The prepared components have no entry point or production mapping.

## All 27 tickets

“Host” covers specific automated logic only. “Partial” identifies implementation or evidence still missing. “Blocked” identifies gated integration. Every row needs independent review and the listed checks. T18 covers two tickets.

| Bundle / ticket | Requirement / test | Existing evidence and actual gap | Independent check on approved build |
|---|---|---|---|
| 01 B10 | R11 A04 T17 | Host · DisplayPolicy, integration tests. Exact provider label only. | Persist SpaceX, check empty set, matching focus and full-feed recovery without extra polls. |
| 01 B11 | R13 T18 | Host · London DST and manual end boundary. Window brightness unmeasured. | Exercise midnight, both DST changes, manual preset, recreation, sleep past end, background and exit restore. |
| 01 B13B | A02 T20 | Host · rotation clock. Dashboard and schedule only. | Verify 30/60/120 seconds, stop, pause, settings, detail, focus, Home and resume without catch-up. |
| 01 B12 | R12 T18 | Blocked · no HOME implementation. Boot receiver restores alarms only. | Require B08, ADR-003 and Neil’s provisioning approval before recovery, alternate launcher and reboot testing. |
| 02 B13E | B01 T23 | Host · combined filters. Country derived only from explicit English or ISO3 location suffix. | Check missing country, reset, back navigation, mixed provider/rocket filters, persistence, no polling. |
| 02 B13D | A08 T22 | Host · cached exact/approximate counts. Summary lives in list. | Check 7/30-day edges, uncertainty, bounded coverage, DST, filters, empty list and partial page. |
| 02 B13A | A01 T19 | Partial · four hero/list presets and summary toggle. No physical layout evidence. | Reorder and hide each card, restart, check summary dependency and locked freshness at 100/200% font. |
| 03 B14A | B03 T24 | Partial · stable favourites, inexact 15-minute lead only, serialized reconciliation. | Test 20-item limit, hold, move, cancellation, duplicate delivery, reboot/time change, revoked permission, stale copy. |
| 03 B13C | A10 T21 | Partial · stored pin and last-known detail. Filtered pins hidden. | Verify hold, stale clock, disappearance, restart and unpin without invented outcome. |
| 03 B14B | B04 T25 | Partial · transactional status/NET observations, 20 per ID and 500 total. | Feed successive snapshots, duplicates and gaps, check timestamps, eviction and write failure isolation. |
| 03 B14C | B06 T26 | Host · MissionPolicy timing guards. | Check opening, inside, close, inverted/missing, held, stale, disappeared, NET distinct from window. |
| 04 B15A | B16 T28 | Partial · 10 pages of 20, local search, outcomes. Endpoint and churn unverified. | Check overlap, duplicate IDs, offline results and oldest check, 429 and four reserved upcoming slots. |
| 04 B14D | B09 B11 T27 | Partial · explicit type ID and name, strict URL and offline QR. Indexed example only. | Confirm official schema, untrusted links, phone decode exact URL, user action only, no browser fallback crash. |
| 05 B16A | C02 T29 | Blocked · normalized payload and panel, no B09 or verified provider adapter. | Validate mission join, supplied mass/orbit, source time, unavailable values and offline access. |
| 05 B16C | C04 C05 T31 | Blocked · serial, reuse, plan, result and stable launch join. Landing mapping unverified. | Check multiple stages and no attempts, unknown vs confirmed outcome independently of launch status. |
| 05 B16B | C03 T30 | Blocked · configuration facts and catalogue, no production units mapping. | Verify configuration identity, height, mass, qualification, provenance, update date and null fields. |
| 05 B16D | C11 T32 | Partial · latest 50 dated comments per mission, 20 missions. Missing timestamps omitted. | Confirm endpoint, order, age, source navigation, malformed page retention and shared detail budget. |
| 06 B17A | D02 T33 | Blocked · chronological milestone panel. No verified Starship feed or evidence routing. | Check source links, uncertain precision, plans and completed tests separately. |
| 06 B17B | D03 D04 T34 | Blocked · serial/ID search, family check and linked flight panel. No populated persistent fleet. | Verify family names, orphan IDs, partial coverage, 100 boosters and launch navigation. |
| 06 B17C | D05 D09 T35 | Blocked · scoped annual counts, mean interval, shared ranks. No mounted hub. | Recompute from documented counts, UTC exact dates, ties, zero/one entry and partial scope. |
| 07 B18A | E01 T36 | Blocked · 100 configurations, lazy reads and LRU. SQL checked on host only. | Test operational and historic queries offline, detail selection, Android SQLite eviction and restart. |
| 07 B18B | E03 E04 T37 | Blocked · side-by-side facts and shared linear bars. No selection route. | Measure height ratio, verify scale labels, same configuration, unknown and incomparable definitions. |
| 08 B19A | F02 T38 | Partial · offline land and track, OMM/TLE parity, Vallado cases 5 and 4632. No live GP verification. | Confirm timestamps, age, date line, stale warning, 5 s visible updates, no hidden work. |
| 08 B19B | F03 T39 | Partial · Wickford and custom location, geometric rise/set, peak viewing estimate. | Compare fresh ephemerides with a separate pass table, check bearings, grazing, rollback and seven-day cutoff. No GPS. |
| 09 B20C | H04 T42 | Host · 275 entries, 192 calendar dates. Intentionally incomplete coverage. | Check London rollover and reopen, same-day entries, citations, missing day and leap day offline. |
| 09 B20B | H01 T41 | Partial · 20 dated publisher headlines, no article bodies. Host disabled. | Check TLS, hourly cap, attribution, link-out, no handler, retained stale entries and malformed response. |
| 09 B20A | G01 T40 | Partial · metadata and one sampled image. Host and image access disabled. | Check daily limit, rights, video/unknown fallback, 4 MiB cutoff, 800×480, 8 MiB disk and memory on exit. |

## Reproduction and evidence

- From the isolated root run `python3 scripts/check_fixtures.py`, `python3 -m unittest discover -s scripts` and `gradlew.bat --offline --no-daemon --max-workers=2 :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:lintDebug :app:lintRelease`. Use the pinned SDK and Android Studio JBR. Actual host used Conda Python. Twelve scenarios, 15 Python tests and 112 debug JVM tests passed. JUnitCore against release Java classes with the same compiled tests, SDK 37.0 stubs, test resources and cached JUnit/JSON/Hamcrest dependencies also passed 112 tests. This is JVM evidence only.
- Debug APK 359264 bytes, v1/v2 signature verified, SHA-256 `6b83e25f6330b7353a91e4892aa4cfbb5a2fc22cadc91d6080fc6b432cfc2d4e`. Unsigned release 195132 bytes, SHA-256 `084df3e62b6b4fe0ea3f530e2d59cf9d0cda9ac955ae4ecf724f52920bfdd99c`. Five expected debug markers absent from release, no native libraries. Both variants retain three lint advisories (fixed landscape, nested weights, overlay overdraw). Measure the last two on Fire. No API 22 AVD or supported acceleration was available.
- Review `ExpansionIntegrationTest`, `SecondaryTest`, `RefreshPolicyTest`, `HostBudgetTest` and `FeatureFlagsTest` together. Measure actual persisted budgets after restart, clock rollback and HTTP 429. LL2 ≤12 attempts per trailing hour across all routes, four reserved for upcoming. CelesTrak ≥6 h plus jitter, APOD ≥24 h, news ≥60 min. No background feed polling.
- NASA [KSC chart](https://www.nasa.gov/wp-content/uploads/2023/04/shuttle-launches-wall-chart.pdf) flight dates supplemented with NASA individual records for [29](https://www.nasa.gov/mission/sts-29/), [70](https://www.nasa.gov/mission/sts-70/), [112](https://www.nasa.gov/mission/sts-112/) and [135](https://www.nasa.gov/mission/sts-135/). Review attribution and reuse before shipping. Pinned QR, SGP4 and Natural Earth notices are in APK assets. OpenCV 4.10 decoded both synthetic QR sizes in both variants.
- Reproduce `IssOrbitTest` with the synthetic TLE at 2024-01-01 UTC, Skyfield 1.53, sgp4 2.25, WGS84 sea level and no refraction. Sample six Wickford passes at 0.25 s and the 55.97°/55.98° N pair at 0.01 s near 9859 seconds, longitude 0.52° E. Compare DE421 apparent solar altitude and satellite sunlight at the six fixture times. The estimate checks full sunlight and twilight only at peak. It can miss partly illuminated passes and cannot predict weather, brightness or obstructions.

## Physical sequence after separate authorization

Record build, device, OS, date, fixture/live state, result, evidence path and reviewer for each row. Preserve a rollback path before installation. Begin with offline launch, exit, navigation, focus and stale states. Capture 1024×600 normal and enlarged text, then restart and run 50 navigation cycles. Check reminders separately, then one approved host at a time. Measure cached median startup ≤3 s, steady PSS ≤90 MiB, Explore/Track peak ≤135 MiB sampled every 5 s, search ≤50 ms typical, position ≤50 ms and seven-day passes ≤250 ms. Verify structured storage ≤15 MiB and signed APK <12 MiB. Complete at least two hours of soak and document any crashes, ANRs, drift, unexpected requests or navigation. Keep B12 separate. Return independent findings and outstanding exceptions to Neil.
