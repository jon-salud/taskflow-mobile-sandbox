import os
from screens.tasks_screen import TasksScreen
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait


def test_cross_tenant_deeplink_blocked_by_default(driver):
    is_ios = os.getenv("MOBILE_PLATFORM", "android").lower() == "ios"
    payload = (
        {"url": "taskflow://tasks/tenant-b-secret", "bundleId": "com.taskflow.mobile"}
        if is_ios
        else {"url": "taskflow://tasks/tenant-b-secret", "package": "com.taskflow.mobile"}
    )
    driver.execute_script("mobile: deepLink", payload)
    banner = WebDriverWait(driver, 10).until(EC.visibility_of_element_located(TasksScreen.DEEPLINK_BANNER))
    assert "Access denied" in banner.text
