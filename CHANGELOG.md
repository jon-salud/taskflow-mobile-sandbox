# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-12-17

### Added
- TaskFlow Mobile App Under Test (Android and iOS Simulator) and dual-stack Appium 3 suites (`WebdriverIO` TypeScript in `tests-ts/` and `Appium-Python-Client` pytest in `tests-py/`) for the [Appium Mobile Testing course](https://learn.jonsalud.net/appium-testing/).
- Workstation pre-flight check (`doctor`), launch-time bug modes (`TASKFLOW_BUG_MODES`), and security audit script.
- GitHub Actions workflows (`android-ci.yml` and `release-binaries.yml`) for pre-built `.apk` and `.app.zip` releases.
- Repository `LICENSE` (MIT), `SECURITY.md`, `CONTRIBUTING.md`, `CHANGELOG.md`, and issue template.
