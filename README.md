# VEYRA Browser

> **Beyond Browsing.** — A Rust-first, Crystal Liquid Glass Android web browser (`v2.3.0`) combining Rust state/security/theme/QR/extension/favicon engines with Android WebView rendering and Jetpack Compose.

## Rust-First Architecture

VEYRA places core browser logic, state transitions, persistence, security checks, Command Center customization, extension profiles/validation/logs, favicon discovery & caching metadata, visual glass computation, and QR matrix generation inside the native Rust crate [`rust/veyra_core`](rust/veyra_core):

- **`state.rs`** (`BrowserCore`, `BrowserAction`, `BrowserSnapshot`): Owns workspaces, tab lifecycle, vertical tab ordering, tab groups, split-screen state (`focused_pane`, `split_ratio`), customizable Command Center actions & user shortcuts, extension profiles & logs, favicon cache metadata, bookmarks, history, download queue metadata, permissions, shortcuts, closed-tab restore, session restore, credentials, autofill, reading list, quick notes, and DevTools logs.
- **`extensions.rs`**: Verified extension catalog (`Dark Reader`, `uBlock Origin Lite`, `Typography & Dyslexia Focus`, `Media Speed & PiP Helper`, `AdGuard Social Clean`, `Right-Click & Copy Unlock`, `DOM Layout Inspector`, `Shopping Spec & Total Clarity`), extension profiles, ZIP/custom script security validation, scoped host matcher, and sandboxed IIFE WebView CSS/JS injector.
- **`favicon.rs`**: Privacy-preserving favicon URL validation (zero third-party tracking), deterministic domain monogram/color generator, TTL staleness checks, and built-in search engine icon resolution (`Google`, `DuckDuckGo`, `Brave Search`, `Bing`, `Ecosia`, `Yahoo`, `Startpage`, `Qwant`).
- **`qr.rs`**: Pure Rust QR code matrix generator (`qrcode` crate, `version 2..N`) exposed over JNI for instant offline URL QR codes.
- **`palette.rs`** & **`liquid_glass.rs`**: Rust WCAG-contrast adaptive palette generator (`auto_match_background_buttons`) and refraction/blur/highlight specification engine (`GlassRenderSpec`).
- **`adblock.rs`** & **`safebrowsing.rs`**: Rust ad/tracker domain blocking, phishing/IP-spoof heuristics, and HTTPS-First URL resolution.
- **`lib.rs`**: C-ABI JNI bridge (`com.veyra.browser.rust.VeyraNative`) connecting Rust directly to Kotlin/Compose.

### Transparent Documentation of Non-Rust Dependencies

As required by VEYRA's Rust-first architecture, non-Rust platform components are kept thin and documented explicitly:

1. **Android UI Host (Kotlin + Jetpack Compose + Material 3)**: Renders the Liquid Glass shells, Vertical Tab Sidebar, Split-Screen dual panes, Theme Studio, Downloads canvas sparkline, Reading List, Quick Notes, and Picture-in-Picture layout transitions via `GlassRenderSpec` and `AdaptivePalette` values computed in Rust.
2. **Website Rendering Engine (`android.webkit.WebView` + `androidx.webkit`)**: Renders live websites using Android's system Chromium WebView with LRU pool hibernation (`max_live_webviews`), fixed Desktop Mode (`Sec-CH-UA-Mobile: ?0`, Windows UA, viewport `width=1280`), and Rust-compiled extension JS/CSS injection.
3. **Android Platform APIs (`VeyraDownloadManager`, `MainActivity`, `WeatherRepository`, `Coil`)**: Handles coroutine HTTP/Range chunked downloads with Pause/Resume queue concurrency, `MediaStore` export to `Downloads/VEYRA`, Android `PictureInPictureParams`, pinned Web App shortcuts (`ShortcutManagerCompat`), system file pickers, and Open-Meteo weather HTTP fetches.

## Key Features (`v2.3.0`)

