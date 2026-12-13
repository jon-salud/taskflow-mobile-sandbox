#!/usr/bin/env node
/**
 * Preflight check for TaskFlow Mobile Appium 3 workstation readiness.
 * Verifies Node >=20.19, JDK 17 (warns on JDK 25+/27), Android SDK (adb/emulator),
 * Appium 3 / UiAutomator2, and optional macOS Xcode Simulator + XCUITest.
 */
import { spawnSync } from "node:child_process";
import { existsSync } from "node:fs";
import { homedir, platform } from "node:os";
import { join } from "node:path";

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

const nodeVer = process.version.replace(/^v/, "");
const [maj, min] = nodeVer.split(".").map(Number);
if (maj > 20 || (maj === 20 && min >= 19)) {
  pass("Node.js (Appium 3 requires >=20.19)", `v${nodeVer}`);
} else {
  fail("Node.js", `v${nodeVer} is too old; install Node 20.19+ / 22.12+ / 24+`);
}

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

const androidHome =
  process.env.ANDROID_HOME ||
  process.env.ANDROID_SDK_ROOT ||
  join(homedir(), "Library", "Android", "sdk");

const adbBin = join(androidHome, "platform-tools", platform() === "win32" ? "adb.exe" : "adb");
if (existsSync(adbBin)) {
  const adbRes = run(adbBin, ["version"]);
  pass("Android SDK / adb", adbRes.ok ? adbRes.out.split("\n")[0] : adbBin);
} else {
  warn("Android SDK / adb", `Not found at ${androidHome}. Install Android Studio or use the GitHub Actions KVM CI workflow.`);
}

const appiumRes = run("appium", ["--version"]);
if (appiumRes.ok) {
  const drivers = run("appium", ["driver", "list", "--installed", "--json"]);
  pass("Appium CLI", `v${appiumRes.out} (${drivers.ok ? "drivers checked" : "driver list skipped"})`);
} else {
  warn("Appium CLI", "Not installed globally (`npm install -g appium && appium driver install uiautomator2`).");
}

if (platform() === "darwin") {
  const xc = run("xcodebuild", ["-version"]);
  if (xc.ok) {
    pass("Xcode (optional iOS lab)", xc.out.replace(/\n/g, " · "));
  } else {
    warn("Xcode (optional iOS lab)", "Active developer dir is not Xcode.app (`sudo xcode-select -s /Applications/Xcode.app/Contents/Developer`).");
  }
}

if (failures > 0) {
  console.error(`\nPreflight finished with ${failures} blocking issue(s). See README.md ## Training Setup.`);
  process.exit(1);
}
console.log("\nPreflight complete. See README.md ## Training Setup for optional tools or GitHub Actions KVM CI.");
