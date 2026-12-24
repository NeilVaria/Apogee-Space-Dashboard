# APOGEE

**A native Android spaceflight dashboard for the Amazon Fire 7.**

APOGEE turns a 2015 tablet into a desk display. Follow the next rocket launch, see how a mission’s schedule has changed and find out when the International Space Station will pass overhead.

[**Case study · Building APOGEE with Codex and Gemini**](docs/CASE_STUDY.md) · [Architecture](#architecture) · [AI development workflow](#ai-development-workflow)

[**v1.3.0 release notes**](release/v1.3.0/RELEASE_NOTES.md) · [Quick guide](release/v1.3.0/GIFT_QUICK_CARD.md) · [Installation and recovery](release/v1.3.0/INSTALL_AND_RECOVERY.md)

[![Home dashboard showing a Falcon 9 countdown, launch site, upcoming missions and last refresh time](docs/screenshots/v1.3.0/home.png)](docs/screenshots/v1.3.0/home.png)

[Features](#features) · [Screenshots](#screenshots) · [Getting started](#getting-started) · [Data sources](#data-sources) · [Development](#development) · [Documentation](#documentation)

## Features

| Section | What you can do |
| --- | --- |
| **Home** | Watch the next countdown in UK time, pin a mission and see what follows. **Launch Focus** enlarges the countdown in the final hour when the schedule is fresh and precise. |
| **Launches** | Filter by provider, rocket or country. Save up to 20 favourites, set reminders and search up to 200 past launches. |
| **SpaceX** | Review yearly launch counts and average intervals, trace Falcon 9 booster flights, compare flight counts and browse Starship launch milestones. |
| **Explore** | Read spaceflight news, compare two rockets from up to 100 cached configurations and browse 275 Apollo and Space Shuttle events across 192 calendar dates. |
| **Track** | Follow the ISS on an offline world map and check up to four upcoming passes for your observing site, including start time, duration, elevation and bearings. |

### Following a mission

Tap a launch to compare UK and UTC times, check the launch window and read the mission overview. **Vehicle & payload** shows available rocket, pad, booster and recovery details. **Updates** pairs mission reports with schedule changes the tablet has observed.

Choose **Pin to Home** for quick access or **15m Reminder** for a local notification that opens the mission. APOGEE rechecks the schedule before sending a reminder. Fire OS can vary the delivery time. When a verified official webcast is available, scan its QR code to watch on your phone.

## Screenshots

These images were captured on the Fire 7 during v1.3.0 validation. Select any image to view it at 1024 × 600.

| Mission details | Launch history |
| --- | --- |
| [![Starlink launch window in UK time and UTC, mission overview and reminder controls](docs/screenshots/v1.3.0/mission.png)](docs/screenshots/v1.3.0/mission.png) | [![Searchable archive of past launches with providers, rockets and outcomes](docs/screenshots/v1.3.0/history.png)](docs/screenshots/v1.3.0/history.png) |
| **SpaceX hub** | **ISS tracker** |
| [![SpaceX launch counts, average interval and upcoming flights](docs/screenshots/v1.3.0/spacex.png)](docs/screenshots/v1.3.0/spacex.png) | [![ISS ground track and four predicted passes for the default Wickford site](docs/screenshots/v1.3.0/track.png)](docs/screenshots/v1.3.0/track.png) |

## Getting started

APOGEE runs as a standalone app on stock Fire OS. The verified device is the **Amazon Fire 7 (2015)**, model `KFFOWI` (`ford`), running Fire OS 5.3.6.4 (Android 5.1.1, API 22). Use a guest network where possible and keep personal accounts off this older tablet.

1. **Install the signed release.** Signed APKs and keys are stored outside Git. Check the archived APK’s SHA-256 and signing certificate against the [checksums](release/v1.3.0/CHECKSUMS.txt), then follow the [installation guide](release/v1.3.0/INSTALL_AND_RECOVERY.md).
2. **Set up the display.** Open APOGEE from Fire Launcher. Tap the gear to keep the screen awake, schedule night dimming, reorder cards or enable a SpaceX-focused layout.
3. **Set your observing site.** Open **Track**, enter your latitude and longitude and tap **Save site** to calculate local ISS passes.

Use **Exit fullscreen** to show the system bars or **Exit APOGEE** to return to Fire Launcher. After a restart, unlock the tablet and reopen the app.

**Upgrading from v1.0.0?** The signed v1.3.0 release supports an in-place upgrade. Keep the original signed APK and follow the [recovery instructions](release/v1.3.0/INSTALL_AND_RECOVERY.md) if you need to roll back.

## Data sources

| Source | Coverage and offline behaviour |
| --- | --- |
| Launch Library 2 · The Space Devs | Schedules, mission updates, launch history and rocket details. Upcoming launches take priority over optional requests. SpaceX statistics cover only the history loaded on the tablet. |
| CelesTrak and Natural Earth | The tablet calculates ISS positions from cached orbital elements using SGP4 and draws the ground track on an offline map. Predictions stop when the elements become stale. |
| Spaceflight News API | Recent stories require a connection to refresh. |
| NASA historical records | The **Today in space** calendar is bundled with the app and works offline. |

**Countdowns** distinguish scheduled and tentative times. When the schedule is stale or approximate, the countdown stops. Reaching zero alone never confirms liftoff.

**ISS visibility** is an estimate. At the peak of a potentially visible pass, the station must be sunlit and at least 10° above the horizon, with the Sun at least 6° below it. Cloud cover and brightness still affect what you can see.

NASA Astronomy Picture of the Day and standalone Starship events are disabled in v1.3.0. See [known limitations](release/v1.3.0/KNOWN_LIMITATIONS.md) for details.

## Architecture

APOGEE runs on the tablet without a hosted application server or Google Play services. Native Java and XML screens can show the last saved schedule while a refresh is pending. The clock drives the countdown locally, so a one-second tick costs no network requests.

```mermaid
flowchart TD
    LL["Launch Library 2"] --> R["HTTPS refresh and request budgets"]
    N["CelesTrak and Spaceflight News"] --> R
    R --> V["Validate provider responses"]
    V --> S[("Local cache including SQLite")]
    S --> L["Schedule freshness and launch status"]
    S --> O["SGP4 orbit and pass calculations"]
    S --> D["Mission details, history and news"]
    L --> U["Native Android screens"]
    L --> A["Reminder checks"]
    O --> U
    D --> U
    B["Bundled map and space history"] --> U
```

Four of the twelve Launch Library 2 requests allowed per rolling hour are reserved for upcoming launches. A failed refresh leaves the last usable data available. Each feature decides whether that data is still fresh enough for a countdown or prediction. See the [API contracts](docs/API_CONTRACTS.md) and [integration record](docs/STATUS.md).

## AI development workflow

Neil Varia set the scope, made the hardware and release decisions and signed the APK. ChatGPT helped plan the work. The diagram shows how Codex and Gemini shared the v1.3.0 expansion across separate Git worktrees. The app itself runs without an AI service.

```mermaid
flowchart TD
    P["Neil and ChatGPT · scope and acceptance criteria"] --> C["Codex · data and calculations"]
    P --> G["Gemini · Android screens"]
    C --> GR["Gemini reviews backend"]
    G --> CR["Codex reviews UI"]
    GR --> I["Integrate fixes and run regression tests"]
    CR --> I
    I --> T["Verify on the Fire 7"]
    T --> Q{"Neil reviews evidence"}
    Q -->|Needs work| F["Return findings to the writer"]
    F --> I
    Q -->|Accepted| S["Sign and validate the release"]
```

The [case study](docs/CASE_STUDY.md) follows a mission-state bug through review and explains why missing memory samples changed the release claims.

### Release validation

The [signed v1.3.0 test run](release/v1.3.0/RELEASE_NOTES.md) lasted **120.2 minutes** on the Fire 7. The app handled a live schedule slip and a hold across 18 successful schedule refreshes. No crashes or application-not-responding events were recorded. The highest sampled memory footprint was **33.35 MiB PSS** during that run. Continuous peak memory and end-to-end touch latency remain [unmeasured](release/v1.3.0/KNOWN_LIMITATIONS.md).

## Development

The [Android app](app/) uses package `com.apogee.dashboard`. Release v1.3.0 has version code 2 and requires API 22 or later.

**Building from source?** The signed APK is archived privately. Use a separate test device or emulator for the debug build below. It shares the release package name and uses a different signing key, so it cannot update the signed installation.

### Android build and tests on Windows

Open the repository root in Android Studio. Install Android SDK Platform 37 and Build Tools 36.0.0. For PowerShell, point `JAVA_HOME` at Android Studio's bundled JDK and `ANDROID_HOME` at the SDK directory. Run the Gradle wrapper from the repository root.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Keep debug builds separate from the signed installation on the desk tablet.

### Host tests

Use Python 3.10 or newer. These tests use [synthetic scenarios](test-fixtures/) and require no live provider requests.

```powershell
py -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r scripts/requirements-fixtures.txt
.\.venv\Scripts\python.exe scripts/check_fixtures.py
.\.venv\Scripts\python.exe -m unittest discover -s scripts
```

## Documentation

- **Product** · [Requirements](docs/PRODUCT_REQUIREMENTS.md) · [Expanded features](docs/EXPANDED_REQUIREMENTS.md) · [Screens](docs/SCREENS.md) · [Design system](docs/DESIGN_SYSTEM.md)
- **Engineering** · [Architecture](docs/ARCHITECTURE.md) · [API contracts](docs/API_CONTRACTS.md) · [Feature contracts](docs/FEATURE_CONTRACTS.md) · [Decisions](docs/DECISIONS.md)
- **Validation** · [Test plan](docs/TEST_PLAN.md) · [Performance](docs/PERFORMANCE.md) · [Acceptance](docs/ACCEPTANCE.md) · [Security](docs/SECURITY.md) · [Device setup](docs/DEVICE_SETUP.md)
- **Development** · [Backlog](docs/BACKLOG.md) · [Integration history](docs/STATUS.md) · [Agent instructions](AGENTS.md) · [AI workflow](docs/AI_WORKFLOW.md) · [Git workflow](docs/GIT_WORKFLOW.md) · [Release checklist](docs/RELEASE.md)
