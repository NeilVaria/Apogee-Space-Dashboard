# API and internal data contract

External source: [Launch Library 2 docs](https://ll.thespacedevs.com/docs), v2.3.0 supported as checked 22 Dec 2026. [Provider overview](https://thespacedevs.com/llapi). Anonymous 15 requests/hour documented. Development host lldev.thespacedevs.com documented as stale and limited, without rate limiting; fixtures are preferred for tests. Read current terms and attribution before shipping. Do not assume real-time telemetry, exact quotas across clients, or that the development API mirrors production perfectly.

## Proposed bounded request
GET https://ll.thespacedevs.com/2.3.0/launches/upcoming/?limit=20&ordering=net&mode=normal
Accept: application/json. HTTPS verified normally, no authentication for P0. Use one page, no automatic pagination, no concurrent detail requests, no images. Display "Next 20 returned launches" if listing exhausts page; not all global launches. Validate shape and exact supported parameters using the documented API and a development request before implementation. For a past NET record no longer returned, don't invent state. API detail route, history, videos, additional sources are P2; select after current docs review.

## Adapter mapping (candidate, verify against v2.3.0 schema/actual response during B03)
| External JSON candidate | Internal | Rules |
|---|---|---|
| results[] | launches | required array; valid empty accepted |
| id | id | required nonempty stable string; duplicates dedup deterministic |
| name | name | required nonblank, cap display; invalid record skipped |
| net | netUtc | nullable parse ISO8601 offset -> UTC epoch millis |
| net_precision (object) | precision | map explicit IDs/labels against documented enum; unknown -> UNKNOWN, not EXACT |
| window_start / window_end | window start/end | nullable; reject inverted pair |
| status.id / status.name / status.abbrev | canonical status + source status | verified mapping only; unknown preserved |
| launch_service_provider.name | provider | optional fallback "Provider unavailable" |
| rocket.configuration.name (or full_name) | rocket | optional |
| mission.name / description / orbit.name | missionName, description, orbit | all optional; no HTML rendering |
| pad.name / pad.location.name | site, location | optional |
| last_updated | sourceUpdatedUtc | optional; never substitute fetch time |

Schema names are not claimed tested live. Freeze a redacted representative response/fingerprint in fixtures only after inspecting. Verify precision/status enumerations in API schema and lookup endpoints (dev environment). Do not guess mapping from display labels. Strings cap name 200 chars, short labels 160, description 4000; treat HTML as inert plain text with sane formatting; trim. Unknown fields ignored. Missing required records skipped; if nonempty input all invalid, treat as schema error, preserve cache; partial valid records show partial data indicator. Limit 20 normalized items, cap decompressed response to 2 MiB. No arbitrary next URLs.

## Normalized snapshot schema v1
Structure is defined by [snapshot.schema.json](../contracts/snapshot.schema.json) (JSON Schema Draft 2020-12). Optional properties may be absent or null per schema. IDs unique, id/name nonblank, window bounds ordered, normalized cache <=1 MiB. Unknown upstream fields ignored during adaptation; normalized unknown fields rejected by host gate. Unknown upstream enums normalize to UNKNOWN, not guessed. Schema is internal, not a claimed LL2 response schema. For MVP stored snapshots never contain third-party API secrets, raw unbounded JSON, images or personal info. Synthetic fixtures explicitly marked; cannot ship as live. Snapshot age = max(0, now - fetchedAtUtc) unless clock discrepancy; rollback >60s shows check device clock and disables precise countdown.

## Time and status policy
NET = not earlier than, a planned time, not guaranteed. Only verified EXACT + SCHEDULED/TENTATIVE + future NET + fresh data + plausible clock allows countdown; tentative label visible. Estimated/day/month/year show qualified date (never time if date-only; preserve provider precision conventions, do not shift a date-only bucket across timezones). Unknown -> "Time TBC". Hold/scrubbed/cancelled/completed/in flight suppress countdown. If NET passed and status active, show "Awaiting status update"; never synthesize T+ or success. Selection (canonical; proposed clarification v1.1): sort by NET ascending (null last), stable ID tie-break. Terminal/cancelled/scrubbed records cannot be featured; prefer earliest exact future active (scheduled/tentative), then earliest approximate/unknown, then remaining nonterminal record (hold/passed-NET/in-flight/unknown status) as explicitly non-ticking fallback. No candidate -> empty. Keep uncertain/hold visible in the list; status outcome never inferred. Ceiling seconds for positive remaining milliseconds. Launch focus eligible only with fresh plausible clock, precise active future NET <=60 minutes (dashboard only, respect manual suppression/detail state). If cache stale, show age regardless of other status. Host reference display labels choose clock warning, hold, stale, countdown, passed NET, in-flight, unknown time, approximate date, then unconfirmed; empty remains empty with global age/clock indicators. These labels are test categories, not mandatory UI copy; tentative state remains visibly tentative. While detail open, retain last-known selection and clearly label if missing on refresh. Ignore malformed timestamps locally, do not fabricate date. Local timezone Europe/London via zone rules (not fixed UTC); detail UTC reference for exact instants. If clock mismatch or stale data, show cached planned time but no precise ticking.

## Refresh and error policy
- Foreground startup: fetch if last attempt/last success old enough, cached snapshot first. Nominal every 15 min; launch focus <=60 min every 5 min only if scheduled precise and fresh. No background fetch, no wake lock. Manual refresh shares same limiter.
- Persist rolling attempt timestamps including failures, cap **12 attempts per trailing 60 minutes** across restarts, including manual; minimum 5 min between attempts across all paths; no automatic redirect/retry loops. Deduct slot before attempt; limit per app installation (server may aggregate clients/IP). Timer uses monotonic scheduling in same session; on restart with clock rollback conservatively defer rather than reset budget. Don't count UI ticks as requests.
- Connect 8s/read 12s with total deadline 25s; bound input even if chunked/compressed; single in-flight request. TLS errors fail closed, no HTTP fallback. On resume honor next eligible time.
- 2xx with valid payload: replace cache atomically; success time set only then. Empty array is successful. 304 only if conditional requests later verified: no-op with separate checked time, not currently sent. 429: honor Retry-After seconds/date if valid, otherwise minimum 60 min; persist deadline, no override. 5xx/timeout/transient: backoff 15,30,60 min capped at 60; jitter 0–60s; reset on success. 401/403/404/schema/TLS error: stop fast retry, manual after 60 min or next normal 60 min check; explicit error; no insecure bypass.
- Fresh <=30 min, stale >30 min, very stale >24h ("Last known schedule — may have changed"). Independent from connectivity: offline may be fresh, network may be stale. Age shown even while fetch in progress. No-cache error distinct from valid empty. Data source credited in settings/footer.
- Check operational terms, data licenses, attribution, image rights before distribution; no production API calls for CI.

## Host validation and future integration
Run the fixture gate in scripts/README.md. It validates six synthetic normalized snapshots and compares pure reference expectations, including negative tests. B03 verifies actual LL2 wire shape/status mappings, then adds separate Java tests reading these fixtures. Changing schema or selection/cache semantics requires ADR approval; never change fixture expectations merely to hide an app regression.

## Expanded v1.2 roadmap contracts
For App V1.1–V1.3 candidate APIs (expanded LL2 v2.3.0 endpoints, CelesTrak GP, NASA APOD, Spaceflight News API v4, and offline history), central multi-source budget sharing (ADR-005), and feature-level data semantics, see [FEATURE_CONTRACTS](FEATURE_CONTRACTS.md) and [expanded-features.schema.json](../contracts/expanded-features.schema.json). V1.0's `snapshot.schema.json` and 6 core fixtures remain backward-compatible and authoritative for MVP.
