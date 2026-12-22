# APOGEE Android application module (`:app`)

Native Java + XML Views Android application targeting stock Fire OS 5.3.6.4 (`minSdk 22`, `compileSdk 37`, `targetSdk 37`, zero GMS, zero Compose, zero WebView).

## Source layout
- `src/main/`: Production application (`ApogeeApplication`, `MainActivity`, pure-Java `core/domain`, `core/navigation`, `core/flags`, `core/platform`, `core/diagnostics` no-op seam, `feature/dashboard`, `feature/detail`, `feature/settings`, XML theme tokens & layouts).
- `src/debug/`: Debug-only synthetic fixtures (`SyntheticFixtureCatalog`, `SyntheticFixtureDataSource`), scenario switcher, and opt-in strict-TLS LL2 connectivity probe (`Ll2TlsProbe`). Isolated from release builds.
- `src/test/`: Deterministic pure-JVM unit tests (including parity checks against `../test-fixtures/*.json`).

## Build & verification commands (Windows PowerShell)
```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```
