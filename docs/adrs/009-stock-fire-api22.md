# ADR-009 — Stock Fire OS and API 22 on Windows

Neil selected stock Fire OS, minSdk 22 and Windows-native development in B00. Codex authored the revision on 22 Dec 2026. Gemini independent review and compatibility evidence are pending.

## Decision

Support KFFOWI/ford, Fire OS 5.3.6.4 build 626549020 on ARMv7. Use Windows Android Studio, Gradle wrapper, SDK platform-tools and Python. Stock HOME and a normal signed sideload are the baseline. This amends the platform assumptions of proposed ADRs 001 and 003–008 where they refer to API 25 or a custom ROM. Prior device evidence and ADRs remain as historical records.

B02 selects and pins compileSdk, targetSdk, AGP, Gradle and build JDK using the current official compatibility matrix. Use a modern compile SDK and an appropriate modern target SDK validated against the app's behavior. API 22 is the independent install floor. Ensure the APK has a signature verifiable by Android 5.1 and inspect the final merged manifest and dependency tree. Use the official [AGP release notes](https://developer.android.com/build/releases/gradle-plugin).

Preserve Java/XML Views, the V1.0 atomic JSON cache, SQLiteOpenHelper for expanded relational features subject to ADR-004 design review, the original requirements and all 30 expansion IDs. There is no Android dependency graph in this checkout. Begin with platform APIs, confirm each proposed library's minSdk, transitive manifest and ARMv7 support if it ships native code, and run lint NewApi plus API 22 install. Evaluate QR and SGP4 as small pure Java dependencies with license, bytecode, API and reference tests before pinning. Add no GMS dependency.

## API compatibility checks

| Area | API 22 implementation | Newer API handling |
|---|---|---|
| Activity and display | Platform Activity, XML, landscape, immersive sticky flags, FLAG_KEEP_SCREEN_ON while foreground, visible exit | Guard API 30 WindowInsetsController and verify current target edge-to-edge behavior on a modern device |
| Time and countdown | Epoch millis, explicit time zones, injectable clock and locale-aware formatting | java.time on pre-26 requires reviewed core library desugaring. Test DST and locale independently |
| Reminders | AlarmManager.setWindow, legacy Notification.Builder, reboot and time-change reconciliation | Guard idle APIs at 23, channels at 26, notification permission at 33. Test Fire OS background delivery and avoid unconditional exact alarms |
| Network | HttpsURLConnection with platform hostname and certificate validation, finite timeouts, HTTPS URL checks and last-good cache | Network Security Config starts at 24. Enforce HTTPS in app logic on 22. Fail closed on old trust, provider, clock or transport failures |
| SQLite and search | SQLiteOpenHelper, transactions, indexed queries and validated migrations | Avoid modern SQL syntax such as UPSERT without verifying the device engine. Use transactional insert/update and test real upgrade paths |
| Permissions and components | Declare required permissions. Guard runtime permission requests at 23 | Explicit component export and PendingIntent behavior wherever required by modern target rules |
| Images, QR and ISS | BitmapFactory sampled decoding, Canvas drawing and bounded Java computation | Guard ImageDecoder at 28. Verify libraries and all runtime calls reach API 22 safely |

See the [AlarmManager reference](https://developer.android.com/reference/android/app/AlarmManager) and [Android API desugaring guide](https://developer.android.com/studio/write/java8-support).

## Acceptance and fallback

B02 creates the real scaffold. B02A runs one physical validation sequence with the debug APK after install approval. Capture fingerprint, APK version/digest, cold start, resume/recreation, landscape and usable bounds, immersive exit and display behavior while active and after leaving. Use a manual diagnostic against the documented LL2 HTTPS route with normal certificate and hostname checks. A validated HTTP response establishes transport, while a successful bounded response and schema checks are separate. Keep synthetic fixture UI honest. On TLS failure record exception, device clock and network availability. Continue offline and resolve service compatibility before live release.

Fire Launcher is observed as active HOME. Default launcher replacement, boot autostart and pinning are unverified. Use the normal icon and a documented manual reopen after reboot. Leave HOME provisioning to B12. Physical battery, charger, input and recovery inspection still apply. A11 or emulator can continue development if ford fails a gate. Reopen this decision before changing the deployment floor or OS. Restore package and settings state using the separately approved rollback steps.
