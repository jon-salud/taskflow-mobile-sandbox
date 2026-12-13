#!/usr/bin/env node
/**
 * Preflight check for TaskFlow Mobile Appium workstation readiness.
 * Verifies Node >=20.19, JDK 17 (warns on JDK 25+/27), Android SDK (adb/emulator/AVDs),
 * Appium CLI + installed driver peer-dependency compatibility, pre-built dist/ binaries,
 * Python 3.10+, and optional macOS Xcode + iOS Simulator runtimes.
 */
import { spawnSync } from "node:child_process";
import { existsSync } from "node:fs";
import { homedir, platform } from "node:os";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const ROOT_DIR = resolve(dirname(fileURLToPath(import.meta.url)), "..");

function run(cmd, args = []) {
  const res = spawnSync(cmd, args, { encoding: "utf8" });
  if (res.error) {
    return { ok: false, out: "" };
  }
  return {
    ok: res.status === 0,
    out: ((res.stdout || "") + "\n" + (res.stderr || "")).trim(),
  };
}

let failures = 0;
function pass(label, detail) {
  console.log(`[PASS] ${label}: ${detail}`);
}
function warn(label, detail) {
  console.log(`[WARN] ${label}: ${detail}`);
}
function fail(label, detail) {
  failures++;
  console.log(`[FAIL] ${label}: ${detail}`);
}

// 1. Node.js (>=20.19)
const nodeVer = process.version.replace(/^v/, "");
const [maj, min] = nodeVer.split(".").map(Number);
if (maj > 20 || (maj === 20 && min >= 19)) {
  pass("Node.js (requires >=20.19)", `v${nodeVer}`);
} else {
  fail("Node.js", `v${nodeVer} is too old; install Node 20.19+ / 22.12+ / 24+`);
}

// 2. JDK 17 (LTS)
let javaOut = "";
if (process.env.JAVA_HOME && existsSync(join(process.env.JAVA_HOME, "bin", "java"))) {
  javaOut = run(join(process.env.JAVA_HOME, "bin", "java"), ["-version"]).out;
} else {
  javaOut = run("java", ["-version"]).out;
}
if (!javaOut) {
  fail("JDK 17", "No Java runtime found. Install Temurin JDK 17 (LTS) and set JAVA_HOME.");
} else if (/version "17\./.test(javaOut)) {
  pass("JDK 17 (LTS)", javaOut.split("\n")[0]);
} else if (/version "(2[5-9]|[3-9]\d)\./.test(javaOut)) {
  warn("JDK version", `Detected ${javaOut.split("\n")[0]} — use JDK 17 LTS for reliable Android/Gradle builds.`);
} else {
  pass("JDK", javaOut.split("\n")[0]);
}

// 3. Android SDK, adb, and AVDs
const androidHome =
  process.env.ANDROID_HOME ||
  process.env.ANDROID_SDK_ROOT ||
  join(homedir(), "Library", "Android", "sdk");

const isWin = platform() === "win32";
const adbBin = join(androidHome, "platform-tools", isWin ? "adb.exe" : "adb");
if (existsSync(adbBin)) {
  const adbRes = run(adbBin, ["version"]);
  pass("Android SDK / adb", adbRes.ok ? adbRes.out.split("\n")[0] : adbBin);
} else {
  warn("Android SDK / adb", `Not found at ${androidHome}. Install Android Studio or use the GitHub Actions KVM CI workflow.`);
}

const emulatorBin = join(androidHome, "emulator", isWin ? "emulator.exe" : "emulator");
if (existsSync(emulatorBin)) {
  const avdRes = run(emulatorBin, ["-list-avds"]);
  const avds = avdRes.out
    .split(/\r?\n/)
    .map((s) => s.trim())
    .filter((s) => s && !s.startsWith("INFO") && !s.startsWith("WARNING"));
  if (avds.length > 0) {
    pass("Android AVDs", avds.join(", "));
  } else {
    warn("Android AVDs", "No AVDs found (`emulator -list-avds`). Create a Pixel 6 API 34/35 AVD in Android Studio.");
  }
}

