# ECLIPSE Rebuild Priorities

**Purpose:** establish the product direction and build order for the ECLIPSE restart.

This document is the scope baseline for the rebuild. It records desired behavior; it does not imply that a feature is already implemented. Every feature must move through separate states: planned, implemented, build-verified, and device-verified.

## Product rules

1. ECLIPSE is its own product and owns its complete identity: app icon, logo, naming, artwork, UI, layouts, motion, sounds, and navigation.
2. Remove legacy third-party branding and leftover UI from the shipped ECLIPSE experience.
3. Build original ECLIPSE implementations. Use other frontends only as references for interaction ideas and feature expectations; do not copy their code or proprietary assets.
4. Preserve the existing Android application and emulator/player integration. Audit, repair, and extend it instead of replacing it with a generic launcher.
5. Prioritize a stable, complete foundation over a large number of unfinished visual modes.
6. Never describe a planned or merely compiled feature as device-verified.

## Phase 1 — Foundation (highest priority)

### 1. ECLIPSE identity and shell
- Establish one consistent ECLIPSE visual system, including the purple-black cosmic direction.
- Ensure the installed app name, icon, launch experience, in-app branding, and navigation all identify as ECLIPSE.
- Remove leftover third-party logos, labels, screens, and branding from the shipped experience.
- Build a polished original console-first home rather than a generic app grid.
- Home is the user's system collection, not a mixed game shelf: show only systems with at least one detected game and keep empty systems out of Home.
- Selecting a system transitions into its dedicated system environment; game browsing and system-specific options live inside that environment rather than a separate Game Library tab.
- Clicking the left analog stick (L3) on Home smoothly switches the system collection between grid and horizontal-row layouts; provide an equivalent touch control.
- Use wide horizontal shelves, clear hierarchy, smooth transitions, strong focus states, and controller-first navigation.
- Make touch and controller navigation work together without requiring an unnecessary setup wizard.

### 2. Game library and platform organization
- Make folder scanning reliable, resumable where practical, duplicate-safe, and responsive on large libraries.
- Provide clear scan progress, empty states, permission recovery, cancellation, and useful error reporting.
- Organize games by their actual platform and show platform identity.
- Use platform-appropriate layouts instead of one generic grid for every system.
- Preserve game details, favorites, search, manual entries, and existing player/emulator assignment.
- Keep unsupported player/file combinations explicit and explain failed launch handoffs.
- Aim for broad multi-system coverage, but publish only a verified compatibility list.

### 3. Scraper and artwork reliability
- Implement a provider-based scraper with SteamGridDB and ScreenScraper support.
- Allow provider credentials, enable/disable, priority, fallback, and per-game provider choice.
- Match imperfect filenames with normalized title search, region selection, duplicate handling, and a manual match flow.
- Preview candidate metadata and artwork before applying when needed.
- Support bulk/background scraping, missing-artwork scans, custom artwork import, cache management, per-game status, error history, retry, and remembered manual corrections.
- A single failed title or provider must not crash the application or cancel unrelated work.
- Ensure selected artwork is rendered in Home shelves, library rows/grids, game details, and platform pages.
- Keep fallback artwork and loading/error states polished and consistent.
- Validate actual provider requests, rate limits, authentication failures, malformed responses, and offline behavior.

### 4. Navigation and customization foundation
- Smooth controller navigation, predictable focus restoration, and fast movement between Home, platforms, library, and settings.
- Customizable home sections and page arrangement.
- Theme engine with presets, custom colors, wallpapers, and per-platform styling.
- Widgets and rearrangeable shelves.
- Manual folders and a planned smart-folder capability.
- Adjustable library grid with one through five rows, plus a horizontal carousel/shelf presentation.
- Design and implement ECLIPSE's own concepts for Cocoon-inspired pods and a dock; exact pod behavior should be specified before implementation.
- Keep reduced-motion and accessibility options available.

### 5. Stability and reported APK issues
Reproduce and fix the following reported symptoms:
- Third-party/legacy branding or launcher identity appearing after installation.
- Missing or unfinished ECLIPSE home experience.
- Artwork absent from the real home screen despite artwork being available elsewhere.
- Scraper crash.
- Bottom overflow warnings/clipped content on Home and Steam screens.
- Wii pointer behaving like a regular mouse and incomplete Wii presentation.
- Inconsistent layouts, clipped content, and unfinished platform screens.

Record the device, Android version, screen size/orientation, reproduction steps, logs, and before/after results for each bug. Do not assume the root cause from the symptom alone.

### 6. Platform and hardware behavior
- Retain responsive phone and tablet layouts.
- Validate foldable and dual-display behavior on actual supported hardware.
- Preserve per-platform identity and leave room for platform-specific startup/launch sequences.
- Keep cartridge-style insertion and other hardware-specific presentation ideas in the later platform-experience design phase unless required to fix an existing supported system.

## Phase 2 — Expanded console experiences (design later)

These are intentionally deferred until Phase 1 is stable. Discuss and specify each experience separately before implementation:
- PlayStation 5-inspired home menu.
- PlayStation 4-inspired home menu.
- Nintendo Switch-inspired home menu.

Each should be an original ECLIPSE design with its own layout, navigation, focus behavior, animations, and platform identity. Do not assume that the three experiences should share one generic template.

## Phase 3 — Entertainment experience (design later)

The expanded Fire TV-style entertainment home is also deferred until after the foundation. Later scope should cover:
- Installed-app discovery and availability.
- Media-focused rows and app artwork.
- Favorites and shortcuts.
- Remote/controller navigation.
- App launch behavior and clear handling when an app is not installed.
- Its relationship to the gaming home and the user's chosen home layout.

Do not let this phase delay library scanning, scraper reliability, artwork rendering, or the core ECLIPSE home.

## Phase 4 — Integrations and advanced polish

Potential later work, subject to detailed scope:
- Discord and other user-approved service integrations.
- Advanced per-platform startup/launch animations and sound design.
- More advanced dual-screen experiences.
- Additional theme packs and customization options.

Do not silently add integrations that require accounts, permissions, or data sharing without defining the user controls and privacy behavior.

## Release gates

A foundation release is not ready until:
- The installed identity is consistently ECLIPSE.
- The core home and platform browsing work without clipped/overflowing content.
- Folder scanning is stable on a real Android device with a meaningful library.
- Scraper provider flows handle success, no-match, authentication failure, provider failure, and offline conditions without crashing.
- Artwork appears in the actual Home and library experiences.
- Controller and touch navigation are usable.
- Existing emulator/player handoff is preserved and tested for documented combinations.
- Web CI and Android APK builds pass on the exact commit.
- The APK is installed and tested on real hardware.
- Known limitations and unverified platform support are documented.

**Current status:** this document records the restart priorities. It is not a completion report. Track implementation and test evidence in the project roadmap and pull requests.
