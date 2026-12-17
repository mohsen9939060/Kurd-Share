# PROJECT_STATE - Kurd-Share

> Read this file first in any new chat. It is the single source of truth.

## 1. Summary
- Kurd-Share: send files and apps (APK) between Android phones with Wi-Fi Direct. Private, offline, personal use.
- Current version: **0.8.0** (step 8 done, not yet device-tested) | Date: 2026-12-17
- DEVICE-VERIFIED (0.7.2): connect, invitation, 4-digit code, secure link, file transfer with good speed between Galaxy Note 20 5G (Android 11) and POCO X6 Pro (Android 16).
- Earlier: CI GREEN and device-tested up to 0.5.0: discovery works between Samsung Galaxy Note 20 5G (N981B) and POCO X6 Pro (arm64-v8a APK).
  (An armeabi-v7a APK once showed the permission card repeatedly on the N981B; user said to drop it, not investigated.)
  0.6.0 / 0.7.0 not compiled on CI yet. The pure parts (core/pairing, core/transfer, log, crash, permissions/readiness/peer mapping,
  manifest + string-resource tests) were RUN on a real JDK 21 here with a throwaway JUnit shim: 117 tests passed, repeated runs stable.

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
- RULE LEARNED FROM REAL PHONES: never call stopPeerDiscovery()/stopDiscovery() before connect(): it clears Android's peer list and connect() fails at once with ERROR.
  Android stops discovery itself on connect. After a link attempt ends, discovery restarts automatically (DiscoveryScreen effect keyed on readiness + link idle).
- R8 scrambles class names: never log `javaClass.simpleName` of our own classes; use the `label()` functions (LinkState.label, TransferState.label).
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
- File transfer (step 7): one transfer at a time (either direction). Messages on `SecureChannel`: OFFER(name,size,mime) -> ACCEPT|DECLINE(reason)
  -> DATA(<=64 KB) -> DONE(sha256) -> RESULT(ok); CANCEL from either side. The receiver ALWAYS asks the user (60 s timeout = decline),
  sanitizes the name (`FileNames`), checks free space (+50 MB reserve), writes to a pending/.part file, verifies size + SHA-256, then commits.
  Type is guessed from the receiver's extension, not the sender's mime. Saved in Downloads/KurdShare (MediaStore API 29+, fallback Downloads;
  API<=28 legacy file + WRITE_EXTERNAL_STORAGE asked on Accept). Stall watchdog 30 s. `core/transfer` is pure JVM (no Android, no coroutines).
- Ownership: `NearbyHub` (Application-level, `KurdShareApplication.hub`) owns WifiDirectController + LinkController + TransferCoordinator; ViewModels/screens
  only observe. `TransferService` (foreground, type connectedDevice, notification with progress + Disconnect) starts when activity != None and stops itself.
  Leaving the nearby screen: cancels a link that is still being set up, keeps a Connected link (+ transfer) alive. Back inside Connected just leaves the screen.
  Foreground service cannot be started from the background on Android 12+ (caught and logged; transfer still works while visible).
