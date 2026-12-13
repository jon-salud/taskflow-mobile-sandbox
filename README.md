# TaskFlow Mobile Sandbox

App Under Test (AUT) and dual-stack Appium 3 automation sandbox (`WebdriverIO` TypeScript + `Appium-Python-Client` `pytest`) for the **Appium Mobile Testing** course.

## Training Setup

Follow this **First-Time Mobile Workstation Setup Addendum** if you have never set up Android or iOS tooling before. Pre-built `.apk` (Android) and `.app.zip` (iOS Simulator) binaries are attached to the GitHub Releases page, so you do **not** need to compile native source code to run Appium tests.

### 1. Prerequisites & JDK 17 (Important!)
- **Node.js `20.19+` (or `22.12+` / `24+`) & npm `10+`** (required by Appium 3).
- **Python `3.10+`** (if running the `tests-py/` suite).
- **JDK 17 (LTS) — avoid JDK 25+/27:** Android Gradle plugins and Appium tools break on bleeding-edge JDK releases (and Android Studio's newer bundled JBR can be Java 25+).
  - **macOS (Homebrew):**
    ```bash
    brew install --cask temurin@17
    export JAVA_HOME=$(/usr/libexec/java_home -v 17)
    ```
  - **Windows (winget):** `winget install EclipseAdoptium.Temurin.17.JDK`
  - **Linux (Ubuntu/Debian):** `sudo apt-get install -y openjdk-17-jdk`

### 2. Android Studio, Android SDK & Emulator (Primary Hands-On Path)
1. Install **Android Studio** and launch it once to finish the Standard SDK setup.
2. Open **Virtual Device Manager** in Android Studio, create a **Pixel 6 / API 34 or 35** emulator (`x86_64` on Intel/AMD/Linux/Windows, `arm64-v8a` on Apple Silicon), and boot it once.
3. Add `ANDROID_HOME` and SDK tools to your shell profile (`~/.zshrc` or PowerShell `$PROFILE`):
   - **macOS:**
     ```bash
     export ANDROID_HOME="$HOME/Library/Android/sdk"
     export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
     ```
   - **Windows (PowerShell):**
     ```powershell
     $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
     $env:Path += ";$env:ANDROID_HOME\platform-tools;$env:ANDROID_HOME\emulator"
     ```
4. Verify your emulator is visible: `adb devices` (should show `emulator-5554  device`).

### 3. Appium Server, Drivers & Appium Inspector
Install matching Appium server and driver versions so `uiautomator2` and `xcuitest` share the same peer-dependency range (avoids npm `ERESOLVE` errors when installing both):
```bash
npm install -g appium@latest
appium driver install uiautomator2
# Optional on macOS only:
appium driver install xcuitest
```
*(To pin explicit versions instead of `latest`, match the server and driver majors — for example `npm install -g appium@4.1.0`, `appium driver install uiautomator2@10.8.5`, `appium driver install xcuitest@13.9.8`.)*

Install **Appium Inspector** from the official Appium Inspector GitHub Releases to inspect accessibility trees interactively.

### 4. Optional macOS iOS Simulator Setup
1. Install full **Xcode** from the Mac App Store (Command Line Tools alone is not enough).
2. Point `xcode-select` to `Xcode.app` and accept the license:
   ```bash
   sudo xcode-select -s /Applications/Xcode.app/Contents/Developer
   sudo xcodebuild -license accept
   xcrun simctl list runtimes
   ```

### 5. Download Pre-Built Binaries & Run Preflight Check
1. Click **Use this template** on `github.com/jon-salud/taskflow-mobile-sandbox` and clone your repo.
2. Download `TaskFlowMobile-android.apk` (and `TaskFlowMobile-ios-simulator.app.zip` on macOS) from **Releases → `v1.0.0`** into `./dist/`.
3. Run the preflight doctor, Appium driver doctor, and R3 security/hygiene audit:
   ```bash
   npm run doctor
   appium driver doctor uiautomator2
   # Optional on macOS only:
   appium driver doctor xcuitest
   npm run test:unit
   npm run audit:security
   ```

### 6. Zero-Local-Emulator Fallback (GitHub Actions `/dev/kvm`)
If your laptop cannot run a local Android Emulator (or you are editing inside GitHub Codespaces, which lacks nested KVM):
- Enable GitHub Actions on your template-generated **public** repository and trigger the **Android Appium CI (KVM)** workflow under the **Actions** tab. It boots a hardware-accelerated `x86_64` Android Emulator on `ubuntu-latest` and runs the Appium suite automatically.

---

## Opt-In Mobile Bug Modes
Activate via the in-app **Bugs** button or via deep link (`adb shell am start -W -a android.intent.action.VIEW -d "taskflow://bug-mode?mode=missing-a11y-id,dom-reorder"`):
`auth-expiry`, `cross-tenant-deeplink`, `sensitive-log-leak`, `missing-a11y-id`, `dom-reorder`, `slow-hydration`, `stale-toast`, `permission-deny-loop`, `webview-delay`, `api-500`, `small-screen-clip`, `race-condition`, `background-anr-crash`.
