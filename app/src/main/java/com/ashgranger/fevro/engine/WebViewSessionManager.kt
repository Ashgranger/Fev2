package com.ashgranger.fevro.engine

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.SystemClock
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.HttpAuthHandler
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebViewDatabase
import android.content.Intent
import android.content.res.Configuration
import android.os.Looper
import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.ashgranger.fevro.R
import com.ashgranger.fevro.data.BrowserPreferencesState
import com.ashgranger.fevro.data.DarkWebpageMode
import com.ashgranger.fevro.data.ImageLoadingPolicy
import com.ashgranger.fevro.data.MixedContentPolicy
import com.ashgranger.fevro.data.SitePermissionEntity
import com.ashgranger.fevro.data.SitePermissionPolicy
import com.ashgranger.fevro.data.ThemeMode
import com.ashgranger.fevro.data.WebCacheMode
import com.ashgranger.fevro.localization.AppLanguage
import com.ashgranger.fevro.viewmodel.ContextMenuPayload
import com.ashgranger.fevro.viewmodel.PendingFileChooserRequest
import com.ashgranger.fevro.viewmodel.PendingSitePermissionPrompt
import com.ashgranger.fevro.viewmodel.PendingWebDialog
import com.ashgranger.fevro.viewmodel.SitePermissionKind
import com.ashgranger.fevro.viewmodel.TabHistoryEntry
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

interface WebViewSessionListener {
    fun onPageStarted(tabId: String, url: String)
    fun onPageFinished(tabId: String, url: String, title: String, loadTimeMs: Long?, canGoBack: Boolean, canGoForward: Boolean)
    fun onProgressChanged(tabId: String, progress: Int)
    fun onTitleChanged(tabId: String, title: String)
    fun onTrackerBlocked(tabId: String, url: String)
    fun onTrackingParamsStripped(tabId: String, count: Int)
    fun onPopupOrRedirectBlocked(tabId: String, url: String)
    fun onPageError(tabId: String, description: String, errorCode: Int = 0)
    fun onSslCertificateError(tabId: String, url: String, reason: String)
    fun onSafeBrowsingThreat(tabId: String, threat: SafeBrowsingThreatInfo)
    fun onSitePermissionPromptRequested(prompt: PendingSitePermissionPrompt)
    fun onFindResult(tabId: String, activeMatchOrdinal: Int, numberOfMatches: Int)
    fun onScrollDirectionChanged(scrollingDown: Boolean)
    fun onContextMenuRequested(payload: ContextMenuPayload)
    fun onDownloadRequested(url: String, userAgent: String?, contentDisposition: String?, mimeType: String?)
    fun onFullscreenShow(view: View, callback: WebChromeClient.CustomViewCallback)
    fun onFullscreenHide()
    fun onOpenNewTabUrl(url: String, isIncognito: Boolean)
    fun onLoginFormDetected(tabId: String, pageUrl: String)
    fun onLoginCredentialsCaptured(tabId: String, originUrl: String, username: String, password: String)
    fun onReaderEligibilityDetected(tabId: String, eligible: Boolean)
    fun onFileChooserRequested(request: PendingFileChooserRequest)
    fun onWebDialogRequested(dialog: PendingWebDialog)
    fun onWebMediaStateChanged(
        tabId: String,
        isPlaying: Boolean,
        isEnded: Boolean,
        title: String,
        subtitle: String,
        isVideo: Boolean = false,
        videoWidth: Int = 0,
        videoHeight: Int = 0
    )
}

/**
 * Manages a high-speed pool of hardware-accelerated Android WebViews keyed by Tab ID.
 * Includes standby WebView pre-warming, renderer priority tuning, JS/CSS/image optimization,
 * thumbnail snapshotting, Print/PDF export, and Incognito session isolation.
 */
