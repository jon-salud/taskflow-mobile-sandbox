import { TasksScreen } from "../screens/tasks.screen.js";

describe("TaskFlow Mobile security & deep-link isolation (R3 T5)", () => {
  const tasks = new TasksScreen();

  it("blocks cross-tenant deep links when cross-tenant-deeplink bug mode is off", async () => {
    const isIos = (process.env.MOBILE_PLATFORM || "android").toLowerCase() === "ios";
    await driver.execute(
      "mobile: deepLink",
      isIos
        ? { url: "taskflow://tasks/tenant-b-secret", bundleId: "com.taskflow.mobile" }
        : { url: "taskflow://tasks/tenant-b-secret", package: "com.taskflow.mobile" }
    );
    await tasks.deepLinkBanner.waitForDisplayed({ timeout: 5000 });
    const text = await tasks.deepLinkBanner.getText();
    if (!text.includes("Access denied")) {
      throw new Error(`Expected cross-tenant deep link denial, got: ${text}`);
    }
  });
});
