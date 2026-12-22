# Requirements, assumptions and validation gates

Labels: **U** = user-confirmed requirement or stated selection (not proof of hardware); **D** = documented external fact; **P** = proposed design choice pending evidence/approval; **V** = physical verification still required.

| ID | Label | Statement | How to resolve |
|---|---|---|---|
| A01 | U/V | User selected SV98LN, reports Fire OS 5.7; Fire 7 2015 / ford target specified | ADB product/model/device, exact build fingerprint and physical device match |
| A02 | U/V | 1 GB RAM, 1024×600 landscape target | wm size/density and /proc/meminfo; usable RAM may be lower |
| A03 | P/V | LineageOS 14.1 / Android 7.1/API25, no Google services | Verify exact ROM provenance, variant, bootloader/recovery and known device issues before deciding; booted device SDK check |
| A04 | U | Lightweight native Android Views, no GMS, offline support | Test build on API25 and verified device |
| A05 | U | Dedicated compact desk display for dad; Christmas 2026 priority | User reviews MVP and gift readiness |
| A06 | P | Java-first XML Views; future app ID com.apogee.dashboard | Confirm at scaffold; namespace private, not trademark clearance |
| A07 | D | Launch Library 2 v2.3.0 documented free unauthenticated limit 15 calls/hour | Recheck live docs before implementation; test actual TLS and response shapes |
| A08 | P/V | Wi-Fi, charger, battery, screen brightness, usable touch and clock | Device inspection + soak; stop for unsafe battery condition |
| A09 | P | Default Europe/London, all providers with SpaceX focus optional | Confirm user preference; DST tests |
| A10 | P | Budget targets (not measured) <10 MiB APK, <=80 MiB steady PSS, startup <=3 s median | Physical release build benchmarking |
| A11 | P/V | Foreground refresh, no backend, TLS supported | API probe from exact Android build, no security bypass |
| A12 | P | Unlocked normal app launch first; optional default HOME/kiosk later | Boot and exit recovery tests; authorization for any provisioning |
| A13 | P | No internet video/images MVP; no paid API or notifications | Scope negotiation if necessary |

**Do not conflate** 5.7 (reported Fire OS label) with Android API level. No bootloader state, ROM image, recovery method, battery health, live launch payload or physical performance is verified by this package. Do not use a generic flashing guide.

## Gate order
G0 inventory + physical condition → G1 OS strategy approved and recoverability verified → G2 API25-compatible build + TLS → G3 release acceptance → G4 gift. App can be developed in parallel on an emulator or existing A11, but that does not certify ford. If ROM feasibility is uncertain, keep stock firmware untouched and make a separate fallback compatibility decision after identifying actual API level; don't simply lower minSdk.

## Unresolved assumptions & deferrals (spec v1.2 — 22 Dec 2026)

| ID | Category | Unresolved assumption / deferral | Impact | Resolution gate |
|---|---|---|---|---|
| U01 | Hardware / OS | B00 ADB confirmed `ford` currently runs Fire OS 5.3.6.4 / Android 5.1.1 (**API 22**), below proposed `minSdk 25` (LineageOS 14.1); SV98LN casing & battery health still require Neil's physical inspection | Blocks G1 OS strategy & physical API 25 verification | Neil inspects hardware, approves stock-untouched vs ROM strategy in B00 |
| U02 | External TLS | Real TLS handshake on target OS (API 25 / API 22) unverified for LL2, CelesTrak, NASA APOD, and SNAPI v4 (old CA trust stores may fail) | Blocks live fetch for affected hosts (fail closed, no bypass) | Live HTTPS probe from actual target build (B03, B19A, B20A, B20B) |
| U03 | LL2 v2.3.0 schema & quota | Exact v2.3.0 `mode=detailed`, `vid_urls`, `launcher_stage`, `landing`, `updates`, and Starship routes/sizes unverified live; all LL2 features share 15 anonymous req/hr | May require payload trimming or moving a V1.2 ticket if quota/size tight | Inspect `lldev.thespacedevs.com/2.3.0/` schema in B03 / B16A |
| U04 | Persistence choice | SQLite (`SQLiteOpenHelper`) vs partitioned atomic JSON for V1.1+ history/favourites/catalogues unmeasured on 1 GB RAM | Affects V1.1 (`B14A`, `B15A`) storage & search latency | Benchmark & accept ADR-004 before B14A |
| U05 | API 25 local reminders | `AlarmManager` Doze/standby & Fire OS background behavior without GMS untested on physical hardware | Affects `B03` reminder reliability | Physical reboot/Doze test (`T24`) & ADR-006 approval |
| U06 | SGP4 & visible passes | Lightweight Java SGP4 library licence/APK size and whether solar-illumination twilight math is included for `F03` visible passes | Affects `F02`/`F03` accuracy & pass labeling | Reference vector tests (`T38`, `T39`) & ADR-007 approval |
| U07 | APOD rights & key | NASA `DEMO_KEY` IP limits (30/hr, 50/day) and third-party APOD `copyright` caching rules | Affects `G01` availability & caching | Verify terms & fallback tests (`T40`) & ADR-008 approval |
| U08 | Offline history dataset | Curated `H04` space-history entries and per-entry public-domain/CC-BY-SA citations not yet authored | Deferred to App V1.3 (`B20C`) | Source & licence review in B20C |
| U09 | Performance budgets | V1.0 and V1.1–V1.3 RAM/APK/startup/search/SGP4 targets are proposed, not physically measured | Unproven on 909 MB `ford` | Physical release profiling (`B08` and per-release gates) |
