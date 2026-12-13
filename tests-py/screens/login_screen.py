from appium.webdriver.common.appiumby import AppiumBy
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait


class LoginScreen:
    EMAIL_INPUT = (AppiumBy.ACCESSIBILITY_ID, "email-input")
    PASSWORD_INPUT = (AppiumBy.ACCESSIBILITY_ID, "password-input")
    SUBMIT_BTN = (AppiumBy.ACCESSIBILITY_ID, "login-submit")

    def __init__(self, driver):
        self.driver = driver
        self.wait = WebDriverWait(driver, 10)

    def sign_in(self, email: str, password: str) -> None:
        self.wait.until(EC.visibility_of_element_located(self.EMAIL_INPUT)).send_keys(email)
        self.wait.until(EC.visibility_of_element_located(self.PASSWORD_INPUT)).send_keys(password)
        self.wait.until(EC.element_to_be_clickable(self.SUBMIT_BTN)).click()
