use crate::liquid_glass::ThemeGlassBundle;
use crate::model::{
    AutofillProfile, BookmarkItem, BrowserSettings, BrowserTab, ClosedTabRecord,
    DevToolsConsoleEntry, DevToolsNetworkEntry, DownloadItem, DownloadStatus, HistoryItem,
    SavedCredential, SearchEngine, ShortcutItem, SitePermission, StartupBehavior, ThemeMode,
};
use crate::palette::{extract_adaptive_palette, AdaptivePalette};
use crate::storage::{PersistedData, RustStorage, VaultPayload};
use crate::url_engine::{extract_host, format_display_host, resolve_input_to_url};
use serde::{Deserialize, Serialize};
use std::collections::VecDeque;
use std::path::Path;
use std::time::{SystemTime, UNIX_EPOCH};

#[derive(Debug, Clone, Serialize)]
pub struct BrowserSnapshot {
    pub settings: BrowserSettings,
    pub tabs: Vec<BrowserTab>,
    pub active_tab_id: String,
    pub bookmarks: Vec<BookmarkItem>,
    pub history: Vec<HistoryItem>,
    pub frequently_visited: Vec<HistoryItem>,
    pub recently_visited: Vec<HistoryItem>,
    pub downloads: Vec<DownloadItem>,
    pub site_permissions: Vec<SitePermission>,
    pub shortcuts: Vec<ShortcutItem>,
    pub closed_tabs: Vec<ClosedTabRecord>,
    pub credentials: Vec<SavedCredential>,
    pub autofill_profile: AutofillProfile,
    pub total_ads_blocked: u64,
    pub total_trackers_blocked: u64,
    pub console_logs: Vec<DevToolsConsoleEntry>,
    pub network_logs: Vec<DevToolsNetworkEntry>,
    pub adaptive_palette: AdaptivePalette,
    pub glass_bundle: ThemeGlassBundle,
    pub tabs_to_destroy: Vec<String>,
    pub toast: Option<String>,
}

#[derive(Debug, Deserialize)]
#[serde(tag = "type", rename_all = "snake_case")]
pub enum BrowserAction {
    NewTab {
        url: Option<String>,
        is_private: bool,
        in_background: bool,
    },
    SwitchTab {
        tab_id: String,
    },
    CloseTab {
        tab_id: String,
    },
    DuplicateTab {
        tab_id: String,
    },
    CloseAllTabs {
        private_only: bool,
    },
    RestoreClosedTab {
        id: String,
    },
    ClearClosedTabs,
    Navigate {
        tab_id: Option<String>,
        input: String,
    },
    GoHome {
        tab_id: Option<String>,
    },
    UpdateTabState {
        tab_id: String,
        url: Option<String>,
        title: Option<String>,
        is_start_page: Option<bool>,
        can_go_back: Option<bool>,
        can_go_forward: Option<bool>,
        is_loading: Option<bool>,
        progress: Option<i32>,
        is_reader_available: Option<bool>,
        is_reader_active: Option<bool>,
        is_desktop_mode: Option<bool>,
        zoom_percent: Option<i32>,
        safe_browsing_threat_url: Option<String>,
        clear_threat: bool,
        blocked_popup_url: Option<String>,
        clear_popup_banner: bool,
        is_translated: Option<bool>,
        translated_language: Option<String>,
    },
    RecordVisit {
        title: String,
        url: String,
    },
    RecordBlocked {
        tab_id: String,
        category: i32,
    },
    ToggleBookmarkActive,
    AddBookmark {
        title: String,
        url: String,
        folder: String,
    },
    DeleteBookmark {
        id: u64,
    },
    ImportBookmarksHtml {
        html: String,
    },
    DeleteHistoryItem {
        id: u64,
    },
    ClearHistorySince {
        since_ms: u64,
    },
    AddShortcut {
        title: String,
        url: String,
        color_hex: u64,
    },
    DeleteShortcut {
        id: u64,
    },
    UpsertSitePermission {
        permission: SitePermission,
    },
    DeleteSitePermission {
        origin: String,
    },
    AddDownload {
        file_name: String,
        url: String,
        mime_type: String,
        system_download_id: i64,
    },
    UpdateDownloadBySystemId {
        system_download_id: i64,
        status: DownloadStatus,
        downloaded_bytes: i64,
        total_bytes: i64,
        local_uri: Option<String>,
    },
    DeleteDownload {
        id: u64,
    },
    ClearDownloads,
    SaveCredential {
        origin: String,
        username: String,
        password: String,
    },
    DeleteCredential {
        id: String,
    },
    SaveAutofillProfile {
        profile: AutofillProfile,
    },
    UpdateSettings {
        settings: BrowserSettings,
    },
    ResetSettings,
    AddCustomSearchEngine {
        name: String,
        template: String,
    },
    DeleteCustomSearchEngine {
        id: String,
    },
    UpdateBackgroundPixels {
        pixels: Vec<i32>,
    },
    LogConsole {
        level: String,
        message: String,
        source: String,
        line: i32,
    },
    LogNetwork {
        url: String,
        method: String,
        resource_type: String,
        blocked: bool,
    },
    ClearConsole,
    ClearNetwork,
    SetSystemDark {
        is_dark: bool,
    },
    AppBackgrounded,
    ClearPendingToast,
}

