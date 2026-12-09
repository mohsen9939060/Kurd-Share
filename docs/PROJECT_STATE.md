# PROJECT_STATE - Kurd-Share

> Read this file first in any new chat. It is the single source of truth.

## 1. Summary
- Kurd-Share: send files and apps (APK) between Android phones with Wi-Fi Direct. Private, offline, personal use.
- Current version: **0.1.1** (steps 1-A and 1-B done) | Date: 2026-12-09

## 2. Platforms, languages, tech, repo, preferences
- Platform: Android only. minSdk 24 (Android 7.0), target/compileSdk 35. Package `app.kurdshare`.
- Languages: fa (rtl), ckb Sorani (rtl), en (ltr). Strings only in resource files, no hard-coded text.
- Tech: Kotlin 2.0.21, Jetpack Compose (BOM 2024.10.01), Material 3, AGP 8.7.3, Gradle 8.9, JDK 17.
- Repo: private GitHub repo. Builds ONLY on GitHub Actions. Never Android Studio / local SDK.
- Laptop: Ubuntu first (bash commands), Windows 11 second.
- User skills: HTML, CSS, JS, Django, Python, Git, Kotlin, Linux, networking. Chat language: Persian. Code and comments: English.
- Not published anywhere; built for the user's own use.
- Preferences: one step per message, small sub-steps, ZIP per step, docs/Manual.html updated each step.
- Free Claude plan: chats get heavy, so keep each message light.

## 3. Architecture decisions (and why)
- Compose + Material 3 + simple MVVM, no Hilt: fewer dependencies, manual injection is enough.
- Version catalog (`gradle/libs.versions.toml`): one place for versions.
- No Gradle wrapper jar: CI uses `gradle/actions/setup-gradle` with Gradle 8.9 (no binary in repo, never built locally).
- Android SDK: the preinstalled runner SDK + `sdkmanager` (the `setup-android` action is avoided on purpose).
- Kotlin BOM pinned in dependencies: prevents the "kotlin-stdlib newer than compiler" error.
- Signing: only env vars from GitHub Secrets; if absent, the debug key is used so the first build works.
- Colors: central `ColorTokens.kt` using `Color.hsl(...)` (temporary single palette until step 2).
- i18n: Android resources `values`, `values-fa`, `values-ckb` (to be reviewed in step 2 with in-app language switching).
- Launcher icon colors in XML are hex converted from HSL (XML cannot use hsl()).
- `allowBackup=false`: data stays on the device; in-app Backup/Restore comes in step 4.
- minSdk 24: covers practically all active phones; excludes only Android 6 and older.

## 4. File map
- `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties` - Gradle setup
- `gradle/libs.versions.toml` - versions
- `app/build.gradle.kts` - app config, ABI splits, signing from env
- `.github/workflows/build.yml` - CI: tests + APK per ABI + universal (artifacts, 7 days)
- `scripts/make-keystore.sh` - creates keystore outside repo, prepares secrets
- `app/src/main/AndroidManifest.xml` - manifest (no permissions yet)
- `.../MainActivity.kt` - single activity
- `.../ui/theme/ColorTokens.kt`, `KurdShareTheme.kt` - temporary theme
- `.../ui/home/HomeScreen.kt` - placeholder screen
- `res/values*/strings.xml` - translations (en, fa, ckb)
- `res/drawable/ic_launcher_*.xml`, `res/mipmap-anydpi*/ic_launcher.xml` - icon (21-ray sun)
- `app/src/test/.../StringResourcesTest.kt` - keeps translations in sync
- `docs/PROJECT_STATE.md`, `README.md`, `CHANGELOG.md`
- `docs/Manual.html` - GENERATED guide (do not hand-edit; 216 KB, one huge font line)
- `docs/manual-src/` - generator: `content1-3.py` (sections), `lib.py` (5 HSL themes + helpers), `build.py` (VERSION), `base.css`, `tail.js`, `vazirmatn.woff2.txt`

## 5. Steps
- ✅ 1-A Skeleton + CI + icon (0.1.0)
- ✅ 1-B docs/Manual.html in the style of the user's sample (0.1.1)
- ⏳ 2 Design system: 5 themes + i18n + in-app language switch + bundled font
- ⏳ 3 Navigation and main screens (offline, empty/loading/error states, accessibility, DataStore)
- ⏳ 4 Error log + troubleshooting screen + Backup/Restore
- ⏳ 5 Permissions + device discovery (Wi-Fi Direct)
- ⏳ 6 Connection + secure pairing
- ⏳ 7 File transfer core (SAF, progress, foreground service)
- ⏳ 8 App (APK) sending + install guide
- ⏳ 9 Multi-file queue, resume, history
- ⏳ 10 Unit tests in CI + polish (1.0.0)
- ⏳ 11 (optional) hotspot fallback / browser receive

## 6. Known bugs and technical debt
- Nothing could be compiled in the authoring environment: the first GitHub Actions run is the first real test.
- Per-ABI APKs are identical to universal while the app has no native code (no .so). Kept because it was requested.
- Kurdish (ckb) and Persian texts need a native review.
- The test `StringResourcesTest` only checks key parity and empty values.
- Artifacts use storage of the free GitHub plan (500 MB): retention is 7 days.

## 7. Open questions and waiting on the user
- ❓ Does `unzip`/`git push`/first Actions run work? Send the red log if it fails.
- ❓ Is the Manual's theme set (sun, sky, mint, dusk, flag) OK?
- ⏸ Waiting for the user to create the keystore (`scripts/make-keystore.sh`) and the 4 secrets (optional for now).

## 8. Exact next step
Prompt for the next chat: "ok, مرحله ۲". Attach the latest ZIP.
Manual workflow each step: edit `docs/manual-src/content*.py` (add/modify sections, first section = "What's new" with
version + user checklist), bump VERSION in `build.py`, run `python3 docs/manual-src/build.py`. Never view the whole Manual.html.
Step 2 plan: 5 app themes (3 light, 1 calm dark gray, 1 custom) in ColorTokens.kt with HSL, in-app language switch
(fa/ckb/en + auto RTL/LTR, probably AppCompat per-app locales), bundled font covering Sorani letters.

## 9. Changelog (short)
- 0.1.1: Manual.html (5 themes, search, copy, checklists) + generator sources.
- 0.1.0: skeleton, CI, signing via secrets, 3 languages, 21-ray sun icon, i18n test.
