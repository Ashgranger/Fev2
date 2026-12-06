package com.ashgranger.fevro.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ashgranger.fevro.localization.AppLanguage
import com.ashgranger.fevro.ui.theme.AccentPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.browserDataStore: DataStore<Preferences> by preferencesDataStore(name = "swiftweb_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED Black")
}

enum class OmniboxPosition(val label: String) {
    BOTTOM("Bottom (One-Handed)"),
    TOP("Top (Classic)")
}

enum class TabLayoutMode(val label: String) {
    GRID("Visual Grid"),
    LIST("Compact List")
}

enum class ImageLoadingPolicy(val label: String, val subtitle: String) {
    ALWAYS("Always Load", "Full fidelity images immediately"),
    LAZY_OPTIMIZED("Lazy & Optimized", "Defer offscreen images for faster loads"),
    BLOCK_IMAGES("Data Saver (Block)", "Skip images for maximum speed")
}

enum class FilterUpdateCadence(val label: String, val intervalMillis: Long) {
    DAILY("Daily", 24L * 60L * 60L * 1000L),
    WEEKLY("Weekly", 7L * 24L * 60L * 60L * 1000L),
    MANUAL("Manual Only", Long.MAX_VALUE)
}

enum class ReaderPaperTheme(val label: String) {
    LIGHT("Crisp Light"),
    SEPIA("Warm Sepia"),
    DARK("Slate Dark"),
    AMOLED("AMOLED")
}

enum class ReaderFontChoice(val label: String) {
    SANS("Sans"),
    SERIF("Serif"),
    MONO("Mono")
}

enum class ReaderLineSpacing(val label: String, val multiplier: Float) {
    COMPACT("Compact", 1.42f),
    BALANCED("Balanced", 1.65f),
    RELAXED("Relaxed", 1.92f)
}

enum class WebCacheMode(val label: String, val subtitle: String) {
    DEFAULT("Balanced (Default)", "Follow site cache headers for best speed & freshness"),
    PREFER_CACHE("Prefer Cached", "Reuse cached assets aggressively to save mobile data"),
    NO_CACHE("Always Fresh (No Cache)", "Fetch directly from network on every load")
}

enum class MixedContentPolicy(val label: String, val subtitle: String) {
    NEVER_ALLOW("Strict Block (Recommended)", "Block all insecure HTTP subresources on HTTPS pages"),
    COMPATIBILITY("Compatibility Mode", "Allow passive HTTP images while blocking insecure scripts"),
    ALWAYS_ALLOW("Allow Mixed Content", "Permissive mode for legacy intranet or older sites")
}

enum class SecureDnsProvider(val label: String, val subtitle: String, val dohEndpoint: String?) {
    SYSTEM("System Default", "Use device & Android Private DNS", null),
    CLOUDFLARE("Cloudflare", "1.1.1.1 • Fast privacy DNS", "https://cloudflare-dns.com/dns-query"),
    GOOGLE("Google Public DNS", "8.8.8.8 • Reliable global DNS", "https://dns.google/resolve"),
    QUAD9("Quad9 Security", "9.9.9.9 • Malware-blocking DNS", "https://dns.quad9.net/dns-query"),
    ADGUARD("AdGuard DNS", "Ad & tracker filtering DNS", "https://dns.adguard-dns.com/resolve"),
    CUSTOM("Custom DoH", "Custom HTTPS DNS resolver", null)
}

enum class ToolbarShortcutAction(val label: String) {
    NONE("None"),
    NEW_TAB("New Tab"),
    READER_MODE("Reader Mode"),
    SHARE("Share"),
    TRANSLATE("Translate"),
    BURN_SESSION("Burn Session"),
    HOME("Home"),
    BOOKMARK("Bookmark"),
    DOWNLOADS("Downloads"),
    FIND_IN_PAGE("Find in Page"),
    INCOGNITO("Incognito")
}

enum class PrivacyLevel(
    val label: String,
    val tagline: String,
    val summary: String
) {
    STANDARD(
        label = "Standard",
        tagline = "Balanced",
        summary = "Blocks ads & trackers, strips UTM tags, HTTPS-First, System DNS"
    ),
    STRICT(
        label = "Strict",
        tagline = "Recommended",
        summary = "Cloudflare 1.1.1.1 DNS, blocks ads/trackers/social, 3P cookies blocked, anti-fingerprinting"
    ),
    PARANOID(
        label = "Paranoid",
        tagline = "Maximum",
        summary = "Quad9 Security DNS, blocks all trackers/social/banners, strict mixed content, WebRTC & fingerprint lock, clears cache on exit"
    )
}

