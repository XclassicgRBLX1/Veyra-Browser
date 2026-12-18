use crate::extensions::{built_in_extensions, default_extension_profiles};
use crate::model::{
    AutofillProfile, BookmarkItem, BrowserExtension, BrowserSettings, ClosedTabRecord,
    CommandActionConfig, CustomCommandShortcut, CustomThemePreset, DownloadItem,
    ExtensionExecutionLog, ExtensionProfile, FaviconEntry, HistoryItem, QuickNote,
    ReadingListItem, SavedCredential, ShortcutItem, SitePermission, TabGroup, Workspace,
};
use aes_gcm::aead::{Aead, KeyInit};
use aes_gcm::{Aes256Gcm, Nonce};
use serde::{Deserialize, Serialize};
use std::fs;
use std::io::Write;
use std::path::{Path, PathBuf};

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(default)]
pub struct PersistedData {
    pub settings: BrowserSettings,
    pub workspaces: Vec<Workspace>,
    pub active_workspace_id: String,
    pub tab_groups: Vec<TabGroup>,
    pub extensions: Vec<BrowserExtension>,
    pub extension_profiles: Vec<ExtensionProfile>,
    pub extension_logs: Vec<ExtensionExecutionLog>,
    pub favicon_cache: Vec<FaviconEntry>,
    pub custom_themes: Vec<CustomThemePreset>,
    pub reading_list: Vec<ReadingListItem>,
    pub quick_notes: Vec<QuickNote>,
    pub bookmarks: Vec<BookmarkItem>,
    pub history: Vec<HistoryItem>,
    pub downloads: Vec<DownloadItem>,
    pub site_permissions: Vec<SitePermission>,
    pub shortcuts: Vec<ShortcutItem>,
    pub closed_tabs: Vec<ClosedTabRecord>,
    pub session_urls: Vec<String>,
    pub last_session_urls: Vec<String>,
    pub last_command_category: String,
    pub command_actions: Vec<CommandActionConfig>,
    pub custom_command_shortcuts: Vec<CustomCommandShortcut>,
    pub total_ads_blocked: u64,
    pub total_trackers_blocked: u64,
    pub next_id: u64,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(default)]
pub struct VaultPayload {
    pub credentials: Vec<SavedCredential>,
    pub autofill_profile: AutofillProfile,
}

pub struct RustStorage {
    base_dir: PathBuf,
    master_key: [u8; 32],
}

impl RustStorage {
    pub fn new(base_dir: &Path) -> Self {
        let _ = fs::create_dir_all(base_dir);
        let master_key = load_or_create_key(&base_dir.join("vault.key"));
        Self {
            base_dir: base_dir.to_path_buf(),
            master_key,
        }
    }

    pub fn load_data(&self) -> PersistedData {
        let path = self.base_dir.join("veyra_state.json");
        let mut data = match fs::read(path) {
            Ok(bytes) => serde_json::from_slice::<PersistedData>(&bytes)
                .unwrap_or_else(|_| default_persisted_data()),
            Err(_) => default_persisted_data(),
        };
        ensure_defaults(&mut data);
        data
    }

    pub fn save_data(&self, data: &PersistedData) {
        if let Ok(json) = serde_json::to_vec(data) {
            let _ = atomic_write(&self.base_dir.join("veyra_state.json"), &json);
        }
    }

    pub fn load_vault(&self) -> VaultPayload {
        let path = self.base_dir.join("veyra_vault.enc");
        let Ok(blob) = fs::read(path) else {
            return VaultPayload::default();
        };
        if blob.len() <= 12 {
            return VaultPayload::default();
        }
        let (nonce_bytes, cipher_bytes) = blob.split_at(12);
        let cipher = Aes256Gcm::new_from_slice(&self.master_key).expect("32-byte key");
        let nonce = Nonce::from_slice(nonce_bytes);
        let Ok(plain) = cipher.decrypt(nonce, cipher_bytes) else {
            return VaultPayload::default();
        };
        serde_json::from_slice::<VaultPayload>(&plain).unwrap_or_default()
    }

    pub fn save_vault(&self, vault: &VaultPayload) {
        let Ok(plain) = serde_json::to_vec(vault) else {
            return;
        };
        let mut nonce_bytes = [0u8; 12];
        if getrandom::getrandom(&mut nonce_bytes).is_err() {
            return;
        }
        let cipher = Aes256Gcm::new_from_slice(&self.master_key).expect("32-byte key");
        let nonce = Nonce::from_slice(&nonce_bytes);
        if let Ok(encrypted) = cipher.encrypt(nonce, plain.as_slice()) {
            let mut blob = Vec::with_capacity(12 + encrypted.len());
            blob.extend_from_slice(&nonce_bytes);
            blob.extend_from_slice(&encrypted);
            let _ = atomic_write(&self.base_dir.join("veyra_vault.enc"), &blob);
        }
    }
}

