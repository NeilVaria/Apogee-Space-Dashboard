# Android Studio UI journeys (natural-language test specs, not executable XML)

Run only after the relevant screen exists, on the selected authorized test device. Read AGENTS, ANDROID_STUDIO and TEST_PLAN. Use fixed synthetic fixtures with visible demo marker; do not make live requests. Capture screenshot at each assertion, actual state and PASS/FAIL/BLOCKED/NOT RUN. If Journeys not installed/supported, use the same steps manually/ADB. Never change system network settings without approval; simulate offline via test transport or Neil-approved manual toggle.

## J01 first slice (B02A)
Open debug app with fresh fixture at fixed clock. Verify landscape, mission name and expected 30-minute countdown. Tap mission, verify name/detail, back to dashboard; no overlap or crash. Restart offline with fixture-backed debug cache if implemented; otherwise mark cache restart pending B04. Record real hardware or emulator identity separately.

## J02 state variants (B05/B07)
Switch to hold, passed-net, stale, uncertain and empty via debug-only fixture harness. No precise ticking in these cases; passed-net reads awaiting update; stale data marked; empty has explanatory state. Focus never auto-navigates away from detail. No inference of success.
 
## J03 appliance regression (B08)
On authorized device with build hash recorded, check launch, tap/back, long names, refresh disabled/cooldown while fixture rate-limited, dim/restore, safe exit. Check cache after offline restart, then manual restore network if authorized. Record screenshots/logcat and outcome. No claim of API correctness based solely on visual test.