- Apps (step 8): the user chose "all apps with splits + PackageInstaller" and "an Install button". Bundle = `.kurdapp` (zip, level 0): first entry
  `kurdshare-app.properties` (format, package, label, versionName, versionCode, senderSdk, apk.N.name/size), then `base.apk` + splits with their original
  names (ABI parts like `split_config.arm64_v8a.apk` drive the CPU warning). Sent with the normal TransferSession (no protocol change). The receiver treats the
  bundle as HOSTILE: `ManifestCodec.validate` + `AppBundle.readApks` (declared, exact, once, manifest first). Install: PackageInstaller MODE_FULL_INSTALL,
  `setAppPackageName(manifest.package)`, USER_ACTION_REQUIRED, result via explicit mutable PendingIntent -> `InstallResultReceiver` (private) -> `InstallCoordinator`.
  App list via `<queries>` launcher intent only. Staged bundle in cacheDir/outgoing, deleted on terminal state / link close / app start.
  OBB and app data are NOT transferred. Paid/licensed apps: reminder only.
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
- `.../core/backup/` (BackupCodec, BackupFileIo, BackupFileName); `.../core/wifidirect/` (WifiDirectPermissions, DiscoveryReadiness, PeerDevice/PeerMapper/DiscoveryError/WifiDirectState/P2pConnection, WifiDirectController, LinkController); `.../core/pairing/` (LinkModel, Hkdf, HandshakeCrypto, SecureCodec, FrameIO, SecureChannel, PairingProtocol); `.../core/appbundle/` (BundleModel, ManifestCodec, AppBundle, Compatibility); `.../data/apps/` (AppCatalog, AppBundler, AppInstaller, InstallResultReceiver); `.../nearby/InstallCoordinator.kt`; `.../ui/apps/AppPickerScreen.kt`, `ui/discovery/ReceivedAppPanel.kt`; `.../core/transfer/` (TransferModel, TransferWire, FileNames, SpeedMeter, StorageSpace, NearbyActivity, TransferSession); `.../data/files/` (UriFileSource, DownloadsSinks); `.../nearby/` (NearbyHub, TransferCoordinator, TransferService, TransferNotification); `.../data/settings/SettingsRepository.kt`
- `.../ui/KurdShareApp.kt` (root), `ui/navigation/` (Destination, Navigator, AppNavHost), `ui/components/`
- `.../ui/theme/` (ColorTokens, AppPalette, ThemeId, Typography, KurdShareTheme)
- `.../ui/home/`, `ui/settings/` (SettingsScreen, BackupScreen, AppearanceCard, ThemePreviewCard, SettingsViewModel, BackupViewModel),
  `ui/diagnostics/DiagnosticsScreen.kt`, `ui/discovery/` (DiscoveryScreen, LinkPanel, TransferPanel, DiscoveryViewModel), `ui/common/ContextExt.kt`, `ui/about/`, `ui/dev/StatesPreviewScreen.kt`
- `res/values*/strings.xml` (en, fa, ckb), `res/font/`, `res/xml/locales_config.xml`, icon drawables
- `app/src/test/` - StringResources, ThemeContrast, ThemeId, AppLanguage, Navigator, LogFormatter, LogFileStore, CrashStore, DiagnosticsReport, BackupCodec, WifiDirectPermissions, DiscoveryReadiness, PeerMapper, ManifestPermissions, Hkdf, HandshakeCrypto, SecureCodec, FrameIO, PairingProtocol, LinkErrorMapping
- `docs/` - PROJECT_STATE.md, Manual.html (generated), manual-src/, licenses/; `README.md`, `CHANGELOG.md`

## 5. Steps
- ✅ 1-A Skeleton + CI + icon (0.1.0)   ✅ 1-B Manual.html (0.1.1)   ✅ 2 Design system (0.2.0)   ✅ 3 Navigation + screens (0.3.0)
- ✅ 4 Log + crash + diagnostics + backup/restore (0.4.0)
- ✅ 5 Permissions + device discovery (Wi-Fi Direct) (0.5.0) - device-tested OK on 2 phones
- ✅ 6 Connection + secure pairing (0.6.0) - device result NOT reported yet
- ✅ 7 File transfer core (0.7.0 / 0.7.2) - DEVICE-VERIFIED
- ✅ 8 Send apps (APK, splits) + install (0.8.0) - awaiting CI + TWO-PHONE test
- ⏳ 9 Multi-file queue, resume, history (extend backup format with history)
- ⏳ 10 Unit tests in CI + polish (1.0.0)
- ⏳ 11 (optional) hotspot fallback / browser receive

## 6. Known bugs and technical debt
- 0.8.0 Android layer not compiled yet (Kotlin syntax check: 0 syntax errors; pure parts compiled and tested on JDK 21: 146 + 21 tests).
  Risk spots if CI is red: `AppInstaller` (PackageInstaller.SessionParams/Session.use, `setRequireUserAction`), `AppCatalog` (`toBitmap`, `queryIntentActivities`),
  `AppBundler`, `InstallResultReceiver` (`IntentCompat.getParcelableExtra`), `ReceivedAppPanel` (`produceState`, `LocalLifecycleOwner`), `AppPickerScreen` (`AlertDialog`).
