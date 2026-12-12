# ECLIPSE — Milestone 1 Repository Audit

Audit date: 2026-12-12. Read-only review; no application code was changed for this audit.

Verification levels used below: **Implemented** (code exists and is wired up) · **Build-tested** (web bundle compiles) · **Emulator-tested** · **Device-tested**. Nothing in this audit was emulator- or device-tested: this environment has no Android SDK, emulator, or handheld, and its network blocks ScreenScraper and SteamGridDB.

## 1. Which code is current

| Branch | Last commit | State |
| --- | --- | --- |
| `main` | 2026-11-17 | ECLIPSE 11.4.0. Missing the scraper, artwork, metadata, achievements, platform-suite and artwork-pack modules. |
| `feature/eclipse-original-rebuild` | 2026-11-29 | **54 commits ahead of `main`, 0 behind** (main is its direct ancestor). Holds all of the newest work. |
| 10 other branches | 2026-11-16/17 | Older redesign/release experiments. |

**Finding:** the spec says to work on `main`, but the newest ECLIPSE (ScreenScraper, SteamGridDB, RetroAchievements, unified system Home) only exists on `feature/eclipse-original-rebuild`. Because `main` has no commits of its own, the rebuild branch can be fast-forwarded into `main` with no conflicts and no lost work. This audit describes the rebuild branch unless stated otherwise.

## 2. Technology stack

- **Web app:** Vite 6 + plain JavaScript (no framework), built into `dist/`. Web build verified: `npm run build` succeeds (196 KB JS, 154 KB CSS).
- **Android shell:** Capacitor 7 (`com.eclipse.launcher`). The Android project is **generated in CI** (`.github/workflows/android-apk.yml`); the repo keeps only five custom Java plugins in `android-native/`, which the workflow copies in.
- **Storage:** browser `localStorage` (≈35 keys such as `eclipse-games`, `eclipse-favorites`, `eclipse-theme`), plus a JSON file in a user-picked folder via `FolderAccessPlugin.saveData/loadData`.
- **Tests:** none. CI only runs the web build.

## 3. Architecture

```
index.html
 └─ src/main.js (1,377 very long lines, ~130 KB) ← nearly all UI, state, navigation, library, settings
     ├─ src/experience.js        theme presets, accent, wallpaper, profiles, motion, JSON backup/restore
     ├─ src/controls.js          Control Center panel
     ├─ src/pegasus-ui.js/.css   slide-in navigation layer
     ├─ src/library-screenscraper.js   ScreenScraper provider
     ├─ src/library-artwork.js         SteamGridDB provider
     ├─ src/library-metadata.js        RAWG metadata provider
     └─ src/systems/
         ├─ system-config.js     system definitions
         ├─ boot-engine.js       per-system startup sequence
         ├─ platform-suite.js    platform identity/layouts
         ├─ artwork-pack.js      built-in system artwork
         └─ achievements.js      RetroAchievements client
            │  Capacitor bridge (registerPlugin)
            ▼
android-native/
  FolderAccessPlugin.java   SAF folder pick + recursive scan, installed apps, launchApp, launchGame, data file
  DisplayInfoPlugin.java    AndroidX WindowManager fold detection
  SystemControlsPlugin.java Wi-Fi/BT/DND/rotation settings shortcuts, volume panel, window brightness, battery
  LauncherSetupPlugin.java  default Home app request
  UpdateDownloadPlugin.java opens an external URL (release download)
```

The main structural problem is `main.js`: one huge file with HTML strings, state and logic mixed together. The six-preset Dashboard Engine requires splitting this into shared services (library, settings, input, display, launch) plus separate view modules first.

## 4. Feature status

