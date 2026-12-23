# Architecture proposal

Single application, one process, one landscape Activity and plain screen controllers backed by a repository. Use Java with XML Android framework Views initially: fewer runtime dependencies, direct compatibility, easier profiling. Kotlin is an acceptable approved alternative if measured. Do not use a custom renderer unless evidence justifies it.

## Toolchain
- minSdk 22 on stock Fire OS 5.3.6.4 ([ADR-009](adrs/009-stock-fire-api22.md)), compileSdk/targetSdk and pinned Gradle/AGP/JDK selected in B02 using official compatibility matrix; targetSdk should be a deliberately supported modern level, not lowered to evade security. Test new target behavior on actual OS.
- No Google Play services or Play Store dependency. Sideload a signed APK. Test on physical ford and an API 22 emulator when available. Avoid native code; verify package ABI if any library introduces binaries.
- JVM unit tests using pure Java domain layer. Avoid API26-only java.time unless a verified desugaring solution is chosen; otherwise strict UTC parsing using java.text/SimpleDateFormat with per-call formatter, explicit offsets and DST-aware display formatting. Test supported timestamp formats.
- Framework Views: LinearLayout/FrameLayout, TextView, bounded scroll/list rendering; no full-screen bitmaps, no WebView, no Compose. Use system sans/monospace plus vector shapes only if needed for icons; no multimedia in P0.

## Logical boundaries
```mermaid
flowchart TD
  U["Activity and Views"] --> C["Screen controller"]
  C --> R["Launch repository"]
  C --> T["Clock and preferences"]
  R --> A["LL2 adapter"]
  R --> S["Atomic cache"]
  A --> H["HTTPS transport"]
```

Proposed app package structure:
- ui/dashboard, ui/detail, ui/settings, ui/common
- domain: immutable Launch, Snapshot, Precision, Status, CountdownPolicy, LaunchSelector, Clock
- data: LaunchRepository, Ll2Adapter, AtomicSnapshotStore, RefreshPolicy
- platform: Android clock/settings, executor lifecycle, network state (advisory)
- Tests mirror packages. Inject fake transport, clock and store; do not make domain classes depend on Activity.

## Data flow and lifecycle
Cold start render cached snapshot asynchronously; no disk/network on main thread. If unavailable render loading/no cache. Single scheduled worker reads network when eligible; bounded payload, parse/validate/normalize off UI; persist valid snapshot atomically before publishing immutable UI state; all view updates main thread. Keep last good snapshot on failure. Generation/session IDs ignore obsolete results after navigation or Activity destruction. No major framework needed: one executor + main handler, repository sharing immutable state. Cancel UI callbacks when stopped, stop foreground refresh when not visible, discard late UI callbacks; resume may request refresh only within policy. Cancel/timeout in-flight network and prevent duplicate refresh. Recompute countdown from wall clock every tick rather than decrement integer; schedule ticks via monotonic time. Pause ticker when hidden. Recompute on time/timezone changes and resume; flag suspicious drift. Smooth no bulk rebind every second.

## Storage
Internal private files: versioned JSON normalized snapshot with fetchedAt UTC, launches, metadata. Android AtomicFile or equivalent temp+sync+rename; retain last good version if parse/write fails, cold start validates schema. No external storage. Cache cap 1 MiB normalized; bounded upcoming query and descriptions. SharedPreferences for timezone/brightness/filter. No DB initially. App update preserves cache and settings; incompatible version graceful empty state, migration only after test.

## Alternatives deferred
Room/Retrofit/DI/frameworks: useful at scale but not justified yet; native HTTPS and JSON parser with strict caps suffice for one endpoint. WorkManager/background service: unnecessary for foreground desk screen. Proper managed lock-task/kiosk requires verified device policy; no DPC in P0. Don't force HOME default or hide recovery navigation. Device OS choice decoupled from app.

## Expanded v1.2 roadmap architecture (App V1.1–V1.3; gated by proposed ADRs)
The V1.0 core dashboard remains lightweight and independent. Expansion features (`A01–H04`) attach through explicit feature boundaries and lazy loading without altering V1.0's core single-Activity Java/XML Views architecture or API 22 compatibility:
- **Feature packages & lazy controllers:** Split UI/domain/data cleanly into `feature/dashboard`, `feature/launches`, `feature/spacex`, `feature/explore`, `feature/track`, and `core/{domain,network,storage,platform,flags}`. Non-active tabs do not inflate Views, allocate bitmaps, or start timers until opened. Feature flags allow progressive enablement per release (`V1.1`, `V1.2`, `V1.3`) and safe disablement if a source breaks.
- **Shared domain identifiers:** Canonical stable string IDs (`launchId`, `launcherConfigId`, `boosterId`, `noradId`) link launches, favourites, reminders, postponement logs, boosters, and rocket specs without coupling tables to mutable display names.
- **Central request budget & scheduler (proposed ADR-005):** One singleton `NetworkBudgetScheduler` enforces per-host quotas (shared 12 req/hr rolling cap for all LL2 endpoints combined; separate conservative caps for CelesTrak, NASA APOD, SNAPI v4), single in-flight request per host, strict connect/read/total deadlines, and persisted backoff/429 deadlines. No per-feature background polling loops.
- **Persistence, search & eviction (proposed ADR-004):** V1.0 keeps atomic JSON files (`<=1 MiB`). Before V1.1 history/favourites/change-log and V1.2/V1.3 catalogues (`B14A`, `B14B`, `B15A`, `B16B`, `B17B`, `B18A`), evaluate raw `android.database.sqlite.SQLiteOpenHelper` (bounded tables + indexes + explicit `PRAGMA` / migration tests) vs. partitioned atomic JSON files — do **not** mandate Room or a heavy ORM without physical RAM/APK measurement on `ford`. Enforce deterministic LRU/count eviction caps and offline provenance (`fetchedAtUtc`, `sourceUpdatedUtc`, `sourceName`, `coverageNote`).
- **Local reminders without GMS (proposed ADR-006):** Optional mission reminders (`B03`) use Android API 22 `AlarmManager` + local `NotificationManager` + `BOOT_COMPLETED` / `TIMEZONE_CHANGED` / `TIME_SET` reconciliation. Alarms are recalculated or cancelled whenever cached launch NET moves, holds, or cancels; reminders never assert launch confirmation.
- **Orbital propagation & lightweight 2D map (proposed ADR-007):** ISS tracking (`F02`, `F03`) uses a lightweight pure-Java SGP4 implementation (e.g., Vallado port / `predict4java`; heavy Orekit rejected) propagating cached CelesTrak OMM/TLE elements on a background thread and drawing onto a lightweight static offline 2D world map `Canvas` View. No continuous high-FPS rendering; update at bounded cadence (e.g., every 2–5 s only while Track tab is visible).
- **Bounded media cache & offline QR (proposed ADR-008):** APOD (`G01`) downsamples images via `BitmapFactory.Options.inSampleSize` to viewport bounds, caps RAM and disk cache (`<=8 MiB` disk, single active bitmap), and falls back cleanly for `video` or copyright-restricted entries. Webcast QR codes (`B11`) are generated offline from verified HTTPS URLs without user identifiers.
