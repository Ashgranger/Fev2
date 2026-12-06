package com.ashgranger.fevro.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ashgranger.fevro.BuildConfig
import com.ashgranger.fevro.MainActivity
import com.ashgranger.fevro.data.AppAnalyticsTracker
import com.ashgranger.fevro.data.BookmarkEntity
import com.ashgranger.fevro.data.BrowserPreferencesState
import com.ashgranger.fevro.data.BrowserPreferencesStore
import com.ashgranger.fevro.data.BrowserRepository
import com.ashgranger.fevro.data.EncryptedPasswordStore
import com.ashgranger.fevro.data.FeedbackStore
import com.ashgranger.fevro.data.FirebaseFeedbackRepository
import com.ashgranger.fevro.data.MixedContentPolicy
import com.ashgranger.fevro.data.PersistedTabEntity
import com.ashgranger.fevro.data.PersistedTabGroupEntity
import com.ashgranger.fevro.data.PrivacyLevel
import com.ashgranger.fevro.data.ReadingListEntity
import com.ashgranger.fevro.data.SavedCredential
import com.ashgranger.fevro.data.SearchQueryHistoryEntity
import com.ashgranger.fevro.data.SecureDnsProvider
import com.ashgranger.fevro.data.SitePermissionEntity
import com.ashgranger.fevro.data.SitePermissionPolicy
import com.ashgranger.fevro.data.StartupBehavior
import com.ashgranger.fevro.data.SwiftWebDatabase
import com.ashgranger.fevro.data.TabLayoutMode
import com.ashgranger.fevro.engine.BrowserEngineGuards
import com.ashgranger.fevro.engine.BrowserMediaCommand
import com.ashgranger.fevro.engine.BrowserMediaHub
import com.ashgranger.fevro.engine.BrowserMediaSource
import com.ashgranger.fevro.engine.NetworkConnectivityMonitor
import com.ashgranger.fevro.engine.NewsCategory
import com.ashgranger.fevro.engine.NewsFeedService
import com.ashgranger.fevro.engine.OmniboxMathEvaluator
import com.ashgranger.fevro.engine.ReaderTtsController
import com.ashgranger.fevro.engine.SafeBrowsingGuard
import com.ashgranger.fevro.engine.SafeBrowsingThreatInfo
import com.ashgranger.fevro.engine.SearchSuggestionService
import com.ashgranger.fevro.engine.SecureDnsResolver
import com.ashgranger.fevro.engine.SwiftDownloadEngine
import com.ashgranger.fevro.engine.SwiftShieldEngine
import com.ashgranger.fevro.engine.WebViewSessionListener
import com.ashgranger.fevro.engine.WebViewSessionManager
import com.ashgranger.fevro.ui.screens.isApkDownload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.ashgranger.fevro.localization.AppLanguage
import com.ashgranger.fevro.util.DefaultBrowserHelper
import org.json.JSONArray
import org.json.JSONObject

class BrowserViewModel(application: Application) : AndroidViewModel(application), WebViewSessionListener {

    private val database = SwiftWebDatabase.getInstance(application)
    private val prefsStore = BrowserPreferencesStore(application)
    private val repository = BrowserRepository(application, database, prefsStore)
    val passwordStore = EncryptedPasswordStore(application)
    val feedbackStore = FeedbackStore(application)
    private val firebaseFeedbackRepository = FirebaseFeedbackRepository(application)
    val analyticsTracker = AppAnalyticsTracker(application)
    val shieldEngine = SwiftShieldEngine()
    val downloadEngine = SwiftDownloadEngine(application, database.downloadDao())
    val sessionManager = WebViewSessionManager(application, shieldEngine, this)
    val readerTtsController = ReaderTtsController(application)
    private val networkMonitor = NetworkConnectivityMonitor(application)
    private val searchSuggestionService = SearchSuggestionService()
    private val newsFeedService = NewsFeedService(application)

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    // Isolated high-frequency flows so progress ticks and omnibox typing never recompose BrowserRootScreen
    private val _activeTabProgress = MutableStateFlow(0)
    val activeTabProgress: StateFlow<Int> = _activeTabProgress.asStateFlow()

    private val _omniboxState = MutableStateFlow(OmniboxUiState())
    val omniboxState: StateFlow<OmniboxUiState> = _omniboxState.asStateFlow()

    // Fullscreen video state (kept out of data class to avoid equals/hashCode overhead on View)
    private val _fullscreenCustomView = MutableStateFlow<Pair<View, WebChromeClient.CustomViewCallback>?>(null)
    val fullscreenCustomView: StateFlow<Pair<View, WebChromeClient.CustomViewCallback>?> = _fullscreenCustomView.asStateFlow()

