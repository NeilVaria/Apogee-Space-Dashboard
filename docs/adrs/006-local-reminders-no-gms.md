# ADR-006 — Local mission reminders on API 25 without GMS

- **Status:** Proposed (22 Dec 2026) · Owner: Neil (author: Gemini; reviewer: Codex)
- **Context:** Feature `B03` (App V1.1) provides optional local reminders for favourite missions on a GMS-free API 25 target (with stock physical `ford` currently observed at API 22 under B00). Launch times move frequently (holds, scrubs, slips), and reminders must never imply a launch actually occurred.
- **Decision (proposed):**
  1. Implement reminders strictly locally using Android `AlarmManager` + `NotificationManager` (no Firebase/GMS push, no remote server, no account).
  2. Use inexact/windowed alarms (`setWindow` or `setAndAllowWhileIdle` only if tested and permitted on target OS) for lead times (e.g., T-60m, T-15m); document API 25 Doze/standby behavior and Fire OS power-management caveats if API 22 fallback is ever used.
  3. **Reconciliation, freshness & suppression:** Whenever a cached snapshot refreshes, or on `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, or app startup, recompute all scheduled reminders.
     - **Immediate suppression/cancellation:** Always cancel/suppress alarms if precision is non-`EXACT`, status is `HOLD`/`SCRUBBED`/`CANCELLED`/terminal, NET has passed, mission dropped from upcoming feed, or device clock rollback exceeds 60s.
     - **Fresh cache (`<=30 min`, per `API_CONTRACTS`):** Schedule and fire normally.
     - **Stale cache (`>30 min` and `<=24 h`):** Keep an already-scheduled reminder armed across brief offline periods rather than silently dropping it, but include an explicit stale-data warning in notification copy (`"Last checked HH:mm — schedule may have changed"`).
     - **Very stale cache (`>24 h`):** Suppress firing and do not schedule new alarms, as schedules older than 24 hours are too unreliable to alert without fresh confirmation.
  4. **Honest copy:** Notification text states `"Scheduled launch reminder (last checked HH:mm) — check APOGEE for current status"` (with stale caveat if `>30 min`), never `"Launching now!"`.
  5. **Permissions:** Request `RECEIVE_BOOT_COMPLETED` only when `B03` is implemented and reviewed in `SECURITY.md` (not in V1.0 MVP). Do not request `SCHEDULE_EXACT_ALARM` unless targeting API 31+ with explicit review.
- **Alternatives considered & rejected:**
  - *Push notifications (FCM/GMS):* Rejected (no GMS, no backend, no accounts).
  - *Persistent foreground service polling for reminders:* Rejected (high RAM/battery cost on 1 GB device).
- **Consequences:** Reminders depend on the last cached schedule; if the tablet is offline during a scrub, the reminder copy explicitly warns when data was last checked.
- **Validation gate:** Automated unit tests for reschedule/hold/cancel/timezone/stale suppression + physical reboot & Doze test (`T24`) on verified device before V1.1 release.
