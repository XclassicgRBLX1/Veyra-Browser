package com.veyra.browser.rust

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import com.veyra.browser.R
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.io.File

@Serializable
enum class ThemeMode { DARK, LIGHT, SYSTEM }

@Serializable
enum class AccentPreset(val displayName: String, val primaryHex: Long, val secondaryHex: Long) {
    VIOLET("Veyra Violet", 0xFFD95BFF, 0xFF6B8CFF),
    CYAN("Prism Cyan", 0xFF38E4FF, 0xFF5B7FFF),
    ROSE("Rose Pulse", 0xFFFF4D9E, 0xFFA259FF),
    EMERALD("Emerald Flux", 0xFF2EE59D, 0xFF19B5FE),
    AMBER("Amber Solar", 0xFFFFA94D, 0xFFFF5E7E),
    ICE("Monochrome Ice", 0xFFE2E8F0, 0xFF94A3B8)
}

@Serializable
enum class AddressBarPosition { BOTTOM, TOP }

@Serializable
enum class StartupBehavior { START_PAGE, RESTORE_TABS, CUSTOM_URL }

@Serializable
enum class TabLayoutStyle { GRID, STACK }

@Serializable
enum class BackgroundType { ANIMATED, GRADIENT, GALLERY, CUSTOM_IMAGE, VIDEO }

@Serializable
enum class AnimatedBgPreset(val displayName: String, val subtitle: String) {
    LIQUID_AURORA("Liquid Aurora", "Fluid refraction"),
    NEBULA_MESH("Nebula Mesh", "Bioluminescent waves"),
    PRISM_WAVES("Prism Waves", "Chromatic light ribbons"),
    OBSIDIAN_FLOW("Obsidian Flow", "Deep obsidian currents"),
    CYBER_RIPPLE("Cyber Ripple", "Luminous energy rings")
}

@Serializable
enum class GradientPreset(val displayName: String, val colors: List<Long>) {
    VEYRA_PRISM("Veyra Prism", listOf(0xFF0B0718, 0xFF2A114B, 0xFF5A1D6E, 0xFF0D1E3A)),
    MIDNIGHT_VIOLET("Midnight Violet", listOf(0xFF05060C, 0xFF1A1038, 0xFF321A5E, 0xFF070912)),
    OCEAN_GLASS("Ocean Glass", listOf(0xFF04101B, 0xFF0C2D48, 0xFF145374, 0xFF061626)),
    AURORA_MINT("Aurora Mint", listOf(0xFF051412, 0xFF0C3B34, 0xFF135E53, 0xFF071B26)),
    SOLAR_EMBER("Solar Ember", listOf(0xFF16080E, 0xFF431229, 0xFF6B213A, 0xFF1C0C16)),
    MONOCHROME_SILK("Monochrome Silk", listOf(0xFF090A0F, 0xFF1C202B, 0xFF2B3140, 0xFF0B0D14))
}

@Serializable
enum class GalleryWallpaper(val displayName: String) {
    CRYSTAL_VORTEX("Crystal Vortex"),
    ABYSSAL_SILK("Abyssal Silk"),
    NEON_HORIZON("Neon Horizon"),
    FROSTED_QUARTZ("Frosted Quartz")
}

@Serializable
data class BackgroundConfig(
    @SerialName("bg_type") val type: BackgroundType = BackgroundType.ANIMATED,
    @SerialName("animated_preset") val animatedPreset: AnimatedBgPreset = AnimatedBgPreset.LIQUID_AURORA,
    @SerialName("gradient_preset") val gradientPreset: GradientPreset = GradientPreset.VEYRA_PRISM,
    @SerialName("gallery_wallpaper") val galleryWallpaper: GalleryWallpaper = GalleryWallpaper.CRYSTAL_VORTEX,
    @SerialName("custom_image_path") val customImagePath: String? = null,
    @SerialName("custom_video_path") val customVideoPath: String? = null,
    @SerialName("blur_dp") val blurDp: Float = 0f,
    val opacity: Float = 1f,
    val dimming: Float = 0.22f
)