- **Redesigned Extensions Store, Manager & Ecosystem**: Midnight-black + electric cyan/blue/purple Liquid Glass UI with dedicated **Manager**, **Store**, **Permissions**, **Updates**, and **Dev & Logs** sections, Extension Details view, custom CSS/JS syntax preview dialog, `.zip` package import, Extension Profiles, JSON backup/restore, and live execution logs.
- **Universal Website Favicon & Search Engine Icon System**: Privacy-respecting local favicon cache (`FaviconCacheManager`), transparent-friendly `SiteFavicon`, deterministic monogram/domain badges (`Rounded Square`, `Circle`, `Crystal`), locally bundled icons for 8 built-in search engines, plus custom engine icon auto-fetch/import/reset.
- **Toggleable Liquid Glass**: Turn Liquid Glass shaders, blur, and translucent layers on or off anytime from Settings, Theme Studio, or the Command Center.

- **Crystal Liquid Glass Command Center**: Draggable sheet (collapsed & expanded states that never cover navigation controls) with live search, 7 horizontally scrollable category chips (`All`, `Page Actions`, `Browser Tools`, `Library`, `Privacy & Security`, `Appearance`, `Tab Management`), remembered category, pinned quick actions with drag-and-drop reordering, full action visibility/order customization, and custom URL/JS/Search shortcuts.
- **Website Favicon Support & Smart Fallbacks**: Live WebView favicon capture (`onReceivedIcon` + `<link rel="icon">` DOM extraction) synced across tabs, omnibox, bookmarks, history, shortcuts, and reading list — with deterministic Crystal Monogram + category glyph badges for sites without favicons.

- **Vertical Tab Sidebar**: Collapsible left drawer with Workspaces selector, pinned tab strip, collapsible Tab Groups with 9-color palette picker, and long-press drag-and-drop tab reordering.
- **Split-Screen Browsing**: Simultaneous dual WebView panes (side-by-side in landscape, stacked in portrait) with a draggable split divider, pane focus border, and one-tap pane swap.
- **Extension Support**: Built-in extension gallery + custom JS/CSS userscript installer injected directly into live WebView pages.
- **Advanced Download Manager**: Concurrent queue limit, HTTP `Range` pause/resume, cancel, category filters (`Images`, `Videos`, `Applications`, `Archives`, `PDFs`, `Presentations`), speed/ETA readout, live speed sparkline, and paste-URL download bar.
- **Theme Studio**: Look & Feel presets, primary/secondary accent & surface pickers, glass intensity & refraction sliders, corner radius slider, toolbar layout toggles, and custom saved presets.
- **Workspaces, Tab Sleep & Session Restore**: Separate tabs/groups by workspace, hibernate inactive WebViews manually or automatically, and restore previous browsing sessions.
- **Picture-in-Picture & Website App Mode**: Floating Android PiP window for video/reading tabs plus minimal-chrome Web App Mode with home screen shortcut pinning.
- **Reading List, Quick Notes & Offline Rust QR Codes**: Save articles for later, keep URL-linked notes, and generate/share PNG QR codes built cleanly from Rust bitmatrices.
- **Import / Export & Desktop Site Fix**: Export/import HTML bookmarks or full JSON backups (`veyra-backup.json`), and render true desktop layouts (`width=1280`, Client Hints headers, `m.` -> `www.` switch).

## Installation & Building

### Option 1: GitHub Actions APKs
Every push to `main` builds `cargo test`, `cargo-ndk` (`arm64-v8a` + `armeabi-v7a` `libveyra_core.so`), Android unit tests, Lint, Debug APK, and Release APK via [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml). Tagged releases (`v*`) attach both APKs to GitHub Releases.

### Option 2: Build Locally (Rust + NDK + Gradle)
```bash
# 1. Run Rust unit tests
cargo test --manifest-path rust/veyra_core/Cargo.toml

# 2. Cross-compile Rust native library into Android jniLibs
rustup target add aarch64-linux-android armv7-linux-androideabi
cargo install cargo-ndk
cargo ndk -t arm64-v8a -t armeabi-v7a -o app/src/main/jniLibs \
  build --manifest-path rust/veyra_core/Cargo.toml --release

# 3. Build & test Android APK
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
```
