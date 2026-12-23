# APOGEE v1.0.0 — Known Limitations & Operational Risks

## 1. Target OS Security & Hardware Age

- **Unsupported operating system:** The 2015 Amazon Fire 7 runs stock Fire OS `5.3.6.4` (Android `5.1.1`, API 22, security patch `2018-03-01`). APOGEE minimizes exposure (no GMS, no accounts, no WebView, no telemetry, strict HTTPS, minimal permissions) but cannot patch OS-level vulnerabilities.
- **Usage boundary:** Use this tablet exclusively as a desk display — do not sign into personal email, banking, password managers, or sensitive accounts, and isolate on a guest/IoT Wi-Fi network where available.
- **Aging battery & charger:** Although physically inspected with no concerns on 23 Dec 2026, stop unattended plugged-in operation immediately if the tablet ever becomes unusually warm, swells, or charges erratically.
- **Release signing key custody:** Future in-place updates (`adb install -r`) for `com.apogee.dashboard` require the exact offline RSA-2048 keystore (`apogee-release.jks`) and passphrases stored outside Git. Losing the signing key forces a destructive uninstall (wiping local cache and display preferences) before any future update can be installed; see `INSTALL_AND_RECOVERY.md` for offline backup requirements.

## 2. Data Source & Schedule Constraints

- **Planned NET times, not live telemetry:** Launch Library 2 provides scheduled *Not Earlier Than* (NET) launch times and status updates — not live rocket telemetry or real-time launch outcome confirmation. When a countdown reaches zero, APOGEE displays *Awaiting status update* rather than inventing liftoff or success.
- **Exact tentative (`TBC`) countdowns:** When Launch Library 2 supplies an exact future timestamp with status `TENTATIVE` (`TBC`), APOGEE shows a live ticking countdown clearly labeled `T− TENTATIVE COUNTDOWN` (and enters Launch Focus within 60 minutes when fresh) rather than hiding the time; approximate or non-exact schedules suppress live countdowns.
- **Bounded page coverage:** APOGEE fetches the next 20 upcoming launches (`limit=20&ordering=net&mode=normal`) in a single page and explicitly labels the dashboard when the 20-item page is full (`Next 20 returned launches · UK time`).
- **Anonymous rate limit:** Launch Library 2's free anonymous tier is documented at 15 requests/hour (potentially shared across clients on the same public IP/NAT). APOGEE conservatively enforces `<=12` attempts per rolling 60 minutes and honors HTTP `429 Retry-After` cooldowns; during heavy shared-IP rate limiting, cached data remains visible until the cooldown expires.
- **Upstream certificate lifecycle:** APOGEE uses standard Android API 22 platform TLS validation and intentionally fails closed if an upstream TLS certificate chain becomes incompatible with Android 5.1.1's system CA store in future years (no insecure TLS bypass).

## 3. MVP Feature Boundaries (Deferred Post-Christmas)

- **Manual relaunch after reboot:** APOGEE is a standard Android launcher app (no default HOME replacement or boot receiver in v1.0.0). After a tablet restart, unlock and tap APOGEE from Fire Launcher (`B12` deferred).
- **Fixed UK display timezone:** Main dashboard times always display in `Europe/London` (automatic GMT/BST) with UTC references in Mission Detail.
- **No provider filter or automatic night schedule in v1.0.0:** All upcoming providers are displayed together (`B10` SpaceX-focused mode deferred), and brightness dimming (`Normal` / `Dim` / `Night`) is switched manually in Settings (`B11` automatic night schedule deferred).
- **No launch reminders, history archive, or webcams in v1.0.0:** Favourites/reminders, rocket/booster directories, ISS tracking, APOD, and spaceflight news remain scoped to post-MVP releases (`V1.1–V1.3`).
- **Stock Fire OS notifications/launcher:** On stock Fire OS without root, system updates or OS events could still surface occasionally outside APOGEE; exiting APOGEE returns directly to Fire Launcher.

## 4. Owner-Accepted v1.0.0 Verification Exceptions

For the personal-use `v1.0.0` Christmas MVP release, the product owner explicitly reviewed and accepted two physical evidence limitations (recorded transparently as owner-accepted exceptions rather than independently verified passes; no application defect was observed):

- **Missing intermediate navigation PSS measurements:** During the 50-cycle verified navigation run, per-5-cycle intermediate `dumpsys meminfo` totals were not captured (pre-cycle `29.34 MiB`, post-cycle `29.30 MiB`, `T+6m 28.78 MiB`, and `T+11.2m 27.88 MiB` were recorded). Definitive intermediate peak-memory sampling is deferred to the expanded application's physical acceptance phase.
- **Incomplete interaction presentation timing provenance:** Raw `getevent` / `SurfaceFlinger` capture files were removed after parsing into the local timing summary, and one sample (`TAP 12`) showed a `SurfaceFlinger` col-1 / frame-ready timestamp anomaly. Definitive interaction responsiveness measurement with retained raw provenance is deferred to the expanded application's physical acceptance phase.