@Serializable
data class StartPageWidgetsConfig(
    @SerialName("show_clock") val showClock: Boolean = true,
    @SerialName("use_24_hour_clock") val use24HourClock: Boolean = false,
    @SerialName("show_weather") val showWeather: Boolean = true,
    @SerialName("weather_city") val weatherCity: String = "San Francisco",
    @SerialName("show_shortcuts") val showShortcuts: Boolean = true,
    @SerialName("show_frequently_visited") val showFrequentlyVisited: Boolean = true,
    @SerialName("show_bookmarks") val showBookmarks: Boolean = true,
    @SerialName("show_recently_visited") val showRecentlyVisited: Boolean = true,
    @SerialName("show_privacy_stats") val showPrivacyStats: Boolean = true
)

@Serializable
data class SearchEngine(
    val id: String = "duckduckgo",
    val name: String = "DuckDuckGo",
    @SerialName("search_url_template") val searchUrlTemplate: String = "https://duckduckgo.com/?q=%s",
    @SerialName("suggest_url_template") val suggestUrlTemplate: String? = null,
    val badge: String = "D",
    @SerialName("is_custom") val isCustom: Boolean = false
)

@Serializable
data class BrowserSettings(
    @SerialName("theme_mode") val themeMode: ThemeMode = ThemeMode.DARK,
    @SerialName("accent_preset") val accentPreset: AccentPreset = AccentPreset.VIOLET,
    @SerialName("auto_match_background_buttons") val autoMatchBackgroundButtons: Boolean = true,
    @SerialName("glass_intensity") val glassIntensity: Float = 0.84f,
    @SerialName("glass_refraction_strength") val glassRefractionStrength: Float = 0.72f,
    @SerialName("glass_blur_enabled") val glassBlurEnabled: Boolean = true,
    @SerialName("address_bar_position") val addressBarPosition: AddressBarPosition = AddressBarPosition.BOTTOM,
    @SerialName("compact_toolbar") val compactToolbar: Boolean = false,
    val background: BackgroundConfig = BackgroundConfig(),
    val widgets: StartPageWidgetsConfig = StartPageWidgetsConfig(),
    @SerialName("selected_search_engine_id") val selectedSearchEngineId: String = "duckduckgo",
    @SerialName("custom_search_engines") val customSearchEngines: List<SearchEngine> = emptyList(),
    @SerialName("search_suggestions_enabled") val searchSuggestionsEnabled: Boolean = true,
    @SerialName("ad_block_enabled") val adBlockEnabled: Boolean = true,
    @SerialName("tracker_block_enabled") val trackerBlockEnabled: Boolean = true,
    @SerialName("popup_block_enabled") val popupBlockEnabled: Boolean = true,
    @SerialName("https_first_enabled") val httpsFirstEnabled: Boolean = true,
    @SerialName("safe_browsing_enabled") val safeBrowsingEnabled: Boolean = true,
    @SerialName("do_not_track_enabled") val doNotTrackEnabled: Boolean = true,
    @SerialName("block_third_party_cookies") val blockThirdPartyCookies: Boolean = true,
    @SerialName("autofill_enabled") val autofillEnabled: Boolean = true,
    @SerialName("save_passwords_prompt") val savePasswordsPrompt: Boolean = true,
    @SerialName("clear_history_on_exit") val clearHistoryOnExit: Boolean = false,
    @SerialName("clear_cookies_on_exit") val clearCookiesOnExit: Boolean = false,
    @SerialName("ask_before_dangerous_downloads") val askBeforeDangerousDownloads: Boolean = true,
    @SerialName("show_bookmarks_on_start_page") val showBookmarksOnStartPage: Boolean = true,
    @SerialName("startup_behavior") val startupBehavior: StartupBehavior = StartupBehavior.START_PAGE,
    @SerialName("custom_homepage_url") val customHomepageUrl: String = "https://duckduckgo.com",
    @SerialName("tab_layout_style") val tabLayoutStyle: TabLayoutStyle = TabLayoutStyle.GRID,
    @SerialName("open_new_tabs_in_background") val openNewTabsInBackground: Boolean = false,
    @SerialName("auto_hibernate_inactive_tabs") val autoHibernateInactiveTabs: Boolean = true,
    @SerialName("max_live_webviews") val maxLiveWebviews: Int = 5,
    @SerialName("confirm_close_all_tabs") val confirmCloseAllTabs: Boolean = true,
    @SerialName("lite_mode_enabled") val liteModeEnabled: Boolean = false,
    @SerialName("preload_pages_enabled") val preloadPagesEnabled: Boolean = true,
    @SerialName("smooth_scrolling_enabled") val smoothScrollingEnabled: Boolean = true,
    @SerialName("default_zoom_percent") val defaultZoomPercent: Int = 100,
    @SerialName("force_enable_zoom") val forceEnableZoom: Boolean = false,
    @SerialName("reduced_motion") val reducedMotion: Boolean = false,
    @SerialName("high_contrast_glass") val highContrastGlass: Boolean = false
) {
    val allSearchEngines: List<SearchEngine>
        get() = BUILT_IN_ENGINES + customSearchEngines

    val activeSearchEngine: SearchEngine
        get() = allSearchEngines.firstOrNull { it.id == selectedSearchEngineId } ?: BUILT_IN_ENGINES.first()

    companion object {
        val BUILT_IN_ENGINES = listOf(
            SearchEngine("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=%s", "https://duckduckgo.com/ac/?q=%s&type=list", "D"),
            SearchEngine("google", "Google", "https://www.google.com/search?q=%s", "https://suggestqueries.google.com/complete/search?client=firefox&q=%s", "G"),
            SearchEngine("brave", "Brave Search", "https://search.brave.com/search?q=%s", "https://search.brave.com/api/suggest?q=%s", "B"),
            SearchEngine("startpage", "Startpage", "https://www.startpage.com/do/dsearch?query=%s", null, "SP"),
            SearchEngine("ecosia", "Ecosia", "https://www.ecosia.org/search?q=%s", null, "E"),
            SearchEngine("bing", "Bing", "https://www.bing.com/search?q=%s", null, "Bi")
        )
    }
}

