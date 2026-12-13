import assert from "node:assert/strict";
import test from "node:test";
import { scanText } from "./security-audit.mjs";

test("catches --relaxed-security and unscoped --allow-insecure", () => {
  const findings = scanText("appium --relaxed-security\nappium --allow-insecure adb_shell\n", "bad.sh");
  assert.equal(findings.length, 2);
  assert.equal(findings[0].ruleId, "NO_RELAXED_SECURITY");
  assert.equal(findings[1].ruleId, "NO_UNSCOPED_ALLOW_INSECURE");
});

test("allows driver-scoped --allow-insecure uiautomator2:adb_shell", () => {
  const findings = scanText("appium --allow-insecure uiautomator2:adb_shell\n", "good.sh");
  assert.equal(findings.length, 0);
});

test("catches log leaks, ANR crash markers, blind retries, and absolute XPath", () => {
  const sample = [
    "[DEBUG_LEAK] email=a@b.c password=secret",
    "[FATAL_WORKER] Simulated background sync ANR",
    "continue-on-error: true",
    "const el = '/hierarchy/android.widget.FrameLayout/android.widget.TextView';",
  ].join("\n");
  const ids = scanText(sample, "sample.log").map((f) => f.ruleId);
  assert.deepEqual(ids, [
    "NO_SENSITIVE_LOG_LEAK",
    "NO_UNHANDLED_ANR_CRASH",
    "NO_BLIND_RETRIES_OR_CONTINUE_ON_ERROR",
    "NO_ABSOLUTE_XPATH",
  ]);
});

test("passes clean Appium 3 capabilities and accessibility selectors", () => {
  const clean = [
    'const caps = { platformName: "Android", "appium:automationName": "UiAutomator2" };',
    'const btn = await $("~login-submit");',
    "await btn.waitForDisplayed({ timeout: 5000 });",
  ].join("\n");
  assert.equal(scanText(clean, "clean.ts").length, 0);
});
