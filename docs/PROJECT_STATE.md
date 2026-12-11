# PROJECT_STATE - Kurd-Share

> Read this file first in any new chat. It is the single source of truth.

## 1. Summary
- Kurd-Share: send files and apps (APK) between Android phones with Wi-Fi Direct. Private, offline, personal use.
- Current version: **0.5.0** (step 5 done) | Date: 2026-12-10
- CI verified GREEN up to 0.4.0 (user: "everything OK"). Sorani text verified OK on device. 0.5.0 not compiled yet.

## 2. Platforms, languages, tech, repo, preferences
- Platform: Android only. minSdk 24 (Android 7.0), target/compileSdk 35. Package `app.kurdshare`.
- Languages: fa (rtl), ckb Sorani (rtl), en (ltr). Strings only in resource files, no hard-coded UI text.
  Exception by design: the diagnostics REPORT text is English (it is pasted to the developer).
- Tech: Kotlin 2.0.21, Jetpack Compose (BOM 2024.10.01), Material 3, AppCompat 1.7.0, DataStore 1.1.1, AGP 8.7.3, Gradle 8.9, JDK 17.
- Repo: private GitHub repo. Builds ONLY on GitHub Actions. Never Android Studio / local SDK.
- Laptop: Ubuntu first (bash commands), Windows 11 second.
- User skills: HTML, CSS, JS, Django, Python, Git, Kotlin, Linux, networking. Chat language: Persian. Code and comments: English.
- Not published anywhere; built for the user's own use.
- Preferences: split heavy work into light sub-steps (low RAM/free plan), one step per message, ZIP per step,
  docs/Manual.html updated each step, never view huge files whole (use Python, not `cut`, on Persian text).
- Manual themes (approved): sun, sky, mint (light), dusk (calm dark gray), flag (custom). The app uses the same 5.

## 3. Architecture decisions (and why)
- Compose + Material 3 + simple MVVM (ViewModel + repository), no Hilt, ViewModels created in MainActivity and passed down.
- Version catalog `gradle/libs.versions.toml`. No Gradle wrapper jar: CI uses setup-gradle 8.9.
- Android SDK: preinstalled runner SDK + `sdkmanager`; `setup-android` action avoided. Kotlin BOM pinned.
- Signing: only env vars from GitHub Secrets; without them the DEBUG key is used. Each CI run makes a NEW debug key, so
  builds do not install over each other (uninstall first). A real keystore fixes this (user has not done it yet).
- Colors: `ColorTokens.kt` (HSL) -> `AppPalette` -> Material 3. Generated from `docs/manual-src/lib.py` THEMES. Default: DUSK if system dark else SUN.
- Language: AppCompat per-app locales (stored by AppCompat). Layout direction forced from the active language (RTL set in AppLanguage).
- Theme persisted in DataStore (`settings`, key `theme`). MainActivity extends AppCompatActivity.
- Font: Vazirmatn static TTF 400/700 (SIL OFL in `docs/licenses/`).
- Navigation: own tiny saveable `Navigator` (enum Destination + stack), no navigation-compose. Revisit if args/deep links appear.
- Shared UI in `ui/components/` (ScreenScaffold, Cards, StateViews, UiState). Every screen uses ScreenScaffold.
- Logging: `AppLog` -> logcat + rotating file (`filesDir/logs/app.log`, `.1`, 256 KB each) on a background thread. No network.
- Crash: `CrashReporter` default uncaught-exception handler writes `filesDir/crash/last_crash.txt`, then defers to the previous handler.
- Backup: JSON (`app`, `format`=1, `settings.theme`, `settings.language`) via SAF (CreateDocument / OpenDocument "*/*"), no permissions.
  Max 256 KB on read. Unknown values ignored. Language applied LAST on restore (it restarts the activity; the ViewModel survives).
- Wi-Fi Direct: `WifiDirectController` (only alive while the discovery screen is visible: receiver + channel opened in ON_START, closed in ON_STOP).
  Readiness (unsupported/permission/location/checking/wifi-off/ready) is a PURE function. Discovery restarts via stopPeerDiscovery -> discoverPeers (avoids BUSY).
  Peer names/addresses are never logged. Permissions: API<=32 ACCESS_FINE_LOCATION (+ system Location switch ON), API>=33 NEARBY_WIFI_DEVICES (neverForLocation).
  No INTERNET permission yet (add in step 6 for sockets and update ManifestPermissionsTest on purpose).
- `org.json:json` is a TEST-only dependency (real JSON on the JVM); the app uses the Android built-in org.json.
- Manual is GENERATED: edit `docs/manual-src/content*.py`, run `python3 docs/manual-src/build.py`.
- `allowBackup=false`; minSdk 24.

