use crate::extensions::{update_payload_for_extension, validate_custom_extension};
use crate::favicon::{default_engine_icon_url, validate_favicon_url};
use crate::liquid_glass::ThemeGlassBundle;
use crate::model::{
    AutofillProfile, BookmarkItem, BrowserExtension, BrowserSettings, BrowserTab, ClosedTabRecord,
    CommandActionConfig, CustomCommandShortcut, CustomThemePreset, DevToolsConsoleEntry,
    DevToolsNetworkEntry, DownloadItem, DownloadStatus, ExtensionExecutionLog, ExtensionProfile,
    FaviconEntry, HistoryItem, QuickNote, ReadingListItem, SavedCredential, SearchEngine,
    ShortcutItem, SitePermission, SplitScreenState, StartupBehavior, TabGroup, ThemeMode,
    Workspace,
};
use crate::palette::{extract_adaptive_palette, AdaptivePalette};
use crate::storage::{default_command_actions, PersistedData, RustStorage, VaultPayload};
use crate::url_engine::{extract_host, format_display_host, resolve_input_to_url};
use serde::{Deserialize, Serialize};
use std::collections::VecDeque;
use std::path::Path;
use std::time::{SystemTime, UNIX_EPOCH};

#[derive(Debug, Clone, Serialize)]
pub struct BrowserSnapshot {
    pub settings: BrowserSettings,
    pub workspaces: Vec<Workspace>,
    pub active_workspace_id: String,
    pub tab_groups: Vec<TabGroup>,
    pub split_screen: SplitScreenState,
    pub extensions: Vec<BrowserExtension>,
    pub extension_profiles: Vec<ExtensionProfile>,
    pub extension_logs: Vec<ExtensionExecutionLog>,
    pub favicon_cache: Vec<FaviconEntry>,
    pub custom_themes: Vec<CustomThemePreset>,
    pub reading_list: Vec<ReadingListItem>,
    pub quick_notes: Vec<QuickNote>,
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
    pub last_session_urls: Vec<String>,
    pub last_command_category: String,
    pub command_actions: Vec<CommandActionConfig>,
    pub custom_command_shortcuts: Vec<CustomCommandShortcut>,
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
        group_id: Option<String>,
        is_app_mode: Option<bool>,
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
    ReorderTab {
        from_tab_id: String,
        to_tab_id: String,
    },
    TogglePinTab {
        tab_id: String,
    },
    SleepTab {
        tab_id: String,
    },
    CloseAllTabs {
        private_only: bool,
    },
    RestoreClosedTab {
        id: String,
    },
    ClearClosedTabs,
    RestoreLastSession,

    // Workspaces
    SwitchWorkspace {
        workspace_id: String,
    },
    CreateWorkspace {
        name: String,
        icon_name: String,
        color_argb: u32,
    },
    DeleteWorkspace {
        workspace_id: String,
    },

    // Tab Groups
    CreateTabGroup {
        name: String,
        category: String,
        color_argb: u32,
    },
    AssignTabToGroup {
        tab_id: String,
        group_id: Option<String>,
    },
    ToggleTabGroupCollapsed {
        group_id: String,
    },
    SetTabGroupColor {
        group_id: String,
        color_argb: u32,
    },
    DeleteTabGroup {
        group_id: String,
    },

    // Split-Screen
    EnableSplitScreen {
        secondary_tab_id: Option<String>,
        secondary_url: Option<String>,
    },
    DisableSplitScreen,
    SwapSplitScreenPanes,
    SetSplitRatio {
        ratio: f32,
    },
    SetFocusedSplitPane {
        pane: u8,
    },

    // Extensions Ecosystem
    InstallExtension {
        id: String,
    },
    ToggleExtension {
        id: String,
    },
    UninstallExtension {
        id: String,
    },
    UpdateExtension {
        id: String,
    },
    UpdateAllExtensions,
    SetExtensionHosts {
        id: String,
        host_pattern: String,
        allowed_hosts: Vec<String>,
    },
    ApplyExtensionProfile {
        id: String,
    },
    CreateExtensionProfile {
        name: String,
        description: String,
    },
    DeleteExtensionProfile {
        id: String,
    },
    LogExtensionExecution {
        extension_id: String,
        extension_name: String,
        host: String,
        status: String,
        message: String,
    },
    ClearExtensionLogs,
    ImportExtensionsJson {
        json: String,
    },
    AddCustomExtension {
        name: String,
        description: String,
        category: Option<String>,
        host_pattern: String,
        content_js: String,
        content_css: String,
    },

    // Favicons & Search Engine Icons
    UpsertFaviconEntry {
        host: String,
        icon_url: String,
        local_path: Option<String>,
        is_custom: bool,
    },
    ClearFaviconCache,
    RefreshAllFavicons,
    SetCustomEngineIcon {
        id: String,
        icon_url: Option<String>,
        custom_icon_uri: Option<String>,
    },
    ResetCustomEngineIcon {
        id: String,
    },

    // Theme Studio
    ApplyCustomThemePreset {
        id: String,
    },
    SaveCustomThemePreset {
        name: String,
        primary_argb: u32,
        secondary_argb: u32,
        surface_argb: u32,
        glass_intensity: f32,
        glass_refraction: f32,
        corner_radius_dp: f32,
        is_dark: bool,
    },
    DeleteCustomThemePreset {
        id: String,
    },

