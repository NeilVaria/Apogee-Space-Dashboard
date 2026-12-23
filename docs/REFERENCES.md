# Reference register

Documentation checked via public search 22 Dec 2026; this is source verification, not a live device/API request or ROM validation. Recheck before implementation.

- [Launch Library 2 documentation](https://ll.thespacedevs.com/docs): v2.3.0 supported on accessed docs; 15 anonymous requests/hour; development endpoint stale/limited and documented unthrottled. API fields/modes still need schema mapping verification.
- [Launch Library 2 provider overview](https://thespacedevs.com/llapi): launch scope and anonymous quota.
- [Upcoming endpoint reference/example](https://ll.thespacedevs.com/2.3.0/launches/upcoming/?format=api&limit=2&ordering=net): documented list endpoint and ordering. Do not treat example results as current real data.
- [Android lock task](https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode): managed allowlisting is distinct from screen pinning; API-level restrictions. Not proof of compatibility with forked Fire OS.
- [Android memory tools](https://developer.android.com/topic/performance/memory/guide/tools-overview): dumpsys meminfo and am start examples; actual old OS output may differ.

## Pending verification during tickets
- Exact ford identity and official/community ROM provenance, device-specific recovery and bootloader prerequisites (B00; no generic ROM source endorsed).
- Current AGP/Gradle/JDK compatibility and Android SDK constraints (B02); official Android developer docs, not guessed version pins.
- LL2 OpenAPI status/precision, endpoint payload shape, terms, TLS on target (B03).
- Windows platform-tools and USB ADB verified in B00. See [Fire tablet specifications](https://www.developer.amazon.com/docs/device-specs/ft-device-specifications-fire-models?v=fire_2015).
- License review for any images, fonts, logos and optional APIs. No external media included.

## v1.1 Android Studio documentation (checked 22 Dec 2026)
- [Agent Mode](https://developer.android.com/studio/gemini/agent-mode) and [Build and run](https://developer.android.com/studio/run/): IDE agent deployment, screenshots, Logcat and ADB interaction. Actual IDE/OS/account and device support unverified.
- [Studio release article](https://developer.android.com/blog/posts/llm-flexibility-agent-mode-improvements-and-new-agentic-experiences-in-android-studio-otter-3-feature-drop): Journeys, screenshot-based assertions, cloud authentication for CLI. Optional; verify availability, cost and privacy before use.

## v1.2 expanded roadmap candidate sources (checked via public search 22 Dec 2026 — unverified live on target device)
- **Launch Library 2 v2.3.0 expanded endpoints** (`https://ll.thespacedevs.com/2.3.0/`, dev `https://lldev.thespacedevs.com/2.3.0/`): `/launcher_configurations/`, `/launchers/`, `/launches/` (previous/detailed/Starship search), `/api-throttle`. Anonymous quota 15 req/hr shared across all LL2 routes; terms, payload size, and exact v2.3.0 fields must be verified before implementation.
- **CelesTrak GP Data** (`https://celestrak.org/NORAD/elements/gp.php?CATNR=25544&FORMAT=json`): Public CCSDS OMM JSON / 3LE orbital elements for ISS (NORAD 25544), sourced from U.S. Space Force / 18 SDS and redistributed by Dr. T.S. Kelso. Attribution required; strict unannounced IP throttling requires conservative caching (`<=1 req / 6h`, avoid top/bottom of hour).
- **NASA APOD API** (`https://api.nasa.gov/planetary/apod`): Free; `DEMO_KEY` limited to 30 req/hr and 50 req/day per IP (free personal key 1,000 req/hr, never embedded in shared APK). `media_type` may be `image` or `video`; presence of `copyright` indicates third-party rights rather than US Public Domain.
- **Spaceflight News API v4** (`https://api.spaceflightnewsapi.net/v4/articles/`): Free keyless public API by The Space Devs. No published hard rate limit; good-citizenship caching and attribution to SNAPI + original publisher required; never replicate full copyrighted articles.
- **Lightweight Java SGP4 candidates**: `predict4java` (`com.github.davidmoten:predict4java`) or direct Vallado Spacetrack Report #3 Java ports (`aholinch/sgp4`). Heavy Orekit + Hipparchus rejected for 1 GB RAM / `<10 MiB` APK target. Licence, APK footprint, and reference ephemeris accuracy must be verified in `B19A`.
