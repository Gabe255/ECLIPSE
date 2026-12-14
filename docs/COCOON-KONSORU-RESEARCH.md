# Cocoon and Konsoru: what makes them good (research, Dec 2026)

Sources: CocoonFE release notes and README (github.com/inssekt/CocoonFE, github.com/KansoMirai/CocoonFE),
Konsoru README and release notes (github.com/FabianZettl/konsoru-launcher-releases, github.com/Ataak7721/konsoru-launcher-releases),
web search summaries of retrohandhelds.gg, heldgames.com, gardinerbryant.com and cocoon-shell.com (those sites could not be opened directly).

## Cocoon
- **One device, two screens:** hero art on top, icon grid + dock on the bottom. Swap has its own slide animation.
- **Now Playing** on the second screen while a game runs: art, session info, dock.
- **Single screen:** grid fills the screen by default; optional hero above it ("Vertical split"). One-row layouts: Standard, Carousel, Cover Flow, and Docket (XMB-like: folders in a row, open one into a list of games with info beside it). Auto-hiding dock; dock can sit on top. Setup suggests 2 rows on one screen.
- **Single-screen game info:** X or Select on a game opens info on its art; A launches; Select/X/right opens info tabs; left/right moves tabs; B back. Tabs: Game Info, Achievements, Activity Log.
- **Grid:** Page Mode (fixed rows/cols, swipe pages), zoom (L3 / pinch), hold LT/RT to keep jumping, hold A for Edit grid and multi-select.
- **Animation styles:** Swipe, Reverse Swipe, Fade, Zoom, None, with speed control. Optimised single-screen animations, less jarring folder opens.
- **Looks:** Nunito font, sentence case, Glass material (blur, tint, rim), animated wallpapers for Light/Dark/OLED, 3DS-style moving banners, animated icon+title previews for games with no logo, crown on completed games.
- **Sounds:** per-folder jingles, suspend/resume sounds, one sound per press.
- **Pods:** Log (playtime + weekly graph), Picnic (screenshots by game), Flutterkey (bottom-screen keyboard/trackpad).
- **Widgets:** clock, recently/last played, music, Picnic, Log, random game, native Android widgets.
- **Presets** save the whole Home (layout, widgets, dock, theme, wallpapers).
- **Settings:** Look & feel / Grid & layout / Library & data / Integrations / System; category page on small screens, breadcrumbs, pill selectors, login status per scraper. A critter mascot gives tips.
- **Startup splash** with an option to skip it.
- **Scraping:** LaunchBox, IGDB, HowLongToBeat, ScreenScraper, SteamGridDB, priority order; embedded art from game files offline.

## Konsoru
- **Each console gets its own real-feeling menu**, not a skin on a shared grid: Wii channel grid, PSP XMB, 3DS HOME across both screens, plus Switch, PS3, PS2, PS1, Xbox, 360, GameCube, Wii U, N64, DS, SNES, NES, GBA, GBC, GB, Genesis, Saturn, Dreamcast (21). Others use a generic grid.
- **Two screens:** console menu on top, live details of the highlighted game on the bottom. For DS/3DS it flips: icon grid on the bottom, the game's logo art on top.
- **Bottom-screen swipe** cycles game details → achievements → guides. App drawer in the bottom-left corner of every bottom-screen view.
- **Boot videos** per console (Xbox, 360, 3DS…) with one global off switch; the bottom screen dims to 10% while one plays. Cartridge-insert animation when launching handheld games.
- **Sound packs** per console UI.
- **Speed:** shelf transitions 160 ms, focus animation 140 ms (cut from 420/260 because it felt slow).
- **Home:** 1–4 rows (R3 cycles), 5-slot dock (Settings and Apps fixed at the ends), hide systems/games, custom background (image or GIF), Y opens a tile's menu.
- **Launch on top or bottom screen**, per game or per platform; haptics; short cancel window after pressing launch.
- **Own d-pad keyboard** on the bottom screen.
- **Single Screen Mode** for devices without a second screen.
