package com.ashgranger.fevro.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashgranger.fevro.data.BrowserPreferencesState
import com.ashgranger.fevro.data.DarkWebpageMode
import com.ashgranger.fevro.data.ThemeMode
import com.ashgranger.fevro.localization.AppLanguage
import com.ashgranger.fevro.localization.AppStrings
import com.ashgranger.fevro.viewmodel.SearchEngine
import com.ashgranger.fevro.viewmodel.SettingsSection

internal sealed interface SettingsSearchResult {
    val id: String
    val title: String
    val subtitle: String
    val section: SettingsSection
    val keywords: String

    data class Toggle(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        override val section: SettingsSection,
        override val keywords: String,
        val checked: Boolean,
        val onCheckedChange: (Boolean) -> Unit
    ) : SettingsSearchResult

    data class Action(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        override val section: SettingsSection,
        override val keywords: String,
        val badgeText: String? = null,
        val onClick: () -> Unit
    ) : SettingsSearchResult
}

internal fun buildSearchableSettings(
    query: String,
    strings: AppStrings,
    selectedLanguage: AppLanguage,
    preferences: BrowserPreferencesState,
    searchEngines: List<SearchEngine>,
    isDefaultBrowser: Boolean,
    diagnostics: EngineDiagnosticsInfo,
    onUpdatePreferences: ((BrowserPreferencesState) -> BrowserPreferencesState) -> Unit,
    onOpenLanguageDialog: () -> Unit,
    onOpenCustomization: () -> Unit,
    onRequestSetDefaultBrowser: () -> Unit,
    onOpenAddSearchEngineDialog: () -> Unit,
    onOpenPasswordVault: () -> Unit,
    onOpenFeedback: () -> Unit,
    onClearCacheOnly: () -> Unit,
    onUpdateFilterListsNow: () -> Unit,
    onOpenAddFilterSubDialog: () -> Unit,
    onOpenAddBlockRuleDialog: () -> Unit,
    onRequestClearAllData: () -> Unit,
    onOpenDownloads: () -> Unit,
    onRequestResetSitePermissions: () -> Unit,
    onRequestResetAllSettings: () -> Unit,
    onJumpToSection: (SettingsSection) -> Unit
): List<SettingsSearchResult> {
    val activeEngineName = searchEngines
        .firstOrNull { it.id == preferences.defaultSearchEngineId }
        ?.name ?: "Default"

    val darkWebLabel = when (preferences.darkWebpageMode) {
        DarkWebpageMode.OFF -> "Off"
        DarkWebpageMode.AUTO -> "Auto"
        DarkWebpageMode.ALWAYS -> "Always"
    }

    val allItems = listOf<SettingsSearchResult>(
        // --- GENERAL ---
        SettingsSearchResult.Action(
            id = "app_language",
            title = strings.appLanguageTitle,
            subtitle = strings.appLanguageSubtitle,
            section = SettingsSection.GENERAL,
            keywords = "language locale translation hindi spanish french arabic german japanese chinese rtl",
            badgeText = if (selectedLanguage == AppLanguage.SYSTEM) "AUTO" else selectedLanguage.nativeName,
            onClick = onOpenLanguageDialog
        ),
        SettingsSearchResult.Toggle(
            id = "use_system_theme",
            title = "Use System Theme",
            subtitle = "Automatically match your device light or dark mode",
            section = SettingsSection.GENERAL,
            keywords = "theme dark light system amoled night appearance mode",
            checked = preferences.themeMode == ThemeMode.SYSTEM,
            onCheckedChange = { useSystem ->
                onUpdatePreferences { it.copy(themeMode = if (useSystem) ThemeMode.SYSTEM else ThemeMode.DARK) }
            }
        ),
        SettingsSearchResult.Action(
            id = "dark_web_pages",
            title = "Dark Web Pages",
            subtitle = "Algorithmic dark mode for websites (Off, Auto, or Always)",
            section = SettingsSection.GENERAL,
            keywords = "dark mode webpage algorithmic darkening night reading theme",
            badgeText = darkWebLabel,
            onClick = { onJumpToSection(SettingsSection.GENERAL) }
        ),
        SettingsSearchResult.Toggle(
            id = "force_dark_mode",
            title = "Force Dark Mode",
            subtitle = "Force all websites into dark theme regardless of their own CSS",
            section = SettingsSection.GENERAL,
            keywords = "force dark css override webview setForceDark night mode invert",
            checked = preferences.forceDarkWebPages,
            onCheckedChange = { enabled ->
                onUpdatePreferences {
                    it.copy(
                        forceDarkWebPages = enabled,
                        darkWebpageMode = when {
                            enabled -> DarkWebpageMode.ALWAYS
                            it.darkWebpageMode == DarkWebpageMode.ALWAYS -> DarkWebpageMode.AUTO
                            else -> it.darkWebpageMode
                        }
                    )
                }
            }
        ),
        SettingsSearchResult.Action(
            id = "wallpaper_and_theme",
            title = "Start Page Wallpaper & Theme",
            subtitle = "Active: ${preferences.startPageWallpaper.label} • ${preferences.themeMode.label}",
            section = SettingsSection.GENERAL,
            keywords = "wallpaper background theme accent color customization start page omnibox layout",
            onClick = onOpenCustomization
        ),
        SettingsSearchResult.Action(
            id = "default_browser",
            title = if (isDefaultBrowser) strings.isDefaultBrowserTitle else strings.setDefaultBrowserTitle,
            subtitle = if (isDefaultBrowser) strings.isDefaultBrowserSubtitle else strings.setDefaultBrowserSubtitle,
            section = SettingsSection.GENERAL,
            keywords = "default browser system links open handler",
            badgeText = if (isDefaultBrowser) "Active" else "Set",
            onClick = onRequestSetDefaultBrowser
        ),
        SettingsSearchResult.Action(
            id = "search_engine",
            title = strings.searchEngineSection,
            subtitle = "Active search engine: $activeEngineName",
            section = SettingsSection.GENERAL,
            keywords = "search engine google duckduckgo brave bing startpage ecosia yahoo custom",
            badgeText = activeEngineName,
            onClick = { onJumpToSection(SettingsSection.GENERAL) }
        ),
        SettingsSearchResult.Action(
            id = "add_custom_search_engine",
            title = "Add Custom Search Engine",
            subtitle = "Configure a custom search URL template with {query}",
            section = SettingsSection.GENERAL,
            keywords = "custom search engine url template kagi",
            onClick = onOpenAddSearchEngineDialog
        ),
        SettingsSearchResult.Toggle(
            id = "live_search_suggestions",
            title = strings.liveSearchSuggestions,
            subtitle = "Real-time autocomplete from your selected search engine (paused in Incognito)",
            section = SettingsSection.GENERAL,
            keywords = "search suggestions autocomplete omnibox predictions",
            checked = preferences.searchSuggestionsEnabled,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(searchSuggestionsEnabled = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "default_desktop_mode",
            title = strings.requestDesktopByDefault,
            subtitle = "Open new tabs with full desktop viewport and User-Agent",
            section = SettingsSection.GENERAL,
            keywords = "desktop site mode viewport pc web",
            checked = preferences.defaultDesktopMode,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(defaultDesktopMode = v) } }
        ),
        SettingsSearchResult.Action(
            id = "default_text_zoom",
            title = strings.defaultPageTextZoom,
            subtitle = "Adjust default webpage font and text scaling (50%–200%)",
            section = SettingsSection.GENERAL,
            keywords = "zoom text font size scale accessibility reading",
            badgeText = "${preferences.defaultTextZoomPercent}%",
            onClick = { onJumpToSection(SettingsSection.GENERAL) }
        ),
        SettingsSearchResult.Action(
            id = "startup_behavior",
            title = "On Startup",
            subtitle = "Active: ${preferences.startupBehavior.label}",
            section = SettingsSection.GENERAL,
            keywords = "startup open launch restore tabs start page continue",
            badgeText = preferences.startupBehavior.label,
            onClick = { onJumpToSection(SettingsSection.GENERAL) }
        ),
        SettingsSearchResult.Toggle(
            id = "open_links_background",
            title = "Open New Links in Background",
            subtitle = "Stay on the current tab when opening links in a new tab",
            section = SettingsSection.GENERAL,
            keywords = "tabs links background open new tab",
            checked = preferences.openLinksInBackground,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(openLinksInBackground = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "confirm_close_all_tabs",
            title = "Confirm Before Closing All Tabs",
            subtitle = "Ask before clearing all open tabs in the tab switcher",
            section = SettingsSection.GENERAL,
            keywords = "tabs close all confirmation switcher prompt",
            checked = preferences.confirmCloseAllTabs,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(confirmCloseAllTabs = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "form_autofill",
            title = "Form Autofill",
            subtitle = "Remember form inputs on trusted websites (disabled in Incognito)",
            section = SettingsSection.GENERAL,
            keywords = "autofill form input remember address",
            checked = preferences.saveFormAutofill,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(saveFormAutofill = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "password_manager",
            title = "Enable Password Manager & Auto-Fill",
            subtitle = "Encrypted locally with AES-256-GCM (never leaves device)",
            section = SettingsSection.GENERAL,
            keywords = "password vault login credentials autofill encryption aes",
            checked = preferences.passwordManagerEnabled,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(passwordManagerEnabled = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "offer_save_passwords",
            title = "Offer to Save Passwords",
            subtitle = "Prompt to save login credentials when signing into HTTPS sites",
            section = SettingsSection.GENERAL,
            keywords = "password save prompt login credentials",
            checked = preferences.autoPromptSavePasswords,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(autoPromptSavePasswords = v) } }
        ),
        SettingsSearchResult.Action(
            id = "open_password_vault",
            title = "Open Password Vault",
            subtitle = "View and manage locally encrypted site logins",
            section = SettingsSection.GENERAL,
            keywords = "password vault saved logins credentials",
            badgeText = "${diagnostics.savedPasswordsCount} saved",
            onClick = onOpenPasswordVault
        ),
        SettingsSearchResult.Action(
            id = "send_feedback",
            title = "Send Quick Feedback",
            subtitle = "Share bug reports or feature suggestions",
            section = SettingsSection.GENERAL,
            keywords = "feedback support report bug contact",
            onClick = onOpenFeedback
        ),

        // --- ENGINE & SPEED ---
        SettingsSearchResult.Toggle(
            id = "turbo_mode",
            title = "Turbo Speed Mode",
            subtitle = "Strips heavy ad iframes, prioritizes core scripts, and optimizes page loading",
            section = SettingsSection.ENGINE,
            keywords = "turbo speed fast performance optimize engine iframe",
            checked = preferences.turboModeEnabled,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(turboModeEnabled = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "css_perf",
            title = "CSS & Layout Acceleration",
            subtitle = "Injects content-visibility: auto hints to accelerate long-page painting",
            section = SettingsSection.ENGINE,
            keywords = "css layout acceleration rendering paint scroll speed",
            checked = preferences.cssPerfOptimizationEnabled,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(cssPerfOptimizationEnabled = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "block_autoplay",
            title = "Block Automatic Media Playback",
            subtitle = "Require tap gesture before videos or audio can start playing",
            section = SettingsSection.ENGINE,
            keywords = "autoplay video audio media sound mute playback",
            checked = preferences.requireUserGestureForMedia,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(requireUserGestureForMedia = v) } }
        ),
        SettingsSearchResult.Action(
            id = "image_loading_policy",
            title = "Image Loading Policy",
            subtitle = "Active: ${preferences.imageLoadingPolicy.label}",
            section = SettingsSection.ENGINE,
            keywords = "images data saver block pictures lazy load bandwidth",
            badgeText = preferences.imageLoadingPolicy.label,
            onClick = { onJumpToSection(SettingsSection.ENGINE) }
        ),
        SettingsSearchResult.Action(
            id = "web_cache_mode",
            title = "HTTP & WebView Cache Policy",
            subtitle = "Active: ${preferences.webCacheMode.label}",
            section = SettingsSection.ENGINE,
            keywords = "cache http offline network storage speed",
            badgeText = preferences.webCacheMode.label,
            onClick = { onJumpToSection(SettingsSection.ENGINE) }
        ),
        SettingsSearchResult.Action(
            id = "clear_cache_only",
            title = "Clear Web Cache Only (Keep Logins)",
            subtitle = "Free temporary cached files while keeping cookies and signed-in sessions",
            section = SettingsSection.ENGINE,
            keywords = "clear cache clean storage temporary files",
            onClick = onClearCacheOnly
        ),

        // --- SHIELD & PRIVACY ---
        SettingsSearchResult.Toggle(
            id = "shield_global",
            title = "Enable Fevro Shield Globally",
            subtitle = "${diagnostics.activeFilterRules} active host blocking rules in memory",
            section = SettingsSection.SHIELD,
            keywords = "adblock ad blocker shield tracker privacy filter",
            checked = preferences.shieldEnabledGlobally,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(shieldEnabledGlobally = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "cosmetic_blocking",
            title = "Cosmetic Ad Hiding & Slot Collapse",
            subtitle = "Hide leftover ad containers, sponsored cards, and collapse empty gaps",
            section = SettingsSection.SHIELD,
            keywords = "cosmetic ads banners sponsored hide collapse",
            checked = preferences.cosmeticBlockingEnabled,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(cosmeticBlockingEnabled = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "strip_tracking_params",
            title = "Strip URL Tracking Parameters",
            subtitle = "Clean utm_*, fbclid, gclid, and referral tags from navigated links",
            section = SettingsSection.SHIELD,
            keywords = "utm fbclid gclid tracking url strip clean referral privacy",
            checked = preferences.stripTrackingParamsEnabled,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(stripTrackingParamsEnabled = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "block_popups",
            title = "Block Popups & Ad Redirects",
            subtitle = "Stop background popunder windows and click-hijack redirects",
            section = SettingsSection.SHIELD,
            keywords = "popup popunder redirect hijack window adblock",
            checked = preferences.blockPopupsAndRedirects,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(blockPopupsAndRedirects = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "block_ads_category",
            title = "Block Ads",
            subtitle = "Block advertising networks and ad scripts",
            section = SettingsSection.SHIELD,
            keywords = "ads category adblock shield",
            checked = preferences.blockAds,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(blockAds = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "block_trackers_category",
            title = "Block Trackers",
            subtitle = "Block analytics and behavioral tracking domains",
            section = SettingsSection.SHIELD,
            keywords = "trackers analytics telemetry shield privacy",
            checked = preferences.blockTrackers,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(blockTrackers = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "block_social_category",
            title = "Block Social Widgets",
            subtitle = "Block embedded social media trackers and buttons",
            section = SettingsSection.SHIELD,
            keywords = "social facebook twitter widgets trackers",
            checked = preferences.blockSocial,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(blockSocial = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "block_annoyances_category",
            title = "Block Cookie Banners & Annoyances",
            subtitle = "Hide cookie consent popups and newsletter overlays",
            section = SettingsSection.SHIELD,
            keywords = "banners annoyances cookie popups consent overlays",
            checked = preferences.blockAnnoyances,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(blockAnnoyances = v) } }
        ),
        SettingsSearchResult.Action(
            id = "filter_subscriptions",
            title = "Update Filter Subscriptions",
            subtitle = "Refresh ad & tracker blocking lists now",
            section = SettingsSection.SHIELD,
            keywords = "filter list easylist subscription update rules",
            onClick = onUpdateFilterListsNow
        ),
        SettingsSearchResult.Action(
            id = "add_filter_url",
            title = "Add Custom Filter List URL",
            subtitle = "Subscribe to an EasyList or Hosts blocking URL",
            section = SettingsSection.SHIELD,
            keywords = "filter list url subscribe hosts easylist custom",
            onClick = onOpenAddFilterSubDialog
        ),
        SettingsSearchResult.Action(
            id = "add_custom_block_domain",
            title = "Add Custom Blocked Domain",
            subtitle = "Manually block a specific domain across all tabs",
            section = SettingsSection.SHIELD,
            keywords = "block domain custom rule blacklist host",
            onClick = onOpenAddBlockRuleDialog
        ),
        SettingsSearchResult.Action(
            id = "secure_dns",
            title = "Secure DNS (DNS-over-HTTPS)",
            subtitle = "Active: ${preferences.secureDnsProvider.label}",
            section = SettingsSection.SHIELD,
            keywords = "dns doh cloudflare quad9 adguard nextdns google encrypted private dns",
            badgeText = preferences.secureDnsProvider.label,
            onClick = { onJumpToSection(SettingsSection.SHIELD) }
        ),
        SettingsSearchResult.Toggle(
            id = "safe_browsing",
            title = "Safe Browsing Warnings",
            subtitle = "On-device phishing, homograph & crypto-drainer checks, plus WebView Safe Browsing when supported",
            section = SettingsSection.SHIELD,
            keywords = "safe browsing phishing malware crypto wallet drainer warning security",
            checked = preferences.safeBrowsingWarningsEnabled,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(safeBrowsingWarningsEnabled = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "swipe_up_url_tabs",
            title = "Swipe Up on URL Bar for Tabs",
            subtitle = "Swipe up from the address bar to open the Tab Switcher",
            section = SettingsSection.GENERAL,
            keywords = "gesture swipe up url address bar tab switcher navigation",
            checked = preferences.swipeUpUrlBarForTabs,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(swipeUpUrlBarForTabs = v) } }
        ),
        SettingsSearchResult.Action(
            id = "toolbar_quick_actions",
            title = "Toolbar Quick Action Shortcuts",
            subtitle = "Active: ${preferences.toolbarQuickAction1.label}, ${preferences.toolbarQuickAction2.label}",
            section = SettingsSection.GENERAL,
            keywords = "toolbar shortcut button quick action reader share translate burn new tab bottom bar",
            onClick = { onOpenCustomization() }
        ),
        SettingsSearchResult.Toggle(
            id = "https_only",
            title = "HTTPS-Only Mode",
            subtitle = "Automatically upgrade insecure HTTP links to encrypted HTTPS",
            section = SettingsSection.SHIELD,
            keywords = "https http upgrade ssl tls encryption security",
            checked = preferences.httpsOnlyMode,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(httpsOnlyMode = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "block_third_party_cookies",
            title = "Block Third-Party Cookies",
            subtitle = "Prevent cross-site tracking cookies across domains",
            section = SettingsSection.SHIELD,
            keywords = "cookies third party cross site tracking privacy",
            checked = preferences.blockThirdPartyCookies,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(blockThirdPartyCookies = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "send_dnt",
            title = "Send Do Not Track (DNT: 1)",
            subtitle = "Include DNT request header and navigator.doNotTrack signal",
            section = SettingsSection.SHIELD,
            keywords = "dnt do not track header privacy",
            checked = preferences.sendDoNotTrack,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(sendDoNotTrack = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "send_gpc",
            title = "Send Global Privacy Control (Sec-GPC: 1)",
            subtitle = "Opt out of personal data sale/sharing via Sec-GPC header and DOM signal",
            section = SettingsSection.SHIELD,
            keywords = "gpc global privacy control header opt out",
            checked = preferences.sendGlobalPrivacyControl,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(sendGlobalPrivacyControl = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "webrtc_protection",
            title = "WebRTC IP Leak Protection",
            subtitle = "Restrict WebRTC ICE transport to prevent local IP address exposure",
            section = SettingsSection.SHIELD,
            keywords = "webrtc ip leak vpn privacy protection",
            checked = preferences.enableWebRtcProtection,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(enableWebRtcProtection = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "anti_fingerprinting",
            title = "Anti-Fingerprinting Protection",
            subtitle = "Standardize hardware concurrency and memory signals against trackers",
            section = SettingsSection.SHIELD,
            keywords = "fingerprint anti fingerprinting privacy canvas hardware",
            checked = preferences.enableAntiFingerprinting,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(enableAntiFingerprinting = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "clear_history_on_exit",
            title = "Clear History on Exit",
            subtitle = "Automatically wipe local browsing history when leaving Fevro Browser",
            section = SettingsSection.SHIELD,
            keywords = "clear history exit close cleanup auto delete",
            checked = preferences.clearHistoryOnExit,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(clearHistoryOnExit = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "clear_cache_on_exit",
            title = "Clear Cache on Exit",
            subtitle = "Automatically purge cached web files when closing the app",
            section = SettingsSection.SHIELD,
            keywords = "clear cache exit close cleanup auto delete",
            checked = preferences.clearCacheOnExit,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(clearCacheOnExit = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "clear_cookies_on_exit",
            title = "Clear Cookies & Site Storage on Exit",
            subtitle = "Sign out of websites and clear cookies whenever you close Fevro Browser",
            section = SettingsSection.SHIELD,
            keywords = "clear cookies storage exit close logout cleanup",
            checked = preferences.clearCookiesOnExit,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(clearCookiesOnExit = v) } }
        ),
        SettingsSearchResult.Action(
            id = "clear_all_browsing_data",
            title = "Clear All History, Cache & Cookies",
            subtitle = "Permanently wipe local browsing history, web cache, and site cookies",
            section = SettingsSection.SHIELD,
            keywords = "clear data delete history cache cookies wipe reset",
            onClick = onRequestClearAllData
        ),

        // --- DOWNLOADS ---
        SettingsSearchResult.Action(
            id = "open_downloads_manager",
            title = "Open Downloads Manager",
            subtitle = "View, filter, pause, resume, and open downloaded files",
            section = SettingsSection.DOWNLOADS,
            keywords = "downloads manager files pause resume storage",
            badgeText = "${diagnostics.downloadsCount} files",
            onClick = onOpenDownloads
        ),
        SettingsSearchResult.Toggle(
            id = "download_wifi_only",
            title = "Download on Wi-Fi Only",
            subtitle = "Pause new downloads automatically when connected on cellular data",
            section = SettingsSection.DOWNLOADS,
            keywords = "download wifi cellular mobile data pause network",
            checked = preferences.downloadWifiOnly,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(downloadWifiOnly = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "ask_before_downloading",
            title = "Ask Before Downloading",
            subtitle = "Show file name, host, and type confirmation before starting webpage downloads",
            section = SettingsSection.DOWNLOADS,
            keywords = "download confirm ask prompt file",
            checked = preferences.askBeforeDownloading,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(askBeforeDownloading = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "auto_retry_downloads",
            title = "Auto-Retry Failed Transfers",
            subtitle = "Automatically retry interrupted network downloads before marking failed",
            section = SettingsSection.DOWNLOADS,
            keywords = "download retry resume network failed",
            checked = preferences.autoRetryDownloads,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(autoRetryDownloads = v) } }
        ),
        SettingsSearchResult.Action(
            id = "max_concurrent_downloads",
            title = "Max Concurrent Downloads",
            subtitle = "Control how many files download simultaneously (1–5)",
            section = SettingsSection.DOWNLOADS,
            keywords = "concurrent parallel simultaneous queue downloads speed",
            badgeText = "${preferences.maxConcurrentDownloads}",
            onClick = { onJumpToSection(SettingsSection.DOWNLOADS) }
        ),

        // --- ADVANCED ---
        SettingsSearchResult.Toggle(
            id = "enable_javascript",
            title = "Enable JavaScript",
            subtitle = "Turn off for strict static reading and maximum hardening",
            section = SettingsSection.ADVANCED,
            keywords = "javascript js scripting web platform security",
            checked = preferences.javaScriptEnabled,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(javaScriptEnabled = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "dom_storage",
            title = "DOM Storage (LocalStorage & IndexedDB)",
            subtitle = "Allow websites to store local app state in normal tabs",
            section = SettingsSection.ADVANCED,
            keywords = "dom localstorage indexeddb storage database web",
            checked = preferences.domStorageEnabled,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(domStorageEnabled = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "allow_geolocation",
            title = "Allow Geolocation Requests Globally",
            subtitle = "When off, all site location requests are automatically denied without prompting",
            section = SettingsSection.ADVANCED,
            keywords = "location gps geolocation permission privacy",
            checked = preferences.allowGeolocationGlobally,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(allowGeolocationGlobally = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "pinch_to_zoom",
            title = "Pinch-to-Zoom Web Pages",
            subtitle = "Enable smooth multi-touch zoom gestures across websites",
            section = SettingsSection.ADVANCED,
            keywords = "pinch zoom gesture touch accessibility",
            checked = preferences.supportPinchZoom,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(supportPinchZoom = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "force_enable_zoom",
            title = "Force Enable Zoom on All Sites",
            subtitle = "Override restrictive mobile viewport tags (user-scalable=no) for accessibility",
            section = SettingsSection.ADVANCED,
            keywords = "force zoom accessibility viewport scalable",
            checked = preferences.forceEnableZoom,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(forceEnableZoom = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "hardware_acceleration",
            title = "Hardware GPU Acceleration",
            subtitle = "Use GPU compositing for smooth scrolling and video playback",
            section = SettingsSection.ADVANCED,
            keywords = "hardware gpu acceleration rendering graphics performance",
            checked = preferences.hardwareAcceleration,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(hardwareAcceleration = v) } }
        ),
        SettingsSearchResult.Toggle(
            id = "open_external_apps",
            title = "Open Links in External Apps",
            subtitle = "Allow mailto:, tel:, maps, and verified app deep links to launch installed apps",
            section = SettingsSection.ADVANCED,
            keywords = "external apps deep links intent mailto maps youtube",
            checked = preferences.openLinksInExternalApps,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(openLinksInExternalApps = v) } }
        ),
        SettingsSearchResult.Action(
            id = "mixed_content_policy",
            title = "Transport & Mixed Content Security",
            subtitle = "Active: ${preferences.mixedContentPolicy.label}",
            section = SettingsSection.ADVANCED,
            keywords = "mixed content http https insecure security transport",
            badgeText = preferences.mixedContentPolicy.label,
            onClick = { onJumpToSection(SettingsSection.ADVANCED) }
        ),
        SettingsSearchResult.Toggle(
            id = "webview_debugging",
            title = "Remote WebView Debugging (USB)",
            subtitle = "Expose active tabs to Chrome DevTools (chrome://inspect) over ADB",
            section = SettingsSection.ADVANCED,
            keywords = "debug devtools inspect usb adb developer webview",
            checked = preferences.webViewDebuggingEnabled,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(webViewDebuggingEnabled = v) } }
        ),
        SettingsSearchResult.Action(
            id = "reset_site_permissions",
            title = "Reset Per-Site Permission Overrides",
            subtitle = "${diagnostics.sitePermissionOverridesCount} site(s) with custom Camera, Mic, JS, Cookie, or Location rules",
            section = SettingsSection.ADVANCED,
            keywords = "site permissions camera mic microphone location reset overrides",
            badgeText = "${diagnostics.sitePermissionOverridesCount}",
            onClick = onRequestResetSitePermissions
        ),
        SettingsSearchResult.Action(
            id = "reset_all_settings",
            title = "Reset All Browser Settings to Defaults",
            subtitle = "Restores settings and customization while keeping bookmarks, passwords, and downloads",
            section = SettingsSection.ADVANCED,
            keywords = "reset default factory restore settings",
            onClick = onRequestResetAllSettings
        )
    )

    val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return emptyList()

    return allItems.filter { item ->
        val sectionLabel = strings.settingsTabLabel(item.section).lowercase()
        val haystack = "${item.title} ${item.subtitle} ${item.keywords} $sectionLabel".lowercase()
        tokens.all { token -> haystack.contains(token) }
    }
}

internal fun LazyListScope.settingsSearchResultsList(
    query: String,
    results: List<SettingsSearchResult>,
    strings: AppStrings,
    onClearSearch: () -> Unit
) {
    if (results.isEmpty()) {
        item(key = "settings_search_empty") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search_empty_state")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SearchOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "No settings match \"$query\"",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Try keywords like dark mode, DNS, Wi-Fi, language, ads, zoom, or password.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onClearSearch,
                        modifier = Modifier.testTag("settings_search_empty_clear")
                    ) {
                        Text("Clear search")
                    }
                }
            }
        }
        return
    }

    item(key = "settings_search_count") {
        Text(
            text = if (results.size == 1) "1 matching setting" else "${results.size} matching settings",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }

    items(results, key = { it.id }) { result ->
        SettingsSearchResultCard(
            result = result,
            sectionLabel = strings.settingsTabLabel(result.section)
        )
    }
}

@Composable
private fun SettingsSearchResultCard(
    result: SettingsSearchResult,
    sectionLabel: String
) {
    when (result) {
        is SettingsSearchResult.Toggle -> {
            Surface(
                onClick = { result.onCheckedChange(!result.checked) },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search_result_${result.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        SearchSectionChip(label = sectionLabel)
                        Text(
                            text = result.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = result.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = result.checked,
                        onCheckedChange = result.onCheckedChange,
                        modifier = Modifier.testTag("settings_search_switch_${result.id}")
                    )
                }
            }
        }

        is SettingsSearchResult.Action -> {
            Surface(
                onClick = result.onClick,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search_result_${result.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        SearchSectionChip(label = sectionLabel)
                        Text(
                            text = result.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = result.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!result.badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = result.badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchSectionChip(label: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
