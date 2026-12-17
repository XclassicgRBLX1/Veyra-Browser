package com.veyra.browser.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    DARK, LIGHT, SYSTEM
}

@Serializable
enum class AccentPreset(
    val displayName: String,
    val primaryHex: Long,
    val secondaryHex: Long
) {
    VIOLET("Veyra Violet", 0xFFD95BFF, 0xFF6B8CFF),
    CYAN("Prism Cyan", 0xFF38E4FF, 0xFF5B7FFF),
    ROSE("Rose Pulse", 0xFFFF4D9E, 0xFFA259FF),
    EMERALD("Emerald Flux", 0xFF2EE59D, 0xFF19B5FE),
    AMBER("Amber Solar", 0xFFFFA94D, 0xFFFF5E7E),
    ICE("Monochrome Ice", 0xFFE2E8F0, 0xFF94A3B8)
}

@Serializable
enum class AddressBarPosition {
    BOTTOM, TOP
}

@Serializable
enum class StartupBehavior {
    START_PAGE, RESTORE_TABS, CUSTOM_URL
}

@Serializable
enum class TabLayoutStyle {
    GRID, STACK
}

@Serializable
enum class BackgroundType {
    ANIMATED, GRADIENT, GALLERY, CUSTOM_IMAGE, VIDEO
}

@Serializable
enum class AnimatedBgPreset(val displayName: String, val subtitle: String) {
    LIQUID_AURORA("Liquid Aurora", "Fluid violet & cyan refraction"),
    NEBULA_MESH("Nebula Mesh", "Soft bioluminescent glass waves"),
    PRISM_WAVES("Prism Waves", "Harmonic chromatic light ribbons"),
    OBSIDIAN_FLOW("Obsidian Flow", "Deep obsidian mercury currents"),
    CYBER_RIPPLE("Cyber Ripple", "Radial luminous energy rings")
}

@Serializable
enum class GradientPreset(
    val displayName: String,
    val colors: List<Long>
) {
    VEYRA_PRISM("Veyra Prism", listOf(0xFF0B0718, 0xFF2A114B, 0xFF5A1D6E, 0xFF0D1E3A)),
    MIDNIGHT_VIOLET("Midnight Violet", listOf(0xFF05060C, 0xFF1A1038, 0xFF321A5E, 0xFF070912)),
    OCEAN_GLASS("Ocean Glass", listOf(0xFF04101B, 0xFF0C2D48, 0xFF145374, 0xFF061626)),
    AURORA_MINT("Aurora Mint", listOf(0xFF051412, 0xFF0C3B34, 0xFF135E53, 0xFF071B26)),
    SOLAR_EMBER("Solar Ember", listOf(0xFF16080E, 0xFF431229, 0xFF6B213A, 0xFF1C0C16)),
    MONOCHROME_SILK("Monochrome Silk", listOf(0xFF090A0F, 0xFF1C202B, 0xFF2B3140, 0xFF0B0D14))
}

@Serializable
enum class GalleryWallpaper(val displayName: String, val drawableName: String) {
    CRYSTAL_VORTEX("Crystal Vortex", "wallpaper_crystal_vortex"),
    ABYSSAL_SILK("Abyssal Silk", "wallpaper_abyssal_silk"),
    NEON_HORIZON("Neon Horizon", "wallpaper_neon_horizon"),
    FROSTED_QUARTZ("Frosted Quartz", "wallpaper_frosted_quartz")
}

@Serializable
data class BackgroundConfig(
    val type: BackgroundType = BackgroundType.ANIMATED,
    val animatedPreset: AnimatedBgPreset = AnimatedBgPreset.LIQUID_AURORA,
    val gradientPreset: GradientPreset = GradientPreset.VEYRA_PRISM,
    val galleryWallpaper: GalleryWallpaper = GalleryWallpaper.CRYSTAL_VORTEX,
    val customImagePath: String? = null,
    val customVideoPath: String? = null,
    val blurDp: Float = 0f,
    val opacity: Float = 1f,
    val dimming: Float = 0.22f
)

@Serializable
data class StartPageWidgetsConfig(
    val showClock: Boolean = true,
    val use24HourClock: Boolean = false,
    val showWeather: Boolean = true,
    val weatherCity: String = "San Francisco",
    val showShortcuts: Boolean = true,
    val showFrequentlyVisited: Boolean = true,
    val showBookmarks: Boolean = true,
    val showRecentlyVisited: Boolean = true,
    val showPrivacyStats: Boolean = true
)

@Serializable
data class SearchEngine(
    val id: String,
    val name: String,
    val searchUrlTemplate: String,
    val suggestUrlTemplate: String? = null,
    val badge: String = "S",
    val isCustom: Boolean = false
) {
    fun buildSearchUrl(query: String): String {
        val encoded = java.net.URLEncoder.encode(query, "UTF-8")
        return if (searchUrlTemplate.contains("%s")) {
            searchUrlTemplate.replace("%s", encoded)
        } else {
            "$searchUrlTemplate$encoded"
        }
    }

    companion object {
        val BUILT_IN = listOf(
            SearchEngine(
                id = "duckduckgo",
                name = "DuckDuckGo",
                searchUrlTemplate = "https://duckduckgo.com/?q=%s",
                suggestUrlTemplate = "https://duckduckgo.com/ac/?q=%s&type=list",
                badge = "D"
            ),
            SearchEngine(
                id = "google",
                name = "Google",
                searchUrlTemplate = "https://www.google.com/search?q=%s",
                suggestUrlTemplate = "https://suggestqueries.google.com/complete/search?client=firefox&q=%s",
                badge = "G"
            ),
            SearchEngine(
                id = "brave",
                name = "Brave Search",
                searchUrlTemplate = "https://search.brave.com/search?q=%s",
                suggestUrlTemplate = "https://search.brave.com/api/suggest?q=%s",
                badge = "B"
            ),
            SearchEngine(
                id = "startpage",
                name = "Startpage",
                searchUrlTemplate = "https://www.startpage.com/do/dsearch?query=%s",
                badge = "SP"
            ),
            SearchEngine(
                id = "ecosia",
                name = "Ecosia",
                searchUrlTemplate = "https://www.ecosia.org/search?q=%s",
                badge = "E"
            ),
            SearchEngine(
                id = "bing",
                name = "Bing",
                searchUrlTemplate = "https://www.bing.com/search?q=%s",
                badge = "Bi"
            )
        )
    }
}

