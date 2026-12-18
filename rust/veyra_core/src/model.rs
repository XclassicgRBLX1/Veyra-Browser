use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ThemeMode {
    Dark,
    Light,
    System,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum AccentPreset {
    Violet,
    Cyan,
    Rose,
    Emerald,
    Amber,
    Ice,
}

impl AccentPreset {
    pub fn colors(self) -> (u32, u32) {
        match self {
            AccentPreset::Violet => (0xFFD95BFF, 0xFF6B8CFF),
            AccentPreset::Cyan => (0xFF38E4FF, 0xFF5B7FFF),
            AccentPreset::Rose => (0xFFFF4D9E, 0xFFA259FF),
            AccentPreset::Emerald => (0xFF2EE59D, 0xFF19B5FE),
            AccentPreset::Amber => (0xFFFFA94D, 0xFFFF5E7E),
            AccentPreset::Ice => (0xFFE2E8F0, 0xFF94A3B8),
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum AddressBarPosition {
    Bottom,
    Top,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum StartupBehavior {
    StartPage,
    RestoreTabs,
    CustomUrl,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum TabLayoutStyle {
    Grid,
    Stack,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum BackgroundType {
    Animated,
    Gradient,
    Gallery,
    CustomImage,
    Video,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum AnimatedBgPreset {
    LiquidAurora,
    NebulaMesh,
    PrismWaves,
    ObsidianFlow,
    CyberRipple,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum GradientPreset {
    VeyraPrism,
    MidnightViolet,
    OceanGlass,
    AuroraMint,
    SolarEmber,
    MonochromeSilk,
}

impl GradientPreset {
    pub fn colors(self) -> [u32; 4] {
        match self {
            GradientPreset::VeyraPrism => [0xFF0B0718, 0xFF2A114B, 0xFF5A1D6E, 0xFF0D1E3A],
            GradientPreset::MidnightViolet => [0xFF05060C, 0xFF1A1038, 0xFF321A5E, 0xFF070912],
            GradientPreset::OceanGlass => [0xFF04101B, 0xFF0C2D48, 0xFF145374, 0xFF061626],
            GradientPreset::AuroraMint => [0xFF051412, 0xFF0C3B34, 0xFF135E53, 0xFF071B26],
            GradientPreset::SolarEmber => [0xFF16080E, 0xFF431229, 0xFF6B213A, 0xFF1C0C16],
            GradientPreset::MonochromeSilk => [0xFF090A0F, 0xFF1C202B, 0xFF2B3140, 0xFF0B0D14],
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum GalleryWallpaper {
    CrystalVortex,
    AbyssalSilk,
    NeonHorizon,
    FrostedQuartz,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct BackgroundConfig {
    pub bg_type: BackgroundType,
    pub animated_preset: AnimatedBgPreset,
    pub gradient_preset: GradientPreset,
    pub gallery_wallpaper: GalleryWallpaper,
    pub custom_image_path: Option<String>,
    pub custom_video_path: Option<String>,
    pub blur_dp: f32,
    pub opacity: f32,
    pub dimming: f32,
}

impl Default for BackgroundConfig {
    fn default() -> Self {
        Self {
            bg_type: BackgroundType::Animated,
            animated_preset: AnimatedBgPreset::LiquidAurora,
            gradient_preset: GradientPreset::VeyraPrism,
            gallery_wallpaper: GalleryWallpaper::CrystalVortex,
            custom_image_path: None,
            custom_video_path: None,
            blur_dp: 0.0,
            opacity: 1.0,
            dimming: 0.22,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct StartPageWidgetsConfig {
    pub show_clock: bool,
    pub use_24_hour_clock: bool,
    pub show_weather: bool,
    pub weather_city: String,
    pub show_shortcuts: bool,
    pub show_frequently_visited: bool,
    pub show_bookmarks: bool,
    pub show_recently_visited: bool,
    pub show_privacy_stats: bool,
    pub show_reading_list_card: bool,
    pub show_quick_notes_card: bool,
    pub custom_greeting: String,
}

impl Default for StartPageWidgetsConfig {
    fn default() -> Self {
        Self {
            show_clock: true,
            use_24_hour_clock: false,
            show_weather: true,
            weather_city: "San Francisco".to_string(),
            show_shortcuts: true,
            show_frequently_visited: true,
            show_bookmarks: true,
            show_recently_visited: true,
            show_privacy_stats: true,
            show_reading_list_card: true,
            show_quick_notes_card: false,
            custom_greeting: String::new(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct SearchEngine {
    pub id: String,
    pub name: String,
    pub search_url_template: String,
    pub suggest_url_template: Option<String>,
    pub badge: String,
    pub icon_url: Option<String>,
    pub custom_icon_uri: Option<String>,
    pub is_custom: bool,
}

impl Default for SearchEngine {
    fn default() -> Self {
        Self {
            id: "duckduckgo".to_string(),
            name: "DuckDuckGo".to_string(),
            search_url_template: "https://duckduckgo.com/?q=%s".to_string(),
            suggest_url_template: Some("https://duckduckgo.com/ac/?q=%s&type=list".to_string()),
            badge: "D".to_string(),
            icon_url: Some("https://duckduckgo.com/favicon.ico".to_string()),
            custom_icon_uri: None,
            is_custom: false,
        }
    }
}

impl SearchEngine {
    pub fn built_in() -> Vec<SearchEngine> {
        vec![
            SearchEngine {
                id: "duckduckgo".into(),
                name: "DuckDuckGo".into(),
                search_url_template: "https://duckduckgo.com/?q=%s".into(),
                suggest_url_template: Some("https://duckduckgo.com/ac/?q=%s&type=list".into()),
                badge: "D".into(),
                icon_url: Some("https://duckduckgo.com/favicon.ico".into()),
                custom_icon_uri: None,
                is_custom: false,
            },
            SearchEngine {
                id: "google".into(),
                name: "Google".into(),
                search_url_template: "https://www.google.com/search?q=%s".into(),
                suggest_url_template: Some("https://suggestqueries.google.com/complete/search?client=firefox&q=%s".into()),
                badge: "G".into(),
                icon_url: Some("https://www.google.com/favicon.ico".into()),
                custom_icon_uri: None,
                is_custom: false,
            },
            SearchEngine {
                id: "brave".into(),
                name: "Brave Search".into(),
                search_url_template: "https://search.brave.com/search?q=%s".into(),
                suggest_url_template: Some("https://search.brave.com/api/suggest?q=%s".into()),
                badge: "B".into(),
                icon_url: Some("https://brave.com/static-assets/images/brave-favicon.png".into()),
                custom_icon_uri: None,
                is_custom: false,
            },
            SearchEngine {
                id: "bing".into(),
                name: "Microsoft Bing".into(),
                search_url_template: "https://www.bing.com/search?q=%s".into(),
                suggest_url_template: None,
                badge: "Bi".into(),
                icon_url: Some("https://www.bing.com/sa/simg/favicon-trans-bg-blue-mg.ico".into()),
                custom_icon_uri: None,
                is_custom: false,
            },
            SearchEngine {
                id: "ecosia".into(),
                name: "Ecosia".into(),
                search_url_template: "https://www.ecosia.org/search?q=%s".into(),
                suggest_url_template: None,
                badge: "E".into(),
                icon_url: Some("https://www.ecosia.org/static/icons/favicon.ico".into()),
                custom_icon_uri: None,
                is_custom: false,
            },
            SearchEngine {
                id: "yahoo".into(),
                name: "Yahoo".into(),
                search_url_template: "https://search.yahoo.com/search?p=%s".into(),
                suggest_url_template: None,
                badge: "Y".into(),
                icon_url: Some("https://search.yahoo.com/favicon.ico".into()),
                custom_icon_uri: None,
                is_custom: false,
            },
            SearchEngine {
                id: "startpage".into(),
                name: "Startpage".into(),
                search_url_template: "https://www.startpage.com/do/dsearch?query=%s".into(),
                suggest_url_template: None,
                badge: "SP".into(),
                icon_url: Some("https://www.startpage.com/sp/cdn/favicons/favicon-32x32-default.png".into()),
                custom_icon_uri: None,
                is_custom: false,
            },
            SearchEngine {
                id: "qwant".into(),
                name: "Qwant".into(),
                search_url_template: "https://www.qwant.com/?q=%s".into(),
                suggest_url_template: None,
                badge: "Q".into(),
                icon_url: Some("https://www.qwant.com/favicon-32x32.png".into()),
                custom_icon_uri: None,
                is_custom: false,
            },
        ]
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct CustomThemePreset {
    pub id: String,
    pub name: String,
    pub primary_argb: u32,
    pub secondary_argb: u32,
    pub surface_argb: u32,
    pub glass_intensity: f32,
    pub glass_refraction: f32,
    pub corner_radius_dp: f32,
    pub is_dark: bool,
}

impl Default for CustomThemePreset {
    fn default() -> Self {
        Self {
            id: "veyra_default".into(),
            name: "Veyra Obsidian".into(),
            primary_argb: 0xFFD95BFF,
            secondary_argb: 0xFF6B8CFF,
            surface_argb: 0xFF10141B,
            glass_intensity: 0.84,
            glass_refraction: 0.72,
            corner_radius_dp: 18.0,
            is_dark: true,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct BrowserSettings {
    pub theme_mode: ThemeMode,
    pub accent_preset: AccentPreset,
    pub auto_match_background_buttons: bool,
    pub custom_theme_id: Option<String>,
    pub custom_primary_argb: Option<u32>,
    pub custom_secondary_argb: Option<u32>,
    pub custom_surface_argb: Option<u32>,
    pub custom_corner_radius_dp: f32,
    pub glass_intensity: f32,
    pub glass_refraction_strength: f32,
    pub glass_blur_enabled: bool,
    pub liquid_glass_enabled: bool,
    pub auto_favicons_enabled: bool,
    pub fallback_icon_style: String,
    pub favicon_cache_ttl_hours: u32,
    pub developer_mode_extensions: bool,
    pub active_extension_profile_id: String,
    pub address_bar_position: AddressBarPosition,
    pub compact_toolbar: bool,
    pub show_sidebar_button: bool,
    pub show_home_button: bool,
    pub show_forward_button: bool,

    pub background: BackgroundConfig,
    pub widgets: StartPageWidgetsConfig,

    pub selected_search_engine_id: String,
    pub custom_search_engines: Vec<SearchEngine>,
    pub search_suggestions_enabled: bool,

    pub ad_block_enabled: bool,
    pub tracker_block_enabled: bool,
    pub popup_block_enabled: bool,
    pub https_first_enabled: bool,
    pub safe_browsing_enabled: bool,
    pub do_not_track_enabled: bool,
    pub block_third_party_cookies: bool,
    pub autofill_enabled: bool,
    pub save_passwords_prompt: bool,
    pub clear_history_on_exit: bool,
    pub clear_cookies_on_exit: bool,

    pub ask_before_dangerous_downloads: bool,
    pub max_concurrent_downloads: usize,
    pub show_bookmarks_on_start_page: bool,

    pub startup_behavior: StartupBehavior,
    pub custom_homepage_url: String,

    pub tab_layout_style: TabLayoutStyle,
    pub open_new_tabs_in_background: bool,
    pub auto_hibernate_inactive_tabs: bool,
    pub max_live_webviews: usize,
    pub confirm_close_all_tabs: bool,

    pub lite_mode_enabled: bool,
    pub preload_pages_enabled: bool,
    pub smooth_scrolling_enabled: bool,

    pub default_zoom_percent: i32,
    pub force_enable_zoom: bool,
    pub reduced_motion: bool,
    pub high_contrast_glass: bool,
}

impl Default for BrowserSettings {
    fn default() -> Self {
        Self {
            theme_mode: ThemeMode::Dark,
            accent_preset: AccentPreset::Violet,
            auto_match_background_buttons: true,
            custom_theme_id: None,
            custom_primary_argb: None,
            custom_secondary_argb: None,
            custom_surface_argb: None,
            custom_corner_radius_dp: 18.0,
            glass_intensity: 0.84,
            glass_refraction_strength: 0.72,
            glass_blur_enabled: true,
            liquid_glass_enabled: true,
            auto_favicons_enabled: true,
            fallback_icon_style: "rounded_square".into(),
            favicon_cache_ttl_hours: 168,
            developer_mode_extensions: false,
            active_extension_profile_id: "prof_default".into(),
            address_bar_position: AddressBarPosition::Bottom,
            compact_toolbar: false,
            show_sidebar_button: true,
            show_home_button: true,
            show_forward_button: true,
            background: BackgroundConfig::default(),
            widgets: StartPageWidgetsConfig::default(),
            selected_search_engine_id: "duckduckgo".into(),
            custom_search_engines: Vec::new(),
            search_suggestions_enabled: true,
            ad_block_enabled: true,
            tracker_block_enabled: true,
            popup_block_enabled: true,
            https_first_enabled: true,
            safe_browsing_enabled: true,
            do_not_track_enabled: true,
            block_third_party_cookies: true,
            autofill_enabled: true,
            save_passwords_prompt: true,
            clear_history_on_exit: false,
            clear_cookies_on_exit: false,
            ask_before_dangerous_downloads: true,
            max_concurrent_downloads: 2,
            show_bookmarks_on_start_page: true,
            startup_behavior: StartupBehavior::StartPage,
            custom_homepage_url: "https://duckduckgo.com".into(),
            tab_layout_style: TabLayoutStyle::Grid,
            open_new_tabs_in_background: false,
            auto_hibernate_inactive_tabs: true,
            max_live_webviews: 5,
            confirm_close_all_tabs: true,
            lite_mode_enabled: false,
            preload_pages_enabled: true,
            smooth_scrolling_enabled: true,
            default_zoom_percent: 100,
            force_enable_zoom: false,
            reduced_motion: false,
            high_contrast_glass: false,
        }
    }
}

impl BrowserSettings {
    pub fn all_search_engines(&self) -> Vec<SearchEngine> {
        let mut all = SearchEngine::built_in();
        all.extend(self.custom_search_engines.iter().cloned());
        all
    }

    pub fn active_search_engine(&self) -> SearchEngine {
        self.all_search_engines()
            .into_iter()
            .find(|e| e.id == self.selected_search_engine_id)
            .unwrap_or_default()
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct Workspace {
    pub id: String,
    pub name: String,
    pub icon_name: String,
    pub color_argb: u32,
}

impl Default for Workspace {
    fn default() -> Self {
        Self {
            id: "ws_personal".into(),
            name: "Personal".into(),
            icon_name: "Home".into(),
            color_argb: 0xFFD95BFF,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct TabGroup {
    pub id: String,
    pub name: String,
    pub category: String,
    pub color_argb: u32,
    pub collapsed: bool,
    pub workspace_id: String,
}

impl Default for TabGroup {
    fn default() -> Self {
        Self {
            id: "grp_general".into(),
            name: "General".into(),
            category: "Custom".into(),
            color_argb: 0xFF6B8CFF,
            collapsed: false,
            workspace_id: "ws_personal".into(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct SplitScreenState {
    pub enabled: bool,
    pub secondary_tab_id: Option<String>,
    pub split_ratio: f32,
    pub focused_pane: u8, // 0 = primary, 1 = secondary
}

impl Default for SplitScreenState {
    fn default() -> Self {
        Self {
            enabled: false,
            secondary_tab_id: None,
            split_ratio: 0.5,
            focused_pane: 0,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct BrowserExtension {
    pub id: String,
    pub name: String,
    pub author: String,
    pub description: String,
    pub version: String,
    pub latest_version: Option<String>,
    pub update_notes: String,
    pub verified: bool,
    pub category: String,
    pub featured: bool,
    pub popular: bool,
    pub recently_added: bool,
    pub installed: bool,
    pub enabled: bool,
    pub host_pattern: String,
    pub allowed_hosts: Vec<String>,
    pub permissions: Vec<String>,
    pub privacy_note: String,
    pub icon_key: String,
    pub content_js: String,
    pub content_css: String,
}

impl Default for BrowserExtension {
    fn default() -> Self {
        Self {
            id: String::new(),
            name: String::new(),
            author: String::new(),
            description: String::new(),
            version: "1.0.0".into(),
            latest_version: None,
            update_notes: String::new(),
            verified: false,
            category: "Productivity".into(),
            featured: false,
            popular: false,
            recently_added: false,
            installed: false,
            enabled: false,
            host_pattern: "*".into(),
            allowed_hosts: Vec::new(),
            permissions: vec!["Run scoped CSS/JS content script".into()],
            privacy_note: "Executes locally inside sandboxed WebView. No external telemetry.".into(),
            icon_key: "Extension".into(),
            content_js: String::new(),
            content_css: String::new(),
        }
    }
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(default)]
pub struct ExtensionProfile {
    pub id: String,
    pub name: String,
    pub description: String,
    pub enabled_extension_ids: Vec<String>,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(default)]
pub struct ExtensionExecutionLog {
    pub id: u64,
    pub extension_id: String,
    pub extension_name: String,
    pub host: String,
    pub status: String,
    pub message: String,
    pub timestamp: u64,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(default)]
pub struct FaviconEntry {
    pub host: String,
    pub icon_url: String,
    pub local_path: Option<String>,
    pub is_custom: bool,
    pub updated_at_ms: u64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct ReadingListItem {
    pub id: u64,
    pub title: String,
    pub url: String,
    pub favicon_url: Option<String>,
    pub excerpt: String,
    pub is_read: bool,
    pub added_at: u64,
}

impl Default for ReadingListItem {
    fn default() -> Self {
        Self {
            id: 0,
            title: String::new(),
            url: String::new(),
            favicon_url: None,
            excerpt: String::new(),
            is_read: false,
            added_at: 0,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct QuickNote {
    pub id: u64,
    pub title: String,
    pub content: String,
    pub attached_url: Option<String>,
    pub pinned: bool,
    pub updated_at: u64,
}

impl Default for QuickNote {
    fn default() -> Self {
        Self {
            id: 0,
            title: String::new(),
            content: String::new(),
            attached_url: None,
            pinned: false,
            updated_at: 0,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct CommandActionConfig {
    pub id: String,
    pub title: String,
    pub subtitle: String,
    pub category: String,
    pub icon_key: String,
    pub visible: bool,
    pub pinned: bool,
    pub sort_order: i32,
}

impl Default for CommandActionConfig {
    fn default() -> Self {
        Self {
            id: String::new(),
            title: String::new(),
            subtitle: String::new(),
            category: "page_actions".into(),
            icon_key: "Bolt".into(),
            visible: true,
            pinned: false,
            sort_order: 0,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct CustomCommandShortcut {
    pub id: String,
    pub label: String,
    pub category: String,
    pub action_type: String,
    pub payload: String,
    pub icon_key: String,
    pub visible: bool,
    pub pinned: bool,
    pub sort_order: i32,
}

impl Default for CustomCommandShortcut {
    fn default() -> Self {
        Self {
            id: String::new(),
            label: String::new(),
            category: "browser_tools".into(),
            action_type: "open_url".into(),
            payload: String::new(),
            icon_key: "Link".into(),
            visible: true,
            pinned: true,
            sort_order: 0,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct BrowserTab {
    pub id: String,
    pub title: String,
    pub url: String,
    pub favicon_url: Option<String>,
    pub workspace_id: String,
    pub group_id: Option<String>,
    pub is_pinned: bool,
    pub is_app_mode: bool,
    pub is_private: bool,
    pub is_start_page: bool,
    pub can_go_back: bool,
    pub can_go_forward: bool,
    pub is_loading: bool,
    pub progress: i32,
    pub zoom_percent: i32,
    pub is_desktop_mode: bool,
    pub is_reader_mode_available: bool,
    pub is_reader_mode_active: bool,
    pub blocked_ads_count: u32,
    pub blocked_popups_count: u32,
    pub last_blocked_popup_url: Option<String>,
    pub safe_browsing_threat_url: Option<String>,
    pub is_translated: bool,
    pub translated_language: Option<String>,
    pub last_accessed_at: u64,
    pub is_hibernated: bool,
}

impl Default for BrowserTab {
    fn default() -> Self {
        Self {
            id: String::new(),
            title: "New Tab".into(),
            url: String::new(),
            favicon_url: None,
            workspace_id: "ws_personal".into(),
            group_id: None,
            is_pinned: false,
            is_app_mode: false,
            is_private: false,
            is_start_page: true,
            can_go_back: false,
            can_go_forward: false,
            is_loading: false,
            progress: 0,
            zoom_percent: 100,
            is_desktop_mode: false,
            is_reader_mode_available: false,
            is_reader_mode_active: false,
            blocked_ads_count: 0,
            blocked_popups_count: 0,
            last_blocked_popup_url: None,
            safe_browsing_threat_url: None,
            is_translated: false,
            translated_language: None,
            last_accessed_at: 0,
            is_hibernated: false,
        }
    }
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(default)]
pub struct ClosedTabRecord {
    pub id: String,
    pub title: String,
    pub url: String,
    pub favicon_url: Option<String>,
    pub is_private: bool,
    pub closed_at: u64,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(default)]
pub struct BookmarkItem {
    pub id: u64,
    pub title: String,
    pub url: String,
    pub favicon_url: Option<String>,
    pub folder: String,
    pub created_at: u64,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(default)]
pub struct HistoryItem {
    pub id: u64,
    pub title: String,
    pub url: String,
    pub favicon_url: Option<String>,
    pub visit_count: u32,
    pub last_visited_at: u64,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum DownloadStatus {
    Pending,
    Running,
    Paused,
    Completed,
    Failed,
    Cancelled,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct DownloadItem {
    pub id: u64,
    pub file_name: String,
    pub url: String,
    pub mime_type: String,
    pub category: String,
    pub total_bytes: i64,
    pub downloaded_bytes: i64,
    pub speed_bps: i64,
    pub eta_seconds: i64,
    pub speed_history: Vec<i64>,
    pub status: DownloadStatus,
    pub local_path: Option<String>,
    pub local_uri: Option<String>,
    pub created_at: u64,
}

impl Default for DownloadItem {
    fn default() -> Self {
        Self {
            id: 0,
            file_name: String::new(),
            url: String::new(),
            mime_type: "application/octet-stream".into(),
            category: "Other".into(),
            total_bytes: 0,
            downloaded_bytes: 0,
            speed_bps: 0,
            eta_seconds: -1,
            speed_history: Vec::new(),
            status: DownloadStatus::Pending,
            local_path: None,
            local_uri: None,
            created_at: 0,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum PermissionPolicy {
    Ask,
    Allow,
    Block,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct SitePermission {
    pub origin: String,
    pub ad_shield_enabled: bool,
    pub javascript_enabled: bool,
    pub cookies_enabled: bool,
    pub popups_allowed: bool,
    pub camera_policy: PermissionPolicy,
    pub mic_policy: PermissionPolicy,
    pub location_policy: PermissionPolicy,
    pub notifications_policy: PermissionPolicy,
    pub updated_at: u64,
}

impl Default for SitePermission {
    fn default() -> Self {
        Self {
            origin: String::new(),
            ad_shield_enabled: true,
            javascript_enabled: true,
            cookies_enabled: true,
            popups_allowed: false,
            camera_policy: PermissionPolicy::Ask,
            mic_policy: PermissionPolicy::Ask,
            location_policy: PermissionPolicy::Ask,
            notifications_policy: PermissionPolicy::Ask,
            updated_at: 0,
        }
    }
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(default)]
pub struct ShortcutItem {
    pub id: u64,
    pub title: String,
    pub url: String,
    pub favicon_url: Option<String>,
    pub color_hex: u64,
    pub sort_order: i32,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SavedCredential {
    pub id: String,
    pub origin: String,
    pub username: String,
    pub password: String,
    pub updated_at: u64,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(default)]
pub struct AutofillProfile {
    pub full_name: String,
    pub email: String,
    pub phone: String,
    pub address: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DevToolsConsoleEntry {
    pub id: u64,
    pub level: String,
    pub message: String,
    pub source: String,
    pub line: i32,
    pub timestamp: u64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DevToolsNetworkEntry {
    pub id: u64,
    pub url: String,
    pub method: String,
    pub resource_type: String,
    pub blocked: bool,
    pub timestamp: u64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ReaderBlock {
    pub block_type: String,
    pub text: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ReaderArticle {
    pub title: String,
    pub byline: String,
    pub site_name: String,
    pub reading_time_minutes: i32,
    pub blocks: Vec<ReaderBlock>,
}
