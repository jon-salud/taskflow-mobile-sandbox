import os
from screens.login_screen import LoginScreen
from screens.tasks_screen import TasksScreen
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait


def test_smoke_login_and_create_task(driver):
    email = os.getenv("TASKFLOW_TEST_EMAIL", "member@taskflow.local")
    password = os.getenv("TASKFLOW_TEST_PASSWORD", "TaskFlow-member-Pass1!")
    LoginScreen(driver).sign_in(email, password)
    tasks = TasksScreen(driver)
    tasks.create_task("Verify Appium Python explicit waits")
    WebDriverWait(driver, 10).until(EC.visibility_of_element_located(TasksScreen.OPEN_CREATE_BTN))
