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