fn ensure_defaults(data: &mut PersistedData) {
    if data.workspaces.is_empty() {
        data.workspaces = default_workspaces();
    }
    if data.active_workspace_id.is_empty()
        || !data.workspaces.iter().any(|w| w.id == data.active_workspace_id)
    {
        data.active_workspace_id = data.workspaces[0].id.clone();
    }
    if data.tab_groups.is_empty() {
        data.tab_groups = default_tab_groups();
    }
    if data.extensions.is_empty() {
        data.extensions = built_in_extensions();
    } else {
        for builtin in built_in_extensions() {
            if let Some(existing) = data.extensions.iter_mut().find(|e| e.id == builtin.id) {
                existing.latest_version = builtin.latest_version.or(existing.latest_version.clone());
                existing.update_notes = if !builtin.update_notes.is_empty() { builtin.update_notes } else { existing.update_notes.clone() };
                existing.verified = builtin.verified;
                existing.featured = builtin.featured;
                existing.popular = builtin.popular;
                existing.recently_added = builtin.recently_added;
                if existing.icon_key == "Extension" || existing.icon_key.is_empty() {
                    existing.icon_key = builtin.icon_key;
                }
                if existing.permissions.is_empty() {
                    existing.permissions = builtin.permissions;
                }
                if existing.privacy_note.is_empty() {
                    existing.privacy_note = builtin.privacy_note;
                }
                // Upgrade legacy category labels cleanly
                existing.category = match existing.category.as_str() {
                    "Privacy" => "Privacy & Security".into(),
                    "Appearance" => "Customization".into(),
                    "Reading" => "Accessibility".into(),
                    "Media" => "Media & Video".into(),
                    _ => existing.category.clone(),
                };
            } else {
                data.extensions.push(builtin);
            }
        }
    }
    if data.extension_profiles.is_empty() {
        data.extension_profiles = default_extension_profiles();
    }
    if data.custom_themes.is_empty() {
        data.custom_themes = default_theme_presets();
    }
    if data.shortcuts.is_empty() {
        data.shortcuts = default_shortcuts();
    }
    if data.last_command_category.is_empty() {
        data.last_command_category = "all".into();
    }
    if data.command_actions.is_empty() {
        data.command_actions = default_command_actions();
    } else {
        let mut next_order = data
            .command_actions
            .iter()
            .map(|a| a.sort_order)
            .max()
            .unwrap_or(0)
            + 1;
        for def in default_command_actions() {
            if !data.command_actions.iter().any(|a| a.id == def.id) {
                let mut added = def;
                added.sort_order = next_order;
                next_order += 1;
                data.command_actions.push(added);
            }
        }
    }
    if data.next_id < 100 {
        data.next_id = 100;
    }
}

fn default_workspaces() -> Vec<Workspace> {
    vec![
        Workspace {
            id: "ws_personal".into(),
            name: "Personal".into(),
            icon_name: "Home".into(),
            color_argb: 0xFFD95BFF,
        },
        Workspace {
            id: "ws_school".into(),
            name: "School".into(),
            icon_name: "School".into(),
            color_argb: 0xFF38E4FF,
        },
        Workspace {
            id: "ws_work".into(),
            name: "Work".into(),
            icon_name: "Work".into(),
            color_argb: 0xFF2EE59D,
        },
        Workspace {
            id: "ws_gaming".into(),
            name: "Gaming".into(),
            icon_name: "Gamepad".into(),
            color_argb: 0xFFFF7849,
        },
    ]
}

fn default_tab_groups() -> Vec<TabGroup> {
    vec![
        TabGroup {
            id: "grp_school".into(),
            name: "School".into(),
            category: "School".into(),
            color_argb: 0xFF3B82F6,
            collapsed: false,
            workspace_id: "ws_personal".into(),
        },
        TabGroup {
            id: "grp_gaming".into(),
            name: "Gaming".into(),
            category: "Gaming".into(),
            color_argb: 0xFFEC4899,
            collapsed: false,
            workspace_id: "ws_personal".into(),
        },
        TabGroup {
            id: "grp_work".into(),
            name: "Work".into(),
            category: "Work".into(),
            color_argb: 0xFF22C55E,
            collapsed: false,
            workspace_id: "ws_personal".into(),
        },
        TabGroup {
            id: "grp_entertainment".into(),
            name: "Entertainment".into(),
            category: "Entertainment".into(),
            color_argb: 0xFFF59E0B,
            collapsed: false,
            workspace_id: "ws_personal".into(),
        },
    ]
}