@Serializable
data class BrowserSettings(
    // Appearance
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPreset: AccentPreset = AccentPreset.VIOLET,
    val autoMatchBackgroundButtons: Boolean = true,
    val glassIntensity: Float = 0.82f,
    val glassBlurEnabled: Boolean = true,
    val addressBarPosition: AddressBarPosition = AddressBarPosition.BOTTOM,
    val compactToolbar: Boolean = false,

    // Background & Widgets
    val background: BackgroundConfig = BackgroundConfig(),
    val widgets: StartPageWidgetsConfig = StartPageWidgetsConfig(),

    // Search
    val selectedSearchEngineId: String = "duckduckgo",
    val customSearchEngines: List<SearchEngine> = emptyList(),
    val searchSuggestionsEnabled: Boolean = true,

    // Privacy & Security
    val adBlockEnabled: Boolean = true,
    val trackerBlockEnabled: Boolean = true,
    val popupBlockEnabled: Boolean = true,
    val httpsFirstEnabled: Boolean = true,
    val safeBrowsingEnabled: Boolean = true,
    val doNotTrackEnabled: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val autofillEnabled: Boolean = true,
    val savePasswordsPrompt: Boolean = true,
    val clearHistoryOnExit: Boolean = false,
    val clearCookiesOnExit: Boolean = false,

    // Downloads
    val askBeforeDangerousDownloads: Boolean = true,
    val autoOpenSafeDownloads: Boolean = false,

    // Bookmarks
    val showBookmarksOnStartPage: Boolean = true,

    // Startup
    val startupBehavior: StartupBehavior = StartupBehavior.START_PAGE,
    val customHomepageUrl: String = "https://duckduckgo.com",

    // Tabs
    val tabLayoutStyle: TabLayoutStyle = TabLayoutStyle.GRID,
    val openNewTabsInBackground: Boolean = false,
    val autoHibernateInactiveTabs: Boolean = true,
    val confirmCloseAllTabs: Boolean = true,

    // Performance
    val liteModeEnabled: Boolean = false,
    val preloadPagesEnabled: Boolean = true,
    val smoothScrollingEnabled: Boolean = true,

    // Accessibility
    val defaultZoomPercent: Int = 100,
    val forceEnableZoom: Boolean = false,
    val reducedMotion: Boolean = false,
    val highContrastGlass: Boolean = false
) {
    val allSearchEngines: List<SearchEngine>
        get() = SearchEngine.BUILT_IN + customSearchEngines

    val activeSearchEngine: SearchEngine
        get() = allSearchEngines.firstOrNull { it.id == selectedSearchEngineId }
            ?: SearchEngine.BUILT_IN.first()
}

data class BrowserTab(
    val id: String,
    val title: String = "New Tab",
    val url: String = "",
    val isPrivate: Boolean = false,
    val isStartPage: Boolean = true,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val zoomPercent: Int = 100,
    val isDesktopMode: Boolean = false,
    val isReaderModeAvailable: Boolean = false,
    val isReaderModeActive: Boolean = false,
    val blockedAdsCount: Int = 0,
    val blockedPopupsCount: Int = 0,
    val lastBlockedPopupUrl: String? = null,
    val safeBrowsingThreatUrl: String? = null,
    val isTranslated: Boolean = false,
    val translatedLanguage: String? = null,
    val lastAccessedAt: Long = System.currentTimeMillis(),
    val isHibernated: Boolean = false
)

@Serializable
data class ClosedTabRecord(
    val id: String,
    val title: String,
    val url: String,
    val isPrivate: Boolean,
    val closedAt: Long
)

@Serializable
enum class PermissionPolicy {
    ASK, ALLOW, BLOCK
}

enum class DownloadStatus {
    PENDING, RUNNING, COMPLETED, FAILED, CANCELLED
}

@Serializable
data class SavedCredential(
    val id: String,
    val origin: String,
    val username: String,
    val password: String,
    val updatedAt: Long
)

@Serializable
data class AutofillProfile(
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = ""
)

data class WeatherData(
    val city: String,
    val temperatureC: Double,
    val condition: String,
    val iconSymbol: String,
    val updatedAt: Long
)

data class ReaderBlock(
    val type: String, // h1, h2, p, blockquote, code, li
    val text: String
)

data class ReaderArticle(
    val title: String,
    val byline: String,
    val siteName: String,
    val readingTimeMinutes: Int,
    val blocks: List<ReaderBlock>
)

data class DevToolsConsoleEntry(
    val id: Long,
    val level: String,
    val message: String,
    val source: String,
    val line: Int,
    val timestamp: Long
)

data class DevToolsNetworkEntry(
    val id: Long,
    val url: String,
    val method: String,
    val resourceType: String,
    val blocked: Boolean,
    val timestamp: Long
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
