package com.ashgranger.fevro.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashgranger.fevro.data.DarkWebpageMode
import com.ashgranger.fevro.data.DownloadStatus
import com.ashgranger.fevro.data.ImageLoadingPolicy
import com.ashgranger.fevro.data.OmniboxPosition
import com.ashgranger.fevro.data.SitePermissionEntity
import com.ashgranger.fevro.data.ToolbarShortcutAction
import com.ashgranger.fevro.engine.SwiftShieldEngine
import com.ashgranger.fevro.localization.LocalAppStrings
import com.ashgranger.fevro.ui.components.BrowserOmniboxBar
import com.ashgranger.fevro.ui.components.NetworkStatusBanner
import com.ashgranger.fevro.ui.components.OmniboxSearchOverlay
import com.ashgranger.fevro.ui.components.WebViewViewportWithRefreshAndProgress
import com.ashgranger.fevro.ui.screens.CustomizationScreen
import com.ashgranger.fevro.ui.screens.DownloadsScreen
import com.ashgranger.fevro.ui.screens.EngineDiagnosticsInfo
import com.ashgranger.fevro.ui.screens.LibraryAndDownloadsScreen
import com.ashgranger.fevro.ui.screens.OfflineBrowsingScreen
import com.ashgranger.fevro.ui.screens.PasswordVaultScreen
import com.ashgranger.fevro.ui.screens.ReaderViewOverlay
import com.ashgranger.fevro.ui.screens.ReadingListScreen
import com.ashgranger.fevro.ui.screens.SettingsAndFiltersScreen
import com.ashgranger.fevro.ui.screens.StartPageView
import com.ashgranger.fevro.ui.screens.TabSwitcherScreen
import com.ashgranger.fevro.ui.screens.ViewSourceOverlay
import com.ashgranger.fevro.ui.sheets.AutofillFloatingBar
import com.ashgranger.fevro.ui.sheets.BrowserToolsSheet
import com.ashgranger.fevro.ui.sheets.FeedbackBottomSheet
import com.ashgranger.fevro.ui.sheets.LinkContextMenuSheet
import com.ashgranger.fevro.ui.sheets.SavePasswordPromptSheet
import com.ashgranger.fevro.ui.sheets.SitePermissionPromptDialog
import com.ashgranger.fevro.ui.sheets.SitePermissionsSheet
import com.ashgranger.fevro.ui.sheets.SwiftShieldPanelSheet
import com.ashgranger.fevro.ui.sheets.TabHistoryBottomSheet
import com.ashgranger.fevro.ui.sheets.WebInteractionDialogHost
import com.ashgranger.fevro.ui.theme.MonoCodeStyle
import com.ashgranger.fevro.util.DefaultBrowserHelper
import com.ashgranger.fevro.viewmodel.ActiveBottomSheet
import com.ashgranger.fevro.viewmodel.ActiveOverlay
import com.ashgranger.fevro.viewmodel.BrowserViewModel
import com.ashgranger.fevro.viewmodel.CustomizationSection
import com.ashgranger.fevro.viewmodel.LibraryTab
import com.ashgranger.fevro.viewmodel.PendingFileChooserRequest
import com.ashgranger.fevro.viewmodel.SettingsSection
import com.ashgranger.fevro.viewmodel.SitePermissionKind
import com.ashgranger.fevro.viewmodel.TabSession
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserRootScreen(
    viewModel: BrowserViewModel,
    isInPictureInPictureMode: Boolean = false
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val fullscreenPair by viewModel.fullscreenCustomView.collectAsStateWithLifecycle()
    val activeTab = state.activeTab ?: return
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingRememberSitePermission by remember { mutableStateOf(false) }

    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grantResults ->
        val granted = grantResults.values.isNotEmpty() && grantResults.values.any { it }
        viewModel.resolvePendingSitePermission(
            allow = granted,
            rememberChoice = pendingRememberSitePermission
        )
    }

    val defaultBrowserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.onDefaultBrowserRequestResult()
    }

    // Zero-permission Android Photo Picker, SAF File Chooser, & live Camera Capture for web <input type="file">
    var activeFileRequestId by remember { mutableStateOf<String?>(null) }
    var pendingCameraCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraCaptureRequest by remember { mutableStateOf<PendingFileChooserRequest?>(null) }

    val singleVisualMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val reqId = activeFileRequestId ?: state.pendingFileChooser?.id
        activeFileRequestId = null
        if (reqId != null) {
            viewModel.resolveFileChooser(reqId, uri?.let { arrayOf(it) })
        }
    }

    val multiVisualMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        val reqId = activeFileRequestId ?: state.pendingFileChooser?.id
        activeFileRequestId = null
        if (reqId != null) {
            viewModel.resolveFileChooser(reqId, uris.takeIf { it.isNotEmpty() }?.toTypedArray())
        }
    }

    val singleDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val reqId = activeFileRequestId ?: state.pendingFileChooser?.id
        activeFileRequestId = null
        if (reqId != null) {
            viewModel.resolveFileChooser(reqId, uri?.let { arrayOf(it) })
        }
    }

    val multiDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val reqId = activeFileRequestId ?: state.pendingFileChooser?.id
        activeFileRequestId = null
        if (reqId != null) {
            viewModel.resolveFileChooser(reqId, uris.takeIf { it.isNotEmpty() }?.toTypedArray())
        }
    }

    fun launchStandardFilePicker(request: PendingFileChooserRequest) {
        val normalizedTypes = request.acceptTypes
            .flatMap { it.split(",") }
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

        val wantsImage = normalizedTypes.any { it.startsWith("image/") || it in setOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".heic") }
        val wantsVideo = normalizedTypes.any { it.startsWith("video/") || it in setOf(".mp4", ".mov", ".webm", ".mkv") }
        val hasNonMediaType = normalizedTypes.isEmpty() || normalizedTypes.any { t ->
            t == "*/*" || (!t.startsWith("image/") && !t.startsWith("video/") &&
                t !in setOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".heic", ".mp4", ".mov", ".webm", ".mkv"))
        }

        val launched = runCatching {
            if (!hasNonMediaType && (wantsImage || wantsVideo)) {
                val mediaType = when {
                    wantsImage && wantsVideo -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
                    wantsVideo -> ActivityResultContracts.PickVisualMedia.VideoOnly
                    else -> ActivityResultContracts.PickVisualMedia.ImageOnly
                }
                val pickReq = PickVisualMediaRequest(mediaType)
                if (request.allowMultiple) {
                    multiVisualMediaLauncher.launch(pickReq)
                } else {
                    singleVisualMediaLauncher.launch(pickReq)
                }
            } else {
                val mimeTypes = normalizedTypes
                    .mapNotNull { token ->
                        when {
                            token.contains("/") -> token
                            token.startsWith(".") -> android.webkit.MimeTypeMap.getSingleton()
                                .getMimeTypeFromExtension(token.removePrefix("."))
                            else -> null
                        }
                    }
                    .distinct()
                    .ifEmpty { listOf("*/*") }
                    .toTypedArray()
                if (request.allowMultiple) {
                    multiDocumentLauncher.launch(mimeTypes)
                } else {
                    singleDocumentLauncher.launch(mimeTypes)
                }
            }
        }.isSuccess

        if (!launched) {
            activeFileRequestId = null
            viewModel.resolveFileChooser(request.id, null)
            viewModel.showMessage("No file picker available on this device")
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val reqId = activeFileRequestId ?: state.pendingFileChooser?.id
        val capturedUri = pendingCameraCaptureUri
        activeFileRequestId = null
        pendingCameraCaptureUri = null
        pendingCameraCaptureRequest = null
        if (reqId != null) {
            viewModel.resolveFileChooser(
                reqId,
                if (success && capturedUri != null) arrayOf(capturedUri) else null
            )
        }
    }

    fun launchCameraCapture(request: PendingFileChooserRequest): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val imageFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile
            )
            pendingCameraCaptureUri = contentUri
            takePictureLauncher.launch(contentUri)
        }.isSuccess
    }

    val cameraCapturePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pendingReq = pendingCameraCaptureRequest
        pendingCameraCaptureRequest = null
        if (pendingReq != null) {
            if (granted) {
                if (!launchCameraCapture(pendingReq)) {
                    launchStandardFilePicker(pendingReq)
                }
            } else {
                // Gracefully degrade to the zero-permission Photo Picker / file chooser
                launchStandardFilePicker(pendingReq)
            }
        }
    }

    LaunchedEffect(state.pendingFileChooser?.id) {
        val request = state.pendingFileChooser ?: return@LaunchedEffect
        activeFileRequestId = request.id
        val normalizedTypes = request.acceptTypes
            .flatMap { it.split(",") }
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

        val wantsVideoOnly = normalizedTypes.isNotEmpty() &&
            normalizedTypes.all { it.startsWith("video/") || it in setOf(".mp4", ".mov", ".webm", ".mkv") }
        val wantsImageOrAny = normalizedTypes.isEmpty() ||
            normalizedTypes.any { it == "*/*" || it.startsWith("image/") || it in setOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".heic") }

        if (request.isCaptureEnabled && wantsImageOrAny && !wantsVideoOnly) {
            val hasCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
            if (hasCamera) {
                val cameraGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (cameraGranted) {
                    if (launchCameraCapture(request)) return@LaunchedEffect
                } else {
                    pendingCameraCaptureRequest = request
                    cameraCapturePermissionLauncher.launch(Manifest.permission.CAMERA)
                    return@LaunchedEffect
                }
            }
        }

        launchStandardFilePicker(request)
    }

    // Request POST_NOTIFICATIONS once on Android 13+ before first download, media session, or TTS playback; degrade cleanly if denied
    var askedNotificationPermission by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val hasActiveDownload = remember(state.downloads) {
        state.downloads.any {
            it.downloadStatus == DownloadStatus.DOWNLOADING || it.downloadStatus == DownloadStatus.QUEUED
        }
    }
    val hasDownloadIntent = hasActiveDownload || state.pendingDownloadConfirmation != null

    LaunchedEffect(state.readerTtsState.isSpeaking, hasDownloadIntent) {
        if ((state.readerTtsState.isSpeaking || hasDownloadIntent) &&
            !askedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun requestSetDefaultBrowser() {
        val intent = DefaultBrowserHelper.createRequestDefaultBrowserIntent(context)
        val launched = runCatching {
            defaultBrowserLauncher.launch(intent)
        }.isSuccess
        if (!launched) {
            runCatching {
                defaultBrowserLauncher.launch(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
            }.onFailure {
                viewModel.showMessage("Open system Settings > Default apps to set Fevro Browser as default")
            }
        }
    }

    val currentScreenName = when (state.activeOverlay) {
        ActiveOverlay.NONE -> if (activeTab.isStartPage) "start_page" else "web_browser"
        ActiveOverlay.OMNIBOX_SEARCH -> "omnibox_search"
        ActiveOverlay.TAB_SWITCHER -> "tab_switcher"
        ActiveOverlay.READER_VIEW -> "reader_view"
        ActiveOverlay.READING_LIST -> "reading_list"
        ActiveOverlay.VIEW_SOURCE -> "view_source"
        ActiveOverlay.LIBRARY -> "library"
        ActiveOverlay.DOWNLOADS -> "downloads"
        ActiveOverlay.PASSWORDS -> "password_vault"
        ActiveOverlay.CUSTOMIZATION -> "customization"
        ActiveOverlay.SETTINGS -> "settings"
    }
    LaunchedEffect(currentScreenName) {
        viewModel.recordScreenView(currentScreenName)
    }

    // Snackbar with optional Undo closed tabs or Undo dismissed Most Visited action
    LaunchedEffect(state.snackbarMessage, state.canUndoClosedTabs, state.canUndoDismissedMostVisited) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        val hasUndo = state.canUndoClosedTabs || state.canUndoDismissedMostVisited
        val result = snackbarHostState.showSnackbar(
            message = msg,
            actionLabel = if (hasUndo) "Undo" else null,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) {
            when {
                state.canUndoClosedTabs -> viewModel.undoCloseTabs()
                state.canUndoDismissedMostVisited -> viewModel.undoDismissMostVisited()
                else -> viewModel.clearSnackbar()
            }
        } else {
            viewModel.clearSnackbar()
        }
    }

    // Predictive Back Handler hierarchy: Fullscreen -> Sheets -> Overlays -> Find -> WebView Back / Return to Parent Tab
    val shouldInterceptBack = fullscreenPair != null ||
        state.activeSheet != ActiveBottomSheet.NONE ||
        state.activeOverlay != ActiveOverlay.NONE ||
        state.findInPage.isActive ||
        !activeTab.isStartPage ||
        state.activeParentTab != null

    BackHandler(enabled = shouldInterceptBack) {
        when {
            fullscreenPair != null -> viewModel.dismissFullscreenVideo()
            state.activeSheet != ActiveBottomSheet.NONE -> viewModel.setBottomSheet(ActiveBottomSheet.NONE)
            state.activeOverlay != ActiveOverlay.NONE -> viewModel.setOverlay(ActiveOverlay.NONE)
            state.findInPage.isActive -> viewModel.closeFindInPage()
            else -> viewModel.goBack()
        }
    }

    val isBottomBar = state.preferences.omniboxPosition == OmniboxPosition.BOTTOM
    val isSiteProtected = remember(activeTab.isStartPage, activeTab.displayHost, state.allowlistedHosts, state.preferences.shieldEnabledGlobally) {
        viewModel.shieldEngine.isSiteProtected(
            if (activeTab.isStartPage) null else activeTab.displayHost
        )
    }
    val visibleTabCount = remember(activeTab.isIncognito, state.tabs) {
        if (activeTab.isIncognito) state.tabs.count { it.isIncognito } else state.tabs.count { !it.isIncognito }
    }

    // Fast, subtle browser tab switch fade (zero bounce or zoom)
    val tabTransitionProgress = remember { Animatable(1f) }
    var lastRenderedTabId by remember { mutableStateOf(activeTab.id) }
    LaunchedEffect(activeTab.id) {
        if (lastRenderedTabId != activeTab.id) {
            lastRenderedTabId = activeTab.id
            tabTransitionProgress.snapTo(0f)
            tabTransitionProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 110)
            )
        }
    }

    fun shareUrl(url: String, title: String = "") {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
            if (title.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, "Share via"))
        }
    }

    val omniboxBarContent: @Composable () -> Unit = {
        BrowserOmniboxBar(
            tab = activeTab,
            activeTabGroup = state.activeTabGroup,
            tabCount = visibleTabCount,
            position = state.preferences.omniboxPosition,
            isSiteProtected = isSiteProtected,
            visible = state.isChromeVisible,
            findInPage = state.findInPage,
            onOmniboxClick = { viewModel.openOmnibox() },
            onSiteInfoClick = { viewModel.openSitePermissionsSheet() },
            onShieldClick = { viewModel.setBottomSheet(ActiveBottomSheet.SHIELD_PANEL) },
            onReaderClick = { viewModel.openReaderView() },
            onBackClick = { viewModel.goBack() },
            onBackLongClick = { viewModel.openTabHistorySheet() },
            onForwardClick = { viewModel.goForward() },
            onReloadOrStopClick = { viewModel.reloadOrStop() },
            onHomeClick = { viewModel.goHome() },
            onTabSwitcherClick = { viewModel.openTabSwitcher() },
            onTabSwitcherLongClick = { viewModel.createNewTab(isIncognito = activeTab.isIncognito) },
            onMenuClick = { viewModel.setBottomSheet(ActiveBottomSheet.TOOLS_MENU) },
            onFindQueryChange = { viewModel.updateFindInPageQuery(it) },
            onFindNext = { viewModel.findNextMatch(it) },
            onCloseFind = { viewModel.closeFindInPage() },
            onSwipeSwitchTab = { dir -> viewModel.swipeSwitchTab(dir) },
            swipeTabsEnabled = state.preferences.swipeTabsEnabled,
            swipeUpUrlBarForTabs = state.preferences.swipeUpUrlBarForTabs,
            quickAction1 = state.preferences.toolbarQuickAction1,
            quickAction2 = state.preferences.toolbarQuickAction2,
            onQuickActionClick = { action ->
                when (action) {
                    ToolbarShortcutAction.NEW_TAB -> viewModel.createNewTab(isIncognito = activeTab.isIncognito)
                    ToolbarShortcutAction.READER_MODE -> viewModel.openReaderView()
                    ToolbarShortcutAction.SHARE -> {
                        if (activeTab.url.isNotBlank()) shareUrl(activeTab.url, activeTab.title)
                    }
                    ToolbarShortcutAction.TRANSLATE -> viewModel.translateActivePage()
                    ToolbarShortcutAction.BURN_SESSION -> viewModel.burnSessionData()
                    ToolbarShortcutAction.HOME -> viewModel.goHome()
                    ToolbarShortcutAction.BOOKMARK -> viewModel.toggleBookmarkActiveTab(pinToSpeedDial = false)
                    ToolbarShortcutAction.DOWNLOADS -> viewModel.openDownloads()
                    ToolbarShortcutAction.FIND_IN_PAGE -> viewModel.openFindInPage()
                    ToolbarShortcutAction.INCOGNITO -> viewModel.createNewTab(isIncognito = true)
                    ToolbarShortcutAction.NONE -> Unit
                }
            },
            progressFlow = viewModel.activeTabProgress
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                if (!isInPictureInPictureMode) {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.navigationBarsPadding()
                    )
                }
            },
            topBar = {
                if (!isBottomBar && !isInPictureInPictureMode) omniboxBarContent()
            },
            bottomBar = {
                if (isBottomBar && !isInPictureInPictureMode) omniboxBarContent()
            }
        ) { innerPadding ->
            val topSafeInset = !isInPictureInPictureMode && (isBottomBar || (!state.isChromeVisible && !state.findInPage.isActive))
            val bottomSafeInset = !isInPictureInPictureMode && !isBottomBar && activeTab.isStartPage
            val showAutofillBar = !isInPictureInPictureMode &&
                !activeTab.isStartPage &&
                !activeTab.hasError &&
                state.preferences.passwordManagerEnabled &&
                state.autofillMatchesForActiveTab.isNotEmpty() &&
                state.autofillBannerDismissedForHost != activeTab.displayHost
            val parentTabForReturn = if (isInPictureInPictureMode) null else state.activeParentTab

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .then(if (topSafeInset && !activeTab.isStartPage) Modifier.statusBarsPadding() else Modifier)
                    .then(if (bottomSafeInset) Modifier.navigationBarsPadding() else Modifier)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = tabTransitionProgress.value
                            if (p < 0.999f) {
                                alpha = 0.72f + 0.28f * p
                            }
                        }
                ) {
                    when {
                        activeTab.isStartPage -> {
                            StartPageView(
                                isIncognito = activeTab.isIncognito,
                                preferences = state.preferences,
                                activeSearchEngineName = state.activeSearchEngine.name,
                                mostVisitedSites = state.mostVisitedSites,
                                speedDials = state.speedDials,
                                selectedNewsCategory = state.selectedNewsCategory,
                                newsArticles = state.newsArticles,
                                isLoadingNews = state.isLoadingNews,
                                newsError = state.newsError,
                                onOpenOmnibox = { viewModel.openOmnibox() },
                                onNavigateUrl = { viewModel.navigateActiveTab(it) },
                                onOpenInNewTab = { url, incognito ->
                                    viewModel.createNewTab(
                                        url = url,
                                        isIncognito = incognito,
                                        parentTabId = activeTab.id
                                    )
                                },
                                onSwitchMode = { incognito -> viewModel.switchBrowsingMode(incognito) },
                                onBurnSession = { viewModel.burnSessionData() },
                                onPinMostVisited = { viewModel.pinMostVisitedSite(it) },
                                onDismissMostVisited = { viewModel.dismissMostVisitedHost(it) },
                                onRestoreDismissedMostVisited = { viewModel.restoreAllDismissedMostVisited() },
                                onAddSpeedDial = { title, url ->
                                    viewModel.saveCustomBookmark(title, url, "Speed Dial", isSpeedDial = true)
                                },
                                onDeleteSpeedDial = { viewModel.deleteBookmark(it) },
                                onSelectNewsCategory = { viewModel.selectNewsCategory(it) },
                                onRefreshNews = { viewModel.refreshNewsFeed(forceRefresh = true) },
                                onNewsSectionVisible = { viewModel.ensureNewsFeedLoadedIfVisible() },
                                onToggleShowNews = { show ->
                                    viewModel.updatePreferences { it.copy(startPageShowNews = show) }
                                    if (!show) {
                                        viewModel.showMessage("News feed turned off (re-enable in Customization)")
                                    }
                                },
                                isDefaultBrowser = state.isDefaultBrowser,
                                onRequestSetDefaultBrowser = { requestSetDefaultBrowser() },
                                onDismissDefaultBrowserPrompt = { viewModel.dismissDefaultBrowserPrompt() },
                                consumedClipboardUrls = state.consumedClipboardUrls,
                                onConsumeClipboardUrl = { viewModel.markClipboardUrlConsumed(it) },
                                onOpenCustomization = { viewModel.openCustomization(CustomizationSection.START_PAGE) },
                                onOpenSettings = { viewModel.openSettings(SettingsSection.GENERAL) },
                                isOnline = state.isOnline,
                                onOpenNetworkSettings = { openDeviceNetworkSettings(context) },
                                applyTopStatusBarPadding = topSafeInset
                            )
                        }
                        activeTab.hasError && activeTab.isSafeBrowsingWarning -> {
                            SafeBrowsingWarningScreen(
                                threatBadge = activeTab.safeBrowsingThreatBadge.ifBlank { "Crypto & Scam Shield" },
                                title = activeTab.securityBlockTitle.ifBlank { "This contract or site is flagged" },
                                description = activeTab.errorDescription,
                                targetUrl = activeTab.safeBrowsingUrl.ifBlank { activeTab.url },
                                isCryptoOrScam = activeTab.isCryptoOrScamWarning,
                                flaggedReason = activeTab.safeBrowsingFlaggedReason,
                                onBackToSafety = { viewModel.safeBrowsingBackToSafety() },
                                onProceedAnyway = { viewModel.safeBrowsingProceedAnyway() }
                            )
                        }
                        activeTab.hasError && activeTab.isOfflineError && !activeTab.isSecurityBlocked -> {
                            OfflineBrowsingScreen(
                                url = activeTab.url,
                                displayHost = activeTab.displayHost,
                                isOnline = state.isOnline,
                                transportLabel = state.networkTransportLabel,
                                readingList = state.readingList,
                                onRetry = { viewModel.retryOfflineActiveTab() },
                                onOpenNetworkSettings = { openDeviceNetworkSettings(context) },
                                onGoHome = { viewModel.goHome() },
                                onOpenReadingList = { viewModel.openReadingList() },
                                onOpenOfflineArticle = { viewModel.openOfflineReadingListItem(it) },
                                onGameActiveChanged = { viewModel.setPlayingOfflineGame(it) }
                            )
                        }
                        activeTab.hasError -> {
                            WebErrorCard(
                                url = activeTab.url,
                                description = activeTab.errorDescription,
                                isSecurityBlocked = activeTab.isSecurityBlocked,
                                securityTitle = activeTab.securityBlockTitle,
                                onRetry = { viewModel.reloadOrStop() },
                                onGoHome = { viewModel.goHome() }
                            )
                        }
                        else -> {
                            val activeWebView = viewModel.getWebViewForTab(activeTab)
                            WebViewViewportWithRefreshAndProgress(
                                webView = activeWebView,
                                isLoading = activeTab.isLoading,
                                loadProgress = activeTab.progress,
                                pullToRefreshEnabled = state.preferences.pullToRefreshEnabled,
                                onRefresh = { viewModel.reloadActiveTab() },
                                modifier = Modifier.fillMaxSize()
                            )

                            // Contextual Local Encrypted Password Auto-Fill Floating Bar
                            AutofillFloatingBar(
                                visible = showAutofillBar,
                                matches = state.autofillMatchesForActiveTab,
                                onAutofill = { cred -> viewModel.autofillActiveTab(cred) },
                                onDismiss = { viewModel.dismissAutofillBanner() },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }

                // Floating Graceful Connectivity Pill while browsing live pages or Start Page
                val isShowingFullOfflinePage = activeTab.hasError && activeTab.isOfflineError && !activeTab.isSecurityBlocked
                val showNetworkPill = !isInPictureInPictureMode &&
                    state.activeOverlay == ActiveOverlay.NONE &&
                    !isShowingFullOfflinePage &&
                    ((!state.isOnline && !state.offlineBannerDismissed) || state.showReconnectedBanner)

                NetworkStatusBanner(
                    visible = showNetworkPill,
                    isOnline = state.isOnline,
                    transportLabel = state.networkTransportLabel,
                    savedReadingCount = state.readingList.size,
                    slideFromTop = true,
                    onOpenNetworkSettings = { openDeviceNetworkSettings(context) },
                    onOpenReadingList = { viewModel.openReadingList() },
                    onDismiss = { viewModel.dismissOfflineBanner() },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .then(if (topSafeInset && activeTab.isStartPage) Modifier.statusBarsPadding() else Modifier)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )

                // Floating One-Tap "Back to Main Tab" Pill when a popup or link opened a new tab
                AnimatedVisibility(
                    visible = parentTabForReturn != null && !activeTab.isPopupReturnDismissed && !showAutofillBar,
                    enter = fadeIn(tween(140)),
                    exit = fadeOut(tween(110)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .then(if (!isBottomBar) Modifier.navigationBarsPadding() else Modifier)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    if (parentTabForReturn != null) {
                        ReturnToParentTabPill(
                            parentLabel = parentTabForReturn.displayHost.ifBlank { parentTabForReturn.title },
                            onReturnClick = { viewModel.returnToParentTab(closeCurrentChild = true) },
                            onDismissClick = { viewModel.dismissReturnToParentBanner() }
                        )
                    }
                }
            }
        }

        // Fast, simple cross-fade for full-screen overlays
        AnimatedContent(
            targetState = state.activeOverlay,
            transitionSpec = {
                fadeIn(tween(130)).togetherWith(fadeOut(tween(100)))
            },
            label = "overlay_transition"
        ) { overlay ->
            when (overlay) {
            ActiveOverlay.OMNIBOX_SEARCH -> {
                OmniboxSearchOverlayHost(
                    viewModel = viewModel,
                    liveSuggestionsEnabled = state.preferences.searchSuggestionsEnabled,
                    searchEngines = state.searchEngines,
                    activeSearchEngine = state.activeSearchEngine,
                    isBottomBar = isBottomBar,
                    isIncognito = activeTab.isIncognito,
                    mostSearchedQueries = state.mostSearchedQueries,
                    consumedClipboardUrls = state.consumedClipboardUrls
                )
            }
            ActiveOverlay.TAB_SWITCHER -> {
                TabSwitcherScreen(
                    tabs = state.tabs,
                    tabGroups = state.tabGroups,
                    activeTabId = state.activeTabId,
                    isIncognitoSegment = state.tabSwitcherIncognitoSegment,
                    searchQuery = state.tabSearchQuery,
                    canUndoClosedTabs = state.canUndoClosedTabs,
                    activeGroupFilterId = state.activeTabGroupFilterId,
                    layoutMode = state.effectiveTabLayout,
                    isMultiSelectMode = state.isTabMultiSelectMode,
                    selectedTabIds = state.selectedTabIds,
                    onSegmentChange = { viewModel.setTabSwitcherSegment(it) },
                    onSearchQueryChange = { viewModel.setTabSearchQuery(it) },
                    onUndoCloseTab = { viewModel.undoCloseTabs() },
                    onFilterGroupChange = { viewModel.setTabGroupFilter(it) },
                    onToggleLayoutMode = { viewModel.toggleTabLayoutMode() },
                    onSelectTab = { viewModel.selectTab(it) },
                    onCloseTab = { viewModel.closeTab(it) },
                    onCreateNewTab = { incognito, groupId ->
                        viewModel.createNewTab(isIncognito = incognito, groupId = groupId)
                    },
                    onReorderTab = { fromId, toId -> viewModel.reorderTab(fromId, toId) },
                    onToggleMultiSelect = { viewModel.setTabMultiSelectMode(it) },
                    onToggleTabSelected = { viewModel.toggleTabSelected(it) },
                    onSelectAll = { viewModel.selectAllTabsInCurrentSegment() },
                    onCloseSelected = { viewModel.closeSelectedTabs() },
                    onCloseOthers = { viewModel.closeOtherTabsInSegment() },
                    onCloseAll = { viewModel.closeAllTabsInSegment() },
                    onCreateGroup = { name, color, ids, incognito ->
                        viewModel.createTabGroup(name, color, ids, incognito)
                    },
                    onAutoGroupBySite = { incognito -> viewModel.autoGroupTabsBySite(incognito) },
                    onAssignTabToGroup = { tabId, groupId -> viewModel.assignTabToGroup(tabId, groupId) },
                    onRenameRecolorGroup = { id, name, color -> viewModel.renameAndRecolorGroup(id, name, color) },
                    onToggleGroupCollapsed = { viewModel.toggleGroupCollapsed(it) },
                    onUngroupCategory = { viewModel.ungroupCategory(it) },
                    onCloseGroup = { viewModel.closeTabGroup(it) },
                    onDismiss = { viewModel.setOverlay(ActiveOverlay.NONE) }
                )
            }
            ActiveOverlay.READER_VIEW -> {
                val isArticleSavedOffline = state.readerArticle?.url?.let { artUrl ->
                    state.readingList.any { it.url == artUrl }
                } ?: false
                ReaderViewOverlay(
                    article = state.readerArticle,
                    isLoading = state.isExtractingReader,
                    isFromOfflineReadingList = state.activeReaderFromOffline,
                    isSavedInReadingList = isArticleSavedOffline,
                    ttsState = state.readerTtsState,
                    fontSizeSp = state.preferences.readerFontSizeSp,
                    paperTheme = state.preferences.readerPaperTheme,
                    fontChoice = state.preferences.readerFontChoice,
                    lineSpacing = state.preferences.readerLineSpacing,
                    onFontSizeChange = { size -> viewModel.updatePreferences { it.copy(readerFontSizeSp = size) } },
                    onPaperThemeChange = { theme -> viewModel.updatePreferences { it.copy(readerPaperTheme = theme) } },
                    onFontChoiceChange = { choice -> viewModel.updatePreferences { it.copy(readerFontChoice = choice) } },
                    onLineSpacingChange = { spacing -> viewModel.updatePreferences { it.copy(readerLineSpacing = spacing) } },
                    onSaveToReadingList = { viewModel.saveCurrentReaderArticleToReadingList() },
                    onToggleTtsBar = { viewModel.toggleReaderTtsBar() },
                    onTtsTogglePlayPause = { viewModel.ttsTogglePlayPause() },
                    onTtsSkipPrevious = { viewModel.ttsSkipPrevious() },
                    onTtsSkipNext = { viewModel.ttsSkipNext() },
                    onTtsCycleSpeed = { viewModel.ttsCycleSpeed() },
                    onTtsStop = { viewModel.ttsStop() },
                    onShareArticle = { title, url -> shareUrl(url, title) },
                    onCopiedArticle = { viewModel.showMessage("Copied clean article text") },
                    onClose = { viewModel.setOverlay(ActiveOverlay.NONE) }
                )
            }
            ActiveOverlay.READING_LIST -> {
                ReadingListScreen(
                    items = state.readingList,
                    canSaveActivePage = !activeTab.isStartPage && !activeTab.hasError,
                    onSaveActivePage = { viewModel.saveActivePageToReadingList() },
                    onOpenOffline = { viewModel.openOfflineReadingListItem(it) },
                    onOpenLiveUrl = { url -> viewModel.navigateActiveTab(url) },
                    onToggleRead = { viewModel.toggleReadingListRead(it) },
                    onDeleteItem = { viewModel.deleteReadingListItem(it) },
                    onClearReadItems = { viewModel.clearReadReadingListItems() },
                    onClose = { viewModel.setOverlay(ActiveOverlay.NONE) }
                )
            }
            ActiveOverlay.VIEW_SOURCE -> {
                ViewSourceOverlay(
                    url = activeTab.url,
                    sourceCode = state.pageSourceCode,
                    isLoading = state.isExtractingSource,
                    onClose = { viewModel.setOverlay(ActiveOverlay.NONE) },
                    onCopied = { viewModel.showMessage("Copied HTML source") }
                )
            }
            ActiveOverlay.LIBRARY -> {
                LibraryAndDownloadsScreen(
                    activeTab = state.activeLibraryTab,
                    bookmarks = state.bookmarks,
                    history = state.history,
                    onTabChange = { viewModel.setLibraryTab(it) },
                    onOpenUrl = { viewModel.navigateActiveTab(it) },
                    onAddBookmark = { title, url, folder, dial ->
                        viewModel.saveCustomBookmark(title, url, folder, dial)
                    },
                    onToggleSpeedDial = { viewModel.toggleSpeedDialPin(it) },
                    onDeleteBookmark = { viewModel.deleteBookmark(it) },
                    onDeleteHistoryItem = { viewModel.deleteHistoryItem(it) },
                    onClearBrowsingData = { h, c, ck, since -> viewModel.clearBrowsingData(h, c, ck, since) },
                    onClose = { viewModel.setOverlay(ActiveOverlay.NONE) }
                )
            }
            ActiveOverlay.DOWNLOADS -> {
                DownloadsScreen(
                    downloads = state.downloads,
                    speedsById = state.downloadSpeedsById,
                    wifiOnlyEnabled = state.preferences.downloadWifiOnly,
                    onStartManualDownload = { url -> viewModel.startManualDownload(url) },
                    onPauseDownload = { viewModel.pauseDownload(it) },
                    onPauseAllDownloads = { viewModel.pauseAllDownloads() },
                    onResumeDownload = { viewModel.resumeDownload(it) },
                    onResumeAllDownloads = { viewModel.resumeAllDownloads() },
                    onCancelDownload = { viewModel.cancelDownload(it) },
                    onDeleteDownload = { id, deleteLocalFile ->
                        viewModel.deleteDownloadRecord(id, deleteLocalFile)
                    },
                    onClearCompletedDownloads = { viewModel.clearCompletedDownloads() },
                    onClearFailedDownloads = { viewModel.clearFailedDownloads() },
                    onOpenFile = { viewModel.openDownloadedFile(context, it) },
                    onShareFile = { viewModel.shareDownloadedFile(context, it) },
                    onOpenSourceUrl = { viewModel.navigateActiveTab(it) },
                    onToggleWifiOnly = { enabled ->
                        viewModel.updatePreferences { it.copy(downloadWifiOnly = enabled) }
                    },
                    onOpenDownloadSettings = { viewModel.openSettings(SettingsSection.DOWNLOADS) },
                    onShowMessage = { viewModel.showMessage(it) },
                    onClose = { viewModel.setOverlay(ActiveOverlay.NONE) }
                )
            }
            ActiveOverlay.PASSWORDS -> {
                PasswordVaultScreen(
                    credentials = state.savedCredentials,
                    neverSaveHosts = state.neverSavePasswordHosts,
                    onSaveCredential = { host, user, pass, existingId ->
                        viewModel.saveManualCredential(host, user, pass, existingId)
                    },
                    onDeleteCredential = { viewModel.deleteCredential(it) },
                    onRemoveNeverSaveHost = { viewModel.removeNeverSavePasswordHost(it) },
                    onClearAll = { viewModel.clearAllSavedCredentials() },
                    onOpenUrl = { viewModel.navigateActiveTab(it) },
                    onCopiedMessage = { viewModel.showMessage(it) },
                    onClose = { viewModel.setOverlay(ActiveOverlay.NONE) }
                )
            }
            ActiveOverlay.CUSTOMIZATION -> {
                CustomizationScreen(
                    section = state.activeCustomizationSection,
                    preferences = state.preferences,
                    onSectionChange = { viewModel.setCustomizationSection(it) },
                    onUpdatePreferences = { viewModel.updatePreferences(it) },
                    onRestoreDismissedMostVisited = { viewModel.restoreAllDismissedMostVisited() },
                    onOpenSettings = { viewModel.openSettings(SettingsSection.GENERAL) },
                    onClose = { viewModel.setOverlay(ActiveOverlay.NONE) }
                )
            }
            ActiveOverlay.SETTINGS -> {
                SettingsAndFiltersScreen(
                    section = state.activeSettingsSection,
                    preferences = state.preferences,
                    searchEngines = state.searchEngines,
                    filterSubscriptions = state.filterSubscriptions,
                    userCustomRules = state.userCustomFilterRules,
                    allowlistedHosts = state.allowlistedHosts,
                    isUpdatingFilters = state.isUpdatingFilterLists,
                    isDefaultBrowser = state.isDefaultBrowser,
                    diagnostics = EngineDiagnosticsInfo(
                        openTabsCount = state.tabs.size,
                        activeFilterRules = state.activeRuleCount,
                        sitePermissionOverridesCount = state.sitePermissionsByHost.size,
                        downloadsCount = state.downloads.size,
                        readingListCount = state.readingList.size,
                        savedPasswordsCount = state.savedCredentials.size,
                        lifetimeTrackersBlocked = state.preferences.totalTrackersBlocked
                    ),
                    onSectionChange = { viewModel.setSettingsSection(it) },
                    onUpdatePreferences = { viewModel.updatePreferences(it) },
                    onApplyPrivacyLevel = { viewModel.applyPrivacyLevel(it) },
                    onSelectAppLanguage = { viewModel.setAppLanguage(it) },
                    onRequestSetDefaultBrowser = { requestSetDefaultBrowser() },
                    onSelectSearchEngine = { viewModel.selectDefaultSearchEngine(it) },
                    onAddCustomSearchEngine = { name, tpl -> viewModel.addCustomSearchEngine(name, tpl) },
                    onDeleteCustomSearchEngine = { viewModel.deleteCustomSearchEngine(it) },
                    onToggleFilterSubscription = { id, enabled -> viewModel.toggleFilterSubscription(id, enabled) },
                    onAddCustomFilterSubscription = { name, url -> viewModel.addCustomFilterSubscription(name, url) },
                    onDeleteCustomFilterSubscription = { viewModel.deleteCustomFilterSubscription(it) },
                    onUpdateFilterListsNow = { viewModel.updateFilterListsNow(silent = false) },
                    onAddCustomBlockedDomain = { viewModel.addCustomBlockedDomain(it) },
                    onRemoveCustomBlockedDomain = { viewModel.removeCustomBlockedDomain(it) },
                    onRemoveAllowlistedHost = { viewModel.removeAllowlistedHost(it) },
                    onOpenCustomization = { viewModel.openCustomization() },
                    onOpenDownloads = { viewModel.openDownloads() },
                    onOpenPasswordVault = { viewModel.openPasswordVault() },
                    onOpenFeedback = { viewModel.openFeedbackSheet() },
                    onClearCacheOnly = { viewModel.clearCacheOnly() },
                    onClearAllBrowsingData = { viewModel.clearBrowsingData(true, true, true, 0L) },
                    onResetAllSitePermissions = { viewModel.resetAllSitePermissions() },
                    onResetAllSettings = { viewModel.resetAllSettingsToDefaults() },
                    onClose = { viewModel.setOverlay(ActiveOverlay.NONE) }
                )
            }
            ActiveOverlay.NONE -> Unit
            }
        }

        // Bottom Sheets
        when (state.activeSheet) {
            ActiveBottomSheet.TOOLS_MENU -> {
                val isBookmarked = state.bookmarks.any { it.url == activeTab.url }
                val isSavedInReadingList = !activeTab.isStartPage && state.readingList.any { it.url == activeTab.url }
                val activeDownloadCount = state.downloads.count {
                    it.downloadStatus == DownloadStatus.DOWNLOADING || it.downloadStatus == DownloadStatus.QUEUED
                }
                BrowserToolsSheet(
                    tab = activeTab,
                    activeTabGroup = state.activeTabGroup,
                    tabGroups = state.tabGroups.filter { it.isIncognito == activeTab.isIncognito },
                    isBookmarked = isBookmarked,
                    isSavedInReadingList = isSavedInReadingList,
                    unreadReadingListCount = state.unreadReadingListCount,
                    activeDownloadCount = activeDownloadCount,
                    savedPasswordCount = state.savedCredentials.size,
                    preferences = state.preferences,
                    onDismiss = { viewModel.setBottomSheet(ActiveBottomSheet.NONE) },
                    onGoHome = { viewModel.goHome() },
                    onGoForward = { viewModel.goForward() },
                    onNewTab = { viewModel.createNewTab(isIncognito = false) },
                    onNewIncognitoTab = { viewModel.createNewTab(isIncognito = true) },
                    onToggleBookmark = { viewModel.toggleBookmarkActiveTab(pinToSpeedDial = false) },
                    onPinToSpeedDial = { viewModel.toggleBookmarkActiveTab(pinToSpeedDial = true) },
                    onToggleDesktopMode = { viewModel.toggleDesktopModeForActiveTab() },
                    onOpenReaderView = { viewModel.openReaderView() },
                    onOpenReadingList = { viewModel.openReadingList() },
                    onSaveToReadingList = { viewModel.saveActivePageToReadingList() },
                    onOpenSitePermissions = { viewModel.openSitePermissionsSheet() },
                    onOpenFindInPage = { viewModel.openFindInPage() },
                    onToggleForceDark = {
                        viewModel.updatePreferences { prefs ->
                            val enable = !prefs.forceDarkWebPages
                            prefs.copy(
                                forceDarkWebPages = enable,
                                darkWebpageMode = if (enable) DarkWebpageMode.ALWAYS else DarkWebpageMode.AUTO
                            )
                        }
                    },
                    onZoomChange = { viewModel.setZoomForActiveTab(it) },
                    onTranslatePage = { viewModel.translateActivePage() },
                    onAssignTabToGroup = { groupId -> viewModel.assignTabToGroup(activeTab.id, groupId) },
                    onCreateGroupForActiveTab = { name, color ->
                        viewModel.createTabGroup(name, color, setOf(activeTab.id), activeTab.isIncognito)
                    },
                    onBurnSession = { viewModel.burnSessionData() },
                    onShare = { shareUrl(activeTab.url, activeTab.title) },
                    onCopyUrl = {
                        clipboard.setText(AnnotatedString(activeTab.url))
                        viewModel.markClipboardUrlConsumed(activeTab.url)
                        viewModel.showMessage("Link copied to clipboard")
                    },
                    onPrintPage = { viewModel.printActivePage(context) },
                    onViewSource = { viewModel.openViewSource() },
                    onOpenLibrary = { viewModel.openLibrary(it) },
                    onOpenDownloads = { viewModel.openDownloads() },
                    onOpenPasswords = { viewModel.openPasswordVault() },
                    onOpenFeedback = { viewModel.openFeedbackSheet() },
                    onOpenCustomization = { viewModel.openCustomization() },
                    onOpenSettings = { viewModel.openSettings(it) }
                )
            }
            ActiveBottomSheet.SHIELD_PANEL -> {
                SwiftShieldPanelSheet(
                    tab = activeTab,
                    preferences = state.preferences,
                    isSiteProtected = isSiteProtected,
                    activeRuleCount = state.activeRuleCount,
                    onDismiss = { viewModel.setBottomSheet(ActiveBottomSheet.NONE) },
                    onToggleSiteProtection = { viewModel.toggleProtectionForCurrentSite() },
                    onToggleCosmetic = { enabled ->
                        viewModel.updatePreferences { it.copy(cosmeticBlockingEnabled = enabled) }
                    },
                    onToggleStripParams = { enabled ->
                        viewModel.updatePreferences { it.copy(stripTrackingParamsEnabled = enabled) }
                    },
                    onTogglePopups = { enabled ->
                        viewModel.updatePreferences { it.copy(blockPopupsAndRedirects = enabled) }
                    },
                    onToggleAnnoyances = { enabled ->
                        viewModel.updatePreferences { it.copy(blockAnnoyances = enabled) }
                    },
                    onToggleTurboMode = { enabled ->
                        viewModel.updatePreferences { it.copy(turboModeEnabled = enabled) }
                    },
                    onCycleImagePolicy = {
                        val policies = ImageLoadingPolicy.entries
                        val next = policies[(state.preferences.imageLoadingPolicy.ordinal + 1) % policies.size]
                        viewModel.updatePreferences { it.copy(imageLoadingPolicy = next) }
                    },
                    onApplyPrivacyLevel = { viewModel.applyPrivacyLevel(it) },
                    onOpenSitePermissions = { viewModel.openSitePermissionsSheet() },
                    onClearSiteData = { viewModel.clearDataForCurrentSite() },
                    onOpenFilterSettings = { viewModel.openSettings(SettingsSection.SHIELD) }
                )
            }
            ActiveBottomSheet.SITE_PERMISSIONS -> {
                if (!activeTab.isStartPage) {
                    val normalizedHost = SwiftShieldEngine.normalizeHost(activeTab.url)
                        .ifBlank { activeTab.displayHost }
                    val sitePermission = state.sitePermissionsByHost[normalizedHost]
                        ?: SitePermissionEntity(host = normalizedHost)
                    SitePermissionsSheet(
                        tab = activeTab,
                        permission = sitePermission,
                        isShieldActive = isSiteProtected,
                        onDismiss = { viewModel.setBottomSheet(ActiveBottomSheet.NONE) },
                        onUpdatePermission = { transform, reloadAfter ->
                            viewModel.updateSitePermissionForActiveHost(transform, reloadAfter)
                        },
                        onToggleShield = { viewModel.toggleProtectionForCurrentSite() },
                        onClearSiteData = { viewModel.clearDataForCurrentSite() },
                        onResetPermissions = { viewModel.resetSitePermissionsForActiveHost() }
                    )
                }
            }
            ActiveBottomSheet.CONTEXT_MENU -> {
                state.contextMenuPayload?.let { payload ->
                    LinkContextMenuSheet(
                        payload = payload,
                        onDismiss = { viewModel.setBottomSheet(ActiveBottomSheet.NONE) },
                        onOpenNewTab = { url ->
                            viewModel.createNewTab(url = url, isIncognito = false, parentTabId = activeTab.id)
                        },
                        onOpenIncognito = { url ->
                            viewModel.createNewTab(url = url, isIncognito = true, parentTabId = activeTab.id)
                        },
                        onDownloadUrl = { url, isImage ->
                            viewModel.startManualDownload(url, if (isImage) "image/*" else null)
                        },
                        onCopyUrl = { url ->
                            clipboard.setText(AnnotatedString(url))
                            viewModel.markClipboardUrlConsumed(url)
                            viewModel.showMessage("Address copied")
                        },
                        onShareUrl = { url -> shareUrl(url) }
                    )
                }
            }
            ActiveBottomSheet.TAB_HISTORY -> {
                TabHistoryBottomSheet(
                    entries = state.tabHistoryEntries,
                    onDismiss = { viewModel.setBottomSheet(ActiveBottomSheet.NONE) },
                    onSelectIndex = { viewModel.navigateToTabHistoryIndex(it) }
                )
            }
            ActiveBottomSheet.SAVE_PASSWORD -> {
                state.pendingCredentialPrompt?.let { prompt ->
                    SavePasswordPromptSheet(
                        prompt = prompt,
                        onSave = { user, pass -> viewModel.savePendingCredential(user, pass) },
                        onNeverForSite = { viewModel.neverSaveForPendingHost() },
                        onDismiss = { viewModel.dismissSavePasswordPrompt() }
                    )
                }
            }
            ActiveBottomSheet.FEEDBACK -> {
                FeedbackBottomSheet(
                    recentFeedbackEntries = state.feedbackEntries,
                    isSubmitting = state.isSubmittingFeedback,
                    errorMessage = state.feedbackErrorMessage,
                    onClearError = { viewModel.clearFeedbackError() },
                    onSubmit = { rating, cat, msg -> viewModel.submitFeedback(rating, cat, msg) },
                    onDismiss = { viewModel.setBottomSheet(ActiveBottomSheet.NONE) }
                )
            }
            ActiveBottomSheet.NONE -> Unit
        }

        // Live Per-Site Hardware Permission Request Dialog (Camera, Microphone, Location)
        state.pendingSitePermissionPrompt?.let { prompt ->
            SitePermissionPromptDialog(
                prompt = prompt,
                onAllow = { rememberChoice ->
                    val requiredAndroidPerms = buildList {
                        prompt.requestedKinds.forEach { kind ->
                            when (kind) {
                                SitePermissionKind.CAMERA -> add(Manifest.permission.CAMERA)
                                SitePermissionKind.MICROPHONE -> add(Manifest.permission.RECORD_AUDIO)
                                SitePermissionKind.LOCATION -> {
                                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            }
                        }
                    }.distinct()
                    val missingPerms = requiredAndroidPerms.filter { perm ->
                        ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
                    }
                    if (missingPerms.isEmpty()) {
                        viewModel.resolvePendingSitePermission(allow = true, rememberChoice = rememberChoice)
                    } else {
                        pendingRememberSitePermission = rememberChoice
                        runtimePermissionLauncher.launch(missingPerms.toTypedArray())
                    }
                },
                onBlock = { rememberChoice ->
                    viewModel.resolvePendingSitePermission(allow = false, rememberChoice = rememberChoice)
                }
            )
        }

        // Native JavaScript alert(), confirm(), prompt() & HTTP Auth dialogs
        state.pendingWebDialog?.let { dialog ->
            WebInteractionDialogHost(
                dialog = dialog,
                onJsAlertDismiss = { id -> viewModel.resolveJsAlert(id) },
                onJsConfirmResult = { id, confirmed -> viewModel.resolveJsConfirm(id, confirmed) },
                onJsPromptResult = { id, value -> viewModel.resolveJsPrompt(id, value) },
                onHttpAuthResult = { id, user, pass -> viewModel.resolveHttpAuth(id, user, pass) }
            )
        }

        // Download Confirmation Dialog (when "Ask Before Downloading" is enabled)
        state.pendingDownloadConfirmation?.let { pending ->
            val sourceHost = SwiftShieldEngine.normalizeHost(pending.url)
            val mime = pending.mimeType.orEmpty()
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingDownload() },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = { Text(strings.downloadFileQuestion) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = pending.suggestedFileName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (sourceHost.isNotBlank()) {
                            Text(
                                text = "From: $sourceHost",
                                style = MonoCodeStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (mime.isNotBlank()) {
                            Text(
                                text = "Type: $mime",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { viewModel.confirmPendingDownload() },
                        modifier = Modifier.testTag("confirm_pending_download_button")
                    ) {
                        Text(strings.download)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { viewModel.dismissPendingDownload() },
                        modifier = Modifier.testTag("cancel_pending_download_button")
                    ) {
                        Text(strings.cancel)
                    }
                }
            )
        }

        // Fullscreen Video Overlay
        fullscreenPair?.let { (customView, _) ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { container ->
                        if (container.childCount != 1 || container.getChildAt(0) !== customView) {
                            container.removeAllViews()
                            (customView.parent as? ViewGroup)?.removeView(customView)
                            container.addView(
                                customView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                        if (isInPictureInPictureMode || !isInPictureInPictureMode) {
                            customView.requestLayout()
                            container.requestLayout()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun ReturnToParentTabPill(
    parentLabel: String,
    onReturnClick: () -> Unit,
    onDismissClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = Modifier
            .widthIn(max = 340.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onReturnClick)
            .testTag("return_to_parent_tab_pill")
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = "Back to $parentLabel",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Tap or press Back to close popup tab",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismissClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dismiss_return_parent_pill")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Keep this tab open",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun WebErrorCard(
    url: String,
    description: String,
    isSecurityBlocked: Boolean = false,
    securityTitle: String = "",
    onRetry: () -> Unit,
    onGoHome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 1.dp,
                color = if (isSecurityBlocked) {
                    MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ),
            tonalElevation = 2.dp,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), CircleShape)
                ) {
                    Icon(
                        imageVector = if (isSecurityBlocked) Icons.Filled.GppBad else Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text(
                    text = if (isSecurityBlocked && securityTitle.isNotBlank()) securityTitle else "Page Could Not Load",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = url,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                Spacer(Modifier.height(6.dp))
                val strings = LocalAppStrings.current
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isSecurityBlocked) {
                        Button(
                            onClick = onGoHome,
                            modifier = Modifier.testTag("security_back_to_safety_button")
                        ) {
                            Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(strings.backToSafety)
                        }
                    } else {
                        OutlinedButton(onClick = onGoHome) {
                            Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(strings.startPage)
                        }
                        Button(onClick = onRetry, modifier = Modifier.testTag("error_retry_button")) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(strings.retry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SafeBrowsingWarningScreen(
    threatBadge: String,
    title: String,
    description: String,
    targetUrl: String,
    isCryptoOrScam: Boolean = false,
    flaggedReason: String = "",
    onBackToSafety: () -> Unit,
    onProceedAnyway: () -> Unit
) {
    var showAdvanced by remember(targetUrl) { mutableStateOf(false) }
    val dangerRed = Color(0xFFDC2626)
    val accentColor = if (isCryptoOrScam) Color(0xFFF59E0B) else dangerRed

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A070A))
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF280C11),
            border = BorderStroke(1.5.dp, dangerRed.copy(alpha = 0.72f)),
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("safe_browsing_warning_card")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(dangerRed.copy(alpha = 0.2f))
                        .border(1.5.dp, accentColor.copy(alpha = 0.65f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Filled.GppBad,
                        contentDescription = "Crypto and scam shield warning",
                        tint = if (isCryptoOrScam) Color(0xFFFDE68A) else Color(0xFFFCA5A5),
                        modifier = Modifier.size(38.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (isCryptoOrScam) Color(0xFFFDE68A) else Color(0xFFFCA5A5),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = threatBadge.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFFFFBEB)
                        )
                    }
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFFECACA),
                    textAlign = TextAlign.Center
                )

                if (flaggedReason.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = dangerRed.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = flaggedReason,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFFEF3C7)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, dangerRed.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = targetUrl,
                        style = MonoCodeStyle,
                        color = Color(0xFFFCA5A5),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                val strings = LocalAppStrings.current
                Button(
                    onClick = onBackToSafety,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF7F1D1D)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("safe_browsing_back_to_safety")
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.backToSafety, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }

                TextButton(
                    onClick = { showAdvanced = !showAdvanced },
                    modifier = Modifier.testTag("safe_browsing_advanced_toggle")
                ) {
                    Text(
                        text = if (showAdvanced) "Hide Advanced" else "Advanced",
                        color = Color(0xFFFECACA)
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showAdvanced) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = Color(0xFFFECACA),
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(visible = showAdvanced) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Fevro Browser's on-device threat guard (and system WebView Safe Browsing where available) flagged signs of phishing, wallet-draining, malware, or spoofing on this address. Continuing may put your wallet, passwords, or personal data at risk.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFCA5A5),
                            textAlign = TextAlign.Center
                        )
                        OutlinedButton(
                            onClick = onProceedAnyway,
                            border = BorderStroke(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("safe_browsing_proceed_anyway")
                        ) {
                            Text(
                                text = "Proceed to site anyway (unsafe)",
                                color = Color(0xFFFEE2E2),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun openDeviceNetworkSettings(context: android.content.Context) {
    val candidates = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
        }
        add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        add(Intent(Settings.ACTION_WIFI_SETTINGS))
    }
    for (intent in candidates) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (launched) return
    }
}

@Composable
private fun OmniboxSearchOverlayHost(
    viewModel: BrowserViewModel,
    liveSuggestionsEnabled: Boolean,
    searchEngines: List<com.ashgranger.fevro.viewmodel.SearchEngine>,
    activeSearchEngine: com.ashgranger.fevro.viewmodel.SearchEngine,
    isBottomBar: Boolean,
    isIncognito: Boolean,
    mostSearchedQueries: List<com.ashgranger.fevro.data.SearchQueryHistoryEntity>,
    consumedClipboardUrls: Set<String>
) {
    val omniboxState by viewModel.omniboxState.collectAsStateWithLifecycle()
    OmniboxSearchOverlay(
        query = omniboxState.query,
        suggestions = omniboxState.suggestions,
        isLoadingRemoteSuggestions = omniboxState.isLoadingRemoteSuggestions,
        liveSuggestionsEnabled = liveSuggestionsEnabled,
        instantAnswer = omniboxState.instantAnswer,
        matchingOpenTabs = omniboxState.matchingOpenTabs,
        searchEngines = searchEngines,
        activeSearchEngine = activeSearchEngine,
        isBottomBar = isBottomBar,
        isIncognito = isIncognito,
        mostSearchedQueries = mostSearchedQueries,
        consumedClipboardUrls = consumedClipboardUrls,
        onConsumeClipboardUrl = { viewModel.markClipboardUrlConsumed(it) },
        onQueryChange = { text, engineId -> viewModel.onOmniboxQueryChange(text, engineId) },
        onSubmit = { text, engineId -> viewModel.submitOmnibox(text, engineId) },
        onSuggestionClick = { viewModel.navigateActiveTab(it) },
        onSwitchToOpenTab = { viewModel.selectTab(it) },
        onCopyInstantAnswer = { ans -> viewModel.showMessage("Copied $ans") },
        onDeleteMostSearched = { viewModel.deleteMostSearchedQuery(it) },
        onClearMostSearched = { viewModel.clearMostSearchedQueries() },
        onDismiss = { viewModel.setOverlay(ActiveOverlay.NONE) }
    )
}

