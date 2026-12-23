# APOGEE v1.3.0 — Installation, Pre-Gift Hardening & Rollback Guide

## 1. Prerequisites

- Verified target device: Amazon Fire 7 (2015, `KFFOWI` / `ford`), stock Fire OS `5.3.6.4` (Android `5.1.1`, API 22).
- Validated release artifact: `release/v1.3.0/apogee-v1.3.0-signed.apk` (stored locally alongside these files; not committed to Git).
- Archived fallback artifact: `release/v1.0.0/apogee-v1.0.0-signed.apk` (preserved unmodified; SHA-256 `A1D92CC7EA244130E1CD89A08D0B7113D95676177BC6A3EC5150D674357705A4`).
- Always verify SHA-256 and `apksigner` output against `CHECKSUMS.txt` before installing:

```powershell
Get-FileHash release\v1.3.0\apogee-v1.3.0-signed.apk -Algorithm SHA256
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --verbose --print-certs release\v1.3.0\apogee-v1.3.0-signed.apk
# Expected: Verifies, v1=true, v2=true, cert SHA-256 9c59d31c514003d3da533d69f8e8b46c16c54f40ffcc6e10ed2f45adb3dc31a1
```

## 2. In-Place Upgrade from v1.0.0 or Clean Installation

Because `v1.3.0` (`versionCode 2`) is signed with the exact same RSA-2048 release certificate as `v1.0.0` (`versionCode 1`), upgrading preserves cached schedules and display preferences:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices -l
& $adb install -r release\v1.3.0\apogee-v1.3.0-signed.apk
& $adb shell am start -W -n com.apogee.dashboard/.MainActivity
```

## 3. Pre-Gift Hardening & Offline Backup Checklist

1. Confirm APOGEE `v1.3.0` launches cleanly, displays live schedule data, and persists cache across offline restart.
2. Confirm no personal Amazon/email/banking accounts or sensitive files are left on the tablet; connect to a guest/IoT Wi-Fi network if available.
3. **Verify offline release & signing backups** (outside Git and outside AI context):
   - Byte-identical `apogee-v1.3.0-signed.apk` AND archived fallback `apogee-v1.0.0-signed.apk` with their `CHECKSUMS.txt` files.
   - Private RSA-2048 release keystore (`%USERPROFILE%\.apogee-keys\apogee-release.jks`) and separate offline records of alias and passphrases.
4. Disable USB debugging before gifting: Fire OS **Settings → Device Options → Developer Options** → revoke USB authorizations and turn **Developer Options Off**.
5. Leave stock Fire Launcher intact as the recovery fallback (`B12` auto-start remains disabled).

## 4. Day-to-Day Recovery

- **Toggle system bars inside APOGEE:** Settings gear → **Exit fullscreen** / **Enter fullscreen**.
- **Exit APOGEE safely:** Settings gear → **Exit APOGEE** (or Back from Home) — closes APOGEE and immediately restores Fire OS navigation bars, brightness, and screen sleep.
- **Reopen after reboot or exit:** Unlock the tablet and tap **APOGEE** in Fire Launcher.

## 5. Rollback to v1.0.0 Christmas MVP

Android blocks downgrading `versionCode 2` → `versionCode 1` via `adb install -r`.
- **Clean rollback to archived signed `v1.0.0` (with owner consent):**
  ```powershell
  $adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
  & $adb uninstall com.apogee.dashboard
  & $adb install -r release\v1.0.0\apogee-v1.0.0-signed.apk
  & $adb shell am start -W -n com.apogee.dashboard/.MainActivity
  ```
- **In-place rollback preserving app data:** Check out annotated Git tag `v1.0.0` (`1305f2a`), bump `versionCode` to `3`, build and sign with the **same** `apogee-release.jks`, verify signature/hash, and install via `adb install -r`.
- APK rollback does not modify Fire OS or Fire Launcher.