class WebViewSessionManager(
    private val context: Context,
    private val shieldEngine: SwiftShieldEngine,
    private val listener: WebViewSessionListener
) {
    private val pool = ConcurrentHashMap<String, WebView>()
    private val lruLock = Any()
    private val lruTabOrder = LinkedHashSet<String>()
    private val savedTabStates = ConcurrentHashMap<String, Bundle>()
    @Volatile
    private var currentActiveTabId: String? = null
    private val pageStartTimestamps = ConcurrentHashMap<String, Long>()
    private val currentHostByTab = ConcurrentHashMap<String, String>()
    private val currentPageUrlByTab = ConcurrentHashMap<String, String>()
    private val lastPasswordSubmitAtByTab = ConcurrentHashMap<String, Long>()
    private val earlyInjectedUrlByTab = ConcurrentHashMap<String, String>()
    private val incognitoVisitedHosts = ConcurrentHashMap.newKeySet<String>()
    private val sitePermissionsByHost = ConcurrentHashMap<String, SitePermissionEntity>()
    private val pendingSafeBrowsingResponses = ConcurrentHashMap<String, SafeBrowsingResponse>()
    private val bypassedSafeBrowsingUrls = ConcurrentHashMap.newKeySet<String>()
    private val pendingWebPermissionRequests = ConcurrentHashMap<String, Pair<String, PermissionRequest>>()
    private val pendingGeolocationCallbacks = ConcurrentHashMap<String, Triple<String, String, GeolocationPermissions.Callback>>()
    private val pendingFilePathCallbacks = ConcurrentHashMap<String, Pair<String, ValueCallback<Array<Uri>>>>()
    private val pendingJsResults = ConcurrentHashMap<String, Pair<String, JsResult>>()
    private val pendingJsPromptResults = ConcurrentHashMap<String, Pair<String, JsPromptResult>>()
    private val pendingHttpAuthHandlers = ConcurrentHashMap<String, Pair<String, HttpAuthHandler>>()
    private val mediaActiveTabIds = ConcurrentHashMap.newKeySet<String>()
    private val appliedHostPolicyKeyByTab = ConcurrentHashMap<String, String>()
    private val desktopRewriteCountByTab = ConcurrentHashMap<String, Pair<String, Int>>()
    private val pendingReaderChecks = ConcurrentHashMap<String, Runnable>()
    private var prewarmedWebView: WebView? = null
    private var prewarmScheduled: Boolean = false

    private val defaultSystemUserAgent: String? by lazy {
        runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull()
    }
    private val chromiumFullVersion: String by lazy {
        BrowserEngineGuards.extractChromiumVersion(defaultSystemUserAgent)
    }
    private val resolvedDesktopUserAgent: String by lazy {
        BrowserEngineGuards.buildDesktopUserAgent(defaultSystemUserAgent)
    }
    private val resolvedMobileUserAgent: String by lazy {
        BrowserEngineGuards.buildMobileUserAgent(defaultSystemUserAgent)
    }

    @Volatile
    private var currentPrefs: BrowserPreferencesState = BrowserPreferencesState()
    @Volatile
    private var prefsRevision: Int = 0
    @Volatile
    private var cachedYouTubeShieldJs: String = ""
    @Volatile
    private var cachedCosmeticShieldJs: String = ""
    @Volatile
    private var cachedPerformanceJs: String = ""
    @Volatile
    private var cachedPrivacyHardeningJs: String = ""
    @Volatile
    private var cachedForceDarkJs: String = ""

    init {
        rebuildCachedScripts(currentPrefs)
    }

    private fun rebuildCachedScripts(prefs: BrowserPreferencesState) {
        cachedYouTubeShieldJs = if (prefs.blockAds || prefs.blockAnnoyances) {
            RenderingOptimizerScripts.buildYouTubeShieldScript(
                hideAds = prefs.blockAds,
                hideAnnoyances = prefs.blockAnnoyances
            )
        } else {
            ""
        }
        cachedCosmeticShieldJs = if (prefs.cosmeticBlockingEnabled) {
            RenderingOptimizerScripts.buildCosmeticBlockingScript(
                hideAds = prefs.blockAds,
                hideAnnoyances = prefs.blockAnnoyances,
                blockPopups = prefs.blockPopupsAndRedirects
            )
        } else {
            ""
        }
        val lazyImages = prefs.imageLoadingPolicy == ImageLoadingPolicy.LAZY_OPTIMIZED
        cachedPerformanceJs = if (lazyImages || prefs.cssPerfOptimizationEnabled || prefs.turboModeEnabled) {
            RenderingOptimizerScripts.buildPerformanceScript(
                lazyImages = lazyImages,
                cssPerfOpt = prefs.cssPerfOptimizationEnabled,
                turboMode = prefs.turboModeEnabled
            )
        } else {
            ""
        }
        cachedPrivacyHardeningJs = if (prefs.enableWebRtcProtection || prefs.enableAntiFingerprinting) {
            RenderingOptimizerScripts.buildPrivacyHardeningScript(
                blockWebRtcLeak = prefs.enableWebRtcProtection,
                antiFingerprint = prefs.enableAntiFingerprinting
            )
        } else {
            ""
        }
        cachedForceDarkJs = buildForceDarkInjectionScript(prefs)
    }

    val isMultiProfileIsolationSupported: Boolean
        get() = runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
        }.getOrDefault(false)

    private fun getIncognitoProfileOrNull(): Profile? {
        if (!isMultiProfileIsolationSupported) return null
        return runCatching {
            ProfileStore.getInstance().getOrCreateProfile(INCOGNITO_PROFILE_NAME)
        }.getOrNull()
    }

    private fun cookieManagerFor(isIncognito: Boolean): CookieManager {
        if (isIncognito) {
            getIncognitoProfileOrNull()?.let { return it.cookieManager }
        }
        return CookieManager.getInstance()
    }

    fun hasWebView(tabId: String): Boolean = pool.containsKey(tabId)

    fun hasSavedTabState(tabId: String): Boolean = savedTabStates.containsKey(tabId)

    fun liveWebViewCount(): Int = pool.size

    private fun touchTabLru(tabId: String) {
        synchronized(lruLock) {
            lruTabOrder.remove(tabId)
            lruTabOrder.add(tabId)
        }
    }

    /**
     * Enforces the live WebView cap ([MAX_LIVE_WEBVIEWS]) by evicting the least-recently-used
     * detached background tab, saving its back/forward navigation state into a Bundle first
     * (for non-incognito tabs) so re-selecting it restores seamlessly on demand.
     */
    private fun evictOverflowTabsIfNeeded(protectedTabId: String?) {
        while (pool.size > MAX_LIVE_WEBVIEWS) {
            val evictId = synchronized(lruLock) {
                lruTabOrder.firstOrNull { candidateId ->
                    candidateId != protectedTabId &&
                        candidateId != currentActiveTabId &&
                        candidateId !in mediaActiveTabIds &&
                        pool[candidateId]?.parent == null
                }
            } ?: break

            synchronized(lruLock) {
                lruTabOrder.remove(evictId)
            }
            val wv = pool.remove(evictId) ?: continue
            pendingReaderChecks.remove(evictId)?.let { wv.removeCallbacks(it) }
            cancelPendingCallbacksForTab(evictId)
            earlyInjectedUrlByTab.remove(evictId)
            appliedHostPolicyKeyByTab.remove(evictId)
            pageStartTimestamps.remove(evictId)

            val wasIncognito = wv.tag == INCOGNITO_TAG
            if (!wasIncognito) {
                runCatching {
                    val stateBundle = Bundle()
                    val savedList = wv.saveState(stateBundle)
                    if (savedList != null && savedList.size > 0) {
                        savedTabStates[evictId] = stateBundle
                    }
                }
            } else {
                savedTabStates.remove(evictId)
            }

            runCatching {
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.onPause()
                wv.stopLoading()
                if (wasIncognito) {
                    wv.clearCache(true)
                    wv.clearFormData()
                    wv.clearSslPreferences()
                    wv.clearHistory()
                }
                wv.destroy()
            }
        }
    }

    fun updateSitePermissions(permissions: Map<String, SitePermissionEntity>) {
        sitePermissionsByHost.clear()
        sitePermissionsByHost.putAll(permissions)
        appliedHostPolicyKeyByTab.clear()
        pool.forEach { (tabId, webView) ->
            val host = currentHostByTab[tabId] ?: SwiftShieldEngine.normalizeHost(webView.url.orEmpty())
            applyHostPermissionsToWebView(tabId, webView, host, webView.tag == INCOGNITO_TAG)
        }
    }

    private fun isAppInDarkTheme(prefs: BrowserPreferencesState): Boolean {
        val systemNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        return prefs.themeMode == ThemeMode.DARK || prefs.themeMode == ThemeMode.AMOLED ||
            (prefs.themeMode == ThemeMode.SYSTEM && systemNight)
    }

    /**
     * Whether WebViews should advertise dark color scheme (`prefers-color-scheme: dark`,
     * `UI_MODE_NIGHT_YES`, and `android:isLightTheme = false`) so dark-capable sites like
     * Google Search, YouTube, Wikipedia, and GitHub automatically render their native dark theme.
     */
    private fun shouldUseDarkWebContext(prefs: BrowserPreferencesState): Boolean {
        return isAppInDarkTheme(prefs) ||
            prefs.darkWebpageMode == DarkWebpageMode.ALWAYS ||
            prefs.forceDarkWebPages
    }

    private fun isForceDarkOverride(prefs: BrowserPreferencesState): Boolean {
        return prefs.forceDarkWebPages || prefs.darkWebpageMode == DarkWebpageMode.ALWAYS
    }

    /**
     * Whether Chromium should darken websites (either via WebSettingsCompat.setForceDark or
     * WebSettingsCompat.setAlgorithmicDarkeningAllowed).
     */
    private fun isEffectiveDarkWebPage(prefs: BrowserPreferencesState): Boolean {
        return when (prefs.darkWebpageMode) {
            DarkWebpageMode.ALWAYS -> true
            DarkWebpageMode.AUTO -> isAppInDarkTheme(prefs) || prefs.forceDarkWebPages
            DarkWebpageMode.OFF -> prefs.forceDarkWebPages
        }
    }

    private fun hasNativeWebViewDarkening(): Boolean {
        return WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING) ||
            WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)
    }

    private fun buildForceDarkInjectionScript(prefs: BrowserPreferencesState): String {
        val enabled = isEffectiveDarkWebPage(prefs)
        val overrideCss = isForceDarkOverride(prefs)
        val nativeActive = hasNativeWebViewDarkening()
        if (!enabled) {
            return RenderingOptimizerScripts.buildForceDarkScript(enabled = false)
        }
        // Always run when Force Dark override is on (to neutralize light-only color-scheme opt-outs)
        // or when the device's WebView lacks native Force Dark / Algorithmic Darkening.
        if (!overrideCss && nativeActive) {
            return RenderingOptimizerScripts.buildForceDarkScript(enabled = false)
        }
        return RenderingOptimizerScripts.buildForceDarkScript(
            enabled = true,
            overrideSiteCss = overrideCss,
            nativeDarkeningActive = nativeActive
        )
    }

    private fun buildNightConfiguration(useDark: Boolean): Configuration {
        return Configuration(context.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (useDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        }
    }

    private fun buildWebViewContext(useDark: Boolean): Context {
        val configContext = context.createConfigurationContext(buildNightConfiguration(useDark))
        val themeRes = if (useDark) R.style.Theme_Fevro_WebView_Dark else R.style.Theme_Fevro_WebView_Light
        return ContextThemeWrapper(configContext, themeRes)
    }

    private fun syncWebViewDarkContext(webView: WebView, wantDark: Boolean): Boolean {
        val bgColor = if (wantDark) 0xFF0B101B.toInt() else 0xFFFFFFFF.toInt()
        webView.setBackgroundColor(bgColor)
        val audioWebView = webView as? BackgroundAudioWebView ?: return false
        if (audioWebView.isDarkThemeContext == wantDark) return false
        audioWebView.isDarkThemeContext = wantDark
        val wrapper = audioWebView.context as? MutableContextWrapper
        if (wrapper != null) {
            wrapper.baseContext = buildWebViewContext(wantDark)
        }
        runCatching {
            audioWebView.dispatchConfigurationChanged(buildNightConfiguration(wantDark))
        }
        return true
    }

    fun refreshThemeForCurrentPreferences() {
        updatePreferences(currentPrefs)
    }

    fun updatePreferences(prefs: BrowserPreferencesState) {
        val prevDebug = currentPrefs.webViewDebuggingEnabled
        val prevDarkWebPage = isEffectiveDarkWebPage(currentPrefs)
        val prevForceDarkOverride = isForceDarkOverride(currentPrefs)
        currentPrefs = prefs
        prefsRevision++
        appliedHostPolicyKeyByTab.clear()
        rebuildCachedScripts(prefs)
        SecureDnsResolver.configure(prefs.secureDnsProvider, prefs.customDnsUrl)
        if (prevDebug != prefs.webViewDebuggingEnabled || prefs.webViewDebuggingEnabled) {
            runCatching { WebView.setWebContentsDebuggingEnabled(prefs.webViewDebuggingEnabled) }
        }
        val wantDarkContext = shouldUseDarkWebContext(prefs)
        val newDarkWebPage = isEffectiveDarkWebPage(prefs)
        val newForceDarkOverride = isForceDarkOverride(prefs)
        val forceDarkJs = cachedForceDarkJs

        // Discard standby prewarmed WebView if its theme context no longer matches
        (prewarmedWebView as? BackgroundAudioWebView)?.let { standby ->
            if (standby.isDarkThemeContext != wantDarkContext) {
                runCatching { standby.destroy() }
                prewarmedWebView = null
            }
        }

        pool.forEach { (tabId, webView) ->
            val isIncognito = webView.tag == INCOGNITO_TAG
            val tabDesktopMode = (webView.getTag(DESKTOP_TAG_KEY) as? Boolean) ?: prefs.defaultDesktopMode
            val darkContextFlipped = syncWebViewDarkContext(webView, wantDarkContext)
            applySettingsToWebView(
                webView = webView,
                prefs = prefs,
                isIncognito = isIncognito,
                isDesktopMode = tabDesktopMode,
                textZoomPercent = (webView.getTag(ZOOM_TAG_KEY) as? Int) ?: prefs.defaultTextZoomPercent
            )
            val host = currentHostByTab[tabId] ?: SwiftShieldEngine.normalizeHost(webView.url.orEmpty())
            applyHostPermissionsToWebView(tabId, webView, host, isIncognito)
            val darkSettingChanged = darkContextFlipped ||
                prevDarkWebPage != newDarkWebPage ||
                prevForceDarkOverride != newForceDarkOverride
            if (forceDarkJs.isNotEmpty() && (newDarkWebPage || darkSettingChanged)) {
                webView.evaluateJavascript(forceDarkJs, null)
            }
            val currentUrl = webView.url.orEmpty()
            if (darkSettingChanged && currentUrl.startsWith("http")) {
                webView.loadUrl(currentUrl, buildPrivacyRequestHeaders(isDesktopMode = tabDesktopMode))
            }
        }
    }

    fun resolveSafeBrowsingWarning(tabId: String, proceedAnyway: Boolean, targetUrl: String) {
        val pending = pendingSafeBrowsingResponses.remove(tabId)
        if (proceedAnyway) {
            if (targetUrl.isNotBlank()) {
                bypassedSafeBrowsingUrls.add(targetUrl)
            }
            if (pending != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                runCatching { pending.proceed(true) }
            } else if (targetUrl.isNotBlank()) {
                pool[tabId]?.loadUrl(targetUrl)
            }
        } else {
            if (pending != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                runCatching { pending.backToSafety(true) }
            } else {
                pool[tabId]?.stopLoading()
            }
        }
    }

    fun resolvePendingSitePermission(promptId: String, allow: Boolean) {
        val webEntry = pendingWebPermissionRequests.entries.firstOrNull { it.value.first == promptId }
        if (webEntry != null) {
            pendingWebPermissionRequests.remove(webEntry.key, webEntry.value)
            runCatching {
                if (allow) {
                    webEntry.value.second.grant(webEntry.value.second.resources)
                } else {
                    webEntry.value.second.deny()
                }
            }
            return
        }
        val geoEntry = pendingGeolocationCallbacks.entries.firstOrNull { it.value.first == promptId }
        if (geoEntry != null) {
            pendingGeolocationCallbacks.remove(geoEntry.key, geoEntry.value)
            runCatching {
                geoEntry.value.third.invoke(geoEntry.value.second, allow, false)
            }
        }
    }

    fun resolveFileChooser(requestId: String, uris: Array<Uri>?) {
        val entry = pendingFilePathCallbacks.entries.firstOrNull { it.value.first == requestId }
        if (entry != null) {
            pendingFilePathCallbacks.remove(entry.key, entry.value)
            runCatching { entry.value.second.onReceiveValue(uris) }
        }
    }

    fun resolveJsAlert(dialogId: String) {
        val entry = pendingJsResults.entries.firstOrNull { it.value.first == dialogId }
        if (entry != null) {
            pendingJsResults.remove(entry.key, entry.value)
            runCatching { entry.value.second.confirm() }
        }
    }

    fun resolveJsConfirm(dialogId: String, confirmed: Boolean) {
        val entry = pendingJsResults.entries.firstOrNull { it.value.first == dialogId }
        if (entry != null) {
            pendingJsResults.remove(entry.key, entry.value)
            runCatching {
                if (confirmed) entry.value.second.confirm() else entry.value.second.cancel()
            }
        }
    }

    fun resolveJsPrompt(dialogId: String, value: String?) {
        val entry = pendingJsPromptResults.entries.firstOrNull { it.value.first == dialogId }
        if (entry != null) {
            pendingJsPromptResults.remove(entry.key, entry.value)
            runCatching {
                if (value != null) entry.value.second.confirm(value) else entry.value.second.cancel()
            }
        }
    }

    fun resolveHttpAuth(dialogId: String, username: String?, password: String?) {
        val entry = pendingHttpAuthHandlers.entries.firstOrNull { it.value.first == dialogId }
        if (entry != null) {
            pendingHttpAuthHandlers.remove(entry.key, entry.value)
            runCatching {
                if (username != null && password != null) {
                    entry.value.second.proceed(username, password)
                } else {
                    entry.value.second.cancel()
                }
            }
        }
    }

    fun loadLocalHtml(tabId: String, isIncognito: Boolean, isDesktopMode: Boolean, textZoomPercent: Int, html: String) {
        val wv = getOrCreateWebView(tabId, isIncognito, isDesktopMode, textZoomPercent)
        // Sandbox untrusted local HTML files: disable script execution, inject strict CSP, and use an opaque origin
        currentHostByTab.remove(tabId)
        currentPageUrlByTab.remove(tabId)
        appliedHostPolicyKeyByTab.remove(tabId)
        wv.settings.javaScriptEnabled = false
        val sandboxedHtml = BrowserEngineGuards.wrapLocalHtmlWithCsp(html)
        wv.loadDataWithBaseURL("about:blank", sandboxedHtml, "text/html", "UTF-8", null)
    }

    private fun cancelPendingCallbacksForTab(tabId: String) {
        pendingFilePathCallbacks.remove(tabId)?.second?.let { runCatching { it.onReceiveValue(null) } }
        pendingJsResults.remove(tabId)?.second?.let { runCatching { it.cancel() } }
        pendingJsPromptResults.remove(tabId)?.second?.let { runCatching { it.cancel() } }
        pendingHttpAuthHandlers.remove(tabId)?.second?.let { runCatching { it.cancel() } }
        pendingWebPermissionRequests.remove(tabId)?.second?.let { runCatching { it.deny() } }
        pendingGeolocationCallbacks.remove(tabId)?.let { (_, origin, cb) ->
            runCatching { cb.invoke(origin, false, false) }
        }
        pendingSafeBrowsingResponses.remove(tabId)?.let { sb ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                runCatching { sb.backToSafety(false) }
            }
        }
    }

    fun controlWebMedia(tabId: String, command: BrowserMediaCommand) {
        val wv = pool[tabId] ?: return
        val pickVideoFn =
            "function pick(){var all=Array.from(document.querySelectorAll('video,audio'));" +
                "return document.querySelector('video[data-fevro-pip=\"1\"]')||" +
                "all.find(function(e){return !e.paused&&!e.ended&&e.readyState>0;})||" +
                "all.find(function(e){return e.tagName==='VIDEO'&&e.readyState>0;})||" +
                "all.find(function(e){return e.readyState>0;})||all[0];}"
        val js = when (command) {
            BrowserMediaCommand.PLAY ->
                "(function(){$pickVideoFn var m=pick();if(m){m.play().catch(function(){});}})();"
            BrowserMediaCommand.PAUSE ->
                "(function(){document.querySelectorAll('video,audio').forEach(function(e){try{e.pause();}catch(_){}});})();"
            BrowserMediaCommand.TOGGLE_PLAY_PAUSE ->
                "(function(){$pickVideoFn var m=pick();if(m){if(m.paused){m.play().catch(function(){});}else{m.pause();}}})();"
            BrowserMediaCommand.NEXT ->
                "(function(){$pickVideoFn var m=pick();if(m){var d=isFinite(m.duration)?m.duration:(m.currentTime+15);m.currentTime=Math.min(d,m.currentTime+15);}})();"
            BrowserMediaCommand.PREVIOUS ->
                "(function(){$pickVideoFn var m=pick();if(m){m.currentTime=Math.max(0,m.currentTime-15);}})();"
            BrowserMediaCommand.SEEK_FORWARD ->
                "(function(){$pickVideoFn var m=pick();if(m){var d=isFinite(m.duration)?m.duration:(m.currentTime+10);m.currentTime=Math.min(d,m.currentTime+10);}})();"
            BrowserMediaCommand.SEEK_BACKWARD ->
                "(function(){$pickVideoFn var m=pick();if(m){m.currentTime=Math.max(0,m.currentTime-10);}})();"
            BrowserMediaCommand.STOP -> {
                mediaActiveTabIds.remove(tabId)
                (wv as? BackgroundAudioWebView)?.keepPlayingInBackground = false
                "(function(){document.querySelectorAll('video,audio').forEach(function(e){try{e.pause();}catch(_){}});})();"
            }
        }
        wv.post { wv.evaluateJavascript(js, null) }
    }

    /**
     * Optimizes an active tab's WebView for Picture-in-Picture mode: keeps rendering timers alive,
     * pins the active HTML5 <video> cleanly into the floating viewport, and resumes playback if the
     * site paused during the window resize transition.
     */
    fun setPipModeForTab(tabId: String, inPip: Boolean, isNativeFullscreen: Boolean = false) {
        val wv = pool[tabId] ?: return
        wv.post {
            if (inPip) {
                (wv as? BackgroundAudioWebView)?.keepPlayingInBackground = true
                wv.onResume()
                wv.resumeTimers()
                if (!isNativeFullscreen) {
                    wv.scrollTo(0, 0)
                    wv.evaluateJavascript(ENTER_PIP_VIDEO_JS, null)
                }
            } else {
                wv.evaluateJavascript(EXIT_PIP_VIDEO_JS, null)
            }
        }
    }

    fun clearMediaStateForTab(tabId: String) {
        mediaActiveTabIds.remove(tabId)
        (pool[tabId] as? BackgroundAudioWebView)?.keepPlayingInBackground = false
    }

    fun hasActiveMediaForTab(tabId: String): Boolean = tabId in mediaActiveTabIds

    /**
     * Pre-warms a standby Chromium WebView instance on launch so first navigation feels instantaneous.
     */
    fun prewarm() {
        if (prewarmedWebView == null) {
            runCatching {
                prewarmedWebView = createRawWebView()
            }
        }
    }

    private fun scheduleStandbyPrewarm() {
        if (prewarmedWebView != null || prewarmScheduled || pool.size >= MAX_LIVE_WEBVIEWS) return
        prewarmScheduled = true
        runCatching {
            Looper.getMainLooper().queue.addIdleHandler {
                prewarmScheduled = false
                if (prewarmedWebView == null && pool.size < MAX_LIVE_WEBVIEWS) {
                    runCatching { prewarmedWebView = createRawWebView() }
                }
                false
            }
        }.onFailure {
            prewarmScheduled = false
        }
    }

    fun getOrCreateWebView(
        tabId: String,
        isIncognito: Boolean,
        isDesktopMode: Boolean,
        textZoomPercent: Int
    ): WebView {
        pool[tabId]?.let { existing ->
            touchTabLru(tabId)
            val currentDesktop = (existing.getTag(DESKTOP_TAG_KEY) as? Boolean) ?: false
            if (currentDesktop != isDesktopMode) {
                existing.setTag(DESKTOP_TAG_KEY, isDesktopMode)
                applyUserAgentAndViewport(existing, isDesktopMode)
            }
            val currentZoom = (existing.getTag(ZOOM_TAG_KEY) as? Int) ?: 100
            val clampedZoom = textZoomPercent.coerceIn(50, 200)
            if (currentZoom != clampedZoom) {
                existing.setTag(ZOOM_TAG_KEY, clampedZoom)
                existing.settings.textZoom = clampedZoom
            }
            return existing
        }

        val useIsolatedProfile = isIncognito && isMultiProfileIsolationSupported
        val webView = if (!useIsolatedProfile && prewarmedWebView != null) {
            prewarmedWebView!!.also {
                prewarmedWebView = null
                scheduleStandbyPrewarm()
            }
        } else {
            createRawWebView()
        }

        if (useIsolatedProfile) {
            // Bind to dedicated Chromium Incognito Profile BEFORE any navigation or storage access
            runCatching {
                WebViewCompat.setProfile(webView, INCOGNITO_PROFILE_NAME)
            }
        }

        webView.tag = if (isIncognito) INCOGNITO_TAG else NORMAL_TAG
        webView.setTag(DESKTOP_TAG_KEY, isDesktopMode)
        webView.setTag(ZOOM_TAG_KEY, textZoomPercent)

        applySettingsToWebView(
            webView = webView,
            prefs = currentPrefs,
            isIncognito = isIncognito,
            isDesktopMode = isDesktopMode,
            textZoomPercent = textZoomPercent
        )

        attachClients(webView, tabId, isIncognito)
        pool[tabId] = webView
        touchTabLru(tabId)
        evictOverflowTabsIfNeeded(protectedTabId = tabId)
        return webView
    }

    /**
     * Restores an LRU-evicted tab from its saved WebView state Bundle (preserving back/forward
     * history) or falls back to loading [fallbackUrl] if no saved Bundle exists.
     */
    fun restoreOrLoadTab(
        tabId: String,
        fallbackUrl: String,
        isIncognito: Boolean,
        isDesktopMode: Boolean,
        textZoomPercent: Int
    ): Boolean {
        if (pool.containsKey(tabId)) {
            touchTabLru(tabId)
            return true
        }
        val savedBundle = if (!isIncognito) savedTabStates.remove(tabId) else null
        if (savedBundle != null) {
            val webView = getOrCreateWebView(tabId, isIncognito, isDesktopMode, textZoomPercent)
            val restored = runCatching { webView.restoreState(savedBundle) }.getOrNull()
            if (restored != null && restored.size > 0) {
                val restoredUrl = restored.currentItem?.url?.takeIf { it.isNotBlank() } ?: fallbackUrl
                val host = SwiftShieldEngine.normalizeHost(restoredUrl)
                if (host.isNotBlank()) currentHostByTab[tabId] = host
                currentPageUrlByTab[tabId] = restoredUrl
                applyHostPermissionsToWebView(tabId, webView, host, isIncognito)
                return true
            }
        }
        if (fallbackUrl.isNotBlank()) {
            loadUrl(tabId, fallbackUrl, isIncognito, isDesktopMode, textZoomPercent)
        }
        return false
    }

    fun getWebView(tabId: String): WebView? = pool[tabId]

    fun loadUrl(tabId: String, url: String, isIncognito: Boolean, isDesktopMode: Boolean, textZoomPercent: Int) {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            return
        }
        val webView = getOrCreateWebView(tabId, isIncognito, isDesktopMode, textZoomPercent)

        // Apply HTTPS-First upgrade, Desktop subdomain rewrite, and tracking-parameter cleanup consistently on direct loads
        var targetUrl = BrowserEngineGuards.upgradeToHttpsIfEligible(trimmed, currentPrefs.httpsOnlyMode)
        if (isDesktopMode) {
            targetUrl = BrowserEngineGuards.rewriteUrlForDesktopMode(targetUrl, desktopEnabled = true)
        }
        val sanitized = shieldEngine.sanitizeTrackingParameters(targetUrl)
        if (sanitized.strippedCount > 0) {
            targetUrl = sanitized.cleanUrl
            listener.onTrackingParamsStripped(tabId, sanitized.strippedCount)
        }

        if (currentPrefs.safeBrowsingWarningsEnabled && targetUrl !in bypassedSafeBrowsingUrls && trimmed !in bypassedSafeBrowsingUrls) {
            val localThreat = SafeBrowsingGuard.evaluateUrl(targetUrl)
            if (localThreat != null) {
                webView.stopLoading()
                listener.onSafeBrowsingThreat(tabId, localThreat)
                return
            }
        }
        val normalizedHost = SwiftShieldEngine.normalizeHost(targetUrl)
        currentHostByTab[tabId] = normalizedHost
        desktopRewriteCountByTab.remove(tabId)
        // Restore JS policy in case this tab previously displayed a sandboxed local HTML file
        webView.settings.javaScriptEnabled = currentPrefs.javaScriptEnabled
        applyHostPermissionsToWebView(tabId, webView, normalizedHost, isIncognito)
        if (isIncognito && normalizedHost.isNotBlank()) {
            incognitoVisitedHosts.add(normalizedHost)
        }
        pageStartTimestamps[tabId] = SystemClock.elapsedRealtime()
        val headers = buildPrivacyRequestHeaders(isDesktopMode = isDesktopMode)
        if (headers.isEmpty()) {
            webView.loadUrl(targetUrl)
        } else {
            webView.loadUrl(targetUrl, headers)
        }
    }

    private fun buildPrivacyRequestHeaders(
        isDesktopMode: Boolean = false,
        bypassCache: Boolean = false
    ): Map<String, String> {
        val prefs = currentPrefs
        val selectedLang = AppLanguage.fromTag(prefs.appLanguageTag)
        val wantDark = shouldUseDarkWebContext(prefs)
        return buildMap {
            put("Sec-CH-Prefers-Color-Scheme", if (wantDark) "dark" else "light")
            if (isDesktopMode) {
                put("Sec-CH-UA-Mobile", "?0")
                put("Sec-CH-UA-Platform", "\"Linux\"")
            } else {
                put("Sec-CH-UA-Mobile", "?1")
                put("Sec-CH-UA-Platform", "\"Android\"")
            }
            if (bypassCache) {
                put("Cache-Control", "no-cache")
            }
            if (prefs.sendDoNotTrack) put("DNT", "1")
            if (prefs.sendGlobalPrivacyControl) put("Sec-GPC", "1")
            if (selectedLang != AppLanguage.SYSTEM) {
                put("Accept-Language", AppLanguage.acceptLanguageHeader(selectedLang))
            }
        }
    }

    fun syncCookiePolicyForActiveTab(isIncognito: Boolean, host: String? = null) {
        runCatching {
            val cookieOverride = host?.let { sitePermissionsByHost[it]?.cookiesPolicy }
            val isolated = isIncognito && isMultiProfileIsolationSupported
            val cm = cookieManagerFor(isIncognito)
            val accept = when {
                isIncognito && !isolated -> false
                cookieOverride == SitePermissionPolicy.BLOCK -> false
                cookieOverride == SitePermissionPolicy.ALLOW -> true
                else -> true
            }
            cm.setAcceptCookie(accept)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applyHostPermissionsToWebView(tabId: String, webView: WebView, host: String, isIncognito: Boolean) {
        val policyKey = "$prefsRevision|$isIncognito|$host"
        if (appliedHostPolicyKeyByTab[tabId] == policyKey) return
        appliedHostPolicyKeyByTab[tabId] = policyKey

        val perm = if (host.isNotBlank()) sitePermissionsByHost[host] else null
        val s = webView.settings
        s.javaScriptEnabled = when (perm?.javascriptPolicy) {
            SitePermissionPolicy.ALLOW -> true
            SitePermissionPolicy.BLOCK -> false
            else -> currentPrefs.javaScriptEnabled
        }
        s.mediaPlaybackRequiresUserGesture = when (perm?.autoplayPolicy) {
            SitePermissionPolicy.ALLOW -> false
            SitePermissionPolicy.BLOCK -> true
            else -> currentPrefs.requireUserGestureForMedia
        }
        val geoEnabled = currentPrefs.allowGeolocationGlobally && perm?.locationPolicy != SitePermissionPolicy.BLOCK
        s.setGeolocationEnabled(geoEnabled)
        syncCookiePolicyForActiveTab(isIncognito, host)
        val isolated = isIncognito && isMultiProfileIsolationSupported
        val allowThirdParty = when {
            isIncognito && !isolated -> false
            perm?.cookiesPolicy == SitePermissionPolicy.BLOCK -> false
            perm?.cookiesPolicy == SitePermissionPolicy.ALLOW -> true
            else -> !currentPrefs.blockThirdPartyCookies
        }
        runCatching {
            cookieManagerFor(isIncognito).setAcceptThirdPartyCookies(webView, allowThirdParty)
        }
    }

    fun reload(tabId: String) {
        pool[tabId]?.let {
            pageStartTimestamps[tabId] = SystemClock.elapsedRealtime()
            it.reload()
        }
    }

    fun stopLoading(tabId: String) {
        pool[tabId]?.stopLoading()
    }

    fun goBack(tabId: String): Boolean {
        val wv = pool[tabId] ?: return false
        return if (wv.canGoBack()) {
            wv.goBack()
            true
        } else {
            false
        }
    }

    fun goForward(tabId: String): Boolean {
        val wv = pool[tabId] ?: return false
        return if (wv.canGoForward()) {
            wv.goForward()
            true
        } else {
            false
        }
    }

    fun goToHistoryIndex(tabId: String, targetIndex: Int) {
        val wv = pool[tabId] ?: return
        val list = wv.copyBackForwardList()
        val steps = targetIndex - list.currentIndex
        if (steps != 0 && wv.canGoBackOrForward(steps)) {
            wv.goBackOrForward(steps)
        }
    }

    fun getTabHistory(tabId: String): List<TabHistoryEntry> {
        val wv = pool[tabId] ?: return emptyList()
        val list = wv.copyBackForwardList()
        val items = mutableListOf<TabHistoryEntry>()
        for (i in 0 until list.size) {
            val item = list.getItemAtIndex(i)
            items.add(
                TabHistoryEntry(
                    index = i,
                    title = item.title?.takeIf { it.isNotBlank() } ?: item.url.orEmpty(),
                    url = item.url.orEmpty(),
                    isCurrent = i == list.currentIndex
                )
            )
        }
        return items.reversed()
    }

    /**
     * Switches a tab between Desktop Site and Mobile Site, updating UA, Client Hints metadata,
     * viewport configuration, and rewriting mobile subdomains (e.g. m.youtube.com -> www.youtube.com)
     * before forcing a fresh load so the desktop layout takes effect immediately.
     */
    fun setDesktopMode(tabId: String, enabled: Boolean): String? {
        val wv = pool[tabId] ?: return null
        wv.setTag(DESKTOP_TAG_KEY, enabled)
        applyUserAgentAndViewport(wv, enabled)
        desktopRewriteCountByTab.remove(tabId)
        val currentUrl = wv.url?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
            ?: currentPageUrlByTab[tabId]?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
            ?: return null
        val targetUrl = BrowserEngineGuards.rewriteUrlForDesktopMode(currentUrl, desktopEnabled = enabled)
        pageStartTimestamps[tabId] = SystemClock.elapsedRealtime()
        earlyInjectedUrlByTab.remove(tabId)
        wv.stopLoading()
        wv.loadUrl(targetUrl, buildPrivacyRequestHeaders(isDesktopMode = enabled, bypassCache = true))
        return targetUrl
    }

    fun setTextZoom(tabId: String, zoomPercent: Int) {
        val wv = pool[tabId] ?: return
        val clamped = zoomPercent.coerceIn(50, 200)
        wv.setTag(ZOOM_TAG_KEY, clamped)
        wv.settings.textZoom = clamped
    }

    fun findInPage(tabId: String, query: String) {
        val wv = pool[tabId] ?: return
        if (query.isBlank()) {
            wv.clearMatches()
            listener.onFindResult(tabId, 0, 0)
        } else {
            wv.findAllAsync(query)
        }
    }

    fun findNext(tabId: String, forward: Boolean) {
        pool[tabId]?.findNext(forward)
    }

    fun clearFindMatches(tabId: String) {
        pool[tabId]?.clearMatches()
    }

    fun autofillCredentials(tabId: String, username: String, password: String, onDone: (Boolean) -> Unit = {}) {
        val wv = pool[tabId]
        if (wv == null) {
            onDone(false)
            return
        }
        wv.evaluateJavascript(
            RenderingOptimizerScripts.buildPasswordAutofillScript(username, password)
        ) { raw ->
            onDone(raw == "true")
        }
    }

    fun extractReaderArticle(tabId: String, onResult: (String?) -> Unit) {
        val wv = pool[tabId]
        if (wv == null) {
            onResult(null)
            return
        }
        wv.evaluateJavascript(RenderingOptimizerScripts.READER_EXTRACTOR_JS) { raw ->
            val unescaped = unquoteJsJson(raw)
            onResult(unescaped)
        }
    }

    fun extractPageSource(tabId: String, onResult: (String) -> Unit) {
        val wv = pool[tabId]
        if (wv == null) {
            onResult("")
            return
        }
        wv.evaluateJavascript("document.documentElement ? document.documentElement.outerHTML : ''") { raw ->
            val decoded = unquoteJsJson(raw).orEmpty()
            onResult(decoded)
        }
    }

    fun printCurrentPage(activityContext: Context, tabId: String, jobTitle: String) {
        val wv = pool[tabId] ?: return
        val printManager = activityContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = wv.createPrintDocumentAdapter(jobTitle.ifBlank { "Web Page" })
        printManager.print(
            "Browser - ${jobTitle.take(32)}",
            adapter,
            PrintAttributes.Builder().build()
        )
    }

    fun captureThumbnail(tabId: String): Bitmap? {
        val wv = pool[tabId] ?: return null
        if (wv.width <= 0 || wv.height <= 0) return null
        return runCatching {
            val targetWidth = 320
            val scale = targetWidth.toFloat() / wv.width.toFloat()
            val targetHeight = (wv.height * scale).toInt().coerceIn(240, 520)
            val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.RGB_565)
            val canvas = Canvas(bitmap)
            canvas.scale(scale, scale)
            canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
            wv.draw(canvas)
            bitmap
        }.getOrNull()
    }

    fun pauseInactiveTabs(activeTabId: String) {
        currentActiveTabId = activeTabId
        if (pool.containsKey(activeTabId)) {
            touchTabLru(activeTabId)
        }
        pool.forEach { (id, wv) ->
            if (id == activeTabId || id in mediaActiveTabIds) {
                wv.onResume()
                wv.resumeTimers()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    runCatching { wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false) }
                }
            } else {
                wv.onPause()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    runCatching { wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_WAIVED, true) }
                }
            }
        }
        evictOverflowTabsIfNeeded(protectedTabId = activeTabId)
    }

    fun destroyTab(tabId: String) {
        cancelPendingCallbacksForTab(tabId)
        savedTabStates.remove(tabId)
        synchronized(lruLock) {
            lruTabOrder.remove(tabId)
        }
        currentHostByTab.remove(tabId)
        currentPageUrlByTab.remove(tabId)
        lastPasswordSubmitAtByTab.remove(tabId)
        earlyInjectedUrlByTab.remove(tabId)
        appliedHostPolicyKeyByTab.remove(tabId)
        desktopRewriteCountByTab.remove(tabId)
        pageStartTimestamps.remove(tabId)
        mediaActiveTabIds.remove(tabId)
        pool.remove(tabId)?.let { wv ->
            pendingReaderChecks.remove(tabId)?.let { wv.removeCallbacks(it) }
            val wasIncognito = wv.tag == INCOGNITO_TAG
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.onPause()
            wv.stopLoading()
            if (wasIncognito) {
                wv.clearCache(true)
                wv.clearFormData()
                wv.clearSslPreferences()
            }
            wv.clearHistory()
            wv.destroy()
        }
    }

    fun purgeIncognitoSessionData() {
        runCatching {
            val hostsToPurge = incognitoVisitedHosts.toList()
            incognitoVisitedHosts.clear()

            if (isMultiProfileIsolationSupported) {
                // True Chromium Multi-Profile cleanup: wipe & delete the isolated Incognito profile
                val store = ProfileStore.getInstance()
                store.getProfile(INCOGNITO_PROFILE_NAME)?.let { profile ->
                    runCatching {
                        profile.cookieManager.removeAllCookies(null)
                        profile.cookieManager.flush()
                    }
                    runCatching { profile.webStorage.deleteAllData() }
                    runCatching { profile.geolocationPermissions.clearAll() }
                }
                // Only succeeds once all WebViews bound to this profile are destroyed
                runCatching { store.deleteProfile(INCOGNITO_PROFILE_NAME) }
            } else {
                // Fallback for older WebViews without MULTI_PROFILE: wipe visited origins & session cookies
                val storage = WebStorage.getInstance()
                hostsToPurge.forEach { host ->
                    storage.deleteOrigin("https://$host")
                    storage.deleteOrigin("http://$host")
                }
                CookieManager.getInstance().removeSessionCookies(null)
                CookieManager.getInstance().flush()
                @Suppress("DEPRECATION")
                WebViewDatabase.getInstance(context).clearFormData()
                WebViewDatabase.getInstance(context).clearHttpAuthUsernamePassword()
                CookieManager.getInstance().setAcceptCookie(true)
            }

            pool.values.filter { it.tag == INCOGNITO_TAG }.forEach { wv ->
                wv.clearCache(true)
                wv.clearFormData()
                wv.clearHistory()
                wv.clearSslPreferences()
            }
        }
    }

    fun clearAllBrowserCacheAndCookies(clearCookies: Boolean = true) {
        pool.values.forEach { it.clearCache(true) }
        if (clearCookies) {
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
            }
        }
    }

    fun clearSiteDataForHost(host: String) {
        if (host.isBlank()) return
        runCatching {
            WebStorage.getInstance().deleteOrigin("https://$host")
            WebStorage.getInstance().deleteOrigin("http://$host")
            CookieManager.getInstance().removeSessionCookies(null)
            CookieManager.getInstance().flush()
        }
        pool.values.forEach { wv ->
            if (wv.url?.contains(host, ignoreCase = true) == true) {
                wv.clearCache(false)
                wv.reload()
            }
        }
    }

    fun destroyAll() {
        pool.keys.toList().forEach { destroyTab(it) }
        savedTabStates.clear()
        synchronized(lruLock) {
            lruTabOrder.clear()
        }
        prewarmedWebView?.destroy()
        prewarmedWebView = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createRawWebView(): WebView {
        val useDark = shouldUseDarkWebContext(currentPrefs)
        val mutableContext = MutableContextWrapper(buildWebViewContext(useDark))
        return BackgroundAudioWebView(mutableContext, initialDarkTheme = useDark).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(if (useDark) 0xFF0B101B.toInt() else 0xFFFFFFFF.toInt())
            // Rely on activity hardware acceleration (LAYER_TYPE_NONE) so Android cleanly falls back on virtualized GPUs
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }
            isFocusable = true
            isFocusableInTouchMode = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applySettingsToWebView(
        webView: WebView,
        prefs: BrowserPreferencesState,
        isIncognito: Boolean,
        isDesktopMode: Boolean,
        textZoomPercent: Int
    ) {
        val s = webView.settings
        s.javaScriptEnabled = prefs.javaScriptEnabled
        s.javaScriptCanOpenWindowsAutomatically = false
        s.setSupportMultipleWindows(true)
        // Strict WebView security lockdown: block local filesystem & content provider access
        s.allowFileAccess = false
        s.allowContentAccess = false
        @Suppress("DEPRECATION")
        s.allowFileAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        s.allowUniversalAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        s.saveFormData = !isIncognito && prefs.saveFormAutofill
        s.setGeolocationEnabled(prefs.allowGeolocationGlobally)

        // True Multi-Profile Incognito isolates DOM storage & cookies inside its own profile;
        // on older WebViews without MULTI_PROFILE, strictly disable DOM storage in Incognito.
        val isolatedIncognito = isIncognito && isMultiProfileIsolationSupported
        s.domStorageEnabled = (!isIncognito || isolatedIncognito) && prefs.domStorageEnabled
        @Suppress("DEPRECATION")
        s.databaseEnabled = (!isIncognito || isolatedIncognito) && prefs.domStorageEnabled
        s.cacheMode = when {
            isIncognito -> WebSettings.LOAD_NO_CACHE
            prefs.webCacheMode == WebCacheMode.PREFER_CACHE -> WebSettings.LOAD_CACHE_ELSE_NETWORK
            prefs.webCacheMode == WebCacheMode.NO_CACHE -> WebSettings.LOAD_NO_CACHE
            else -> WebSettings.LOAD_DEFAULT
        }
        val allowZoom = prefs.supportPinchZoom || prefs.forceEnableZoom
        s.builtInZoomControls = allowZoom
        s.displayZoomControls = false
        s.setSupportZoom(allowZoom)
        s.textZoom = textZoomPercent.coerceIn(50, 200)
        s.mixedContentMode = when (prefs.mixedContentPolicy) {
            MixedContentPolicy.NEVER_ALLOW -> WebSettings.MIXED_CONTENT_NEVER_ALLOW
            MixedContentPolicy.COMPATIBILITY -> WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            MixedContentPolicy.ALWAYS_ALLOW -> WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        }
        s.mediaPlaybackRequiresUserGesture = prefs.requireUserGestureForMedia

        // Image loading policy for speed / data saving
        when (prefs.imageLoadingPolicy) {
            ImageLoadingPolicy.ALWAYS, ImageLoadingPolicy.LAZY_OPTIMIZED -> {
                s.loadsImagesAutomatically = true
                s.blockNetworkImage = false
            }
            ImageLoadingPolicy.BLOCK_IMAGES -> {
                s.loadsImagesAutomatically = false
                s.blockNetworkImage = true
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            s.safeBrowsingEnabled = prefs.safeBrowsingWarningsEnabled
        }
        syncWebViewDarkContext(webView, shouldUseDarkWebContext(prefs))
        val forceDarkOverride = isForceDarkOverride(prefs)
        val darkWebEnabled = isEffectiveDarkWebPage(prefs)
        // Explicit WebSettingsCompat.setForceDark + strategy to force websites into dark theme regardless of site CSS
        if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            runCatching {
                @Suppress("DEPRECATION")
                val mode = if (forceDarkOverride || darkWebEnabled) {
                    WebSettingsCompat.FORCE_DARK_ON
                } else {
                    WebSettingsCompat.FORCE_DARK_OFF
                }
                @Suppress("DEPRECATION")
                WebSettingsCompat.setForceDark(s, mode)
            }
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK_STRATEGY)) {
            runCatching {
                @Suppress("DEPRECATION")
                val strategy = if (forceDarkOverride) {
                    WebSettingsCompat.DARK_STRATEGY_USER_AGENT_DARKENING_ONLY
                } else {
                    WebSettingsCompat.DARK_STRATEGY_PREFER_WEB_THEME_OVER_USER_AGENT_DARKENING
                }
                @Suppress("DEPRECATION")
                WebSettingsCompat.setForceDarkStrategy(s, strategy)
            }
        }
        // Pair with Jetpack WebKit algorithmic darkening for Android 13+ (API 33+)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            runCatching {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(s, darkWebEnabled)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            s.offscreenPreRaster = true
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.OFF_SCREEN_PRERASTER)) {
            runCatching { WebSettingsCompat.setOffscreenPreRaster(s, true) }
        }
        // Use LAYER_TYPE_NONE when hardware acceleration is enabled so Activity's GPU pipeline
        // composites WebView tiles and HTML5 video surfaces directly without an extra FBO copy.
        webView.setLayerType(
            if (prefs.hardwareAcceleration) View.LAYER_TYPE_NONE else View.LAYER_TYPE_SOFTWARE,
            null
        )

        val cm = cookieManagerFor(isIncognito)
        cm.setAcceptCookie(!isIncognito || isolatedIncognito)
        cm.setAcceptThirdPartyCookies(
            webView,
            (!isIncognito || isolatedIncognito) && !prefs.blockThirdPartyCookies
        )

        applyUserAgentAndViewport(webView, isDesktopMode)
    }

    private fun applyUserAgentAndViewport(webView: WebView, isDesktopMode: Boolean) {
        val s = webView.settings
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        s.userAgentString = if (isDesktopMode) resolvedDesktopUserAgent else resolvedMobileUserAgent
        if (!isDesktopMode) {
            webView.setInitialScale(0)
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
            runCatching {
                val metadata = if (isDesktopMode) {
                    UserAgentMetadata.Builder()
                        .setMobile(false)
                        .setPlatform("Linux")
                        .setPlatformVersion("6.6.0")
                        .setArchitecture("x86")
                        .setBitness(64)
                        .setModel("")
                        .setFullVersion(chromiumFullVersion)
                        .build()
                } else {
                    UserAgentMetadata.Builder()
                        .setMobile(true)
                        .setPlatform("Android")
                        .setPlatformVersion(Build.VERSION.RELEASE ?: "15")
                        .setModel(Build.MODEL ?: "")
                        .setFullVersion(chromiumFullVersion)
                        .build()
                }
                WebSettingsCompat.setUserAgentMetadata(s, metadata)
            }
        }
    }

    private fun attachClients(webView: WebView, tabId: String, isIncognito: Boolean) {
        // Main-frame-only scoped native messaging channel via AndroidX WebKit WebMessageListener
        // (prevents third-party iframes or ad frames from spoofing credentials, media, or shield events)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            runCatching {
                WebViewCompat.addWebMessageListener(
                    webView,
                    NATIVE_MESSAGE_CHANNEL,
                    setOf("*")
                ) { view, message, sourceOrigin, isMainFrame, _ ->
                    // Strictly reject all messages originating from subframes/iframes
                    if (!isMainFrame) return@addWebMessageListener
                    val payload = message.data ?: return@addWebMessageListener
                    val json = runCatching { JSONObject(payload) }.getOrNull() ?: return@addWebMessageListener
                    val originScheme = sourceOrigin.scheme?.lowercase().orEmpty()
                    val originHost = SwiftShieldEngine.normalizeHost(sourceOrigin.toString())
                    if (originScheme !in setOf("http", "https") || originHost.isBlank() || originHost == "local-file.invalid") {
                        return@addWebMessageListener
                    }

                    when (json.optString("type")) {
                        "password_form" -> {
                            if (isIncognito || originScheme != "https") return@addWebMessageListener
                            val verifiedSourceOrigin = canonicalHttpsOrigin(sourceOrigin) ?: return@addWebMessageListener
                            // Never trust JSON-supplied url; validate sourceOrigin on UI thread against the real WebView URL
                            view.post {
                                val realUrl = view.url?.takeIf { it.startsWith("https://", ignoreCase = true) }
                                    ?: return@post
                                val realOrigin = canonicalHttpsOrigin(runCatching { Uri.parse(realUrl) }.getOrNull())
                                    ?: return@post
                                if (realOrigin != verifiedSourceOrigin) return@post
                                val trackedUrl = currentPageUrlByTab[tabId]
                                if (!trackedUrl.isNullOrBlank()) {
                                    val trackedOrigin = canonicalHttpsOrigin(runCatching { Uri.parse(trackedUrl) }.getOrNull())
                                    if (trackedOrigin != null && trackedOrigin != verifiedSourceOrigin) return@post
                                }
                                listener.onLoginFormDetected(tabId, realUrl)
                            }
                        }
                        "password_submit" -> {
                            if (isIncognito || originScheme != "https") return@addWebMessageListener
                            val verifiedSourceOrigin = canonicalHttpsOrigin(sourceOrigin) ?: return@addWebMessageListener
                            val safePass = json.optString("password").take(512)
                            val safeUser = json.optString("username").trim().take(256)
                            if (safePass.length < 2) return@addWebMessageListener
                            val now = SystemClock.elapsedRealtime()
                            val prevPrompt = lastPasswordSubmitAtByTab[tabId] ?: 0L
                            if (now - prevPrompt < 2000L) return@addWebMessageListener
                            lastPasswordSubmitAtByTab[tabId] = now
                            // Never trust JSON-supplied url; always bind credentials strictly to the real verified WebView URL
                            view.post {
                                val realUrl = view.url?.takeIf { it.startsWith("https://", ignoreCase = true) }
                                    ?: return@post
                                val realOrigin = canonicalHttpsOrigin(runCatching { Uri.parse(realUrl) }.getOrNull())
                                    ?: return@post
                                if (realOrigin != verifiedSourceOrigin) return@post
                                val trackedUrl = currentPageUrlByTab[tabId]
                                if (!trackedUrl.isNullOrBlank()) {
                                    val trackedOrigin = canonicalHttpsOrigin(runCatching { Uri.parse(trackedUrl) }.getOrNull())
                                    if (trackedOrigin != null && trackedOrigin != verifiedSourceOrigin) return@post
                                }
                                listener.onLoginCredentialsCaptured(
                                    tabId = tabId,
                                    originUrl = realUrl,
                                    username = safeUser,
                                    password = safePass
                                )
                            }
                        }
                        "ad_blocked" -> {
                            val safeSource = json.optString("source").take(64).ifBlank { "script-ad" }
                            view.post {
                                listener.onTrackerBlocked(tabId, "shield://$safeSource")
                            }
                        }
                        "media_state" -> {
                            val safeState = json.optString("state").lowercase()
                            val safeTitle = json.optString("title").take(120)
                            val safeSub = json.optString("subtitle").take(80)
                            val isVideo = json.optBoolean("isVideo", false)
                            val videoWidth = json.optInt("videoWidth", 0).coerceAtLeast(0)
                            val videoHeight = json.optInt("videoHeight", 0).coerceAtLeast(0)
                            view.post {
                                val isPlaying = safeState == "playing"
                                val isEnded = safeState == "ended"
                                if (isPlaying) {
                                    mediaActiveTabIds.add(tabId)
                                    (view as? BackgroundAudioWebView)?.keepPlayingInBackground = true
                                } else if (isEnded) {
                                    mediaActiveTabIds.remove(tabId)
                                    (view as? BackgroundAudioWebView)?.keepPlayingInBackground = false
                                }
                                listener.onWebMediaStateChanged(
                                    tabId = tabId,
                                    isPlaying = isPlaying,
                                    isEnded = isEnded,
                                    title = safeTitle,
                                    subtitle = safeSub,
                                    isVideo = isVideo,
                                    videoWidth = videoWidth,
                                    videoHeight = videoHeight
                                )
                            }
                        }
                    }
                }
            }
        }

        webView.setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
            if (isDoneCounting) {
                listener.onFindResult(tabId, activeMatchOrdinal, numberOfMatches)
            }
        }

        var lastScrollY = 0
        webView.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            val delta = scrollY - lastScrollY
            if (delta > 20 && scrollY > 64) {
                listener.onScrollDirectionChanged(true)
                lastScrollY = scrollY
            } else if (delta < -16 || scrollY <= 20) {
                listener.onScrollDirectionChanged(false)
                lastScrollY = scrollY
            }
        }

        webView.setOnLongClickListener {
            val hit = webView.hitTestResult
            val extra = hit.extra
            if (!extra.isNullOrBlank()) {
                when (hit.type) {
                    WebView.HitTestResult.SRC_ANCHOR_TYPE,
                    WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                        listener.onContextMenuRequested(ContextMenuPayload(url = extra, isImage = false))
                        return@setOnLongClickListener true
                    }
                    WebView.HitTestResult.IMAGE_TYPE -> {
                        listener.onContextMenuRequested(ContextMenuPayload(url = extra, isImage = true))
                        return@setOnLongClickListener true
                    }
                }
            }
            false
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            listener.onDownloadRequested(url, userAgent, contentDisposition, mimeType)
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                listener.onProgressChanged(tabId, newProgress)
                // Early single-pass DOM injection once initial document begins parsing
                val activeUrl = view?.url
                if (newProgress >= 15 && !activeUrl.isNullOrBlank() && activeUrl.startsWith("http")) {
                    if (earlyInjectedUrlByTab[tabId] != activeUrl) {
                        earlyInjectedUrlByTab[tabId] = activeUrl
                        injectEarlyScripts(view, tabId, activeUrl)
                    }
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    listener.onTitleChanged(tabId, title)
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message?
            ): Boolean {
                val pageHost = currentHostByTab[tabId]
                val popupOverride = pageHost?.let { sitePermissionsByHost[it]?.popupsPolicy }
                val blockPopups = when (popupOverride) {
                    SitePermissionPolicy.ALLOW -> false
                    SitePermissionPolicy.BLOCK -> true
                    else -> currentPrefs.shieldEnabledGlobally &&
                        currentPrefs.blockPopupsAndRedirects &&
                        shieldEngine.isSiteProtected(pageHost)
                }

                // Always block background / non-user-gesture scripted popups when popup blocker is active
                if (blockPopups && !isUserGesture) {
                    listener.onPopupOrRedirectBlocked(tabId, view?.url.orEmpty())
                    return false
                }

                val targetUrl = view?.hitTestResult?.extra
                if (!targetUrl.isNullOrBlank() && (targetUrl.startsWith("http://", true) || targetUrl.startsWith("https://", true))) {
                    handleNewWindowUrl(tabId, targetUrl, pageHost, blockPopups, isIncognito)
                    return false
                }

                // Support user-tapped target="_blank" nested links & window.open() safely via a locked-down ephemeral transport WebView
                val transport = resultMsg?.obj as? WebView.WebViewTransport
                if (isUserGesture && transport != null) {
                    val tempWebView = WebView(context).apply {
                        settings.javaScriptEnabled = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.domStorageEnabled = false
                    }
                    var consumed = false
                    val cleanup = Runnable {
                        if (!consumed) {
                            consumed = true
                            runCatching {
                                tempWebView.stopLoading()
                                tempWebView.destroy()
                            }
                        }
                    }
                    tempWebView.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(v: WebView?, req: WebResourceRequest?): Boolean {
                            val destUrl = req?.url?.toString().orEmpty()
                            if (!consumed) {
                                consumed = true
                                tempWebView.removeCallbacks(cleanup)
                                if (destUrl.startsWith("http://", true) || destUrl.startsWith("https://", true)) {
                                    handleNewWindowUrl(tabId, destUrl, pageHost, blockPopups, isIncognito)
                                }
                                v?.post { runCatching { v.destroy() } }
                            }
                            return true
                        }
                    }
                    tempWebView.postDelayed(cleanup, 3000L)
                    transport.webView = tempWebView
                    resultMsg.sendToTarget()
                    return true
                }

                if (blockPopups) {
                    listener.onPopupOrRedirectBlocked(tabId, view?.url.orEmpty())
                }
                return false
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                val req = request ?: return
                val host = SwiftShieldEngine.normalizeHost(req.origin?.toString() ?: webView.url.orEmpty())
                val sitePerm = sitePermissionsByHost[host]
                val resources = req.resources.toSet()
                val wantsCamera = PermissionRequest.RESOURCE_VIDEO_CAPTURE in resources
                val wantsMic = PermissionRequest.RESOURCE_AUDIO_CAPTURE in resources

                val kinds = buildList {
                    if (wantsCamera) add(SitePermissionKind.CAMERA)
                    if (wantsMic) add(SitePermissionKind.MICROPHONE)
                }

                if (kinds.isEmpty()) {
                    // Non-hardware resources (e.g., EME/protected media)
                    if (resources.contains(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID)) {
                        req.grant(arrayOf(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID))
                    } else {
                        req.deny()
                    }
                    return
                }

                val anyBlocked = (wantsCamera && sitePerm?.cameraPolicy == SitePermissionPolicy.BLOCK) ||
                    (wantsMic && sitePerm?.microphonePolicy == SitePermissionPolicy.BLOCK)
                if (anyBlocked) {
                    req.deny()
                    return
                }

                val allAllowed = (!wantsCamera || sitePerm?.cameraPolicy == SitePermissionPolicy.ALLOW) &&
                    (!wantsMic || sitePerm?.microphonePolicy == SitePermissionPolicy.ALLOW)
                if (allAllowed) {
                    req.grant(req.resources)
                    return
                }

                pendingWebPermissionRequests.remove(tabId)?.second?.let { runCatching { it.deny() } }
                val promptId = java.util.UUID.randomUUID().toString()
                pendingWebPermissionRequests[tabId] = promptId to req
                listener.onSitePermissionPromptRequested(
                    PendingSitePermissionPrompt(
                        id = promptId,
                        host = host.ifBlank { "This website" },
                        requestedKinds = kinds
                    )
                )
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                val cb = callback ?: return
                val safeOrigin = origin.orEmpty()
                if (!currentPrefs.allowGeolocationGlobally) {
                    cb.invoke(safeOrigin, false, false)
                    return
                }
                val host = SwiftShieldEngine.normalizeHost(safeOrigin.ifBlank { webView.url.orEmpty() })
                when (sitePermissionsByHost[host]?.locationPolicy) {
                    SitePermissionPolicy.BLOCK -> cb.invoke(safeOrigin, false, false)
                    SitePermissionPolicy.ALLOW -> cb.invoke(safeOrigin, true, false)
                    else -> {
                        pendingGeolocationCallbacks.remove(tabId)?.let { (_, oldOrigin, oldCb) ->
                            runCatching { oldCb.invoke(oldOrigin, false, false) }
                        }
                        val promptId = java.util.UUID.randomUUID().toString()
                        pendingGeolocationCallbacks[tabId] = Triple(promptId, safeOrigin, cb)
                        listener.onSitePermissionPromptRequested(
                            PendingSitePermissionPrompt(
                                id = promptId,
                                host = host.ifBlank { "This website" },
                                requestedKinds = listOf(SitePermissionKind.LOCATION)
                            )
                        )
                    }
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                val callback = filePathCallback ?: return false
                // Cancel any previous unfinished chooser on this tab so HTML <input type="file"> never locks up
                pendingFilePathCallbacks.remove(tabId)?.second?.let { stale ->
                    runCatching { stale.onReceiveValue(null) }
                }
                val requestId = java.util.UUID.randomUUID().toString()
                pendingFilePathCallbacks[tabId] = requestId to callback
                val rawTypes = fileChooserParams?.acceptTypes
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    .orEmpty()
                val allowMultiple = fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                val isCaptureEnabled = fileChooserParams?.isCaptureEnabled == true
                val title = fileChooserParams?.title?.toString().orEmpty()
                listener.onFileChooserRequested(
                    PendingFileChooserRequest(
                        id = requestId,
                        acceptTypes = rawTypes,
                        allowMultiple = allowMultiple,
                        isCaptureEnabled = isCaptureEnabled,
                        title = title
                    )
                )
                return true
            }

            override fun onJsAlert(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                val res = result ?: return false
                pendingJsResults.remove(tabId)?.second?.let { runCatching { it.cancel() } }
                val id = java.util.UUID.randomUUID().toString()
                pendingJsResults[tabId] = id to res
                val host = SwiftShieldEngine.normalizeHost(url ?: view?.url.orEmpty())
                listener.onWebDialogRequested(
                    PendingWebDialog.JsAlert(
                        id = id,
                        host = host,
                        message = message.orEmpty()
                    )
                )
                return true
            }

            override fun onJsConfirm(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                val res = result ?: return false
                pendingJsResults.remove(tabId)?.second?.let { runCatching { it.cancel() } }
                val id = java.util.UUID.randomUUID().toString()
                pendingJsResults[tabId] = id to res
                val host = SwiftShieldEngine.normalizeHost(url ?: view?.url.orEmpty())
                listener.onWebDialogRequested(
                    PendingWebDialog.JsConfirm(
                        id = id,
                        host = host,
                        message = message.orEmpty()
                    )
                )
                return true
            }

            override fun onJsPrompt(
                view: WebView?,
                url: String?,
                message: String?,
                defaultValue: String?,
                result: JsPromptResult?
            ): Boolean {
                val res = result ?: return false
                pendingJsPromptResults.remove(tabId)?.second?.let { runCatching { it.cancel() } }
                val id = java.util.UUID.randomUUID().toString()
                pendingJsPromptResults[tabId] = id to res
                val host = SwiftShieldEngine.normalizeHost(url ?: view?.url.orEmpty())
                listener.onWebDialogRequested(
                    PendingWebDialog.JsPrompt(
                        id = id,
                        host = host,
                        message = message.orEmpty(),
                        defaultValue = defaultValue.orEmpty()
                    )
                )
                return true
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    listener.onFullscreenShow(view, callback)
                }
            }

            override fun onHideCustomView() {
                listener.onFullscreenHide()
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                val rawUrl = uri.toString()
                val scheme = uri.scheme?.lowercase().orEmpty()
                // Always block dangerous internal/script schemes
                if (BrowserEngineGuards.isBlockedNavigationScheme(scheme)) {
                    return true
                }
                if (scheme != "http" && scheme != "https") {
                    // Require an explicit user tap gesture before launching external apps (prevents silent drive-by intent hijacks)
                    if (currentPrefs.openLinksInExternalApps &&
                        request.hasGesture() &&
                        BrowserEngineGuards.isAllowedExternalAppScheme(scheme)
                    ) {
                        var fallbackUrl: String? = null
                        val launched = runCatching {
                            val externalIntent = if (scheme == "intent") {
                                val parsed = Intent.parseUri(rawUrl, Intent.URI_INTENT_SCHEME)
                                fallbackUrl = parsed.getStringExtra("browser_fallback_url")
                                // Only allow browsable VIEW intents targeting external apps (never self or internal components)
                                if (parsed.action != null && parsed.action != Intent.ACTION_VIEW) {
                                    return@runCatching false
                                }
                                val embeddedScheme = parsed.data?.scheme?.lowercase().orEmpty()
                                if (embeddedScheme.isNotEmpty() && BrowserEngineGuards.isBlockedNavigationScheme(embeddedScheme)) {
                                    return@runCatching false
                                }
                                if (parsed.`package`?.equals(context.packageName, ignoreCase = true) == true) {
                                    return@runCatching false
                                }
                                parsed.apply {
                                    action = Intent.ACTION_VIEW
                                    addCategory(Intent.CATEGORY_BROWSABLE)
                                    component = null
                                    selector = null
                                    clipData = null
                                    flags = flags and (
                                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                                            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
                                        ).inv()
                                }
                            } else {
                                Intent(Intent.ACTION_VIEW, uri).apply {
                                    addCategory(Intent.CATEGORY_BROWSABLE)
                                    clipData = null
                                }
                            }
                            externalIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(externalIntent)
                            true
                        }.getOrDefault(false)

                        // Safely fall back to browser_fallback_url if external app is not installed
                        val safeFallback = fallbackUrl?.trim()
                        if (!launched && !safeFallback.isNullOrBlank() &&
                            (safeFallback.startsWith("http://", true) || safeFallback.startsWith("https://", true))
                        ) {
                            val threat = if (currentPrefs.safeBrowsingWarningsEnabled) SafeBrowsingGuard.evaluateUrl(safeFallback) else null
                            if (threat != null) {
                                listener.onSafeBrowsingThreat(tabId, threat)
                            } else {
                                val isDesk = (view?.getTag(DESKTOP_TAG_KEY) as? Boolean) ?: false
                                view?.loadUrl(safeFallback, buildPrivacyRequestHeaders(isDesktopMode = isDesk))
                            }
                        }
                    }
                    return true
                }

                if (request.isForMainFrame) {
                    val isDesktopMode = (view?.getTag(DESKTOP_TAG_KEY) as? Boolean) ?: false
                    if (currentPrefs.safeBrowsingWarningsEnabled && rawUrl !in bypassedSafeBrowsingUrls) {
                        val localThreat = SafeBrowsingGuard.evaluateUrl(rawUrl)
                        if (localThreat != null) {
                            view?.stopLoading()
                            listener.onSafeBrowsingThreat(tabId, localThreat)
                            return true
                        }
                    }

                    val pageHost = currentHostByTab[tabId]
                    val destHost = SwiftShieldEngine.normalizeHost(rawUrl)
                    if (view != null && destHost.isNotBlank()) {
                        applyHostPermissionsToWebView(tabId, view, destHost, isIncognito)
                    }
                    if (isIncognito && destHost.isNotBlank()) {
                        incognitoVisitedHosts.add(destHost)
                    }
                    // Block popunder / ad-redirect hijacks on protected sites (respecting per-site popup override)
                    val popupOverride = pageHost?.let { sitePermissionsByHost[it]?.popupsPolicy }
                    val shouldCheckPopups = popupOverride != SitePermissionPolicy.ALLOW
                    if (shouldCheckPopups && shieldEngine.isPopupOrAdRedirect(rawUrl, pageHost)) {
                        listener.onPopupOrRedirectBlocked(tabId, rawUrl)
                        return true
                    }

                    // Upgrade public HTTP -> HTTPS when HTTPS-First is enabled (preserve local LAN/router IPs)
                    var nextUrl = BrowserEngineGuards.upgradeToHttpsIfEligible(rawUrl, currentPrefs.httpsOnlyMode)

                    // Prevent sites from silently bouncing Desktop Mode back to mobile subdomains (with loop guard)
                    if (isDesktopMode && BrowserEngineGuards.isMobileSubdomainHost(destHost)) {
                        val prev = desktopRewriteCountByTab[tabId]
                        val attempts = if (prev != null && prev.first == destHost) prev.second else 0
                        if (attempts < 2) {
                            val rewritten = BrowserEngineGuards.rewriteUrlForDesktopMode(nextUrl, desktopEnabled = true)
                            if (rewritten != nextUrl) {
                                desktopRewriteCountByTab[tabId] = destHost to (attempts + 1)
                                nextUrl = rewritten
                            }
                        }
                    }

                    // Strip tracking query parameters (utm_*, fbclid, gclid, etc.)
                    val sanitized = shieldEngine.sanitizeTrackingParameters(nextUrl)
                    if (sanitized.strippedCount > 0) {
                        nextUrl = sanitized.cleanUrl
                        listener.onTrackingParamsStripped(tabId, sanitized.strippedCount)
                    }

                    if (nextUrl != rawUrl) {
                        val headers = buildPrivacyRequestHeaders(isDesktopMode = isDesktopMode)
                        if (headers.isEmpty()) {
                            view?.loadUrl(nextUrl)
                        } else {
                            view?.loadUrl(nextUrl, headers)
                        }
                        return true
                    }
                }
                return false
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val req = request ?: return null
                val uri = req.url ?: return null
                if (!req.isForMainFrame && BrowserEngineGuards.isBlockedSubresourceScheme(uri.scheme)) {
                    return shieldEngine.emptyForbiddenResponse()
                }
                if (req.isForMainFrame) return null
                val pageHost = currentHostByTab[tabId]
                if (shieldEngine.shouldBlock(uri, pageHost, pageHostAlreadyNormalized = true)) {
                    listener.onTrackerBlocked(tabId, uri.toString())
                    return shieldEngine.emptyBlockedResponse(uri)
                }
                return null
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (!url.isNullOrBlank()) {
                    pendingReaderChecks.remove(tabId)?.let { view?.removeCallbacks(it) }
                    val normalized = SwiftShieldEngine.normalizeHost(url)
                    currentHostByTab[tabId] = normalized
                    currentPageUrlByTab[tabId] = url
                    if (view != null) {
                        applyHostPermissionsToWebView(tabId, view, normalized, isIncognito)
                    }
                    earlyInjectedUrlByTab.remove(tabId)
                    pageStartTimestamps[tabId] = SystemClock.elapsedRealtime()
                    listener.onPageStarted(tabId, url)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val finalUrl = url.orEmpty()
                if (finalUrl.isNotBlank()) {
                    currentPageUrlByTab[tabId] = finalUrl
                    val norm = SwiftShieldEngine.normalizeHost(finalUrl)
                    if (norm.isNotBlank()) currentHostByTab[tabId] = norm
                }
                val startTime = pageStartTimestamps.remove(tabId)
                val loadTimeMs = startTime?.let { (SystemClock.elapsedRealtime() - it).coerceAtLeast(1L) }

                // Batch page-load JS injections into ONE V8 IPC call for faster page finish & lower jank
                if (view != null && finalUrl.startsWith("http")) {
                    val prefs = currentPrefs
                    val isDesktopMode = (view.getTag(DESKTOP_TAG_KEY) as? Boolean) ?: false
                    val alreadyInjectedEarly = earlyInjectedUrlByTab[tabId] == finalUrl
                    val pageHost = currentHostByTab[tabId] ?: SwiftShieldEngine.normalizeHost(finalUrl)
                    val siteProtected = prefs.shieldEnabledGlobally && shieldEngine.isSiteProtected(pageHost)

                    val batchedJs = buildString(2048) {
                        if (isDesktopMode) {
                            append(RenderingOptimizerScripts.DESKTOP_MODE_JS)
                            append('\n')
                        }
                        if (!alreadyInjectedEarly && siteProtected) {
                            if (SwiftShieldEngine.isYouTubeHost(pageHost) && cachedYouTubeShieldJs.isNotEmpty()) {
                                append(cachedYouTubeShieldJs)
                                append('\n')
                            }
                            if (cachedCosmeticShieldJs.isNotEmpty()) {
                                append(cachedCosmeticShieldJs)
                                append('\n')
                            }
                        }
                        if (cachedPerformanceJs.isNotEmpty()) {
                            append(cachedPerformanceJs)
                            append('\n')
                        }
                        if (isEffectiveDarkWebPage(prefs) && cachedForceDarkJs.isNotEmpty()) {
                            append(cachedForceDarkJs)
                            append('\n')
                        }
                        append(MEDIA_OBSERVER_JS)
                        append('\n')
                        if (cachedPrivacyHardeningJs.isNotEmpty()) {
                            append(cachedPrivacyHardeningJs)
                            append('\n')
                        }
                        if (prefs.forceEnableZoom && !isDesktopMode) {
                            append(FORCE_ENABLE_ZOOM_JS)
                            append('\n')
                        }
                        if (prefs.sendDoNotTrack || prefs.sendGlobalPrivacyControl) {
                            append("(function(){try{")
                            if (prefs.sendDoNotTrack) {
                                append("Object.defineProperty(navigator,'doNotTrack',{get:function(){return '1';},configurable:true});")
                            }
                            if (prefs.sendGlobalPrivacyControl) {
                                append("Object.defineProperty(navigator,'globalPrivacyControl',{get:function(){return true;},configurable:true});")
                            }
                            append("}catch(e){}})();\n")
                        }
                        if (prefs.passwordManagerEnabled && !isIncognito && finalUrl.startsWith("https://", ignoreCase = true)) {
                            append(RenderingOptimizerScripts.PASSWORD_FORM_OBSERVER_JS)
                            append('\n')
                        }
                    }
                    if (batchedJs.isNotEmpty()) {
                        view.evaluateJavascript(batchedJs, null)
                    }

                    // Defer Reader Mode probe until after initial paint settles, and skip non-article web apps entirely
                    pendingReaderChecks.remove(tabId)?.let { view.removeCallbacks(it) }
                    if (isNonArticleWebApp(pageHost, finalUrl)) {
                        listener.onReaderEligibilityDetected(tabId, false)
                    } else {
                        val readerProbe = Runnable {
                            pendingReaderChecks.remove(tabId)
                            if (pool[tabId] === view && currentPageUrlByTab[tabId] == finalUrl) {
                                view.evaluateJavascript(RenderingOptimizerScripts.READER_ARTICLE_DETECT_JS) { raw ->
                                    listener.onReaderEligibilityDetected(tabId, raw == "true")
                                }
                            }
                        }
                        pendingReaderChecks[tabId] = readerProbe
                        view.postDelayed(readerProbe, 220L)
                    }
                }

                listener.onPageFinished(
                    tabId = tabId,
                    url = finalUrl,
                    title = view?.title?.takeIf { it.isNotBlank() } ?: finalUrl,
                    loadTimeMs = loadTimeMs,
                    canGoBack = view?.canGoBack() ?: false,
                    canGoForward = view?.canGoForward() ?: false
                )
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    val code = error?.errorCode ?: 0
                    val desc = error?.description?.toString()?.takeIf { it.isNotBlank() }
                        ?: "Unable to reach this page"
                    listener.onPageError(tabId, desc, code)
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                // Fail-closed SSL certificate handling: NEVER call handler.proceed() on invalid certs
                handler?.cancel()
                val failingUrl = error?.url ?: view?.url.orEmpty()
                val reason = when (error?.primaryError) {
                    SslError.SSL_EXPIRED -> "This site's SSL security certificate has expired."
                    SslError.SSL_IDMISMATCH -> "The security certificate does not match this website's domain name."
                    SslError.SSL_UNTRUSTED -> "The certificate authority for this site is not trusted."
                    SslError.SSL_NOTYETVALID -> "This site's security certificate is not yet valid."
                    SslError.SSL_DATE_INVALID -> "The security certificate date is invalid."
                    else -> "This website presented an invalid or unsafe SSL/TLS certificate."
                }
                listener.onSslCertificateError(tabId, failingUrl, reason)
            }

            override fun onSafeBrowsingHit(
                view: WebView?,
                request: WebResourceRequest?,
                threatType: Int,
                callback: SafeBrowsingResponse?
            ) {
                val targetUrl = request?.url?.toString().orEmpty()
                if (!currentPrefs.safeBrowsingWarningsEnabled || targetUrl in bypassedSafeBrowsingUrls) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        callback?.proceed(false)
                    }
                    return
                }
                // Hold the SafeBrowsingResponse so Fevro's full-screen warning screen controls Back to Safety vs Advanced Proceed
                if (callback != null) {
                    pendingSafeBrowsingResponses[tabId] = callback
                }
                val threat = SafeBrowsingGuard.fromWebViewThreat(targetUrl, threatType)
                listener.onSafeBrowsingThreat(tabId, threat)
            }

            override fun onReceivedHttpAuthRequest(
                view: WebView?,
                handler: HttpAuthHandler?,
                host: String?,
                realm: String?
            ) {
                val authHandler = handler ?: return
                val currentUrl = view?.url.orEmpty()
                val safeHost = host.orEmpty()
                // Refuse cleartext HTTP Basic Auth on public networks to prevent credential interception
                val isHttps = currentUrl.startsWith("https://", ignoreCase = true)
                val isLocalLan = BrowserEngineGuards.isPrivateOrLoopbackHost(safeHost)
                if (!isHttps && !isLocalLan) {
                    runCatching { authHandler.cancel() }
                    return
                }
                pendingHttpAuthHandlers.remove(tabId)?.second?.let { runCatching { it.cancel() } }
                val id = java.util.UUID.randomUUID().toString()
                pendingHttpAuthHandlers[tabId] = id to authHandler
                listener.onWebDialogRequested(
                    PendingWebDialog.HttpAuth(
                        id = id,
                        host = safeHost,
                        realm = realm.orEmpty()
                    )
                )
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                destroyTab(tabId)
                listener.onPageError(tabId, "Page renderer restarted. Tap reload to continue.")
                return true
            }
        }
    }

    private fun handleNewWindowUrl(
        tabId: String,
        targetUrl: String,
        pageHost: String?,
        blockPopups: Boolean,
        isIncognito: Boolean
    ) {
        if (blockPopups && shieldEngine.isPopupOrAdRedirect(targetUrl, pageHost)) {
            listener.onPopupOrRedirectBlocked(tabId, targetUrl)
            return
        }
        if (currentPrefs.safeBrowsingWarningsEnabled && targetUrl !in bypassedSafeBrowsingUrls) {
            val threat = SafeBrowsingGuard.evaluateUrl(targetUrl)
            if (threat != null) {
                listener.onSafeBrowsingThreat(tabId, threat)
                return
            }
        }
        val upgraded = BrowserEngineGuards.upgradeToHttpsIfEligible(targetUrl, currentPrefs.httpsOnlyMode)
        val sanitized = shieldEngine.sanitizeTrackingParameters(upgraded)
        if (sanitized.strippedCount > 0) {
            listener.onTrackingParamsStripped(tabId, sanitized.strippedCount)
        }
        listener.onOpenNewTabUrl(sanitized.cleanUrl, isIncognito)
    }

    private fun injectEarlyScripts(view: WebView?, tabId: String, pageUrl: String) {
        if (view == null) return
        val prefs = currentPrefs
        val isDesktopMode = (view.getTag(DESKTOP_TAG_KEY) as? Boolean) ?: false
        val pageHost = currentHostByTab[tabId] ?: SwiftShieldEngine.normalizeHost(pageUrl)
        val siteProtected = prefs.shieldEnabledGlobally && shieldEngine.isSiteProtected(pageHost)

        val script = buildString(1024) {
            if (isDesktopMode) {
                append(RenderingOptimizerScripts.DESKTOP_MODE_JS)
                append('\n')
            }
            if (siteProtected) {
                if (SwiftShieldEngine.isYouTubeHost(pageHost) && cachedYouTubeShieldJs.isNotEmpty()) {
                    append(cachedYouTubeShieldJs)
                    append('\n')
                }
                if (cachedCosmeticShieldJs.isNotEmpty()) {
                    append(cachedCosmeticShieldJs)
                    append('\n')
                }
            }
        }
        if (script.isNotEmpty()) {
            view.evaluateJavascript(script, null)
        }
    }

    private fun unquoteJsJson(raw: String?): String? {
        if (raw.isNullOrBlank() || raw == "null") return null
        return runCatching {
            JSONObject("{\"v\":$raw}").getString("v")
        }.getOrElse { raw.trim('"') }
    }

    private fun isPrivateLanHost(host: String): Boolean {
        return BrowserEngineGuards.isPrivateOrLoopbackHost(host)
    }

    private fun isNonArticleWebApp(host: String, url: String): Boolean {
        if (host.isBlank()) return true
        if (SwiftShieldEngine.isYouTubeHost(host)) return true
        if (host == "google.com" || host.endsWith(".google.com")) {
            val lower = url.lowercase()
            if (lower.contains("/search") || host.startsWith("maps.") || host.startsWith("mail.") || host.startsWith("drive.")) {
                return true
            }
        }
        return host == "x.com" || host == "twitter.com" ||
            host == "instagram.com" || host == "tiktok.com" ||
            host == "facebook.com" || host == "amazon.com" ||
            host == "duckduckgo.com" || host == "bing.com" ||
            host == "search.brave.com" || host == "twitch.tv"
    }

    companion object {
        const val MAX_LIVE_WEBVIEWS = 5
        private const val NATIVE_MESSAGE_CHANNEL = "FevroNativeChannel"
        private const val NORMAL_TAG = "normal"
        private const val INCOGNITO_TAG = "incognito"
        private const val INCOGNITO_PROFILE_NAME = "FevroIncognitoProfile"
        private const val DESKTOP_TAG_KEY = 0x5A010001
        private const val ZOOM_TAG_KEY = 0x5A010002

        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private const val FORCE_ENABLE_ZOOM_JS =
            "(function(){try{var m=document.querySelector('meta[name=\"viewport\"]');if(m){m.setAttribute('content','width=device-width, initial-scale=1.0, maximum-scale=5.0, user-scalable=yes');}}catch(e){}})();"

        private const val ENTER_PIP_VIDEO_JS =
            "(function(){try{" +
                "function pickVideo(){" +
                "var vids=Array.from(document.querySelectorAll('video'));" +
                "return vids.find(function(e){return !e.paused&&!e.ended&&!e.muted&&e.volume>0&&e.readyState>0&&e.videoWidth>0;})||" +
                "vids.find(function(e){return !e.paused&&!e.ended&&e.readyState>0&&e.videoWidth>0;})||" +
                "vids.find(function(e){return e.readyState>0&&e.videoWidth>0;})||vids[0];}" +
                "function applyPip(){" +
                "var v=document.querySelector('video[data-fevro-pip=\"1\"]')||pickVideo();" +
                "if(!v)return;" +
                "if(typeof window.__fevroPipScrollY==='undefined'){window.__fevroPipScrollX=window.scrollX||0;window.__fevroPipScrollY=window.scrollY||0;}" +
                "document.querySelectorAll('[data-fevro-pip-anc]').forEach(function(el){el.removeAttribute('data-fevro-pip-anc');});" +
                "v.setAttribute('data-fevro-pip','1');" +
                "if(!v.hasAttribute('data-fevro-prev-style')){v.setAttribute('data-fevro-prev-style',v.getAttribute('style')||'');}" +
                "var p=v.parentElement;" +
                "while(p&&p!==document.documentElement){p.setAttribute('data-fevro-pip-anc','1');p=p.parentElement;}" +
                "if(document.documentElement)document.documentElement.setAttribute('data-fevro-pip-anc','1');" +
                "var st=document.getElementById('__fevro_pip_css')||document.createElement('style');" +
                "st.id='__fevro_pip_css';" +
                "st.textContent=" +
                "'html[data-fevro-pip-anc=\"1\"],body[data-fevro-pip-anc=\"1\"]{margin:0!important;padding:0!important;width:100%!important;height:100%!important;max-width:100%!important;max-height:100%!important;overflow:hidden!important;background:#000!important;}'+" +
                "'body[data-fevro-pip-anc=\"1\"] *:not([data-fevro-pip=\"1\"]):not([data-fevro-pip-anc=\"1\"]){display:none!important;}'+" +
                "'[data-fevro-pip-anc=\"1\"]{position:static!important;transform:none!important;-webkit-transform:none!important;filter:none!important;backdrop-filter:none!important;perspective:none!important;contain:none!important;clip:auto!important;clip-path:none!important;overflow:visible!important;width:100%!important;height:100%!important;max-width:none!important;max-height:none!important;min-width:0!important;min-height:0!important;margin:0!important;padding:0!important;border:0!important;inset:auto!important;will-change:auto!important;background:#000!important;}'+" +
                "'video[data-fevro-pip=\"1\"]{position:fixed!important;inset:0!important;top:0!important;left:0!important;right:0!important;bottom:0!important;width:100%!important;height:100%!important;min-width:100%!important;min-height:100%!important;max-width:100%!important;max-height:100%!important;transform:none!important;-webkit-transform:none!important;margin:0!important;padding:0!important;border:0!important;object-fit:contain!important;object-position:center center!important;background:#000!important;display:block!important;visibility:visible!important;opacity:1!important;z-index:2147483647!important;}';" +
                "(document.head||document.documentElement).appendChild(st);" +
                "window.scrollTo(0,0);" +
                "if(v.paused&&!v.ended){try{v.play().catch(function(){});}catch(_){}}" +
                "}" +
                "applyPip();" +
                "if(window.__fevroPipResize){window.removeEventListener('resize',window.__fevroPipResize);}" +
                "window.__fevroPipResize=function(){applyPip();};" +
                "window.addEventListener('resize',window.__fevroPipResize);" +
                "if(window.__fevroPipTimer)clearTimeout(window.__fevroPipTimer);" +
                "window.__fevroPipTimer=setTimeout(applyPip,180);" +
                "}catch(e){}})();"

        private const val EXIT_PIP_VIDEO_JS =
            "(function(){try{" +
                "if(window.__fevroPipTimer){clearTimeout(window.__fevroPipTimer);window.__fevroPipTimer=null;}" +
                "if(window.__fevroPipResize){window.removeEventListener('resize',window.__fevroPipResize);window.__fevroPipResize=null;}" +
                "var st=document.getElementById('__fevro_pip_css');if(st)st.remove();" +
                "document.querySelectorAll('[data-fevro-pip-anc]').forEach(function(el){el.removeAttribute('data-fevro-pip-anc');});" +
                "document.querySelectorAll('video[data-fevro-pip=\"1\"]').forEach(function(v){" +
                "var prev=v.getAttribute('data-fevro-prev-style');" +
                "if(prev!==null){if(prev)v.setAttribute('style',prev);else v.removeAttribute('style');v.removeAttribute('data-fevro-prev-style');}" +
                "v.removeAttribute('data-fevro-pip');" +
                "});" +
                "if(typeof window.__fevroPipScrollY==='number'){window.scrollTo(window.__fevroPipScrollX||0,window.__fevroPipScrollY);delete window.__fevroPipScrollX;delete window.__fevroPipScrollY;}" +
                "}catch(e){}})();"

        private const val MEDIA_OBSERVER_JS =
            "(function(){try{if(window!==window.top||window.__fevroMediaHooked)return;window.__fevroMediaHooked=true;" +
                "var pauseTimer=null;" +
                "function meta(){var ms=(navigator.mediaSession&&navigator.mediaSession.metadata)||null;" +
                "var t=(ms&&ms.title)||document.title||location.hostname||'Media';" +
                "var a=(ms&&ms.artist)||location.hostname||'Fevro Browser';" +
                "return [String(t),String(a)];}" +
                "function isAudiblePlaying(el){if(!el||el.paused||el.ended)return false;var audible=!el.muted&&el.volume>0;if(el.tagName==='VIDEO'){var fs=!!document.fullscreenElement;return (audible||fs)&&el.videoWidth>0&&el.videoHeight>0;}return el.tagName==='AUDIO'&&audible;}" +
                "function findActiveVideo(){var vids=Array.from(document.querySelectorAll('video'));return vids.find(function(v){return isAudiblePlaying(v);})||null;}" +
                "function findAnyActiveMedia(){var all=Array.from(document.querySelectorAll('video,audio'));return all.find(function(el){return isAudiblePlaying(el);})||null;}" +
                "function notify(st,vid){if(!window.FevroNativeChannel)return;var m=meta();var vw=vid?(vid.videoWidth||0):0;var vh=vid?(vid.videoHeight||0):0;" +
                "window.FevroNativeChannel.postMessage(JSON.stringify({type:'media_state',state:st,title:m[0],subtitle:m[1],isVideo:!!vid,videoWidth:vw,videoHeight:vh}));}" +
                "function syncNow(){var v=findActiveVideo();if(v){if(pauseTimer){clearTimeout(pauseTimer);pauseTimer=null;}notify('playing',v);return;}" +
                "var a=findAnyActiveMedia();if(a){if(pauseTimer){clearTimeout(pauseTimer);pauseTimer=null;}notify('playing',null);return;}" +
                "notify('paused',null);}" +
                "document.addEventListener('playing',function(e){if(e.target&&(e.target.tagName==='AUDIO'||e.target.tagName==='VIDEO')&&isAudiblePlaying(e.target)){if(pauseTimer){clearTimeout(pauseTimer);pauseTimer=null;}syncNow();}},true);" +
                "document.addEventListener('volumechange',function(e){if(e.target&&(e.target.tagName==='AUDIO'||e.target.tagName==='VIDEO')){syncNow();}},true);" +
                "document.addEventListener('loadedmetadata',function(e){if(e.target&&e.target.tagName==='VIDEO'&&isAudiblePlaying(e.target)){syncNow();}},true);" +
                "document.addEventListener('pause',function(e){if(e.target&&(e.target.tagName==='AUDIO'||e.target.tagName==='VIDEO')){" +
                "if(pauseTimer)clearTimeout(pauseTimer);pauseTimer=setTimeout(function(){" +
                "if(!findAnyActiveMedia())notify('paused',null);else syncNow();},250);}},true);" +
                "document.addEventListener('ended',function(e){if(e.target&&(e.target.tagName==='AUDIO'||e.target.tagName==='VIDEO')){" +
                "if(!findAnyActiveMedia())notify('ended',null);else syncNow();}},true);" +
                "window.addEventListener('pagehide',function(){notify('ended',null);});" +
                "}catch(e){}})();"

        fun canonicalHttpsOrigin(uri: Uri?): String? {
            if (uri == null) return null
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            val host = uri.host?.lowercase()?.trim()?.trimEnd('.')?.takeIf { it.isNotBlank() } ?: return null
            val port = if (uri.port == -1 || uri.port == 443) 443 else uri.port
            return "https://$host:$port"
        }

        fun resolveUserAgent(isDesktopMode: Boolean): String {
            return if (isDesktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
        }
    }
}

/**
 * Custom WebView subclass that keeps HTML5 audio/video playing when the app is
 * backgrounded or the screen locks while active media playback is ongoing.
 */
private class BackgroundAudioWebView(
    context: Context,
    initialDarkTheme: Boolean = false
) : WebView(context) {
    @Volatile
    var keepPlayingInBackground: Boolean = false

    @Volatile
    var isDarkThemeContext: Boolean = initialDarkTheme

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (visibility != View.VISIBLE && keepPlayingInBackground) {
            return
        }
        super.onWindowVisibilityChanged(visibility)
    }
}
