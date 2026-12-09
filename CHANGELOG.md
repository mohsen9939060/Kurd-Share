# Changelog

Format: [SemVer](https://semver.org). Newest first.

## 0.1.1 - 2026-12-09
### Added
- `docs/Manual.html`: full offline guide (no CDN, bundled font), 5 HSL themes (3 light, 1 calm dark, 1 custom),
  searchable sidebar, copy buttons on code, persistent checklists, troubleshooting tables.
- `docs/manual-src/`: generator sources (`python3 docs/manual-src/build.py`).
### Changed
- App version 0.1.1 (versionCode 101). No behavior change.

## 0.1.0 - 2026-12-09
### Added
- Project skeleton: Kotlin + Jetpack Compose (Material 3), single activity, placeholder home screen.
- GitHub Actions workflow `.github/workflows/build.yml`: JDK 17, Gradle cache, unit tests,
  release APK per ABI (arm64-v8a, armeabi-v7a, x86_64, x86) plus universal, uploaded as artifacts.
- Optional release signing through GitHub Secrets (falls back to the debug key if none are set).
- `scripts/make-keystore.sh` to create a keystore outside the repo and prepare the secrets.
- i18n resources for fa, ckb, en (`values`, `values-fa`, `values-ckb`) and a unit test that
  keeps all three files in sync.
- Vector launcher icon: yellow sun with 21 rays on the Kurdistan flag colors (adaptive + monochrome + legacy).
- `docs/PROJECT_STATE.md`, `README.md`, `.gitignore`.