pub struct BrowserCore {
    storage: RustStorage,
    data: PersistedData,
    vault: VaultPayload,
    tabs: Vec<BrowserTab>,
    active_tab_id: String,
    console_logs: VecDeque<DevToolsConsoleEntry>,
    network_logs: VecDeque<DevToolsNetworkEntry>,
    adaptive_palette: AdaptivePalette,
    system_is_dark: bool,
    tabs_to_destroy: Vec<String>,
    toast: Option<String>,
    uid_counter: u64,
}

impl BrowserCore {
    pub fn init(data_dir: &Path, system_is_dark: bool) -> Self {
        let storage = RustStorage::new(data_dir);
        let data = storage.load_data();
        let vault = storage.load_vault();
        let mut uid_counter = data.next_id.max(100);

        let mut tabs = Vec::new();
        match data.settings.startup_behavior {
            StartupBehavior::RestoreTabs if !data.session_urls.is_empty() => {
                for url in data.session_urls.iter().take(12) {
                    uid_counter += 1;
                    tabs.push(BrowserTab {
                        id: format!("tab_{uid_counter}"),
                        title: format_display_host(url),
                        url: url.clone(),
                        is_private: false,
                        is_start_page: false,
                        can_go_back: false,
                        can_go_forward: false,
                        is_loading: true,
                        progress: 10,
                        zoom_percent: data.settings.default_zoom_percent,
                        is_desktop_mode: false,
                        is_reader_mode_available: false,
                        is_reader_mode_active: false,
                        blocked_ads_count: 0,
                        blocked_popups_count: 0,
                        last_blocked_popup_url: None,
                        safe_browsing_threat_url: None,
                        is_translated: false,
                        translated_language: None,
                        last_accessed_at: now_ms(),
                        is_hibernated: false,
                    });
                }
            }
            StartupBehavior::CustomUrl if !data.settings.custom_homepage_url.trim().is_empty() => {
                let resolved = resolve_input_to_url(
                    &data.settings.custom_homepage_url,
                    &data.settings.active_search_engine().search_url_template,
                    data.settings.https_first_enabled,
                );
                uid_counter += 1;
                tabs.push(BrowserTab {
                    id: format!("tab_{uid_counter}"),
                    title: format_display_host(&resolved),
                    url: resolved,
                    is_private: false,
                    is_start_page: false,
                    can_go_back: false,
                    can_go_forward: false,
                    is_loading: true,
                    progress: 10,
                    zoom_percent: data.settings.default_zoom_percent,
                    is_desktop_mode: false,
                    is_reader_mode_available: false,
                    is_reader_mode_active: false,
                    blocked_ads_count: 0,
                    blocked_popups_count: 0,
                    last_blocked_popup_url: None,
                    safe_browsing_threat_url: None,
                    is_translated: false,
                    translated_language: None,
                    last_accessed_at: now_ms(),
                    is_hibernated: false,
                });
            }
            _ => {}
        }

        if tabs.is_empty() {
            uid_counter += 1;
            tabs.push(new_start_tab(
                format!("tab_{uid_counter}"),
                false,
                data.settings.default_zoom_percent,
            ));
        }

        let active_tab_id = tabs[0].id.clone();
        let (p, s) = data.settings.accent_preset.colors();
        let adaptive_palette = AdaptivePalette::from_manual(p, s, system_is_dark);

        Self {
            storage,
            data,
            vault,
            tabs,
            active_tab_id,
            console_logs: VecDeque::with_capacity(160),
            network_logs: VecDeque::with_capacity(200),
            adaptive_palette,
            system_is_dark,
            tabs_to_destroy: Vec::new(),
            toast: None,
            uid_counter,
        }
    }