enum class DownloadDuplicatePolicy(val label: String, val subtitle: String) {
    AUTO_RENAME("Auto-Rename (Recommended)", "Keep both files using smart numbering like report (1).pdf"),
    REPLACE("Replace Existing", "Overwrite an existing file with the same name"),
    SKIP_EXISTING("Skip Duplicate", "Reuse the already-downloaded file when the same URL was saved")
}

enum class DarkWebpageMode(val label: String, val subtitle: String) {
    OFF("Off", "Show websites in their original theme"),
    AUTO("Follow App Theme", "Darken bright websites when app is dark"),
    ALWAYS("Always Dark", "Always apply dark styling to webpages")
}

enum class StartPageWallpaper(val label: String) {
    NONE("None"),
    AURORA("Aurora"),
    MIDNIGHT("Midnight"),
    SUNSET("Sunset"),
    EMERALD("Forest"),
    OCEAN("Ocean"),
    CUSTOM("Custom")
}

enum class StartupBehavior(val label: String, val subtitle: String) {
    CONTINUE_LAST("Continue where you left off", "Restore your previous tabs on launch"),
    START_PAGE("Open Start Page", "Begin each launch on a fresh Start Page"),
    CUSTOM_HOME("Open Custom Homepage", "Load your configured homepage URL")
}

@Immutable
data class BrowserPreferencesState(
    // Appearance & Customization
    val appLanguageTag: String = AppLanguage.SYSTEM.tag,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val accentPreset: AccentPreset = AccentPreset.OBSIDIAN,
    val startPageWallpaper: StartPageWallpaper = StartPageWallpaper.SUNSET,
    val customWallpaperUri: String = "",
    val wallpaperDimAmount: Int = 28,
    val darkWebpageMode: DarkWebpageMode = DarkWebpageMode.AUTO,
    val startPageShowHero: Boolean = true,
    val startPageShowStats: Boolean = true,
    val startPageShowMostVisited: Boolean = true,
    val startPageShowNews: Boolean = true,
    val defaultBrowserPromptDismissed: Boolean = false,
    val dismissedMostVisitedHosts: Set<String> = emptySet(),
    val speedDialColumns: Int = 4,
    val customHomepageUrl: String = "",
    // Layout & Navigation Customization
    val omniboxPosition: OmniboxPosition = OmniboxPosition.BOTTOM,
    val autoHideToolbarOnScroll: Boolean = true,
    val swipeTabsEnabled: Boolean = true,
    val swipeUpUrlBarForTabs: Boolean = true,
    val swipeNavigateEnabled: Boolean = true,
    val pullToRefreshEnabled: Boolean = true,
    val tabLayoutMode: TabLayoutMode = TabLayoutMode.GRID,
    val toolbarQuickAction1: ToolbarShortcutAction = ToolbarShortcutAction.NEW_TAB,
    val toolbarQuickAction2: ToolbarShortcutAction = ToolbarShortcutAction.NONE,
    // Speed & Rendering Engine
    val turboModeEnabled: Boolean = true,
    val imageLoadingPolicy: ImageLoadingPolicy = ImageLoadingPolicy.LAZY_OPTIMIZED,
    val cssPerfOptimizationEnabled: Boolean = true,
    val webCacheMode: WebCacheMode = WebCacheMode.DEFAULT,
    val javaScriptEnabled: Boolean = true,
    val defaultTextZoomPercent: Int = 100,
    val forceDarkWebPages: Boolean = false,
    val defaultDesktopMode: Boolean = false,
    // SwiftShield & Filter Lists
    val shieldEnabledGlobally: Boolean = true,
    val cosmeticBlockingEnabled: Boolean = true,
    val stripTrackingParamsEnabled: Boolean = true,
    val blockPopupsAndRedirects: Boolean = true,
    val blockAds: Boolean = true,
    val blockTrackers: Boolean = true,
    val blockSocial: Boolean = false,
    val blockAnnoyances: Boolean = true,
    val filterUpdateCadence: FilterUpdateCadence = FilterUpdateCadence.DAILY,
    val filterUpdateWifiOnly: Boolean = false,
    // Privacy, Headers & Search
    val privacyLevel: PrivacyLevel = PrivacyLevel.STANDARD,
    val safeBrowsingWarningsEnabled: Boolean = true,
    val httpsOnlyMode: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val sendDoNotTrack: Boolean = true,
    val sendGlobalPrivacyControl: Boolean = true,
    val clearHistoryOnExit: Boolean = false,
    val clearCacheOnExit: Boolean = false,
    val clearCookiesOnExit: Boolean = false,
    val defaultSearchEngineId: String = "google",
    val searchSuggestionsEnabled: Boolean = true,
    // Local Encrypted Password Manager
    val passwordManagerEnabled: Boolean = true,
    val autoPromptSavePasswords: Boolean = true,
    // Downloads Preferences
    val downloadWifiOnly: Boolean = false,
    val maxConcurrentDownloads: Int = 3,
    val autoRetryDownloads: Boolean = true,
    val askBeforeDownloading: Boolean = false,
    val downloadDuplicatePolicy: DownloadDuplicatePolicy = DownloadDuplicatePolicy.AUTO_RENAME,
    // Advanced WebView & Developer Controls
    val domStorageEnabled: Boolean = true,
    val allowGeolocationGlobally: Boolean = true,
    val requireUserGestureForMedia: Boolean = false,
    val mixedContentPolicy: MixedContentPolicy = MixedContentPolicy.NEVER_ALLOW,
    val openLinksInExternalApps: Boolean = false,
    val supportPinchZoom: Boolean = true,
    val forceEnableZoom: Boolean = false,
    val webViewDebuggingEnabled: Boolean = false,
    // Secure DNS & Network
    val secureDnsProvider: SecureDnsProvider = SecureDnsProvider.SYSTEM,
    val customDnsUrl: String = "",
    // Basic & Advanced Browsing Controls
    val startupBehavior: StartupBehavior = StartupBehavior.CONTINUE_LAST,
    val openLinksInBackground: Boolean = false,
    val confirmCloseAllTabs: Boolean = true,
    val enableWebRtcProtection: Boolean = true,
    val enableAntiFingerprinting: Boolean = true,
    val saveFormAutofill: Boolean = true,
    val hardwareAcceleration: Boolean = true,
    // Reader Defaults
    val readerFontSizeSp: Int = 18,
    val readerPaperTheme: ReaderPaperTheme = ReaderPaperTheme.LIGHT,
    val readerFontChoice: ReaderFontChoice = ReaderFontChoice.SERIF,
    val readerLineSpacing: ReaderLineSpacing = ReaderLineSpacing.BALANCED,
    // Lifetime Telemetry
    val totalTrackersBlocked: Long = 0L
)

