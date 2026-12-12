# Changelog

Format: [SemVer](https://semver.org). Newest first.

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