    pub fn snapshot(&mut self) -> BrowserSnapshot {
        let mut freq = self.data.history.clone();
        freq.sort_by(|a, b| {
            b.visit_count
                .cmp(&a.visit_count)
                .then(b.last_visited_at.cmp(&a.last_visited_at))
        });
        freq.truncate(8);

        let mut recent = self.data.history.clone();
        recent.sort_by(|a, b| b.last_visited_at.cmp(&a.last_visited_at));
        recent.truncate(8);

        let mut hist_sorted = self.data.history.clone();
        hist_sorted.sort_by(|a, b| b.last_visited_at.cmp(&a.last_visited_at));
        hist_sorted.truncate(400);

        let is_dark = match self.data.settings.theme_mode {
            ThemeMode::Dark => true,
            ThemeMode::Light => false,
            ThemeMode::System => self.system_is_dark,
        };
        let active_is_private = self
            .tabs
            .iter()
            .find(|t| t.id == self.active_tab_id)
            .map(|t| t.is_private)
            .unwrap_or(false);

        let effective_palette = if active_is_private {
            AdaptivePalette::from_manual(0xFFB3_7CFF, 0xFF6B_5BFF, is_dark)
        } else if self.data.settings.auto_match_background_buttons {
            self.adaptive_palette
        } else {
            let (p, s) = self.data.settings.accent_preset.colors();
            AdaptivePalette::from_manual(p, s, is_dark)
        };

        let glass_bundle = ThemeGlassBundle::build(
            &effective_palette,
            is_dark,
            self.data.settings.glass_intensity,
            self.data.settings.glass_refraction_strength,
            self.data.settings.high_contrast_glass,
        );

        let destroy_list = std::mem::take(&mut self.tabs_to_destroy);
        let toast = self.toast.take();

        BrowserSnapshot {
            settings: self.data.settings.clone(),
            tabs: self.tabs.clone(),
            active_tab_id: self.active_tab_id.clone(),
            bookmarks: self.data.bookmarks.clone(),
            history: hist_sorted,
            frequently_visited: freq,
            recently_visited: recent,
            downloads: self.data.downloads.clone(),
            site_permissions: self.data.site_permissions.clone(),
            shortcuts: self.data.shortcuts.clone(),
            closed_tabs: self.data.closed_tabs.clone(),
            credentials: self.vault.credentials.clone(),
            autofill_profile: self.vault.autofill_profile.clone(),
            total_ads_blocked: self.data.total_ads_blocked,
            total_trackers_blocked: self.data.total_trackers_blocked,
            console_logs: self.console_logs.iter().cloned().collect(),
            network_logs: self.network_logs.iter().cloned().collect(),
            adaptive_palette: effective_palette,
            glass_bundle,
            tabs_to_destroy: destroy_list,
            toast,
        }
    }

