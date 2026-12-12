# ECLIPSE — Your Gaming Universe

ECLIPSE is a controller-first gaming frontend for Android handhelds (AYN Odin 3, AYN Thor and similar). It is a native Android app written in Kotlin with Jetpack Compose.

This is the **ground-up native rebuild (12.x)**. The previous web-based ECLIPSE (11.4) is preserved unchanged on the `legacy/web-11.4` branch.

## Status

Each feature is labelled honestly:

- **Implemented**: the code exists and is wired into the app.
- **Build-tested**: compiles; unit and screenshot tests pass in CI.
- **Device-tested**: confirmed on a real handheld.

| Feature | Status |
| --- | --- |
| Cosmic design system, light / dark / system-default modes, accent colours | Implemented, build-tested |
| Boot animation (skippable, can be turned off) | Implemented, build-tested |
| Dashboard Engine with presets: **ECLIPSE Original**, **Pocket** | Implemented, build-tested |
| Systems-first Home (only systems with games, reorder, hide, row/grid with L3) | Implemented, build-tested |
| System environments with game list and details | Implemented, build-tested |
| ROM folder scanning (Storage Access Framework, no storage permission) into a Room database | Implemented, unit-tested; **not device-tested** |
| Game launch into emulators (Android `ACTION_VIEW` with a read grant, per-game emulator choice) | Implemented; **every emulator profile is marked untested** until verified on a device |
| Recently played / Continue playing (games launched from ECLIPSE) | Implemented |
| Favourites, global search, game details | Implemented |
| Theme Studio (dashboard preset, accent, appearance) | Implemented, build-tested |
| Settings (Appearance, Home & systems, Library, Controls, About) | Implemented |
| Controller input (D-pad/stick move, A confirm, B back, START settings, Y search, L3 layout) | Implemented; **not device-tested** |
| Scrapers (ScreenScraper, SteamGridDB), artwork cache | Planned (next milestone) |
| More dashboard presets, Controller Hub, Thor dual-screen, Quick Control Center, Achievement Center, Entertainment Center, optional assistant | Planned |

## Install the preview

Every push builds an APK and puts it on the repo's **Releases** page under **ECLIPSE Preview (nightly)**.
Download `ECLIPSE-Preview.apk` on the handheld and open it. It installs as a separate app called
"ECLIPSE Preview" (package `com.eclipse.launcher.preview`), so the older ECLIPSE app and its data stay untouched.
Preview builds are signed with a development key that lives in this repo (`app/eclipse-dev.keystore`) so each
nightly updates the previous one. That key is not for real releases.

## Privacy

- The library and settings stay on the device; Android cloud backup is disabled for app data.
- No analytics or telemetry.
- ECLIPSE never copies, moves or changes your game files.
- Online features (scrapers) will be optional, and will use credentials you enter yourself, stored encrypted on the device.

ECLIPSE does not include games, BIOS files or emulators.

## Building

Requirements: JDK 17 and the Android SDK (platform 35).

```bash
./gradlew :app:assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest      # unit tests
./gradlew :app:testDebugUnitTest -Proborazzi.test.record=true   # also renders screenshots to app/build/shots/
```

GitHub Actions (`.github/workflows/android.yml`) runs the tests, renders the screenshots, and uploads a debug APK on every push.

## Architecture

```
app/src/main/java/com/eclipse/launcher/
  EclipseApp.kt            shared services (database, settings, library, launcher)
  MainActivity.kt          navigation + controller key mapping
  core/design/             theme tokens, focus cards, cosmic background, system artwork
  core/data/               Room database (versioned; migrations only, never destructive)
  core/settings/           DataStore settings
  core/library/            system catalog, title cleaning, folder scanner
  core/launch/             emulator profiles and game launching
  core/input/              controller mapping (future Controller Hub edits this)
  feature/dashboard/       Dashboard Engine + presets (presentation only)
  feature/system|game|settings|boot/
```

All dashboard presets receive the same `DashboardState` and `DashboardActions`, so switching presets never touches user data. To add a preset, implement `DashboardPreset` and register it in `Dashboards`.
