# Release and gift checklist

## Before release
- [ ] Scope and exceptions agreed (ACCEPTANCE).
- [ ] Actual device and firmware recorded; physical condition safe; Wi-Fi/clock correct.
- [ ] Release build from clean commit; no debug-only demo controls or misleading fixture data.
- [ ] Signed APK with securely managed key; verify package, versionCode/Name and cert; SHA256 file hash. Store key and passphrase independently offline, never send to AI. Document build commands after B02 (toolchain-specific).
- [ ] Install/update on verified device with compatible signature; no uninstall/data clear by default. Fresh install and cache migration tested in separate test environment if possible.
- [ ] Dashboard and detail render, live secure fetch verified, stale/empty/offline recover, manual exit and brightness restore.
- [ ] 2h soak and physical performance evidence, reboot and Wi-Fi reconnection; overnight test when time permits.
- [ ] Disable debug access for recipient, no personal accounts on old OS, private/guest Wi-Fi if available.
- [ ] Recipient quick card and maintainer rollback plan; tag release after approval.

## Gift quick card (draft, tailor to final features)
"APOGEE — your space launch display. Tap any mission for details; Back returns to schedule. Times are UK local by default; launch times can move. Check the status and last-updated label. If Wi-Fi is unavailable, the display shows the last known schedule. Settings has refresh and screen brightness/exit options. To reopen after reboot, tap APOGEE from the launcher unless automatic launch was tested and enabled."
Do not print promises about boot automation, background alerts or live tracking absent tests.

## Rollback
Keep signed previous release with identical signing identity, source tag, and cache migration compatibility. Android downgrade may be blocked; prefer a corrective higher versionCode built from known good source. Do not uninstall or wipe to force downgrade without consent and recovery plan. APK rollback does not restore ROM. Document original ROM separately if any authorized change. For crashes use normal launcher/settings recovery; if dedicated mode configured, document tested escape before enabling.

## Maintenance
Periodic API version/limit/terms check; monitor app cache age, old OS risks and charging condition. Update only when needed, test prior to release. User may retire unsupported device; no forced auto updates. Report known limitations honestly.
