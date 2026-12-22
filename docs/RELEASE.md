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

## Incremental post-MVP release checks (App V1.1–V1.3; spec v1.2)
Spec/bootstrap version (`v1.2`) is tracked independently of app release versions (`App V1.0`, `V1.1`, `V1.2`, `V1.3`). Before shipping any post-MVP release:
- [ ] All V1.0 P0 gates (`C00–C07`) re-verified with zero regression.
- [ ] Applicable expansion gate passed (`C08` for V1.1, `C09` for V1.2, `C10` for V1.3) and required ADRs (`ADR-004..008`) formally accepted.
- [ ] Feature flags audited: disabled/unverified features hidden cleanly; no debug/demo controls in release APK.
- [ ] Updated source attributions (LL2, CelesTrak / Dr. T.S. Kelso, NASA APOD, SNAPI v4 + publishers, offline history citations) visible in Settings/footer.
- [ ] No shared private API keys embedded in APK; permissions diff audited (no GPS/location; `RECEIVE_BOOT_COMPLETED` only when `B03` ships).
- [ ] Cache/DB schema migration tested cleanly over the previous signed release APK without wiping user favourites or settings.
