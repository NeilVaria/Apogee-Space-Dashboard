# Screens and UX specification

These are textual wireframes for prototype approval, not finalized artwork. Show synthetic missions in prototype with fixture label.

## S01 Dashboard / ambient (R01, R03–R07)
Header: APOGEE | local time and zone | Settings. Left feature card: status (e.g. Scheduled / time approximate), countdown or date, mission name, rocket and provider, site, NET local time. Right: Upcoming list sorted as contract; concise two-line rows, highlight selected/featured, tap opens detail. Footer last checked in local time and data condition; refresh with cooldown. Card labels and status copy remain legible from arm's length.

Variants: fresh snapshot; initial loading; no cached launches; offline with cache; stale cache despite network; empty eligible launches; unknown NET; hold/scrubbed; passed NET awaiting update. Never display blank countdown as 00:00:00 except exact moment then immediately transition. P0 no image; P2 licensed photos optional.

## S02 Mission detail (R02)
Top: Back, full mission name and status. Scroll content: launch timing (local and UTC, precision/window if present), overview description (or honest unavailable text), launch provider, vehicle, mission/orbit and launch site when present. If selected launch drops off feed, show last-known record with "No longer in upcoming feed; outcome not confirmed." A fetched detail endpoint is not needed for MVP; use cache. No external links unless valid HTTPS and approved later. Tabs Mission/Rocket/Flight/Updates are P2, not empty placeholders.

## S03 Launch focus (R10)
When featured precise scheduled launch <=60 min away and status allows, dashboard replaces some secondary material with larger countdown and scheduled time. Show status and data age throughout. No claim of live telemetry. Hold/unknown/stale stops auto focus; after zero show awaiting update. While user in detail/settings, do not navigate away. Manual Back or toggle returns to ambient and respects suppression for same launch until another launch or explicit re-enable.

## S04 Settings (R07–R09)
Local timezone (MVP Europe/London fixed default, UTC shown in details), keep screen awake toggle, dim/normal preset, refresh now, app version and data source attribution. Exit/recovery path visible. P1 filter and automated night schedule. If hidden developer controls are added later, debug build only.

## UX review checklist
Contrast, 48dp touch areas, no scrolling necessary for primary launch time, line wrap under 200% font scale, long names, offline without color alone, all controls discoverable, no fake data. Compare actual physical screenshot at measured resolution/density before locking layout.

## Expanded v1.2 navigation & screens (App V1.1–V1.3)
`S01–S04` remain the independent V1.0 MVP screens. Post-MVP releases organize expanded capabilities under five top-level tabs plus Settings, referencing [APOGEE_UI_Prototype_v1.2.html](../prototype/APOGEE_UI_Prototype_v1.2.html) for visual direction only (no demo/debug controls in production):
- **Home (`S01` expanded — `A01, A02, A04, A08, A10`, `R10`):** Ambient dashboard with customisable widget slots (select/order/hide; freshness indicator non-hideable), optional SpaceX-focused mode indicator, pinned favourite mission card (retaining hold/stale/disappeared-mission honesty), weekly (7d) & monthly (30d) bounded launch overview, launch focus countdown, and configurable automatic screen rotation with pause/stop (never interrupts active detail/settings).
- **Launches (`S05` — `B01, B03, B04, B06, B09, B11, B16`):** Upcoming list + Searchable History sub-view, local provider/rocket/country filters (combine/clear, state retained, zero extra requests), favourite toggles + local reminder controls, and observed postponement history.
  - **Mission Detail (`S02` expanded — `B04, B06, B09, B11, C02, C03, C04, C05, C11`):** Sectioned into **Mission** (timing, distinct launch window start/end countdown, overview, official HTTPS webcast link + offline QR code), **Vehicle & payload** (payload info, rocket config specs with units/provenance, source-linked booster ID & reuse, planned vs confirmed recovery), and **Updates** (chronological source-timestamped updates + observed postponement history).
- **SpaceX (`S06` — `D02, D03, D04, D05, D09`):** SpaceX overview, Starship development tracker (source-linked milestones with planned vs completed & uncertain dates), searchable Falcon 9 booster directory, per-booster flight history with partial-completeness caveats, booster reuse leaderboard (documented counts, as-of date, tie handling), and annual launch/cadence statistics with explicit dataset scope.
- **Explore (`S07` — `E01, E03, E04, G01, H01, H04`):** Searchable offline-cached Rocket directory (lazy-loaded detail), two-vehicle Rocket comparison tool (equivalent units, explicit missing/non-equivalent markers), proportional Visual rocket size comparison, Spaceflight news (bounded headlines/date/source + official link, no full-article copy), On this day in space history (offline calendar-matched text + missing-day state), and Astronomy Picture of the Day (date, credit/copyright, downsampled cached image, video/copyright fallback without autoplay).
- **Track (`S08` — `F02, F03`):** Lightweight 2D ISS tracking map (calculated position & ground track from cached orbital elements, calculation time, element age, `"not live telemetry"` caveat) and Local ISS flyover predictions (coarse user-entered location, no GPS; predicted local pass time/duration/elevation/direction; explicit geometric vs visible pass distinction; suppressed when orbital elements are stale).
- **Settings (`S04` expanded):** Preserves all V1.0 controls (timezone, keep-awake, dim/brightness restore, manual refresh, exit/recovery, source attribution) and adds widget configuration (`A01`), rotation interval (`A02`), reminder defaults (`B03`), coarse observing location (`F03`), and release/source attribution for CelesTrak, NASA APOD, and SNAPI v4.
