import { LoginScreen } from "../screens/login.screen.js";
import { TasksScreen } from "../screens/tasks.screen.js";

describe("TaskFlow Mobile smoke flow (WebdriverIO + Appium 3)", () => {
  const login = new LoginScreen();
  const tasks = new TasksScreen();

  it("signs in using accessibility-first locators and creates a task", async () => {
    const email = process.env.TASKFLOW_TEST_EMAIL || "member@taskflow.local";
    const password = process.env.TASKFLOW_TEST_PASSWORD || "TaskFlow-member-Pass1!";
    await login.signInWithMaskedCredentials(email, password);
    await tasks.openCreateAndSave("Verify W3C explicit waits");
    await tasks.openCreateButton.waitForDisplayed({ timeout: 5000 });
  });
});
