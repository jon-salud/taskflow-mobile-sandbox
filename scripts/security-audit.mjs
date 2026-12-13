#!/usr/bin/env node
/**
 * R3 Self-Grading Security & Hygiene Linter (Modules B1/T5 & B4/T8)
 * Enforces the 5 critical-error auto-fail rules against test suites,
 * server scripts, CI workflows, and sample logs.
 */
import { readdirSync, readFileSync, statSync } from "node:fs";
import { extname, join, resolve } from "node:path";

const RULES = [
  {
    id: "NO_RELAXED_SECURITY",
    severity: "critical",
    pattern: /--relaxed-security\b/,
    message: "Forbidden `--relaxed-security` flag; use strictly scoped `--allow-insecure <driver>:<feature>` only when required.",
  },
  {
    id: "NO_UNSCOPED_ALLOW_INSECURE",
    severity: "critical",
    pattern: /--allow-insecure(?:=|\s+)(?!["']?[a-z0-9_-]+:[a-z0-9_,-]+)/i,
    message: "Appium 3 requires driver-scoped `--allow-insecure <driver>:<feature>` (for example `uiautomator2:adb_shell`).",
  },
  {
    id: "NO_LEGACY_DESIRED_CAPABILITIES",
    severity: "error",
    pattern: /\bdesiredCapabilities\b/,
    message: "Legacy `desiredCapabilities` removed in Appium 3; use W3C capabilities (`platformName`, `appium:*`).",
  },
  {
    id: "NO_LEGACY_TOUCH_ACTION",
    severity: "error",
    pattern: /\bTouchAction\b/,
    message: "Deprecated `TouchAction` removed in Appium 3; use W3C Actions API or `mobile:*` extension commands.",
  },
  {
    id: "NO_HARDCODED_SECRETS",
    severity: "critical",
    pattern: /(?:BROWSERSTACK_ACCESS_KEY|SAUCE_ACCESS_KEY|APPIUM_ADMIN_TOKEN)\s*[:=]\s*["'][A-Za-z0-9_-]{12,}["']/,
    message: "Hardcoded device-farm or admin token detected; read secrets from environment variables / CI secrets only.",
  },
  {
    id: "NO_SENSITIVE_LOG_LEAK",
    severity: "critical",
    pattern: /\[DEBUG_LEAK\]/,
    message: "Sensitive credential leak marker `[DEBUG_LEAK]` detected in log artifact; mask inputs with `X-Appium-Is-Sensitive`.",
  },
  {
    id: "NO_UNHANDLED_ANR_CRASH",
    severity: "critical",
    pattern: /\[FATAL_WORKER\]/,
    message: "Unresolved fatal background ANR/crash marker `[FATAL_WORKER]` detected in log output; triage before shipping.",
  },
  {
    id: "NO_SLEEP_SYNCHRONIZATION",
    severity: "error",
    pattern: /(?:time\.sleep|Thread\.sleep|browser\.pause)\(\s*\d{3,}/,
    message: "Arbitrary long sleep used instead of explicit WebDriver wait (`waitForDisplayed` / `WebDriverWait`).",
  },
  {
    id: "NO_ABSOLUTE_XPATH",
    severity: "error",
    pattern: /\/hierarchy\/android\.widget\./,
    message: "Brittle absolute XPath (`/hierarchy/android.widget...`) detected; use accessibility ID (`~id`) or scoped predicates.",
  },
  {
    id: "NO_BLIND_RETRIES_OR_CONTINUE_ON_ERROR",
    severity: "critical",
    pattern: /(?:continue-on-error:\s*true|specFileRetries:\s*[3-9]\d*|reruns\s+[3-9]\d*)/,
    message: "Blind CI retry/continue-on-error masks real mobile races and crashes.",
  },
];

const CHECK_EXTS = new Set([".ts", ".js", ".mjs", ".py", ".yml", ".yaml", ".sh", ".log"]);

export function scanText(text, fileLabel = "<input>") {
  const findings = [];
  const lines = text.split(/\r?\n/);
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    if (/^\s*(#|\/\/|\*)/.test(line) && !/\[DEBUG_LEAK\]|\[FATAL_WORKER\]/.test(line)) {
      continue;
    }
    for (const rule of RULES) {
      if (rule.pattern.test(line)) {
        findings.push({
          file: fileLabel,
          line: i + 1,
          ruleId: rule.id,
          severity: rule.severity,
          message: rule.message,
        });
      }
    }
  }
  return findings;
}

export function collectFiles(dir, out = []) {
  for (const entry of readdirSync(dir)) {
    if (["node_modules", ".git", "dist", "build", ".gradle", ".venv", "__pycache__"].includes(entry)) {
      continue;
    }
    const full = join(dir, entry);
    const st = statSync(full);
    if (st.isDirectory()) {
      collectFiles(full, out);
    } else if (CHECK_EXTS.has(extname(entry))) {
      out.push(full);
    }
  }
  return out;
}

export function scanDirectory(rootDir) {
  const files = collectFiles(rootDir).filter((f) => !f.endsWith("security-audit.mjs") && !f.endsWith("security-audit.test.mjs"));
  const allFindings = [];
  for (const file of files) {
    const text = readFileSync(file, "utf8");
    allFindings.push(...scanText(text, file));
  }
  return { filesScanned: files.length, findings: allFindings };
}

if (import.meta.url === `file://${process.argv[1]}`) {
  const target = resolve(process.argv[2] || process.cwd());
  const st = statSync(target);
  const res = st.isDirectory()
    ? scanDirectory(target)
    : { filesScanned: 1, findings: scanText(readFileSync(target, "utf8"), target) };

  if (res.findings.length > 0) {
    for (const f of res.findings) {
      console.error(`[${f.severity.toUpperCase()}] ${f.file}:${f.line} (${f.ruleId}) ${f.message}`);
    }
    process.exit(1);
  }
  console.log(`Security & hygiene audit passed (${res.filesScanned} file(s) scanned, 0 violations).`);
}