    pub fn dispatch(&mut self, action: BrowserAction) {
        let mut persist_state = false;
        let mut persist_vault = false;

        match action {
            BrowserAction::NewTab {
                url,
                is_private,
                in_background,
            } => {
                self.uid_counter += 1;
                let id = format!("tab_{}", self.uid_counter);
                let tab = if let Some(raw) = url.filter(|u| !u.trim().is_empty()) {
                    let resolved = resolve_input_to_url(
                        &raw,
                        &self.data.settings.active_search_engine().search_url_template,
                        self.data.settings.https_first_enabled,
                    );
                    BrowserTab {
                        id: id.clone(),
                        title: format_display_host(&resolved),
                        url: resolved,
                        is_private,
                        is_start_page: false,
                        can_go_back: false,
                        can_go_forward: false,
                        is_loading: true,
                        progress: 10,
                        zoom_percent: self.data.settings.default_zoom_percent,
                        is_desktop_mode: false,
                        is_reader_mode_available: false,
                        is_reader_mode_active: false,
                        blocked_ads_count: 0,
                        blocked_popups_count: 0,
                        last_blocked_popup_url: None,
                        safe_browsing_threat_url: None,
                        is_translated: false,
                        translated_language: None,
                        last_accessed_at: now_ms(),
                        is_hibernated: false,
                    }
                } else {
                    new_start_tab(id.clone(), is_private, self.data.settings.default_zoom_percent)
                };
                self.tabs.push(tab);
                if !in_background {
                    self.active_tab_id = id;
                }
                self.hibernate_excess_tabs();
                self.sync_session_urls();
                persist_state = true;
            }
            BrowserAction::SwitchTab { tab_id } => {
                if self.tabs.iter().any(|t| t.id == tab_id) {
                    self.active_tab_id = tab_id.clone();
                    if let Some(t) = self.tabs.iter_mut().find(|t| t.id == tab_id) {
                        t.last_accessed_at = now_ms();
                        t.is_hibernated = false;
                    }
                    self.hibernate_excess_tabs();
                }
            }
            BrowserAction::CloseTab { tab_id } => {
                if let Some(pos) = self.tabs.iter().position(|t| t.id == tab_id) {
                    let removed = self.tabs.remove(pos);
                    self.tabs_to_destroy.push(removed.id.clone());
                    if !removed.is_private && !removed.is_start_page && !removed.url.is_empty() {
                        self.data.closed_tabs.insert(
                            0,
                            ClosedTabRecord {
                                id: removed.id,
                                title: removed.title,
                                url: removed.url,
                                is_private: false,
                                closed_at: now_ms(),
                            },
                        );
                        self.data.closed_tabs.truncate(25);
                    }
                    if self.tabs.is_empty() {
                        self.uid_counter += 1;
                        let fresh = new_start_tab(
                            format!("tab_{}", self.uid_counter),
                            false,
                            self.data.settings.default_zoom_percent,
                        );
                        self.active_tab_id = fresh.id.clone();
                        self.tabs.push(fresh);
                    } else if self.active_tab_id == tab_id {
                        self.active_tab_id = self.tabs.last().unwrap().id.clone();
                    }
                    self.sync_session_urls();
                    persist_state = true;
                }
            }
            BrowserAction::DuplicateTab { tab_id } => {
                if let Some(idx) = self.tabs.iter().position(|t| t.id == tab_id) {
                    let mut copy = self.tabs[idx].clone();
                    self.uid_counter += 1;
                    copy.id = format!("tab_{}", self.uid_counter);
                    copy.is_loading = !copy.is_start_page;
                    copy.progress = if copy.is_start_page { 0 } else { 10 };
                    copy.last_accessed_at = now_ms();
                    copy.is_hibernated = false;
                    let new_id = copy.id.clone();
                    self.tabs.insert(idx + 1, copy);
                    self.active_tab_id = new_id;
                    self.hibernate_excess_tabs();
                    self.sync_session_urls();
                    persist_state = true;
                }
            }
            BrowserAction::CloseAllTabs { private_only } => {
                let mut kept = Vec::new();
                for t in self.tabs.drain(..) {
                    if !private_only || t.is_private {
                        self.tabs_to_destroy.push(t.id);
                    } else {
                        kept.push(t);
                    }
                }
                self.tabs = kept;
                if self.tabs.is_empty() {
                    self.uid_counter += 1;
                    let fresh = new_start_tab(
                        format!("tab_{}", self.uid_counter),
                        false,
                        self.data.settings.default_zoom_percent,
                    );
                    self.active_tab_id = fresh.id.clone();
                    self.tabs.push(fresh);
                } else if !self.tabs.iter().any(|t| t.id == self.active_tab_id) {
                    self.active_tab_id = self.tabs.last().unwrap().id.clone();
                }
                self.sync_session_urls();
                persist_state = true;
            }
            BrowserAction::RestoreClosedTab { id } => {
                if let Some(pos) = self.data.closed_tabs.iter().position(|c| c.id == id) {
                    let rec = self.data.closed_tabs.remove(pos);
                    self.dispatch(BrowserAction::NewTab {
                        url: Some(rec.url),
                        is_private: false,
                        in_background: false,
                    });
                    return;
                }
            }
            BrowserAction::ClearClosedTabs => {
                self.data.closed_tabs.clear();
                persist_state = true;
            }
            BrowserAction::Navigate { tab_id, input } => {
                let target_id = tab_id.unwrap_or_else(|| self.active_tab_id.clone());
                let resolved = resolve_input_to_url(
                    &input,
                    &self.data.settings.active_search_engine().search_url_template,
                    self.data.settings.https_first_enabled,
                );
                if resolved.is_empty() {
                    return;
                }
                let threat = if self.data.settings.safe_browsing_enabled {
                    crate::security::assess_url(&resolved)
                } else {
                    None
                };
                if let Some(tab) = self.tabs.iter_mut().find(|t| t.id == target_id) {
                    tab.is_start_page = false;
                    tab.is_reader_mode_active = false;
                    tab.is_translated = false;
                    tab.translated_language = None;
                    tab.last_accessed_at = now_ms();
                    tab.is_hibernated = false;
                    if threat.is_some() {
                        tab.safe_browsing_threat_url = Some(resolved);
                        tab.is_loading = false;
                    } else {
                        tab.url = resolved.clone();
                        tab.title = format_display_host(&resolved);
                        tab.is_loading = true;
                        tab.progress = 10;
                        tab.safe_browsing_threat_url = None;
                    }
                }
                self.sync_session_urls();
                persist_state = true;
            }
            BrowserAction::GoHome { tab_id } => {
                let target_id = tab_id.unwrap_or_else(|| self.active_tab_id.clone());
                if let Some(tab) = self.tabs.iter_mut().find(|t| t.id == target_id) {
                    tab.is_start_page = true;
                    tab.title = if tab.is_private { "Private Tab".into() } else { "New Tab".into() };
                    tab.url.clear();
                    tab.is_loading = false;
                    tab.progress = 0;
                    tab.is_reader_mode_active = false;
                    tab.safe_browsing_threat_url = None;
                }
                self.sync_session_urls();
                persist_state = true;
            }
            BrowserAction::UpdateTabState {
                tab_id,
                url,
                title,
                is_start_page,
                can_go_back,
                can_go_forward,
                is_loading,
                progress,
                is_reader_available,
                is_reader_active,
                is_desktop_mode,
                zoom_percent,
                safe_browsing_threat_url,
                clear_threat,
                blocked_popup_url,
                clear_popup_banner,
                is_translated,
                translated_language,
            } => {
                if let Some(tab) = self.tabs.iter_mut().find(|t| t.id == tab_id) {
                    if let Some(u) = url {
                        tab.url = u;
                    }
                    if let Some(ti) = title {
                        tab.title = ti;
                    }
                    if let Some(sp) = is_start_page {
                        tab.is_start_page = sp;
                    }
                    if let Some(b) = can_go_back {
                        tab.can_go_back = b;
                    }
                    if let Some(f) = can_go_forward {
                        tab.can_go_forward = f;
                    }
                    if let Some(l) = is_loading {
                        tab.is_loading = l;
                    }
                    if let Some(p) = progress {
                        tab.progress = p;
                    }
                    if let Some(ra) = is_reader_available {
                        tab.is_reader_mode_available = ra;
                    }
                    if let Some(ract) = is_reader_active {
                        tab.is_reader_mode_active = ract;
                    }
                    if let Some(dm) = is_desktop_mode {
                        tab.is_desktop_mode = dm;
                    }
                    if let Some(zp) = zoom_percent {
                        tab.zoom_percent = zp.clamp(50, 200);
                    }
                    if clear_threat {
                        tab.safe_browsing_threat_url = None;
                    } else if let Some(th) = safe_browsing_threat_url {
                        tab.safe_browsing_threat_url = Some(th);
                    }
                    if clear_popup_banner {
                        tab.last_blocked_popup_url = None;
                    } else if let Some(pu) = blocked_popup_url {
                        tab.blocked_popups_count += 1;
                        tab.last_blocked_popup_url = Some(pu);
                    }
                    if let Some(tr) = is_translated {
                        tab.is_translated = tr;
                    }
                    if translated_language.is_some() {
                        tab.translated_language = translated_language;
                    }
                }
            }
            BrowserAction::RecordVisit { title, url } => {
                if url.starts_with("http") {
                    let now = now_ms();
                    if let Some(existing) = self.data.history.iter_mut().find(|h| h.url == url) {
                        if !title.trim().is_empty() {
                            existing.title = title;
                        }
                        existing.visit_count += 1;
                        existing.last_visited_at = now;
                    } else {
                        self.data.next_id += 1;
                        self.data.history.insert(
                            0,
                            HistoryItem {
                                id: self.data.next_id,
                                title: if title.trim().is_empty() {
                                    format_display_host(&url)
                                } else {
                                    title
                                },
                                url,
                                visit_count: 1,
                                last_visited_at: now,
                            },
                        );
                        self.data.history.truncate(500);
                    }
                    self.sync_session_urls();
                    persist_state = true;
                }
            }
            BrowserAction::RecordBlocked { tab_id, category } => {
                if let Some(tab) = self.tabs.iter_mut().find(|t| t.id == tab_id) {
                    tab.blocked_ads_count += 1;
                }
                if category == 1 {
                    self.data.total_ads_blocked += 1;
                } else if category == 2 {
                    self.data.total_trackers_blocked += 1;
                }
                persist_state = true;
            }
            BrowserAction::ToggleBookmarkActive => {
                if let Some(tab) = self.tabs.iter().find(|t| t.id == self.active_tab_id) {
                    if !tab.is_start_page && !tab.url.is_empty() {
                        if let Some(pos) = self.data.bookmarks.iter().position(|b| b.url == tab.url) {
                            self.data.bookmarks.remove(pos);
                            self.toast = Some("Bookmark removed".into());
                        } else {
                            self.data.next_id += 1;
                            self.data.bookmarks.insert(
                                0,
                                BookmarkItem {
                                    id: self.data.next_id,
                                    title: if tab.title.is_empty() { tab.url.clone() } else { tab.title.clone() },
                                    url: tab.url.clone(),
                                    folder: "General".into(),
                                    created_at: now_ms(),
                                },
                            );
                            self.toast = Some("Bookmark saved".into());
                        }
                        persist_state = true;
                    }
                }
            }
            BrowserAction::AddBookmark { title, url, folder } => {
                if !url.trim().is_empty() {
                    let normalized = if url.contains("://") { url } else { format!("https://{url}") };
                    if !self.data.bookmarks.iter().any(|b| b.url == normalized) {
                        self.data.next_id += 1;
                        self.data.bookmarks.insert(
                            0,
                            BookmarkItem {
                                id: self.data.next_id,
                                title: if title.trim().is_empty() { normalized.clone() } else { title },
                                url: normalized,
                                folder: if folder.trim().is_empty() { "General".into() } else { folder },
                                created_at: now_ms(),
                            },
                        );
                        self.toast = Some("Bookmark added".into());
                        persist_state = true;
                    }
                }
            }
            BrowserAction::DeleteBookmark { id } => {
                self.data.bookmarks.retain(|b| b.id != id);
                persist_state = true;
            }
            BrowserAction::ImportBookmarksHtml { html } => {
                let count = self.import_bookmarks_html(&html);
                self.toast = Some(format!("Imported {count} bookmarks"));
                persist_state = true;
            }
            BrowserAction::DeleteHistoryItem { id } => {
                self.data.history.retain(|h| h.id != id);
                persist_state = true;
            }
            BrowserAction::ClearHistorySince { since_ms } => {
                if since_ms == 0 {
                    self.data.history.clear();
                } else {
                    self.data.history.retain(|h| h.last_visited_at < since_ms);
                }
                self.toast = Some("History cleared".into());
                persist_state = true;
            }
            BrowserAction::AddShortcut { title, url, color_hex } => {
                let normalized = if url.contains("://") { url } else { format!("https://{url}") };
                self.data.next_id += 1;
                let order = self.data.shortcuts.len() as i32;
                self.data.shortcuts.push(ShortcutItem {
                    id: self.data.next_id,
                    title: if title.trim().is_empty() { format_display_host(&normalized) } else { title },
                    url: normalized,
                    color_hex,
                    sort_order: order,
                });
                persist_state = true;
            }
            BrowserAction::DeleteShortcut { id } => {
                self.data.shortcuts.retain(|s| s.id != id);
                persist_state = true;
            }
            BrowserAction::UpsertSitePermission { mut permission } => {
                permission.origin = permission.origin.to_ascii_lowercase();
                permission.updated_at = now_ms();
                if let Some(existing) = self
                    .data
                    .site_permissions
                    .iter_mut()
                    .find(|p| p.origin == permission.origin)
                {
                    *existing = permission;
                } else {
                    self.data.site_permissions.insert(0, permission);
                }
                persist_state = true;
            }
            BrowserAction::DeleteSitePermission { origin } => {
                let lower = origin.to_ascii_lowercase();
                self.data.site_permissions.retain(|p| p.origin != lower);
                persist_state = true;
            }
            BrowserAction::AddDownload {
                file_name,
                url,
                mime_type,
                system_download_id,
            } => {
                self.data.next_id += 1;
                self.data.downloads.insert(
                    0,
                    DownloadItem {
                        id: self.data.next_id,
                        file_name,
                        url,
                        mime_type,
                        total_bytes: 0,
                        downloaded_bytes: 0,
                        status: DownloadStatus::Running,
                        local_uri: None,
                        system_download_id,
                        created_at: now_ms(),
                    },
                );
                persist_state = true;
            }
            BrowserAction::UpdateDownloadBySystemId {
                system_download_id,
                status,
                downloaded_bytes,
                total_bytes,
                local_uri,
            } => {
                if let Some(dl) = self
                    .data
                    .downloads
                    .iter_mut()
                    .find(|d| d.system_download_id == system_download_id)
                {
                    dl.status = status;
                    dl.downloaded_bytes = downloaded_bytes;
                    if total_bytes > 0 {
                        dl.total_bytes = total_bytes;
                    }
                    if local_uri.is_some() {
                        dl.local_uri = local_uri;
                    }
                    persist_state = true;
                }
            }
            BrowserAction::DeleteDownload { id } => {
                self.data.downloads.retain(|d| d.id != id);
                persist_state = true;
            }
            BrowserAction::ClearDownloads => {
                self.data.downloads.clear();
                persist_state = true;
            }
            BrowserAction::SaveCredential {
                origin,
                username,
                password,
            } => {
                let norm = extract_host(&origin).trim_start_matches("www.").to_string();
                if !norm.is_empty() && !username.trim().is_empty() && !password.is_empty() {
                    if let Some(existing) = self
                        .vault
                        .credentials
                        .iter_mut()
                        .find(|c| c.origin == norm && c.username == username)
                    {
                        existing.password = password;
                        existing.updated_at = now_ms();
                    } else {
                        self.data.next_id += 1;
                        self.vault.credentials.insert(
                            0,
                            SavedCredential {
                                id: format!("cred_{}", self.data.next_id),
                                origin: norm,
                                username,
                                password,
                                updated_at: now_ms(),
                            },
                        );
                    }
                    self.toast = Some("Saved to Rust AES-256-GCM Vault".into());
                    persist_vault = true;
                    persist_state = true;
                }
            }
            BrowserAction::DeleteCredential { id } => {
                self.vault.credentials.retain(|c| c.id != id);
                persist_vault = true;
            }
            BrowserAction::SaveAutofillProfile { profile } => {
                self.vault.autofill_profile = profile;
                self.toast = Some("Autofill profile saved".into());
                persist_vault = true;
            }
            BrowserAction::UpdateSettings { settings } => {
                self.data.settings = settings;
                persist_state = true;
            }
            BrowserAction::ResetSettings => {
                self.data.settings = BrowserSettings::default();
                self.toast = Some("Settings reset to defaults".into());
                persist_state = true;
            }
            BrowserAction::AddCustomSearchEngine { name, template } => {
                if !name.trim().is_empty() && template.starts_with("http") {
                    self.data.next_id += 1;
                    let id = format!("custom_{}", self.data.next_id);
                    let badge: String = name.trim().chars().take(2).collect::<String>().to_uppercase();
                    self.data.settings.custom_search_engines.push(SearchEngine {
                        id: id.clone(),
                        name: name.trim().to_string(),
                        search_url_template: template.trim().to_string(),
                        suggest_url_template: None,
                        badge,
                        is_custom: true,
                    });
                    self.data.settings.selected_search_engine_id = id;
                    persist_state = true;
                }
            }
            BrowserAction::DeleteCustomSearchEngine { id } => {
                self.data.settings.custom_search_engines.retain(|e| e.id != id);
                if self.data.settings.selected_search_engine_id == id {
                    self.data.settings.selected_search_engine_id = "duckduckgo".into();
                }
                persist_state = true;
            }
            BrowserAction::UpdateBackgroundPixels { pixels } => {
                let arr = extract_adaptive_palette(&pixels);
                self.adaptive_palette = AdaptivePalette::from_array(arr);
            }
            BrowserAction::LogConsole {
                level,
                message,
                source,
                line,
            } => {
                self.data.next_id += 1;
                self.console_logs.push_front(DevToolsConsoleEntry {
                    id: self.data.next_id,
                    level,
                    message,
                    source,
                    line,
                    timestamp: now_ms(),
                });
                while self.console_logs.len() > 160 {
                    self.console_logs.pop_back();
                }
            }
            BrowserAction::LogNetwork {
                url,
                method,
                resource_type,
                blocked,
            } => {
                self.data.next_id += 1;
                self.network_logs.push_front(DevToolsNetworkEntry {
                    id: self.data.next_id,
                    url,
                    method,
                    resource_type,
                    blocked,
                    timestamp: now_ms(),
                });
                while self.network_logs.len() > 200 {
                    self.network_logs.pop_back();
                }
            }
            BrowserAction::ClearConsole => self.console_logs.clear(),
            BrowserAction::ClearNetwork => self.network_logs.clear(),
            BrowserAction::SetSystemDark { is_dark } => {
                self.system_is_dark = is_dark;
            }
            BrowserAction::AppBackgrounded => {
                if self.data.settings.clear_history_on_exit {
                    self.data.history.clear();
                }
                self.sync_session_urls();
                persist_state = true;
            }
            BrowserAction::ClearPendingToast => {
                self.toast = None;
            }
        }

        if persist_state {
            self.data.next_id = self.uid_counter;
            self.storage.save_data(&self.data);
        }
        if persist_vault {
            self.storage.save_vault(&self.vault);
        }
    }

