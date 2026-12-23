# Changelog

All notable changes to this project are documented here.
Format based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
versioning follows [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

Toolchain and library bump after the API 36 compliance release (#14). No user-visible change.

### Changed

- Gradle 8.13 → 9.7.1, AGP 8.9.1 → 9.4.1 (built-in Kotlin: the `org.jetbrains.kotlin.android` plugin is gone and `kotlinOptions` became `kotlin.compilerOptions`), Kotlin 2.1.0 → 2.4.20, KSP → 2.3.12.
- `compileSdk` 36 → 37: required by Compose 1.12 and Lifecycle 2.11. `targetSdk` stays at 36, so runtime behavior is unchanged.
- Compose BOM 2026.09.00 (Material3 1.4.0), Room 2.8.5, Hilt 2.60.1, Lifecycle 2.11.0, Navigation 2.10.1, Activity Compose 1.13.0, Glance 1.2.0, DataStore 1.2.1, core-ktx 1.19.0, splashscreen 1.2.0, coroutines 1.11.0.
- `hiltViewModel()` now comes from `androidx.hilt:hilt-lifecycle-viewmodel-compose` (replaces `hilt-navigation-compose`, where it is deprecated).
- Test/tooling: Robolectric 4.17, MockK 1.14.11, Truth 1.4.5, Turbine 1.2.1, detekt 1.23.8. The migration test keeps `@Config(sdk = [34])`: dropping the pin is a separate change now that CI runs JDK 21, which Robolectric needs to sandbox SDK 36.

## [1.3.3] - 2026-09-18

Compliance release for Google Play's target API requirement. No user-visible change.

### Changed

- Target and compile against Android 16 (API 36). Required by Play to keep publishing updates after 2026-08-31.
- Android Gradle Plugin 8.7.3 → 8.9.1, the minimum version that supports API 36 without warnings.

## [1.3.2] - 2026-06-10

Maintenance release: code quality, architecture, and test coverage. No new
features and no user-visible behavior change, except the screening fixes noted
below. Bundles the work merged after 1.3.1 (PRs #5, #6, #7).

### Fixed
- Screening no longer hangs: `onScreenCall` I/O is capped with `withTimeoutOrNull` and fails open (allows the call) if a DB/contacts query stalls. (#5)
- `attemptThreshold` minimum raised from 1 to 2 to match the Settings slider (2..5). A threshold of 1 let every unknown caller through on its first attempt. (#5)
- DataStore reads degrade to defaults on `IOException` instead of crashing the reader. (#5)
- Blank/empty phone numbers (degenerate `tel:` URIs) are now treated as hidden — same path as a null number — instead of being queried and recorded as an empty string. (#7)

### Changed
- Room database upgraded to version 6: added indexes on `blocked_calls(timestamp)` and `schedules(enabled)` to remove table scans on the screening hot path. Migration 5→6 is tested. (#6)
- Domain layer is now Android/Room-free: `ScheduleChecker` depends on a pure `Schedule` model (with a `ScheduleEntity.toDomain()` mapper) instead of the Room entity and `android.util.Log`. (#7)
- `BlockingMode → label` mapping centralized in a single `BlockingMode.labelRes()` extension, replacing three duplicated `when` blocks (tile, widget, main screen). (#7)
- Internal cleanups: single `runBlocking` in the tile toggle, a shared `recordCall()` helper in the screening service, and extracted `CsvUtils`/`TimeUtils.daysBetween()` utilities. (#7)

### Added (internal — not shipped to users)
- CI now runs `lintDebug`, `assembleDebug`, and detekt (with baseline) so a broken build, lint regression, or static-analysis finding fails the pipeline. (#5, #6)
- `StringsParityTest` fails the build when locale keys desync from the base strings. (#6)
- Test coverage expanded: Room migration tests to v6, a ViewModel suite (Main/Log/Settings/PrivacyDashboard) with MockK, and unit tests for `ScheduleChecker` boundaries, `BlockingMode` round-trip, `CsvUtils`, and `TimeUtils` helpers. (#5, #6, #7)

## [1.3.1] - 2026-06-04

### Fixed
- Edge-to-edge on Android 15 (SDK 35) no longer triggers Play Console "deprecated window API" warnings. The 1.2.2 fix (upgrading `androidx.activity` to 1.10.1) **did not** resolve this: that library's `enableEdgeToEdge()` still calls `Window.setStatusBarColor` / `Window.setNavigationBarColor` and sets `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` internally (verified in 1.10.1 bytecode). Replaced `enableEdgeToEdge()` in `MainActivity` with `WindowCompat.setDecorFitsSystemWindows(window, false)`, which enables edge-to-edge without the deprecated calls. System-bar icon contrast is now managed in `WeyYaTheme` via `WindowInsetsControllerCompat` (`isAppearanceLight*Bars`), and cutout drawing is preserved by the `android:windowLayoutInDisplayCutoutMode` theme attribute. With `enableEdgeToEdge()` unreferenced, R8 strips the offending `EdgeToEdge` classes from the release bundle. No dependency changes.

## [1.3.0] - 2026-06-04

### Changed
- Default app language switched from Spanish to English. `values/` now holds the English strings; the Spanish translation moved to the new `values-es/`. Devices with no matching locale now fall back to English instead of Spanish. The other locales (`pt`, `hi`, `in`) are unchanged.
- README, release-notes documentation, and the bundled privacy policy (`docs/privacy-policy.html`) translated to English.

### Added
- New `dedication` string resource, localized in all five languages. Replaces the single hardcoded Spanish string previously in `SettingsScreen`.

### Removed
- Redundant `values-en/strings.xml`, now superseded by the English default in `values/`.

## [1.2.2] - 2026-06-04

### Fixed
- Updated `androidx.activity` 1.9.3 → 1.10.1. **Note:** this was intended to clear Play Console's deprecated-window-API warnings, but it did not — `enableEdgeToEdge()` still calls those APIs internally even in 1.10.1. The actual fix landed in 1.3.1.
- Removed redundant `android:statusBarColor` / `android:navigationBarColor` declarations from `Theme.WeyYa.Main` in `themes.xml`; transparent system bars are handled at runtime by `enableEdgeToEdge()`. No visual change — content already drew behind the bars and all screens handle insets via `WindowInsets.navigationBars`.

## [1.2.1] - 2026-05-02

### Fixed
- "Activar" button on the role request card no longer silently no-ops when `RoleManager.isRoleAvailable()` returns `false` (some OEMs / non-telephony devices) or when the user denies the system role dialog. After the first attempt, the button switches to "Open Settings" and opens the system default-apps screen so users can pick ¡Wey Ya! manually, with a fallback to the app details screen if needed. Role and settings launches are now wrapped in `try/catch` for `ActivityNotFoundException`.

### Added
- New strings `role_denied_hint` and `role_open_settings` in all five locales (es, en, pt, hi, in).

## [1.2.0] - 2026-04-23

### Added
- Dual-SIM support: each schedule can apply to a specific SIM or to both.
- Lazy `READ_PHONE_STATE` runtime permission request, shown only on dual-SIM devices when the user opens Settings.
- SIM chip UI in schedule list and edit dialog, labeled with the carrier name resolved live from `SubscriptionManager`.
- Read-only "orphan" SIM chip when a schedule references a slot that is no longer active (SIM removed or permission revoked), so the user can clear the restriction.
- `SimResolver` with four resolution strategies for mapping `Call.Details.accountHandle` to a SIM slot (API 30+ direct lookup, iccId/subId heuristics, single-SIM shortcut, phone-number fallback).
- 9 new unit tests covering dual-SIM schedule evaluation and the `simSlot` entity default.

### Changed
- `ScheduleChecker.isBlockingActive` now accepts an optional `callSimSlot` and implements three-state semantics: empty schedule list blocks 24/7, no applicable schedule for the incoming SIM leaves that SIM unrestricted, otherwise the usual time window check runs.
- Room database version 4 → 5: `schedules` table gains a nullable `simSlot INTEGER` column. Existing rows migrate to `null` (applies to every SIM), preserving current behavior on upgrade.

### Notes
- Mono-SIM devices see zero UI changes. The permission dialog is never shown when `activeModemCount <= 1`.

## [1.1.0] - 2026-04

### Added
- About section in Settings with GitHub Issues and Play Store links (uses `Intent(ACTION_VIEW)`, no INTERNET permission required).
- Portuguese, Hindi, and Indonesian translations.
- Release signing configuration (optional when keystore is absent, so debug builds keep working).
- GitHub Actions workflow running unit tests on every push.
- Privacy policy bundled with the app for Play Store compliance.

### Changed
- Mode selector tab text now wraps correctly on narrow screens.
- `CallScreeningService` skips non-incoming and VoIP calls early, avoiding unnecessary work.

### Fixed
- Contact email in privacy policy.

## [1.0.0] - Initial release

- Offline call blocker built on `CallScreeningService` (API 29+).
- Three blocking modes: off, unknown callers, all calls.
- Configurable schedules with multi-day support and midnight crossing.
- Whitelist, blocked-call log, urgency bypass (rapid repeat calls within a time window).
- Privacy Dashboard, Jetpack Glance widget, Quick Settings tile.
- Spanish and English UI.
- Zero internet access — no INTERNET permission declared.