@Serializable
data class BrowserTab(
    val id: String = "",
    val title: String = "New Tab",
    val url: String = "",
    @SerialName("is_private") val isPrivate: Boolean = false,
    @SerialName("is_start_page") val isStartPage: Boolean = true,
    @SerialName("can_go_back") val canGoBack: Boolean = false,
    @SerialName("can_go_forward") val canGoForward: Boolean = false,
    @SerialName("is_loading") val isLoading: Boolean = false,
    val progress: Int = 0,
    @SerialName("zoom_percent") val zoomPercent: Int = 100,
    @SerialName("is_desktop_mode") val isDesktopMode: Boolean = false,
    @SerialName("is_reader_mode_available") val isReaderModeAvailable: Boolean = false,
    @SerialName("is_reader_mode_active") val isReaderModeActive: Boolean = false,
    @SerialName("blocked_ads_count") val blockedAdsCount: Int = 0,
    @SerialName("blocked_popups_count") val blockedPopupsCount: Int = 0,
    @SerialName("last_blocked_popup_url") val lastBlockedPopupUrl: String? = null,
    @SerialName("safe_browsing_threat_url") val safeBrowsingThreatUrl: String? = null,
    @SerialName("is_translated") val isTranslated: Boolean = false,
    @SerialName("translated_language") val translatedLanguage: String? = null,
    @SerialName("last_accessed_at") val lastAccessedAt: Long = 0L,
    @SerialName("is_hibernated") val isHibernated: Boolean = false
)

@Serializable
data class ClosedTabRecord(
    val id: String,
    val title: String,
    val url: String,
    @SerialName("is_private") val isPrivate: Boolean,
    @SerialName("closed_at") val closedAt: Long
)

@Serializable
data class BookmarkItem(
    val id: Long,
    val title: String,
    val url: String,
    val folder: String = "General",
    @SerialName("created_at") val createdAt: Long = 0L
)

