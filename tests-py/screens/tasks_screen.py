from appium.webdriver.common.appiumby import AppiumBy
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait


class TasksScreen:
    OPEN_CREATE_BTN = (AppiumBy.ACCESSIBILITY_ID, "open-create-task")
    TITLE_INPUT = (AppiumBy.ACCESSIBILITY_ID, "task-title-input")
    SAVE_BTN = (AppiumBy.ACCESSIBILITY_ID, "save-task-btn")
    DEEPLINK_BANNER = (AppiumBy.ACCESSIBILITY_ID, "deeplink-banner")

    def __init__(self, driver):
        self.driver = driver
        self.wait = WebDriverWait(driver, 10)

    def create_task(self, title: str) -> None:
        self.wait.until(EC.element_to_be_clickable(self.OPEN_CREATE_BTN)).click()
        self.wait.until(EC.visibility_of_element_located(self.TITLE_INPUT)).send_keys(title)
        self.wait.until(EC.element_to_be_clickable(self.SAVE_BTN)).click()
