use crate::extensions::built_in_extensions;
use crate::model::{
    AutofillProfile, BookmarkItem, BrowserExtension, BrowserSettings, ClosedTabRecord,
    CustomThemePreset, DownloadItem, HistoryItem, QuickNote, ReadingListItem, SavedCredential,
    ShortcutItem, SitePermission, TabGroup, Workspace,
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
            if !data.extensions.iter().any(|e| e.id == builtin.id) {
                data.extensions.push(builtin);
            }
        }
    }
    if data.custom_themes.is_empty() {
        data.custom_themes = default_theme_presets();
    }
    if data.shortcuts.is_empty() {
        data.shortcuts = default_shortcuts();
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

fn default_shortcuts() -> Vec<ShortcutItem> {
    vec![
        ShortcutItem { id: 1, title: "Wikipedia".into(), url: "https://www.wikipedia.org".into(), color_hex: 0xFF818CF8, sort_order: 0 },
        ShortcutItem { id: 2, title: "GitHub".into(), url: "https://github.com".into(), color_hex: 0xFFD95BFF, sort_order: 1 },
        ShortcutItem { id: 3, title: "YouTube".into(), url: "https://m.youtube.com".into(), color_hex: 0xFFFF4D6D, sort_order: 2 },
        ShortcutItem { id: 4, title: "DuckDuckGo".into(), url: "https://duckduckgo.com".into(), color_hex: 0xFFFF9F43, sort_order: 3 },
        ShortcutItem { id: 5, title: "Hacker News".into(), url: "https://news.ycombinator.com".into(), color_hex: 0xFFFF7849, sort_order: 4 },
        ShortcutItem { id: 6, title: "MDN Web".into(), url: "https://developer.mozilla.org".into(), color_hex: 0xFF38E4FF, sort_order: 5 },
    ]
}

fn default_persisted_data() -> PersistedData {
    let mut data = PersistedData {
        workspaces: default_workspaces(),
        active_workspace_id: "ws_personal".into(),
        tab_groups: default_tab_groups(),
        extensions: built_in_extensions(),
        custom_themes: default_theme_presets(),
        shortcuts: default_shortcuts(),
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
