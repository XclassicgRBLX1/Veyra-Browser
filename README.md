# VEYRA Browser

> **Beyond Browsing.**

**VEYRA Browser** is a modern, high-performance **Android web browser (APK)** powered by a native **Rust (`veyra_core`) JNI engine**, a real **Chromium Android System WebView** renderer, and an adaptive **Liquid Glass** UI (`DESIGN.md` + `antislop` compliant).

---

## Core & Advanced Features

### 1. Core Browser Capabilities
- **Real Chromium Rendering Engine:** Powered by `android.webkit.WebView` & `androidx.webkit` with isolated per-tab `WebView` instances, hardware acceleration, and pull-to-refresh.
- **Smart Omnibox & Configurable Search Engines:** Instant URL vs. search query resolution, HTTPS-First upgrades, live search & history autocomplete, plus DuckDuckGo, Google, Brave Search, Startpage, Ecosia, Bing, and **Custom Search Engines** (`%s` template).
- **Navigation & Tab Management:** Back, forward, reload/stop, home, multi-tab grid & stack switcher with live WebView thumbnails, duplicate tab, private/ephemeral browsing mode, **Recently Closed Tabs** tray, and automatic inactive tab hibernation.
- **Bookmarks, History & Downloads:** Room-backed bookmarks with folders + **HTML Import/Export**, grouped searchable history with selective/timed clearing, and a real `DownloadManager`-backed **Downloads Manager** with dangerous extension warnings (`.apk`, `.exe`, `.sh`, etc.) and file opening via `FileProvider`.
- **Full-Screen & Hardware Keyboard Shortcuts:** Immersive fullscreen browsing + HTML5 fullscreen video + full keyboard shortcut support (`Ctrl+T`, `Ctrl+Shift+N`, `Ctrl+W`, `Ctrl+Shift+T`, `Ctrl+L`, `Ctrl+R`/`F5`, `Ctrl+D`, `Ctrl+H`, `Ctrl+J`, `Ctrl+F`, `Ctrl++`/`-`/`0`, `Ctrl+Shift+I`, `F11`, `Alt+Left`/`Right`).

### 2. Liquid Glass Design & Customizable Start Page
- **Liquid Glass UI System:** Multi-layered translucent glass surfaces with specular rim gradients, dynamic Android 12+ (`RenderEffect`) backdrop blur, spring-physics micro-interactions, Dark/Light/System themes, and 6 accent presets.
- **Customizable Start Page:** VEYRA branding, Date & Time widget, live **Open-Meteo Weather widget**, customizable website shortcuts, auto-computed **Frequently Visited** & **Recently Visited** sites, Bookmarks strip, and live Privacy Shield stats.
- **Background Studio:** Animated liquid shader presets (*Liquid Aurora*, *Nebula Mesh*, *Prism Waves*, *Obsidian Flow*, *Cyber Ripple*), built-in Wallpaper Gallery, Gradient Studio, Custom Image Upload, Looping Video Backgrounds, real-time Blur/Opacity/Dimming sliders, Live Preview, and Reset-to-Default.

### 3. Security, Privacy & Pro Tools
- **Built-in Ad & Tracker Blocker:** Network-level request interception (`shouldInterceptRequest`) + cosmetic element hiding + per-site shield exceptions.
- **Safe Browsing & Pop-up Blocker:** Chromium Safe Browsing + URL threat/homograph heuristics + pop-up blocker with one-tap "Allow once".
- **AES-256 Encrypted Password Vault & Autofill:** Android Keystore-backed `EncryptedSharedPreferences` storing site logins and autofill profiles, with live DOM form capture and one-tap autofill pills.
- **Reader Mode & Page Translation:** Real DOM readability extraction with Serif/Sans, font sizing, and Dark/Sepia/Light themes; live in-page DOM translation across 14 languages with instant Restore Original.
- **VEYRA DevTools:** Live Console log capture + interactive JS REPL, DOM summary & HTML preview, live Network request monitor (showing blocked vs. allowed requests), and Cookies/`localStorage` inspector.

---

## Architecture

```
rust/veyra_core/                 # Native Rust JNI Core (arm64-v8a, armeabi-v7a, x86_64, x86)
└── src/
    ├── lib.rs                   # JNI exports + unit tests
    ├── url_engine.rs            # URL normalization, HTTPS-First & search query resolver
    ├── blocker.rs               # Network Ad & Tracker classifier
    ├── security.rs              # Safe Browsing & dangerous extension scanner
    └── palette.rs               # Adaptive Background Color Extractor (matches buttons to wallpaper)

app/src/main/java/com/veyra/browser/
├── rust/VeyraNative.kt          # JNI bridge + background pixel sampler
├── MainActivity.kt              # Edge-to-edge host, Activity WebView context & shortcuts
├── VeyraApplication.kt          # Dependency container
├── data/                        # Room DB, DataStore Settings, AES-256 Keystore CredentialVault
├── engine/                      # WebViewPool (thread-safe), ReaderMode, PageTranslator, DevTools, Downloads
└── ui/                          # Adaptive Liquid Glass Theme, Start Page, Tab Switcher, Settings
```

---

## Installation Instructions

### Option 1: Download Prebuilt APK from GitHub Actions
1. Open the **Actions** tab on [github.com/XclassicgRBLX1/Veyra-Browser](https://github.com/XclassicgRBLX1/Veyra-Browser).
2. Select the latest successful **VEYRA Browser Android CI & Release** workflow run.
3. Under **Artifacts**, download **`VEYRA-Browser-release-apk`** (or **`VEYRA-Browser-debug-apk`**).
4. Extract the `.apk` file on your Android device (Android 8.0 / API 26 or newer) and tap to install (allow *Install unknown apps* if prompted).

### Option 2: Build Locally from Source
Requirements: **JDK 17**, **Android SDK (Platform 35, Build-Tools 35.0.0)**, **Gradle 8.11+**.

```bash
git clone https://github.com/XclassicgRBLX1/Veyra-Browser.git
cd Veyra-Browser
gradle testDebugUnitTest
gradle assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```