    // Reading List & Quick Notes
    AddToReadingList {
        title: String,
        url: String,
        favicon_url: Option<String>,
        excerpt: String,
    },
    ToggleReadingListRead {
        id: u64,
    },
    DeleteReadingListItem {
        id: u64,
    },
    UpsertQuickNote {
        id: Option<u64>,
        title: String,
        content: String,
        attached_url: Option<String>,
        pinned: bool,
    },
    DeleteQuickNote {
        id: u64,
    },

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
        favicon_url: Option<String>,
        is_start_page: Option<bool>,
        can_go_back: Option<bool>,
        can_go_forward: Option<bool>,
        is_loading: Option<bool>,
        progress: Option<i32>,
        is_reader_available: Option<bool>,
        is_reader_active: Option<bool>,
        is_desktop_mode: Option<bool>,
        is_app_mode: Option<bool>,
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
        favicon_url: Option<String>,
    },
    RecordBlocked {
        tab_id: String,
        category: i32,
    },
    ToggleBookmarkActive,
    AddBookmark {
        title: String,
        url: String,
        favicon_url: Option<String>,
        folder: String,
    },
    DeleteBookmark {
        id: u64,
    },
    ImportBookmarksHtml {
        html: String,
    },
    ImportFullBackupJson {
        json: String,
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
        id_override: Option<u64>,
        file_name: String,
        url: String,
        mime_type: String,
        local_path: Option<String>,
    },
    UpdateDownloadProgress {
        id: u64,
        status: DownloadStatus,
        downloaded_bytes: i64,
        total_bytes: i64,
        speed_bps: i64,
        eta_seconds: i64,
        local_path: Option<String>,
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
    // Command Center Customization
    SetCommandCategory {
        category: String,
    },
    ToggleCommandPinned {
        id: String,
    },
    ToggleCommandVisible {
        id: String,
    },
    ReorderCommandAction {
        from_id: String,
        to_id: String,
    },
    AddCustomCommandShortcut {
        label: String,
        category: String,
        action_type: String,
        payload: String,
        icon_key: String,
        pinned: bool,
    },
    DeleteCustomCommandShortcut {
        id: String,
    },
    ResetCommandCenter,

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
    split_screen: SplitScreenState,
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
        let mut data = storage.load_data();
        let vault = storage.load_vault();
        let mut uid_counter = data.next_id.max(100);

        if !data.session_urls.is_empty() {
            data.last_session_urls = data.session_urls.clone();
        }
        // Mark any downloads that were running on last kill as Paused so user can resume cleanly
        for dl in &mut data.downloads {
            if dl.status == DownloadStatus::Running || dl.status == DownloadStatus::Pending {
                dl.status = DownloadStatus::Paused;
                dl.speed_bps = 0;
            }
        }

        let ws_id = data.active_workspace_id.clone();
        let mut tabs = Vec::new();
        match data.settings.startup_behavior {
            StartupBehavior::RestoreTabs if !data.session_urls.is_empty() => {
                for url in data.session_urls.iter().take(12) {
                    uid_counter += 1;
                    tabs.push(new_url_tab(
                        format!("tab_{uid_counter}"),
                        url.clone(),
                        ws_id.clone(),
                        None,
                        false,
                        false,
                        data.settings.default_zoom_percent,
                    ));
                }
            }
            StartupBehavior::CustomUrl if !data.settings.custom_homepage_url.trim().is_empty() => {
                let resolved = resolve_input_to_url(
                    &data.settings.custom_homepage_url,
                    &data.settings.active_search_engine().search_url_template,
                    data.settings.https_first_enabled,
                );
                uid_counter += 1;
                tabs.push(new_url_tab(
                    format!("tab_{uid_counter}"),
                    resolved,
                    ws_id.clone(),
                    None,
                    false,
                    false,
                    data.settings.default_zoom_percent,
                ));
            }
            _ => {}
        }

        if tabs.is_empty() {
            uid_counter += 1;
            tabs.push(new_start_tab(
                format!("tab_{uid_counter}"),
                ws_id,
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
            split_screen: SplitScreenState::default(),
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
        } else if let (Some(cp), Some(cs)) = (
            self.data.settings.custom_primary_argb,
            self.data.settings.custom_secondary_argb,
        ) {
            AdaptivePalette::from_manual(cp, cs, is_dark)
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
            workspaces: self.data.workspaces.clone(),
            active_workspace_id: self.data.active_workspace_id.clone(),
            tab_groups: self.data.tab_groups.clone(),
            split_screen: self.split_screen.clone(),
            extensions: self.data.extensions.clone(),
            extension_profiles: self.data.extension_profiles.clone(),
            extension_logs: self.data.extension_logs.clone(),
            favicon_cache: self.data.favicon_cache.clone(),
            custom_themes: self.data.custom_themes.clone(),
            reading_list: self.data.reading_list.clone(),
            quick_notes: self.data.quick_notes.clone(),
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
            last_session_urls: self.data.last_session_urls.clone(),
            last_command_category: self.data.last_command_category.clone(),
            command_actions: {
                let mut acts = self.data.command_actions.clone();
                acts.sort_by_key(|a| a.sort_order);
                acts
            },
            custom_command_shortcuts: {
                let mut sc = self.data.custom_command_shortcuts.clone();
                sc.sort_by_key(|s| s.sort_order);
                sc
            },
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
                group_id,
                is_app_mode,
            } => {
                self.uid_counter += 1;
                let id = format!("tab_{}", self.uid_counter);
                let ws_id = self.data.active_workspace_id.clone();
                let tab = if let Some(raw) = url.filter(|u| !u.trim().is_empty()) {
                    let resolved = resolve_input_to_url(
                        &raw,
                        &self.data.settings.active_search_engine().search_url_template,
                        self.data.settings.https_first_enabled,
                    );
                    new_url_tab(
                        id.clone(),
                        resolved,
                        ws_id,
                        group_id,
                        is_private,
                        is_app_mode.unwrap_or(false),
                        self.data.settings.default_zoom_percent,
                    )
                } else {
                    let mut t = new_start_tab(
                        id.clone(),
                        ws_id,
                        is_private,
                        self.data.settings.default_zoom_percent,
                    );
                    t.group_id = group_id;
                    t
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
                if let Some(ws) = self
                    .tabs
                    .iter()
                    .find(|t| t.id == tab_id)
                    .map(|t| t.workspace_id.clone())
                {
                    self.data.active_workspace_id = ws;
                    if self.split_screen.enabled
                        && self.split_screen.focused_pane == 1
                        && tab_id != self.active_tab_id
                    {
                        self.split_screen.secondary_tab_id = Some(tab_id.clone());
                    } else {
                        self.active_tab_id = tab_id.clone();
                    }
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
                    if self.split_screen.secondary_tab_id.as_deref() == Some(&tab_id) {
                        self.split_screen.enabled = false;
                        self.split_screen.secondary_tab_id = None;
                        self.split_screen.focused_pane = 0;
                    }
                    if !removed.is_private && !removed.is_start_page && !removed.url.is_empty() {
                        self.data.closed_tabs.insert(
                            0,
                            ClosedTabRecord {
                                id: removed.id,
                                title: removed.title,
                                favicon_url: removed.favicon_url,
                                url: removed.url,
                                is_private: false,
                                closed_at: now_ms(),
                            },
                        );
                        self.data.closed_tabs.truncate(25);
                    }
                    let ws_id = self.data.active_workspace_id.clone();
                    if self.tabs.iter().none(|t| t.workspace_id == ws_id) {
                        self.uid_counter += 1;
                        let fresh = new_start_tab(
                            format!("tab_{}", self.uid_counter),
                            ws_id,
                            false,
                            self.data.settings.default_zoom_percent,
                        );
                        self.active_tab_id = fresh.id.clone();
                        self.tabs.push(fresh);
                    } else if self.active_tab_id == tab_id {
                        self.active_tab_id = self
                            .tabs
                            .iter()
                            .rev()
                            .find(|t| t.workspace_id == ws_id)
                            .unwrap_or(self.tabs.last().unwrap())
                            .id
                            .clone();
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
            BrowserAction::ReorderTab {
                from_tab_id,
                to_tab_id,
            } => {
                if from_tab_id != to_tab_id {
                    if let (Some(from_idx), Some(to_idx)) = (
                        self.tabs.iter().position(|t| t.id == from_tab_id),
                        self.tabs.iter().position(|t| t.id == to_tab_id),
                    ) {
                        let target_group = self.tabs[to_idx].group_id.clone();
                        let mut item = self.tabs.remove(from_idx);
                        item.group_id = target_group;
                        let insert_at = to_idx.min(self.tabs.len());
                        self.tabs.insert(insert_at, item);
                    }
                }
            }
            BrowserAction::TogglePinTab { tab_id } => {
                if let Some(t) = self.tabs.iter_mut().find(|t| t.id == tab_id) {
                    t.is_pinned = !t.is_pinned;
                }
            }
            BrowserAction::SleepTab { tab_id } => {
                if let Some(t) = self.tabs.iter_mut().find(|t| t.id == tab_id) {
                    if !t.is_start_page && !t.is_hibernated {
                        t.is_hibernated = true;
                        self.tabs_to_destroy.push(tab_id.clone());
                        if self.active_tab_id == tab_id {
                            if let Some(other) = self.tabs.iter().find(|o| o.id != tab_id) {
                                self.active_tab_id = other.id.clone();
                            }
                        }
                        self.toast = Some("Tab suspended to save RAM".into());
                    }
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
                self.split_screen = SplitScreenState::default();
                let ws_id = self.data.active_workspace_id.clone();
                if self.tabs.is_empty() {
                    self.uid_counter += 1;
                    let fresh = new_start_tab(
                        format!("tab_{}", self.uid_counter),
                        ws_id,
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
                        group_id: None,
                        is_app_mode: Some(false),
                    });
                    return;
                }
            }
            BrowserAction::ClearClosedTabs => {
                self.data.closed_tabs.clear();
                persist_state = true;
            }
            BrowserAction::RestoreLastSession => {
                let urls = self.data.last_session_urls.clone();
                if urls.is_empty() {
                    self.toast = Some("No previous session tabs found".into());
                } else {
                    let ws_id = self.data.active_workspace_id.clone();
                    let mut first_new = None;
                    for url in urls.into_iter().take(12) {
                        self.uid_counter += 1;
                        let id = format!("tab_{}", self.uid_counter);
                        if first_new.is_none() {
                            first_new = Some(id.clone());
                        }
                        self.tabs.push(new_url_tab(
                            id,
                            url,
                            ws_id.clone(),
                            None,
                            false,
                            false,
                            self.data.settings.default_zoom_percent,
                        ));
                    }
                    if let Some(id) = first_new {
                        self.active_tab_id = id;
                    }
                    self.toast = Some("Previous session restored".into());
                    self.sync_session_urls();
                    persist_state = true;
                }
            }

            // --- Workspaces ---
            BrowserAction::SwitchWorkspace { workspace_id } => {
                if self.data.workspaces.iter().any(|w| w.id == workspace_id) {
                    self.data.active_workspace_id = workspace_id.clone();
                    if let Some(existing_tab) = self
                        .tabs
                        .iter()
                        .rev()
                        .find(|t| t.workspace_id == workspace_id)
                        .map(|t| t.id.clone())
                    {
                        self.active_tab_id = existing_tab;
                    } else {
                        self.uid_counter += 1;
                        let fresh = new_start_tab(
                            format!("tab_{}", self.uid_counter),
                            workspace_id,
                            false,
                            self.data.settings.default_zoom_percent,
                        );
                        self.active_tab_id = fresh.id.clone();
                        self.tabs.push(fresh);
                    }
                    self.split_screen = SplitScreenState::default();
                    persist_state = true;
                }
            }
            BrowserAction::CreateWorkspace {
                name,
                icon_name,
                color_argb,
            } => {
                if !name.trim().is_empty() {
                    self.uid_counter += 1;
                    let id = format!("ws_{}", self.uid_counter);
                    self.data.workspaces.push(Workspace {
                        id: id.clone(),
                        name: name.trim().to_string(),
                        icon_name,
                        color_argb,
                    });
                    self.dispatch(BrowserAction::SwitchWorkspace { workspace_id: id });
                    return;
                }
            }
            BrowserAction::DeleteWorkspace { workspace_id } => {
                if self.data.workspaces.len() > 1 {
                    self.data.workspaces.retain(|w| w.id != workspace_id);
                    let fallback = self.data.workspaces[0].id.clone();
                    for t in &mut self.tabs {
                        if t.workspace_id == workspace_id {
                            t.workspace_id = fallback.clone();
                        }
                    }
                    if self.data.active_workspace_id == workspace_id {
                        self.data.active_workspace_id = fallback;
                    }
                    persist_state = true;
                }
            }

            // --- Tab Groups ---
            BrowserAction::CreateTabGroup {
                name,
                category,
                color_argb,
            } => {
                if !name.trim().is_empty() {
                    self.uid_counter += 1;
                    self.data.tab_groups.push(TabGroup {
                        id: format!("grp_{}", self.uid_counter),
                        name: name.trim().to_string(),
                        category,
                        color_argb,
                        collapsed: false,
                        workspace_id: self.data.active_workspace_id.clone(),
                    });
                    persist_state = true;
                }
            }
            BrowserAction::AssignTabToGroup { tab_id, group_id } => {
                if let Some(t) = self.tabs.iter_mut().find(|t| t.id == tab_id) {
                    t.group_id = group_id;
                }
            }
            BrowserAction::ToggleTabGroupCollapsed { group_id } => {
                if let Some(g) = self.data.tab_groups.iter_mut().find(|g| g.id == group_id) {
                    g.collapsed = !g.collapsed;
                    persist_state = true;
                }
            }
            BrowserAction::SetTabGroupColor {
                group_id,
                color_argb,
            } => {
                if let Some(g) = self.data.tab_groups.iter_mut().find(|g| g.id == group_id) {
                    g.color_argb = color_argb;
                    persist_state = true;
                }
            }
            BrowserAction::DeleteTabGroup { group_id } => {
                self.data.tab_groups.retain(|g| g.id != group_id);
                for t in &mut self.tabs {
                    if t.group_id.as_deref() == Some(&group_id) {
                        t.group_id = None;
                    }
                }
                persist_state = true;
            }

            // --- Split-Screen ---
            BrowserAction::EnableSplitScreen {
                secondary_tab_id,
                secondary_url,
            } => {
                let sec_id = if let Some(tid) = secondary_tab_id.filter(|id| *id != self.active_tab_id && self.tabs.iter().any(|t| t.id == *id)) {
                    tid
                } else if let Some(other) = self.tabs.iter().find(|t| t.id != self.active_tab_id && secondary_url.is_none()).map(|t| t.id.clone()) {
                    other
                } else {
                    self.uid_counter += 1;
                    let id = format!("tab_{}", self.uid_counter);
                    let ws_id = self.data.active_workspace_id.clone();
                    let tab = if let Some(raw) = secondary_url.filter(|u| !u.trim().is_empty()) {
                        let resolved = resolve_input_to_url(
                            &raw,
                            &self.data.settings.active_search_engine().search_url_template,
                            self.data.settings.https_first_enabled,
                        );
                        new_url_tab(id.clone(), resolved, ws_id, None, false, false, self.data.settings.default_zoom_percent)
                    } else {
                        new_start_tab(id.clone(), ws_id, false, self.data.settings.default_zoom_percent)
                    };
                    self.tabs.push(tab);
                    id
                };
                self.split_screen = SplitScreenState {
                    enabled: true,
                    secondary_tab_id: Some(sec_id),
                    split_ratio: 0.5,
                    focused_pane: 0,
                };
            }
            BrowserAction::DisableSplitScreen => {
                self.split_screen.enabled = false;
                self.split_screen.secondary_tab_id = None;
                self.split_screen.focused_pane = 0;
            }
            BrowserAction::SwapSplitScreenPanes => {
                if self.split_screen.enabled {
                    if let Some(sec) = self.split_screen.secondary_tab_id.take() {
                        let prev_primary = std::mem::replace(&mut self.active_tab_id, sec);
                        self.split_screen.secondary_tab_id = Some(prev_primary);
                    }
                }
            }
            BrowserAction::SetSplitRatio { ratio } => {
                self.split_screen.split_ratio = ratio.clamp(0.25, 0.75);
            }
            BrowserAction::SetFocusedSplitPane { pane } => {
                self.split_screen.focused_pane = if pane == 1 { 1 } else { 0 };
            }

            // --- Extensions ---
            BrowserAction::InstallExtension { id } => {
                if let Some(ext) = self.data.extensions.iter_mut().find(|e| e.id == id) {
                    ext.installed = true;
                    ext.enabled = true;
                    self.toast = Some(format!("{} installed & enabled", ext.name));
                    persist_state = true;
                }
            }
            BrowserAction::ToggleExtension { id } => {
                if let Some(ext) = self.data.extensions.iter_mut().find(|e| e.id == id) {
                    ext.enabled = !ext.enabled;
                    persist_state = true;
                }
            }
            BrowserAction::UninstallExtension { id } => {
                if let Some(ext) = self.data.extensions.iter_mut().find(|e| e.id == id) {
                    ext.installed = false;
                    ext.enabled = false;
                    self.toast = Some(format!("{} removed", ext.name));
                    persist_state = true;
                }
            }
            BrowserAction::UpdateExtension { id } => {
                if let Some((ver, css, js)) = update_payload_for_extension(&id) {
                    if let Some(ext) = self.data.extensions.iter_mut().find(|e| e.id == id) {
                        ext.version = ver.into();
                        ext.latest_version = None;
                        ext.content_css = css.into();
                        ext.content_js = js.into();
                        self.toast = Some(format!("{} updated to v{ver}", ext.name));
                        persist_state = true;
                    }
                }
            }
            BrowserAction::UpdateAllExtensions => {
                let mut count = 0usize;
                let ids: Vec<String> = self
                    .data
                    .extensions
                    .iter()
                    .filter(|e| e.installed && e.latest_version.is_some())
                    .map(|e| e.id.clone())
                    .collect();
                for id in ids {
                    if let Some((ver, css, js)) = update_payload_for_extension(&id) {
                        if let Some(ext) = self.data.extensions.iter_mut().find(|e| e.id == id) {
                            ext.version = ver.into();
                            ext.latest_version = None;
                            ext.content_css = css.into();
                            ext.content_js = js.into();
                            count += 1;
                        }
                    }
                }
                if count > 0 {
                    self.toast = Some(format!("Updated {count} extension(s)"));
                    persist_state = true;
                }
            }
            BrowserAction::SetExtensionHosts {
                id,
                host_pattern,
                allowed_hosts,
            } => {
                if let Some(ext) = self.data.extensions.iter_mut().find(|e| e.id == id) {
                    ext.host_pattern = if host_pattern.trim().is_empty() {
                        "*".into()
                    } else {
                        host_pattern.trim().to_string()
                    };
                    ext.allowed_hosts = allowed_hosts
                        .into_iter()
                        .map(|h| h.trim().to_ascii_lowercase())
                        .filter(|h| !h.is_empty())
                        .collect();
                    self.toast = Some(format!("Permissions updated for {}", ext.name));
                    persist_state = true;
                }
            }
            BrowserAction::ApplyExtensionProfile { id } => {
                if let Some(profile) = self.data.extension_profiles.iter().find(|p| p.id == id).cloned() {
                    self.data.settings.active_extension_profile_id = profile.id.clone();
                    for ext in &mut self.data.extensions {
                        let enable = profile.enabled_extension_ids.iter().any(|eid| eid == &ext.id);
                        if enable {
                            ext.installed = true;
                            ext.enabled = true;
                        } else if ext.installed {
                            ext.enabled = false;
                        }
                    }
                    self.toast = Some(format!("Profile \"{}\" applied", profile.name));
                    persist_state = true;
                }
            }
            BrowserAction::CreateExtensionProfile { name, description } => {
                if !name.trim().is_empty() {
                    self.uid_counter += 1;
                    let enabled_ids: Vec<String> = self
                        .data
                        .extensions
                        .iter()
                        .filter(|e| e.installed && e.enabled)
                        .map(|e| e.id.clone())
                        .collect();
                    let prof_id = format!("prof_{}", self.uid_counter);
                    self.data.extension_profiles.push(ExtensionProfile {
                        id: prof_id.clone(),
                        name: name.trim().to_string(),
                        description: if description.trim().is_empty() {
                            format!("{} active extensions", enabled_ids.len())
                        } else {
                            description
                        },
                        enabled_extension_ids: enabled_ids,
                    });
                    self.data.settings.active_extension_profile_id = prof_id;
                    self.toast = Some("Extension profile saved".into());
                    persist_state = true;
                }
            }
            BrowserAction::DeleteExtensionProfile { id } => {
                if id != "prof_default" {
                    self.data.extension_profiles.retain(|p| p.id != id);
                    if self.data.settings.active_extension_profile_id == id {
                        self.data.settings.active_extension_profile_id = "prof_default".into();
                    }
                    persist_state = true;
                }
            }
            BrowserAction::LogExtensionExecution {
                extension_id,
                extension_name,
                host,
                status,
                message,
            } => {
                self.data.next_id += 1;
                self.data.extension_logs.insert(
                    0,
                    ExtensionExecutionLog {
                        id: self.data.next_id,
                        extension_id,
                        extension_name,
                        host,
                        status,
                        message,
                        timestamp: now_ms(),
                    },
                );
                self.data.extension_logs.truncate(120);
                persist_state = true;
            }
            BrowserAction::ClearExtensionLogs => {
                self.data.extension_logs.clear();
                persist_state = true;
            }
            BrowserAction::ImportExtensionsJson { json } => {
                if let Ok(list) = serde_json::from_str::<Vec<BrowserExtension>>(&json) {
                    let mut imported = 0usize;
                    for mut ext in list {
                        if validate_custom_extension(&ext.name, &ext.host_pattern, &ext.content_js, &ext.content_css).is_ok() {
                            if let Some(existing) = self.data.extensions.iter_mut().find(|e| e.id == ext.id) {
                                existing.installed = ext.installed;
                                existing.enabled = ext.enabled;
                                existing.host_pattern = ext.host_pattern;
                                existing.allowed_hosts = ext.allowed_hosts;
                            } else {
                                if ext.id.is_empty() {
                                    self.uid_counter += 1;
                                    ext.id = format!("ext_custom_{}", self.uid_counter);
                                }
                                self.data.extensions.push(ext);
                            }
                            imported += 1;
                        }
                    }
                    self.toast = Some(format!("Imported {imported} extension(s)"));
                    persist_state = true;
                } else {
                    self.toast = Some("Invalid extensions backup JSON".into());
                }
            }
            BrowserAction::AddCustomExtension {
                name,
                description,
                category,
                host_pattern,
                content_js,
                content_css,
            } => {
                let hp = if host_pattern.trim().is_empty() { "*".to_string() } else { host_pattern.trim().to_string() };
                match validate_custom_extension(&name, &hp, &content_js, &content_css) {
                    Ok(()) => {
                        self.uid_counter += 1;
                        self.data.extensions.push(BrowserExtension {
                            id: format!("ext_custom_{}", self.uid_counter),
                            name: name.trim().to_string(),
                            author: "Custom User Script".into(),
                            description: if description.trim().is_empty() {
                                "Sandboxed custom CSS/JS extension".into()
                            } else {
                                description
                            },
                            version: "1.0.0".into(),
                            latest_version: None,
                            update_notes: String::new(),
                            verified: false,
                            category: category.unwrap_or_else(|| "Developer Tools".into()),
                            featured: false,
                            popular: false,
                            recently_added: true,
                            installed: true,
                            enabled: true,
                            host_pattern: hp,
                            allowed_hosts: Vec::new(),
                            permissions: vec!["Run scoped user CSS/JS".into()],
                            privacy_note: "Custom user-provided extension executed locally in sandboxed WebView.".into(),
                            icon_key: "Code".into(),
                            content_js,
                            content_css,
                        });
                        self.toast = Some("Custom extension installed & enabled".into());
                        persist_state = true;
                    }
                    Err(err) => {
                        self.toast = Some(err);
                    }
                }
            }

            // --- Favicons & Search Engine Icons ---
            BrowserAction::UpsertFaviconEntry {
                host,
                icon_url,
                local_path,
                is_custom,
            } => {
                let clean_host = host.trim().to_ascii_lowercase();
                if !clean_host.is_empty() && validate_favicon_url(&icon_url) {
                    if let Some(existing) = self.data.favicon_cache.iter_mut().find(|f| f.host == clean_host) {
                        if !existing.is_custom || is_custom {
                            existing.icon_url = icon_url.clone();
                            if local_path.is_some() {
                                existing.local_path = local_path;
                            }
                            existing.is_custom = is_custom;
                            existing.updated_at_ms = now_ms();
                        }
                    } else {
                        self.data.favicon_cache.insert(
                            0,
                            FaviconEntry {
                                host: clean_host.clone(),
                                icon_url: icon_url.clone(),
                                local_path,
                                is_custom,
                                updated_at_ms: now_ms(),
                            },
                        );
                        self.data.favicon_cache.truncate(300);
                    }
                    for t in &mut self.tabs {
                        if !t.is_private && extract_host(&t.url) == clean_host {
                            t.favicon_url = Some(icon_url.clone());
                        }
                    }
                    for bm in &mut self.data.bookmarks {
                        if extract_host(&bm.url) == clean_host {
                            bm.favicon_url = Some(icon_url.clone());
                        }
                    }
                    for h in &mut self.data.history {
                        if extract_host(&h.url) == clean_host {
                            h.favicon_url = Some(icon_url.clone());
                        }
                    }
                    for sc in &mut self.data.shortcuts {
                        if extract_host(&sc.url) == clean_host {
                            sc.favicon_url = Some(icon_url.clone());
                        }
                    }
                    persist_state = true;
                }
            }
            BrowserAction::ClearFaviconCache => {
                self.data.favicon_cache.retain(|f| f.is_custom);
                for bm in &mut self.data.bookmarks {
                    bm.favicon_url = None;
                }
                for h in &mut self.data.history {
                    h.favicon_url = None;
                }
                for t in &mut self.tabs {
                    t.favicon_url = None;
                }
                self.toast = Some("Favicon cache cleared".into());
                persist_state = true;
            }
            BrowserAction::RefreshAllFavicons => {
                for entry in &mut self.data.favicon_cache {
                    if !entry.is_custom {
                        entry.updated_at_ms = 0;
                    }
                }
                for sc in &mut self.data.shortcuts {
                    sc.favicon_url = infer_favicon_url(&sc.url);
                }
                self.toast = Some("Website icons queued for refresh".into());
                persist_state = true;
            }
            BrowserAction::SetCustomEngineIcon {
                id,
                icon_url,
                custom_icon_uri,
            } => {
                if let Some(eng) = self.data.settings.custom_search_engines.iter_mut().find(|e| e.id == id) {
                    if let Some(ref u) = icon_url {
                        if validate_favicon_url(u) {
                            eng.icon_url = Some(u.clone());
                        }
                    }
                    if custom_icon_uri.is_some() {
                        eng.custom_icon_uri = custom_icon_uri;
                    }
                    self.toast = Some(format!("Icon updated for {}", eng.name));
                    persist_state = true;
                }
            }
            BrowserAction::ResetCustomEngineIcon { id } => {
                if let Some(eng) = self.data.settings.custom_search_engines.iter_mut().find(|e| e.id == id) {
                    eng.custom_icon_uri = None;
                    eng.icon_url = default_engine_icon_url(eng);
                    self.toast = Some(format!("Icon reset for {}", eng.name));
                    persist_state = true;
                }
            }

            // --- Theme Studio ---
            BrowserAction::ApplyCustomThemePreset { id } => {
                if let Some(preset) = self.data.custom_themes.iter().find(|p| p.id == id).cloned() {
                    self.data.settings.custom_theme_id = Some(preset.id);
                    self.data.settings.custom_primary_argb = Some(preset.primary_argb);
                    self.data.settings.custom_secondary_argb = Some(preset.secondary_argb);
                    self.data.settings.custom_surface_argb = Some(preset.surface_argb);
                    self.data.settings.glass_intensity = preset.glass_intensity;
                    self.data.settings.glass_refraction_strength = preset.glass_refraction;
                    self.data.settings.custom_corner_radius_dp = preset.corner_radius_dp;
                    self.data.settings.theme_mode = if preset.is_dark { ThemeMode::Dark } else { ThemeMode::Light };
                    self.toast = Some(format!("Theme \"{}\" applied", preset.name));
                    persist_state = true;
                }
            }
            BrowserAction::SaveCustomThemePreset {
                name,
                primary_argb,
                secondary_argb,
                surface_argb,
                glass_intensity,
                glass_refraction,
                corner_radius_dp,
                is_dark,
            } => {
                self.uid_counter += 1;
                let id = format!("theme_{}", self.uid_counter);
                let preset = CustomThemePreset {
                    id: id.clone(),
                    name: if name.trim().is_empty() { format!("Custom Theme {}", self.uid_counter) } else { name.trim().to_string() },
                    primary_argb,
                    secondary_argb,
                    surface_argb,
                    glass_intensity,
                    glass_refraction,
                    corner_radius_dp,
                    is_dark,
                };
                self.data.custom_themes.insert(0, preset);
                self.data.settings.custom_theme_id = Some(id);
                self.data.settings.custom_primary_argb = Some(primary_argb);
                self.data.settings.custom_secondary_argb = Some(secondary_argb);
                self.data.settings.custom_surface_argb = Some(surface_argb);
                self.data.settings.glass_intensity = glass_intensity;
                self.data.settings.glass_refraction_strength = glass_refraction;
                self.data.settings.custom_corner_radius_dp = corner_radius_dp;
                self.data.settings.theme_mode = if is_dark { ThemeMode::Dark } else { ThemeMode::Light };
                self.toast = Some("Custom theme saved & applied".into());
                persist_state = true;
            }
            BrowserAction::DeleteCustomThemePreset { id } => {
                self.data.custom_themes.retain(|p| p.id != id);
                if self.data.settings.custom_theme_id.as_deref() == Some(&id) {
                    self.data.settings.custom_theme_id = None;
                    self.data.settings.custom_primary_argb = None;
                    self.data.settings.custom_secondary_argb = None;
                    self.data.settings.custom_surface_argb = None;
                }
                persist_state = true;
            }

            // --- Reading List & Quick Notes ---
            BrowserAction::AddToReadingList {
                title,
                url,
                favicon_url,
                excerpt,
            } => {
                if !url.trim().is_empty() && !self.data.reading_list.iter().any(|r| r.url == url) {
                    let resolved_fav = favicon_url.or_else(|| infer_favicon_url(&url));
                    self.data.next_id += 1;
                    self.data.reading_list.insert(
                        0,
                        ReadingListItem {
                            id: self.data.next_id,
                            title: if title.trim().is_empty() { format_display_host(&url) } else { title },
                            url,
                            favicon_url: resolved_fav,
                            excerpt,
                            is_read: false,
                            added_at: now_ms(),
                        },
                    );
                    self.toast = Some("Saved to Reading List".into());
                    persist_state = true;
                }
            }
            BrowserAction::ToggleReadingListRead { id } => {
                if let Some(item) = self.data.reading_list.iter_mut().find(|r| r.id == id) {
                    item.is_read = !item.is_read;
                    persist_state = true;
                }
            }
            BrowserAction::DeleteReadingListItem { id } => {
                self.data.reading_list.retain(|r| r.id != id);
                persist_state = true;
            }
            BrowserAction::UpsertQuickNote {
                id,
                title,
                content,
                attached_url,
                pinned,
            } => {
                if let Some(existing_id) = id {
                    if let Some(note) = self.data.quick_notes.iter_mut().find(|n| n.id == existing_id) {
                        note.title = title;
                        note.content = content;
                        note.attached_url = attached_url;
                        note.pinned = pinned;
                        note.updated_at = now_ms();
                    }
                } else if !title.trim().is_empty() || !content.trim().is_empty() {
                    self.data.next_id += 1;
                    self.data.quick_notes.insert(
                        0,
                        QuickNote {
                            id: self.data.next_id,
                            title: if title.trim().is_empty() { "Untitled Note".into() } else { title },
                            content,
                            attached_url,
                            pinned,
                            updated_at: now_ms(),
                        },
                    );
                }
                self.data.quick_notes.sort_by(|a, b| b.pinned.cmp(&a.pinned).then(b.updated_at.cmp(&a.updated_at)));
                persist_state = true;
            }
            BrowserAction::DeleteQuickNote { id } => {
                self.data.quick_notes.retain(|n| n.id != id);
                persist_state = true;
            }

            BrowserAction::Navigate { tab_id, input } => {
                let target_id = tab_id.unwrap_or_else(|| self.focused_tab_id());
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
                        tab.favicon_url = infer_favicon_url(&resolved);
                        tab.is_loading = true;
                        tab.progress = 10;
                        tab.safe_browsing_threat_url = None;
                    }
                }
                self.sync_session_urls();
                persist_state = true;
            }
            BrowserAction::GoHome { tab_id } => {
                let target_id = tab_id.unwrap_or_else(|| self.focused_tab_id());
                if let Some(tab) = self.tabs.iter_mut().find(|t| t.id == target_id) {
                    tab.is_start_page = true;
                    tab.is_app_mode = false;
                    tab.title = if tab.is_private { "Private Tab".into() } else { "New Tab".into() };
                    tab.url.clear();
                    tab.favicon_url = None;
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
                favicon_url,
                is_start_page,
                can_go_back,
                can_go_forward,
                is_loading,
                progress,
                is_reader_available,
                is_reader_active,
                is_desktop_mode,
                is_app_mode,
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
                        if tab.url != u && favicon_url.is_none() {
                            tab.favicon_url = infer_favicon_url(&u);
                        }
                        tab.url = u;
                    }
                    if let Some(ti) = title { tab.title = ti; }
                    if let Some(fav) = favicon_url.as_ref().filter(|s| !s.trim().is_empty()) {
                        tab.favicon_url = Some(fav.clone());
                        let tab_host = extract_host(&tab.url);
                        if !tab_host.is_empty() {
                            for h in &mut self.data.history {
                                if extract_host(&h.url) == tab_host {
                                    h.favicon_url = Some(fav.clone());
                                }
                            }
                            for bm in &mut self.data.bookmarks {
                                if extract_host(&bm.url) == tab_host {
                                    bm.favicon_url = Some(fav.clone());
                                }
                            }
                            for sc in &mut self.data.shortcuts {
                                if extract_host(&sc.url) == tab_host {
                                    sc.favicon_url = Some(fav.clone());
                                }
                            }
                        }
                    }
                    if let Some(sp) = is_start_page { tab.is_start_page = sp; }
                    if let Some(b) = can_go_back { tab.can_go_back = b; }
                    if let Some(f) = can_go_forward { tab.can_go_forward = f; }
                    if let Some(l) = is_loading { tab.is_loading = l; }
                    if let Some(p) = progress { tab.progress = p; }
                    if let Some(ra) = is_reader_available { tab.is_reader_mode_available = ra; }
                    if let Some(ract) = is_reader_active { tab.is_reader_mode_active = ract; }
                    if let Some(dm) = is_desktop_mode { tab.is_desktop_mode = dm; }
                    if let Some(am) = is_app_mode { tab.is_app_mode = am; }
                    if let Some(zp) = zoom_percent { tab.zoom_percent = zp.clamp(50, 200); }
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
                    if let Some(tr) = is_translated { tab.is_translated = tr; }
                    if translated_language.is_some() { tab.translated_language = translated_language; }
                }
            }
            BrowserAction::RecordVisit { title, url, favicon_url } => {
                if url.starts_with("http") {
                    let now = now_ms();
                    let tab_fav = self
                        .tabs
                        .iter()
                        .find(|t| t.url == url)
                        .and_then(|t| t.favicon_url.clone());
                    let resolved_fav = favicon_url.or(tab_fav).or_else(|| infer_favicon_url(&url));
                    if let Some(existing) = self.data.history.iter_mut().find(|h| h.url == url) {
                        if !title.trim().is_empty() { existing.title = title; }
                        if resolved_fav.is_some() { existing.favicon_url = resolved_fav; }
                        existing.visit_count += 1;
                        existing.last_visited_at = now;
                    } else {
                        self.data.next_id += 1;
                        self.data.history.insert(
                            0,
                            HistoryItem {
                                id: self.data.next_id,
                                title: if title.trim().is_empty() { format_display_host(&url) } else { title },
                                url,
                                favicon_url: resolved_fav,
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
                let fid = self.focused_tab_id();
                if let Some(tab) = self.tabs.iter().find(|t| t.id == fid) {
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
                                    favicon_url: tab.favicon_url.clone().or_else(|| infer_favicon_url(&tab.url)),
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
            BrowserAction::AddBookmark { title, url, favicon_url, folder } => {
                if !url.trim().is_empty() {
                    let normalized = if url.contains("://") { url } else { format!("https://{url}") };
                    if !self.data.bookmarks.iter().any(|b| b.url == normalized) {
                        let resolved_fav = favicon_url.or_else(|| infer_favicon_url(&normalized));
                        self.data.next_id += 1;
                        self.data.bookmarks.insert(
                            0,
                            BookmarkItem {
                                id: self.data.next_id,
                                title: if title.trim().is_empty() { normalized.clone() } else { title },
                                url: normalized,
                                favicon_url: resolved_fav,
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
            BrowserAction::ImportFullBackupJson { json } => {
                if let Ok(imported) = serde_json::from_str::<PersistedData>(&json) {
                    self.data.settings = imported.settings;
                    for bm in imported.bookmarks {
                        if !self.data.bookmarks.iter().any(|b| b.url == bm.url) {
                            self.data.bookmarks.push(bm);
                        }
                    }
                    for note in imported.quick_notes {
                        self.data.quick_notes.push(note);
                    }
                    for rl in imported.reading_list {
                        if !self.data.reading_list.iter().any(|r| r.url == rl.url) {
                            self.data.reading_list.push(rl);
                        }
                    }
                    for th in imported.custom_themes {
                        if !self.data.custom_themes.iter().any(|t| t.id == th.id) {
                            self.data.custom_themes.push(th);
                        }
                    }
                    self.toast = Some("Full backup imported".into());
                    persist_state = true;
                } else {
                    self.toast = Some("Invalid VEYRA backup JSON".into());
                }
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
                    favicon_url: infer_favicon_url(&normalized),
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
                if let Some(existing) = self.data.site_permissions.iter_mut().find(|p| p.origin == permission.origin) {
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
                id_override,
                file_name,
                url,
                mime_type,
                local_path,
            } => {
                let id = id_override.unwrap_or_else(|| {
                    self.data.next_id += 1;
                    self.data.next_id
                });
                let category = classify_download_category(&file_name, &mime_type);
                self.data.downloads.insert(
                    0,
                    DownloadItem {
                        id,
                        file_name,
                        url,
                        mime_type,
                        category,
                        total_bytes: 0,
                        downloaded_bytes: 0,
                        speed_bps: 0,
                        eta_seconds: -1,
                        speed_history: Vec::new(),
                        status: DownloadStatus::Running,
                        local_path,
                        local_uri: None,
                        created_at: now_ms(),
                    },
                );
                persist_state = true;
            }
            BrowserAction::UpdateDownloadProgress {
                id,
                status,
                downloaded_bytes,
                total_bytes,
                speed_bps,
                eta_seconds,
                local_path,
                local_uri,
            } => {
                if let Some(dl) = self.data.downloads.iter_mut().find(|d| d.id == id) {
                    dl.status = status;
                    dl.downloaded_bytes = downloaded_bytes;
                    if total_bytes > 0 { dl.total_bytes = total_bytes; }
                    dl.speed_bps = speed_bps;
                    dl.eta_seconds = eta_seconds;
                    if speed_bps > 0 {
                        dl.speed_history.push(speed_bps);
                        if dl.speed_history.len() > 24 {
                            dl.speed_history.remove(0);
                        }
                    }
                    if local_path.is_some() { dl.local_path = local_path; }
                    if local_uri.is_some() { dl.local_uri = local_uri; }
                    if status == DownloadStatus::Completed || status == DownloadStatus::Paused || status == DownloadStatus::Failed || status == DownloadStatus::Cancelled {
                        dl.speed_bps = 0;
                        persist_state = true;
                    }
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
            BrowserAction::SaveCredential { origin, username, password } => {
                let norm = extract_host(&origin).trim_start_matches("www.").to_string();
                if !norm.is_empty() && !username.trim().is_empty() && !password.is_empty() {
                    if let Some(existing) = self.vault.credentials.iter_mut().find(|c| c.origin == norm && c.username == username) {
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
                    let host = extract_host(&template);
                    let icon_url = if host.is_empty() {
                        None
                    } else {
                        let scheme = if template.starts_with("http://") { "http" } else { "https" };
                        Some(format!("{scheme}://{host}/favicon.ico"))
                    };
                    self.data.settings.custom_search_engines.push(SearchEngine {
                        id: id.clone(),
                        name: name.trim().to_string(),
                        search_url_template: template.trim().to_string(),
                        suggest_url_template: None,
                        badge,
                        icon_url,
                        custom_icon_uri: None,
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
            BrowserAction::LogConsole { level, message, source, line } => {
                self.data.next_id += 1;
                self.console_logs.push_front(DevToolsConsoleEntry {
                    id: self.data.next_id,
                    level,
                    message,
                    source,
                    line,
                    timestamp: now_ms(),
                });
                while self.console_logs.len() > 160 { self.console_logs.pop_back(); }
            }
            BrowserAction::LogNetwork { url, method, resource_type, blocked } => {
                self.data.next_id += 1;
                self.network_logs.push_front(DevToolsNetworkEntry {
                    id: self.data.next_id,
                    url,
                    method,
                    resource_type,
                    blocked,
                    timestamp: now_ms(),
                });
                while self.network_logs.len() > 200 { self.network_logs.pop_back(); }
            }
            BrowserAction::ClearConsole => self.console_logs.clear(),
            BrowserAction::ClearNetwork => self.network_logs.clear(),
            // --- Command Center Customization ---
            BrowserAction::SetCommandCategory { category } => {
                self.data.last_command_category = category;
                persist_state = true;
            }
            BrowserAction::ToggleCommandPinned { id } => {
                if let Some(act) = self.data.command_actions.iter_mut().find(|a| a.id == id) {
                    act.pinned = !act.pinned;
                    persist_state = true;
                } else if let Some(sc) = self.data.custom_command_shortcuts.iter_mut().find(|s| s.id == id) {
                    sc.pinned = !sc.pinned;
                    persist_state = true;
                }
            }
            BrowserAction::ToggleCommandVisible { id } => {
                if let Some(act) = self.data.command_actions.iter_mut().find(|a| a.id == id) {
                    act.visible = !act.visible;
                    persist_state = true;
                } else if let Some(sc) = self.data.custom_command_shortcuts.iter_mut().find(|s| s.id == id) {
                    sc.visible = !sc.visible;
                    persist_state = true;
                }
            }
            BrowserAction::ReorderCommandAction { from_id, to_id } => {
                self.data.command_actions.sort_by_key(|a| a.sort_order);
                if let (Some(from_idx), Some(to_idx)) = (
                    self.data.command_actions.iter().position(|a| a.id == from_id),
                    self.data.command_actions.iter().position(|a| a.id == to_id),
                ) {
                    let moved = self.data.command_actions.remove(from_idx);
                    self.data.command_actions.insert(to_idx, moved);
                    for (idx, a) in self.data.command_actions.iter_mut().enumerate() {
                        a.sort_order = idx as i32;
                    }
                    persist_state = true;
                } else {
                    self.data.custom_command_shortcuts.sort_by_key(|s| s.sort_order);
                    if let (Some(from_idx), Some(to_idx)) = (
                        self.data.custom_command_shortcuts.iter().position(|s| s.id == from_id),
                        self.data.custom_command_shortcuts.iter().position(|s| s.id == to_id),
                    ) {
                        let moved = self.data.custom_command_shortcuts.remove(from_idx);
                        self.data.custom_command_shortcuts.insert(to_idx, moved);
                        for (idx, s) in self.data.custom_command_shortcuts.iter_mut().enumerate() {
                            s.sort_order = idx as i32;
                        }
                        persist_state = true;
                    }
                }
            }
            BrowserAction::AddCustomCommandShortcut {
                label,
                category,
                action_type,
                payload,
                icon_key,
                pinned,
            } => {
                if !label.trim().is_empty() && !payload.trim().is_empty() {
                    self.data.next_id += 1;
                    let id = format!("cmd_custom_{}", self.data.next_id);
                    let order = self.data.custom_command_shortcuts.len() as i32;
                    let final_payload = if action_type == "open_url" && !payload.contains("://") {
                        format!("https://{}", payload.trim())
                    } else {
                        payload.trim().to_string()
                    };
                    self.data.custom_command_shortcuts.push(CustomCommandShortcut {
                        id,
                        label: label.trim().to_string(),
                        category: if category.trim().is_empty() { "browser_tools".into() } else { category },
                        action_type,
                        payload: final_payload,
                        icon_key: if icon_key.trim().is_empty() { "Link".into() } else { icon_key },
                        visible: true,
                        pinned,
                        sort_order: order,
                    });
                    self.toast = Some("Custom shortcut added".into());
                    persist_state = true;
                }
            }
            BrowserAction::DeleteCustomCommandShortcut { id } => {
                self.data.custom_command_shortcuts.retain(|s| s.id != id);
                persist_state = true;
            }
            BrowserAction::ResetCommandCenter => {
                self.data.command_actions = default_command_actions();
                self.data.last_command_category = "all".into();
                self.toast = Some("Command Center reset to defaults".into());
                persist_state = true;
            }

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

    fn focused_tab_id(&self) -> String {
        if self.split_screen.enabled && self.split_screen.focused_pane == 1 {
            if let Some(ref sec) = self.split_screen.secondary_tab_id {
                return sec.clone();
            }
        }
        self.active_tab_id.clone()
    }

    pub fn build_extension_script_for_url(&self, page_url: &str) -> String {
        crate::extensions::build_injection_script(&self.data.extensions, page_url)
    }

    pub fn export_extensions_json(&self) -> String {
        let installed: Vec<&BrowserExtension> = self
            .data
            .extensions
            .iter()
            .filter(|e| e.installed)
            .collect();
        serde_json::to_string_pretty(&installed).unwrap_or_else(|_| "[]".into())
    }

    pub fn search_history(&self, query: &str, limit: usize) -> Vec<HistoryItem> {
        let q = query.trim().to_ascii_lowercase();
        if q.len() < 2 { return Vec::new(); }
        let mut matches: Vec<HistoryItem> = self
            .data
            .history
            .iter()
            .filter(|h| h.title.to_ascii_lowercase().contains(&q) || h.url.to_ascii_lowercase().contains(&q))
            .cloned()
            .collect();
        matches.sort_by(|a, b| b.visit_count.cmp(&a.visit_count).then(b.last_visited_at.cmp(&a.last_visited_at)));
        matches.truncate(limit);
        matches
    }

    pub fn find_credentials_for_origin(&self, url_or_host: &str) -> Vec<SavedCredential> {
        let host = extract_host(url_or_host).trim_start_matches("www.").to_string();
        if host.is_empty() { return Vec::new(); }
        self.vault
            .credentials
            .iter()
            .filter(|c| c.origin == host || host.ends_with(&format!(".{}", c.origin)) || c.origin.ends_with(&format!(".{host}")))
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

    pub fn export_full_backup_json(&self) -> String {
        serde_json::to_string_pretty(&self.data).unwrap_or_else(|_| "{}".into())
    }

    pub fn allocate_download_id(&mut self) -> u64 {
        self.uid_counter += 1;
        self.uid_counter
    }

    fn import_bookmarks_html(&mut self, html: &str) -> usize {
        let mut added = 0usize;
        let lower = html.to_ascii_lowercase();
        let mut idx = 0usize;
        while let Some(a_start) = lower[idx..].find("<a ") {
            let abs_start = idx + a_start;
            let Some(href_pos) = lower[abs_start..].find("href=\"") else { break; };
            let url_start = abs_start + href_pos + 6;
            let Some(url_end_rel) = html[url_start..].find('"') else { break; };
            let url = html[url_start..url_start + url_end_rel].trim().to_string();
            let Some(tag_close_rel) = html[url_start + url_end_rel..].find('>') else { break; };
            let title_start = url_start + url_end_rel + tag_close_rel + 1;
            let Some(a_close_rel) = lower[title_start..].find("</a>") else { break; };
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
                        favicon_url: infer_favicon_url(&url),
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
        if !self.data.settings.auto_hibernate_inactive_tabs { return; }
        let max_live = self.data.settings.max_live_webviews.clamp(2, 12);
        let active_id = self.active_tab_id.clone();
        let sec_id = self.split_screen.secondary_tab_id.clone();
        let mut live: Vec<(String, u64)> = self
            .tabs
            .iter()
            .filter(|t| {
                !t.is_start_page
                    && !t.is_hibernated
                    && t.id != active_id
                    && sec_id.as_deref() != Some(t.id.as_str())
            })
            .map(|t| (t.id.clone(), t.last_accessed_at))
            .collect();
        if live.len() < max_live { return; }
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

fn classify_download_category(file_name: &str, mime: &str) -> String {
    let ext = file_name.rsplit('.').next().unwrap_or("").to_ascii_lowercase();
    let m = mime.to_ascii_lowercase();
    match ext.as_str() {
        "png" | "jpg" | "jpeg" | "webp" | "gif" | "svg" | "psd" => "Images".into(),
        "mp4" | "mkv" | "webm" | "mov" | "avi" => "Videos".into(),
        "apk" | "exe" | "msi" | "dmg" | "deb" => "Applications".into(),
        "zip" | "rar" | "7z" | "tar" | "gz" | "xz" => "Archives".into(),
        "pdf" => "PDFs".into(),
        "ppt" | "pptx" | "key" | "odp" => "Presentations".into(),
        _ if m.starts_with("image/") => "Images".into(),
        _ if m.starts_with("video/") => "Videos".into(),
        _ if m.contains("pdf") => "PDFs".into(),
        _ => "Other".into(),
    }
}

fn new_start_tab(id: String, workspace_id: String, is_private: bool, zoom: i32) -> BrowserTab {
    BrowserTab {
        id,
        title: if is_private { "Private Tab".into() } else { "New Tab".into() },
        url: String::new(),
        workspace_id,
        is_private,
        is_start_page: true,
        zoom_percent: zoom,
        last_accessed_at: now_ms(),
        ..BrowserTab::default()
    }
}

fn new_url_tab(
    id: String,
    url: String,
    workspace_id: String,
    group_id: Option<String>,
    is_private: bool,
    is_app_mode: bool,
    zoom: i32,
) -> BrowserTab {
    let fav = if is_private { None } else { infer_favicon_url(&url) };
    BrowserTab {
        id,
        title: format_display_host(&url),
        favicon_url: fav,
        url,
        workspace_id,
        group_id,
        is_private,
        is_app_mode,
        is_start_page: false,
        is_loading: true,
        progress: 10,
        zoom_percent: zoom,
        last_accessed_at: now_ms(),
        ..BrowserTab::default()
    }
}

pub fn infer_favicon_url(raw_url: &str) -> Option<String> {
    let host = extract_host(raw_url);
    if host.is_empty() || !raw_url.starts_with("http") {
        return None;
    }
    let scheme = if raw_url.starts_with("http://") { "http" } else { "https" };
    Some(format!("{scheme}://{host}/favicon.ico"))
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

trait IterNoneExt<T> {
    fn none<F>(&mut self, f: F) -> bool
    where
        F: FnMut(&T) -> bool;
}
impl<T, I: Iterator<Item = T>> IterNoneExt<T> for I {
    fn none<F>(&mut self, mut f: F) -> bool
    where
        F: FnMut(&T) -> bool,
    {
        !self.any(|x| f(&x))
    }
}
