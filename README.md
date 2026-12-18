# VEYRA Browser

> **Beyond Browsing.**

**VEYRA Browser** is a **Rust-first Android web browser (APK)** built around a native **Rust (`veyra_core`)** core engine and a thin Android platform/WebView shell, featuring an **AGSL Liquid Glass** visual system (`DESIGN.md` + `antislop` compliant) inspired by [`Stapxs/liquid-glass-rs`](https://github.com/Stapxs/liquid-glass-rs).

---

## Rust-First Architecture

All core browser logic, state management, persistence, security, and glass material computation reside in **`rust/veyra_core`** (cross-compiled to `libveyra_core.so` for `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`):

```
rust/veyra_core/src/
├── state.rs         # BrowserCore state machine: tabs, LRU low-RAM hibernation, closed tabs, bookmarks (+ HTML import/export), history, downloads, permissions, shortcuts, settings, DevTools ring buffers
├── storage.rs       # Atomic JSON state persistence + AES-256-GCM encrypted password & autofill vault (aes-gcm + getrandom)
├── model.rs         # Canonical Rust data models serialized cleanly across JNI
├── url_engine.rs    # Omnibox URL/query resolver, HTTPS-First upgrades, host/origin parser
├── blocker.rs       # Native Ad & Tracker network request classifier
├── security.rs      # Safe Browsing URL threat & dangerous download extension guard
├── palette.rs       # Adaptive Background Color Extractor (matches buttons & HUD to active wallpaper)
├── liquid_glass.rs  # Ported Stapxs/liquid-glass-rs material system (GlassMaterialVariant, GlassOptions, scrim_state, subdued_state, GlassViewManager -> GlassRenderSpec)
└── lib.rs           # JNI exports + Rust unit test suite
```

### Transparent Documentation of Non-Rust Dependencies
Because Android requires JVM/Platform APIs to host system `WebView`s, Activities, Intents, and `DownloadManager`, a thin Kotlin layer bridges Rust to Android:
1. **Kotlin + Jetpack Compose (`app/src/main/java/com/veyra/browser/`):**
   - `MainActivity.kt`: Android `ComponentActivity` lifecycle, `onTrimMemory` low-RAM hook, hardware keyboard shortcuts, Intent handling (`ACTION_VIEW`, `WEB_SEARCH`), and edge-to-edge window insets.
   - `rust/VeyraNative.kt`: JNI bindings + lightweight `kotlinx.serialization` DTOs mirroring `rust/veyra_core`.
   - `engine/VeyraWebViewPool.kt`, `AutofillBridge.kt`, `ReaderModeExtractor.kt`, `PageTranslator.kt`, `VeyraDownloadManager.kt`: Android `WebView` (`androidx.webkit`) Chromium engine wrappers, JS DOM hooks, and Android `DownloadManager` + `FileProvider` integration.
   - `ui/`: Thin, stateless Compose UI shell (`BrowserScreen`, `StartPageScreen`, `TabSwitcherOverlay`, `ReaderModeOverlay`, `Settings`, `BackgroundCustomizer`, `DevTools`, `SiteShield`, `Collections`) + Android 13+ AGSL `RuntimeShader` Liquid Glass renderer (`LiquidGlass.kt`).
2. **Android / Gradle Libraries:** `androidx.webkit`, `androidx.swiperefreshlayout`, Jetpack Compose / Material3, `kotlinx-serialization-json`, `kotlinx-coroutines-android`, and `coil-compose` (for custom user wallpaper decoding). Room, KSP, DataStore, and Tink were completely removed in favor of Rust-native storage and Rust `aes-gcm` encryption.

---

## Key Features
- **Chromium WebView Rendering:** Real multi-tab browsing, private/ephemeral tabs, duplicate tab, recently closed tabs, pull-to-refresh, zoom (`50%–200%`), desktop mode, fullscreen + HTML5 video fullscreen, and automatic LRU tab hibernation + `onTrimMemory` eviction for limited-RAM phones.
- **Improved Liquid Glass (AGSL + `liquid-glass-rs` model):** Material variants (`Dock`, `Widgets`, `FocusPlatter`, `Control`, `CartouchePopover`), scrim/subdued states, chromatic edge dispersion shader (Android 13+) with fallback blur (Android 12), and **Rust-extracted adaptive buttons** that automatically harmonize with the user's background.
- **Start Page & Background Studio:** Clock/date, live Open-Meteo weather, customizable shortcuts, frequently & recently visited sites, bookmarks strip, animated shaders, wallpaper gallery, gradients, custom image uploads, looping video backgrounds, and blur/opacity/dimming controls.
- **Privacy, Vault & Pro Tools:** Network + cosmetic Ad & Tracker Shield, Pop-up blocker, Safe Browsing warnings, Rust AES-256-GCM encrypted Password Vault & Autofill, Reader Mode, 14-language Page Translation, and VEYRA DevTools (Console REPL, DOM inspector, Network log, Storage/Cookies).

---

## Installation & Building

### Option 1: GitHub Actions APKs
Download `VEYRA-Browser-release-apk` or `VEYRA-Browser-debug-apk` from the latest workflow run or [Releases](https://github.com/XclassicgRBLX1/Veyra-Browser/releases) and install on Android 8.0+ (API 26+).

### Option 2: Build Locally (Rust + NDK + Gradle)
```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android i686-linux-android
cargo install cargo-ndk

cd rust/veyra_core
cargo test
cargo ndk -t arm64-v8a -t armeabi-v7a -t x86 -t x86_64 -o ../../app/src/main/jniLibs build --release

cd ../..
gradle testDebugUnitTest assembleDebug assembleRelease
```
