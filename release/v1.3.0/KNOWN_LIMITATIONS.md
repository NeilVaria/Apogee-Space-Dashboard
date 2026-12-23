# APOGEE v1.3.0 — Known Limitations, Operational Risks & Acceptance Disclosures

## 1. Target OS Security & Hardware Age

- **Unsupported operating system:** Amazon Fire 7 (2015, `ford`) runs stock Fire OS `5.3.6.4` (Android `5.1.1`, API 22, security patch `2018-03-01`). APOGEE minimizes exposure (zero GMS, zero third-party runtime libraries, zero WebView, zero accounts or telemetry, strict platform TLS, `usesCleartextTraffic="false"`), but cannot patch OS-level vulnerabilities.
- **Usage boundary:** Operate exclusively as a desk display without personal accounts; prefer a guest/IoT Wi-Fi network where available. Stop unattended charging immediately if unusual warmth, swelling, or charging anomalies occur.
- **Release signing key custody:** Future in-place updates (`adb install -r`) require the exact offline RSA-2048 keystore (`apogee-release.jks`) and passphrases stored outside Git.

## 2. Disabled Optional Sources & Data Coverage Boundaries

- **NASA APOD (`APOD` / `APOD_IMAGE`) intentionally disabled:** Two independent physical Fire 7 probes on 23 Dec 2026 confirmed `https://api.nasa.gov/planetary/apod?api_key=DEMO_KEY` passed API 22 TLS (`ISRG Root X1`) but returned upstream `HTTP 503` (`upstream connect error or disconnect/reset before headers`). The Explore → APOD tab remains gracefully disabled with truthful offline status rather than failing or blocking the release.
- **Standalone Starship non-launch events disabled:** Physical Fire 7 probing of `events/?program=1` showed `mode=normal` omits `program[]` attribution on returned event objects. SpaceX Hub → Starship displays verified launch-backed Starship milestones from LL2 previous launches only.
- **Unverified payload/failure fields preserved as unknown:** Across all verified LL2 v2.3.0 detailed launch captures, `rocket.payloads` was empty (`[]`), and only positive landing recovery (`attempt=true, success=true`) was observed; unconfirmed payload records, pending/failed/no-attempt recovery semantics, complete-stack height bars, and comparable LEO payload conditions are conservatively withheld rather than inferred.
- **Partial cache & bounded request budgets:** Launch Library 2 anonymous limits (15 req/hour shared per public IP) are respected via a persisted foreground rolling cap (`<=12` attempts / 60m, reserving 4 attempts for core upcoming launches). History archive caches up to 10 pages (200 launches), rocket catalogue up to 100 LRU configurations, and SQLite structured archive is capped at 12 MiB (`ADR-004`).
- **ISS orbital calculations (`not live telemetry`):** ISS ground track and local flyover predictions are computed on-device via SGP4 from cached CelesTrak GP elements (max 1 refresh per 6h + jitter, avoiding busy provider windows). Predictions use geometric horizon (`≥ 10°`, Sun `≤ −6°` for sunlit-at-peak), omit atmospheric refraction and weather/brightness claims, and suppress flyovers automatically if orbital elements become stale or device clock rollback is detected.
- **Inexact local reminders (`ADR-006`):** Launch reminders use API 22 local inexact alarms (`AlarmManager`) with delivery-time schedule revalidation; alarms may fire slightly after the nominal T−15m mark depending on OS scheduling, and stale or changed launches are labeled honestly rather than presenting outdated countdowns.

## 3. Appliance & Provisioning Boundaries

- **Conventional standalone application (owner decision, 23 Dec 2026):** Product owner Neil explicitly decided to retain APOGEE as a conventional standalone Android application. `B12` automatic startup on boot, launcher replacement, kiosk provisioning, and further Fire OS modifications are intentionally excluded. After a tablet restart, unlock and tap **APOGEE** in Fire Launcher.
- **Fixed UK primary timezone:** Primary schedule times and automatic night scheduling use `Europe/London` (automatic GMT/BST), with UTC references in Mission Detail.

## 4. Physical Measurement Methodology & Owner-Accepted Residual Disclosures

- **Frame rendering duration (`dumpsys gfxinfo`) vs touch-to-visible latency:** Hardware GPU frame profiling (`debug.hwui.profile=true`) on the Fire 7 measured per-action maximum `Draw + Prepare + Process + Execute` frame rendering durations across 20 navigation interactions (`min 12.80 ms`, `median 16.425 ms`, nearest-rank `p95 40.34 ms`, `max 54.61 ms` vs `≤ 300 ms` budget). These measure post-dispatch UI/GPU frame rendering durations, **not** synchronized touch-digitizer-to-visible-frame latency (which requires external optical capture or instrumented input-to-commit tracing).
- **Sampled memory (`dumpsys meminfo` PSS) vs continuous peak allocation:** Memory measurements during the 50-cycle navigation test (11 periodic samples every 5 cycles on `PID 25716`: start `24.06 MiB`, highest sampled `34.56 MiB`, cycle 50 `34.44 MiB`) and the 120.2-minute signed `v1.3.0` reliability soak (9 periodic samples every 15 minutes on `PID 1159`: start `24.37 MiB`, highest sampled `33.35 MiB`, `T+120m` `29.73 MiB`) represent periodic point-in-time kernel `TOTAL PSS` snapshots rather than continuous sub-second allocation traces.
- **Residual limitations accepted by product owner (Neil, 23 Dec 2026):**
  1. Synchronized end-to-end touch-to-visible latency (as distinct from `dumpsys gfxinfo` frame rendering durations) and continuous sub-second memory tracing (as distinct from periodic `dumpsys meminfo` PSS snapshots) remain unmeasured on this 2015 API 22 device.
  2. `NASA APOD` (`APOD`/`APOD_IMAGE`) remains disabled due to confirmed upstream NASA `HTTP 503` outages on 23 Dec 2026; re-activation requires a future successful metadata + eligible image capture and explicit owner approval.
  3. Standalone non-launch Starship events, unverified nonempty payload arrays, pending/failed/no-attempt recovery outcomes, complete-stack height bars, and comparable LEO conditions remain conservatively withheld until upstream schema evidence is obtained.
  4. APOGEE is intentionally retained as a conventional standalone app without `B12` automatic startup, launcher replacement, kiosk provisioning, or further Fire OS modifications.