    pub fn search_history(&self, query: &str, limit: usize) -> Vec<HistoryItem> {
        let q = query.trim().to_ascii_lowercase();
        if q.len() < 2 {
            return Vec::new();
        }
        let mut matches: Vec<HistoryItem> = self
            .data
            .history
            .iter()
            .filter(|h| {
                h.title.to_ascii_lowercase().contains(&q)
                    || h.url.to_ascii_lowercase().contains(&q)
            })
            .cloned()
            .collect();
        matches.sort_by(|a, b| {
            b.visit_count
                .cmp(&a.visit_count)
                .then(b.last_visited_at.cmp(&a.last_visited_at))
        });
        matches.truncate(limit);
        matches
    }

    pub fn find_credentials_for_origin(&self, url_or_host: &str) -> Vec<SavedCredential> {
        let host = extract_host(url_or_host).trim_start_matches("www.").to_string();
        if host.is_empty() {
            return Vec::new();
        }
        self.vault
            .credentials
            .iter()
            .filter(|c| {
                c.origin == host
                    || host.ends_with(&format!(".{}", c.origin))
                    || c.origin.ends_with(&format!(".{host}"))
            })
            .cloned()
            .collect()
    }

    pub fn export_bookmarks_html(&self) -> String {
        let mut out = String::from(
            "<!DOCTYPE NETSCAPE-Bookmark-file-1>\n<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n<TITLE>VEYRA Browser Bookmarks</TITLE>\n<H1>VEYRA Browser Bookmarks</H1>\n<DL><p>\n",
        );
        for bm in &self.data.bookmarks {
            out.push_str(&format!(
                "    <DT><A HREF=\"{}\" ADD_DATE=\"{}\">{}</A>\n",
                escape_html(&bm.url),
                bm.created_at / 1000,
                escape_html(&bm.title)
            ));
        }
        out.push_str("</DL><p>\n");
        out
    }