// 4. Appium CLI & driver peer-dependency compatibility
const appiumRes = run("appium", ["--version"]);
if (!appiumRes.ok) {
  warn("Appium CLI", "Not installed globally (`npm install -g appium@latest && appium driver install uiautomator2`).");
} else {
  const serverVersion = appiumRes.out
    .split(/\r?\n/)
    .map((l) => l.trim())
    .find((l) => /^\d+\.\d+\.\d+/.test(l)) || appiumRes.out;

  const driversRes = run("appium", ["driver", "list", "--installed", "--json"]);
  if (/may be incompatible|peer dependency/i.test(appiumRes.out + "\n" + driversRes.out)) {
    fail(
      "Appium driver compatibility",
      `Server v${serverVersion} has a peer-dependency mismatch with installed drivers. Fix: \`npm install -g appium@latest\` (or reinstall matching driver versions) and re-run \`npm run doctor\`.`
    );
  } else {
    pass("Appium CLI", `v${serverVersion}`);
  }

  const jsonStart = driversRes.out.indexOf("{");
  if (jsonStart !== -1) {
    try {
      const drivers = JSON.parse(driversRes.out.slice(jsonStart));
      const u2 = drivers.uiautomator2;
      if (u2 && u2.installed) {
        pass("Appium uiautomator2", `v${u2.version} (requires appium ${u2.appiumVersion || "unspecified"})`);
      } else {
        warn("Appium uiautomator2", "Not installed (`appium driver install uiautomator2`).");
      }

      if (platform() === "darwin") {
        const xc = drivers.xcuitest;
        if (xc && xc.installed) {
          pass("Appium xcuitest (optional iOS)", `v${xc.version} (requires appium ${xc.appiumVersion || "unspecified"})`);
        } else {
          warn("Appium xcuitest (optional iOS)", "Not installed (`appium driver install xcuitest`).");
        }
      }
    } catch {
      warn("Appium driver list", "Could not parse `appium driver list --installed --json` output.");
    }
  }
}

// 5. Pre-built AUT binaries in dist/
const androidApk = join(ROOT_DIR, "dist", "TaskFlowMobile-android.apk");
if (existsSync(androidApk)) {
  pass("Android AUT binary", "dist/TaskFlowMobile-android.apk");
} else {
  warn(
    "Android AUT binary",
    "dist/TaskFlowMobile-android.apk missing — download from v1.0.0 GitHub Release or run `npm run build:android`."
  );
}

if (platform() === "darwin") {
  const iosAppZip = join(ROOT_DIR, "dist", "TaskFlowMobile-ios-simulator.app.zip");
  if (existsSync(iosAppZip)) {
    pass("iOS Simulator AUT binary", "dist/TaskFlowMobile-ios-simulator.app.zip");
  } else {
    warn(
      "iOS Simulator AUT binary",
      "dist/TaskFlowMobile-ios-simulator.app.zip missing — download from v1.0.0 Release or run `npm run build:ios`."
    );
  }

  // 6. Optional macOS Xcode & iOS Simulator runtimes
  const xc = run("xcodebuild", ["-version"]);
  if (xc.ok) {
    pass("Xcode (optional iOS lab)", xc.out.replace(/\n/g, " · "));
    const runtimes = run("xcrun", ["simctl", "list", "runtimes"]);
    const iosLines = runtimes.out
      .split(/\r?\n/)
      .filter((l) => /^iOS\s/i.test(l.trim()))
      .map((l) => l.trim().replace(/\s*\([^)]*\)\s*-\s*com\.apple\..*$/, "").trim());
    if (iosLines.length > 0) {
      pass("iOS Simulator runtimes", iosLines.join(", "));
    } else {
      warn("iOS Simulator runtimes", "No iOS Simulator runtime found (`xcodebuild -downloadPlatform iOS`).");
    }
  } else {
    warn("Xcode (optional iOS lab)", "Active developer dir is not Xcode.app (`sudo xcode-select -s /Applications/Xcode.app/Contents/Developer`).");
  }
}

// 7. Optional Python stack
const pyRes = run(isWin ? "python" : "python3", ["--version"]);
if (pyRes.ok) {
  pass("Python (optional tests-py/)", pyRes.out);
} else {
  warn("Python (optional tests-py/)", "python3 not found (only needed for tests-py/).");
}

if (failures > 0) {
  console.error(`\nPreflight finished with ${failures} blocking issue(s). See README.md ## Training Setup.`);
  process.exit(1);
}
console.log("\nPreflight complete. Tip: run `appium driver doctor uiautomator2` (and `xcuitest` on macOS) for deep driver checks.");