fn default_theme_presets() -> Vec<CustomThemePreset> {
    vec![
        CustomThemePreset {
            id: "preset_veyra_obsidian".into(),
            name: "Veyra Obsidian".into(),
            primary_argb: 0xFFD95BFF,
            secondary_argb: 0xFF6B8CFF,
            surface_argb: 0xFF10141B,
            glass_intensity: 0.84,
            glass_refraction: 0.72,
            corner_radius_dp: 18.0,
            is_dark: true,
        },
        CustomThemePreset {
            id: "preset_emerald_hud".into(),
            name: "Emerald HUD".into(),
            primary_argb: 0xFF7BE838,
            secondary_argb: 0xFF22D3EE,
            surface_argb: 0xFF0D1510,
            glass_intensity: 0.82,
            glass_refraction: 0.80,
            corner_radius_dp: 20.0,
            is_dark: true,
        },
        CustomThemePreset {
            id: "preset_midnight_cobalt".into(),
            name: "Midnight Cobalt".into(),
            primary_argb: 0xFF5B7FFF,
            secondary_argb: 0xFFA855F7,
            surface_argb: 0xFF0E1122,
            glass_intensity: 0.88,
            glass_refraction: 0.75,
            corner_radius_dp: 16.0,
            is_dark: true,
        },
        CustomThemePreset {
            id: "preset_daylight_quartz".into(),
            name: "Daylight Quartz".into(),
            primary_argb: 0xFF2563EB,
            secondary_argb: 0xFF0EA5E9,
            surface_argb: 0xFFF4F7FB,
            glass_intensity: 0.86,
            glass_refraction: 0.65,
            corner_radius_dp: 18.0,
            is_dark: false,
        },
    ]
}

pub fn default_command_actions() -> Vec<CommandActionConfig> {
    let specs = [
        // 1. Page Actions
        ("find_in_page", "Find in Page", "Search text on page", "page_actions", "Search", false),
        ("reader_mode", "Reader Mode", "Clean distraction-free view", "page_actions", "AutoStories", true),
        ("translate", "Translate Page", "Instant language translation", "page_actions", "Translate", false),
        ("desktop_site", "Desktop Site", "Full 1280px desktop layout", "page_actions", "DesktopWindows", true),
        ("fullscreen", "Fullscreen", "Immersive viewport mode", "page_actions", "Fullscreen", false),
        ("pip_mode", "PiP Window", "Floating Picture-in-Picture", "page_actions", "PictureInPictureAlt", false),
        ("share", "Share Page", "Send URL or link", "page_actions", "Share", false),
        // 2. Browser Tools
        ("extensions", "Extensions", "Manage CSS & JS add-ons", "browser_tools", "Extension", true),
        ("quick_notes", "Quick Notes", "Capture page-linked notes", "browser_tools", "EditNote", false),
        ("qr_code", "QR Code", "Generate offline URL QR", "browser_tools", "QrCode2", false),
        ("app_mode", "App Mode", "Minimal app window chrome", "browser_tools", "Apps", false),
        ("install_app", "Install App", "Pin site to home screen", "browser_tools", "AddToHomeScreen", false),
        ("dev_tools", "Web DevTools", "DOM, Console & Network", "browser_tools", "Code", false),
        // 3. Library
        ("toggle_bookmark", "Bookmark Page", "Save or remove current site", "library", "BookmarkBorder", true),
        ("bookmarks", "Bookmarks", "Saved pages & folders", "library", "Bookmark", false),
        ("save_reading_list", "Save for Later", "Queue into Reading List", "library", "Bookmarks", false),
        ("reading_list", "Reading List", "Offline saved articles", "library", "MenuBook", false),
        ("history", "History", "Recent visited websites", "library", "History", false),
        ("downloads", "Downloads", "Queue, pause & resume files", "library", "Download", true),
        // 4. Privacy & Security
        ("new_private_tab", "Private Tab", "Incognito no-history tab", "privacy_security", "VisibilityOff", true),
        ("site_shield", "Site Shield", "Trackers, ads & permissions", "privacy_security", "Shield", false),
        ("passwords", "Passwords", "AES-256-GCM vault & logins", "privacy_security", "Key", false),
        ("settings", "Settings", "Privacy, engine & backups", "privacy_security", "Settings", false),
        // 5. Appearance
        ("theme_studio", "Theme Studio", "Palettes, glass & toolbars", "appearance", "Palette", true),
        ("backgrounds", "Backgrounds", "Wallpapers, videos & blur", "appearance", "Wallpaper", false),
        ("liquid_glass_toggle", "Liquid Glass", "Toggle translucent glass UI", "appearance", "BlurOn", false),
        ("dark_reader_toggle", "Dark Reader", "Toggle night CSS filter", "appearance", "DarkMode", false),
        // 6. Tab Management
        ("new_tab", "New Tab", "Open fresh start page", "tab_management", "Add", true),
        ("duplicate_tab", "Duplicate Tab", "Clone active tab URL", "tab_management", "ContentCopy", false),
        ("split_screen", "Split Screen", "Dual side-by-side browsing", "tab_management", "Splitscreen", true),
        ("vertical_sidebar", "Vertical Tabs", "Groups, workspaces & drag", "tab_management", "ViewSidebar", false),
        ("tab_switcher", "Tab Grid", "Visual open & closed tabs", "tab_management", "GridView", false),
        ("sleep_tab", "Sleep Tab", "Suspend WebView to save RAM", "tab_management", "Bedtime", false),
    ];

    specs
        .into_iter()
        .enumerate()
        .map(|(i, (id, title, subtitle, category, icon_key, pinned))| CommandActionConfig {
            id: id.into(),
            title: title.into(),
            subtitle: subtitle.into(),
            category: category.into(),
            icon_key: icon_key.into(),
            visible: true,
            pinned,
            sort_order: i as i32,
        })
        .collect()
}