@Serializable
data class HistoryItem(
    val id: Long,
    val title: String,
    val url: String,
    @SerialName("visit_count") val visitCount: Int = 1,
    @SerialName("last_visited_at") val lastVisitedAt: Long = 0L
)

@Serializable
enum class DownloadStatus { PENDING, RUNNING, COMPLETED, FAILED, CANCELLED }

@Serializable
data class DownloadItem(
    val id: Long,
    @SerialName("file_name") val fileName: String,
    val url: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("total_bytes") val totalBytes: Long = 0L,
    @SerialName("downloaded_bytes") val downloadedBytes: Long = 0L,
    val status: DownloadStatus = DownloadStatus.PENDING,
    @SerialName("local_uri") val localUri: String? = null,
    @SerialName("system_download_id") val systemDownloadId: Long = -1L,
    @SerialName("created_at") val createdAt: Long = 0L
)

@Serializable
enum class PermissionPolicy { ASK, ALLOW, BLOCK }

@Serializable
data class SitePermission(
    val origin: String = "",
    @SerialName("ad_shield_enabled") val adShieldEnabled: Boolean = true,
    @SerialName("javascript_enabled") val javascriptEnabled: Boolean = true,
    @SerialName("cookies_enabled") val cookiesEnabled: Boolean = true,
    @SerialName("popups_allowed") val popupsAllowed: Boolean = false,
    @SerialName("camera_policy") val cameraPolicy: PermissionPolicy = PermissionPolicy.ASK,
    @SerialName("mic_policy") val micPolicy: PermissionPolicy = PermissionPolicy.ASK,
    @SerialName("location_policy") val locationPolicy: PermissionPolicy = PermissionPolicy.ASK,
    @SerialName("notifications_policy") val notificationsPolicy: PermissionPolicy = PermissionPolicy.ASK,
    @SerialName("updated_at") val updatedAt: Long = 0L
)

@Serializable
data class ShortcutItem(
    val id: Long,
    val title: String,
    val url: String,
    @SerialName("color_hex") val colorHex: Long = 0xFFD95BFF,
    @SerialName("sort_order") val sortOrder: Int = 0
)

@Serializable
data class SavedCredential(
    val id: String,
    val origin: String,
    val username: String,
    val password: String,
    @SerialName("updated_at") val updatedAt: Long = 0L
)

@Serializable
data class AutofillProfile(
    @SerialName("full_name") val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = ""
)

@Serializable
data class DevToolsConsoleEntry(
    val id: Long,
    val level: String,
    val message: String,
    val source: String,
    val line: Int,
    val timestamp: Long
)

@Serializable
data class DevToolsNetworkEntry(
    val id: Long,
    val url: String,
    val method: String,
    @SerialName("resource_type") val resourceType: String,
    val blocked: Boolean,
    val timestamp: Long
)

@Serializable
data class AdaptivePalette(
    @SerialName("primary_accent_argb") val primaryAccentArgb: Long = 0xFFD95BFF,
    @SerialName("secondary_accent_argb") val secondaryAccentArgb: Long = 0xFF6B8CFF,
    @SerialName("on_accent_ink_argb") val onAccentInkArgb: Long = 0xFFF7F9FC,
    @SerialName("panel_tint_argb") val panelTintArgb: Long = 0xB80E1216,
    @SerialName("rim_border_argb") val rimBorderArgb: Long = 0x55D95BFF
)

@Serializable
data class GlassRenderSpec(
    @SerialName("corner_radius_dp") val cornerRadiusDp: Float = 18f,
    @SerialName("blur_radius_dp") val blurRadiusDp: Float = 18f,
    @SerialName("refraction_strength") val refractionStrength: Float = 0.72f,
    @SerialName("chromatic_dispersion") val chromaticDispersion: Float = 0.25f,
    @SerialName("fill_argb") val fillArgb: Long = 0xB00E1216,
    @SerialName("top_rim_argb") val topRimArgb: Long = 0x55FFFFFF,
    @SerialName("bottom_rim_argb") val bottomRimArgb: Long = 0x1EFFFFFF,
    @SerialName("inner_sheen_argb") val innerSheenArgb: Long = 0x24FFFFFF,
    @SerialName("scrim_argb") val scrimArgb: Long = 0x00000000
)

