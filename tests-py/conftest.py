import os
from pathlib import Path
import pytest
from appium import webdriver
from appium.options.android import UiAutomator2Options
from appium.options.ios import XCUITestOptions


def build_options(worker_offset: int = 0):
    platform = os.getenv("MOBILE_PLATFORM", "android").lower()
    bug_modes = os.getenv("TASKFLOW_BUG_MODES", "").strip()
    no_reset = os.getenv("APPIUM_NO_RESET", "").lower() in ("1", "true")
    root_dir = Path(__file__).resolve().parent.parent

    if platform == "ios":
        opts = XCUITestOptions()
        opts.device_name = os.getenv("IOS_DEVICE_NAME", "iPhone 17")
        if os.getenv("IOS_PLATFORM_VERSION"):
            opts.platform_version = os.getenv("IOS_PLATFORM_VERSION")
        if os.getenv("IOS_UDID"):
            opts.udid = os.getenv("IOS_UDID")
        if os.getenv("IOS_XCODE_ORG_ID"):
            opts.set_capability("appium:xcodeOrgId", os.getenv("IOS_XCODE_ORG_ID"))
            opts.set_capability("appium:xcodeSigningId", os.getenv("IOS_XCODE_SIGNING_ID", "Apple Development"))
        opts.app = os.getenv("IOS_APP_PATH", str(root_dir / "dist" / "TaskFlowMobile-ios-simulator.app.zip"))
        if bug_modes:
            opts.set_capability("appium:processArguments", {"env": {"TASKFLOW_BUG_MODES": bug_modes}})
        if no_reset:
            opts.no_reset = True
        opts.set_capability("appium:wdaLocalPort", 8100 + worker_offset)
        return opts

    opts = UiAutomator2Options()
    opts.device_name = os.getenv("ANDROID_DEVICE_NAME", "Android Emulator")
    if os.getenv("ANDROID_UDID"):
        opts.udid = os.getenv("ANDROID_UDID")
    opts.app = os.getenv("ANDROID_APP_PATH", str(root_dir / "dist" / "TaskFlowMobile-android.apk"))
    opts.app_wait_activity = "com.taskflow.mobile.*"
    if bug_modes:
        opts.set_capability("appium:optionalIntentArguments", f"--es bug_modes {bug_modes}")
    if no_reset:
        opts.no_reset = True
    opts.set_capability("appium:systemPort", 8200 + worker_offset)
    opts.set_capability("appium:chromedriverPort", 9515 + worker_offset)
    opts.set_capability("appium:mjpegServerPort", 7810 + worker_offset)
    return opts


@pytest.fixture
def driver():
    worker_id = os.getenv("PYTEST_XDIST_WORKER", "gw0")
    worker_offset = int(worker_id.replace("gw", "") or "0") if worker_id.startswith("gw") else 0
    appium_url = os.getenv("APPIUM_URL", "http://127.0.0.1:4723")
    drv = webdriver.Remote(appium_url, options=build_options(worker_offset))
    yield drv
    drv.quit()
