use crate::model::{
    AutofillProfile, BookmarkItem, BrowserSettings, ClosedTabRecord, DownloadItem, HistoryItem,
    SavedCredential, ShortcutItem, SitePermission,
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
    pub bookmarks: Vec<BookmarkItem>,
    pub history: Vec<HistoryItem>,
    pub downloads: Vec<DownloadItem>,
    pub site_permissions: Vec<SitePermission>,
    pub shortcuts: Vec<ShortcutItem>,
    pub closed_tabs: Vec<ClosedTabRecord>,
    pub session_urls: Vec<String>,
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
        let Ok(bytes) = fs::read(path) else {
            return default_persisted_data();
        };
        serde_json::from_slice::<PersistedData>(&bytes).unwrap_or_else(|_| default_persisted_data())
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

fn default_persisted_data() -> PersistedData {
    PersistedData {
        shortcuts: vec![
            ShortcutItem { id: 1, title: "Wikipedia".into(), url: "https://www.wikipedia.org".into(), color_hex: 0xFF818CF8, sort_order: 0 },
            ShortcutItem { id: 2, title: "GitHub".into(), url: "https://github.com".into(), color_hex: 0xFFD95BFF, sort_order: 1 },
            ShortcutItem { id: 3, title: "YouTube".into(), url: "https://m.youtube.com".into(), color_hex: 0xFFFF4D6D, sort_order: 2 },
            ShortcutItem { id: 4, title: "DuckDuckGo".into(), url: "https://duckduckgo.com".into(), color_hex: 0xFFFF9F43, sort_order: 3 },
            ShortcutItem { id: 5, title: "Hacker News".into(), url: "https://news.ycombinator.com".into(), color_hex: 0xFFFF7849, sort_order: 4 },
            ShortcutItem { id: 6, title: "MDN Web".into(), url: "https://developer.mozilla.org".into(), color_hex: 0xFF38E4FF, sort_order: 5 },
        ],
        next_id: 10,
        ..PersistedData::default()
    }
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
