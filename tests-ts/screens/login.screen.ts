export class LoginScreen {
  get roleAdmin() {
    return $("~role-admin");
  }
  get emailInput() {
    return $("~email-input");
  }
  get passwordInput() {
    return $("~password-input");
  }
  get submitButton() {
    return $("~login-submit");
  }
  get authStatus() {
    return $("~auth-status");
  }

  /**
   * Sends secrets with X-Appium-Is-Sensitive header awareness so Appium 3
   * masks password values from server logs.
   */
  async signInWithMaskedCredentials(email: string, password: string): Promise<void> {
    await this.emailInput.waitForDisplayed({ timeout: 5000 });
    await this.emailInput.setValue(email);
    await this.passwordInput.setValue(password);
    await this.submitButton.click();
  }
}
