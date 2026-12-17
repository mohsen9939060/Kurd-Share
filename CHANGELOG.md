# Changelog

Format: [SemVer](https://semver.org). Newest first.

## 0.8.0 - 2026-12-17
### Added
- Send installed apps: `AppCatalog` (user-installed apps with a launcher icon, no system apps; via `<queries>`, no QUERY_ALL_PACKAGES),
  `AppPickerScreen` (icons, version, size, search, confirmation with a licensing reminder), `AppBundler` (base APK + ALL splits packed into one
  `.kurdapp`: an uncompressed zip with `kurdshare-app.properties` first), staged in cache and deleted after the transfer / on disconnect / at app start.
- Receive and install: `ReceivedAppPanel` (name, version, size, package, new/update/same/older, CPU warning, "unverified" note, Install button),
  `AppInstaller` (PackageInstaller session, MODE_FULL_INSTALL, user confirmation always required), `InstallResultReceiver`, `InstallCoordinator`
  (state, 90 s result timeout), "install unknown apps" permission card, 8 install failure messages.
- `core/appbundle` (pure JVM): `BundleManifest`, `ManifestCodec` (Properties, strict validation), `AppBundle` (write/read, every entry declared, exact sizes,
  no extras/missing/duplicates, manifest first), `Compatibility` (ABI from split names, version advice), `InstallFailure` mapping.
- `FileSink.location()` and `TransferState.Completed.savedUri` (where the received file is) for the installer.
- Manifest: REQUEST_INSTALL_PACKAGES, `<queries>` launcher intent, private `InstallResultReceiver`. ManifestPermissionsTest updated on purpose.
- Tests: `AppBundleTest` (incl. hostile zips), `CompatibilityTest`, `AppBundleTransferTest` (a bundle through the real encrypted transfer). 146 + 21 JVM-run tests pass.
### Notes
- 0.7.2 verified on two real phones (connect, invitation, code, file transfer, good speed). 0.8.0 is NOT yet run on a phone.

## 0.7.2 - 2026-12-13
### Fixed
- **Connect never worked (0.6.0 - 0.7.1).** Real-device reports from BOTH phones (Samsung N981B Android 11, Xiaomi Android 16): discovery fine
  (`Peers updated: 1 (AVAILABLE=1)`), then `Connect requested` -> `Connection request failed: code=0` within 14-34 ms and the peer list emptied
  (`Peers updated: 0`). Cause: `LinkController.connect()` called `stopDiscovery()` right before `connect()`; stopping discovery clears Android's peer
  list, so `connect()` could not find the target and answered ERROR immediately. `connect()` now runs WITHOUT stopping discovery (Android stops it itself).
- One automatic retry (after 0.8 s) for transient connect failures (ERROR / BUSY).
- After a connection attempt ends (failed, cancelled, disconnected) discovery restarts automatically, so the list is not left empty.
- R8 scrambled class names in logs/reports (`Link: l`): link/transfer states now use stable labels (`LinkState.label()`, `TransferState.label()`), without names or codes.
- Test: `StateLabelsTest` (124 JVM-run tests pass).

## 0.7.1 - 2026-12-13
### Fixed / Added (diagnostics patch)
- Real-device report (Galaxy Note 20 5G, Android 11): phones did not connect; log showed the nearby screen starting/stopping 3 times in 6 s,
  no "Discovery started" and no connect attempt. Cause not provable from that log, so the build now explains itself.
- `NearbyDiagnostics`: a "Nearby phones" section in the diagnostics screen and report (Wi-Fi Direct supported, Wi-Fi switch, P2P state,
  permission, Location switch, Readiness, Discovery, peers seen, group formed, link and transfer state names). Facts only.
- `SystemChecks` shared by the screen and diagnostics; log line `Readiness: X (permission=, location=, p2p=)` on every change.
- Logging: "Discovery requested", `Peers updated: n (AVAILABLE=a, INVITED=i, ...)` (statuses only), connection-changed broadcasts.
- Fixed a latent race: a late "channel disconnected" callback of an OLD Wi-Fi Direct channel could null out the NEW channel (channel generation counter).
  The misleading warning caused by our own `close()` is gone.
- `DiagnosticsReport.build(..., sections)` + test.

## 0.7.0 - 2026-12-11
### Added
- File transfer over the secure channel: `TransferSession` (OFFER / ACCEPT|DECLINE / DATA 64 KB / DONE+SHA-256 / RESULT / CANCEL),
  one transfer at a time in either direction, receiver confirms every file (60 s timeout = decline), cancel from both sides,
  speed and ETA (`SpeedMeter`), stall watchdog (30 s), decline reasons (busy, no space, storage).
- Safety: sender-controlled file names are sanitized (`FileNames`), type guessed from the receiver's own extension reading,
  free-space check with a 50 MB reserve, partial/corrupt files are discarded (MediaStore pending item / hidden `.part` file).
- Android IO: `UriFileSource` (system file picker), `DownloadsSinkFactory` -> `MediaStoreSink` (Android 10+, no permission, Downloads/KurdShare with
  fallback to Downloads) and `LegacyDownloadsSink` (Android 9 and older, WRITE_EXTERNAL_STORAGE asked when accepting).
- `NearbyHub` (process-wide owner of Wi-Fi Direct, link and transfers), `TransferCoordinator`, foreground service `TransferService`
  (type connectedDevice) with ongoing notification (progress, Disconnect action), notification permission card (Android 13+).
- UI: `TransferPanel` (send, incoming offer, progress, result, errors), Disconnect button; Back leaves the screen but keeps a connected link.
- Tests: `TransferSessionTest` (24 scenarios over real sockets), file names, wire format, speed, progress, activity summary, storage space.
### Changed
- The link/transfer state moved from the ViewModel to `NearbyHub`; leaving the screen while still setting up a connection cancels it.
- After pairing the socket has no read timeout (keep-alive on). Manifest: FOREGROUND_SERVICE(+CONNECTED_DEVICE), POST_NOTIFICATIONS,
  WRITE_EXTERNAL_STORAGE (maxSdk 28), TransferService.

## 0.6.0 - 2026-12-10
### Added
- Connect + secure pairing: "Connect" button per available phone, `LinkController` (Wi-Fi Direct group, TCP socket,
  key exchange, code confirmation), `LinkPanel` UI (7 states, 12 error messages), Back cancels a running connection.
- `core/pairing` (pure JVM, no Android): `Hkdf` (RFC 5869), `HandshakeCrypto` (ephemeral ECDH P-256, transcript, 4-digit code,
  per-direction keys), `SecureCodec` (AES-256-GCM, strict counters: replay/reorder/tamper rejected), `FrameIO`, `SecureChannel`,
  `PairingProtocol` (HELLO v1, confirm/reject), `LinkState`/`LinkError`.
- `WifiDirectController`: connect, cancelConnect, removeGroup, connection info and peer name.
- INTERNET permission (normal, no dialog) for the TCP socket between the two phones only.
- Tests: HKDF vectors, handshake, codec, framing, full protocol over real loopback sockets, error mapping.
### Changed
- ManifestPermissionsTest now expects INTERNET (on purpose). Socket errors are logged without stack traces (they can contain addresses).

## 0.5.0 - 2026-12-10
### Added
- Nearby phones screen (Home > Search for phones): Wi-Fi Direct discovery with live peer list and status tags.
- `WifiDirectController` (WifiP2pManager wrapper: channel, receiver, discovery, peers, this-device name).
- Pure, tested logic: `WifiDirectPermissions` (permission per Android version), `DiscoveryReadiness` (blocker order),
  `PeerMapper` (dedupe, sort), error/status mapping.
- One card per blocker: unsupported, permission (with rationale and "open app settings" after permanent denial),
  Location off (Android 12 and older), Wi-Fi off. Re-checked automatically on resume.
- Manifest: ACCESS_WIFI_STATE, CHANGE_WIFI_STATE, ACCESS_FINE_LOCATION (maxSdkVersion 32), NEARBY_WIFI_DEVICES (neverForLocation),
  optional wifi.direct / location features.
- Tests: permissions, readiness, peer mapping, and a manifest guard test.
### Changed
- Home has a new "Nearby phones" card. Peer names and addresses are never logged (only counts).

## 0.4.0 - 2026-12-10
### Added
- Logging: `AppLog` (logcat + rotating private file, written on a background thread), `LogFileStore`, `LogFormatter`.
- Crash recording: `CrashReporter` (uncaught-exception handler) + `CrashStore`; `KurdShareApplication` starts both.
- Diagnostics screen (Settings > Diagnostics): app/device facts, last crash, recent log, copy/share one text report.
- Backup/Restore (Settings > Data): versioned JSON file (theme + language) through the system file picker (no permissions).
  `BackupCodec`, `BackupFileIo`, `BackupViewModel`, clear error messages for bad files.
- Shared `ActionCard` and `StatusBanner` components.
- Tests: LogFormatter, LogFileStore (rotation), CrashStore, DiagnosticsReport, BackupCodec (all failure modes).
### Changed
- "UI states preview" moved under Diagnostics; Settings now has Data / More sections.
- Test-only dependency `org.json:json` (real JSON on the JVM). Not shipped in the APK.
- Settings save failures are now logged instead of silently ignored.

## 0.3.0 - 2026-12-09
### Added
- Navigation: `Destination`, saveable `Navigator` (back stack survives language change / process death), `AppNavHost`,
  system back handling. Screens: Home, Settings, About, UI states preview.
- Shared UI: `ScreenScaffold` (insets, top bar, 640dp max width), `AppCard`, `NavRow`, `FeatureCard`, `Tag`,
  `SectionTitle`, `LoadingState`, `EmptyState`, `ErrorState`, `UiState`, `UiStateHost`.
- Accessibility: headings, live regions for loading/error, 48dp targets, merged card semantics, mirrored back arrow.
- Real Settings screen (appearance + live theme preview + links), About screen (version from BuildConfig, privacy, licenses).
- Tests: `NavigatorTest`, placeholder-parity check in `StringResourcesTest`.
### Changed
- Home screen is now real (Send/Receive "coming soon", empty recent transfers). Appearance card moved to Settings.
- Dependencies: material-icons-core; `buildConfig` enabled. Manual updated.

## 0.2.0 - 2026-12-09
### Added
- Design system: 5 themes (Sun, Sky, Mint = light; Calm night = dark; Flag = custom), all colors in HSL in
  `ColorTokens.kt`, mapped to Material 3 (`AppPalette`, `ThemeId`). Default theme follows system dark mode.
- In-app language switch (fa, ckb, en, phone language) via AppCompat per-app locales; automatic RTL/LTR.
- Bundled Vazirmatn font (Regular, Bold; SIL OFL in `docs/licenses/`), covers Persian and Sorani letters.
- Theme persistence with DataStore (`SettingsRepository`, `SettingsViewModel`).
- Temporary "Appearance" card + preview on the home screen (48dp targets, radio semantics).
- `locales_config.xml` for Android 13+ system per-app language settings.
- Tests: WCAG contrast for all themes, theme ids, language mapping, locales_config sync.
### Changed
- `MainActivity` extends `AppCompatActivity`; window theme is AppCompat-based.
- Manual updated (what's new, settings, tests, troubleshooting, structure, roadmap).
- Dependencies: appcompat 1.7.0, datastore-preferences 1.1.1.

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
