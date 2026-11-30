# ECLIPSE — Your Gaming Universe

**ECLIPSE is an Android-first gaming frontend being rebuilt into an original, polished, console-style gaming home.** It is one ECLIPSE product with its own identity, interface, library, metadata layer, and Android integration—not a reskin or repackaging of another frontend.

## Restart direction

This is a deliberate ECLIPSE experience rebuild. The current application and its useful working foundations remain the starting point, but the installed experience is not considered finished. The restart prioritizes product identity, stability, library reliability, scraping, artwork, and a genuinely usable console-first interface.

- ECLIPSE owns its name, icon, logo, artwork, visual language, animations, layouts, and navigation.
- Remove legacy third-party branding and leftover interface identity from the shipped ECLIPSE experience.
- Build original ECLIPSE code and assets. Other frontends may be studied as references for interaction patterns and capabilities; do not copy their source code or proprietary assets.
- Keep the existing emulator/player integration and Android functionality. Improve and validate them rather than replacing them with a generic launcher.
- Clearly separate planned, implemented, CI/build-verified, and real-device-verified features.

## Build order

The first milestone is the ECLIPSE foundation: its identity and core console experience, reliable game library, scanning, metadata and artwork, stable navigation, customization foundations, and fixes for the problems reported from the installed APK.

Large platform-specific home experiences—such as dedicated PlayStation 5, PlayStation 4, and Nintendo Switch-inspired dashboards—and the expanded Fire TV-style entertainment experience are later design phases. Their layouts and behavior will be discussed and specified after the foundation is stable. They are not release-one blockers and must not delay core reliability work.

See [the ECLIPSE Rebuild Priorities](docs/REBUILD-PRIORITIES.md) for the authoritative scope and phased order.

## Core product direction

- **Original ECLIPSE home:** a polished, controller-first gaming home with a distinct purple-black cosmic identity, artwork-led browsing, horizontal shelves, and smooth transitions.
- **Library and platform worlds:** scan user-selected folders, organize games by platform, show meaningful game information, and support platform-specific presentation rather than forcing every system into one generic grid.
- **Customization:** configurable home sections, widgets, manual folders, smart-folder capability, themes, per-platform styling, and adjustable browsing layouts. The grid should support a user-selected one-to-five-row presentation.
- **Cocoon-inspired interaction ideas:** investigate and design ECLIPSE's own implementation of pods, a dock, flexible shelves, and fluid controller navigation.
- **Broad system support:** build toward broad multi-system coverage, using ES-DE's breadth as a reference point. The actual supported list must be documented and tested; do not advertise an unverified system count.
- **Dual-screen support:** retain and improve responsive phone, tablet, foldable, and dual-display behavior where Android hardware exposes the required information.
- **Emulator continuity:** preserve the existing emulator/player assignment and launch-handoff foundation. Validate compatibility by player, file type, and device.

## Scraping and artwork

The built-in scraper is a core requirement, not an optional polish feature. The planned provider architecture includes:

- **SteamGridDB:** game grids, hero images, logos, and icons.
- **ScreenScraper:** box art, screenshots, descriptions, videos, and game metadata.
- A configurable provider system with credentials, enable/disable controls, provider priority, fallback behavior, and per-game overrides.

The complete target workflow includes filename normalization, accurate matching, region choice, duplicate detection, scrape preview, manual match selection, remembered corrections, custom artwork import, bulk/background jobs, missing-artwork scans, cache controls, per-game status, error history, retry, and a useful scan summary.

Scraped artwork must actually appear in the game library, game details, platform browsing, and ECLIPSE home—not merely be downloaded or stored. A failed match for one title must never crash the app or stop the rest of the library. Provider integrations and crash fixes are requirements until they have been implemented and verified.

## Known issues to fix

The rebuild must investigate and resolve the real-device problems reported by the user, including:

- Legacy launcher identity or branding appearing in the installed app.
- Missing or incomplete ECLIPSE console-home experience.
- Scraped game artwork not appearing in the actual home/library UI.
- Scraping causing the app to crash.
- Flutter-style bottom-overflow warnings and clipped content on Home and Steam screens.
- Incomplete Wii presentation and a pointer that behaves like an ordinary mouse rather than a Wii-style pointer.
- Inconsistent platform layouts and unfinished system screens.

These are reported symptoms, not claims that the cause has already been diagnosed. Reproduce, fix, and test each issue on the target Android hardware.

## Later experience phases

After the foundation is stable, separately design and scope:
- Dedicated PlayStation 5-inspired home experience.
- Dedicated PlayStation 4-inspired home experience.
- Dedicated Nintendo Switch-inspired home experience.
- Expanded Fire TV-style entertainment home for supported installed media apps.

These are original ECLIPSE experiences informed by familiar interaction patterns, not copied interfaces. Their exact navigation, visuals, animations, and feature behavior will be decided in a later design phase.

## Existing application foundation

The repository is an Android-first Vite + Capacitor application. Existing code includes a game library and folder-scanning foundation, Android installed-app discovery and launch handoff, theme/customization foundations, controller-compatible navigation, Control Center shortcuts, Game Mode UI behavior, and native Android bridges. These foundations must be audited against the restart requirements; their presence in code does not prove they work correctly on every device.

See the roadmap for the distinction between implemented, build-verified, and device-verified work.

## Technical foundation

- Frontend: Vite + vanilla JavaScript.
- Android integration: Capacitor with native Java plugins.
- Android application ID: `com.eclipse.launcher`.
- App display name: `ECLIPSE`.
- Node.js 22 is used by the GitHub Actions workflows.
- Java 21 is used by the Android APK workflow.

ECLIPSE does not include ROMs, BIOS files, emulator cores, or copyrighted game artwork. Users should add only game files and apps they have the right to use.

## Run locally

```bash
npm install
npm run dev
```

## Build the web app

```bash
npm install
npm run build
```

## Android APK

The `.github/workflows/android-apk.yml` workflow generates the Capacitor Android project, installs the native plugins, builds an APK, and uploads it as a GitHub Actions artifact. Stable tagged releases require the persistent Android signing secrets configured in GitHub Actions. Do not publish a stable release using a temporary debug signing key.

The `.github/workflows/ci.yml` workflow validates the web build. Check both workflows and test the APK on real Android hardware before calling a release ready.

## Project status

See [the ECLIPSE Rebuild Priorities](docs/REBUILD-PRIORITIES.md) and [the Biggest Update Roadmap](docs/BIGGEST-UPDATE-ROADMAP.md). The rebuild plan defines what should be built first; the roadmap records implementation and verification status.
