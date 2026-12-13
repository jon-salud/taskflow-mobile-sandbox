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
2. **Create and boot an Android Virtual Device (AVD) in Android Studio:**
   - On the Android Studio Welcome screen, click **More Actions ▾ → Virtual Device Manager** (if a project is open, choose **Tools → Device Manager** or the right-sidebar phone icon).
   - Click **`+`** (**Create Virtual Device**).
   - Under **Category → Phone**, select **Pixel 6** (or **Medium Phone**) and click **Next**.
   - Select **API 34** or **API 35** (**`arm64-v8a`** on Apple Silicon Macs, **`x86_64`** on Intel/AMD Windows or Linux). Click the **↓ Download** icon beside the system image if it isn't downloaded yet, then click **Next → Finish**.
   - Click the **▶ (Play)** button beside your new device to boot it, wait for the Android home screen, and confirm it is ready.
3. **Persist `JAVA_HOME`, `ANDROID_HOME`, and SDK tools** in your shell profile (bare `export` / `$env:` commands only last for the current terminal tab, so a new tab will report `NOT set!` when running `appium driver doctor`):
   - **macOS (`~/.zshrc`):**
     ```bash
     cat <<'EOF' >> ~/.zshrc
     export JAVA_HOME=$(/usr/libexec/java_home -v 17)
     export ANDROID_HOME="$HOME/Library/Android/sdk"
     export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
     EOF
     source ~/.zshrc
     ```
   - **Linux (`~/.bashrc`):**
     ```bash
     cat <<'EOF' >> ~/.bashrc
     export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
     export ANDROID_HOME="$HOME/Android/Sdk"
     export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
     EOF
     source ~/.bashrc
     ```
   - **Windows (PowerShell):**
     ```powershell
     [Environment]::SetEnvironmentVariable("JAVA_HOME", "C:\Program Files\Eclipse Adoptium\jdk-17...", "User")
     [Environment]::SetEnvironmentVariable("ANDROID_HOME", "$env:LOCALAPPDATA\Android\Sdk", "User")
     [Environment]::SetEnvironmentVariable("Path", "$env:Path;$env:LOCALAPPDATA\Android\Sdk\platform-tools;$env:LOCALAPPDATA\Android\Sdk\emulator", "User")
     # Open a new PowerShell window after running these
     ```
   *(Replace the Windows `jdk-17...` path with your installed Temurin 17 folder name.)*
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

### 4. Optional macOS iOS Simulator Setup (`Device Hub` on Xcode 27+ / `Simulator` on earlier Xcode)
1. Install full **Xcode** from the Mac App Store (Command Line Tools alone is not enough).
2. Point `xcode-select` to `Xcode.app`, accept the license, and list available simulators:
   ```bash
   sudo xcode-select -s /Applications/Xcode.app/Contents/Developer
   sudo xcodebuild -license accept
   xcrun simctl list devices available
   ```
3. **Open a Simulator GUI:**
   - **Xcode 27+:** Apple replaced `Simulator.app` with **Device Hub** — open **Xcode → Open Developer Tool → Device Hub** (or `/Applications/Xcode.app/Contents/Applications/DeviceHub.app`).
   - **Xcode 16 and earlier:** **Xcode → Open Developer Tool → Simulator**.
   - **CLI (any Xcode version):** `xcrun simctl boot "iPhone 17"` (use any device name printed by `xcrun simctl list devices available`, e.g., `iPhone 18 Pro`).
4. **Run the iOS sanity test:**
   - Place `TaskFlowMobile-ios-simulator.app.zip` (from Release `v1.0.0`) into `./dist/`.
   - Install and verify the iOS driver: `appium driver install xcuitest && appium driver doctor xcuitest`.
   - Keep **Terminal 1** running `appium --port 4723`, then in **Terminal 2**:
     ```bash
     MOBILE_PLATFORM=ios IOS_DEVICE_NAME="iPhone 17" npm run test:ts
     # or Python:
     MOBILE_PLATFORM=ios IOS_DEVICE_NAME="iPhone 17" pytest tests-py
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
   **Reading `appium driver doctor` output (`0 required fixes needed`):**
   - If you see `0 required fixes needed`, your setup is ready even when optional warnings appear.
   - **`ffmpeg` (optional):** only needed for emulator screen recordings (`brew install ffmpeg` on macOS).
   - **`gst-launch-1.0` / GStreamer (optional):** only used by a deprecated Appium streaming extension — safe to ignore.

### 6. Zero-Local-Emulator Fallback (GitHub Actions `/dev/kvm`)
If your laptop cannot run a local Android Emulator (or you are editing inside GitHub Codespaces, which lacks nested KVM):
- Enable GitHub Actions on your template-generated **public** repository and trigger the **Android Appium CI (KVM)** workflow under the **Actions** tab. It boots a hardware-accelerated `x86_64` Android Emulator on `ubuntu-latest` and runs the Appium suite automatically.

---

## Opt-In Mobile Bug Modes
Both the Android and iOS Simulator TaskFlow apps implement full parity for all 13 bug modes. Because Appium resets app data between sessions by default (`noReset: false`), pass `TASKFLOW_BUG_MODES` at test launch on either platform:
```sh
# Android
MOBILE_PLATFORM=android TASKFLOW_BUG_MODES=auth-expiry npm run test:ts

# iOS Simulator
MOBILE_PLATFORM=ios IOS_DEVICE_NAME="iPhone 17" TASKFLOW_BUG_MODES=auth-expiry npm run test:ts
```
When toggling **Bugs (0)** / **Bug Modes (0)** manually or via deep link, run Appium with `APPIUM_NO_RESET=1` so the persisted state survives session startup:
```sh
# Android deep link
adb shell am start -W -a android.intent.action.VIEW -d "taskflow://bug-mode?mode=missing-a11y-id,dom-reorder"
APPIUM_NO_RESET=1 MOBILE_PLATFORM=android npm run test:ts

# iOS Simulator deep link
xcrun simctl openurl booted "taskflow://bug-mode?mode=missing-a11y-id,dom-reorder"
APPIUM_NO_RESET=1 MOBILE_PLATFORM=ios IOS_DEVICE_NAME="iPhone 17" npm run test:ts
```

Supported modes:
`auth-expiry`, `cross-tenant-deeplink`, `sensitive-log-leak`, `missing-a11y-id`, `dom-reorder`, `slow-hydration`, `stale-toast`, `permission-deny-loop`, `webview-delay`, `api-500`, `small-screen-clip`, `race-condition`, `background-anr-crash`.