@Serializable
data class ThemeGlassBundle(
    val dock: GlassRenderSpec = GlassRenderSpec(),
    val widget: GlassRenderSpec = GlassRenderSpec(),
    @SerialName("focus_platter") val focusPlatter: GlassRenderSpec = GlassRenderSpec(),
    val control: GlassRenderSpec = GlassRenderSpec(),
    val popover: GlassRenderSpec = GlassRenderSpec()
)

@Serializable
data class BrowserSnapshot(
    val settings: BrowserSettings = BrowserSettings(),
    val tabs: List<BrowserTab> = listOf(BrowserTab(id = "tab_init")),
    @SerialName("active_tab_id") val activeTabId: String = "tab_init",
    val bookmarks: List<BookmarkItem> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    @SerialName("frequently_visited") val frequentlyVisited: List<HistoryItem> = emptyList(),
    @SerialName("recently_visited") val recentlyVisited: List<HistoryItem> = emptyList(),
    val downloads: List<DownloadItem> = emptyList(),
    @SerialName("site_permissions") val sitePermissions: List<SitePermission> = emptyList(),
    val shortcuts: List<ShortcutItem> = emptyList(),
    @SerialName("closed_tabs") val closedTabs: List<ClosedTabRecord> = emptyList(),
    val credentials: List<SavedCredential> = emptyList(),
    @SerialName("autofill_profile") val autofillProfile: AutofillProfile = AutofillProfile(),
    @SerialName("total_ads_blocked") val totalAdsBlocked: Long = 0L,
    @SerialName("total_trackers_blocked") val totalTrackersBlocked: Long = 0L,
    @SerialName("console_logs") val consoleLogs: List<DevToolsConsoleEntry> = emptyList(),
    @SerialName("network_logs") val networkLogs: List<DevToolsNetworkEntry> = emptyList(),
    @SerialName("adaptive_palette") val adaptivePalette: AdaptivePalette = AdaptivePalette(),
    @SerialName("glass_bundle") val glassBundle: ThemeGlassBundle = ThemeGlassBundle(),
    @SerialName("tabs_to_destroy") val tabsToDestroy: List<String> = emptyList(),
    val toast: String? = null
) {
    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
}

data class ReaderBlock(val type: String, val text: String)

data class ReaderArticle(
    val title: String,
    val byline: String,
    val siteName: String,
    val readingTimeMinutes: Int,
    val blocks: List<ReaderBlock>
)

data class WeatherData(
    val city: String,
    val temperatureC: Double,
    val condition: String,
    val iconSymbol: String,
    val updatedAt: Long
)

data class DevToolsDomSummary(
    val title: String,
    val url: String,
    val nodeCount: Int,
    val scriptCount: Int,
    val styleCount: Int,
    val imageCount: Int,
    val linkCount: Int,
    val htmlPreview: String
)

object VeyraNative {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Volatile
    var isNativeLoaded: Boolean = false
        private set

    init {
        isNativeLoaded = runCatching {
            System.loadLibrary("veyra_core")
            true
        }.getOrDefault(false)
    }

    @JvmStatic external fun initCore(dataDir: String, systemIsDark: Boolean): String
    @JvmStatic external fun dispatchAction(actionJson: String): String
    @JvmStatic external fun getSnapshot(): String
    @JvmStatic external fun searchHistoryJson(query: String): String
    @JvmStatic external fun findCredentialsJson(origin: String): String
    @JvmStatic external fun exportBookmarksHtml(): String

    @JvmStatic external fun resolveInputToUrl(input: String, searchTemplate: String, httpsFirst: Boolean): String
    @JvmStatic external fun extractHost(url: String): String
    @JvmStatic external fun extractOrigin(url: String): String
    @JvmStatic external fun classifyRequest(requestUrl: String, pageHost: String, blockAds: Boolean, blockTrackers: Boolean): Int
    @JvmStatic external fun assessUrlThreat(url: String): String
    @JvmStatic external fun isDangerousFileName(fileName: String): Boolean
    @JvmStatic external fun extractAdaptivePalette(pixels: IntArray): IntArray