| Feature | Status | Notes |
| --- | --- | --- |
| ECLIPSE name, app ID, icon | **Working (build)** | `appName: ECLIPSE`, adaptive icon in `android-native/`. |
| NeoStation branding | **Not found** | No "NeoStation" text or assets in source, CI or icons. Any NeoStation identity seen on a device is likely an old APK or a different package; needs device check. |
| Boot / startup sequence | **Partially working** | `boot-engine.js` + skippable console startup. Boot Designer settings exist (`eclipse-boot-designer`). |
| Systems-focused Home | **Implemented** | Rebuild branch shows only systems with detected games, grid/row toggle. Not device-tested. |
| System environments (Konsoru-inspired) | **Implemented** | Dedicated per-system pages with startup transition. |
| ROM scanning | **Implemented** | SAF folder picker + recursive native scan. Not device-tested; large-library speed unknown. |
| Game launching | **Partially working** | `launchGame` sends `ACTION_VIEW` with a `content://` URI to a chosen emulator package, else Android's chooser. Works only with emulators that accept a SAF URI via VIEW. RetroArch (needs core + `ROM` extras) and several others need per-emulator launch profiles. |
| Android apps library | **Implemented** | Installed apps, launch, pin, "treat as game". |
| ScreenScraper | **Broken — likely cause found** | See §5. |
| SteamGridDB | **Broken — same likely cause** | See §5. |
| RAWG metadata | **Implemented, same risk** | Uses plain `fetch` too. |
| RetroAchievements | **Implemented, same risk** | `achievements.js` calls the RA web API with the user's own key; plain `fetch`. |
| Continue Playing / Recently Played | **Partially** | Manual app sessions and playtime only. ECLIPSE cannot see when an emulator closes, so game playtime is not tracked automatically. |
| Favorites, search, manual entries | **Implemented** | |
| Theme: light / dark / system | **Partially** | Theme presets and accent exist; a proper light / dark / system-follow mode wired to every screen was not found. |
| Theme Studio (Experience Studio) | **Implemented** | Presets, accent, wallpaper, per-system themes, profiles, motion, backup/restore. |
| Dashboard presets (6) | **Missing** | Only one home layout (plus grid/row toggle). |
| Control Center | **Working as described** | Honest: opens Android panels; brightness is window-only. |
| Controller navigation | **Implemented** | Gamepad API polling + keyboard keys. No Controller Hub, no remapping, and no L3/R3 handling found in source. |
| Single screen | **Implemented** | Responsive CSS. |
| AYN Thor dual screen | **Missing** | `DisplayInfoPlugin` only reads **fold** features. The Thor has two separate displays; that needs `DisplayManager` + a `Presentation` (or a second activity) on the secondary display. Not implemented, not testable here. |
| L3/R3 screen swap | **Missing** | Depends on dual-screen support and on the Thor's real key codes (needs a device). |
| AI assistant | **Partially / overlay issue** | Only a mascot "GUIDE" companion exists; no assistant logic. The overlay complaint needs a device screenshot to confirm. |
| Entertainment Center | **Missing** | |
| Performance Dashboard | **Missing** | Only "Game Mode", which lowers ECLIPSE effects. |
| Collections | **Partially** | Manual pages/folders; no smart collections. |
| Database + migrations | **Missing** | Plain `localStorage` keys with no versioning. Quota is about 5 MB and it can be cleared by the WebView. |
| Backup / restore | **Implemented** | JSON export/import in Experience Studio. Coverage of all keys not verified. |
| Secure credential storage | **Missing** | ScreenScraper, SteamGridDB, RAWG and RetroAchievements keys are stored as plain text in `localStorage`. |
| Update checks | **Implemented** | Reads GitHub releases and opens the download; Obtainium docs exist. |
| Automated tests | **Missing** | |

## 5. Scraper failure — root cause (needs one device check to confirm)

All four online providers (ScreenScraper, SteamGridDB, RAWG, RetroAchievements) call the browser `fetch()` from inside the Capacitor WebView, whose origin is `https://localhost`. A request from that origin is a **cross-origin browser request**. Unless the server returns `Access-Control-Allow-Origin` for it, the WebView blocks the response and `fetch` throws a `TypeError`. ScreenScraper's code even maps that error to "the Android WebView may also be blocking this provider request". SteamGridDB also sends an `Authorization` header, which forces a CORS preflight request first.

