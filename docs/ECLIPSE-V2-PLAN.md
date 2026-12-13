# ECLIPSE v2: layout, dual screen and console identity — plan

Status: plan only. Nothing in this document is built yet unless it says "exists today".
Stack: Kotlin 2.0, Jetpack Compose, Room, DataStore, Coil (see `app/build.gradle.kts`).

## 0. What exists today (checked in the code, Dec 2026)

| Area | Today | File |
|---|---|---|
| One activity, one display | `MainActivity` + `EclipseNav` (Compose Navigation). No `DisplayManager` or `Presentation` code anywhere. | `MainActivity.kt` |
| State | `AppViewModel` (activity-scoped) combines Room flows + DataStore into `DashboardState`. | `feature/AppViewModel.kt` |
| Home styles | 5 presets behind `DashboardPreset`: Original, Cinema, Blocks, Simple, Pocket. | `feature/dashboard/*` |
| Dock | 5 fixed shortcuts + up to 8 pinned apps, Original style only. | `EclipseOriginalDashboard.kt` |
| Recently played | Mixed into the hero and into Cinema's main strip. | `CinemaDashboard.kt:73` |
| Cinema bug | Confirmed: line 73 merges recent + added + favorites from **every** system into one strip before the systems. | `CinemaDashboard.kt:73-75` |
| System intro | One generic "line of light" for every system (~1 s). | `feature/system/SystemIntro.kt` |
| System art | Pack download (Daijishō packs) or own picture; otherwise a colour gradient + name. | `core/art/SystemArt.kt`, `HomeKit.kt` |
| Game art | Libretro, SteamGridDB, ScreenScraper in user order; picker for cover/background/logo. | `core/art/CoverArt.kt`, `ArtPickerScreen.kt` |
| Play sessions | Start time saved on launch, counted on `onResume`. | `AppViewModel.kt:211` |

## 1. Screen and component hierarchy (target)

```
EclipseApp (Application)
 └─ HomeStore  ← NEW app-scoped state, shared by every display
MainActivity (top / only display)
 └─ EclipseNav
     ├─ boot → BootScreen
     ├─ home → HomeScreen(layout = Single | DualTop)
     │    ├─ HeroBanner        full-bleed art, scrim, logo/title/meta, "Edit banner art"
     │    ├─ StatusPills       time top-left; battery + Wi-Fi top-right; auto-hide
     │    ├─ WidgetStrip       (single screen only) Recently Played, … collapsible
     │    ├─ PagedGrid         systems or folders, 5×2 per page, "+" tile
     │    ├─ Dock              5 user slots (+ add/pin flow)
     │    └─ PromptBar         A Open · X Customize banner · Y Filter · SELECT Sort · START Theme Studio
     ├─ system/{id} → SystemScreen  tabs ALL / FAVORITES / RECENT / SEARCH (L1/R1), cover grid, context menu
     ├─ art/…, game/…, search, settings, themes, systemart, entertainment (exist today)
     └─ layout → LayoutStudio (NEW: widgets, banner height, grid size, scrim slider)
HubActivity (bottom display, NEW, only when a second display exists)
 └─ HubScreen(mode = Browse | NowPlaying)
      ├─ Browse:     PagedGrid + WidgetStrip + Dock + PromptBar
      └─ NowPlaying: game art, session time, quick actions, Dock
SystemBoot (NEW): one BootTransition per main system, played between Home and SystemScreen
```

Every dashboard preset keeps working: presets render `HomeScreen` regions differently, they don't own data.

## 2. State management

- **Move shared state out of the activity.** `AppViewModel` is tied to `MainActivity`; a second activity can't see it.
  New `HomeStore` lives in `EclipseApp` and exposes `StateFlow`s:
  - `library`: systems, counts, faces, games (from Room, as today)
  - `focus`: the focused system or game (both screens follow it: bottom screen moves focus, top screen shows it)
  - `layout`: banner height, grid rows/cols, widget list, dock slots, scrim, fit modes (DataStore)
  - `nowPlaying`: the game running, start time, emulator package (from the play session already saved today)
  - `displays`: `Single` or `Dual(topId, bottomId, swapped)`
- `AppViewModel` and the new `HubViewModel` become thin wrappers over `HomeStore`.
- Actions (`openSystem`, `launch`, `pin`, `setFocus`, …) go through one `HomeActions` class so either screen can trigger them.
- Gamepad input: whichever activity has input focus maps keys to `UiAction` (exists today) and sends them to `HomeStore`.

Storage (no user data is ever reset):
- Widgets and dock slots: DataStore, JSON lists (`widgets`, `dock_slots`), versioned with the existing `schema_version`.
- Per-item art overrides: games already have `heroPath` / `logoPath` / `coverPath` in Room; systems get `systemart/<id>-banner.*` and `<id>-logo.*` files next to today's system art, plus a per-slot fit mode.

## 3. Dual-screen rendering flow

