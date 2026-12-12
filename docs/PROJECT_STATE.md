# PROJECT_STATE - Kurd-Share

> Read this file first in any new chat. It is the single source of truth.

## 1. Summary
- Kurd-Share: send files and apps (APK) between Android phones with Wi-Fi Direct. Private, offline, personal use.
- Current version: **0.6.0** (step 6 done) | Date: 2026-12-10
- CI GREEN and device-tested up to 0.5.0: discovery works between Samsung Galaxy Note 20 5G (N981B) and POCO X6 Pro (arm64-v8a APK).
  (An armeabi-v7a APK once showed the permission card repeatedly on the N981B; user said to drop it, not investigated.)
  0.6.0 not compiled on CI yet, but the pure pairing code and its tests were RUN on a real JDK 21 here (50/50 passed).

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
- Pairing (step 6): Wi-Fi Direct group (other phone accepts the system invitation) -> TCP (group owner listens on port 47615, the other
  connects with retries) -> `PairingProtocol`: HELLO(v1 + ephemeral P-256 public key) both ways -> ECDH + HKDF-SHA256 with a transcript
  hash (client key first) -> 4-digit code (numeric comparison, `ShortCode.DIGITS`) shown on BOTH phones, both users confirm ->
  encrypted CONFIRM/REJECT. Session = AES-256-GCM, one key per direction, 12-byte nonce = counter, strict order (replay/reorder/tamper rejected).
  Frames: 4-byte length + payload (hello max 4 KB, channel max 1 MiB+). `SecureChannel` is kept in `LinkController.channel` for step 7.
  Link lives only while the discovery screen is visible; leaving it disconnects. Back cancels a running link.
  `core/pairing` has NO Android imports on purpose, so it can be compiled and run on a plain JDK.
  INTERNET permission added (normal; only for the socket between phones). Peer names/addresses/codes/stack traces of socket errors are never logged.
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
- `.../core/backup/` (BackupCodec, BackupFileIo, BackupFileName); `.../core/wifidirect/` (WifiDirectPermissions, DiscoveryReadiness, PeerDevice/PeerMapper/DiscoveryError/WifiDirectState/P2pConnection, WifiDirectController, LinkController); `.../core/pairing/` (LinkModel, Hkdf, HandshakeCrypto, SecureCodec, FrameIO, SecureChannel, PairingProtocol); `.../data/settings/SettingsRepository.kt`
- `.../ui/KurdShareApp.kt` (root), `ui/navigation/` (Destination, Navigator, AppNavHost), `ui/components/`
- `.../ui/theme/` (ColorTokens, AppPalette, ThemeId, Typography, KurdShareTheme)
- `.../ui/home/`, `ui/settings/` (SettingsScreen, BackupScreen, AppearanceCard, ThemePreviewCard, SettingsViewModel, BackupViewModel),
  `ui/diagnostics/DiagnosticsScreen.kt`, `ui/discovery/` (DiscoveryScreen, LinkPanel, DiscoveryViewModel), `ui/common/ContextExt.kt`, `ui/about/`, `ui/dev/StatesPreviewScreen.kt`
- `res/values*/strings.xml` (en, fa, ckb), `res/font/`, `res/xml/locales_config.xml`, icon drawables
- `app/src/test/` - StringResources, ThemeContrast, ThemeId, AppLanguage, Navigator, LogFormatter, LogFileStore, CrashStore, DiagnosticsReport, BackupCodec, WifiDirectPermissions, DiscoveryReadiness, PeerMapper, ManifestPermissions, Hkdf, HandshakeCrypto, SecureCodec, FrameIO, PairingProtocol, LinkErrorMapping
- `docs/` - PROJECT_STATE.md, Manual.html (generated), manual-src/, licenses/; `README.md`, `CHANGELOG.md`

## 5. Steps
- ✅ 1-A Skeleton + CI + icon (0.1.0)   ✅ 1-B Manual.html (0.1.1)   ✅ 2 Design system (0.2.0)   ✅ 3 Navigation + screens (0.3.0)
- ✅ 4 Log + crash + diagnostics + backup/restore (0.4.0)
- ✅ 5 Permissions + device discovery (Wi-Fi Direct) (0.5.0) - device-tested OK on 2 phones
- ✅ 6 Connection + secure pairing (0.6.0) - awaiting CI + TWO-PHONE test of the connect/code flow
- ⏳ 7 File transfer core (SAF, progress, foreground service)
- ⏳ 8 App (APK) sending + install guide
- ⏳ 9 Multi-file queue, resume, history (extend backup format with history)
- ⏳ 10 Unit tests in CI + polish (1.0.0)
- ⏳ 11 (optional) hotspot fallback / browser receive

