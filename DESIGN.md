# VEYRA Browser — DESIGN.md

> Direction for VEYRA Browser UI (`antislop` + `antislop-ui` compliant)

## Dials
- **ENERGY:** 2 (Focused contrast: dark frosted panels paired with luminous adaptive action pills)
- **RHYTHM:** 2 (Hero identity + unified search anchor, followed by compact shortcut grid and flat history/bookmark lists)
- **MOTION:** 2 (Snappy spring press feedback on primary CTAs; calm ambient canvas; instant state transitions; respects Reduced Motion)

## Visual Direction
- **Identity:** Precision Chromium mobile browser where the interface harmonizes with the user's chosen background — inspired by tactile frosted-glass HUD panels paired with solid, high-contrast adaptive CTA buttons.
- **Color Architecture (2 neutrals + 1 adaptive accent):**
  - **Surface Ground:** Deep translucent obsidian (`#0E1216` @ 68% alpha over wallpapers; solid `#0B0E12` in sub-screens) or crisp daylight frost (`#F4F7FB` @ 86% alpha).
  - **Ink:** `#F4F7F5` primary / `#A4B0AA` secondary in dark mode; `#0E1318` primary / `#4B5763` secondary in light mode.
  - **Adaptive Background-Matched Accent:** Extracted in native Rust (`veyra_core::palette`) from the active wallpaper pixels, gradient stops, or animated shader palette. Primary CTA pills (Search submit, Active tab pill, New Tab, Reload/Apply) take the saturated adaptive accent fill with WCAG-checked contrasting ink (`#0B120B` or `#FFFFFF`).
- **Glass Dose Cap (R-10):** Frosted translucency is applied strictly to the floating navigation/omnibox capsule and top-level Start Page panels. Sub-pages (Settings, Bookmarks, History, Downloads, Passwords, DevTools) use clean solid surfaces with `1.dp` hairline borders and whitespace hierarchy.
- **Radii Scale (R-11):**
  - `24.dp` — Floating navigation bar & primary pill CTAs
  - `18.dp` — Top-level surface panels & dialog sheets
  - `12.dp` — Inputs, suggestion rows, and secondary action chips
  - `8.dp` — Compact inline tags (HTTPS, Blocked, Engine badge)
- **Anti-Slop Structural Rules:**
  - **No Nested Boxes:** At most 1 container layer per section. Lists inside panels use whitespace and `0.5.dp` dividers rather than card-inside-card stacking or circular tinted wrappers around every icon.
  - **Single Omnibox Truth:** Start Page search and toolbar address input never display competing suggestion lists simultaneously.
  - **No Placebo Controls:** Every button, toggle, slider, shortcut, export, and DevTools action executes real browser engine or local storage work.
