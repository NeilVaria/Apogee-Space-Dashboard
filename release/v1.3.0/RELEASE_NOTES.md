# APOGEE v1.3.0 — Release Notes (Expanded Edition)

**Release date:** 23 December 2026
**Package:** `com.apogee.dashboard` · **Version:** `1.3.0` (`versionCode 2`)
**Upgrade continuity:** Signed with the exact same RSA-2048 release certificate as `v1.0.0` (`9c59d31c...`) for seamless in-place `adb install -r` upgrades.
**Target device:** Amazon Fire 7 (2015, `KFFOWI` / `ford`), stock Fire OS `5.3.6.4` (Android `5.1.1`, API 22), `1024×600` landscape display

## What's New Since v1.0.0

- **Five-Section Native Desk Navigation (`S01`, `S05–S08`):**
  - Clean landscape top bar with **Home**, **Launches**, **SpaceX**, **Explore**, and **Track** tabs (API 22-safe styling, accessibility `selected` state, horizontal scrolling at `200%` text size), preserving Launch Focus non-interruption and Settings-first Back navigation.
- **Expanded Mission Detail (`S02`, `EXP-03`, `EXP-04`, `EXP-05`):**
  - Three native sub-tabs: **Mission** (UK + UTC timing, launch window, verified Official Webcast link & offline QR code), **Vehicle & payload** (provider, rocket, launch site, verified stage/booster/recovery facts, and gated detail refresh), and **Updates** (LL2 mission updates alongside locally observed schedule changes in SQLite).
  - Inline **Favourite**, **Pin to Home**, and **15m Reminder** actions backed by a single serialized IO writer (`MissionArchive.setMission`), local inexact alarms with delivery-time revalidation (`ADR-006`), monochrome alpha-only API 22 notification icon, and one-tap deep-link straight back to Mission Detail.
- **Launches, Filters, Favourites & History (`S05`, `EXP-01`, `EXP-03`, `EXP-04`):**
  - Local **Provider**, **Rocket**, and **Country** filters over cached upcoming schedules without altering core Launch Focus eligibility.
  - Saved **Favourites** list (up to 20 missions with last-known snapshot preservation) and searchable **History (LL2)** archive (on-demand pagination up to 10 pages / 200 launches).
- **SpaceX Hub (`S06`, `EXP-06`):**
  - Annual SpaceX launch cadence statistics (with explicit partial-cache coverage scope and exact-NET qualifications), Falcon 9 **Boosters** directory & per-booster flight history, documented flight **Leaderboard**, and **Starship** launch-backed milestones.
- **Explore (`S07`, `EXP-07`, `EXP-09`):**
  - **Today in space** offline calendar (275 verified historical Space Shuttle & Apollo entries across 192 dates), spaceflight **News** (Spaceflight News API v4 with bounded host budget), and **Rockets & compare** (LL2 detailed launcher catalogue up to 100 LRU-cached configurations with side-by-side comparison).
- **ISS Tracker & Local Flyover Predictions (`S08`, `EXP-08`):**
  - On-device Java SGP4 orbital propagation (`ADR-007`) over an offline Natural Earth world canvas using cached CelesTrak ISS GP orbital elements, computing up to 4 upcoming local flyovers with geometric horizon, bearings, and sunlit-at-peak (`≥ 10°`, Sun `≤ −6°`) indicators. Calculations run on a dedicated background worker (`OrbitWorker`) with automatic pause/detach cancellation and stale-ephemeris suppression.
- **Appliance Controls & Night Scheduling (`S04`, `EXP-01`, `EXP-02`):**
  - Appliance-first **Display settings** panel keeping `Keep screen awake`, `Brightness` (`Normal` / `Dim` / `Night`), `Exit fullscreen`, `Exit APOGEE`, `Refresh schedule now`, and UK time zone above the fold, plus **Automatic Night Schedule (UK)** and **Home Dashboard Layout** controls (SpaceX-focused mode, card order, overview box, and calm ambient rotation).

## Activated & Disabled Sources

- **Activated (verified on physical Fire 7 API 22 TLS + offline schema replay):** LL2 upcoming, `HISTORY`, `WEBCAST`, `TIMELINE`, `DETAIL`, `CONFIGURATION`, `LAUNCHER`, `STARSHIP` (launch-backed only), `CATALOGUE`, `CELESTRAK` (ISS GP), and `NEWS` (SNAPI v4).
- **Intentionally disabled:** `APOD` and `APOD_IMAGE` (NASA `api.nasa.gov/planetary/apod` returned `HTTP 503` across repeated Fire 7 probes; degrades gracefully with explicit offline status), standalone non-launch Starship events (pending program attribution), and `B12` automatic startup on boot (gated separately by `ADR-003` and owner provisioning approval).

## Build & Artifact Verification

- **Source commit:** `531a442` on `integration/expansion-v1` (reconciled over annotated MVP tag `v1.0.0` @ `1305f2a`)
- **Signed APK:** `release/v1.3.0/apogee-v1.3.0-signed.apk` (`268,833 bytes` / `262.5 KiB`, SHA-256 `1B655ABD040EA94CE4D79485607D77F72599D3613146E90DD34935973C4E3F50`, v1/v2/v3 verified, RSA-2048 cert `9c59d31c...`, non-debuggable)
- **Automated suite:** `12/12` host fixtures · `18/18` Python unit tests · `148/148` Android JVM unit tests · `lintDebug` & `lintRelease` `0` errors (13 warnings) · `350` release DEX classes with `0` debug/fixture/probe/GMS/legacy-dialog hits.
- **Physical Fire 7 verification & 2-hour reliability soak:**
  - Verified seamless in-place `adb install -r` upgrade from `v1.0.0` → `v1.3.0` preserving cached schedule, live SNAPI v4 news, CelesTrak ISS GP + on-device SGP4 ground track & 4 UK flyovers, LL2 detailed history/SpaceX cadence/Falcon 9 boosters/Starship launch milestone/rocket catalogue, graceful APOD disable, notification deep-link, `100%` & `200%` font scaling, and Wi-Fi-OFF force-stop offline recovery.
  - **120.2-minute uninterrupted soak (`21:40:52Z → 23:41:04Z`):** Single unchanging `PID 1159`, sampled `TOTAL PSS` `24.37 MiB → 29.73 MiB` (peak sampled `33.35 MiB` at `T+30m`, budget `≤ 120 MiB`), `Display Power: state=ON` across all `9/9` samples, `18/18` HTTP 200 LL2 refreshes automatically stepping `15m → 5m (Launch Focus) → 15m` within the 12/hr cap, autonomously handling real Launch Focus entry, a live SpaceX slip (`22:49 → 23:08 UK`), and automatic promotion to the next launch when `Starlink Group 15-21` entered Hold — **`0` crashes / `0` ANRs**.

## Data Attribution

- **Launch Library 2 (The Space Devs):** `https://thespacedevs.com/llapi`
- **CelesTrak:** Dr T.S. Kelso / 18th Space Defense Squadron (`https://celestrak.org`)
- **Spaceflight News API v4:** `https://spaceflightnewsapi.net`
- **Map geometry:** Natural Earth public-domain coastline outline
- **Historical calendar:** Offline curated Apollo & NASA KSC Space Shuttle mission records