`capacitor.config.json` does **not** enable Capacitor's native HTTP layer (`plugins.CapacitorHttp.enabled`), so nothing routes these calls around CORS.

**Fix:** enable `CapacitorHttp` (it ships inside `@capacitor/core`, free, no new dependency) or call `CapacitorHttp.request` explicitly in a small shared `net.js`, so provider requests go through Android's native networking and not through WebView CORS.

**Secondary ScreenScraper issues:**
- ScreenScraper requires **developer credentials** (`devid`/`devpassword`) issued to a registered app, plus an optional user account. ECLIPSE must not ship these in source. Each user needs to enter their own, or the project owner registers ECLIPSE with ScreenScraper and injects the credentials at build time from a CI secret (never committed). This is a policy decision for the owner.
- Matching is exact-title only and limited to 8 games per run, so most filenames (e.g. `Zelda (USA) (Rev 1).z64`) find nothing. It should use `jeuInfos.php` with a file hash/size and system ID, then fall back to a normalized title search.

I could not call either API from this environment (its network blocks both hosts), so the fix must be checked on a device or in a CI job with network access.

## 6. Technical blockers

1. **No device or emulator here.** Thor dual-screen, L3/R3 key codes, emulator launching and real scraping can only be verified on hardware. This environment can build the web app, and the APK through the existing GitHub Actions workflow.
2. **Credentials policy for ScreenScraper** (developer ID). This is the owner's decision; see §5.
3. **Monolithic `main.js`.** Six dashboard presets on shared services are not practical until state, library, input and navigation are pulled out of it.
4. **Storage.** `localStorage` has no migrations and limited space. A versioned store with backups before each migration is needed before large libraries and artwork caching.
5. **Emulator launch formats differ per app.** This needs a per-emulator launch profile table, each entry marked verified/unverified.
6. **Trademarks.** Dashboard presets may follow general layout ideas, but must not use Sony, Microsoft, Nintendo, Valve or Amazon logos, sounds, fonts or names in the UI. Presets get original ECLIPSE names; system names stay plain text.

## 7. Prioritized roadmap

1. **M1.5 — Make the rebuild branch `main`** (fast-forward, no conflicts) and add a minimal test harness (Vitest for pure logic + a web-build check in CI).
2. **M2 — Foundation:** split `main.js` into `core/` services (store with versioned migrations + automatic backup, settings, library, input/focus, display, launch, net) and `views/`. Add light/dark/system theme tokens. Move API keys out of plain `localStorage` (Android Keystore-backed storage through a small native plugin).
3. **M3 — Scraping repair:** shared native HTTP (`net.js`), provider interface, hash/system-ID ScreenScraper matching, SteamGridDB fallback, artwork disk cache, per-game status and retry.
4. **M4 — Launching:** emulator launch profiles (RetroArch, PPSSPP, DuckStation, Dolphin, AetherSX2/NetherSX2, melonDS, Lemuroid, etc.), each marked *unverified* until device-tested; clear failure messages.
5. **M5 — Dashboard Engine:** a preset interface (`render(services, prefs)`) with the 6 presets on one data layer; preset choice and per-element customization persisted; switching never touches library data.
6. **M6 — Handheld:** Controller Hub with remapping; Thor secondary-display `Presentation` plugin; L3/R3 swap once real key codes are captured on the device.
7. **M7 — Extras:** Achievement Center UI on the existing RetroAchievements client, Entertainment Center (only real, permitted app shortcuts), an optional AI assistant as a docked side panel that is off by default and needs no paid key, Performance Dashboard (only metrics Android actually exposes).
8. **M8 — Polish and release:** reduced motion, focus audit, signed APK via CI, device test checklist for Odin 3 and Thor.

## 8. Recommended first milestone

**M1.5 + the scraper network fix:**
- fast-forward `feature/eclipse-original-rebuild` into `main`;
- add `src/core/net.js` using `CapacitorHttp` and point all four providers at it;
- add unit tests for the title normalizer and response parsers;
- build an APK in CI for a device test.

This is small, low-risk, and fixes the most visible broken feature, scraping, before the large refactor begins.
