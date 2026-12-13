# What the best Android frontends do (study, Dec 2026)

Sources read: Cocoon's GitHub README and its 116 platform files (inssekt/CocoonFE), iiSU's README and demo
screenshots (iisu-network/iiSU), Konsoru's README (Ataak7721/konsoru-launcher-releases), Daijishō's wiki,
135 platform files and 92 wallpaper packs (TapiocaFox/Daijishou, MIT), NeoStation's source (misobadev/
neostation-frontend, GPL-3.0: ideas only, no code copied), ES-DE's Android guide (gitlab.com/es-de).
Review sites (Android Authority, heldgames, retrohandhelds) are blocked from the build machine, so
this is from the projects themselves.

## 1. Home screen

| | Cocoon | iiSU | Konsoru | Daijishō |
|---|---|---|---|---|
| Main view | Customisable **grid** of games and "smart folders", own layout per zoom level, Page Mode | Dense **grid of square icons** on glass panel over game wallpaper | **Console grid**, swipe between consoles | Platforms page, one wallpaper per platform |
| Single-row option | Standard, Carousel, Cover Flow | PSP-style list | – | list / grid |
| Dock | Yes (dual-screen quick access) | **5-icon dock** (Home, Games, Trophies, Friends, Apps) on LB/RB | **5-slot dock** | Tabs (Platforms, Widgets, Apps) |
| Top bar | Status toggles (Wi-Fi, BT, DND) | Friends, focused title pill, notifications, time, date, battery, avatar | – | Optional title |
| Widgets | Clock, Recently/Last Played, music, image pin, Random Game, native Android widgets | Animated widgets | – | Genre widgets page |

**Lessons for ECLIPSE**
- Games and systems are shown as **square icon art** (SteamGridDB "icons"), not stretched box art.
  This is the single biggest reason ours looks "doodle": we crop portrait covers into squares/wide cards.
- A **dock** is standard (5 slots). Ours has none.
- Glass panels over a blurred game wallpaper, a title pill for the focused item, and button hints in the corners.
- No "last played" text on system tiles. System tiles are pure artwork.

## 2. System artwork

- **Cocoon:** themes are modular: pick colours, wallpapers, icons, **smart-folder artwork**, sounds and
  music from different themes. Community store **Silk Pod**; a web Theme Studio exports ZIPs.
- **Daijishō:** **platform wallpaper packs** (92 community packs) downloaded in Settings → Appearance;
  per-platform wallpaper override; "Auto theme color" takes the accent from the wallpaper.
  Packs are hosted on GitHub with an `index.json`, each pack lists `wallpaperList` matched by platform
  id, authors and an NSFW flag.
- **NeoStation:** downloadable "System Art packs" (card background + logo per system).
- **iiSU:** glossy system cards with logo art.

**Lessons:** never draw system art ourselves. Let people **download packs** (Daijishō's index works from
raw.githubusercontent.com, authors credited) and **set any system's art by hand**. Pick the accent from the art.

## 3. Game artwork and scraping

- **Cocoon:** LaunchBox, IGDB, HowLongToBeat, ScreenScraper, SteamGridDB; **sources arranged by priority
  with control over the media types**.
- **ES-DE:** ScreenScraper; single game or whole collection; metadata editor; videos and manuals.
- **Daijishō:** import media folders and gamelist.xml; per-game "Edit Preview Media".
- **NeoStation:** ScreenScraper with build-time developer login (same as ECLIPSE now).

**Lessons:** priority list (done), media types per source, **square icons** as a media type,
a per-game editor that always works even offline (pick from device).

## 4. Emulators

- Cocoon and Daijishō ship **curated player lists**: Cocoon credits Daijishō's as its base. Daijishō's has
  **1,032 player entries for 185 emulator apps** (Eden, Eden Duo, Citron, Kenji-NX, Azahar, ARMSX2…)
  with the exact Android launch command for each. MIT licence, so ECLIPSE can use it with credit.
- Konsoru scans installed emulators on first run and shows what it found.
- ES-DE lists setup notes per emulator, including PS4 (BachataS4) and PS3 (aPS3e, ARMSX3).

**Lesson:** use Daijishō's player database instead of our hand-written list. It also tells us which
installed apps are emulators, so they never show up as "Android games".

## 5. Android games and ports

- ES-DE: a **Game importer**: you pick which apps are games (not automatic).
- Daijishō: Apps tab with "all apps / only games" switch; apps marked as games join the Android platform.
- Cocoon: a **Ports** platform launched through *Starboard* (`.port` files).

**Lesson:** auto-detect (Android "game" category) *plus* let the user add or remove any app, and add a
**Ports** system.

## 6. Game page, play time, extras

- Cocoon's info screen: three tabs: Game Info (description, video, screenshots, HowLongToBeat),
  Achievements (RetroAchievements, Steam), Activity Log (play time graph). Sessions pause when the game
  loses focus.
- NeoStation: play time, random game, RetroAchievements, cloud saves.
- Daijishō: random game hotkey, similar items, preview video.

## Priority list for ECLIPSE (from this study)

1. Square icon art + glass grid home with a 5-slot dock (iiSU/Cocoon style), focused-title pill, corner hints.
2. System art: downloadable packs + set your own per system. Remove "last played" text from system tiles.
3. Emulator database from Daijishō (1,032 players) → better launching and no emulators in Android.
4. Android: mark/unmark any app as a game; Ports system.
5. Game page with tabs (Info / Achievements / Activity).
6. Random game, widgets, RetroAchievements.
