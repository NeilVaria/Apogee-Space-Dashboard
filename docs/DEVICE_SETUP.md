# Device verification and deployment guide

Windows PC + WSL proposed. Use Windows Android platform-tools directly or pass USB device to WSL2 using verified usbipd-win documentation and permissions. Choose one ADB server at a time; confirm correct device and authorization. This is not a flashing guide.

## G0: non-destructive inventory
Physically inspect tablet, charger, connector and battery condition. If swelling, heat, damage or unstable charging, stop using it. Enable USB debugging manually only on private device if desired. Connect cable with data support, authorize debugging prompt. On host:
```bash
adb devices -l
# replace this placeholder with verified device ID; never publish actual serial
SERIAL="<verified_serial>"
adb -s "$SERIAL" shell getprop ro.product.model
adb -s "$SERIAL" shell getprop ro.product.device
adb -s "$SERIAL" shell getprop ro.product.name
adb -s "$SERIAL" shell getprop ro.build.fingerprint
adb -s "$SERIAL" shell getprop ro.build.version.release
adb -s "$SERIAL" shell getprop ro.build.version.sdk
adb -s "$SERIAL" shell wm size
adb -s "$SERIAL" shell wm density
adb -s "$SERIAL" shell cat /proc/meminfo
adb -s "$SERIAL" shell df /data
adb -s "$SERIAL" shell dumpsys battery
```
Record sanitized values in STATUS; keep raw evidence locally. Verify actual build and supported ROM candidate against trustworthy device-specific documentation. WSL path details depend on host/drivers. No bootloader status inferred solely from these properties. No user data collection.

## G1: decide OS separately
- Keep stock if viable for a prototype; do not delete system packages or flash by default. Proposed LineageOS 14.1 is unverified, obsolete and unofficial for this target until evidence confirms provenance, hardware support and exact procedure. Establish backup, rollback and recovery availability, exact variant, ROM hash/source, known bugs, and explicit authorization before actions.
- If firmware remains older than API25, use API25 emulator/A11 fallback while documenting whether lower SDK is viable. No arbitrary minSdk reduction. Never patch TLS trust to make network work.
- Avoid device-owner provisioning before reliable recovery. Full-screen app first; optional manually chosen HOME role only with tested exit and recovery. Reboot may still require unlock/manual open; document actual behavior.

## G2: install/test when app exists
```bash
adb -s "$SERIAL" install -r path/to/verified-debug.apk
adb -s "$SERIAL" shell am start -W -n com.apogee.dashboard/.MainActivity
adb -s "$SERIAL" exec-out screencap -p > evidence/dashboard.png
adb -s "$SERIAL" logcat -d -t 500 > evidence/logcat-local.txt
```
Only install after user approval, with exact APK and package verification; -r preserves app data only for compatible signature/package. Never automatically uninstall on signature mismatch. Use scrcpy on PC if supported for visual testing; turn off mirroring for performance runs. Logcat may contain personal data; sanitize before sharing. Normal debug builds only during development; release signed separately. Revoke USB debugging authorizations or disable debugging before gifting, verify recovery instructions still practical. No network ADB.

## Recovery and fallback
Provide written instructions for launching app, exiting fullscreen, resetting only app settings if authorized, and reinstalling known signed release. Keep signed previous compatible APK and backup strategy before upgrade. If device unsupported or unreliable, gift on A11 or defer rather than brick tablet. Never use unattended screen-on charging on physically suspect hardware.
