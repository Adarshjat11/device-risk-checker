\# Device Risk Checker



A lightweight, two-module Android SDK (`:riskchecker`) and sample host application (`:samplehost`) written in Java. The library audits device security posture on a background thread, calculates a weighted risk score, serializes results to JSON, and queries installed applications by friendly or raw Android permissions—without requiring `QUERY\_ALL\_PACKAGES`.



| Property | Value |

| :--- | :--- |

| \*\*Language\*\* | Java |

| \*\*Modules\*\* | `:riskchecker` (Android Library / AAR), `:samplehost` (Sample App / APK) |

| \*\*SDK Versions\*\* | `minSdk 26` · `compileSdk 36` · `targetSdk 36` |

| \*\*External Runtime Dependencies\*\* | None (built on Android SDK \& `org.json`) |



\---



\## Video



\*\*Live On-Device Demo (Android 15):\*\*

\[Watch Demo Video on Google Drive](https://drive.google.com/file/d/1mGo\_Om-QPFsOx-1WY\_01UBr4qJYuAq5h/view?usp=sharing)



\---



\## How to run



\### 1. Build Library AAR \& Sample App APK

```bash

\# Windows (PowerShell / Command Prompt)

gradlew.bat assembleDebug



\# macOS / Linux

./gradlew assembleDebug

```

\* \*\*Library AAR:\*\* `riskchecker/build/outputs/aar/riskchecker-debug.aar`

\* \*\*Sample APK:\*\* `samplehost/build/outputs/apk/debug/samplehost-debug.apk`



\### 2. Run Unit Tests

```bash

\# Windows

gradlew.bat :riskchecker:testDebugUnitTest



\# macOS / Linux

./gradlew :riskchecker:testDebugUnitTest

```



\### 3. Install \& Launch on a Connected Device

```bash

gradlew.bat :samplehost:installDebug

adb shell am start -n com.bugsmirror.samplehost/.MainActivity

```



\---



\## Project structure



```text

Android\_Adarsh\_Jat/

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

│       │   ├── AndroidManifest.xml     # <queries> for MAIN/LAUNCHER (no QUERY\_ALL\_PACKAGES)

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

&#x20;   ├── build.gradle                    # Depends on project(':riskchecker')

&#x20;   └── src/main/

&#x20;       ├── AndroidManifest.xml         # Declares MainActivity only (inherits library <queries>)

&#x20;       ├── java/com/bugsmirror/samplehost/

&#x20;       │   ├── MainActivity.java       # Scan trigger, color-coded findings, async permission search, App Info launch

&#x20;       │   └── AppAdapter.java         # RecyclerView adapter displaying icon, name, package, matched labels, System tag

&#x20;       └── res/layout/

&#x20;           ├── activity\_main.xml       # Edge-to-edge safe layout (fitsSystemWindows="true")

&#x20;           └── item\_app.xml            # List item layout for matched applications

```



\---



\## What works and what does not



\### Implemented \& Verified

\* \*\*Two-Module Build:\*\* Cleanly builds `riskchecker-debug.aar` and `samplehost-debug.apk` (`minSdk 26`, `targetSdk 36`) with automatic manifest merging.

\* \*\*Device Security Scan (`scan()`):\*\*

&#x20; \* Runs all checks asynchronously on a dedicated background `ExecutorService` and posts `RiskReport` to the main thread via `Handler(Looper.getMainLooper())`.

&#x20; \* Implements all 5 required checks (`DEVELOPER\_OPTIONS\_ON`, `USB\_DEBUGGING\_ON`, `NO\_SCREEN\_LOCK`, `ACCESSIBILITY\_APPS`, `OVERLAY\_APPS`) plus isolated per-check `CHECK\_FAILED` error handling.

&#x20; \* Computes score via `max(0, 100 - 30\*HIGH - 15\*MEDIUM - 5\*LOW)` and serializes to JSON with `RiskReport.toJson()`.

\* \*\*Permission Lookup (`getAppsByPermissions()`):\*\*

&#x20; \* Supports case- and whitespace-insensitive friendly names (`Camera`, `Microphone`, `Location`, `Contacts`, `SMS`, `Phone`, `Draw over other apps`) and raw `android.permission.\*` strings.

&#x20; \* Reports unrecognised inputs in `unknownLabels` without crashing, and opens system App Info via `openAppSettings()`.

\* \*\*Bonus Items Completed:\*\*

&#x20; \* ProGuard/R8 consumer rules (`riskchecker/consumer-rules.pro`).

&#x20; \* Extra `LOW`-severity checks: `ROOT\_DETECTED` (`su` binary / `test-keys`) and `EMULATOR\_DETECTED` (build fingerprint/model/hardware heuristics).

&#x20; \* JUnit 4 unit test suite (`RiskCheckerUnitTest.java`).



\### Known Limitations

\* \*\*Android 11+ Package Visibility:\*\* Because the library intentionally avoids `QUERY\_ALL\_PACKAGES` and queries `MAIN`/`LAUNCHER` intents, headless services, background-only packages, and non-launcher components are not visible.

\* \*\*Overlay Permission Check:\*\* `OVERLAY\_APPS` checks whether a non-system app \*declares\* `android.permission.SYSTEM\_ALERT\_WINDOW` in its manifest rather than whether the user has actively toggled the grant in system settings.



\---



\## How AI helped



\* \*\*Tools used:\*\* Gemini

\* \*\*Two prompts used:\*\*

&#x20; 1. `reseach about the project`

&#x20; 2. `tell in detail about the scan device thinng and aslo the options in android studio`

\* \*\*One thing the AI got wrong, and how I found and fixed it:\*\*

&#x20; An initial PowerShell setup script used `Set-Content -Encoding UTF8` in Windows PowerShell 5.1, which prepends a hidden UTF-8 BOM (`ï»¿`) to files. Running `gradlew.bat assembleDebug` immediately failed with `Unexpected character: 'ï»¿' @ line 1, column 1` in `riskchecker/build.gradle`. I diagnosed the error from Gradle's output and rewrote the files using `System.Text.UTF8Encoding($false)` (UTF-8 without BOM). I also caught an Android 15 edge-to-edge layout overlap on my physical phone where the \*\*Scan Device\*\* button sat behind the status bar, and resolved it with `android:fitsSystemWindows="true"`.

\* \*\*One part I wrote or changed myself without AI:\*\*

&#x20; I configured the base Android Studio Java project, set up ADB and USB debugging authorization on my physical Android 15 device (`V2312`), manually tested every scan state toggle and permission edge case on-device, and recorded the live demo.



\---



\## Questions



1\. \*\*Which apps can your library NOT see on Android 11 and newer, and why?\*\*

&#x20;  Because `:riskchecker` avoids `QUERY\_ALL\_PACKAGES` and declares a `<queries>` intent filter for `ACTION\_MAIN` + `CATEGORY\_LAUNCHER` in `riskchecker/src/main/AndroidManifest.xml`, Android 11+ package visibility filtering hides any installed package that does not expose a launcher activity—such as headless background services, plugins, input methods (keyboards), live wallpapers, and non-launcher system components.



2\. \*\*Which of your checks could give a false alarm on a normal person's phone? Why?\*\*

&#x20;  \* \*\*`OVERLAY\_APPS`\*\* is the most frequent false alarm: everyday legitimate apps (e.g., Truecaller, WhatsApp, Messenger, or screen recorders) declare `SYSTEM\_ALERT\_WINDOW` in their manifest, and the check flags any non-system app that \*requests\* it even if the user never granted permission.

&#x20;  \* \*\*`ACCESSIBILITY\_APPS`\*\* can flag legitimate password managers (Bitwarden, 1Password), screen readers, or automation tools that rely on an Accessibility Service.

&#x20;  \* \*\*`DEVELOPER\_OPTIONS\_ON`\*\* can flag users who turned on Developer Options once (e.g., to adjust animation scale) and left it enabled.



3\. \*\*If one check throws an exception, what happens in your code? Point to the lines.\*\*

&#x20;  Inside `runAllChecks()` in `riskchecker/src/main/java/com/bugsmirror/riskchecker/RiskChecker.java`, every security check (`DEVELOPER\_OPTIONS\_ON`, `USB\_DEBUGGING\_ON`, `NO\_SCREEN\_LOCK`, `ACCESSIBILITY\_APPS`, `OVERLAY\_APPS`, `ROOT\_DETECTED`, and `EMULATOR\_DETECTED`) is wrapped in its own independent `try { ... } catch (Throwable t)` block. If any single check throws an exception, the `catch` block prevents a crash, lets all remaining checks complete, and appends a `LOW`-severity `Finding` with `id = "CHECK\_FAILED"` naming the failed check in `details` (deducting 5 points in `calculateScore()`).

