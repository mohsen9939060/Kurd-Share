# PROJECT_STATE - Kurd-Share

> Read this file first in any new chat. It is the single source of truth.

## 1. Summary
- Kurd-Share: send files and apps (APK) between Android phones with Wi-Fi Direct. Private, offline, personal use.
- Current version: **0.2.0** (step 2 done) | Date: 2026-12-09

## 2. Platforms, languages, tech, repo, preferences
- Platform: Android only. minSdk 24 (Android 7.0), target/compileSdk 35. Package `app.kurdshare`.
- Languages: fa (rtl), ckb Sorani (rtl), en (ltr). Strings only in resource files, no hard-coded text.
- Tech: Kotlin 2.0.21, Jetpack Compose (BOM 2024.10.01), Material 3, AppCompat 1.7.0, DataStore 1.1.1, AGP 8.7.3, Gradle 8.9, JDK 17.
- Repo: private GitHub repo. Builds ONLY on GitHub Actions. Never Android Studio / local SDK.
- Laptop: Ubuntu first (bash commands), Windows 11 second.
- User skills: HTML, CSS, JS, Django, Python, Git, Kotlin, Linux, networking. Chat language: Persian. Code and comments: English.
- Not published anywhere; built for the user's own use.
- Preferences: split heavy work into light sub-steps (low RAM/free plan), one step per message, ZIP per step,
  docs/Manual.html updated each step, never view huge files whole.
- Manual themes (user approved): sun, sky, mint (light), dusk (calm dark gray), flag (custom). App uses the same 5.

## 3. Architecture decisions (and why)
- Compose + Material 3 + simple MVVM (ViewModel + repository), no Hilt: fewer dependencies.
- Version catalog `gradle/libs.versions.toml`. No Gradle wrapper jar: CI uses setup-gradle 8.9.
- Android SDK: preinstalled runner SDK + `sdkmanager`; `setup-android` action avoided.
- Kotlin BOM pinned: prevents "kotlin-stdlib newer than compiler" errors.
- Signing: only env vars from GitHub Secrets; without them the DEBUG key is used. NOTE: each CI run creates a NEW
  debug key, so builds do not install over each other (uninstall first). Real keystore fixes this.
- Colors: `ColorTokens.kt` (HSL via Color.hsl) -> `AppPalette` -> Material 3 ColorScheme. Values generated from
  `docs/manual-src/lib.py` THEMES, so app and manual match. Default theme: DUSK if system dark else SUN.
- Language: AppCompat per-app locales (`AppCompatDelegate.setApplicationLocales`), stored by AppCompat
  (`autoStoreLocales` service + Android 13 system). Layout direction forced from active language (RTL set in AppLanguage).
- Theme persisted in DataStore (`settings`, key `theme`). UI shows nothing until the first read (no wrong-theme flash).
- MainActivity extends AppCompatActivity (needed for per-app locales < API 33); window theme `Theme.AppCompat.Light.NoActionBar`.
- Font: Vazirmatn static TTF 400/700 (SIL OFL, `docs/licenses/`). Covers Sorani letters (verified with fontTools).
- Launcher icon colors in XML are hex converted from HSL (XML cannot use hsl()).
- `allowBackup=false`: data stays on device; in-app Backup/Restore comes in step 4.
- minSdk 24: covers practically all active phones; excludes only Android 6 and older.
- Manual is GENERATED: edit `docs/manual-src/content*.py`, run `python3 docs/manual-src/build.py`.

