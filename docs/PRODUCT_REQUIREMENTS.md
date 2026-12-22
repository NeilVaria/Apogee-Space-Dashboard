# Product requirements — MVP

## Problem
A space enthusiast should see what is scheduled next across providers without opening websites, and understand a mission without leaving the display. This is a glanceable appliance, not a full space encyclopedia.

## Audience and success
Primary: dad, interested in SpaceX, sits at desk and sees next planned launch from roughly arm's length or across desk. Secondary: Neil, installs and maintains it. Success is an independently usable tablet, not feature count: clear countdown/date, honest status, useful detail on tap, persistent offline display, predictable recovery. No account setup for recipient.

## Scope and requirements
| ID | Priority | Requirement |
|---|---|---|
| R01 | P0 | Landscape dashboard: next eligible launch, provider, rocket/site if available, status, scheduled local date/time and countdown if precise; upcoming list of up to 6 visible rows with scrolling to bounded cached list |
| R02 | P0 | Tap a row or featured card to open mission detail; return in one tap, retaining selection/list state |
| R03 | P0 | Dates in Europe/London by default, accessible UTC reference in detail. Exact/estimated/unknown precision handled; no false precision |
| R04 | P0 | Refresh LL2 on foreground schedule, manual refresh subject to budget; last successful fetch time, stale and offline/error states differentiated |
| R05 | P0 | On restart without network, load last good cache; no-cache state explains unable to load and retry; accept valid empty list |
| R06 | P0 | Status/time changes, hold, scrub, missing content and timer reaching zero do not imply outcome; preserve selected mission context and show what changed if known |
| R07 | P0 | Immersive fullscreen landscape while open; keep-screen-awake option defaults on for desk use; accessible exit/settings and recoverable launch after restart |
| R08 | P0 | Day/night manual dimming or simple brightness preset (app-window only); restore previous brightness on exit; no persistent system changes |
| R09 | P0 | Bounded network/storage/image usage; no personal data collection or Google services; HTTPS only |
| R10 | P0 | Text-only launch-day focus state within 60 minutes for precise scheduled launches, return to details or dashboard; never auto-navigate away from an actively viewed detail |
| R11 | P1 | SpaceX-only toggle with clear filter indicator; optional when all-provider dashboard stable |
| R12 | P1 | Default HOME launcher or verified restart automation, only if recovery is documented |
| R13 | P1 | Automatic local night hours, persisted configuration |
| R14 | P2 | Favorites, local reminders, mission history and update timeline |
| R15 | P2 | Rocket/booster encyclopedia, reusability stats, ISS/flyover, APOD, news, maps and external livestream links |

P0 = required for preferred MVP (App V1.0); P1 = only after P0 passes, not a gift blocker; P2 = post-Christmas. R10 is a layout variant, not live telemetry. No stream autoplay, live orbit rendering, custom ROM development, companion accounts, push alerts or AI inference in the MVP.

## Expanded roadmap (v1.2 specification)
Thirty additional roadmap features (`A01–H04`, grouped across App V1.1, V1.2, and V1.3) are approved as post-MVP scope and specified in [EXPANDED_REQUIREMENTS](EXPANDED_REQUIREMENTS.md). Original `R01–R15` IDs, priorities, and V1.0 MVP independence remain unchanged; `R11`, `R14`, and `R15` are decomposed into traceable feature IDs in `EXPANDED_REQUIREMENTS.md` without renumbering `R01–R15`.

## Selection rules
For precise, estimated, hold, passed-NET, unknown and empty display behavior see [API_CONTRACTS](API_CONTRACTS.md), the canonical policy. R01–R06 remain the product requirements.

## Acceptance policy
Every P0 must have a recorded decision and passing test for preferred MVP. If deadline requires reduced MVP, user explicitly accepts a revised scope and README/STATUS records omitted requirements. Do not label fallback demo as live. Release on battery or charging safety failure is prohibited.
