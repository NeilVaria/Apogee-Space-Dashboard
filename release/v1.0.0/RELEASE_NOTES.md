# APOGEE v1.0.0 — Release Notes (Christmas MVP)

**Release date:** 23 December 2026
**Package:** `com.apogee.dashboard` · **Version:** `1.0.0` (`versionCode 1`)
**Source / Tag:** Built from `origin/main` baseline `3ef4115` plus `v1.0.0` release metadata and documentation; annotated Git tag `v1.0.0` (no APK rebuild or re-signing after validation)
**Target device:** Amazon Fire 7 (2015, `KFFOWI` / `ford`), stock Fire OS `5.3.6.4` (Android `5.1.1`, API 22), `1024×600` landscape display

## Highlights

- **Calm Landscape Desk Dashboard (`S01`, `R01`, `R03–R06`):**
  - Displays the next eligible upcoming orbital launch with mission title, provider, launch vehicle, launch site, status badge, UK local scheduled time (`Europe/London`, GMT/BST aware), and live ticking 1 Hz countdown whenever an exact future launch time is available — labeled `T− SCHEDULED COUNTDOWN` (`SCHEDULED`) for confirmed times and `T− TENTATIVE COUNTDOWN` (`TENTATIVE`) when an exact time is still unconfirmed (`TBC`).
  - Scrollable upcoming launch list with clear bounded coverage labeling (`Next 20 returned launches · UK time`) and honest countdown suppression for approximate/date-only/month-only/year-only schedules (`Date approximate`), unconfirmed times (`Time to be confirmed`), holds (`ON HOLD`), scrubs, passed-NET (`Awaiting status update`), clock rollback warnings, stale data, and valid empty schedules.
- **Mission Detail & One-Tap Back Navigation (`S02`, `R02`, `R06`):**
  - Tap the featured card or any upcoming row for complete mission details: UK local time, UTC reference (with explicit UTC calendar-date disambiguation across BST midnight), precision, launch window, upstream `Source Updated` timestamp, full unellipsized launch name, overview, provider, vehicle, target orbit, and launch site.
  - One-tap `← Back` returns directly to the previous dashboard scroll position and highlighted mission. If a live refresh updates or drops the open mission, APOGEE preserves the last-known details and clearly labels what changed without inventing an outcome.
- **Text-Only Launch Focus Mode (`S03`, `R10`):**
  - Automatically enters a high-legibility Launch Focus countdown within 60 minutes of a fresh, exact, active (`SCHEDULED` or `TENTATIVE`) launch (`Planned launch time · not live telemetry`) without interrupting open Mission Details or Settings.
  - Exiting Launch Focus suppresses automatic re-entry for that launch while providing a `Launch focus` button to re-enter manually; dashboard scroll position is preserved across both automatic and manual transitions.
- **Cache-First Offline Resilience & Bounded API Usage (`R04`, `R05`, `R09`):**
  - Fetches live upcoming launches from **Launch Library 2 v2.3.0** (`The Space Devs`) using standard platform certificate-validated HTTPS (no TLS bypasses, no cleartext traffic).
  - Atomically caches the last known good snapshot on internal private storage so restarts without Wi-Fi immediately display the last known schedule with clear `Offline · cached` and data-age indicators.
  - Enforces a persisted rolling request cap (`<=12` attempts per trailing 60 minutes across restarts), foreground-only refresh cadence (15 minutes nominal; 5 minutes inside eligible `<=60m` Launch Focus), single in-flight request protection, and HTTP `429 Retry-After` cooldown compliance.
- **Appliance Display Controls & Safe Exit (`S04`, `R07`, `R08`):**
  - Sticky immersive fullscreen landscape while open, foreground-only keep-screen-awake (defaults On), and three app-window-only brightness presets (`Normal`, `Dim`, `Night`) that never alter permanent Android system brightness.
  - Persistent display preferences across restarts, accessible `Refresh schedule now`, an `Exit fullscreen` / `Enter fullscreen` toggle that shows or hides Fire OS system bars while staying inside APOGEE, and an explicit `Exit APOGEE` control (plus Back from the main dashboard) that closes APOGEE and immediately restores system navigation bars, brightness, and normal screen sleep.
- **Lightweight & Private by Design (`R09`):**
  - Pure native Java and Android XML Views (`101.7 KiB` signed APK, zero Google Play Services, zero third-party runtime dependencies, zero user accounts, zero analytics or background services).
  - Verified readable at `200%` font scale with `>=48 dp` touch targets.

## Data Attribution

Launch schedule data is provided by **Launch Library 2 (The Space Devs)** (`https://thespacedevs.com/llapi`). APOGEE is a private personal display and is not affiliated with The Space Devs, SpaceX, NASA, or any launch provider.
