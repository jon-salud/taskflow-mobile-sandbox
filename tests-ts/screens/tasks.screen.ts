export class TasksScreen {
  get tasksTab() {
    return $("~tasks-tab");
  }
  get openCreateButton() {
    return $("~open-create-task");
  }
  get taskTitleInput() {
    return $("~task-title-input");
  }
  get saveTaskButton() {
    return $("~save-task-btn");
  }
  get deepLinkBanner() {
    return $("~deeplink-banner");
  }

  async openCreateAndSave(title: string): Promise<void> {
    await this.openCreateButton.waitForDisplayed({ timeout: 5000 });
    await this.openCreateButton.click();
    await this.taskTitleInput.waitForDisplayed({ timeout: 5000 });
    await this.taskTitleInput.setValue(title);
    await this.saveTaskButton.click();
  }
}