    fun decodeSnapshot(raw: String): BrowserSnapshot {
        if (raw.isBlank() || raw == "{}") return BrowserSnapshot()
        return runCatching { json.decodeFromString<BrowserSnapshot>(raw) }.getOrDefault(BrowserSnapshot())
    }

    fun dispatch(type: String, fields: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap()): BrowserSnapshot {
        if (!isNativeLoaded) return BrowserSnapshot()
        val obj = buildJsonObject {
            put("type", JsonPrimitive(type))
            fields.forEach { (k, v) -> put(k, v) }
        }
        return decodeSnapshot(dispatchAction(obj.toString()))
    }

    fun formatDisplayHost(url: String): String {
        val host = if (isNativeLoaded) extractHost(url) else ""
        val clean = host.removePrefix("www.")
        return clean.ifBlank { url }
    }

    fun sampleBackgroundPixels(context: Context, config: BackgroundConfig): IntArray {
        return when (config.type) {
            BackgroundType.GRADIENT -> config.gradientPreset.colors.map { it.toInt() }.toIntArray()
            BackgroundType.GALLERY -> {
                val resId = when (config.galleryWallpaper) {
                    GalleryWallpaper.CRYSTAL_VORTEX -> R.drawable.wallpaper_crystal_vortex
                    GalleryWallpaper.ABYSSAL_SILK -> R.drawable.wallpaper_abyssal_silk
                    GalleryWallpaper.NEON_HORIZON -> R.drawable.wallpaper_neon_horizon
                    GalleryWallpaper.FROSTED_QUARTZ -> R.drawable.wallpaper_frosted_quartz
                }
                val bmp = runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                    BitmapFactory.decodeResource(context.resources, resId, opts)
                }.getOrNull()
                val res = bitmapToSample(bmp)
                bmp?.recycle()
                res
            }
            BackgroundType.CUSTOM_IMAGE -> {
                val path = config.customImagePath
                val bmp = if (!path.isNullOrBlank() && File(path).exists()) {
                    runCatching {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                        BitmapFactory.decodeFile(path, opts)
                    }.getOrNull()
                } else null
                val res = bitmapToSample(bmp)
                bmp?.recycle()
                res
            }
            BackgroundType.VIDEO -> {
                val path = config.customVideoPath
                val bmp = if (!path.isNullOrBlank() && File(path).exists()) {
                    runCatching {
                        val retriever = MediaMetadataRetriever()
                        retriever.setDataSource(path)
                        val frame = retriever.getFrameAtTime(500_000L)
                        retriever.release()
                        frame
                    }.getOrNull()
                } else null
                val res = bitmapToSample(bmp)
                bmp?.recycle()
                res
            }
            BackgroundType.ANIMATED -> when (config.animatedPreset) {
                AnimatedBgPreset.LIQUID_AURORA -> intArrayOf(0xFFD95BFF.toInt(), 0xFF6B8CFF.toInt())
                AnimatedBgPreset.NEBULA_MESH -> intArrayOf(0xFF8B5CF6.toInt(), 0xFFEC4899.toInt())
                AnimatedBgPreset.PRISM_WAVES -> intArrayOf(0xFF22D3EE.toInt(), 0xFFA855F7.toInt())
                AnimatedBgPreset.OBSIDIAN_FLOW -> intArrayOf(0xFF6366F1.toInt(), 0xFF38BDF8.toInt())
                AnimatedBgPreset.CYBER_RIPPLE -> intArrayOf(0xFFFF4D9E.toInt(), 0xFF38E4FF.toInt())
            }
        }
    }

    private fun bitmapToSample(bitmap: Bitmap?): IntArray {
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) return IntArray(0)
        val scaled = runCatching { Bitmap.createScaledBitmap(bitmap, 24, 24, true) }.getOrNull()
            ?: return IntArray(0)
        val pixels = IntArray(24 * 24)
        scaled.getPixels(pixels, 0, 24, 0, 0, 24, 24)
        if (scaled !== bitmap) scaled.recycle()
        return pixels
    }
}
