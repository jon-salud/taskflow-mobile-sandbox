import { resolve } from "node:path";

const platform = (process.env.MOBILE_PLATFORM || "android").toLowerCase();
const workerOffset = Number(process.env.WDIO_WORKER_OFFSET || 0);
const isAndroid = platform === "android";
const bugModes = (process.env.TASKFLOW_BUG_MODES || "").trim();
const noReset = ["1", "true"].includes((process.env.APPIUM_NO_RESET || "").toLowerCase());

const androidCaps = {
  platformName: "Android",
  "appium:automationName": "UiAutomator2",
  "appium:deviceName": process.env.ANDROID_DEVICE_NAME || "Android Emulator",
  ...(process.env.ANDROID_UDID ? { "appium:udid": process.env.ANDROID_UDID } : {}),
  "appium:app": process.env.ANDROID_APP_PATH || resolve("../dist/TaskFlowMobile-android.apk"),
  "appium:appWaitActivity": "com.taskflow.mobile.*",
  ...(bugModes ? { "appium:optionalIntentArguments": `--es bug_modes ${bugModes}` } : {}),
  ...(noReset ? { "appium:noReset": true } : {}),
  "appium:systemPort": 8200 + workerOffset,
  "appium:chromedriverPort": 9515 + workerOffset,
  "appium:mjpegServerPort": 7810 + workerOffset,
  "appium:newCommandTimeout": 120,
};

const iosCaps = {
  platformName: "iOS",
  "appium:automationName": "XCUITest",
  "appium:deviceName": process.env.IOS_DEVICE_NAME || "iPhone 17",
  ...(process.env.IOS_PLATFORM_VERSION ? { "appium:platformVersion": process.env.IOS_PLATFORM_VERSION } : {}),
  ...(process.env.IOS_UDID ? { "appium:udid": process.env.IOS_UDID } : {}),
  ...(process.env.IOS_XCODE_ORG_ID
    ? {
        "appium:xcodeOrgId": process.env.IOS_XCODE_ORG_ID,
        "appium:xcodeSigningId": process.env.IOS_XCODE_SIGNING_ID || "Apple Development",
      }
    : {}),
  "appium:app": process.env.IOS_APP_PATH || resolve("../dist/TaskFlowMobile-ios-simulator.app.zip"),
  ...(bugModes ? { "appium:processArguments": { env: { TASKFLOW_BUG_MODES: bugModes } } } : {}),
  ...(noReset ? { "appium:noReset": true } : {}),
  "appium:wdaLocalPort": 8100 + workerOffset,
  "appium:newCommandTimeout": 120,
};

export const config: WebdriverIO.Config = {
  runner: "local",
  hostname: process.env.APPIUM_HOST || "127.0.0.1",
  port: Number(process.env.APPIUM_PORT || 4723),
  path: "/",
  specs: ["./specs/**/*.e2e.ts"],
  maxInstances: 1,
  capabilities: [isAndroid ? androidCaps : iosCaps],
  logLevel: "warn",
  waitforTimeout: 10000,
  connectionRetryTimeout: 120000,
  connectionRetryCount: 1,
  framework: "mocha",
  reporters: ["spec"],
  mochaOpts: {
    ui: "bdd",
    timeout: 90000,
  },
};
