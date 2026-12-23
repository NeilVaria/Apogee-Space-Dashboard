# APOGEE v1.0.0 — Installation, Pre-Gift Hardening & Rollback Guide

## 1. Prerequisites

- Verified target device: Amazon Fire 7 (2015, `KFFOWI` / `ford`), stock Fire OS `5.3.6.4` (Android `5.1.1`, API 22).
- Validated release artifact: `release/v1.0.0/apogee-v1.0.0-signed.apk` (stored locally alongside these files; not committed to Git).
- Always verify SHA-256 and `apksigner` output against `CHECKSUMS.txt` before installing:

```powershell
Get-FileHash release\v1.0.0\apogee-v1.0.0-signed.apk -Algorithm SHA256
# Expected: A1D92CC7EA244130E1CD89A08D0B7113D95676177BC6A3EC5150D674357705A4

& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --verbose --print-certs release\v1.0.0\apogee-v1.0.0-signed.apk
# Expected: Verifies, v1=true, v2=true, cert SHA-256 9c59d31c514003d3da533d69f8e8b46c16c54f40ffcc6e10ed2f45adb3dc31a1
```

## 2. Clean Installation or Signed Update

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
# Verify exactly one authorized device is attached
& $adb devices -l

# For a fresh install or in-place upgrade signed with the SAME release key:
& $adb install -r release\v1.0.0\apogee-v1.0.0-signed.apk

# Launch APOGEE
& $adb shell am start -W -n com.apogee.dashboard/.MainActivity
```

> **Note on signing identity:** Only replace an existing debug-signed build (`CN=Android Debug`) with a release-signed APK after explicit owner consent (`adb uninstall com.apogee.dashboard` first). All future production updates (`v1.0.1`, `v1.1.0`, etc.) **must** be signed with the exact same private release keystore (`%USERPROFILE%\.apogee-keys\apogee-release.jks`) and an incremented `versionCode` so cached data and display preferences migrate cleanly via `adb install -r`.

## 3. Pre-Gift Hardening & Offline Backup Checklist (Before Handing Over the Tablet)

1. Confirm APOGEE launches cleanly, shows live UK schedule data, and persists cache across offline restart.
2. Confirm no personal Amazon/email/banking accounts or sensitive files are left on the tablet (Fire OS `5.3.6.4` has security patch level `2018-03-01`; connect to a guest/IoT Wi-Fi network if available).
3. **Verify offline release & signing backups** (outside Git and outside AI context, ideally across two independent offline storage locations):
   - Copy of the byte-identical signed APK (`apogee-v1.0.0-signed.apk`) verified against `CHECKSUMS.txt` (`SHA-256 A1D92CC7...`).
   - Copy of the private RSA-2048 release keystore (`apogee-release.jks`).
   - Separate secure offline record of the key alias, keystore passphrase, and key passphrase (never committed to Git, never stored in `release/` or `evidence/`, and never pasted into AI chat).
   - Confirm the backup copy of `apogee-v1.0.0-signed.apk` passes `Get-FileHash` and `apksigner verify` before gifting.
4. Disable USB debugging before gifting:
   - Open Fire OS **Settings → Device Options → Developer Options** → revoke USB debugging authorizations and turn **Enable ADB** / **Developer Options** **Off**.
5. Place the tablet on a stable desk stand with the inspected cable and charger; leave stock Fire Launcher intact as the recovery fallback.

## 4. Day-to-Day Recovery

- **Show or hide system bars without leaving APOGEE:** Tap the Settings gear (top-right) → **Exit fullscreen** (or **Enter fullscreen** to hide them again). This only toggles immersive bars while APOGEE remains open.
- **Exit APOGEE completely:** Tap the Settings gear (top-right) → **Exit APOGEE** (or press Back from the main dashboard). APOGEE closes, returns to Fire Launcher, and immediately restores normal system navigation bars, brightness, and screen sleep.
- **Reopen after reboot or exit:** Unlock the tablet and tap **APOGEE** in Fire Launcher.
- **Stuck UI or network issue:** Swipe from edge to reveal Fire OS navigation bar → tap Home → reopen APOGEE, or open Fire OS **Settings → Apps & Games → Manage All Applications → APOGEE → Force Stop** and relaunch. Do not clear app data unless intentionally wiping the offline cache and preferences.

## 5. Maintainer Release Tagging & Rollback Strategy

- **Release tag reconciliation:** This release package was built from `origin/main` baseline `3ef4115` plus the `v1.0.0` release metadata and documentation commit and tagged `v1.0.0` (`git tag -a v1.0.0`). Do **not** rebuild or re-sign `apogee-v1.0.0-signed.apk` after tagging.
- **Mandatory offline archive (why key backups are critical):**
  1. `apogee-v1.0.0-signed.apk` and `CHECKSUMS.txt`.
  2. The private release keystore (`apogee-release.jks`), key alias, and passphrases stored offline and separately from the repository.
  3. The Git release tag (`v1.0.0`, once approved and pushed).
  - **Consequence of losing the signing key:** Android enforces signing-certificate continuity per package ID (`com.apogee.dashboard`). If `apogee-release.jks` or its passphrases are lost, future updates cannot be installed in place via `adb install -r` — updating would require a destructive `adb uninstall` (wiping cached schedules and display preferences) or a new package ID.
- **Rolling back a faulty future release (`v1.x`):**
  - Android blocks downgrading to a lower `versionCode` via `adb install -r`.
  - **Preferred rollback:** Check out the known-good `v1.0.0` source tag, increment `versionCode` above the faulty release, build and sign with the **same** release keystore, verify signature/hash, and install in-place with `adb install -r` (preserving cache and settings).
  - **Emergency clean reinstall (only with owner consent):** Uninstall via `adb uninstall com.apogee.dashboard`, reinstall archived `apogee-v1.0.0-signed.apk`, and relaunch on Wi-Fi to repopulate the cache.
  - APK rollback does not alter Fire OS; no ROM or Fire Launcher modifications were made.