## 6. Known bugs and technical debt
- 0.6.0 Android layer not compiled yet (Kotlin syntax check: 0 syntax errors). Risk spots if red: `WifiP2pConfig().apply { wps.setup }`,
  `requestGroupInfo`/`requestConnectionInfo` lambdas, `synchronized` + `return` in `LinkController`, `Icons`/Compose imports in LinkPanel,
  `@Volatile ... private set`. The pure `core/pairing` code compiled and its tests passed on JDK 21 (via a throwaway JUnit shim runner).
- The connect/invitation flow has NEVER run on real phones. Unknowns: how Samsung/Xiaomi show the invitation; whether decline is detectable
  (it is not: shows TIMEOUT after 45 s); how fast the group forms; socket reachability on the p2p interface.
- Link only lives while the discovery screen is visible (no background/foreground service yet) -> step 7.
- 4-digit code: acceptable for personal use (1/10,000 accidental match by an active MITM, needs a human confirm); `ShortCode.DIGITS` can be raised.
- armeabi-v7a APK permission-card oddity on N981B: user chose not to investigate.
- Brief white window flash before a dark theme is read (AppCompat Light window theme). Polish step.
- Per-ABI APKs: may differ (Compose graphics-path has a native lib) - previous claim "identical" was unverified.
- ckb/fa texts need native review (Sorani looked fine on device so far).
- Home Send/Receive are non-interactive placeholders until steps 7-8.
- Artifacts use free-plan storage (500 MB): retention 7 days.

## 7. Open questions and waiting on the user
- ❓ CI result for 0.6.0 and the TWO-PHONE connect test (invitation shown? codes equal? "Securely connected" on both?).
- ⏸ Strongly recommended: create keystore (`scripts/make-keystore.sh`) + 4 Secrets so updates install over each other.

## 8. Exact next step
Prompt for the next chat: "ok, مرحله ۷" (attach latest ZIP; give CI result + two-phone connect result).
Step 7 plan (file transfer core): QUESTIONS FIRST (max 5): where to save received files (MediaStore Downloads/Kurd-Share on API 29+, legacy on
24-28), multiple files at once now or step 9, size limits, verification (SHA-256 per file), auto-accept or ask. Then: message protocol on
`SecureChannel` (OFFER name/size, ACCEPT/DECLINE, DATA chunks ~64 KB, DONE + hash), SAF picker (OpenDocument multiple) on the sender,
receiver prompt, progress (bytes, speed, ETA), cancel, a FOREGROUND SERVICE (notification, type connectedDevice/dataSync, Android 14 rules)
so transfers survive the screen being off (this also changes the "link only while screen visible" rule), pure testable transfer logic
(chunking, hashing, state machine) run on the JDK like step 6. Update ManifestPermissionsTest on purpose (FOREGROUND_SERVICE...,
POST_NOTIFICATIONS API 33+, legacy WRITE_EXTERNAL_STORAGE maxSdk 28 if chosen). Update the Manual via manual-src.

## 9. Changelog (short)
- 0.6.0: connect + secure pairing (4-digit code comparison, ECDH P-256 + HKDF + AES-256-GCM), LinkController, LinkPanel, INTERNET permission.
- 0.5.0: Wi-Fi Direct discovery screen, permissions per Android version, blocker cards, manifest guard test.
- 0.4.0: AppLog + rotating file, crash recorder, diagnostics screen (copy/share report), backup/restore JSON via SAF, tests.
- 0.3.0: navigation, shared UI/state components, real Settings and About screens, accessibility, NavigatorTest.
- 0.2.0: 5 themes (HSL), in-app language + RTL/LTR, Vazirmatn font, DataStore theme, new tests.
- 0.1.1: Manual.html + generator sources.  0.1.0: skeleton, CI, signing via secrets, 3 languages, icon, i18n test.
