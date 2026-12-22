# Test strategy

Test pyramid: pure deterministic JVM cases for policy and normalization; adapter/cache integration with fake responses; native screenshot/manual instrumentation on API25 emulator; physical ford release build end-to-end. Tests must never call production API by default. Build verification and hardware evidence distinct. Fixture data in test-fixtures is synthetic normalized schema, not recorded LL2 payload. Add verified external-shape fixtures at B03.

| Test | Scenario / assertions | Requirements |
|---|---|---|
| T01 | Parse exact ISO UTC and offset, leap day, invalid/null, unknown precision, inverted window; no fabricated data | R03,R06 |
| T02 | UK winter UTC and summer BST, DST spring forward/fall back; approximate date not shifted | R03 |
| T03 | Select earliest eligible precise, stable tie-break, hold/unknown visible; valid empty and completed excluded | R01,R06 |
| T04 | Countdown across day boundary, wall-clock jump, zero, hold, stale, tentative; no outcome inferred | R03,R06,R10 |
| T05 | Valid/partial/all-invalid/empty API response, duplicates, oversized body, null fields, unknown enum | R04,R05,R09 |
| T06 | Simulate 429 Retry-After, timeout, 5xx, invalid TLS, concurrent taps and process restarts; persisted rolling budget | R04,R09 |
| T07 | Cache write failure/interruption, corrupt/old schema, restart offline, initial no cache, valid empty | R04,R05 |
| T08 | Dashboard normal, names >100 chars, 1024×600 actual dp, 200% font, offline/empty/unknown; screenshots reviewed | R01,R05 |
| T09 | Tap each row, details missing fields, back scroll position, selected record drop on refresh | R02,R06 |
| T10 | Clock changes/timezone, resume/background, Activity recreation; no duplicate jobs, correct focus state | R03,R07,R10 |
| T11 | Airplane/offline after success and from cold no cache; restore Wi-Fi and eventual recovery | R04,R05 |
| T12 | Keep-awake toggle, brightness/exit restore, landscape, back and settings; reboot and manual recovery | R07,R08 |
| T13 | Signed release startup, 50 navigation cycles, 2h soak with Wi-Fi loss/return, no crashes/ANRs | R01–R10 |
| T14 | APK size, PSS, startup, interaction, network and cache budgets | R09 |
| T15 | Permissions/build audit no GMS, telemetry, secrets, fixture live confusion, debug-only controls absent | R09 |
| T16 | Focus <=60 min only, stale/hold cancels, back suppression, detail never auto-navigates | R10 |
| T17 | Optional provider filter persists; no matches and focus correct | R11 |
| T18 | Optional boot/HOME escape and alternate launcher recovery; optional schedule dim and DST | R12,R13 |

## Execution stages
- Each ticket: JVM tests + lint/compile when scaffolded; fixture-driven integration; screenshot for UI changes. Use fake clock advancing time, not sleeps in unit tests. Simulate transport 429 and deadlines rather than hitting real server repeatedly.
- CI proposed: wrapper validate, assembleDebug, testDebugUnitTest, lintDebug (actual tasks verified after scaffold); no signing key or production API in CI. Optional emulator API25 smoke if feasible; don't make desktop-dependent CI mandatory.
- Device smoke: install selected signed artifact, confirm API/density, first launch with Wi-Fi, refresh (respect limit), open detail/back, offline restart, restored Wi-Fi, screen brightness, manual exit, reopen after reboot.
- Physical release: APK hash, release build variant, test date, sanitized device ID label/SDK, screenshot files, perf and log summary, failures, tester. Real launch data may be stale; verify against source UI and timestamp without claiming certainty.

## Evidence template
Ticket / commit SHA / build fingerprint sanitized / API / resolution & density / fixture or real endpoint / test ID / steps / expected / actual / PASS FAIL BLOCKED NOT RUN / evidence path / notes. Never call a test passed merely because code compiles. No logs with credentials/serial or private user data in repo.

## Pre-Android gate H01 (v1.1)
Run `python3 scripts/check_fixtures.py` and `python3 -m unittest discover -s scripts -p 'test_*.py'` with host-only dependencies. Validate normalized schema, semantic constraints and fixture expectations against a small reference policy; exercise negative cases. These checks are NOT Android tests, external LL2 validation, real data, or release evidence. B03 must port the scenarios to deterministic JVM tests of actual repository/domain behavior, including status and precision mappings. B02A must prove debug fixture dashboard→detail→back on actual authorized hardware if possible (else explicitly mark physical blocked and use an emulator or approved A11); no need to wait for live API. No cache or network completion implied.