    fn import_bookmarks_html(&mut self, html: &str) -> usize {
        let mut added = 0usize;
        let lower = html.to_ascii_lowercase();
        let mut idx = 0usize;
        while let Some(a_start) = lower[idx..].find("<a ") {
            let abs_start = idx + a_start;
            let Some(href_pos) = lower[abs_start..].find("href=\"") else {
                break;
            };
            let url_start = abs_start + href_pos + 6;
            let Some(url_end_rel) = html[url_start..].find('"') else {
                break;
            };
            let url = html[url_start..url_start + url_end_rel].trim().to_string();
            let Some(tag_close_rel) = html[url_start + url_end_rel..].find('>') else {
                break;
            };
            let title_start = url_start + url_end_rel + tag_close_rel + 1;
            let Some(a_close_rel) = lower[title_start..].find("</a>") else {
                break;
            };
            let title = html[title_start..title_start + a_close_rel].trim().to_string();
            idx = title_start + a_close_rel + 4;

            if (url.starts_with("http://") || url.starts_with("https://"))
                && !self.data.bookmarks.iter().any(|b| b.url == url)
            {
                self.data.next_id += 1;
                self.data.bookmarks.insert(
                    0,
                    BookmarkItem {
                        id: self.data.next_id,
                        title: if title.is_empty() { url.clone() } else { title },
                        url,
                        folder: "Imported".into(),
                        created_at: now_ms(),
                    },
                );
                added += 1;
            }
        }
        added
    }

