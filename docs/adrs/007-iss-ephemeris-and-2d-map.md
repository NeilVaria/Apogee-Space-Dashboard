# ADR-007 — Lightweight Java SGP4 propagation & 2D offline ISS map

- **Status:** Proposed (22 Dec 2026) · Owner: Neil (author: Gemini; reviewer: Codex)
- **Context:** Features `F02` (ISS tracking map) and `F03` (local ISS flyover predictions) in App V1.3 must run smoothly on 1 GB RAM / ARMv7 / 1024×600 without GPS, WebView, Google Maps/GMS, or continuous live-telemetry polling.
- **Decision (proposed):**
  1. **Orbital elements source:** Fetch CelesTrak GP OMM JSON (or 3LE fallback) for NORAD `25544` (`https://celestrak.org/NORAD/elements/gp.php?CATNR=25544&FORMAT=json`) at most once per 6 hours (ADR-005), storing element epoch and `fetchedAtUtc`.
  2. **Propagation library:** Use a lightweight pure-Java Vallado SGP4 implementation (candidate: `com.github.davidmoten:predict4java` or clean Vallado Spacetrack Report #3 Java port, subject to licence and APK footprint check `<200 KiB`). Compute sub-satellite lat/lon, ground track (~1 orbit ahead), and observer topocentric azimuth/elevation passes off the main thread.
  3. **2D Map rendering:** Render onto a custom Android `View` (`Canvas`) over a compact, static, offline equirectangular vector/raster world map asset (verified licence, downsampled to `<=1024×512` `RGB_565` ~1 MiB RAM). Update marker every 2–5 s only while the Track tab is visible; stop immediately when hidden.
  4. **Coarse observer location:** User manually enters coarse location (city/preset or rounded lat/lon to 0.1°); **no** GPS or Android location permissions.
  5. **Honesty & staleness gates:** Always display calculation timestamp, orbital element epoch age, and `"Calculated from orbital elements — not live telemetry"`. Clearly distinguish **geometric passes** (above horizon) from **visible passes** (requires twilight/sunlit-ISS geometry check; if solar-illumination calculation is not implemented, label passes strictly as geometric). Suppress flyover predictions and warn on map if orbital elements are older than **7 days** or device clock is implausible.
- **Alternatives considered & rejected:**
  - *Orekit + Hipparchus:* Rejected — too large (multi-MB JARs + planetary/leap-second data tables) for 1 GB RAM / `<10 MiB` APK target.
  - *WebView + Leaflet / Google Maps SDK:* Rejected — violates no-WebView / no-GMS constraints and heavy RAM usage.
  - *Polling a live "where is the ISS" REST endpoint every few seconds:* Rejected — wastes network, fails offline, and violates good-citizenship rate limits.
- **Consequences:** Works fully offline for days from a single ~1 KB GP JSON fetch; accuracy naturally degrades with element age and is surfaced transparently.
- **Validation gate:** Reference unit tests comparing SGP4 outputs against Vallado Spacetrack Report #3 test vectors and known reference pass predictions (within documented tolerance), plus PSS/frame profiling on physical hardware (`T38`, `T39`).