fn default_shortcuts() -> Vec<ShortcutItem> {
    vec![
        ShortcutItem { id: 1, title: "Wikipedia".into(), url: "https://www.wikipedia.org".into(), favicon_url: Some("https://www.wikipedia.org/static/favicon/wikipedia.ico".into()), color_hex: 0xFF818CF8, sort_order: 0 },
        ShortcutItem { id: 2, title: "GitHub".into(), url: "https://github.com".into(), favicon_url: Some("https://github.githubassets.com/favicons/favicon.png".into()), color_hex: 0xFFD95BFF, sort_order: 1 },
        ShortcutItem { id: 3, title: "YouTube".into(), url: "https://m.youtube.com".into(), favicon_url: Some("https://www.youtube.com/s/desktop/f506bd45/img/favicon_144.png".into()), color_hex: 0xFFFF4D6D, sort_order: 2 },
        ShortcutItem { id: 4, title: "DuckDuckGo".into(), url: "https://duckduckgo.com".into(), favicon_url: Some("https://duckduckgo.com/favicon.ico".into()), color_hex: 0xFFFF9F43, sort_order: 3 },
        ShortcutItem { id: 5, title: "Hacker News".into(), url: "https://news.ycombinator.com".into(), favicon_url: Some("https://news.ycombinator.com/favicon.ico".into()), color_hex: 0xFFFF7849, sort_order: 4 },
        ShortcutItem { id: 6, title: "MDN Web".into(), url: "https://developer.mozilla.org".into(), favicon_url: Some("https://developer.mozilla.org/favicon-48x48.png".into()), color_hex: 0xFF38E4FF, sort_order: 5 },
    ]
}

fn default_persisted_data() -> PersistedData {
    let mut data = PersistedData {
        workspaces: default_workspaces(),
        active_workspace_id: "ws_personal".into(),
        tab_groups: default_tab_groups(),
        extensions: built_in_extensions(),
        extension_profiles: default_extension_profiles(),
        extension_logs: Vec::new(),
        favicon_cache: Vec::new(),
        custom_themes: default_theme_presets(),
        shortcuts: default_shortcuts(),
        last_command_category: "all".into(),
        command_actions: default_command_actions(),
        custom_command_shortcuts: Vec::new(),
        next_id: 100,
        ..PersistedData::default()
    };
    ensure_defaults(&mut data);
    data
}

fn load_or_create_key(path: &Path) -> [u8; 32] {
    if let Ok(bytes) = fs::read(path) {
        if bytes.len() == 32 {
            let mut key = [0u8; 32];
            key.copy_from_slice(&bytes);
            return key;
        }
    }
    let mut key = [0u8; 32];
    if getrandom::getrandom(&mut key).is_err() {
        key = *b"veyra_fallback_32_byte_key_00001";
    }
    let _ = atomic_write(path, &key);
    key
}

fn atomic_write(path: &Path, bytes: &[u8]) -> std::io::Result<()> {
    let tmp = path.with_extension("tmp");
    let mut file = fs::File::create(&tmp)?;
    file.write_all(bytes)?;
    file.sync_all()?;
    fs::rename(tmp, path)?;
    Ok(())
}
