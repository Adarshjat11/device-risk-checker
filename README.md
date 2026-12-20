# Device Risk Checker

A lightweight, two-module Android SDK (`:riskchecker`) and sample host application (`:samplehost`) written in Java. The library audits device security posture on a background thread, computes a weighted risk score, serializes results to JSON, and queries installed applications by friendly or raw Android permissions—without requiring `QUERY_ALL_PACKAGES`.

| Property | Value |
| :--- | :--- |
| **Language** | Java |
| **Modules** | `:riskchecker` (Android Library / AAR), `:samplehost` (Sample App / APK) |
| **SDK Versions** | `minSdk 26` · `compileSdk 36` · `targetSdk 36` |
| **External Runtime Dependencies** | None (built on Android SDK & `org.json`) |
| **Testing** | JUnit 4 (`:riskchecker:testDebugUnitTest`) |

---

## Demo Video

**Live On-Device Demo (Android 15):**  
[Watch Demo Video on Google Drive](https://drive.google.com/file/d/1mGo_Om-QPFsOx-1WY_01UBr4qJYuAq5h/view?usp=sharing)

---

## Key Features

### 1. Device Security Scan (`RiskChecker.scan()`)
* Runs asynchronously on a dedicated background `ExecutorService` and delivers the `RiskReport` on the main thread via `Handler(Looper.getMainLooper())`.
* Implements **5 core security checks** plus **2 bonus `LOW`-severity checks**, each isolated in its own `try / catch (Throwable t)` block so a single failure logs `CHECK_FAILED` without crashing the scan:
  * `DEVELOPER_OPTIONS_ON` (`MEDIUM`) — Developer options enabled.
  * `USB_DEBUGGING_ON` (`MEDIUM`) — USB debugging (ADB) enabled.
  * `NO_SCREEN_LOCK` (`MEDIUM`) — No PIN, pattern, or password configured.
  * `ACCESSIBILITY_APPS` (`HIGH`) — Non-system apps with an active Accessibility Service.
  * `OVERLAY_APPS` (`MEDIUM`) — Non-system apps requesting `SYSTEM_ALERT_WINDOW`.
  * `ROOT_DETECTED` (`LOW`, bonus) — Checks for common `su` binary paths and `test-keys` build tags.
  * `EMULATOR_DETECTED` (`LOW`, bonus) — Checks emulator build fingerprint, model, and hardware heuristics.
* **Risk Score Formula:** `max(0, 100 - (30 × HIGH) - (15 × MEDIUM) - (5 × LOW))`
* **JSON Export:** `RiskReport.toJson()` serializes the score, timestamp, and findings using `org.json.JSONObject`.

### 2. Permission Lookup (`RiskChecker.getAppsByPermissions()`)
* Supports case- and whitespace-insensitive friendly names (`Camera`, `Microphone`, `Location`, `Contacts`, `SMS`, `Phone`, `Draw over other apps`) and raw `android.permission.*` strings.
* Gracefully returns unrecognised inputs in `unknownLabels` without throwing errors.
* Provides `openAppSettings()` to jump straight to an app's system App Info page.

### 3. Production & Testing Extras
* **ProGuard / R8 Consumer Rules:** `riskchecker/consumer-rules.pro` preserves the public SDK API when minification is enabled.
* **Unit Tests:** `RiskCheckerUnitTest.java` validates the scoring formula and `0`-floor clamping.
* **Android 15 Edge-to-Edge Ready:** Sample host UI applies `android:fitsSystemWindows="true"` for proper status bar inset handling.

---

## Project Structure

```text
device-risk-checker/
├── settings.gradle.kts                 # Registers :riskchecker and :samplehost modules
├── build.gradle.kts                    # Top-level Gradle plugin configuration
├── gradle.properties                   # Gradle JVM and AndroidX settings
├── .gitignore                          # Excludes build/, .gradle/, .idea/, local.properties, binaries
├── README.md                           # Project documentation and demo link
├── riskchecker/                        # Android Library Module (AAR)
│   ├── build.gradle                    # Library config, consumer-rules.pro, JUnit 4
│   ├── consumer-rules.pro              # ProGuard/R8 keep rules for public SDK API
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml     # <queries> for MAIN/LAUNCHER (no QUERY_ALL_PACKAGES)
│       │   └── java/com/bugsmirror/riskchecker/
│       │       ├── RiskChecker.java        # Core API: scan(), getAppsByPermissions(), openAppSettings(), calculateScore()
│       │       ├── ScanCallback.java       # Main-thread callback delivering RiskReport
│       │       ├── RiskReport.java         # Score, scannedAt timestamp, findings list, toJson()
│       │       ├── Finding.java            # Individual finding model (id, severity, title, details)
│       │       ├── PermissionResult.java   # Matched apps + unrecognised unknownLabels
│       │       └── AppInfo.java            # Matched app details (name, package, icon, labels, system flag)
│       └── test/java/com/bugsmirror/riskchecker/
│           └── RiskCheckerUnitTest.java    # JUnit 4 tests for scoring formula and 0-floor clamping
└── samplehost/                         # Sample Host App Module (APK)
    ├── build.gradle                    # Depends on project(':riskchecker')
    └── src/main/
        ├── AndroidManifest.xml         # Declares MainActivity only (inherits library <queries>)
        ├── java/com/bugsmirror/samplehost/
        │   ├── MainActivity.java       # Scan trigger, color-coded findings, async permission search, App Info launch
        │   └── AppAdapter.java         # RecyclerView adapter displaying icon, name, package, matched labels, System tag
        └── res/layout/
            ├── activity_main.xml       # Edge-to-edge safe layout (fitsSystemWindows="true")
            └── item_app.xml            # List item layout for matched applications
```

---

## How to Run

### 1. Build Library AAR & Sample App APK
```bash
# Windows (PowerShell / Command Prompt)
.\gradlew.bat assembleDebug

# macOS / Linux
./gradlew assembleDebug
```
* **Library AAR:** `riskchecker/build/outputs/aar/riskchecker-debug.aar`
* **Sample APK:** `samplehost/build/outputs/apk/debug/samplehost-debug.apk`

### 2. Run Unit Tests
```bash
# Windows
.\gradlew.bat :riskchecker:testDebugUnitTest

# macOS / Linux
./gradlew :riskchecker:testDebugUnitTest
```

### 3. Install & Launch on a Connected Device
```bash
.\gradlew.bat :samplehost:installDebug
adb shell am start -n com.bugsmirror.samplehost/.MainActivity
```

---

## Technical Notes & Known Limitations

* **Android 11+ Package Visibility:** Because `:riskchecker` intentionally avoids `QUERY_ALL_PACKAGES` and declares a `<queries>` intent filter for `ACTION_MAIN` + `CATEGORY_LAUNCHER` in `riskchecker/src/main/AndroidManifest.xml`, Android 11+ hides installed packages without a launcher activity (such as background-only services, plugins, keyboards, live wallpapers, and non-launcher system components).
* **Overlay Permission Check (`OVERLAY_APPS`):** Checks whether a non-system app *declares* `android.permission.SYSTEM_ALERT_WINDOW` in its manifest rather than whether the user has actively granted it in system settings, which can flag legitimate everyday apps.
* **Accessibility Check (`ACCESSIBILITY_APPS`):** Flags any non-system app with an active Accessibility Service, which can include legitimate password managers, screen readers, or automation tools.
