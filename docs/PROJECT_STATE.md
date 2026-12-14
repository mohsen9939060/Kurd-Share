# PROJECT_STATE - Kurd-Share

> Read this file first in any new chat. It is the single source of truth.

## 1. Summary
- Kurd-Share: send files and apps (APK) between Android phones with Wi-Fi Direct. Private, offline, personal use.
- Current version: **0.7.2** (step 7 done + connection fix) | Date: 2026-12-13
- CI GREEN and device-tested up to 0.5.0: discovery works between Samsung Galaxy Note 20 5G (N981B) and POCO X6 Pro (arm64-v8a APK).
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
- `.../core/backup/` (BackupCodec, BackupFileIo, BackupFileName); `.../core/wifidirect/` (WifiDirectPermissions, DiscoveryReadiness, PeerDevice/PeerMapper/DiscoveryError/WifiDirectState/P2pConnection, WifiDirectController, LinkController); `.../core/pairing/` (LinkModel, Hkdf, HandshakeCrypto, SecureCodec, FrameIO, SecureChannel, PairingProtocol); `.../core/transfer/` (TransferModel, TransferWire, FileNames, SpeedMeter, StorageSpace, NearbyActivity, TransferSession); `.../data/files/` (UriFileSource, DownloadsSinks); `.../nearby/` (NearbyHub, TransferCoordinator, TransferService, TransferNotification); `.../data/settings/SettingsRepository.kt`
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
- ✅ 7 File transfer core (0.7.0) - awaiting CI + TWO-PHONE test of connect + transfer
- ⏳ 8 App (APK) sending + install guide
- ⏳ 9 Multi-file queue, resume, history (extend backup format with history)
- ⏳ 10 Unit tests in CI + polish (1.0.0)
- ⏳ 11 (optional) hotspot fallback / browser receive

## 6. Known bugs and technical debt
- 0.6.0 and 0.7.0 Android layers not compiled yet (Kotlin syntax check: 0 syntax errors; the pure parts compile and pass on JDK 21).
  Risk spots if CI is red: `LinkController` (`synchronized` + `return`, `WifiP2pConfig().apply { wps.setup }`), `TransferService` (`ServiceCompat`),
  `TransferNotification` (`NotificationChannelCompat`, `setForegroundServiceBehavior`), `DownloadsSinks` (`MediaStore`, `@RequiresApi`),
  `TransferPanel`/`DiscoveryScreen` (`LinearProgressIndicator(progress = {})`, launchers), `LocalLifecycleOwner` import, manifest `usesPermissionFlags`.
- The connect/invitation flow (0.6.0) and the whole transfer path (0.7.0) have NEVER run on real phones. Unknowns: invitation UX on Samsung/Xiaomi,
  decline is not detectable (TIMEOUT after 45 s), TCP over the p2p interface, MediaStore insert on vendor ROMs, foreground-service start rules,
  notification channel behaviour, real throughput (a 200 MB+ file is in the test checklist), Doze/battery managers with the screen off.
- No resume of interrupted transfers, one file at a time (step 9). No transfer history yet (step 9).
- `TransferService` cannot be started from the background (Android 12+); a link formed while the app is in the background has no notification.
- 4-digit pairing code (see step 6 notes); `ShortCode.DIGITS` can be raised.
- Brief white window flash before a dark theme is read (AppCompat Light window theme). Polish step.
- Per-ABI APKs may differ (Compose graphics-path native lib). The armeabi-v7a oddity on the N981B was not investigated (user's choice).
- ckb/fa texts need native review (Sorani looked fine on device so far).
- Home Send/Receive cards are still non-interactive placeholders (the real entry is "Nearby phones").
- Artifacts use free-plan storage (500 MB): retention 7 days.

## 7. Open questions and waiting on the user
- 🟠 CONNECTION BUG (found from the user's 0.7.1 reports of BOTH phones, Samsung N981B Android 11 + Xiaomi 2311DRK48G Android 16): discovery works,
  but Connect failed at once with `code=0` and the peer list was emptied. Root cause (strong evidence, not yet confirmed on a phone): we called
  `stopPeerDiscovery()` before `connect()`; that clears Android's peer list and connect() then fails with ERROR. FIXED in 0.7.2.
  WAITING FOR: two-phone test of 0.7.2 - does the invitation now appear on the other phone, do both show the same 4-digit code, "Securely connected",
  then a file transfer (small + big, speed). If connect still fails send both diagnostics reports again (log shows `Connect requested`,
  `Connection request sent`, then `Peers updated: n (INVITED=1 ...)` if the invitation went out).
- ❓ CI result of 0.7.x. (The user's APKs already built, so CI compiled 0.7.1 - treat 0.7.0/0.7.1 Android layer as compiling; 0.7.2 not yet.)
- ⏸ Strongly recommended: create keystore (`scripts/make-keystore.sh`) + 4 Secrets so updates install over each other.

## 8. Exact next step
FIRST fix the connection problem above (do not start step 8 until two phones connect and transfer a file). Prompt for the next chat: "ok, مرحله ۸" (attach latest ZIP; give CI result + two-phone result of connect and file transfer, incl. speed).
Step 8 plan (send apps/APK + install guide): ASK FIRST (max 5): (a) how to list apps: `<queries>` with the launcher intent (no QUERY_ALL_PACKAGES needed
on Android 11+); (b) apps with split APKs (most Play apps are bundles): send only single-APK apps, or zip all splits and install with PackageInstaller sessions;
(c) install flow on the receiver: system installer via FileProvider + ACTION_VIEW (needs "install unknown apps" permission REQUEST_INSTALL_PACKAGES,
per-app toggle on Android 8+) vs PackageInstaller session; (d) whether to show app size/version/signature info and warn about re-sharing paid/licensed apps.
Then: installed-apps screen (icons, names, sizes), APK extraction from `ApplicationInfo.sourceDir` (+ `splitSourceDirs`), reuse `TransferSession`
(add a message/field for "this is an app package": name + package + versionCode), receiver saves into Downloads/KurdShare and offers "Install",
install guide cards, version/signature display. Update ManifestPermissionsTest on purpose. Keep pure logic JDK-testable. Update the Manual via manual-src.

## 9. Changelog (short)
- 0.7.2: FIX connect (do not stop discovery before connect; found from real-device logs), retry once, auto re-search, stable state labels.
- 0.7.1: diagnostics patch: Nearby section in report, Readiness/peer-status logging, Wi-Fi Direct channel generation race fix.
- 0.7.0: file transfer (OFFER/ACCEPT/DATA/DONE/RESULT/CANCEL, SHA-256, confirm every file), Downloads/KurdShare, NearbyHub + foreground service + notification, FileNames sanitizer, 117 JVM-run tests.
- 0.6.0: connect + secure pairing (4-digit code comparison, ECDH P-256 + HKDF + AES-256-GCM), LinkController, LinkPanel, INTERNET permission.
- 0.5.0: Wi-Fi Direct discovery screen, permissions per Android version, blocker cards, manifest guard test.
- 0.4.0: AppLog + rotating file, crash recorder, diagnostics screen (copy/share report), backup/restore JSON via SAF, tests.
- 0.3.0: navigation, shared UI/state components, real Settings and About screens, accessibility, NavigatorTest.
- 0.2.0: 5 themes (HSL), in-app language + RTL/LTR, Vazirmatn font, DataStore theme, new tests.
- 0.1.1: Manual.html + generator sources.  0.1.0: skeleton, CI, signing via secrets, 3 languages, icon, i18n test.