class BrowserPreferencesStore(private val context: Context) {

    private object Keys {
        val APP_LANGUAGE_TAG = stringPreferencesKey("app_language_tag")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val START_WALLPAPER = stringPreferencesKey("start_wallpaper")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val WALLPAPER_DIM = intPreferencesKey("wallpaper_dim")
        val DARK_WEBPAGE_MODE = stringPreferencesKey("dark_webpage_mode")
        val START_SHOW_HERO = booleanPreferencesKey("start_show_hero")
        val START_SHOW_STATS = booleanPreferencesKey("start_show_stats")
        val START_SHOW_MOST_VISITED = booleanPreferencesKey("start_show_most_visited")
        val START_SHOW_NEWS = booleanPreferencesKey("start_show_news")
        val DEFAULT_BROWSER_PROMPT_DISMISSED = booleanPreferencesKey("default_browser_prompt_dismissed")
        val DISMISSED_MOST_VISITED_HOSTS = stringSetPreferencesKey("dismissed_most_visited_hosts")
        val SPEED_DIAL_COLUMNS = intPreferencesKey("speed_dial_columns")
        val CUSTOM_HOMEPAGE = stringPreferencesKey("custom_homepage")

        val OMNIBOX_POSITION = stringPreferencesKey("omnibox_position")
        val AUTO_HIDE_TOOLBAR = booleanPreferencesKey("auto_hide_toolbar")
        val SWIPE_TABS = booleanPreferencesKey("swipe_tabs")
        val SWIPE_UP_URL_TABS = booleanPreferencesKey("swipe_up_url_tabs")
        val SWIPE_NAVIGATE = booleanPreferencesKey("swipe_navigate")
        val PULL_TO_REFRESH = booleanPreferencesKey("pull_to_refresh")
        val TAB_LAYOUT_MODE = stringPreferencesKey("tab_layout_mode")
        val TOOLBAR_QUICK_ACTION_1 = stringPreferencesKey("toolbar_quick_action_1")
        val TOOLBAR_QUICK_ACTION_2 = stringPreferencesKey("toolbar_quick_action_2")

        val TURBO_MODE = booleanPreferencesKey("turbo_mode")
        val IMAGE_POLICY = stringPreferencesKey("image_policy")
        val CSS_PERF_OPT = booleanPreferencesKey("css_perf_opt")
        val WEB_CACHE_MODE = stringPreferencesKey("web_cache_mode")
        val JS_ENABLED = booleanPreferencesKey("js_enabled")
        val TEXT_ZOOM = intPreferencesKey("text_zoom")
        val FORCE_DARK = booleanPreferencesKey("force_dark")
        val DEFAULT_DESKTOP = booleanPreferencesKey("default_desktop")

