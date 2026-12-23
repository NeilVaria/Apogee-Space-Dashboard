# Device verification and deployment guide

Use Windows Android Studio, Gradle wrapper, SDK platform-tools and Python. Use one ADB server and verify the device and authorization.

## G0: non-destructive inventory
Physically inspect tablet, charger, connector and battery condition. If swelling, heat, damage or unstable charging, stop using it. Enable USB debugging manually only on private device if desired. Connect cable with data support, authorize debugging prompt. On host:
```powershell
adb devices -l
# replace this placeholder with verified device ID; never publish actual serial
$SERIAL = "<verified_serial>"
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
Record sanitized values in STATUS and keep evidence local. Confirm the exact device and firmware before any operation.

## G1: stock Fire OS

Retain Fire OS 5.3.6.4 on ford. Package and settings changes require separate approval and rollback. Keep Fire Launcher available. Use a normal app launch with app-controlled landscape, fullscreen and display wake behavior. Reboot may require unlocking and reopening manually.

## G2: install/test when app exists
```powershell
adb -s "$SERIAL" install -r path/to/verified-debug.apk
adb -s "$SERIAL" shell am start -W -n com.apogee.dashboard/.MainActivity
adb -s "$SERIAL" exec-out screencap -p > evidence/dashboard.png # PowerShell 7.4+ preserves native binary output
adb -s "$SERIAL" logcat -d -t 500 > evidence/logcat-local.txt
```
Only install after user approval, with exact APK and package verification; -r preserves app data only for compatible signature/package. Never automatically uninstall on signature mismatch. Use scrcpy on PC if supported for visual testing; turn off mirroring for performance runs. Logcat may contain personal data; sanitize before sharing. Normal debug builds only during development; release signed separately. Revoke USB debugging authorizations or disable debugging before gifting, verify recovery instructions still practical. No network ADB.

## Recovery and fallback
Provide written instructions for launching app, exiting fullscreen, resetting only app settings if authorized, and reinstalling known signed release. Keep signed previous compatible APK and backup strategy before upgrade. If device unsupported or unreliable, gift on A11 or defer rather than brick tablet. Never use unattended screen-on charging on physically suspect hardware.
