# Architecture proposal

Single application, one process, one landscape Activity and plain screen controllers backed by a repository. Use Java with XML Android framework Views initially: fewer runtime dependencies, direct compatibility, easier profiling. Kotlin is an acceptable approved alternative if measured. Do not use a custom renderer unless evidence justifies it.

## Toolchain
- minSdk 25 (proposed), compileSdk/targetSdk and pinned Gradle/AGP/JDK selected in B02 using official compatibility matrix; targetSdk should be a deliberately supported modern level, not lowered to evade security. Test new target behavior on actual OS.
- No Google Play services or Play Store dependency. Sideload a signed APK. Test API25 emulator plus actual forked OS. Avoid native code; verify package ABI if any library introduces binaries.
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