        val SHIELD_GLOBAL = booleanPreferencesKey("shield_global")
        val COSMETIC_BLOCK = booleanPreferencesKey("cosmetic_block")
        val STRIP_TRACKING_PARAMS = booleanPreferencesKey("strip_tracking_params")
        val BLOCK_POPUPS_REDIRECTS = booleanPreferencesKey("block_popups_redirects")
        val BLOCK_ADS = booleanPreferencesKey("block_ads")
        val BLOCK_TRACKERS = booleanPreferencesKey("block_trackers")
        val BLOCK_SOCIAL = booleanPreferencesKey("block_social")
        val BLOCK_ANNOYANCES = booleanPreferencesKey("block_annoyances")
        val FILTER_CADENCE = stringPreferencesKey("filter_cadence")
        val FILTER_WIFI_ONLY = booleanPreferencesKey("filter_wifi_only")

        val PRIVACY_LEVEL = stringPreferencesKey("privacy_level")
        val SAFE_BROWSING_WARNINGS = booleanPreferencesKey("safe_browsing_warnings")
        val HTTPS_ONLY = booleanPreferencesKey("https_only")
        val BLOCK_3P_COOKIES = booleanPreferencesKey("block_3p_cookies")
        val SEND_DNT = booleanPreferencesKey("send_dnt")
        val SEND_GPC = booleanPreferencesKey("send_gpc")
        val CLEAR_HISTORY_EXIT = booleanPreferencesKey("clear_history_exit")
        val CLEAR_CACHE_EXIT = booleanPreferencesKey("clear_cache_exit")
        val CLEAR_COOKIES_EXIT = booleanPreferencesKey("clear_cookies_exit")
        val DEFAULT_SEARCH_ENGINE = stringPreferencesKey("default_search_engine")
        val SEARCH_SUGGESTIONS_ENABLED = booleanPreferencesKey("search_suggestions_enabled")
        val PASSWORD_MANAGER_ENABLED = booleanPreferencesKey("password_manager_enabled")
        val AUTO_PROMPT_SAVE_PASSWORDS = booleanPreferencesKey("auto_prompt_save_passwords")

        val DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
        val MAX_CONCURRENT_DOWNLOADS = intPreferencesKey("max_concurrent_downloads")
        val AUTO_RETRY_DOWNLOADS = booleanPreferencesKey("auto_retry_downloads")
        val ASK_BEFORE_DOWNLOADING = booleanPreferencesKey("ask_before_downloading")
        val DOWNLOAD_DUPLICATE_POLICY = stringPreferencesKey("download_duplicate_policy")

        val DOM_STORAGE_ENABLED = booleanPreferencesKey("dom_storage_enabled")
        val ALLOW_GEOLOCATION_GLOBALLY = booleanPreferencesKey("allow_geolocation_globally")
        val REQUIRE_USER_GESTURE_MEDIA = booleanPreferencesKey("require_user_gesture_media")
        val MIXED_CONTENT_POLICY = stringPreferencesKey("mixed_content_policy")
        val OPEN_LINKS_EXTERNAL_APPS = booleanPreferencesKey("open_links_external_apps")
        val SUPPORT_PINCH_ZOOM = booleanPreferencesKey("support_pinch_zoom")
        val FORCE_ENABLE_ZOOM = booleanPreferencesKey("force_enable_zoom")
        val WEBVIEW_DEBUGGING_ENABLED = booleanPreferencesKey("webview_debugging_enabled")

        val SECURE_DNS_PROVIDER = stringPreferencesKey("secure_dns_provider")
        val CUSTOM_DNS_URL = stringPreferencesKey("custom_dns_url")
        val STARTUP_BEHAVIOR = stringPreferencesKey("startup_behavior")
        val OPEN_LINKS_BACKGROUND = booleanPreferencesKey("open_links_background")
        val CONFIRM_CLOSE_ALL_TABS = booleanPreferencesKey("confirm_close_all_tabs")
        val WEBRTC_PROTECTION = booleanPreferencesKey("webrtc_protection")
        val ANTI_FINGERPRINTING = booleanPreferencesKey("anti_fingerprinting")
        val SAVE_FORM_AUTOFILL = booleanPreferencesKey("save_form_autofill")
        val HARDWARE_ACCEL = booleanPreferencesKey("hardware_accel")

        val READER_FONT_SIZE = intPreferencesKey("reader_font_size")
        val READER_PAPER = stringPreferencesKey("reader_paper")
        val READER_FONT_CHOICE = stringPreferencesKey("reader_font_choice")
        val READER_LINE_SPACING = stringPreferencesKey("reader_line_spacing")
        val TOTAL_BLOCKED = longPreferencesKey("total_blocked")
    }

