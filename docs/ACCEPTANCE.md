# Release acceptance matrix

All results NOT RUN at bootstrap. A passing automated test alone does not establish physical compatibility. User approves trade-offs explicitly; record revision and whether alternate hardware used.

| Gate | Requirement(s) | Evidence / pass condition |
|---|---|---|
| C00 Hardware | A01–A03,A08 | physical inventory and safe charger/battery, actual OS/API, decision and recovery path |
| C01 Core | R01,R03 | T01–T04,T08; screenshot readable in actual landscape; valid statuses, correct UK time |
| C02 Detail | R02,R06 | T09; accessible tap/back, missing data safe, vanished launch not treated as completed |
| C03 Data | R04,R05,R09 | T05–T07,T11,T15; real TLS and schedule check; offline restart last good, rate cap |
| C04 Timing | R03,R06,R10 | T02,T04,T10,T16; DST/time shift; stale/hold/zero safe; no auto-navigation |
| C05 Appliance | R07,R08 | T10,T12; visible exit, app-window brightness restored, screen-on option, reboot recovery |
| C06 Reliability | R01–R10 | T13,T14; release physical soak, no crash/ANR, budgets or approved exceptions |
| C07 Release | all P0 | signed release APK and SHA256, no demo/live confusion, permissions audited, setup/recovery/known limitations recorded |

### Post-MVP expansion gates (App V1.1–V1.3)
V1.0 P0 gates (`C00–C07`) remain mandatory and unchanged for every subsequent release (no regression in core dashboard, offline reliability, safe exit, or TLS).

| Gate | Release & feature IDs | Evidence / pass condition |
|---|---|---|
| C08 Dashboard & Launches | V1.1 (`A01,A02,A04,A08,A10,B01,B03,B04,B06,B09,B11,B16`) | T17, T19–T28; freshness indicator cannot be hidden; rotation never interrupts detail/settings; API 22 local reminders survive reboot/tz and suppress stale alarms; QR decodes exact verified HTTPS URL; bounded history & local search within RAM/storage budget |
| C09 Mission Depth & SpaceX | V1.2 (`C02–C05,C11,D02–D05,D09`) | T29–T35; payload/booster/recovery provenance & planned-vs-confirmed distinction verified; Starship milestones honest on uncertainty; leaderboard/stats declare as-of date, scope, and ties; LL2 central quota respected |
| C10 Explore & Track | V1.3 (`E01,E03,E04,F02,F03,G01,H01,H04`) | T36–T42; rocket comparison unit equivalence & proportional scale; SGP4 position/passes validated against reference ephemerides with stale suppression & no GPS; APOD downsampled/capped cache + video/copyright fallback; SNAPI attribution without full-article copy; offline history missing-day state |

P0 stopper: unsafe device, incompatible/unverified firmware, TLS bypass, crash/ANR in common workflows, data loss on transient failure, misleading countdown/outcome, unusable UI, no safe exit, signing mismatch, unverified build artifact. Reduced-scope alternative requires user agreement, but never waive safety, trust, data integrity or transparent labeling.

## Definition of done for each PR
Clear task ID; code and relevant docs changed; tests added/updated; local commands/results recorded; physical tests when required explicitly PASS/FAIL/BLOCKED; screenshot before/after for UI; no secrets; no changes outside scope without approval; perf and API 22 risks reviewed; outstanding issues on STATUS/backlog; reviewer addresses blocking findings.

Release approval record: device / commit / APK hash / scope revision / gate results / exceptions / authorizing user / date.
