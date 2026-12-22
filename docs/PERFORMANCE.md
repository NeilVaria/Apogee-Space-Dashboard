# Performance budgets (proposed, not measured)

Measure release APK on physically verified ford, record OS build, free storage, resolution/density, charging and brightness, cache size and network scenario. API25 emulator is a compatibility check only. Baseline before adding features; compare same scenario.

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
