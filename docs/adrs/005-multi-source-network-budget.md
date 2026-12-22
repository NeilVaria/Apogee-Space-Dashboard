# ADR-005 — Central multi-source request budget, scheduler & feature flags

- **Status:** Proposed (22 Dec 2026) · Owner: Neil (author: Gemini; reviewer: Codex)
- **Context:** V1.0 polls one LL2 endpoint under a 12 req/hr rolling budget (LL2 anonymous tier = 15 req/hr). V1.1–V1.3 add LL2 expanded endpoints (previous launches, detailed launch/updates/payloads, launchers, launcher configurations, Starship) plus three additional hosts: CelesTrak GP (strict unannounced IP throttling), NASA APOD (`DEMO_KEY` 30/hr, 50/day), and SNAPI v4 (community good-citizenship caching). Independent per-feature polling would exhaust LL2's 15 req/hr cap, trigger IP bans on CelesTrak, and drain battery/RAM.
- **Decision (proposed):**
  1. Route **all** network calls through one central `NetworkBudgetScheduler` with per-host token buckets persisted across restarts (using monotonic + wall-clock rollback guard).
  2. **Shared LL2 budget:** All LL2 endpoints combined share the existing **<=12 attempts / trailing 60 minutes** cap. Upcoming launches (`R04`) always have priority; secondary LL2 catalogues (history, rockets, boosters, Starship) fetch **on demand** only when their screen is opened, their cache is stale, and spare budget remains (e.g., reserve at least 4 slots/hr for upcoming launches).
  3. **Non-LL2 host caps:** CelesTrak ISS GP `<=1 fetch / 6 hours` (jittered off top/bottom of hour); NASA APOD `<=1 fetch / 24 hours` (cached by date); SNAPI v4 `<=1 fetch / 60 minutes` on-demand when News opened.
  4. **No background polling per feature:** Foreground on-demand refresh only; single in-flight request per host; strict HTTPS TLS validation (fail closed, no trust-all, no HTTP fallback); no live network calls in CI.
  5. **Feature flags:** Each release group (`V1.1`, `V1.2`, `V1.3`) and external host can be toggled off cleanly if an API changes terms, fails API 25 TLS, or exceeds hardware budget.
- **Alternatives considered & rejected:**
  - *Per-feature WorkManager periodic background sync:* Rejected due to quota exhaustion, wake locks, and unnecessary background RAM/battery load on an old desk tablet.
  - *Embedding a shared private paid/personal API key in the APK:* Rejected for security/terms reasons (no secrets in repo or distributed APK).
- **Consequences:** Secondary tabs may display cached data with an honest age label when LL2 quota is tight; users never hit surprise 429 storms.
- **Validation gate:** Unit/integration tests for shared quota starvation protection, 429 `Retry-After` persistence across restarts, and real TLS verification on target OS for each new host before enabling its feature flag.