- NEVER run on a phone: app listing/package visibility, reading other apps' APK files, split install sessions, the system confirmation window, Play Protect prompts,
  "install unknown apps" flow, vendor ROM behaviour (HyperOS/One UI), signature CONFLICT message, large multi-split app timing, staging space use.
- No OBB / app data transfer. Split parts are sender-specific (CPU warning exists; density/language parts rarely matter).
- No resume of interrupted transfers, one item at a time (step 9). No transfer history yet (step 9).
- `TransferService` cannot be started from the background (Android 12+); a link formed while the app is in the background has no notification.
- 4-digit pairing code (see step 6 notes); `ShortCode.DIGITS` can be raised.
- Brief white window flash before a dark theme is read (AppCompat Light window theme). Polish step.
- Per-ABI APKs may differ (Compose graphics-path native lib). The armeabi-v7a oddity on the N981B was not investigated (user's choice).
- ckb/fa texts need native review (Sorani looked fine on device so far).
- Home Send/Receive cards are still non-interactive placeholders (the real entry is "Nearby phones").
- Artifacts use free-plan storage (500 MB): retention 7 days.

## 7. Open questions and waiting on the user
- ❓ CI result of 0.8.0 and the two-phone result: small app, big multi-split app, install confirmation, "install unknown apps" card, same-version case,
  cancel, signature conflict (send Kurd-Share to the other phone), staged file cleanup.
- ⏸ Strongly recommended: create keystore (`scripts/make-keystore.sh`) + 4 Secrets so updates install over each other (also needed to test installing Kurd-Share itself without a signature conflict).

## 8. Exact next step
Prompt for the next chat: "ok, مرحله ۹" (attach latest ZIP; give CI result + two-phone result of sending and installing apps).
Step 9 plan (multi-file queue, resume, history): ASK FIRST (max 5): (a) queue = pick several files/apps at once and send one after another (receiver accepts the whole batch once, or each file?);
(b) resume: restart from the already-received bytes after a break (needs a partial file the receiver keeps + an offset in OFFER/ACCEPT + verifying with the hash of the whole file;
keep partials for how long?); (c) history storage: Room vs a small JSON file; extends Backup format to version 2 (keep reading version 1); (d) what history shows (name, size, direction, time, result;
never store the other phone's name/address?); (e) auto-retry on network loss. Then: batch protocol (BATCH/ITEM messages or sequential OFFERs with a batch id), pure TransferQueue + resume logic tested on the JDK,
History screen with the shared states, Backup/Restore v2, update ManifestPermissionsTest and the Manual via manual-src.

## 9. Changelog (short)
- 0.8.0: send installed apps (base + all splits in a .kurdapp), receiver card + Install via PackageInstaller with Android's confirmation, strict bundle validation, 167 JVM-run tests.
- 0.7.2: FIX connect (do not stop discovery before connect; found from real-device logs), retry once, auto re-search, stable state labels.
- 0.7.1: diagnostics patch: Nearby section in report, Readiness/peer-status logging, Wi-Fi Direct channel generation race fix.
- 0.7.0: file transfer (OFFER/ACCEPT/DATA/DONE/RESULT/CANCEL, SHA-256, confirm every file), Downloads/KurdShare, NearbyHub + foreground service + notification, FileNames sanitizer, 117 JVM-run tests.
- 0.6.0: connect + secure pairing (4-digit code comparison, ECDH P-256 + HKDF + AES-256-GCM), LinkController, LinkPanel, INTERNET permission.
- 0.5.0: Wi-Fi Direct discovery screen, permissions per Android version, blocker cards, manifest guard test.
- 0.4.0: AppLog + rotating file, crash recorder, diagnostics screen (copy/share report), backup/restore JSON via SAF, tests.
- 0.3.0: navigation, shared UI/state components, real Settings and About screens, accessibility, NavigatorTest.
- 0.2.0: 5 themes (HSL), in-app language + RTL/LTR, Vazirmatn font, DataStore theme, new tests.
- 0.1.1: Manual.html + generator sources.  0.1.0: skeleton, CI, signing via secrets, 3 languages, icon, i18n test.