## 4. File map
- Gradle: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `app/build.gradle.kts`
- `.github/workflows/build.yml` - CI: tests + APK per ABI + universal (artifacts, 7 days)
- `scripts/make-keystore.sh` - creates keystore outside repo, prepares secrets
- `app/src/main/AndroidManifest.xml` - no permissions; Application class; locale service + localeConfig
- `.../KurdShareApplication.kt` - starts AppLog + CrashReporter; `.../MainActivity.kt` - AppCompat host, 2 ViewModels
- `.../core/i18n/AppLanguage.kt`; `.../core/log/` (AppLog, LogFileStore, LogFormatter, LogEntry)
- `.../core/diagnostics/` (CrashReporter, CrashStore/CrashReportFormatter, DiagnosticsReport/DeviceInfo)
- `.../core/backup/` (BackupCodec, BackupFileIo, BackupFileName); `.../core/wifidirect/` (WifiDirectPermissions, DiscoveryReadiness, PeerDevice/PeerMapper/DiscoveryError/WifiDirectState, WifiDirectController); `.../data/settings/SettingsRepository.kt`
- `.../ui/KurdShareApp.kt` (root), `ui/navigation/` (Destination, Navigator, AppNavHost), `ui/components/`
- `.../ui/theme/` (ColorTokens, AppPalette, ThemeId, Typography, KurdShareTheme)
- `.../ui/home/`, `ui/settings/` (SettingsScreen, BackupScreen, AppearanceCard, ThemePreviewCard, SettingsViewModel, BackupViewModel),
  `ui/diagnostics/DiagnosticsScreen.kt`, `ui/discovery/` (DiscoveryScreen, DiscoveryViewModel), `ui/common/ContextExt.kt`, `ui/about/`, `ui/dev/StatesPreviewScreen.kt`
- `res/values*/strings.xml` (en, fa, ckb), `res/font/`, `res/xml/locales_config.xml`, icon drawables
- `app/src/test/` - StringResources, ThemeContrast, ThemeId, AppLanguage, Navigator, LogFormatter, LogFileStore, CrashStore, DiagnosticsReport, BackupCodec, WifiDirectPermissions, DiscoveryReadiness, PeerMapper, ManifestPermissions
- `docs/` - PROJECT_STATE.md, Manual.html (generated), manual-src/, licenses/; `README.md`, `CHANGELOG.md`

## 5. Steps
- ✅ 1-A Skeleton + CI + icon (0.1.0)   ✅ 1-B Manual.html (0.1.1)   ✅ 2 Design system (0.2.0)   ✅ 3 Navigation + screens (0.3.0)
- ✅ 4 Log + crash + diagnostics + backup/restore (0.4.0)
- ✅ 5 Permissions + device discovery (Wi-Fi Direct) (0.5.0) - awaiting CI + TWO-PHONE device test
- ⏳ 6 Connection + secure pairing
- ⏳ 7 File transfer core (SAF, progress, foreground service)
- ⏳ 8 App (APK) sending + install guide
- ⏳ 9 Multi-file queue, resume, history (extend backup format with history)
- ⏳ 10 Unit tests in CI + polish (1.0.0)
- ⏳ 11 (optional) hotspot fallback / browser receive

## 6. Known bugs and technical debt
- 0.5.0 not compiled yet (syntax-checked only: 0 syntax errors). Risk spots if red: `LocalLifecycleOwner` import
  (androidx.compose.ui.platform, deprecated in newer Compose), `IntentCompat.getParcelableExtra`, `requestDeviceInfo` (API 29),
  `Channel.close()` (API 27 guarded), manifest `usesPermissionFlags`.
- Wi-Fi Direct has NEVER run on a real phone. Vendor quirks (Xiaomi/Huawei/Oppo battery managers), 2-minute discovery timeout,
  BUSY errors are handled in code but unverified.
- Brief white window flash before a dark theme is read (AppCompat Light window theme). Polish step.
- Per-ABI APKs identical to universal while there is no native code.
- ckb/fa texts need native review (Sorani looked fine on device so far).
- Home Send/Receive are non-interactive placeholders until step 7-8.
- Artifacts use free-plan storage (500 MB): retention 7 days.

## 7. Open questions and waiting on the user
- ❓ CI result for 0.5.0 and the TWO-PHONE test (models + Android versions of both phones; does the other phone appear?).
- ⏸ Strongly recommended: create keystore (`scripts/make-keystore.sh`) + 4 Secrets so updates install over each other.

## 8. Exact next step
Prompt for the next chat: "ok, مرحله ۶" (attach latest ZIP; give CI result + two-phone result + both phone models/Android versions).
Step 6 plan (connection + secure pairing): WifiP2pManager.connect (WifiP2pConfig, WPS none), group formation + groupOwnerAddress,
INTERNET permission (sockets), pairing code (4 digits shown on one phone, typed on the other) -> shared key (e.g. PBKDF2/HKDF)
for an encrypted TCP channel, manual accept on the receiver, disconnect, states/errors (declined, timeout, group removed),
logging without addresses. Pure logic (pairing code, key derivation, handshake messages) must be unit-tested. Update ManifestPermissionsTest
(INTERNET) on purpose. Update the Manual via manual-src.

## 9. Changelog (short)
- 0.5.0: Wi-Fi Direct discovery screen, permissions per Android version, blocker cards, manifest guard test.
- 0.4.0: AppLog + rotating file, crash recorder, diagnostics screen (copy/share report), backup/restore JSON via SAF, tests.
- 0.3.0: navigation, shared UI/state components, real Settings and About screens, accessibility, NavigatorTest.
- 0.2.0: 5 themes (HSL), in-app language + RTL/LTR, Vazirmatn font, DataStore theme, new tests.
- 0.1.1: Manual.html + generator sources.  0.1.0: skeleton, CI, signing via secrets, 3 languages, icon, i18n test.