```
DisplayManager.registerDisplayListener ─▶ HomeStore.displays
         │
 Single  │  Dual
   ▼     ▼
MainActivity shows   MainActivity (top) shows HeroBanner only (showcase)
the stacked layout   + starts HubActivity on the bottom display:
                       ActivityOptions.makeBasic().setLaunchDisplayId(bottomId)
Game launch (dual):
  emulator intent ─ setLaunchDisplayId(topId)
  HubActivity → NowPlaying, unless the emulator uses both screens itself
  (melonDS, Azahar and other DS/3DS emulators) → HubActivity steps aside.
L3 + R3: swap roles → relaunch each activity on the other display id.
```

Why an activity and not `Presentation`: a `Presentation` is a dialog owned by `MainActivity`, so it disappears as
soon as a game takes the top screen. That would make "Now Playing" impossible. A second activity on the bottom
display keeps running. `Presentation` stays as the fallback if the device refuses to start activities on the second display.

**Not verified on hardware.** We don't know yet how the AYN Thor reports its bottom screen (display id, flags,
whether third-party apps may launch on it, how touch and gamepad focus move between screens). Before building on
that, milestone 3 ships a small **Display check** page in Settings that lists every display and tries the launch,
so it can be tested on a Thor. Until then nothing is called "Thor-tested".

## 4. Single-screen layout

- Top 40–45 %: HeroBanner with pills and scrim. A toggle (and R3) collapses it to ~25 % for more grid room.
- Middle: WidgetStrip (collapsible), then a 2-row paged grid (D-pad left/right turns pages, L2/R2 jump pages).
- Bottom: 5-slot dock with padding above the PromptBar.
- Focus paths are fixed: Widgets ↕ Grid ↕ Dock; left/right never jumps between regions.

## 5. Widgets

- `WidgetSpec(type, size: S/M/L, slot, visible)`. First type: **Recently Played** (last 10, any system).
- Focusing an item updates `focus`, so the HeroBanner shows it; A launches; X opens Edit banner art.
- Recently played is removed from every main grid and from Cinema's strip.
- Layout Studio: add, move (D-pad), resize, hide. Later types (clock, playtime, now playing) use the same spec.

## 6. Art

- Fit modes per slot: `FILL` (crop to fill), `FIT` (whole picture, blurred fill behind), `CROP` (fill, anchored left — good for packs with the logo on the left).
- **Edit banner art** on every system and game: X on a tile, or long-press → picker with Banner / Logo / Cover tabs,
  sources: device, SteamGridDB (heroes, logos), ScreenScraper (fanart, wheel), libretro (snaps), installed pack.
- **Default system art** (no pack): drawn in the app, no logos — each system gets a card in its own colours with a
  simple outline of its hardware (handheld, clamshell, cube, tower, cartridge console…), name and game count.

## 7. Platforms and entertainment

- **PS Vita**: system exists; check Vita3K's launch command in `assets/emulators`.
- **Steam**: a "Steam" platform tile that holds Steam Link and the Steam app (streaming only; no Steam games run natively on Android).
- **PlayStation / Xbox Remote Play**: a "Remote Play" tile listing installed apps (PS Remote Play, chiaki-ng, Xbox).
- Media apps stay out of game counts: Watch page, or pinned to the dock with the same tile style.

## 8. Konsoru-style identity layer

- `BootTransition` per main system, 1–2 s, any button skips. Original motion only, inspired by each console's
  feel, **without** console logos, real boot sounds or system fonts (those belong to Nintendo, Sony, Sega, Microsoft):
  GameCube falling cubes · PS2 rising towers in blue fog · Wii soft white rings · Switch two halves snapping
  together · PSP/PS3 light wave · DS/3DS split screens · Dreamcast orange spiral of dots · Vita bubbles ·
  N64 four coloured cubes · Game Boy name scrolling down · GBA light band · Genesis/Saturn metal sweep ·
  Xbox green glow · others: today's line of light.
- Sounds: short original tones made in the app (like today's UI sounds), optional ambient loop per system, off by default.
- Theme Studio: System intros on/off, **Fast boot** (skip all splashes), sounds on/off.

## 9. Launch flicker and polish

- Launch emulators behind a black fade overlay with `ActivityOptions.makeCustomAnimation` (fade), so no half-drawn frames.
- Setup: helper text in its own row so it can't overlap the lists.
- Colour swatches: checkmark centred inside the swatch.
- Theme Studio: scrim / contrast slider (0–80 %) used by every banner.

## 10. Milestones (each one: build, CI tests, APK, then device test by Gabe)

1. **Console identity**: boot transitions for the main systems, Fast boot toggle, new default system art.
2. **New Home layout (single screen)**: HomeStore, HeroBanner + pills + scrim, paged 5×2 grid, 5-slot dock, prompt bar, banner collapse, Cinema fix.
3. **Display check + dual screen**: Display check page, HubActivity on the bottom screen, focus sync, L3+R3 swap.
4. **Now Playing + launch polish**: companion mode, DS/3DS emulator exception, fade launch.
5. **Widgets + Layout Studio**: Recently Played widget, scrim slider, setup/swatch fixes.
6. **Art + platforms**: fit modes, Edit banner art everywhere, Steam and Remote Play tiles, Vita check.

Status words used in every report: Implemented · Build-tested · Emulator-tested · Device-tested.
