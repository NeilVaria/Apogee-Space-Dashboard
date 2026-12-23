# Performance budgets (proposed, not measured)

Measure release APK on physically verified ford, record OS build, free storage, resolution/density, charging and brightness, cache size and network scenario. API 22 emulator is a compatibility check only. Baseline before adding features; compare same scenario.

| Metric | Target | Release concern / measurement |
|---|---|---|
| Signed APK | <10 MiB | file bytes; if exceeds, investigate before accepting |
| Process cold start | median <=3s, max <=5s (5 runs) | force-stop, am start -W; not a storage-cold boot |
| Cached content visible | <=3s typical | stopwatch/video from tap; network disconnected; distinguish initial Activity display from real content |
| PSS steady | <=80 MiB | dumpsys meminfo after 2 min foreground; record swap separately if available |
| PSS peak during refresh/detail | <=120 MiB | sample each 5s for controlled refresh/navigation; sampled peak not absolute |
| PSS trend | <=15 MiB growth after 50 nav cycles and 10 min idle | compare like-for-like, no forced GC; inspect leak if growing |
| Interactions | >=95% taps visible response <=250 ms | 20 scripted/manual tap samples, approximate screen-record evidence |
| Jank | no sustained stutter; <10% frames >32ms in scripted scrolling where gfxinfo reports | reset, scroll 20s, sample frame stats; note unsupported metrics |
| Network | <=12 attempts/rolling hour and <=2 MiB response | fixture debug counters; production conservative schedule |
| Cache/storage | <=1 MiB normalized cache; app data <=10 MiB | internal file sizes via debug diagnostics; no endless logs |
| Idle work | ticker only updates countdown when visible; none hidden, no periodic wake lock | inspect log/timing and lifecycle |
| Reliability | no crashes/ANRs or unexpected navigation during >=2h soak, 1 restart + 50 navigation cycles | overnight 8h soak post-MVP strongly recommended |

Budget excursions: document actual measurement, reproduction, suspected cause, fix and repeat. Targets are not evidence; if impossible on old hardware, user can approve a revised target only if no functional or safety blocker. Stop if device overheats, is swollen or unstable; do not test by stressing a questionable battery. Prefer lower fixed brightness, no charger modifications, no permanent high-frequency animations.

## Evidence commands (verified serial and authorized test app)
```bash
adb -s "$SERIAL" shell am force-stop com.apogee.dashboard
adb -s "$SERIAL" shell am start -W -n com.apogee.dashboard/.MainActivity
adb -s "$SERIAL" shell dumpsys meminfo com.apogee.dashboard
adb -s "$SERIAL" shell dumpsys gfxinfo com.apogee.dashboard reset
# perform repeatable scrolling
adb -s "$SERIAL" shell dumpsys gfxinfo com.apogee.dashboard
adb -s "$SERIAL" exec-out screencap -p > evidence/dashboard.png
```
Component name provisional until B02. Record actual package/component. Long profiling via USB/scrcpy adds overhead; benchmark without mirroring and note conditions. Avoid deleting caches or system tuning just to improve measurements.

## Proposed expansion budgets (App V1.1–V1.3 — unmeasured; profile on physical hardware before approving)
V1.0 baseline targets above remain unchanged for the core dashboard. Expanded modules load lazily and must stay within these proposed ceilings on 1 GB RAM / 1024×600 hardware:

| Metric | Proposed V1.1–V1.3 target | Measurement / enforcement |
|---|---|---|
| Signed APK (all modules enabled) | `<12 MiB` (keep `<10 MiB` in V1.0) | Measure release APK bytes after adding QR encoder, SGP4, and offline map asset |
| Cold start to Home cached content | `<=3s` median (unchanged from V1.0) | Expansion tabs/controllers must not initialize on cold start |
| PSS steady (Home / Launches / SpaceX) | `<=90 MiB` | `dumpsys meminfo` after 2 min foreground |
| PSS peak (Explore APOD or Track 2D map) | `<=135 MiB` | Sampled every 5s while opening APOD image & 2D ISS map; recycle bitmaps on tab exit |
| Local search / filter latency (`B01`, `B16`, `D03`, `E01`) | `<=50 ms` typical | Query against max-capped local cache (200 history / 100 rockets / 100 boosters) off main thread |
| SGP4 propagation & pass calc (`F02`, `F03`) | `<=50 ms` position; `<=250 ms` 7-day pass list | Background thread; map redraw throttled to `<=0.5 Hz` (every 2–5 s) only while visible |
| Structured cache / DB storage (ADR-004) | `<=15 MiB` | Enforced row caps + LRU eviction; core V1.0 snapshot stays `<=1 MiB` |
| APOD image disk cache (ADR-008) | `<=8 MiB` (max 3–5 downsampled entries) | `inSampleSize` downsampling (`<=800×480`), `<=4 MiB` download stream cap |
| Central network budget (ADR-005) | LL2 `<=12 req/hr` total across ALL LL2 routes; CelesTrak `<=1/6h`; APOD `<=1/day`; SNAPI `<=1/60m` | Zero background polling per feature; verified via scheduler unit/integration counters |