    private fun readState(p: Preferences): BrowserPreferencesState = BrowserPreferencesState(
        appLanguageTag = AppLanguage.fromTag(p[Keys.APP_LANGUAGE_TAG]).tag,
        themeMode = p[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        useDynamicColor = p[Keys.USE_DYNAMIC_COLOR] ?: false,
        accentPreset = p[Keys.ACCENT_PRESET]?.let { runCatching { AccentPreset.valueOf(it) }.getOrNull() } ?: AccentPreset.OBSIDIAN,
        startPageWallpaper = p[Keys.START_WALLPAPER]?.let { runCatching { StartPageWallpaper.valueOf(it) }.getOrNull() } ?: StartPageWallpaper.SUNSET,
        customWallpaperUri = p[Keys.CUSTOM_WALLPAPER_URI] ?: "",
        wallpaperDimAmount = (p[Keys.WALLPAPER_DIM] ?: 28).coerceIn(0, 80),
        darkWebpageMode = p[Keys.DARK_WEBPAGE_MODE]?.let { runCatching { DarkWebpageMode.valueOf(it) }.getOrNull() }
            ?: if (p[Keys.FORCE_DARK] == true) DarkWebpageMode.ALWAYS else DarkWebpageMode.AUTO,
        startPageShowHero = p[Keys.START_SHOW_HERO] ?: true,
        startPageShowStats = p[Keys.START_SHOW_STATS] ?: true,
        startPageShowMostVisited = p[Keys.START_SHOW_MOST_VISITED] ?: true,
        startPageShowNews = p[Keys.START_SHOW_NEWS] ?: true,
        defaultBrowserPromptDismissed = p[Keys.DEFAULT_BROWSER_PROMPT_DISMISSED] ?: false,
        dismissedMostVisitedHosts = p[Keys.DISMISSED_MOST_VISITED_HOSTS] ?: emptySet(),
        speedDialColumns = (p[Keys.SPEED_DIAL_COLUMNS] ?: 4).coerceIn(3, 5),
        customHomepageUrl = p[Keys.CUSTOM_HOMEPAGE] ?: "",
        omniboxPosition = p[Keys.OMNIBOX_POSITION]?.let { runCatching { OmniboxPosition.valueOf(it) }.getOrNull() } ?: OmniboxPosition.BOTTOM,
        autoHideToolbarOnScroll = p[Keys.AUTO_HIDE_TOOLBAR] ?: true,
        swipeTabsEnabled = p[Keys.SWIPE_TABS] ?: true,
        swipeUpUrlBarForTabs = p[Keys.SWIPE_UP_URL_TABS] ?: true,
        swipeNavigateEnabled = p[Keys.SWIPE_NAVIGATE] ?: true,
        pullToRefreshEnabled = p[Keys.PULL_TO_REFRESH] ?: true,
        tabLayoutMode = p[Keys.TAB_LAYOUT_MODE]?.let { runCatching { TabLayoutMode.valueOf(it) }.getOrNull() } ?: TabLayoutMode.GRID,
        toolbarQuickAction1 = p[Keys.TOOLBAR_QUICK_ACTION_1]?.let { runCatching { ToolbarShortcutAction.valueOf(it) }.getOrNull() } ?: ToolbarShortcutAction.NEW_TAB,
        toolbarQuickAction2 = p[Keys.TOOLBAR_QUICK_ACTION_2]?.let { runCatching { ToolbarShortcutAction.valueOf(it) }.getOrNull() } ?: ToolbarShortcutAction.NONE,
        turboModeEnabled = p[Keys.TURBO_MODE] ?: true,
        imageLoadingPolicy = p[Keys.IMAGE_POLICY]?.let { runCatching { ImageLoadingPolicy.valueOf(it) }.getOrNull() } ?: ImageLoadingPolicy.LAZY_OPTIMIZED,
        cssPerfOptimizationEnabled = p[Keys.CSS_PERF_OPT] ?: true,
        webCacheMode = p[Keys.WEB_CACHE_MODE]?.let { runCatching { WebCacheMode.valueOf(it) }.getOrNull() } ?: WebCacheMode.DEFAULT,
        javaScriptEnabled = p[Keys.JS_ENABLED] ?: true,
        defaultTextZoomPercent = (p[Keys.TEXT_ZOOM] ?: 100).coerceIn(50, 200),
        forceDarkWebPages = p[Keys.FORCE_DARK] ?: false,
        defaultDesktopMode = p[Keys.DEFAULT_DESKTOP] ?: false,
        shieldEnabledGlobally = p[Keys.SHIELD_GLOBAL] ?: true,
        cosmeticBlockingEnabled = p[Keys.COSMETIC_BLOCK] ?: true,
        stripTrackingParamsEnabled = p[Keys.STRIP_TRACKING_PARAMS] ?: true,
        blockPopupsAndRedirects = p[Keys.BLOCK_POPUPS_REDIRECTS] ?: true,
        blockAds = p[Keys.BLOCK_ADS] ?: true,
        blockTrackers = p[Keys.BLOCK_TRACKERS] ?: true,
        blockSocial = p[Keys.BLOCK_SOCIAL] ?: false,
        blockAnnoyances = p[Keys.BLOCK_ANNOYANCES] ?: true,
        filterUpdateCadence = p[Keys.FILTER_CADENCE]?.let { runCatching { FilterUpdateCadence.valueOf(it) }.getOrNull() } ?: FilterUpdateCadence.DAILY,
        filterUpdateWifiOnly = p[Keys.FILTER_WIFI_ONLY] ?: false,
        privacyLevel = p[Keys.PRIVACY_LEVEL]?.let { runCatching { PrivacyLevel.valueOf(it) }.getOrNull() } ?: PrivacyLevel.STANDARD,
        safeBrowsingWarningsEnabled = p[Keys.SAFE_BROWSING_WARNINGS] ?: true,
        httpsOnlyMode = p[Keys.HTTPS_ONLY] ?: true,
        blockThirdPartyCookies = p[Keys.BLOCK_3P_COOKIES] ?: true,
        sendDoNotTrack = p[Keys.SEND_DNT] ?: true,
        sendGlobalPrivacyControl = p[Keys.SEND_GPC] ?: true,
        clearHistoryOnExit = p[Keys.CLEAR_HISTORY_EXIT] ?: false,
        clearCacheOnExit = p[Keys.CLEAR_CACHE_EXIT] ?: false,
        clearCookiesOnExit = p[Keys.CLEAR_COOKIES_EXIT] ?: false,
        defaultSearchEngineId = p[Keys.DEFAULT_SEARCH_ENGINE] ?: "google",
        searchSuggestionsEnabled = p[Keys.SEARCH_SUGGESTIONS_ENABLED] ?: true,
        passwordManagerEnabled = p[Keys.PASSWORD_MANAGER_ENABLED] ?: true,
        autoPromptSavePasswords = p[Keys.AUTO_PROMPT_SAVE_PASSWORDS] ?: true,
        downloadWifiOnly = p[Keys.DOWNLOAD_WIFI_ONLY] ?: false,
        maxConcurrentDownloads = (p[Keys.MAX_CONCURRENT_DOWNLOADS] ?: 3).coerceIn(1, 5),
        autoRetryDownloads = p[Keys.AUTO_RETRY_DOWNLOADS] ?: true,
        askBeforeDownloading = p[Keys.ASK_BEFORE_DOWNLOADING] ?: false,
        downloadDuplicatePolicy = p[Keys.DOWNLOAD_DUPLICATE_POLICY]?.let {
            runCatching { DownloadDuplicatePolicy.valueOf(it) }.getOrNull()
        } ?: DownloadDuplicatePolicy.AUTO_RENAME,
        domStorageEnabled = p[Keys.DOM_STORAGE_ENABLED] ?: true,
        allowGeolocationGlobally = p[Keys.ALLOW_GEOLOCATION_GLOBALLY] ?: true,
        requireUserGestureForMedia = p[Keys.REQUIRE_USER_GESTURE_MEDIA] ?: false,
        mixedContentPolicy = p[Keys.MIXED_CONTENT_POLICY]?.let { runCatching { MixedContentPolicy.valueOf(it) }.getOrNull() } ?: MixedContentPolicy.NEVER_ALLOW,
        openLinksInExternalApps = p[Keys.OPEN_LINKS_EXTERNAL_APPS] ?: false,
        supportPinchZoom = p[Keys.SUPPORT_PINCH_ZOOM] ?: true,
        forceEnableZoom = p[Keys.FORCE_ENABLE_ZOOM] ?: false,
        webViewDebuggingEnabled = p[Keys.WEBVIEW_DEBUGGING_ENABLED] ?: false,
        secureDnsProvider = p[Keys.SECURE_DNS_PROVIDER]?.let { runCatching { SecureDnsProvider.valueOf(it) }.getOrNull() } ?: SecureDnsProvider.SYSTEM,
        customDnsUrl = p[Keys.CUSTOM_DNS_URL] ?: "",
        startupBehavior = p[Keys.STARTUP_BEHAVIOR]?.let { runCatching { StartupBehavior.valueOf(it) }.getOrNull() } ?: StartupBehavior.CONTINUE_LAST,
        openLinksInBackground = p[Keys.OPEN_LINKS_BACKGROUND] ?: false,
        confirmCloseAllTabs = p[Keys.CONFIRM_CLOSE_ALL_TABS] ?: true,
        enableWebRtcProtection = p[Keys.WEBRTC_PROTECTION] ?: true,
        enableAntiFingerprinting = p[Keys.ANTI_FINGERPRINTING] ?: true,
        saveFormAutofill = p[Keys.SAVE_FORM_AUTOFILL] ?: true,
        hardwareAcceleration = p[Keys.HARDWARE_ACCEL] ?: true,
        readerFontSizeSp = (p[Keys.READER_FONT_SIZE] ?: 18).coerceIn(14, 24),
        readerPaperTheme = p[Keys.READER_PAPER]?.let { runCatching { ReaderPaperTheme.valueOf(it) }.getOrNull() } ?: ReaderPaperTheme.LIGHT,
        readerFontChoice = p[Keys.READER_FONT_CHOICE]?.let { runCatching { ReaderFontChoice.valueOf(it) }.getOrNull() } ?: ReaderFontChoice.SERIF,
        readerLineSpacing = p[Keys.READER_LINE_SPACING]?.let { runCatching { ReaderLineSpacing.valueOf(it) }.getOrNull() } ?: ReaderLineSpacing.BALANCED,
        totalTrackersBlocked = p[Keys.TOTAL_BLOCKED] ?: 0L
    )

    val preferencesFlow: Flow<BrowserPreferencesState> = context.browserDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map(::readState)

    suspend fun update(block: (BrowserPreferencesState) -> BrowserPreferencesState) {
        context.browserDataStore.edit { p ->
            val updated = block(readState(p))
            p[Keys.APP_LANGUAGE_TAG] = AppLanguage.fromTag(updated.appLanguageTag).tag
            p[Keys.THEME_MODE] = updated.themeMode.name
            p[Keys.USE_DYNAMIC_COLOR] = updated.useDynamicColor
            p[Keys.ACCENT_PRESET] = updated.accentPreset.name
            p[Keys.START_WALLPAPER] = updated.startPageWallpaper.name
            p[Keys.CUSTOM_WALLPAPER_URI] = updated.customWallpaperUri
            p[Keys.WALLPAPER_DIM] = updated.wallpaperDimAmount.coerceIn(0, 80)
            p[Keys.DARK_WEBPAGE_MODE] = updated.darkWebpageMode.name
            p[Keys.START_SHOW_HERO] = updated.startPageShowHero
            p[Keys.START_SHOW_STATS] = updated.startPageShowStats
            p[Keys.START_SHOW_MOST_VISITED] = updated.startPageShowMostVisited
            p[Keys.START_SHOW_NEWS] = updated.startPageShowNews
            p[Keys.DEFAULT_BROWSER_PROMPT_DISMISSED] = updated.defaultBrowserPromptDismissed
            p[Keys.DISMISSED_MOST_VISITED_HOSTS] = updated.dismissedMostVisitedHosts
            p[Keys.SPEED_DIAL_COLUMNS] = updated.speedDialColumns.coerceIn(3, 5)
            p[Keys.CUSTOM_HOMEPAGE] = updated.customHomepageUrl
            p[Keys.OMNIBOX_POSITION] = updated.omniboxPosition.name
            p[Keys.AUTO_HIDE_TOOLBAR] = updated.autoHideToolbarOnScroll
            p[Keys.SWIPE_TABS] = updated.swipeTabsEnabled
            p[Keys.SWIPE_UP_URL_TABS] = updated.swipeUpUrlBarForTabs
            p[Keys.SWIPE_NAVIGATE] = updated.swipeNavigateEnabled
            p[Keys.PULL_TO_REFRESH] = updated.pullToRefreshEnabled
            p[Keys.TAB_LAYOUT_MODE] = updated.tabLayoutMode.name
            p[Keys.TOOLBAR_QUICK_ACTION_1] = updated.toolbarQuickAction1.name
            p[Keys.TOOLBAR_QUICK_ACTION_2] = updated.toolbarQuickAction2.name
            p[Keys.TURBO_MODE] = updated.turboModeEnabled
            p[Keys.IMAGE_POLICY] = updated.imageLoadingPolicy.name
            p[Keys.CSS_PERF_OPT] = updated.cssPerfOptimizationEnabled
            p[Keys.WEB_CACHE_MODE] = updated.webCacheMode.name
            p[Keys.JS_ENABLED] = updated.javaScriptEnabled
            p[Keys.TEXT_ZOOM] = updated.defaultTextZoomPercent.coerceIn(50, 200)
            p[Keys.FORCE_DARK] = updated.forceDarkWebPages
            p[Keys.DEFAULT_DESKTOP] = updated.defaultDesktopMode
            p[Keys.SHIELD_GLOBAL] = updated.shieldEnabledGlobally
            p[Keys.COSMETIC_BLOCK] = updated.cosmeticBlockingEnabled
            p[Keys.STRIP_TRACKING_PARAMS] = updated.stripTrackingParamsEnabled
            p[Keys.BLOCK_POPUPS_REDIRECTS] = updated.blockPopupsAndRedirects
            p[Keys.BLOCK_ADS] = updated.blockAds
            p[Keys.BLOCK_TRACKERS] = updated.blockTrackers
            p[Keys.BLOCK_SOCIAL] = updated.blockSocial
            p[Keys.BLOCK_ANNOYANCES] = updated.blockAnnoyances
            p[Keys.FILTER_CADENCE] = updated.filterUpdateCadence.name
            p[Keys.FILTER_WIFI_ONLY] = updated.filterUpdateWifiOnly
            p[Keys.PRIVACY_LEVEL] = updated.privacyLevel.name
            p[Keys.SAFE_BROWSING_WARNINGS] = updated.safeBrowsingWarningsEnabled
            p[Keys.HTTPS_ONLY] = updated.httpsOnlyMode
            p[Keys.BLOCK_3P_COOKIES] = updated.blockThirdPartyCookies
            p[Keys.SEND_DNT] = updated.sendDoNotTrack
            p[Keys.SEND_GPC] = updated.sendGlobalPrivacyControl
            p[Keys.CLEAR_HISTORY_EXIT] = updated.clearHistoryOnExit
            p[Keys.CLEAR_CACHE_EXIT] = updated.clearCacheOnExit
            p[Keys.CLEAR_COOKIES_EXIT] = updated.clearCookiesOnExit
            p[Keys.DEFAULT_SEARCH_ENGINE] = updated.defaultSearchEngineId
            p[Keys.SEARCH_SUGGESTIONS_ENABLED] = updated.searchSuggestionsEnabled
            p[Keys.PASSWORD_MANAGER_ENABLED] = updated.passwordManagerEnabled
            p[Keys.AUTO_PROMPT_SAVE_PASSWORDS] = updated.autoPromptSavePasswords
            p[Keys.DOWNLOAD_WIFI_ONLY] = updated.downloadWifiOnly
            p[Keys.MAX_CONCURRENT_DOWNLOADS] = updated.maxConcurrentDownloads.coerceIn(1, 5)
            p[Keys.AUTO_RETRY_DOWNLOADS] = updated.autoRetryDownloads
            p[Keys.ASK_BEFORE_DOWNLOADING] = updated.askBeforeDownloading
            p[Keys.DOWNLOAD_DUPLICATE_POLICY] = updated.downloadDuplicatePolicy.name
            p[Keys.DOM_STORAGE_ENABLED] = updated.domStorageEnabled
            p[Keys.ALLOW_GEOLOCATION_GLOBALLY] = updated.allowGeolocationGlobally
            p[Keys.REQUIRE_USER_GESTURE_MEDIA] = updated.requireUserGestureForMedia
            p[Keys.MIXED_CONTENT_POLICY] = updated.mixedContentPolicy.name
            p[Keys.OPEN_LINKS_EXTERNAL_APPS] = updated.openLinksInExternalApps
            p[Keys.SUPPORT_PINCH_ZOOM] = updated.supportPinchZoom
            p[Keys.FORCE_ENABLE_ZOOM] = updated.forceEnableZoom
            p[Keys.WEBVIEW_DEBUGGING_ENABLED] = updated.webViewDebuggingEnabled
            p[Keys.SECURE_DNS_PROVIDER] = updated.secureDnsProvider.name
            p[Keys.CUSTOM_DNS_URL] = updated.customDnsUrl
            p[Keys.STARTUP_BEHAVIOR] = updated.startupBehavior.name
            p[Keys.OPEN_LINKS_BACKGROUND] = updated.openLinksInBackground
            p[Keys.CONFIRM_CLOSE_ALL_TABS] = updated.confirmCloseAllTabs
            p[Keys.WEBRTC_PROTECTION] = updated.enableWebRtcProtection
            p[Keys.ANTI_FINGERPRINTING] = updated.enableAntiFingerprinting
            p[Keys.SAVE_FORM_AUTOFILL] = updated.saveFormAutofill
            p[Keys.HARDWARE_ACCEL] = updated.hardwareAcceleration
            p[Keys.READER_FONT_SIZE] = updated.readerFontSizeSp.coerceIn(14, 24)
            p[Keys.READER_PAPER] = updated.readerPaperTheme.name
            p[Keys.READER_FONT_CHOICE] = updated.readerFontChoice.name
            p[Keys.READER_LINE_SPACING] = updated.readerLineSpacing.name
            p[Keys.TOTAL_BLOCKED] = updated.totalTrackersBlocked
        }
    }

    suspend fun resetToDefaults() {
        context.browserDataStore.edit { p ->
            val lifetimeBlocked = p[Keys.TOTAL_BLOCKED] ?: 0L
            p.clear()
            p[Keys.TOTAL_BLOCKED] = lifetimeBlocked
        }
    }

    suspend fun incrementTrackersBlocked(delta: Long = 1L) {
        context.browserDataStore.edit { p ->
            val current = p[Keys.TOTAL_BLOCKED] ?: 0L
            p[Keys.TOTAL_BLOCKED] = current + delta
        }
    }
}