    fn sync_session_urls(&mut self) {
        self.data.session_urls = self
            .tabs
            .iter()
            .filter(|t| !t.is_private && !t.is_start_page && !t.url.is_empty())
            .map(|t| t.url.clone())
            .take(15)
            .collect();
    }

    fn hibernate_excess_tabs(&mut self) {
        if !self.data.settings.auto_hibernate_inactive_tabs {
            return;
        }
        let max_live = self.data.settings.max_live_webviews.clamp(2, 12);
        let active_id = self.active_tab_id.clone();
        let mut live: Vec<(String, u64)> = self
            .tabs
            .iter()
            .filter(|t| !t.is_start_page && !t.is_hibernated && t.id != active_id)
            .map(|t| (t.id.clone(), t.last_accessed_at))
            .collect();
        if live.len() < max_live {
            return;
        }
        live.sort_by_key(|(_, ts)| *ts);
        let to_evict = live.len().saturating_sub(max_live - 1);
        for (evict_id, _) in live.into_iter().take(to_evict) {
            if let Some(t) = self.tabs.iter_mut().find(|t| t.id == evict_id) {
                t.is_hibernated = true;
                self.tabs_to_destroy.push(evict_id);
            }
        }
    }
}

fn new_start_tab(id: String, is_private: bool, zoom: i32) -> BrowserTab {
    BrowserTab {
        id,
        title: if is_private { "Private Tab".into() } else { "New Tab".into() },
        url: String::new(),
        is_private,
        is_start_page: true,
        can_go_back: false,
        can_go_forward: false,
        is_loading: false,
        progress: 0,
        zoom_percent: zoom,
        is_desktop_mode: false,
        is_reader_mode_available: false,
        is_reader_mode_active: false,
        blocked_ads_count: 0,
        blocked_popups_count: 0,
        last_blocked_popup_url: None,
        safe_browsing_threat_url: None,
        is_translated: false,
        translated_language: None,
        last_accessed_at: now_ms(),
        is_hibernated: false,
    }
}

fn now_ms() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as u64)
        .unwrap_or(0)
}

fn escape_html(s: &str) -> String {
    s.replace('&', "&amp;")
        .replace('<', "&lt;")
        .replace('>', "&gt;")
        .replace('"', "&quot;")
}
