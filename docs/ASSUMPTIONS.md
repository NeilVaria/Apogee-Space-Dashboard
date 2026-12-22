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