## 4. File map
- `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml` - Gradle
- `app/build.gradle.kts` - app config, ABI splits, signing from env (versionCode = major*10000+minor*100+patch)
- `.github/workflows/build.yml` - CI: tests + APK per ABI + universal (artifacts, 7 days)
- `scripts/make-keystore.sh` - creates keystore outside repo, prepares secrets
- `app/src/main/AndroidManifest.xml` - no permissions yet; locale service + localeConfig
- `.../MainActivity.kt` - AppCompat host, system bar style
- `.../core/i18n/AppLanguage.kt` - AppLanguage enum, LanguageController, RTL set
- `.../data/settings/SettingsRepository.kt` - DataStore (theme)
- `.../ui/KurdShareApp.kt` - root: theme resolve, language state
- `.../ui/theme/` - ColorTokens (HSL), AppPalette, ThemeId, Typography, KurdShareTheme
- `.../ui/settings/` - SettingsViewModel, AppearanceCard (reuse in step 3 settings screen)
- `.../ui/home/HomeScreen.kt` - TEMPORARY screen (appearance card + preview)
- `res/values*/strings.xml` (en, fa, ckb), `res/font/`, `res/xml/locales_config.xml`, icon drawables
- `app/src/test/` - StringResourcesTest, ThemeContrastTest, ThemeIdTest, AppLanguageTest
- `docs/PROJECT_STATE.md`, `docs/Manual.html` (generated), `docs/manual-src/`, `docs/licenses/`, `README.md`, `CHANGELOG.md`

## 5. Steps
- ✅ 1-A Skeleton + CI + icon (0.1.0)
- ✅ 1-B docs/Manual.html (0.1.1)
- ✅ 2 Design system: 5 themes, in-app language, font (0.2.0) - awaiting first CI compile and device test
- ⏳ 3 Navigation and main screens (real settings screen, offline, empty/loading/error states, accessibility)
- ⏳ 4 Error log + troubleshooting screen + Backup/Restore
- ⏳ 5 Permissions + device discovery (Wi-Fi Direct)
- ⏳ 6 Connection + secure pairing
- ⏳ 7 File transfer core (SAF, progress, foreground service)
- ⏳ 8 App (APK) sending + install guide
- ⏳ 9 Multi-file queue, resume, history
- ⏳ 10 Unit tests in CI + polish (1.0.0)
- ⏳ 11 (optional) hotspot fallback / browser receive

## 6. Known bugs and technical debt
- NOTHING compiled yet: only a Kotlin syntax pass (0 syntax errors) was possible here; the first Actions run is the first real build.
  Risk spots if red: Compose API names (FlowRow, SystemBarStyle, ColorScheme surfaceContainer*), `Color.toArgb` in unit tests.
- Sorani (ckb) resource matching on older Android (API 24-29) is untested: verify on device (step-2 test checklist).
- Brief white window flash before a dark theme is read (AppCompat Light window theme). Fix in polish step.
- Per-ABI APKs identical to universal while there is no native code.
- ckb and fa texts need native review (Sorani: "ڕووکار"=theme, "پونگ"=mint, "ئاڵا"=flag).
- HomeScreen is temporary and will be replaced in step 3; AppearanceCard stays.
- Artifacts use free-plan storage (500 MB): retention 7 days.

## 7. Open questions and waiting on the user
- ❓ Did the CI run go green? Did Sorani text and letters (ڕ ڵ ێ ۆ ە) look right on the phone?
- ⏸ Strongly recommended: create keystore (`scripts/make-keystore.sh`) + 4 Secrets so updates install over each other.

## 8. Exact next step
Prompt for the next chat: "ok, مرحله ۳" (attach latest ZIP; mention CI result and the device test result).
Step 3 plan: navigation (single-activity Compose navigation, no extra heavy deps if possible), real home screen,
settings screen (reuse AppearanceCard), about screen, reusable empty/loading/error state components,
accessibility pass, DataStore already in place. Update the Manual via manual-src (never view Manual.html whole).

## 9. Changelog (short)
- 0.2.0: 5 themes (HSL), in-app language + RTL/LTR, Vazirmatn font, DataStore theme, appearance card, new tests.
- 0.1.1: Manual.html (5 themes, search, copy, checklists) + generator sources.
- 0.1.0: skeleton, CI, signing via secrets, 3 languages, 21-ray sun icon, i18n test.
