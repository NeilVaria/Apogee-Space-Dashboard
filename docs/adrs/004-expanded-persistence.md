# ADR-004 — Bounded persistence, indexing, eviction & migration for V1.1–V1.3

- **Status:** Proposed (22 Dec 2026) · Owner: Neil (author: Gemini; reviewer: Codex)
- **Context:** App V1.0 uses a single versioned atomic JSON file (`<=1 MiB`) for upcoming launches plus `SharedPreferences` for settings (ADR-002). App V1.1–V1.3 introduce favourites/reminders (`B03`, `A10`), postponement history (`B04`), searchable launch history (`B16`), booster fleet & flight history (`C04`, `D03`, `D04`), rocket catalogue (`C03`, `E01`), and news/ephemeris caches (`F02`, `H01`). Unbounded storage or heavy ORM dependencies risk exhausting 1 GB RAM and limited internal flash on `ford`.
- **Decision (proposed):**
  1. Keep V1.0's atomic JSON snapshot untouched for the core upcoming feed so V1.0 remains independent.
  2. For V1.1+, evaluate framework `android.database.sqlite.SQLiteOpenHelper` (zero extra library dependency, API 25 native, indexed local search on mission/rocket/provider/booster, transactional writes) against partitioned bounded atomic JSON files before starting `B14A`/`B15A`.
  3. Enforce hard retention caps and deterministic eviction: e.g., max 200 cached historical launches, max 20 postponement records per launch (max 500 total), max 100 rocket configs, max 100 Falcon 9 boosters, max 50 news items, total structured DB/cache `<=15 MiB`.
  4. Every cached entity stores `fetchedAtUtc`, `sourceUpdatedUtc` (when provided), `sourceName`, and `schemaVersion`. Schema migrations must be forward-tested on upgrade and fail safely (rebuild cache while preserving user favourites/settings if corrupt).
- **Alternatives considered & rejected:**
  - *Room / Realm / ObjectBox:* Rejected as default because of annotation/runtime overhead and APK footprint without proven benefit over framework `SQLiteOpenHelper` on API 25; revisit only if measured.
  - *Single monolithic JSON for all features:* Rejected for V1.1+ history/search because full-file rewrites and in-memory scans degrade latency and memory on 1 GB RAM.
- **Consequences:** Slight boilerplate for explicit SQL/JSON serialization and migration tests; zero third-party DB runtime risk and predictable memory/storage caps.
- **Validation gate:** Measure APK delta, PSS overhead, query latency (`<=50 ms`), and upgrade/corruption recovery tests on API 25 emulator and verified physical device before accepting.