    private val clipboardPrefs by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        application.getSharedPreferences("fevro_clipboard_prefs", Context.MODE_PRIVATE)
    }
    private val closedTabUndoBuffer = mutableListOf<ClosedTabRecord>()
    private var lastDismissedMostVisitedHost: String? = null
    private var autocompleteJob: Job? = null
    private var remoteSuggestJob: Job? = null
    private var newsFeedJob: Job? = null
    private var sessionPersistJob: Job? = null
    @Volatile
    private var isSessionRestored = false
    private var pendingBlockedIncrements = 0L
    private var blockedFlushJob: Job? = null
    private val pendingTabBlockedIncrements = mutableMapOf<String, Int>()
    private var tabBlockedUiFlushJob: Job? = null
    private var reconnectedBannerJob: Job? = null
    private var autoReloadJob: Job? = null

    init {
        val initialTab = TabSession(orderIndex = 0)
        _uiState.update {
            it.copy(
                tabs = listOf(initialTab),
                activeTabId = initialTab.id,
                searchEngines = BrowserRepository.BUILT_IN_SEARCH_ENGINES,
                activeRuleCount = shieldEngine.activeRuleCount()
            )
        }

        BrowserMediaHub.setCommandHandler { source, tabId, command ->
            viewModelScope.launch(Dispatchers.Main) {
                when (source) {
                    BrowserMediaSource.TTS -> {
                        when (command) {
                            BrowserMediaCommand.PLAY -> readerTtsController.play(_uiState.value.readerArticle)
                            BrowserMediaCommand.PAUSE -> readerTtsController.pause()
                            BrowserMediaCommand.TOGGLE_PLAY_PAUSE -> ttsTogglePlayPause()
                            BrowserMediaCommand.NEXT,
                            BrowserMediaCommand.SEEK_FORWARD -> ttsSkipNext()
                            BrowserMediaCommand.PREVIOUS,
                            BrowserMediaCommand.SEEK_BACKWARD -> ttsSkipPrevious()
                            BrowserMediaCommand.STOP -> ttsStop()
                        }
                    }
                    BrowserMediaSource.WEB_MEDIA -> {
                        sessionManager.controlWebMedia(tabId, command)
                        if (command == BrowserMediaCommand.STOP) {
                            clearMediaStateForTab(tabId)
                        }
                    }
                }
            }
        }

        // Note: WebView pre-warming is deferred in MainActivity until the first frame renders (IdleHandler).
        // Defer all disk I/O, Keystore/EncryptedSharedPreferences, SharedPreferences, and binder IPC to Dispatchers.IO.
        viewModelScope.launch(Dispatchers.IO) {
            val persistedConsumed = runCatching {
                clipboardPrefs.getStringSet("consumed_urls", emptySet())
                    ?.filter { it.isNotBlank() }
                    ?.toSet()
                    .orEmpty()
            }.getOrDefault(emptySet())
            if (persistedConsumed.isNotEmpty()) {
                _uiState.update { it.copy(consumedClipboardUrls = persistedConsumed) }
            }
            launch { runCatching { passwordStore.warmUp() } }
            launch { runCatching { feedbackStore.warmUp() } }
            launch {
                runCatching {
                    analyticsTracker.warmUp()
                    analyticsTracker.recordAppOpen()
                }
            }
            launch { runCatching { refreshDefaultBrowserStatus() } }
        }

        viewModelScope.launch {
            runCatching { restorePersistedSession() }
            isSessionRestored = true
            observeTabSessionPersistence()
        }

        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                repository.ensureSeeded()
                val prefs = repository.preferencesFlow.first()
                if (repository.shouldAutoUpdateFilters(prefs)) {
                    launch { runCatching { updateFilterListsNow(silent = true) } }
                }
            }
        }

        observeLocalStores()
        observeNetworkConnectivity()
    }

    private fun observeNetworkConnectivity() {
        viewModelScope.launch {
            val initial = kotlinx.coroutines.withContext(Dispatchers.IO) {
                networkMonitor.refreshNow()
            }
            _uiState.update {
                it.copy(
                    isOnline = initial.isOnline,
                    networkTransportLabel = initial.transportLabel
                )
            }
            var previousOnline = initial.isOnline
            networkMonitor.state.collect { status ->
                val wentOffline = previousOnline && !status.isOnline
                val cameBackOnline = !previousOnline && status.isOnline
                previousOnline = status.isOnline

                if (wentOffline) {
                    reconnectedBannerJob?.cancel()
                    autoReloadJob?.cancel()
                    _uiState.update {
                        it.copy(
                            isOnline = false,
                            networkTransportLabel = status.transportLabel,
                            showReconnectedBanner = false,
                            offlineBannerDismissed = false
                        )
                    }
                } else if (cameBackOnline) {
                    _uiState.update {
                        it.copy(
                            isOnline = true,
                            networkTransportLabel = status.transportLabel,
                            showReconnectedBanner = true,
                            offlineBannerDismissed = false
                        )
                    }
                    reconnectedBannerJob?.cancel()
                    reconnectedBannerJob = viewModelScope.launch {
                        delay(2400)
                        _uiState.update { it.copy(showReconnectedBanner = false) }
                    }

                    // Auto-reload queued offline tab once network routing settles (unless user is mid-game)
                    autoReloadJob?.cancel()
                    autoReloadJob = viewModelScope.launch {
                        delay(400)
                        val current = _uiState.value
                        val active = current.activeTab
                        if (current.isOnline &&
                            active != null &&
                            active.hasError &&
                            active.isOfflineError &&
                            !current.isPlayingOfflineGame
                        ) {
                            reloadActiveTab()
                        }
                        if (current.isOnline &&
                            current.preferences.startPageShowNews &&
                            current.newsError != null &&
                            current.newsArticles.isEmpty()
                        ) {
                            refreshNewsFeed(forceRefresh = true)
                        }
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isOnline = status.isOnline,
                            networkTransportLabel = status.transportLabel
                        )
                    }
                }
            }
        }
    }

    fun dismissOfflineBanner() {
        _uiState.update { it.copy(offlineBannerDismissed = true) }
    }

    fun setPlayingOfflineGame(playing: Boolean) {
        _uiState.update { it.copy(isPlayingOfflineGame = playing) }
    }

    fun retryOfflineActiveTab() {
        val status = networkMonitor.refreshNow()
        _uiState.update {
            it.copy(
                isOnline = status.isOnline,
                networkTransportLabel = status.transportLabel
            )
        }
        if (!status.isOnline && !networkMonitor.hasAnyNetworkInterface()) {
            showMessage("Still offline — turn on Wi-Fi or mobile data")
            return
        }
        reloadActiveTab()
    }

    private suspend fun restorePersistedSession() {
        val prefs = runCatching { repository.preferencesFlow.first() }
            .getOrDefault(_uiState.value.preferences)
        when (prefs.startupBehavior) {
            StartupBehavior.START_PAGE -> {
                isSessionRestored = true
                return
            }
            StartupBehavior.CUSTOM_HOME -> {
                val customHome = prefs.customHomepageUrl.trim()
                if (customHome.isNotBlank()) {
                    val resolved = resolveInputToUrl(customHome)
                    val initialTab = _uiState.value.activeTab
                    if (initialTab != null && initialTab.isStartPage) {
                        navigateActiveTab(resolved)
                    }
                }
                isSessionRestored = true
                return
            }
            StartupBehavior.CONTINUE_LAST -> Unit
        }

        val (savedGroups, savedTabs) = runCatching {
            repository.loadPersistedSession()
        }.getOrDefault(emptyList<PersistedTabGroupEntity>() to emptyList<PersistedTabEntity>())

        if (savedTabs.isNotEmpty()) {
            val current = _uiState.value
            val untouchedDefaultTab = current.tabs.size == 1 &&
                current.tabs.first().isStartPage &&
                !current.tabs.first().isIncognito
            if (untouchedDefaultTab) {
                val restoredGroups = savedGroups.map { g ->
                    TabGroup(
                        id = g.id,
                        name = g.name,
                        color = TabGroupColor.entries.firstOrNull { it.name == g.colorName } ?: TabGroupColor.COBALT,
                        isCollapsed = g.isCollapsed,
                        isIncognito = false
                    )
                }
                val validGroupIds = restoredGroups.map { it.id }.toSet()
                val restoredTabs = savedTabs.mapIndexed { idx, t ->
                    TabSession(
                        id = t.id,
                        orderIndex = idx,
                        groupId = t.groupId?.takeIf { it in validGroupIds },
                        url = t.url,
                        title = t.title.ifBlank { if (t.url.isBlank()) "New Tab" else t.url },
                        isIncognito = false,
                        isDesktopMode = t.isDesktopMode,
                        textZoomPercent = t.textZoomPercent.coerceIn(50, 200),
                        parentTabId = t.parentTabId
                    )
                }
                val activeId = savedTabs.firstOrNull { it.isActive }?.id ?: restoredTabs.first().id
                val activeRestored = restoredTabs.firstOrNull { it.id == activeId } ?: restoredTabs.first()

                _uiState.update { state ->
                    state.copy(
                        tabs = restoredTabs,
                        tabGroups = restoredGroups,
                        activeTabId = activeRestored.id
                    )
                }
                if (!activeRestored.isStartPage) {
                    updateTab(activeRestored.id) { it.copy(isLoading = true, progress = 10) }
                    sessionManager.loadUrl(
                        tabId = activeRestored.id,
                        url = activeRestored.url,
                        isIncognito = false,
                        isDesktopMode = activeRestored.isDesktopMode,
                        textZoomPercent = activeRestored.textZoomPercent
                    )
                }
            }
        }
        isSessionRestored = true
    }

    private fun observeTabSessionPersistence() {
        viewModelScope.launch {
            _uiState
                .map { state -> buildSessionSnapshot(state) }
                .distinctUntilChanged()
                .drop(1)
                .collect { (groups, tabs) ->
                    if (!isSessionRestored) return@collect
                    sessionPersistJob?.cancel()
                    sessionPersistJob = viewModelScope.launch {
                        delay(350L)
                        repository.savePersistedSession(groups, tabs)
                    }
                }
        }
    }

    fun persistOpenTabsNow() {
        if (!isSessionRestored) return
        val (groups, tabs) = buildSessionSnapshot(_uiState.value)
        sessionPersistJob?.cancel()
        viewModelScope.launch {
            repository.savePersistedSession(groups, tabs)
        }
    }

    private fun buildSessionSnapshot(
        state: BrowserUiState
    ): Pair<List<PersistedTabGroupEntity>, List<PersistedTabEntity>> {
        // Strictly never persist Incognito tabs or Incognito tab groups to disk
        val normalGroups = state.tabGroups
            .filterNot { it.isIncognito }
            .mapIndexed { idx, g ->
                PersistedTabGroupEntity(
                    id = g.id,
                    name = g.name,
                    colorName = g.color.name,
                    isCollapsed = g.isCollapsed,
                    orderIndex = idx
                )
            }
        val validGroupIds = normalGroups.map { it.id }.toSet()
        val normalTabs = state.tabs
            .filterNot { it.isIncognito }
            .sortedBy { it.orderIndex }
            .mapIndexed { idx, t ->
                PersistedTabEntity(
                    id = t.id,
                    orderIndex = idx,
                    groupId = t.groupId?.takeIf { it in validGroupIds },
                    url = t.url,
                    title = t.title,
                    isDesktopMode = t.isDesktopMode,
                    textZoomPercent = t.textZoomPercent,
                    parentTabId = t.parentTabId,
                    isActive = t.id == state.activeTabId
                )
            }
        return normalGroups to normalTabs
    }

    /**
     * Lazily loads Start Page RSS headlines only when the Start Page news view is actually visible.
     */
    fun ensureNewsFeedLoadedIfVisible() {
        val state = _uiState.value
        val active = state.activeTab
        if (!state.preferences.startPageShowNews || active == null || !active.isStartPage || active.isIncognito) {
            return
        }
        if (state.newsArticles.isNotEmpty() || state.isLoadingNews || state.newsError != null) {
            return
        }
        refreshNewsFeed(forceRefresh = false)
    }

    fun selectNewsCategory(category: NewsCategory) {
        if (!_uiState.value.preferences.startPageShowNews) return
        if (_uiState.value.selectedNewsCategory == category && _uiState.value.newsArticles.isNotEmpty()) {
            return
        }
        _uiState.update {
            it.copy(
                selectedNewsCategory = category,
                newsError = null
            )
        }
        refreshNewsFeed(forceRefresh = false)
    }

    fun refreshNewsFeed(forceRefresh: Boolean = true) {
        if (!_uiState.value.preferences.startPageShowNews) return
        val category = _uiState.value.selectedNewsCategory
        newsFeedJob?.cancel()
        newsFeedJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingNews = true, newsError = null) }
            val result = newsFeedService.fetchArticles(category = category, forceRefresh = forceRefresh)
            result.fold(
                onSuccess = { articles ->
                    _uiState.update {
                        if (it.selectedNewsCategory != category) it
                        else it.copy(
                            newsArticles = articles,
                            isLoadingNews = false,
                            newsError = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        if (it.selectedNewsCategory != category) it
                        else it.copy(
                            isLoadingNews = false,
                            newsError = error.message ?: "Unable to load news headlines right now."
                        )
                    }
                }
            )
        }
    }

    private fun observeLocalStores() {
        viewModelScope.launch {
            repository.preferencesFlow.collect { prefs ->
                val prevShowNews = _uiState.value.preferences.startPageShowNews
                shieldEngine.updatePreferences(prefs)
                sessionManager.updatePreferences(prefs)
                downloadEngine.updatePreferences(prefs)
                _uiState.update { state ->
                    val nextState = state.copy(
                        preferences = prefs,
                        activeRuleCount = shieldEngine.activeRuleCount(),
                        mostVisitedSites = computeMostVisitedSites(
                            history = state.history,
                            dismissedHosts = prefs.dismissedMostVisitedHosts,
                            searchEngines = state.searchEngines
                        )
                    )
                    nextState.copy(autofillMatchesForActiveTab = computeAutofillMatches(nextState))
                }
                val active = _uiState.value.activeTab
                if (!prevShowNews && prefs.startPageShowNews &&
                    active != null && active.isStartPage && !active.isIncognito &&
                    _uiState.value.newsArticles.isEmpty()
                ) {
                    refreshNewsFeed(forceRefresh = false)
                }
            }
        }
        viewModelScope.launch {
            repository.bookmarksFlow.collect { list ->
                _uiState.update { it.copy(bookmarks = list) }
            }
        }
        viewModelScope.launch {
            repository.speedDialsFlow.collect { list ->
                _uiState.update { it.copy(speedDials = list) }
            }
        }
        viewModelScope.launch {
            repository.historyFlow.collect { list ->
                _uiState.update { state ->
                    state.copy(
                        history = list,
                        mostVisitedSites = computeMostVisitedSites(
                            history = list,
                            dismissedHosts = state.preferences.dismissedMostVisitedHosts,
                            searchEngines = state.searchEngines
                        )
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.downloadsFlow.collect { list ->
                _uiState.update { it.copy(downloads = list) }
            }
        }
        viewModelScope.launch {
            downloadEngine.liveSpeedById.collect { speeds ->
                _uiState.update { it.copy(downloadSpeedsById = speeds) }
            }
        }
        viewModelScope.launch {
            repository.filterSubscriptionsFlow.collect { subs ->
                _uiState.update { it.copy(filterSubscriptions = subs) }
            }
        }
        viewModelScope.launch {
            repository.activeBlockedDomainsFlow.collect { domains ->
                shieldEngine.updateDynamicDomains(domains)
                _uiState.update { it.copy(activeRuleCount = shieldEngine.activeRuleCount()) }
            }
        }
        viewModelScope.launch {
            repository.userCustomRulesFlow.collect { rules ->
                _uiState.update { it.copy(userCustomFilterRules = rules) }
            }
        }
        viewModelScope.launch {
            repository.allowlistFlow.collect { hosts ->
                shieldEngine.updateAllowlist(hosts.map { it.host })
                _uiState.update { it.copy(allowlistedHosts = hosts) }
            }
        }
        viewModelScope.launch {
            repository.allSearchEnginesFlow.collect { engines ->
                _uiState.update { state ->
                    state.copy(
                        searchEngines = engines,
                        mostVisitedSites = computeMostVisitedSites(
                            history = state.history,
                            dismissedHosts = state.preferences.dismissedMostVisitedHosts,
                            searchEngines = engines
                        )
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.mostSearchedFlow.collect { queries ->
                _uiState.update { it.copy(mostSearchedQueries = queries) }
            }
        }
        viewModelScope.launch {
            passwordStore.credentialsFlow.collect { creds ->
                _uiState.update { state ->
                    val next = state.copy(savedCredentials = creds)
                    next.copy(autofillMatchesForActiveTab = computeAutofillMatches(next))
                }
            }
        }
        viewModelScope.launch {
            passwordStore.neverSaveHostsFlow.collect { hosts ->
                _uiState.update { it.copy(neverSavePasswordHosts = hosts) }
            }
        }
        viewModelScope.launch {
            feedbackStore.entriesFlow.collect { entries ->
                _uiState.update { it.copy(feedbackEntries = entries) }
            }
        }
        viewModelScope.launch {
            repository.sitePermissionsFlow.collect { list ->
                val map = list.associateBy { it.host }
                sessionManager.updateSitePermissions(map)
                _uiState.update { it.copy(sitePermissionsByHost = map) }
            }
        }
        viewModelScope.launch {
            repository.readingListFlow.collect { list ->
                _uiState.update { it.copy(readingList = list) }
            }
        }
        viewModelScope.launch {
            readerTtsController.state.collect { ttsState ->
                _uiState.update { it.copy(readerTtsState = ttsState) }
            }
        }
    }

    // --- Navigation & Omnibox ---

    fun openOmnibox() {
        val activeUrl = _uiState.value.activeTab?.url.orEmpty()
        _omniboxState.update { it.copy(query = activeUrl) }
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.OMNIBOX_SEARCH,
                activeSheet = ActiveBottomSheet.NONE,
                isChromeVisible = true
            )
        }
        refreshOmniboxSuggestions(activeUrl)
    }

    fun onOmniboxQueryChange(query: String, engineId: String? = null) {
        _omniboxState.update { it.copy(query = query) }
        refreshOmniboxSuggestions(query, engineId)
    }

    private fun refreshOmniboxSuggestions(rawQuery: String, overrideEngineId: String? = null) {
        autocompleteJob?.cancel()
        remoteSuggestJob?.cancel()
        val trimmed = rawQuery.trim()
        val instantMath = OmniboxMathEvaluator.evaluate(trimmed)
        if (trimmed.isEmpty()) {
            val topBookmarks = _uiState.value.bookmarks.take(5).map {
                OmniboxSuggestion(it.title, it.url, kind = SuggestionKind.BOOKMARK)
            }
            _omniboxState.update {
                it.copy(
                    suggestions = topBookmarks,
                    isLoadingRemoteSuggestions = false,
                    instantAnswer = null,
                    matchingOpenTabs = emptyList()
                )
            }
            return
        }

        autocompleteJob = viewModelScope.launch {
            delay(45)
            val state = _uiState.value
            val targetEngine = overrideEngineId?.let { id ->
                state.searchEngines.firstOrNull { it.id == id }
            } ?: state.activeSearchEngine

            val matchingTabs = state.tabs
                .filter { tab ->
                    tab.id != state.activeTabId &&
                        !tab.isStartPage &&
                        (tab.title.contains(trimmed, ignoreCase = true) ||
                            tab.url.contains(trimmed, ignoreCase = true))
                }
                .take(3)

            val isIncognito = state.activeTab?.isIncognito == true
            val mostSearchedMatches = if (isIncognito) {
                emptyList()
            } else {
                state.mostSearchedQueries
                    .filter { it.query.contains(trimmed, ignoreCase = true) }
                    .take(4)
                    .map {
                        OmniboxSuggestion(
                            title = it.query,
                            url = "",
                            kind = SuggestionKind.MOST_SEARCHED,
                            engineName = targetEngine.name
                        )
                    }
            }

            val bookmarkMatches = state.bookmarks.filter {
                it.title.contains(trimmed, ignoreCase = true) || it.url.contains(trimmed, ignoreCase = true)
            }.take(4).map { OmniboxSuggestion(it.title, it.url, kind = SuggestionKind.BOOKMARK) }

            val historyMatches = repository.searchHistory(trimmed)
                .distinctBy { it.url }
                .filter { h -> bookmarkMatches.none { it.url == h.url } }
                .take(4)
                .map { OmniboxSuggestion(it.title, it.url, kind = SuggestionKind.HISTORY) }

            val localMatches = mostSearchedMatches + bookmarkMatches + historyMatches
            val shouldFetchRemote = !isIncognito &&
                state.preferences.searchSuggestionsEnabled &&
                SearchSuggestionService.shouldFetchRemoteSuggestions(trimmed)

            _omniboxState.update {
                it.copy(
                    suggestions = localMatches,
                    isLoadingRemoteSuggestions = shouldFetchRemote,
                    instantAnswer = instantMath,
                    matchingOpenTabs = matchingTabs
                )
            }

            if (shouldFetchRemote) {
                remoteSuggestJob = viewModelScope.launch {
                    delay(140)
                    val remoteTerms = searchSuggestionService.fetchSuggestions(
                        query = trimmed,
                        engineId = targetEngine.id,
                        maxResults = 6
                    )
                    // Ensure query hasn't changed while in-flight
                    if (_omniboxState.value.query.trim() != trimmed) return@launch

                    val localTitles = localMatches.map { it.title.lowercase() }.toSet()
                    val webSuggestions = remoteTerms
                        .filter { it.lowercase() !in localTitles }
                        .map { term ->
                            OmniboxSuggestion(
                                title = term,
                                url = "",
                                kind = SuggestionKind.WEB_SEARCH,
                                engineName = targetEngine.name
                            )
                        }

                    _omniboxState.update { current ->
                        if (current.query.trim() != trimmed) current
                        else current.copy(
                            suggestions = mostSearchedMatches + webSuggestions + bookmarkMatches + historyMatches,
                            isLoadingRemoteSuggestions = false
                        )
                    }
                }
            }
        }
    }

    fun onAppForegrounded() {
        viewModelScope.launch(Dispatchers.IO) {
            analyticsTracker.recordForegroundResume()
            refreshDefaultBrowserStatus()
        }
    }

    fun onSystemUiModeChanged() {
        sessionManager.refreshThemeForCurrentPreferences()
    }

    fun refreshDefaultBrowserStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            val isDefault = DefaultBrowserHelper.isDefaultBrowser(getApplication())
            _uiState.update { state ->
                if (state.isDefaultBrowser == isDefault) state else state.copy(isDefaultBrowser = isDefault)
            }
        }
    }

    fun onDefaultBrowserRequestResult() {
        val wasDefault = _uiState.value.isDefaultBrowser
        viewModelScope.launch(Dispatchers.IO) {
            val isNowDefault = DefaultBrowserHelper.isDefaultBrowser(getApplication())
            _uiState.update { it.copy(isDefaultBrowser = isNowDefault) }
            if (isNowDefault && !wasDefault) {
                analyticsTracker.recordFeatureUsed("default_browser_set")
                showMessage("Fevro is now your default browser")
            }
        }
    }

    fun dismissDefaultBrowserPrompt() {
        viewModelScope.launch(Dispatchers.IO) {
            analyticsTracker.recordFeatureUsed("default_browser_dismissed")
        }
        updatePreferences { it.copy(defaultBrowserPromptDismissed = true) }
    }

    fun recordScreenView(screenName: String) {
        val isIncognito = _uiState.value.activeTab?.isIncognito == true
        viewModelScope.launch(Dispatchers.IO) {
            analyticsTracker.recordScreenView(screenName, isIncognito = isIncognito)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch(Dispatchers.IO) {
            analyticsTracker.recordFeatureUsed("language_${language.tag}")
        }
        updatePreferences { it.copy(appLanguageTag = language.tag) }
        val label = if (language == AppLanguage.SYSTEM) language.nativeName else "${language.nativeName} (${language.englishName})"
        showMessage(label)
    }

    fun submitOmnibox(input: String, overrideEngineId: String? = null) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        val state = _uiState.value
        val hasScheme = trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)
        val looksLikeDomain = !trimmed.contains(" ") &&
            (trimmed.contains(".") || trimmed.startsWith("localhost", true))
        if (!hasScheme && !looksLikeDomain) {
            val engine = if (overrideEngineId != null) {
                state.searchEngines.firstOrNull { it.id == overrideEngineId } ?: state.activeSearchEngine
            } else {
                state.activeSearchEngine
            }
            val isIncognito = state.activeTab?.isIncognito == true
            analyticsTracker.recordSearch(engine.id, isIncognito)
            if (!isIncognito) {
                viewModelScope.launch { repository.recordSearchQuery(trimmed) }
            }
        }
        val resolvedUrl = resolveInputToUrl(trimmed, overrideEngineId)
        navigateActiveTab(resolvedUrl)
    }

    fun deleteMostSearchedQuery(normalizedQuery: String) {
        viewModelScope.launch { repository.deleteSearchQuery(normalizedQuery) }
    }

    fun clearMostSearchedQueries() {
        viewModelScope.launch { repository.clearSearchHistory() }
        showMessage("Cleared search history")
    }

    fun resolveInputToUrl(input: String, overrideEngineId: String? = null): String {
        val state = _uiState.value
        val trimmed = input.trim()
        val hasScheme = trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)
        val looksLikeDomain = !trimmed.contains(" ") &&
            (trimmed.contains(".") || trimmed.startsWith("localhost", true))

        if (hasScheme) {
            val host = SwiftShieldEngine.normalizeHost(trimmed)
            return if (state.preferences.httpsOnlyMode &&
                trimmed.startsWith("http://", true) &&
                !SecureDnsResolver.isPrivateOrInternalHost(host)
            ) {
                "https://" + trimmed.substring(7)
            } else {
                trimmed
            }
        }
        if (looksLikeDomain) {
            val candidateHost = SwiftShieldEngine.normalizeHost("https://$trimmed")
            return if (SecureDnsResolver.isPrivateOrInternalHost(candidateHost)) {
                "http://$trimmed"
            } else {
                "https://$trimmed"
            }
        }
        val engine = if (overrideEngineId != null) {
            state.searchEngines.firstOrNull { it.id == overrideEngineId } ?: state.activeSearchEngine
        } else {
            state.activeSearchEngine
        }
        return engine.buildQueryUrl(trimmed)
    }

    fun navigateActiveTab(url: String) {
        val tab = _uiState.value.activeTab ?: return
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) {
            return
        }
        val sanitized = shieldEngine.sanitizeTrackingParameters(trimmed)
        val targetUrl = sanitized.cleanUrl
        if (sanitized.strippedCount > 0) {
            recordBlockedTelemetry(sanitized.strippedCount.toLong())
        }
        _uiState.update { state ->
            val updated = state.copy(
                activeOverlay = ActiveOverlay.NONE,
                activeSheet = ActiveBottomSheet.NONE,
                isChromeVisible = true,
                findInPage = FindInPageState(),
                autofillBannerDismissedForHost = null,
                tabs = state.tabs.map {
                    if (it.id == tab.id) {
                        it.copy(
                            url = targetUrl,
                            isLoading = true,
                            progress = 10,
                            blockedCount = 0,
                            strippedParamsCount = sanitized.strippedCount,
                            popupsBlockedCount = 0,
                            hasError = false,
                            errorDescription = "",
                            errorCode = 0,
                            isOfflineError = false,
                            isSecurityBlocked = false,
                            securityBlockTitle = "",
                            isSafeBrowsingWarning = false,
                            safeBrowsingThreatBadge = "",
                            safeBrowsingUrl = "",
                            isReaderEligible = false
                        )
                    } else it
                }
            )
            updated.copy(autofillMatchesForActiveTab = computeAutofillMatches(updated))
        }
        _activeTabProgress.value = 10
        sessionManager.loadUrl(
            tabId = tab.id,
            url = targetUrl,
            isIncognito = tab.isIncognito,
            isDesktopMode = tab.isDesktopMode,
            textZoomPercent = tab.textZoomPercent
        )
    }

    fun openLocalHtmlContent(title: String, html: String) {
        val tab = _uiState.value.activeTab ?: return
        val safeTitle = title.ifBlank { "Local Document" }.take(120)
        _uiState.update { state ->
            state.copy(
                activeOverlay = ActiveOverlay.NONE,
                activeSheet = ActiveBottomSheet.NONE,
                isChromeVisible = true,
                findInPage = FindInPageState(),
                autofillMatchesForActiveTab = emptyList(),
                autofillBannerDismissedForHost = null,
                tabs = state.tabs.map {
                    if (it.id == tab.id) {
                        it.copy(
                            url = "about:local-html",
                            title = safeTitle,
                            isLoading = true,
                            progress = 20,
                            hasError = false,
                            errorDescription = "",
                            errorCode = 0,
                            isOfflineError = false,
                            isSecurityBlocked = false,
                            securityBlockTitle = "",
                            isSafeBrowsingWarning = false,
                            safeBrowsingThreatBadge = "",
                            safeBrowsingUrl = "",
                            isReaderEligible = false
                        )
                    } else it
                }
            )
        }
        sessionManager.loadLocalHtml(
            tabId = tab.id,
            isIncognito = tab.isIncognito,
            isDesktopMode = tab.isDesktopMode,
            textZoomPercent = tab.textZoomPercent,
            html = html
        )
    }

    fun shouldEnterPictureInPicture(): Boolean {
        val state = _uiState.value
        return evaluatePipEligibility(
            activeTab = state.activeTab,
            activeOverlay = state.activeOverlay,
            hasFullscreenView = _fullscreenCustomView.value != null,
            activeMediaTabId = state.activeMediaTabId,
            isWebMediaPlaying = state.isWebMediaPlaying,
            isWebVideoPlaying = state.isWebVideoPlaying
        )
    }

    fun getSafePipAspectRatio(): Pair<Int, Int> {
        val state = _uiState.value
        val activeTabId = state.activeTabId
        return if (state.activeMediaTabId == activeTabId && state.activeVideoWidth > 0 && state.activeVideoHeight > 0) {
            computeSafePipAspectRatio(state.activeVideoWidth, state.activeVideoHeight)
        } else {
            16 to 9
        }
    }

    private fun clearMediaStateForTab(tabId: String) {
        sessionManager.clearMediaStateForTab(tabId)
        val wasMediaTab = _uiState.value.activeMediaTabId == tabId
        if (wasMediaTab) {
            _uiState.update {
                if (it.activeMediaTabId == tabId) {
                    it.copy(
                        activeMediaTabId = null,
                        activeMediaTitle = "",
                        isWebMediaPlaying = false,
                        isWebVideoPlaying = false,
                        activeVideoWidth = 0,
                        activeVideoHeight = 0
                    )
                } else it
            }
            BrowserMediaHub.stopMedia(getApplication(), BrowserMediaSource.WEB_MEDIA, tabId)
        }
    }

    fun goHome() {
        val tab = _uiState.value.activeTab ?: return
        val customHome = _uiState.value.preferences.customHomepageUrl.trim()
        if (customHome.isNotEmpty() && !tab.isIncognito && _uiState.value.isOnline) {
            navigateActiveTab(resolveInputToUrl(customHome))
            return
        }
        clearMediaStateForTab(tab.id)
        sessionManager.stopLoading(tab.id)
        _activeTabProgress.value = 0
        _uiState.update { state ->
            state.copy(
                activeOverlay = ActiveOverlay.NONE,
                activeSheet = ActiveBottomSheet.NONE,
                isChromeVisible = true,
                autofillMatchesForActiveTab = emptyList(),
                autofillBannerDismissedForHost = null,
                tabs = state.tabs.map {
                    if (it.id == tab.id) {
                        it.copy(
                            url = "",
                            title = if (it.isIncognito) "Incognito" else "New Tab",
                            isLoading = false,
                            progress = 0,
                            hasError = false,
                            errorDescription = "",
                            errorCode = 0,
                            isOfflineError = false,
                            isSecurityBlocked = false,
                            securityBlockTitle = "",
                            isReaderEligible = false
                        )
                    } else it
                }
            )
        }
    }

    fun goBack(): Boolean {
        val state = _uiState.value
        val tab = state.activeTab ?: return false
        if (!tab.isStartPage && sessionManager.goBack(tab.id)) {
            return true
        }
        // If this tab was opened as a popup / new tab from a parent tab, return directly to the parent tab
        if (state.activeParentTab != null) {
            returnToParentTab(closeCurrentChild = true)
            return true
        }
        if (tab.isStartPage) return false
        // Return cleanly to Start Page when at the root of a tab's navigation stack
        goHome()
        return true
    }

    /**
     * One-tap return from a popup / child tab straight back to the parent tab that opened it.
     */
    fun returnToParentTab(closeCurrentChild: Boolean = true) {
        val state = _uiState.value
        val current = state.activeTab ?: return
        val parent = state.activeParentTab ?: return
        analyticsTracker.recordFeatureUsed(
            "return_to_parent_tab",
            isIncognito = current.isIncognito || parent.isIncognito
        )

        if (!closeCurrentChild) {
            selectTab(parent.id, directionHint = -1)
            return
        }

        sessionManager.destroyTab(current.id)
        val remaining = state.tabs
            .filterNot { it.id == current.id }
            .mapIndexed { idx, tab -> tab.copy(orderIndex = idx) }
        if (current.isIncognito && remaining.none { it.isIncognito }) {
            sessionManager.purgeIncognitoSessionData()
        }
        val remainingGroupIds = remaining.mapNotNull { it.groupId }.toSet()
        val cleanedGroups = state.tabGroups.filter { it.id in remainingGroupIds }
        val nextFilterId = state.activeTabGroupFilterId?.takeIf { fid -> cleanedGroups.any { it.id == fid } }

        _uiState.update { s ->
            val updated = s.copy(
                tabs = remaining,
                tabGroups = cleanedGroups,
                activeTabId = parent.id,
                activeTabGroupFilterId = nextFilterId,
                activeOverlay = ActiveOverlay.NONE,
                activeSheet = ActiveBottomSheet.NONE,
                findInPage = FindInPageState(),
                autofillBannerDismissedForHost = null,
                tabTransitionDirection = -1,
                isChromeVisible = true
            )
            updated.copy(autofillMatchesForActiveTab = computeAutofillMatches(updated))
        }
        sessionManager.syncCookiePolicyForActiveTab(parent.isIncognito)
        sessionManager.pauseInactiveTabs(parent.id)
    }

    fun dismissReturnToParentBanner() {
        val tabId = _uiState.value.activeTabId
        if (tabId.isNotBlank()) {
            updateTab(tabId) { it.copy(isPopupReturnDismissed = true) }
        }
    }

    fun goForward() {
        val tab = _uiState.value.activeTab ?: return
        sessionManager.goForward(tab.id)
    }

    fun reloadOrStop() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isStartPage) return
        if (tab.isLoading) {
            sessionManager.stopLoading(tab.id)
            _activeTabProgress.value = 0
            updateTab(tab.id) { it.copy(isLoading = false, progress = 0) }
        } else {
            reloadActiveTab()
        }
    }

    fun reloadActiveTab() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isStartPage) return
        val shouldLoadByUrl = tab.hasError && (tab.url.startsWith("http://", true) || tab.url.startsWith("https://", true))
        _activeTabProgress.value = 12
        updateTab(tab.id) {
            it.copy(
                hasError = false,
                errorDescription = "",
                errorCode = 0,
                isOfflineError = false,
                isSecurityBlocked = false,
                securityBlockTitle = "",
                isLoading = true,
                progress = 12,
                blockedCount = 0,
                strippedParamsCount = 0,
                popupsBlockedCount = 0
            )
        }
        if (shouldLoadByUrl) {
            sessionManager.loadUrl(
                tabId = tab.id,
                url = tab.url,
                isIncognito = tab.isIncognito,
                isDesktopMode = tab.isDesktopMode,
                textZoomPercent = tab.textZoomPercent
            )
        } else {
            sessionManager.reload(tab.id)
        }
    }

    fun markClipboardUrlConsumed(url: String) {
        val clean = url.trim()
        if (clean.isEmpty()) return
        val updated = (_uiState.value.consumedClipboardUrls + clean).toList().takeLast(24).toSet()
        if (updated == _uiState.value.consumedClipboardUrls) return
        _uiState.update { it.copy(consumedClipboardUrls = updated) }
        viewModelScope.launch(Dispatchers.IO) {
            clipboardPrefs.edit().putStringSet("consumed_urls", updated).apply()
        }
    }

    fun openTabHistorySheet() {
        val tab = _uiState.value.activeTab ?: return
        val historyItems = sessionManager.getTabHistory(tab.id)
        if (historyItems.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    tabHistoryEntries = historyItems,
                    activeSheet = ActiveBottomSheet.TAB_HISTORY
                )
            }
        }
    }

    fun navigateToTabHistoryIndex(index: Int) {
        val tab = _uiState.value.activeTab ?: return
        sessionManager.goToHistoryIndex(tab.id, index)
        _uiState.update { it.copy(activeSheet = ActiveBottomSheet.NONE) }
    }

    fun swipeSwitchTab(direction: Int) {
        val state = _uiState.value
        if (!state.preferences.swipeTabsEnabled) return
        val active = state.activeTab ?: return
        val siblings = state.tabs.filter { it.isIncognito == active.isIncognito }.sortedBy { it.orderIndex }
        if (siblings.size <= 1) return
        val currentIdx = siblings.indexOfFirst { it.id == active.id }
        if (currentIdx == -1) return
        val nextIdx = (currentIdx + direction).coerceIn(0, siblings.lastIndex)
        if (nextIdx != currentIdx) {
            selectTab(siblings[nextIdx].id, directionHint = if (direction >= 0) 1 else -1)
        }
    }

    // --- Tab Management: Switcher, Groups, Drag-and-Drop Reorder, Multi-Select Bulk Close ---

    fun openTabSwitcher() {
        analyticsTracker.recordFeatureUsed("tab_switcher")
        captureActiveTabThumbnail()
        val isIncognito = _uiState.value.activeTab?.isIncognito ?: false
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.TAB_SWITCHER,
                activeSheet = ActiveBottomSheet.NONE,
                tabSwitcherIncognitoSegment = isIncognito,
                tabSearchQuery = "",
                isTabMultiSelectMode = false,
                selectedTabIds = emptySet(),
                isChromeVisible = true
            )
        }
    }

    fun setTabSearchQuery(query: String) {
        _uiState.update { it.copy(tabSearchQuery = query) }
    }

    fun setTabSwitcherSegment(incognito: Boolean) {
        _uiState.update {
            it.copy(
                tabSwitcherIncognitoSegment = incognito,
                activeTabGroupFilterId = null,
                isTabMultiSelectMode = false,
                selectedTabIds = emptySet()
            )
        }
    }

    fun setTabGroupFilter(groupId: String?) {
        _uiState.update { state ->
            val next = if (state.activeTabGroupFilterId == groupId) null else groupId
            state.copy(activeTabGroupFilterId = next)
        }
    }

    fun toggleTabLayoutMode() {
        val next = if (_uiState.value.effectiveTabLayout == TabLayoutMode.GRID) {
            TabLayoutMode.LIST
        } else {
            TabLayoutMode.GRID
        }
        _uiState.update { it.copy(tabLayoutOverride = next) }
        updatePreferences { it.copy(tabLayoutMode = next) }
    }

    fun createNewTab(
        url: String = "",
        isIncognito: Boolean = false,
        groupId: String? = null,
        switchToTab: Boolean = true,
        parentTabId: String? = null
    ): TabSession {
        captureActiveTabThumbnail()
        val state = _uiState.value
        val nextIndex = (state.tabs.maxOfOrNull { it.orderIndex } ?: -1) + 1
        val sanitized = if (url.isNotBlank()) shieldEngine.sanitizeTrackingParameters(url) else null
        val targetUrl = sanitized?.cleanUrl ?: url
        if (!isIncognito && (sanitized?.strippedCount ?: 0) > 0) {
            recordBlockedTelemetry(sanitized!!.strippedCount.toLong())
        }
        val resolvedParentId = parentTabId?.takeIf { pid -> state.tabs.any { it.id == pid } }
        val newTab = TabSession(
            orderIndex = nextIndex,
            groupId = groupId,
            url = targetUrl,
            title = if (targetUrl.isBlank()) (if (isIncognito) "Incognito" else "New Tab") else targetUrl,
            isIncognito = isIncognito,
            isDesktopMode = state.preferences.defaultDesktopMode,
            textZoomPercent = state.preferences.defaultTextZoomPercent,
            strippedParamsCount = sanitized?.strippedCount ?: 0,
            isLoading = targetUrl.isNotBlank(),
            parentTabId = resolvedParentId
        )
        analyticsTracker.recordTabOpened(isIncognito = isIncognito, isPopupChild = resolvedParentId != null)
        _uiState.update { s ->
            s.copy(
                tabs = s.tabs + newTab,
                activeTabId = if (switchToTab) newTab.id else s.activeTabId,
                activeOverlay = if (switchToTab) ActiveOverlay.NONE else s.activeOverlay,
                activeSheet = ActiveBottomSheet.NONE,
                tabSwitcherIncognitoSegment = if (switchToTab) isIncognito else s.tabSwitcherIncognitoSegment,
                tabTransitionDirection = if (switchToTab) {
                    if (resolvedParentId != null) 1 else 0
                } else s.tabTransitionDirection,
                isChromeVisible = true
            )
        }
        if (targetUrl.isNotBlank()) {
            sessionManager.loadUrl(newTab.id, targetUrl, isIncognito, newTab.isDesktopMode, newTab.textZoomPercent)
        }
        if (switchToTab) {
            sessionManager.syncCookiePolicyForActiveTab(isIncognito)
            sessionManager.pauseInactiveTabs(newTab.id)
        }
        return newTab
    }

    fun selectTab(tabId: String, directionHint: Int? = null) {
        captureActiveTabThumbnail()
        var targetIncognito = false
        val previousState = _uiState.value
        val wasTabChanged = previousState.activeTabId != tabId
        val computedDirection = directionHint ?: when {
            previousState.activeOverlay == ActiveOverlay.TAB_SWITCHER -> 0
            else -> {
                val oldIdx = previousState.tabs.indexOfFirst { it.id == previousState.activeTabId }
                val newIdx = previousState.tabs.indexOfFirst { it.id == tabId }
                when {
                    oldIdx == -1 || newIdx == -1 || oldIdx == newIdx -> 0
                    newIdx > oldIdx -> 1
                    else -> -1
                }
            }
        }
        val previousIncognito = previousState.activeTab?.isIncognito == true
        val targetTabIncognito = previousState.tabs.firstOrNull { it.id == tabId }?.isIncognito == true
        if (wasTabChanged) {
            analyticsTracker.recordTabSwitched(
                source = if (directionHint != null) "swipe" else "switcher",
                isIncognito = previousIncognito || targetTabIncognito
            )
        }
        _uiState.update { state ->
            targetIncognito = state.tabs.firstOrNull { it.id == tabId }?.isIncognito ?: false
            val updated = state.copy(
                activeTabId = tabId,
                activeOverlay = ActiveOverlay.NONE,
                activeSheet = ActiveBottomSheet.NONE,
                isTabMultiSelectMode = false,
                selectedTabIds = emptySet(),
                findInPage = FindInPageState(),
                autofillBannerDismissedForHost = null,
                tabTransitionDirection = computedDirection,
                isChromeVisible = true
            )
            updated.copy(autofillMatchesForActiveTab = computeAutofillMatches(updated))
        }
        val selectedTab = _uiState.value.tabs.firstOrNull { it.id == tabId }
        if (selectedTab != null && !selectedTab.isStartPage && !sessionManager.hasWebView(tabId)) {
            val restoredFromBundle = sessionManager.restoreOrLoadTab(
                tabId = selectedTab.id,
                fallbackUrl = selectedTab.url,
                isIncognito = selectedTab.isIncognito,
                isDesktopMode = selectedTab.isDesktopMode,
                textZoomPercent = selectedTab.textZoomPercent
            )
            if (!restoredFromBundle) {
                _activeTabProgress.value = 10
                updateTab(tabId) { it.copy(isLoading = true, progress = 10) }
            } else {
                _activeTabProgress.value = 0
            }
        } else {
            _activeTabProgress.value = if (selectedTab?.isLoading == true) selectedTab.progress else 0
        }
        sessionManager.syncCookiePolicyForActiveTab(targetIncognito)
        sessionManager.pauseInactiveTabs(tabId)
    }

    fun closeTab(tabId: String) {
        closeTabs(setOf(tabId))
    }

    fun closeTabs(tabIds: Set<String>) {
        if (tabIds.isEmpty()) return
        val state = _uiState.value
        val closing = state.tabs.filter { it.id in tabIds }
        if (closing.isEmpty()) return

        // Never store closed Incognito tabs in the Undo buffer
        closedTabUndoBuffer.clear()
        val restorableClosing = closing.filterNot { it.isIncognito }
        closedTabUndoBuffer.addAll(
            restorableClosing.map {
                ClosedTabRecord(it.url, it.title, it.isIncognito, it.groupId, it.isDesktopMode)
            }
        )

        closing.forEach { closed ->
            sessionManager.destroyTab(closed.id)
            clearMediaStateForTab(closed.id)
        }

        val remaining = state.tabs.filterNot { it.id in tabIds }
            .mapIndexed { idx, tab -> tab.copy(orderIndex = idx) }
            .toMutableList()

        // Purge Incognito session data if all incognito tabs are now closed
        val hadIncognito = closing.any { it.isIncognito }
        if (hadIncognito && remaining.none { it.isIncognito }) {
            sessionManager.purgeIncognitoSessionData()
        }

        // Always keep at least one normal tab alive
        if (remaining.isEmpty()) {
            remaining.add(
                TabSession(
                    orderIndex = 0,
                    isDesktopMode = state.preferences.defaultDesktopMode,
                    textZoomPercent = state.preferences.defaultTextZoomPercent
                )
            )
        }

        val newActiveId = if (state.activeTabId in tabIds) {
            val activeClosing = closing.firstOrNull { it.id == state.activeTabId } ?: closing.first()
            val parentStillOpen = activeClosing.parentTabId?.takeIf { pid -> remaining.any { it.id == pid } }
            parentStillOpen
                ?: remaining.lastOrNull { it.isIncognito == activeClosing.isIncognito }?.id
                ?: remaining.last().id
        } else {
            state.activeTabId
        }
        val newActiveIsIncognito = remaining.firstOrNull { it.id == newActiveId }?.isIncognito ?: false

        // Clear group filter if the filtered group no longer has tabs
        val remainingGroupIds = remaining.mapNotNull { it.groupId }.toSet()
        val cleanedGroups = state.tabGroups.filter { it.id in remainingGroupIds }
        val nextFilterId = state.activeTabGroupFilterId?.takeIf { fid -> cleanedGroups.any { it.id == fid } }

        val label = if (closing.size == 1) {
            if (closing.first().isIncognito) "Closed private tab & wiped data" else "Closed tab"
        } else {
            "Closed ${closing.size} tabs"
        }
        _uiState.update {
            it.copy(
                tabs = remaining,
                tabGroups = cleanedGroups,
                activeTabId = newActiveId,
                activeTabGroupFilterId = nextFilterId,
                isTabMultiSelectMode = false,
                selectedTabIds = emptySet(),
                tabTransitionDirection = if (state.activeTabId in tabIds) -1 else it.tabTransitionDirection,
                snackbarMessage = label,
                canUndoClosedTabs = restorableClosing.isNotEmpty()
            )
        }
        sessionManager.syncCookiePolicyForActiveTab(newActiveIsIncognito)
        sessionManager.pauseInactiveTabs(newActiveId)
    }

    fun undoCloseTabs() {
        if (closedTabUndoBuffer.isEmpty()) return
        val toRestore = closedTabUndoBuffer.toList()
        closedTabUndoBuffer.clear()
        var lastRestoredId = _uiState.value.activeTabId
        toRestore.forEach { rec ->
            val restored = createNewTab(
                url = rec.url,
                isIncognito = rec.isIncognito,
                groupId = rec.groupId,
                switchToTab = false
            )
            lastRestoredId = restored.id
        }
        _uiState.update {
            it.copy(
                activeTabId = lastRestoredId,
                canUndoClosedTabs = false,
                snackbarMessage = null
            )
        }
    }

    fun reorderTab(fromTabId: String, toTabId: String) {
        if (fromTabId == toTabId) return
        _uiState.update { state ->
            val ordered = state.tabs.sortedBy { it.orderIndex }.toMutableList()
            val fromIndex = ordered.indexOfFirst { it.id == fromTabId }
            val toIndex = ordered.indexOfFirst { it.id == toTabId }
            if (fromIndex == -1 || toIndex == -1) return@update state
            val moved = ordered.removeAt(fromIndex)
            val targetGroupId = ordered.getOrNull(toIndex.coerceAtMost(ordered.lastIndex))?.groupId
            ordered.add(toIndex, moved.copy(groupId = targetGroupId ?: moved.groupId))
            state.copy(tabs = ordered.mapIndexed { idx, tab -> tab.copy(orderIndex = idx) })
        }
    }

    // --- Tab Groups ---

    fun createTabGroup(name: String, color: TabGroupColor, tabIds: Set<String>, isIncognito: Boolean) {
        val cleanName = name.trim().ifBlank { "Category" }
        val group = TabGroup(name = cleanName, color = color, isIncognito = isIncognito)
        _uiState.update { state ->
            state.copy(
                tabGroups = state.tabGroups + group,
                tabs = state.tabs.map { if (it.id in tabIds) it.copy(groupId = group.id) else it },
                isTabMultiSelectMode = false,
                selectedTabIds = emptySet(),
                snackbarMessage = "Created category \"$cleanName\"",
                canUndoClosedTabs = false
            )
        }
    }

    /**
     * Automatically organizes ungrouped tabs in the current segment (Normal or Incognito)
     * into color-coded tab groups by registrable site (2+ tabs sharing the same domain, or
     * matching an existing site group).
     */
    fun autoGroupTabsBySite(isIncognitoSegment: Boolean) {
        val state = _uiState.value
        val segmentTabs = state.tabs.filter { it.isIncognito == isIncognitoSegment && !it.isStartPage }
        if (segmentTabs.isEmpty()) {
            showMessage("No open web tabs to auto-group")
            return
        }

        fun extractSiteGroupName(url: String): String {
            val host = SwiftShieldEngine.normalizeHost(url)
            if (host.isBlank()) return ""
            val parts = host.split('.').filter { it.isNotBlank() }
            val core = when {
                parts.size >= 3 && "${parts[parts.size - 2]}.${parts.last()}" in setOf("co.uk", "co.in", "com.au", "co.jp") ->
                    parts[parts.size - 3]
                parts.size >= 2 -> parts[parts.size - 2]
                else -> parts.first()
            }
            return core.replaceFirstChar { it.uppercase() }
        }

        val existingGroupsByLowerName = state.tabGroups
            .filter { it.isIncognito == isIncognitoSegment }
            .associateBy { it.name.lowercase() }

        val ungroupedBySite = segmentTabs
            .filter { it.groupId == null }
            .groupBy { extractSiteGroupName(it.url) }
            .filterKeys { it.isNotBlank() }

        val newGroups = mutableListOf<TabGroup>()
        val assignments = mutableMapOf<String, String>()
        val palette = TabGroupColor.entries
        var colorCursor = state.tabGroups.size

        ungroupedBySite.forEach { (siteName, siteTabs) ->
            val existing = existingGroupsByLowerName[siteName.lowercase()]
            if (existing != null) {
                siteTabs.forEach { assignments[it.id] = existing.id }
            } else if (siteTabs.size >= 2) {
                val color = palette[(colorCursor++) % palette.size]
                val group = TabGroup(
                    name = siteName,
                    color = color,
                    isIncognito = isIncognitoSegment
                )
                newGroups.add(group)
                siteTabs.forEach { assignments[it.id] = group.id }
            }
        }

        if (assignments.isEmpty()) {
            showMessage("Open 2 or more tabs from the same site to auto-group")
            return
        }

        _uiState.update { cur ->
            cur.copy(
                tabGroups = cur.tabGroups + newGroups,
                tabs = cur.tabs.map { tab ->
                    val targetGroup = assignments[tab.id]
                    if (targetGroup != null) tab.copy(groupId = targetGroup) else tab
                },
                snackbarMessage = "Auto-grouped ${assignments.size} tabs into ${newGroups.size.coerceAtLeast(1)} site group${if (newGroups.size == 1) "" else "s"}",
                canUndoClosedTabs = false
            )
        }
    }

    fun applyPrivacyLevel(level: PrivacyLevel) {
        updatePreferences { prefs ->
            when (level) {
                PrivacyLevel.STANDARD -> prefs.copy(
                    privacyLevel = PrivacyLevel.STANDARD,
                    shieldEnabledGlobally = true,
                    cosmeticBlockingEnabled = true,
                    stripTrackingParamsEnabled = true,
                    blockPopupsAndRedirects = true,
                    blockAds = true,
                    blockTrackers = true,
                    blockSocial = false,
                    blockAnnoyances = true,
                    httpsOnlyMode = true,
                    blockThirdPartyCookies = false,
                    sendDoNotTrack = true,
                    sendGlobalPrivacyControl = true,
                    enableWebRtcProtection = false,
                    enableAntiFingerprinting = false,
                    mixedContentPolicy = MixedContentPolicy.COMPATIBILITY,
                    secureDnsProvider = SecureDnsProvider.SYSTEM,
                    clearCacheOnExit = false
                )
                PrivacyLevel.STRICT -> prefs.copy(
                    privacyLevel = PrivacyLevel.STRICT,
                    shieldEnabledGlobally = true,
                    cosmeticBlockingEnabled = true,
                    stripTrackingParamsEnabled = true,
                    blockPopupsAndRedirects = true,
                    blockAds = true,
                    blockTrackers = true,
                    blockSocial = true,
                    blockAnnoyances = true,
                    httpsOnlyMode = true,
                    blockThirdPartyCookies = true,
                    sendDoNotTrack = true,
                    sendGlobalPrivacyControl = true,
                    enableWebRtcProtection = true,
                    enableAntiFingerprinting = true,
                    mixedContentPolicy = MixedContentPolicy.NEVER_ALLOW,
                    secureDnsProvider = SecureDnsProvider.CLOUDFLARE,
                    clearCacheOnExit = false
                )
                PrivacyLevel.PARANOID -> prefs.copy(
                    privacyLevel = PrivacyLevel.PARANOID,
                    shieldEnabledGlobally = true,
                    cosmeticBlockingEnabled = true,
                    stripTrackingParamsEnabled = true,
                    blockPopupsAndRedirects = true,
                    blockAds = true,
                    blockTrackers = true,
                    blockSocial = true,
                    blockAnnoyances = true,
                    httpsOnlyMode = true,
                    blockThirdPartyCookies = true,
                    sendDoNotTrack = true,
                    sendGlobalPrivacyControl = true,
                    enableWebRtcProtection = true,
                    enableAntiFingerprinting = true,
                    safeBrowsingWarningsEnabled = true,
                    mixedContentPolicy = MixedContentPolicy.NEVER_ALLOW,
                    secureDnsProvider = SecureDnsProvider.QUAD9,
                    clearCacheOnExit = true,
                    allowGeolocationGlobally = false
                )
            }
        }
        analyticsTracker.recordFeatureUsed("privacy_level_${level.name.lowercase()}")
        showMessage("Privacy level set to ${level.label}")
    }

    fun onPipModeChanged(inPip: Boolean) {
        val activeId = _uiState.value.activeTabId
        if (activeId.isNotBlank()) {
            sessionManager.setPipModeForTab(
                tabId = activeId,
                inPip = inPip,
                isNativeFullscreen = _fullscreenCustomView.value != null
            )
        }
    }

    fun assignTabToGroup(tabId: String, groupId: String?) {
        val groupName = groupId?.let { id -> _uiState.value.tabGroups.firstOrNull { it.id == id }?.name }
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { if (it.id == tabId) it.copy(groupId = groupId) else it },
                snackbarMessage = if (groupName != null) "Added tab to \"$groupName\"" else "Removed tab from category",
                canUndoClosedTabs = false
            )
        }
    }

    fun ungroupCategory(groupId: String) {
        val groupName = _uiState.value.tabGroups.firstOrNull { it.id == groupId }?.name ?: "category"
        _uiState.update { state ->
            state.copy(
                tabGroups = state.tabGroups.filterNot { it.id == groupId },
                tabs = state.tabs.map { if (it.groupId == groupId) it.copy(groupId = null) else it },
                activeTabGroupFilterId = if (state.activeTabGroupFilterId == groupId) null else state.activeTabGroupFilterId,
                snackbarMessage = "Ungrouped \"$groupName\" (tabs kept open)",
                canUndoClosedTabs = false
            )
        }
    }

    fun renameAndRecolorGroup(groupId: String, newName: String, newColor: TabGroupColor) {
        _uiState.update { state ->
            state.copy(
                tabGroups = state.tabGroups.map {
                    if (it.id == groupId) it.copy(name = newName.trim().ifBlank { it.name }, color = newColor) else it
                }
            )
        }
    }

    fun toggleGroupCollapsed(groupId: String) {
        _uiState.update { state ->
            state.copy(
                tabGroups = state.tabGroups.map {
                    if (it.id == groupId) it.copy(isCollapsed = !it.isCollapsed) else it
                }
            )
        }
    }

    fun closeTabGroup(groupId: String) {
        val ids = _uiState.value.tabs.filter { it.groupId == groupId }.map { it.id }.toSet()
        if (ids.isEmpty()) {
            ungroupCategory(groupId)
        } else {
            closeTabs(ids)
        }
    }

    // --- Multi-Select Bulk Tab Operations ---

    fun setTabMultiSelectMode(enabled: Boolean, initialTabId: String? = null) {
        _uiState.update {
            it.copy(
                isTabMultiSelectMode = enabled,
                selectedTabIds = if (enabled && initialTabId != null) setOf(initialTabId) else emptySet()
            )
        }
    }

    fun toggleTabSelected(tabId: String) {
        _uiState.update { state ->
            val next = state.selectedTabIds.toMutableSet()
            if (!next.add(tabId)) next.remove(tabId)
            state.copy(
                isTabMultiSelectMode = next.isNotEmpty() || state.isTabMultiSelectMode,
                selectedTabIds = next
            )
        }
    }

    fun selectAllTabsInCurrentSegment() {
        val state = _uiState.value
        val segmentIds = state.tabs.filter { it.isIncognito == state.tabSwitcherIncognitoSegment }.map { it.id }.toSet()
        val allSelected = segmentIds.isNotEmpty() && state.selectedTabIds.containsAll(segmentIds)
        _uiState.update {
            it.copy(
                isTabMultiSelectMode = true,
                selectedTabIds = if (allSelected) emptySet() else segmentIds
            )
        }
    }

    fun closeSelectedTabs() {
        closeTabs(_uiState.value.selectedTabIds)
    }

    fun closeOtherTabsInSegment() {
        val state = _uiState.value
        val keepId = state.activeTabId
        val toClose = state.tabs
            .filter { it.isIncognito == state.tabSwitcherIncognitoSegment && it.id != keepId }
            .map { it.id }
            .toSet()
        closeTabs(toClose)
    }

    fun closeAllTabsInSegment() {
        val state = _uiState.value
        val toClose = state.tabs
            .filter { it.isIncognito == state.tabSwitcherIncognitoSegment }
            .map { it.id }
            .toSet()
        closeTabs(toClose)
    }

    // --- Page Features: Desktop Mode, Zoom, Find-in-Page, Reader View, View Source, Print ---

    fun toggleDesktopModeForActiveTab() {
        val tab = _uiState.value.activeTab ?: return
        val next = !tab.isDesktopMode
        val rewrittenUrl = sessionManager.setDesktopMode(tab.id, next)
        updateTab(tab.id) {
            it.copy(
                isDesktopMode = next,
                url = rewrittenUrl ?: it.url,
                isLoading = if (rewrittenUrl != null) true else it.isLoading
            )
        }
        showMessage(if (next) "Desktop site enabled" else "Mobile site enabled")
    }

    fun setZoomForActiveTab(zoomPercent: Int) {
        val tab = _uiState.value.activeTab ?: return
        val clamped = zoomPercent.coerceIn(50, 200)
        updateTab(tab.id) { it.copy(textZoomPercent = clamped) }
        sessionManager.setTextZoom(tab.id, clamped)
    }

    fun openFindInPage() {
        _uiState.update {
            it.copy(
                activeSheet = ActiveBottomSheet.NONE,
                findInPage = FindInPageState(isActive = true),
                isChromeVisible = true
            )
        }
    }

    fun updateFindInPageQuery(query: String) {
        val tab = _uiState.value.activeTab ?: return
        _uiState.update { it.copy(findInPage = it.findInPage.copy(query = query)) }
        sessionManager.findInPage(tab.id, query)
    }

    fun findNextMatch(forward: Boolean) {
        val tab = _uiState.value.activeTab ?: return
        sessionManager.findNext(tab.id, forward)
    }

    fun closeFindInPage() {
        _uiState.value.activeTab?.let { sessionManager.clearFindMatches(it.id) }
        _uiState.update { it.copy(findInPage = FindInPageState()) }
    }

    fun openReaderView() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isStartPage) {
            showMessage("Open an article page to use Reading Mode")
            return
        }
        analyticsTracker.recordFeatureUsed("reader_view", isIncognito = tab.isIncognito)
        readerTtsController.stopAndHide()
        _uiState.update {
            it.copy(
                activeSheet = ActiveBottomSheet.NONE,
                activeOverlay = ActiveOverlay.READER_VIEW,
                isExtractingReader = true,
                activeReaderFromOffline = false,
                readerArticle = null
            )
        }
        sessionManager.extractReaderArticle(tab.id) { jsonStr ->
            val article = parseReaderJson(jsonStr, tab.url, tab.title)
            readerTtsController.prepareArticle(article)
            _uiState.update {
                it.copy(
                    isExtractingReader = false,
                    readerArticle = article
                )
            }
        }
    }

    // --- Offline Reading List ---

    fun openReadingList() {
        analyticsTracker.recordFeatureUsed("reading_list")
        readerTtsController.stopAndHide()
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.READING_LIST,
                activeSheet = ActiveBottomSheet.NONE,
                isChromeVisible = true
            )
        }
    }

    fun saveActivePageToReadingList() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isStartPage || !tab.url.startsWith("http")) {
            showMessage("Open a webpage to save it offline")
            return
        }
        analyticsTracker.recordFeatureUsed("reading_list_save", isIncognito = tab.isIncognito)
        _uiState.update { it.copy(activeSheet = ActiveBottomSheet.NONE) }
        sessionManager.extractReaderArticle(tab.id) { jsonStr ->
            val parsed = parseReaderJson(jsonStr, tab.url, tab.title)
            val fallbackArticle = parsed ?: ReaderArticle(
                title = tab.title.ifBlank { tab.displayHost },
                byline = "",
                siteName = tab.displayHost,
                url = tab.url,
                wordCount = 0,
                blocks = listOf(
                    ReaderBlock(
                        kind = "paragraph",
                        text = "Saved link snapshot for ${tab.title.ifBlank { tab.displayHost }} (${tab.url}). Open live page when online to view full dynamic media."
                    )
                )
            )
            persistArticleToReadingList(fallbackArticle)
        }
    }

    fun saveCurrentReaderArticleToReadingList() {
        val article = _uiState.value.readerArticle ?: return
        val isIncognito = _uiState.value.activeTab?.isIncognito == true
        analyticsTracker.recordFeatureUsed("reading_list_save", isIncognito = isIncognito)
        persistArticleToReadingList(article)
    }

    private fun persistArticleToReadingList(article: ReaderArticle) {
        viewModelScope.launch(Dispatchers.IO) {
            val blocksArray = JSONArray()
            article.blocks.forEach { block ->
                blocksArray.put(
                    JSONObject().apply {
                        put("kind", block.kind)
                        put("text", block.text)
                    }
                )
            }
            val excerpt = article.blocks
                .firstOrNull { it.kind == "paragraph" && it.text.length >= 24 }
                ?.text
                ?.take(180)
                ?: article.blocks.firstOrNull()?.text?.take(180).orEmpty()

            val entity = ReadingListEntity(
                url = article.url,
                title = article.title.ifBlank { SwiftShieldEngine.normalizeHost(article.url) },
                siteName = article.siteName.ifBlank { SwiftShieldEngine.normalizeHost(article.url) },
                byline = article.byline,
                publishedDate = article.publishedDate,
                leadImageUrl = article.leadImageUrl,
                excerpt = excerpt,
                wordCount = article.wordCount,
                readingMinutes = article.readingMinutes,
                blocksJson = blocksArray.toString(),
                isRead = false
            )
            repository.saveReadingListItem(entity)
            showMessage("Saved \"${entity.title.take(36)}\" for offline reading")
        }
    }

    fun openOfflineReadingListItem(item: ReadingListEntity) {
        analyticsTracker.recordFeatureUsed("reading_list_open_offline")
        val blocks = runCatching {
            val arr = JSONArray(item.blocksJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val text = obj.optString("text", "").trim()
                    if (text.isNotEmpty()) {
                        add(ReaderBlock(kind = obj.optString("kind", "paragraph"), text = text))
                    }
                }
            }
        }.getOrDefault(emptyList())

        val article = ReaderArticle(
            title = item.title,
            byline = item.byline,
            siteName = item.siteName.ifBlank { SwiftShieldEngine.normalizeHost(item.url) },
            url = item.url,
            wordCount = item.wordCount,
            blocks = blocks.ifEmpty {
                listOf(ReaderBlock("paragraph", item.excerpt.ifBlank { item.url }))
            },
            publishedDate = item.publishedDate,
            leadImageUrl = item.leadImageUrl
        )
        readerTtsController.stopAndHide()
        readerTtsController.prepareArticle(article)
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.READER_VIEW,
                activeSheet = ActiveBottomSheet.NONE,
                isExtractingReader = false,
                activeReaderFromOffline = true,
                readerArticle = article
            )
        }
        if (!item.isRead) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.setReadingListRead(item.id, true)
            }
        }
    }

    fun toggleReadingListRead(item: ReadingListEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setReadingListRead(item.id, !item.isRead)
        }
    }

    fun deleteReadingListItem(item: ReadingListEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteReadingListItem(item.id)
            showMessage("Removed from Reading List")
        }
    }

    fun clearReadReadingListItems() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearReadReadingListItems()
            showMessage("Cleared read articles")
        }
    }

    // --- Reader Mode Text-to-Speech ---

    fun toggleReaderTtsBar() {
        val isIncognito = _uiState.value.activeTab?.isIncognito == true
        analyticsTracker.recordFeatureUsed("reader_tts", isIncognito = isIncognito)
        readerTtsController.toggleBarVisibility(_uiState.value.readerArticle)
    }

    fun ttsTogglePlayPause() {
        readerTtsController.togglePlayPause(_uiState.value.readerArticle)
    }

    fun ttsSkipNext() {
        readerTtsController.skipNext()
    }

    fun ttsSkipPrevious() {
        readerTtsController.skipPrevious()
    }

    fun ttsCycleSpeed() {
        readerTtsController.cycleSpeechRate()
    }

    fun ttsStop() {
        readerTtsController.stopAndHide()
    }

    // --- Per-Site Permissions Panel ---

    fun openSitePermissionsSheet() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isStartPage) {
            showMessage("Open a website to manage per-site permissions")
            return
        }
        analyticsTracker.recordFeatureUsed("site_permissions", isIncognito = tab.isIncognito)
        _uiState.update {
            it.copy(
                activeSheet = ActiveBottomSheet.SITE_PERMISSIONS,
                isChromeVisible = true
            )
        }
    }

    fun updateSitePermissionForActiveHost(
        transform: (SitePermissionEntity) -> SitePermissionEntity,
        reloadAfter: Boolean = false
    ) {
        val tab = _uiState.value.activeTab ?: return
        val host = SwiftShieldEngine.normalizeHost(tab.url)
        if (host.isBlank()) return
        val current = _uiState.value.sitePermissionsByHost[host] ?: SitePermissionEntity(host = host)
        val updated = transform(current).copy(host = host)
        viewModelScope.launch(Dispatchers.IO) {
            repository.upsertSitePermission(updated)
        }
        if (reloadAfter) {
            viewModelScope.launch {
                delay(120)
                sessionManager.reload(tab.id)
            }
        }
    }

    fun resetSitePermissionsForActiveHost() {
        val tab = _uiState.value.activeTab ?: return
        val host = SwiftShieldEngine.normalizeHost(tab.url)
        if (host.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.resetSitePermission(host)
        }
        showMessage("Permissions reset for $host")
        viewModelScope.launch {
            delay(120)
            sessionManager.reload(tab.id)
        }
    }

    fun resolvePendingSitePermission(allow: Boolean, rememberChoice: Boolean) {
        val prompt = _uiState.value.pendingSitePermissionPrompt ?: return
        _uiState.update { it.copy(pendingSitePermissionPrompt = null) }
        sessionManager.resolvePendingSitePermission(prompt.id, allow)
        if (rememberChoice && prompt.host.isNotBlank()) {
            val policy = if (allow) SitePermissionPolicy.ALLOW.name else SitePermissionPolicy.BLOCK.name
            val existing = _uiState.value.sitePermissionsByHost[prompt.host] ?: SitePermissionEntity(host = prompt.host)
            var next = existing
            prompt.requestedKinds.forEach { kind ->
                next = when (kind) {
                    SitePermissionKind.CAMERA -> next.copy(camera = policy)
                    SitePermissionKind.MICROPHONE -> next.copy(microphone = policy)
                    SitePermissionKind.LOCATION -> next.copy(location = policy)
                }
            }
            viewModelScope.launch(Dispatchers.IO) {
                repository.upsertSitePermission(next)
            }
        }
    }

    // --- Safe Browsing Threat Warning Controls ---

    fun safeBrowsingBackToSafety() {
        val tab = _uiState.value.activeTab ?: return
        sessionManager.resolveSafeBrowsingWarning(tab.id, proceedAnyway = false, targetUrl = tab.safeBrowsingUrl)
        if (sessionManager.goBack(tab.id)) {
            updateTab(tab.id) {
                it.copy(
                    hasError = false,
                    isSecurityBlocked = false,
                    isSafeBrowsingWarning = false,
                    safeBrowsingThreatBadge = "",
                    safeBrowsingUrl = ""
                )
            }
        } else {
            goHome()
        }
    }

    fun safeBrowsingProceedAnyway() {
        val tab = _uiState.value.activeTab ?: return
        val target = tab.safeBrowsingUrl.ifBlank { tab.url }
        updateTab(tab.id) {
            it.copy(
                hasError = false,
                isSecurityBlocked = false,
                isSafeBrowsingWarning = false,
                safeBrowsingThreatBadge = "",
                isLoading = true,
                progress = 15
            )
        }
        sessionManager.resolveSafeBrowsingWarning(tab.id, proceedAnyway = true, targetUrl = target)
    }

    // --- Long-Press Home Screen Launcher Shortcuts ---

    fun handleLauncherShortcut(action: String) {
        analyticsTracker.recordFeatureUsed(
            "launcher_shortcut",
            isIncognito = action == MainActivity.ACTION_SHORTCUT_INCOGNITO
        )
        when (action) {
            MainActivity.ACTION_SHORTCUT_NEW_TAB -> {
                createNewTab(url = "", isIncognito = false, switchToTab = true)
            }
            MainActivity.ACTION_SHORTCUT_INCOGNITO -> {
                createNewTab(url = "", isIncognito = true, switchToTab = true)
            }
            MainActivity.ACTION_SHORTCUT_READING_LIST -> {
                openReadingList()
            }
        }
    }

    fun openViewSource() {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isStartPage) return
        _uiState.update {
            it.copy(
                activeSheet = ActiveBottomSheet.NONE,
                activeOverlay = ActiveOverlay.VIEW_SOURCE,
                isExtractingSource = true,
                pageSourceCode = ""
            )
        }
        sessionManager.extractPageSource(tab.id) { html ->
            _uiState.update { it.copy(isExtractingSource = false, pageSourceCode = html) }
        }
    }

    fun printActivePage(activityContext: Context) {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isStartPage) return
        _uiState.update { it.copy(activeSheet = ActiveBottomSheet.NONE) }
        sessionManager.printCurrentPage(activityContext, tab.id, tab.title)
    }

    /** Chrome/Safari-inspired one-tap web page translator */
    fun translateActivePage() {
        val state = _uiState.value
        val tab = state.activeTab ?: return
        if (tab.isStartPage || !tab.url.startsWith("http")) return
        val selectedLang = AppLanguage.fromTag(state.preferences.appLanguageTag)
        val effectiveLang = AppLanguage.resolveEffective(selectedLang)
        val targetCode = AppLanguage.translateTargetCode(selectedLang)
        val translatedUrl = "https://translate.google.com/translate?sl=auto&tl=$targetCode&u=${Uri.encode(tab.url)}"
        navigateActiveTab(translatedUrl)
        showMessage("${effectiveLang.nativeName} • Translate")
    }

    /** Arc/Brave-inspired one-tap mode switch between Standard and Incognito right from Start Page */
    fun switchBrowsingMode(incognito: Boolean) {
        val state = _uiState.value
        val existing = state.tabs.lastOrNull { it.isIncognito == incognito }
        if (existing != null) {
            selectTab(existing.id)
        } else {
            createNewTab(isIncognito = incognito, switchToTab = true)
        }
    }

    /** Vivaldi/Opera-inspired quick Search Engine cycler directly from the Start Page search pill */
    fun cycleSearchEngine() {
        val state = _uiState.value
        val engines = state.searchEngines
        if (engines.size <= 1) return
        val currentIdx = engines.indexOfFirst { it.id == state.activeSearchEngine.id }.coerceAtLeast(0)
        val nextEngine = engines[(currentIdx + 1) % engines.size]
        selectDefaultSearchEngine(nextEngine.id)
        showMessage("Search engine: ${nextEngine.name}")
    }

    /** DuckDuckGo-inspired one-tap Privacy Burn: closes all tabs and wipes history, cache, and cookies */
    fun burnSessionData() {
        val state = _uiState.value
        closedTabUndoBuffer.clear()
        state.tabs.forEach { sessionManager.destroyTab(it.id) }
        BrowserMediaHub.stopMedia(getApplication())
        sessionManager.clearAllBrowserCacheAndCookies(clearCookies = true)
        sessionManager.purgeIncognitoSessionData()

        val freshTab = TabSession(
            orderIndex = 0,
            isDesktopMode = state.preferences.defaultDesktopMode,
            textZoomPercent = state.preferences.defaultTextZoomPercent
        )
        _uiState.update {
            it.copy(
                tabs = listOf(freshTab),
                tabGroups = emptyList(),
                activeTabId = freshTab.id,
                activeOverlay = ActiveOverlay.NONE,
                activeSheet = ActiveBottomSheet.NONE,
                findInPage = FindInPageState(),
                isTabMultiSelectMode = false,
                selectedTabIds = emptySet(),
                isChromeVisible = true,
                snackbarMessage = "Tabs and browsing data burned",
                canUndoClosedTabs = false
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearAllHistory()
            repository.clearSearchHistory()
        }
        sessionManager.prewarm()
    }

    // --- Bookmarks, Speed Dial, History, Downloads ---

    fun toggleBookmarkActiveTab(pinToSpeedDial: Boolean = false) {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isStartPage) return
        viewModelScope.launch {
            val existing = _uiState.value.bookmarks.firstOrNull { it.url == tab.url }
            if (existing != null && !pinToSpeedDial) {
                repository.deleteBookmarkByUrl(tab.url)
                showMessage("Removed bookmark")
            } else {
                repository.upsertBookmark(
                    title = tab.title,
                    url = tab.url,
                    folder = if (pinToSpeedDial) "Speed Dial" else "General",
                    isSpeedDial = pinToSpeedDial || (existing?.isSpeedDial == true)
                )
                showMessage(if (pinToSpeedDial) "Pinned to Speed Dial" else "Saved to Bookmarks")
            }
        }
    }

    fun saveCustomBookmark(title: String, url: String, folder: String, isSpeedDial: Boolean) {
        val normalized = resolveInputToUrl(url)
        viewModelScope.launch {
            repository.upsertBookmark(
                title = title.ifBlank { normalized },
                url = normalized,
                folder = folder.ifBlank { "General" },
                isSpeedDial = isSpeedDial
            )
            showMessage(if (isSpeedDial) "Shortcut saved" else "Bookmark saved")
        }
    }

    fun toggleSpeedDialPin(bookmark: BookmarkEntity) {
        viewModelScope.launch { repository.toggleSpeedDial(bookmark) }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { repository.deleteBookmark(id) }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteHistoryItem(id) }
    }

    // --- Most Visited Sites Actions ---

    fun pinMostVisitedSite(site: MostVisitedSite) {
        viewModelScope.launch {
            repository.upsertBookmark(
                title = site.title.ifBlank { site.host },
                url = site.url,
                folder = "Speed Dial",
                isSpeedDial = true
            )
            showMessage("Pinned ${site.title.ifBlank { site.host }} to Favorites")
        }
    }

    fun dismissMostVisitedHost(host: String) {
        val norm = SwiftShieldEngine.normalizeHost(host)
        if (norm.isBlank()) return
        lastDismissedMostVisitedHost = norm
        viewModelScope.launch {
            repository.preferencesStore.update { prefs ->
                prefs.copy(dismissedMostVisitedHosts = prefs.dismissedMostVisitedHosts + norm)
            }
        }
        _uiState.update {
            it.copy(
                snackbarMessage = "Dismissed $norm from Most Visited",
                canUndoClosedTabs = false,
                canUndoDismissedMostVisited = true
            )
        }
    }

    fun undoDismissMostVisited() {
        val host = lastDismissedMostVisitedHost ?: return
        lastDismissedMostVisitedHost = null
        viewModelScope.launch {
            repository.preferencesStore.update { prefs ->
                prefs.copy(dismissedMostVisitedHosts = prefs.dismissedMostVisitedHosts - host)
            }
        }
        clearSnackbar()
    }

    fun restoreAllDismissedMostVisited() {
        lastDismissedMostVisitedHost = null
        viewModelScope.launch {
            repository.preferencesStore.update { prefs ->
                prefs.copy(dismissedMostVisitedHosts = emptySet())
            }
            showMessage("Restored all Most Visited sites")
        }
    }

    private fun computeMostVisitedSites(
        history: List<com.ashgranger.fevro.data.HistoryEntity>,
        dismissedHosts: Set<String>,
        searchEngines: List<SearchEngine> = _uiState.value.searchEngines
    ): List<MostVisitedSite> {
        if (history.isEmpty()) return emptyList()
        val configuredSearchHosts = searchEngines.mapNotNull { engine ->
            val h = SwiftShieldEngine.normalizeHost(engine.searchUrlTemplate)
            // Keep Wikipedia articles eligible unless the URL is a search query page
            if (h.isBlank() || h.endsWith("wikipedia.org")) null else h
        }.toSet()

        val grouped = LinkedHashMap<String, MutableList<com.ashgranger.fevro.data.HistoryEntity>>()
        for (entry in history) {
            val host = SwiftShieldEngine.normalizeHost(entry.url)
            if (host.isBlank() || host in dismissedHosts) continue
            if (isSearchEngineEntry(host, entry.url, configuredSearchHosts)) continue
            grouped.getOrPut(host) { mutableListOf() }.add(entry)
        }
        return grouped.entries.map { (host, visits) ->
            val latest = visits.maxByOrNull { it.visitedAt } ?: visits.first()
            val cleanTitle = latest.title
                .takeIf { it.isNotBlank() && !it.startsWith("http://", true) && !it.startsWith("https://", true) }
                ?: host
            MostVisitedSite(
                host = host,
                url = latest.url,
                title = cleanTitle,
                visitCount = visits.size,
                lastVisitedAt = latest.visitedAt
            )
        }
            .sortedWith(compareByDescending<MostVisitedSite> { it.visitCount }.thenByDescending { it.lastVisitedAt })
            .take(10)
    }

    private fun isSearchEngineEntry(
        host: String,
        url: String,
        configuredSearchHosts: Set<String>
    ): Boolean {
        val h = host.lowercase()
        val u = url.lowercase()
        if (h in configuredSearchHosts) return true
        if (h in SEARCH_ENGINE_EXACT_HOSTS) return true
        if (SEARCH_ENGINE_DOMAIN_PREFIXES.any { prefix -> h == prefix || h.startsWith("$prefix.") || h.contains(".$prefix.") }) {
            return true
        }
        // Exclude Wikipedia search results pages while keeping normal Wikipedia articles
        if (h.endsWith("wikipedia.org") && (u.contains("search=") || u.contains("special:search"))) {
            return true
        }
        return false
    }

    fun clearBrowsingData(clearHistory: Boolean, clearCache: Boolean, clearCookies: Boolean, sinceMillis: Long = 0L) {
        viewModelScope.launch {
            if (clearHistory) {
                if (sinceMillis > 0L) {
                    repository.clearHistorySince(sinceMillis)
                } else {
                    repository.clearAllHistory()
                    repository.clearSearchHistory()
                }
            }
            if (clearCache || clearCookies) {
                sessionManager.clearAllBrowserCacheAndCookies(clearCookies = clearCookies)
            }
            showMessage("Browsing data cleared")
        }
    }

    fun startManualDownload(url: String, mimeType: String? = null) {
        val resolved = resolveInputToUrl(url)
        val isIncognito = _uiState.value.activeTab?.isIncognito == true
        downloadEngine.startDownload(
            url = resolved,
            mimeType = mimeType,
            isIncognito = isIncognito,
            onStarted = { fileName ->
                val isApk = isApkDownload(fileName, mimeType.orEmpty())
                analyticsTracker.recordDownloadStarted(
                    fileName = fileName,
                    mimeType = mimeType.orEmpty(),
                    isApk = isApk,
                    isIncognito = isIncognito
                )
                showMessage("Downloading $fileName")
            },
            onPausedForWifi = { fileName ->
                showMessage("Paused $fileName — waiting for Wi-Fi")
            }
        )
    }

    fun confirmPendingDownload() {
        val pending = _uiState.value.pendingDownloadConfirmation ?: return
        _uiState.update { it.copy(pendingDownloadConfirmation = null) }
        downloadEngine.startDownload(
            url = pending.url,
            userAgent = pending.userAgent,
            contentDisposition = pending.contentDisposition,
            mimeType = pending.mimeType,
            isIncognito = pending.isIncognito,
            onStarted = { fileName ->
                val isApk = isApkDownload(fileName, pending.mimeType.orEmpty())
                analyticsTracker.recordDownloadStarted(
                    fileName = fileName,
                    mimeType = pending.mimeType.orEmpty(),
                    isApk = isApk,
                    isIncognito = pending.isIncognito
                )
                showMessage("Downloading $fileName")
            },
            onPausedForWifi = { fileName ->
                showMessage("Paused $fileName — waiting for Wi-Fi")
            }
        )
    }

    fun dismissPendingDownload() {
        _uiState.update { it.copy(pendingDownloadConfirmation = null) }
    }

    fun pauseDownload(id: Long) {
        downloadEngine.pauseDownload(id)
    }

    fun pauseAllDownloads() {
        downloadEngine.pauseAllDownloads()
        showMessage("Paused all active downloads")
    }

    fun resumeDownload(id: Long) {
        downloadEngine.resumeDownload(id)
    }

    fun resumeAllDownloads() {
        downloadEngine.resumeAllDownloads()
        showMessage("Resumed paused downloads")
    }

    fun cancelDownload(id: Long) {
        downloadEngine.cancelDownload(id)
    }

    fun deleteDownloadRecord(id: Long, deleteLocalFile: Boolean = true) {
        downloadEngine.deleteDownload(id, deleteLocalFile = deleteLocalFile)
        showMessage(if (deleteLocalFile) "Deleted file and record" else "Removed from downloads list")
    }

    fun clearCompletedDownloads() {
        downloadEngine.clearCompletedDownloads()
        showMessage("Cleared completed download entries")
    }

    fun clearFailedDownloads() {
        downloadEngine.clearFailedDownloads()
        showMessage("Cleared failed and cancelled entries")
    }

    fun clearDownloadRecords() {
        downloadEngine.clearFinishedDownloads()
        showMessage("Cleared finished downloads")
    }

    fun openDownloadedFile(activityContext: Context, item: com.ashgranger.fevro.data.DownloadEntity) {
        val opened = downloadEngine.openDownloadedFile(activityContext, item)
        if (!opened) {
            showMessage("File not found on device or no viewer available")
        }
    }

    fun shareDownloadedFile(activityContext: Context, item: com.ashgranger.fevro.data.DownloadEntity) {
        val shared = downloadEngine.shareDownloadedFile(activityContext, item)
        if (!shared) {
            showMessage("File unavailable to share")
        }
    }

    // --- SwiftShield, Filter Lists & Custom Search Engines ---

    fun toggleProtectionForCurrentSite() {
        val host = _uiState.value.activeTab?.displayHost ?: return
        if (host == "Start Page" || host == "Incognito") return
        val currentlyProtected = shieldEngine.isSiteProtected(host)
        viewModelScope.launch {
            repository.setSiteAllowed(host, allowed = currentlyProtected)
            _uiState.value.activeTab?.id?.let { sessionManager.reload(it) }
            showMessage(if (currentlyProtected) "Fevro Shield paused for $host" else "Fevro Shield enabled for $host")
        }
    }

    fun removeAllowlistedHost(host: String) {
        viewModelScope.launch { repository.setSiteAllowed(host, allowed = false) }
    }

    fun clearDataForCurrentSite() {
        val host = _uiState.value.activeTab?.displayHost ?: return
        sessionManager.clearSiteDataForHost(host)
        showMessage("Cleared site data for $host")
    }

    fun toggleFilterSubscription(id: String, enabled: Boolean) {
        viewModelScope.launch { repository.toggleFilterSubscription(id, enabled) }
    }

    fun addCustomFilterSubscription(name: String, url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            val created = repository.addCustomFilterSubscription(name, url)
            if (created == null) {
                showMessage("Enter a valid public https:// filter list URL")
                return@launch
            }
            showMessage("Filter list added — updating...")
            updateFilterListsNow(silent = false)
        }
    }

    fun deleteCustomFilterSubscription(id: String) {
        viewModelScope.launch { repository.deleteCustomFilterSubscription(id) }
    }

    fun addCustomBlockedDomain(domain: String) {
        viewModelScope.launch {
            repository.addCustomBlockedDomain(domain)
            showMessage("Added custom block rule")
        }
    }

    fun removeCustomBlockedDomain(domain: String) {
        viewModelScope.launch { repository.removeCustomBlockedDomain(domain) }
    }

    fun updateFilterListsNow(silent: Boolean = false) {
        if (_uiState.value.isUpdatingFilterLists) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingFilterLists = true) }
            val prefs = _uiState.value.preferences
            val summary = repository.updateAllFilterLists(
                respectWifiOnly = silent,
                wifiOnlyEnabled = prefs.filterUpdateWifiOnly
            )
            _uiState.update {
                it.copy(
                    isUpdatingFilterLists = false,
                    activeRuleCount = shieldEngine.activeRuleCount()
                )
            }
            if (!silent) {
                val msg = if (summary.updatedSubscriptions > 0) {
                    "Updated ${summary.updatedSubscriptions} lists (${summary.totalRulesLoaded} rules)"
                } else {
                    "Filter lists offline — using ${shieldEngine.activeRuleCount()} built-in rules"
                }
                showMessage(msg)
            }
        }
    }

    fun selectDefaultSearchEngine(engineId: String) {
        updatePreferences { it.copy(defaultSearchEngineId = engineId) }
    }

    fun addCustomSearchEngine(name: String, templateUrl: String) {
        if (name.isBlank() || templateUrl.isBlank()) return
        viewModelScope.launch {
            val engine = repository.addCustomSearchEngine(name, templateUrl)
            if (engine == null) {
                showMessage("Enter a valid https:// search engine URL")
                return@launch
            }
            updatePreferences { it.copy(defaultSearchEngineId = engine.id) }
            showMessage("Added ${engine.name} search engine")
        }
    }

    fun deleteCustomSearchEngine(id: String) {
        viewModelScope.launch {
            repository.deleteCustomSearchEngine(id)
            if (_uiState.value.preferences.defaultSearchEngineId == id) {
                updatePreferences { it.copy(defaultSearchEngineId = "google") }
            }
        }
    }

    // --- Overlays, Sheets & Preferences ---

    fun setOverlay(overlay: ActiveOverlay) {
        if (overlay != ActiveOverlay.READER_VIEW) {
            readerTtsController.stopAndHide()
        }
        _uiState.update {
            it.copy(
                activeOverlay = overlay,
                activeSheet = ActiveBottomSheet.NONE,
                tabSearchQuery = if (overlay != ActiveOverlay.TAB_SWITCHER) "" else it.tabSearchQuery,
                isChromeVisible = true
            )
        }
    }

    fun openLibrary(tab: LibraryTab = LibraryTab.BOOKMARKS) {
        analyticsTracker.recordFeatureUsed("library_${tab.name.lowercase()}")
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.LIBRARY,
                activeSheet = ActiveBottomSheet.NONE,
                activeLibraryTab = tab
            )
        }
    }

    fun openDownloads() {
        analyticsTracker.recordFeatureUsed("downloads_manager")
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.DOWNLOADS,
                activeSheet = ActiveBottomSheet.NONE,
                isChromeVisible = true
            )
        }
    }

    fun openCustomization(section: CustomizationSection = CustomizationSection.THEME) {
        analyticsTracker.recordFeatureUsed("customization")
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.CUSTOMIZATION,
                activeSheet = ActiveBottomSheet.NONE,
                activeCustomizationSection = section,
                isChromeVisible = true
            )
        }
    }

    fun setCustomizationSection(section: CustomizationSection) {
        _uiState.update { it.copy(activeCustomizationSection = section) }
    }

    fun openSettings(section: SettingsSection = SettingsSection.GENERAL) {
        analyticsTracker.recordFeatureUsed("settings")
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.SETTINGS,
                activeSheet = ActiveBottomSheet.NONE,
                activeSettingsSection = section,
                isChromeVisible = true
            )
        }
    }

    fun setSettingsSection(section: SettingsSection) {
        _uiState.update { it.copy(activeSettingsSection = section) }
    }

    fun setLibraryTab(tab: LibraryTab) {
        _uiState.update { it.copy(activeLibraryTab = tab) }
    }

    fun resetAllSettingsToDefaults() {
        viewModelScope.launch {
            repository.preferencesStore.resetToDefaults()
            showMessage("All settings reset to defaults")
        }
    }

    fun resetAllSitePermissions() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearAllSitePermissions()
            showMessage("Cleared all per-site permission overrides")
        }
    }

    fun clearCacheOnly() {
        sessionManager.clearAllBrowserCacheAndCookies(clearCookies = false)
        showMessage("Web cache cleared")
    }

    fun setBottomSheet(sheet: ActiveBottomSheet) {
        if (sheet == ActiveBottomSheet.SHIELD_PANEL) {
            val isIncognito = _uiState.value.activeTab?.isIncognito == true
            analyticsTracker.recordFeatureUsed("shield_panel", isIncognito = isIncognito)
        }
        _uiState.update { it.copy(activeSheet = sheet, isChromeVisible = true) }
    }

    // --- Local Encrypted Password Manager & Quick Feedback ---

    fun openPasswordVault() {
        analyticsTracker.recordFeatureUsed("password_vault")
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.PASSWORDS,
                activeSheet = ActiveBottomSheet.NONE,
                isChromeVisible = true
            )
        }
    }

    fun openFeedbackSheet() {
        _uiState.update {
            it.copy(
                activeSheet = ActiveBottomSheet.FEEDBACK,
                feedbackErrorMessage = null,
                isChromeVisible = true
            )
        }
    }

    fun clearFeedbackError() {
        _uiState.update { it.copy(feedbackErrorMessage = null) }
    }

    fun submitFeedback(rating: Int, category: String, message: String) {
        if (_uiState.value.isSubmittingFeedback) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingFeedback = true, feedbackErrorMessage = null) }
            val result = firebaseFeedbackRepository.submitFeedback(
                rating = rating,
                category = category,
                message = message,
                appVersion = BuildConfig.VERSION_NAME
            )
            result.fold(
                onSuccess = {
                    feedbackStore.submit(rating, category, message)
                    _uiState.update {
                        it.copy(
                            isSubmittingFeedback = false,
                            feedbackErrorMessage = null,
                            activeSheet = ActiveBottomSheet.NONE
                        )
                    }
                    showMessage("Feedback sent! Thank you for helping improve Fevro.")
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmittingFeedback = false,
                            feedbackErrorMessage = error.localizedMessage
                                ?: "Could not send feedback. Check your internet connection and try again."
                        )
                    }
                }
            )
        }
    }

    fun savePendingCredential(username: String, password: String) {
        val pending = _uiState.value.pendingCredentialPrompt ?: return
        val cleanPass = password.trim()
        if (cleanPass.isEmpty()) return
        passwordStore.upsertCredential(
            hostOrUrl = pending.host,
            originUrl = pending.originUrl,
            username = username.trim(),
            password = cleanPass
        )
        analyticsTracker.recordPasswordSaved()
        _uiState.update {
            it.copy(
                pendingCredentialPrompt = null,
                activeSheet = ActiveBottomSheet.NONE
            )
        }
        showMessage(if (pending.isUpdate) "Updated password for ${pending.host}" else "Saved encrypted password for ${pending.host}")
    }

    fun neverSaveForPendingHost() {
        val pending = _uiState.value.pendingCredentialPrompt ?: return
        passwordStore.addNeverSaveHost(pending.host)
        _uiState.update {
            it.copy(
                pendingCredentialPrompt = null,
                activeSheet = ActiveBottomSheet.NONE
            )
        }
        showMessage("Won't ask to save passwords for ${pending.host}")
    }

    fun dismissSavePasswordPrompt() {
        _uiState.update {
            it.copy(
                pendingCredentialPrompt = null,
                activeSheet = if (it.activeSheet == ActiveBottomSheet.SAVE_PASSWORD) ActiveBottomSheet.NONE else it.activeSheet
            )
        }
    }

    fun autofillActiveTab(credential: SavedCredential) {
        val tab = _uiState.value.activeTab ?: return
        if (tab.isStartPage || tab.isIncognito || !tab.url.startsWith("https://", true)) {
            showMessage("Auto-fill is only allowed on secure HTTPS pages")
            return
        }
        val activeOrigin = WebViewSessionManager.canonicalHttpsOrigin(runCatching { Uri.parse(tab.url) }.getOrNull())
        val savedOrigin = WebViewSessionManager.canonicalHttpsOrigin(runCatching { Uri.parse(credential.originUrl) }.getOrNull())
        val activeHost = SwiftShieldEngine.normalizeHost(tab.url)
        val originMatches = (savedOrigin != null && activeOrigin == savedOrigin) ||
            (savedOrigin == null && activeHost.equals(credential.host, ignoreCase = true))
        if (!originMatches || !activeHost.equals(credential.host, ignoreCase = true)) {
            showMessage("Saved login does not match the current site origin")
            return
        }
        sessionManager.autofillCredentials(tab.id, credential.username, credential.password) { filled ->
            if (filled) {
                analyticsTracker.recordPasswordAutofilled()
                showMessage("Auto-filled ${credential.username.ifBlank { credential.host }}")
            } else {
                showMessage("Open a login form on ${tab.displayHost} to auto-fill")
            }
        }
        _uiState.update { it.copy(autofillBannerDismissedForHost = tab.displayHost) }
    }

    fun dismissAutofillBanner() {
        val host = _uiState.value.activeTab?.displayHost ?: return
        _uiState.update { it.copy(autofillBannerDismissedForHost = host) }
    }

    fun saveManualCredential(hostOrUrl: String, username: String, password: String, existingId: String? = null) {
        val normHost = SwiftShieldEngine.normalizeHost(hostOrUrl).ifBlank { hostOrUrl.trim().lowercase() }
        if (normHost.isBlank() || password.isBlank()) return
        passwordStore.upsertCredential(
            hostOrUrl = normHost,
            originUrl = if (hostOrUrl.startsWith("http", true)) hostOrUrl else "https://$normHost",
            username = username.trim(),
            password = password,
            existingId = existingId
        )
        analyticsTracker.recordPasswordSaved()
        showMessage(if (existingId != null) "Updated login for $normHost" else "Saved encrypted login for $normHost")
    }

    fun deleteCredential(id: String) {
        passwordStore.deleteCredential(id)
        showMessage("Deleted saved password")
    }

    fun removeNeverSavePasswordHost(host: String) {
        passwordStore.removeNeverSaveHost(host)
    }

    fun clearAllSavedCredentials() {
        passwordStore.clearAllCredentials()
        showMessage("Cleared all saved passwords")
    }

    private fun computeAutofillMatches(state: BrowserUiState): List<SavedCredential> {
        if (!state.preferences.passwordManagerEnabled) return emptyList()
        val tab = state.activeTab ?: return emptyList()
        // Never autofill inside Incognito tabs or non-HTTPS origins
        if (tab.isStartPage || tab.isIncognito || !tab.url.startsWith("https://", true)) return emptyList()
        val host = tab.displayHost
        if (host.isBlank() || host == state.autofillBannerDismissedForHost) return emptyList()
        return passwordStore.findForHost(tab.url)
    }

    fun updatePreferences(transform: (BrowserPreferencesState) -> BrowserPreferencesState) {
        viewModelScope.launch {
            repository.preferencesStore.update(transform)
        }
    }

    fun showMessage(message: String) {
        _uiState.update {
            it.copy(
                snackbarMessage = message,
                canUndoClosedTabs = false,
                canUndoDismissedMostVisited = false
            )
        }
    }

    fun clearSnackbar() {
        _uiState.update {
            it.copy(
                snackbarMessage = null,
                canUndoClosedTabs = false,
                canUndoDismissedMostVisited = false
            )
        }
    }

    fun getWebViewForTab(tab: TabSession): WebView {
        return sessionManager.getOrCreateWebView(
            tabId = tab.id,
            isIncognito = tab.isIncognito,
            isDesktopMode = tab.isDesktopMode,
            textZoomPercent = tab.textZoomPercent
        )
    }

    fun dismissFullscreenVideo() {
        _fullscreenCustomView.value?.second?.onCustomViewHidden()
        _fullscreenCustomView.value = null
    }

    fun handleClearOnExitIfNeeded() {
        val prefs = _uiState.value.preferences
        if (_uiState.value.tabs.any { it.isIncognito }) {
            sessionManager.purgeIncognitoSessionData()
        }
        if (prefs.clearHistoryOnExit) {
            viewModelScope.launch(Dispatchers.IO) { repository.clearAllHistory() }
        }
        if (prefs.clearCacheOnExit || prefs.clearCookiesOnExit) {
            sessionManager.clearAllBrowserCacheAndCookies(clearCookies = prefs.clearCookiesOnExit)
        }
    }

    private fun captureActiveTabThumbnail() {
        val active = _uiState.value.activeTab ?: return
        if (active.isStartPage || active.isIncognito) return
        val bmp = sessionManager.captureThumbnail(active.id) ?: return
        updateTab(active.id) { it.copy(thumbnail = bmp) }
    }

    private fun updateTab(tabId: String, transform: (TabSession) -> TabSession) {
        _uiState.update { state ->
            state.copy(tabs = state.tabs.map { if (it.id == tabId) transform(it) else it })
        }
    }

    // --- WebViewSessionListener Callbacks ---

    override fun onPageStarted(tabId: String, url: String) {
        clearMediaStateForTab(tabId)
        if (_uiState.value.activeTabId == tabId) {
            _activeTabProgress.value = 15
        }
        updateTab(tabId) {
            it.copy(
                url = url,
                isLoading = true,
                progress = 15,
                hasError = false,
                errorDescription = "",
                errorCode = 0,
                isOfflineError = false,
                isSecurityBlocked = false,
                securityBlockTitle = "",
                isReaderEligible = false
            )
        }
    }

    override fun onPageFinished(
        tabId: String,
        url: String,
        title: String,
        loadTimeMs: Long?,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        val tab = _uiState.value.tabs.firstOrNull { it.id == tabId }
        if (_uiState.value.activeTabId == tabId) {
            _activeTabProgress.value = 100
        }
        updateTab(tabId) {
            it.copy(
                url = url,
                title = title,
                isLoading = false,
                progress = 100,
                loadTimeMs = loadTimeMs ?: it.loadTimeMs,
                canGoBack = canGoBack,
                canGoForward = canGoForward
            )
        }
        if (tab != null && !tab.isIncognito && url.startsWith("http")) {
            viewModelScope.launch(Dispatchers.IO) {
                analyticsTracker.recordPageVisit(isIncognito = false)
                repository.recordHistory(title, url)
            }
        }
        if (_uiState.value.activeTabId == tabId) {
            _uiState.update { state ->
                state.copy(autofillMatchesForActiveTab = computeAutofillMatches(state))
            }
        }
    }

    override fun onProgressChanged(tabId: String, progress: Int) {
        val clamped = progress.coerceIn(0, 100)
        val state = _uiState.value
        if (state.activeTabId == tabId && _activeTabProgress.value != clamped) {
            _activeTabProgress.value = clamped
        }
        // Only mutate _uiState when isLoading state actually flips; intermediate ticks stay isolated
        // inside activeTabProgress so BrowserRootScreen, Scaffold, and WebViewHost never recompose!
        val current = state.tabs.firstOrNull { it.id == tabId } ?: return
        val nextLoading = clamped < 100
        if (current.isLoading != nextLoading) {
            updateTab(tabId) { it.copy(progress = clamped, isLoading = nextLoading) }
        }
    }

    override fun onTitleChanged(tabId: String, title: String) {
        val current = _uiState.value.tabs.firstOrNull { it.id == tabId }
        if (current?.title == title) return
        updateTab(tabId) { it.copy(title = title) }
    }

    private fun isTabIncognito(tabId: String): Boolean {
        return _uiState.value.tabs.firstOrNull { it.id == tabId }?.isIncognito == true
    }

    override fun onTrackerBlocked(tabId: String, url: String) {
        // Coalesce high-frequency blocked-tracker bursts so Compose chrome doesn't recompose 50x/sec while loading
        synchronized(pendingTabBlockedIncrements) {
            pendingTabBlockedIncrements[tabId] = (pendingTabBlockedIncrements[tabId] ?: 0) + 1
        }
        if (tabBlockedUiFlushJob?.isActive != true) {
            tabBlockedUiFlushJob = viewModelScope.launch {
                delay(220)
                val snapshot = synchronized(pendingTabBlockedIncrements) {
                    val copy = pendingTabBlockedIncrements.toMap()
                    pendingTabBlockedIncrements.clear()
                    copy
                }
                if (snapshot.isNotEmpty()) {
                    _uiState.update { state ->
                        state.copy(
                            tabs = state.tabs.map { tab ->
                                val delta = snapshot[tab.id] ?: 0
                                if (delta > 0) tab.copy(blockedCount = tab.blockedCount + delta) else tab
                            }
                        )
                    }
                }
            }
        }
        if (!isTabIncognito(tabId)) {
            recordBlockedTelemetry(1L)
        }
    }

    override fun onTrackingParamsStripped(tabId: String, count: Int) {
        if (count <= 0) return
        updateTab(tabId) { it.copy(strippedParamsCount = it.strippedParamsCount + count) }
        if (!isTabIncognito(tabId)) {
            recordBlockedTelemetry(count.toLong())
        }
    }

    override fun onPopupOrRedirectBlocked(tabId: String, url: String) {
        updateTab(tabId) {
            it.copy(
                popupsBlockedCount = it.popupsBlockedCount + 1,
                blockedCount = it.blockedCount + 1
            )
        }
        if (!isTabIncognito(tabId)) {
            recordBlockedTelemetry(1L)
        }
    }

    private fun recordBlockedTelemetry(increment: Long) {
        if (increment <= 0L) return
        synchronized(this) {
            pendingBlockedIncrements += increment
        }
        if (blockedFlushJob?.isActive != true) {
            blockedFlushJob = viewModelScope.launch {
                delay(1200)
                val delta = synchronized(this@BrowserViewModel) {
                    val d = pendingBlockedIncrements
                    pendingBlockedIncrements = 0L
                    d
                }
                if (delta > 0L) {
                    repository.preferencesStore.incrementTrackersBlocked(delta)
                    analyticsTracker.recordAdsBlocked(delta)
                }
            }
        }
    }

    override fun onPageError(tabId: String, description: String, errorCode: Int) {
        if (_uiState.value.activeTabId == tabId) {
            _activeTabProgress.value = 0
        }
        val connectivity = networkMonitor.refreshNow()
        val offlineError = NetworkConnectivityMonitor.isOfflinePageError(
            isDeviceOnline = connectivity.isOnline,
            errorCode = errorCode,
            description = description
        )
        _uiState.update {
            it.copy(
                isOnline = connectivity.isOnline,
                networkTransportLabel = connectivity.transportLabel
            )
        }
        updateTab(tabId) {
            it.copy(
                isLoading = false,
                progress = 0,
                hasError = true,
                errorDescription = description,
                errorCode = errorCode,
                isOfflineError = offlineError,
                isSecurityBlocked = false,
                securityBlockTitle = ""
            )
        }
    }

    override fun onSslCertificateError(tabId: String, url: String, reason: String) {
        updateTab(tabId) {
            it.copy(
                url = url.ifBlank { it.url },
                isLoading = false,
                progress = 0,
                hasError = true,
                isSecurityBlocked = true,
                isSafeBrowsingWarning = false,
                safeBrowsingThreatBadge = "",
                safeBrowsingUrl = "",
                securityBlockTitle = "Connection Not Private",
                errorDescription = "$reason Fevro Browser blocked this connection to protect your data."
            )
        }
    }

    override fun onSafeBrowsingThreat(tabId: String, threat: SafeBrowsingThreatInfo) {
        analyticsTracker.recordFeatureUsed(
            "safe_browsing_blocked",
            isIncognito = isTabIncognito(tabId)
        )
        updateTab(tabId) {
            it.copy(
                url = threat.url.ifBlank { it.url },
                isLoading = false,
                progress = 0,
                hasError = true,
                isSecurityBlocked = true,
                isSafeBrowsingWarning = true,
                safeBrowsingThreatBadge = threat.badge,
                safeBrowsingUrl = threat.url.ifBlank { it.url },
                isCryptoOrScamWarning = threat.isCryptoOrScam,
                safeBrowsingFlaggedReason = threat.flaggedReason,
                securityBlockTitle = threat.title,
                errorDescription = threat.description
            )
        }
    }

    override fun onSitePermissionPromptRequested(prompt: PendingSitePermissionPrompt) {
        _uiState.update { it.copy(pendingSitePermissionPrompt = prompt) }
    }

    override fun onFindResult(tabId: String, activeMatchOrdinal: Int, numberOfMatches: Int) {
        if (_uiState.value.activeTabId == tabId) {
            _uiState.update {
                it.copy(
                    findInPage = it.findInPage.copy(
                        activeMatchIndex = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0,
                        totalMatches = numberOfMatches
                    )
                )
            }
        }
    }

    override fun onScrollDirectionChanged(scrollingDown: Boolean) {
        val state = _uiState.value
        if (!state.preferences.autoHideToolbarOnScroll || state.findInPage.isActive) return
        val shouldShow = !scrollingDown
        if (state.isChromeVisible != shouldShow) {
            _uiState.update { it.copy(isChromeVisible = shouldShow) }
        }
    }

    override fun onContextMenuRequested(payload: ContextMenuPayload) {
        _uiState.update {
            it.copy(
                contextMenuPayload = payload,
                activeSheet = ActiveBottomSheet.CONTEXT_MENU
            )
        }
    }

    override fun onDownloadRequested(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?
    ) {
        val state = _uiState.value
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) && !cleanUrl.startsWith("https://", ignoreCase = true)) {
            return
        }
        if (state.preferences.safeBrowsingWarningsEnabled) {
            val threat = SafeBrowsingGuard.evaluateUrl(cleanUrl)
            if (threat != null) {
                showMessage("Download blocked for your safety: ${threat.title}")
                return
            }
        }
        val isIncognito = state.activeTab?.isIncognito == true
        val guessed = android.webkit.URLUtil.guessFileName(cleanUrl, contentDisposition, mimeType)
        val requiresExplicitConfirm = state.preferences.askBeforeDownloading ||
            BrowserEngineGuards.isDangerousExecutableDownload(guessed, mimeType)
        if (requiresExplicitConfirm) {
            _uiState.update {
                it.copy(
                    pendingDownloadConfirmation = PendingDownloadConfirmation(
                        url = cleanUrl,
                        suggestedFileName = guessed,
                        userAgent = userAgent,
                        contentDisposition = contentDisposition,
                        mimeType = mimeType,
                        isIncognito = isIncognito
                    )
                )
            }
            return
        }
        downloadEngine.startDownload(
            url = cleanUrl,
            userAgent = userAgent,
            contentDisposition = contentDisposition,
            mimeType = mimeType,
            isIncognito = isIncognito,
            onStarted = { fileName ->
                val isApk = isApkDownload(fileName, mimeType.orEmpty())
                analyticsTracker.recordDownloadStarted(
                    fileName = fileName,
                    mimeType = mimeType.orEmpty(),
                    isApk = isApk,
                    isIncognito = isIncognito
                )
                showMessage("Downloading $fileName")
            },
            onPausedForWifi = { fileName ->
                showMessage("Paused $fileName — waiting for Wi-Fi")
            }
        )
    }

    override fun onFullscreenShow(view: View, callback: WebChromeClient.CustomViewCallback) {
        _fullscreenCustomView.value = view to callback
    }

    override fun onFullscreenHide() {
        _fullscreenCustomView.value = null
    }

    override fun onOpenNewTabUrl(url: String, isIncognito: Boolean) {
        val currentTabId = _uiState.value.activeTabId.takeIf { it.isNotBlank() }
        createNewTab(
            url = url,
            isIncognito = isIncognito,
            switchToTab = true,
            parentTabId = currentTabId
        )
    }

    override fun onLoginFormDetected(tabId: String, pageUrl: String) {
        val state = _uiState.value
        val tab = state.tabs.firstOrNull { it.id == tabId } ?: return
        if (tab.isIncognito || !pageUrl.startsWith("https://", ignoreCase = true)) return
        if (!state.preferences.passwordManagerEnabled || state.activeTabId != tabId) return
        val tabOrigin = WebViewSessionManager.canonicalHttpsOrigin(runCatching { Uri.parse(tab.url) }.getOrNull())
        val reportedOrigin = WebViewSessionManager.canonicalHttpsOrigin(runCatching { Uri.parse(pageUrl) }.getOrNull())
            ?: return
        if (tabOrigin != null && tabOrigin != reportedOrigin) return
        val matches = passwordStore.findForHost(pageUrl).filter { cred ->
            val savedOrigin = WebViewSessionManager.canonicalHttpsOrigin(runCatching { Uri.parse(cred.originUrl) }.getOrNull())
            savedOrigin == null || savedOrigin == reportedOrigin
        }
        if (matches.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    autofillMatchesForActiveTab = matches,
                    autofillBannerDismissedForHost = null
                )
            }
        }
    }

    override fun onLoginCredentialsCaptured(
        tabId: String,
        originUrl: String,
        username: String,
        password: String
    ) {
        val state = _uiState.value
        val tab = state.tabs.firstOrNull { it.id == tabId } ?: return
        if (tab.isIncognito || !originUrl.startsWith("https://", ignoreCase = true)) return
        if (!state.preferences.passwordManagerEnabled || !state.preferences.autoPromptSavePasswords) return
        val capturedOrigin = WebViewSessionManager.canonicalHttpsOrigin(runCatching { Uri.parse(originUrl) }.getOrNull())
            ?: return
        val tabOrigin = WebViewSessionManager.canonicalHttpsOrigin(runCatching { Uri.parse(tab.url) }.getOrNull())
        if (tabOrigin != null && tabOrigin != capturedOrigin) return
        val host = SwiftShieldEngine.normalizeHost(originUrl)
        if (host.isBlank()) return
        if (passwordStore.isHostNeverSave(host)) return
        if (passwordStore.hasExactCredential(host, username, password)) return

        val isUpdate = username.isNotBlank() && passwordStore.hasUsernameForHost(host, username)
        _uiState.update {
            it.copy(
                pendingCredentialPrompt = PendingCredentialPrompt(
                    host = host,
                    originUrl = originUrl,
                    username = username,
                    password = password,
                    isUpdate = isUpdate
                ),
                activeSheet = ActiveBottomSheet.SAVE_PASSWORD,
                isChromeVisible = true
            )
        }
    }

    override fun onReaderEligibilityDetected(tabId: String, eligible: Boolean) {
        updateTab(tabId) { it.copy(isReaderEligible = eligible) }
    }

    override fun onFileChooserRequested(request: PendingFileChooserRequest) {
        _uiState.update { it.copy(pendingFileChooser = request) }
    }

    fun resolveFileChooser(requestId: String, uris: Array<Uri>?) {
        _uiState.update {
            if (it.pendingFileChooser?.id == requestId) it.copy(pendingFileChooser = null) else it
        }
        sessionManager.resolveFileChooser(requestId, uris)
    }

    override fun onWebDialogRequested(dialog: PendingWebDialog) {
        _uiState.update { it.copy(pendingWebDialog = dialog) }
    }

    fun resolveJsAlert(dialogId: String) {
        _uiState.update {
            if (it.pendingWebDialog?.id == dialogId) it.copy(pendingWebDialog = null) else it
        }
        sessionManager.resolveJsAlert(dialogId)
    }

    fun resolveJsConfirm(dialogId: String, confirmed: Boolean) {
        _uiState.update {
            if (it.pendingWebDialog?.id == dialogId) it.copy(pendingWebDialog = null) else it
        }
        sessionManager.resolveJsConfirm(dialogId, confirmed)
    }

    fun resolveJsPrompt(dialogId: String, value: String?) {
        _uiState.update {
            if (it.pendingWebDialog?.id == dialogId) it.copy(pendingWebDialog = null) else it
        }
        sessionManager.resolveJsPrompt(dialogId, value)
    }

    fun resolveHttpAuth(dialogId: String, username: String?, password: String?) {
        _uiState.update {
            if (it.pendingWebDialog?.id == dialogId) it.copy(pendingWebDialog = null) else it
        }
        sessionManager.resolveHttpAuth(dialogId, username, password)
    }

    override fun onWebMediaStateChanged(
        tabId: String,
        isPlaying: Boolean,
        isEnded: Boolean,
        title: String,
        subtitle: String,
        isVideo: Boolean,
        videoWidth: Int,
        videoHeight: Int
    ) {
        val tab = _uiState.value.tabs.firstOrNull { it.id == tabId }
        val resolvedTitle = title.ifBlank { tab?.title.orEmpty() }.ifBlank { "Web Media" }
        val resolvedSubtitle = subtitle.ifBlank { tab?.displayHost.orEmpty() }.ifBlank { "Fevro Browser" }
        if (isEnded) {
            clearMediaStateForTab(tabId)
            return
        }
        _uiState.update {
            it.copy(
                activeMediaTabId = tabId,
                activeMediaTitle = resolvedTitle,
                isWebMediaPlaying = isPlaying,
                isWebVideoPlaying = isPlaying && isVideo,
                activeVideoWidth = if (isVideo && videoWidth > 0) videoWidth else if (!isPlaying) it.activeVideoWidth else 0,
                activeVideoHeight = if (isVideo && videoHeight > 0) videoHeight else if (!isPlaying) it.activeVideoHeight else 0
            )
        }
        BrowserMediaHub.updateMedia(
            context = getApplication(),
            source = BrowserMediaSource.WEB_MEDIA,
            tabId = tabId,
            title = resolvedTitle,
            subtitle = resolvedSubtitle,
            isPlaying = isPlaying,
            supportsSkip = true
        )
    }

    override fun onCleared() {
        super.onCleared()
        networkMonitor.release()
        downloadEngine.release()
        readerTtsController.release()
        BrowserMediaHub.stopMedia(getApplication())
        sessionManager.destroyAll()
    }

    companion object {
        private const val TAG = "BrowserViewModel"

        private val SEARCH_ENGINE_EXACT_HOSTS = setOf(
            "duckduckgo.com",
            "html.duckduckgo.com",
            "lite.duckduckgo.com",
            "bing.com",
            "search.brave.com",
            "search.yahoo.com",
            "yahoo.com",
            "ecosia.org",
            "startpage.com",
            "qwant.com",
            "baidu.com",
            "kagi.com",
            "perplexity.ai",
            "ask.com",
            "search.aol.com",
            "metager.org",
            "mojeek.com",
            "swisscows.com",
            "dogpile.com",
            "presearch.com",
            "you.com",
            "naver.com",
            "search.naver.com"
        )

        private val SEARCH_ENGINE_DOMAIN_PREFIXES = listOf(
            "google",
            "yandex",
            "searx"
        )

        internal fun parseReaderJson(jsonStr: String?, url: String, fallbackTitle: String): ReaderArticle? {
            if (jsonStr.isNullOrBlank()) return null
            return runCatching {
                val obj = JSONObject(jsonStr)
                val blocksArray = obj.optJSONArray("blocks")
                val blocks = mutableListOf<ReaderBlock>()
                if (blocksArray != null) {
                    for (i in 0 until blocksArray.length()) {
                        val b = blocksArray.getJSONObject(i)
                        val text = b.optString("text", "").trim()
                        if (text.isNotEmpty()) {
                            blocks.add(
                                ReaderBlock(
                                    kind = b.optString("kind", "paragraph"),
                                    text = text
                                )
                            )
                        }
                    }
                }
                if (blocks.isEmpty()) return null
                ReaderArticle(
                    title = obj.optString("title").ifBlank { fallbackTitle },
                    byline = obj.optString("byline", ""),
                    siteName = obj.optString("siteName", ""),
                    url = url,
                    wordCount = obj.optInt("wordCount", blocks.sumOf { it.text.split(Regex("\\s+")).size }),
                    blocks = blocks,
                    publishedDate = obj.optString("publishedDate", ""),
                    leadImageUrl = obj.optString("leadImageUrl", ""),
                    strippedClutterCount = obj.optInt("strippedClutterCount", 0)
                )
            }.getOrNull()
        }

        internal fun evaluatePipEligibility(
            activeTab: TabSession?,
            activeOverlay: ActiveOverlay,
            hasFullscreenView: Boolean,
            activeMediaTabId: String?,
            isWebMediaPlaying: Boolean,
            isWebVideoPlaying: Boolean
        ): Boolean {
            if (activeTab == null || activeTab.isStartPage || activeTab.hasError) return false
            if (activeOverlay != ActiveOverlay.NONE) return false
            if (hasFullscreenView) {
                val explicitlyPaused = activeMediaTabId == activeTab.id && !isWebMediaPlaying
                return !explicitlyPaused
            }
            return isWebVideoPlaying && activeMediaTabId == activeTab.id
        }

        internal fun computeSafePipAspectRatio(videoWidth: Int, videoHeight: Int): Pair<Int, Int> {
            if (videoWidth <= 0 || videoHeight <= 0) return 16 to 9
            val ratio = videoWidth.toFloat() / videoHeight.toFloat()
            return when {
                ratio < 0.42f -> 42 to 100
                ratio > 2.39f -> 239 to 100
                else -> {
                    val scaledW = (ratio * 1000f).toInt().coerceIn(420, 2390)
                    scaledW to 1000
                }
            }
        }
    }
}
