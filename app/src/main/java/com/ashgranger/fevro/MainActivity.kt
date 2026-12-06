package com.ashgranger.fevro

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.app.SearchManager
import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.ashgranger.fevro.data.ThemeMode
import com.ashgranger.fevro.engine.BrowserMediaCommand
import com.ashgranger.fevro.engine.BrowserMediaHub
import com.ashgranger.fevro.localization.AppLanguage
import com.ashgranger.fevro.localization.LocalAppStrings
import com.ashgranger.fevro.localization.appStringsFor
import com.ashgranger.fevro.ui.BrowserRootScreen
import com.ashgranger.fevro.ui.theme.SwiftWebTheme
import com.ashgranger.fevro.viewmodel.ActiveOverlay
import com.ashgranger.fevro.viewmodel.BrowserViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity() {

    private val viewModel: BrowserViewModel by viewModels()
    private var isInPipModeState by mutableStateOf(false)
    private var pipReceiverRegistered = false

    private val pipMediaReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PIP_REWIND_10 -> {
                    BrowserMediaHub.dispatchCommand(BrowserMediaCommand.SEEK_BACKWARD)
                }
                ACTION_PIP_PLAY_PAUSE -> {
                    BrowserMediaHub.dispatchCommand(BrowserMediaCommand.TOGGLE_PLAY_PAUSE)
                }
                ACTION_PIP_FORWARD_10 -> {
                    BrowserMediaHub.dispatchCommand(BrowserMediaCommand.SEEK_FORWARD)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        registerPipReceiver()
        handleIncomingIntent(intent)
        scheduleOneTimeWebViewWarmupAfterFirstFrame()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val fullscreenView by viewModel.fullscreenCustomView.collectAsStateWithLifecycle()
            val mediaState by BrowserMediaHub.stateFlow.collectAsStateWithLifecycle()
            val isIncognito = state.activeTab?.isIncognito == true ||
                (state.activeOverlay == ActiveOverlay.TAB_SWITCHER && state.tabSwitcherIncognitoSegment)
            val configuration = LocalConfiguration.current
            val selectedLanguage = remember(state.preferences.appLanguageTag) {
                AppLanguage.fromTag(state.preferences.appLanguageTag)
            }
            val effectiveLanguage = remember(selectedLanguage, configuration) {
                val deviceLocale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    configuration.locales.get(0) ?: Locale.getDefault()
                } else {
                    @Suppress("DEPRECATION")
                    configuration.locale ?: Locale.getDefault()
                }
                AppLanguage.resolveEffective(selectedLanguage, deviceLocale)
            }
            val appStrings = remember(effectiveLanguage) { appStringsFor(effectiveLanguage) }
            val layoutDirection = if (effectiveLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

            LaunchedEffect(selectedLanguage) {
                AppLanguage.syncSystemAppLocale(this@MainActivity, selectedLanguage)
            }

            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when {
                isIncognito -> true
                state.preferences.themeMode == ThemeMode.DARK || state.preferences.themeMode == ThemeMode.AMOLED -> true
                state.preferences.themeMode == ThemeMode.LIGHT -> false
                else -> systemDark
            }

            LaunchedEffect(useDarkTheme) {
                val barStyle = if (useDarkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            LaunchedEffect(state.preferences.themeMode) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val uiModeManager = getSystemService(UiModeManager::class.java)
                    val targetNightMode = when (state.preferences.themeMode) {
                        ThemeMode.DARK, ThemeMode.AMOLED -> UiModeManager.MODE_NIGHT_YES
                        ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                        ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                    }
                    runCatching { uiModeManager?.setApplicationNightMode(targetNightMode) }
                }
                viewModel.onSystemUiModeChanged()
            }

            // Keep floating PiP window RemoteActions (Rewind 10s, Play/Pause, Forward 10s),
            // dynamic video aspect ratio, and auto-enter PiP synchronized strictly with active video playback.
            val canAutoEnterPip = BrowserViewModel.evaluatePipEligibility(
                activeTab = state.activeTab,
                activeOverlay = state.activeOverlay,
                hasFullscreenView = fullscreenView != null,
                activeMediaTabId = state.activeMediaTabId,
                isWebMediaPlaying = state.isWebMediaPlaying,
                isWebVideoPlaying = state.isWebVideoPlaying
            )
            val isMediaPlaying = state.isWebMediaPlaying ||
                (mediaState.source == com.ashgranger.fevro.engine.BrowserMediaSource.WEB_MEDIA && mediaState.isPlaying)
            val aspectRatioPair = remember(state.activeTabId, state.activeMediaTabId, state.activeVideoWidth, state.activeVideoHeight) {
                viewModel.getSafePipAspectRatio()
            }
            LaunchedEffect(canAutoEnterPip, isMediaPlaying, aspectRatioPair) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
                ) {
                    runCatching {
                        setPictureInPictureParams(
                            buildPipParams(
                                isPlaying = isMediaPlaying,
                                autoEnterEnabled = canAutoEnterPip,
                                aspectRatio = Rational(aspectRatioPair.first, aspectRatioPair.second)
                            )
                        )
                    }
                }
            }

            CompositionLocalProvider(
                LocalAppStrings provides appStrings,
                LocalLayoutDirection provides layoutDirection
            ) {
                SwiftWebTheme(
                    themeMode = state.preferences.themeMode,
                    useDynamicColor = state.preferences.useDynamicColor,
                    accentPreset = state.preferences.accentPreset,
                    isIncognito = isIncognito
                ) {
                    BrowserRootScreen(
                        viewModel = viewModel,
                        isInPictureInPictureMode = isInPipModeState
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
    }

    override fun onDestroy() {
        if (pipReceiverRegistered) {
            runCatching { unregisterReceiver(pipMediaReceiver) }
            pipReceiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        viewModel.onSystemUiModeChanged()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
        viewModel.onPipModeChanged(isInPictureInPictureMode)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            val isPlaying = viewModel.uiState.value.isWebMediaPlaying ||
                (BrowserMediaHub.currentState.source == com.ashgranger.fevro.engine.BrowserMediaSource.WEB_MEDIA &&
                    BrowserMediaHub.currentState.isPlaying)
            val (w, h) = viewModel.getSafePipAspectRatio()
            runCatching {
                setPictureInPictureParams(
                    buildPipParams(
                        isPlaying = isPlaying,
                        autoEnterEnabled = viewModel.shouldEnterPictureInPicture(),
                        aspectRatio = Rational(w, h)
                    )
                )
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            viewModel.shouldEnterPictureInPicture() &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            runCatching {
                val isPlaying = viewModel.uiState.value.isWebMediaPlaying ||
                    (BrowserMediaHub.currentState.source == com.ashgranger.fevro.engine.BrowserMediaSource.WEB_MEDIA &&
                        BrowserMediaHub.currentState.isPlaying)
                val (w, h) = viewModel.getSafePipAspectRatio()
                enterPictureInPictureMode(
                    buildPipParams(
                        isPlaying = isPlaying,
                        autoEnterEnabled = true,
                        aspectRatio = Rational(w, h)
                    )
                )
            }
        }
    }

    private fun registerPipReceiver() {
        if (pipReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_REWIND_10)
            addAction(ACTION_PIP_PLAY_PAUSE)
            addAction(ACTION_PIP_FORWARD_10)
        }
        ContextCompat.registerReceiver(
            this,
            pipMediaReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        pipReceiverRegistered = true
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildPipParams(
        isPlaying: Boolean,
        autoEnterEnabled: Boolean,
        aspectRatio: Rational = Rational(16, 9)
    ): PictureInPictureParams {
        val rewindIntent = PendingIntent.getBroadcast(
            this,
            PIP_REQ_REWIND,
            Intent(ACTION_PIP_REWIND_10).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val playPauseIntent = PendingIntent.getBroadcast(
            this,
            PIP_REQ_PLAY_PAUSE,
            Intent(ACTION_PIP_PLAY_PAUSE).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val forwardIntent = PendingIntent.getBroadcast(
            this,
            PIP_REQ_FORWARD,
            Intent(ACTION_PIP_FORWARD_10).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val rewindAction = RemoteAction(
            Icon.createWithResource(this, android.R.drawable.ic_media_rew),
            "Rewind 10s",
            "Rewind video 10 seconds",
            rewindIntent
        )
        val playPauseAction = RemoteAction(
            Icon.createWithResource(
                this,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            ),
            if (isPlaying) "Pause" else "Play",
            if (isPlaying) "Pause video" else "Play video",
            playPauseIntent
        )
        val forwardAction = RemoteAction(
            Icon.createWithResource(this, android.R.drawable.ic_media_ff),
            "Forward 10s",
            "Seek video forward 10 seconds",
            forwardIntent
        )

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(aspectRatio)
            .setActions(listOf(rewindAction, playPauseAction, forwardAction))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnterEnabled)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    override fun onStop() {
        super.onStop()
        viewModel.persistOpenTabsNow()
        if (isFinishing) {
            viewModel.handleClearOnExitIfNeeded()
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            ACTION_SHORTCUT_NEW_TAB,
            ACTION_SHORTCUT_INCOGNITO,
            ACTION_SHORTCUT_READING_LIST -> {
                viewModel.handleLauncherShortcut(action)
            }
            ACTION_OPEN_DOWNLOADS -> {
                viewModel.openDownloads()
            }
            Intent.ACTION_WEB_SEARCH -> {
                val query = intent.getStringExtra(SearchManager.QUERY)?.trim()
                if (!query.isNullOrEmpty()) {
                    viewModel.submitOmnibox(query)
                }
            }
            Intent.ACTION_PROCESS_TEXT -> {
                val selectedText = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()
                if (!selectedText.isNullOrEmpty()) {
                    viewModel.submitOmnibox(selectedText)
                }
            }
            Intent.ACTION_SEND -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
                if (!sharedText.isNullOrEmpty()) {
                    viewModel.submitOmnibox(sharedText)
                }
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data
                val scheme = uri?.scheme?.lowercase(Locale.ROOT)
                if (uri != null && (scheme == "content" || scheme == "file")) {
                    openLocalHtmlUri(uri)
                } else if (uri != null && (scheme == "http" || scheme == "https")) {
                    val incomingUrl = intent.dataString
                    if (!incomingUrl.isNullOrBlank()) {
                        viewModel.navigateActiveTab(incomingUrl)
                    }
                }
            }
        }
    }

    private fun scheduleOneTimeWebViewWarmupAfterFirstFrame() {
        if (!webViewWarmedUp.compareAndSet(false, true)) return
        runCatching {
            window.decorView.post {
                if (isFinishing || isDestroyed) return@post
                runCatching {
                    Looper.myQueue().addIdleHandler {
                        if (!isFinishing && !isDestroyed) {
                            viewModel.sessionManager.prewarm()
                        }
                        false
                    }
                }
            }
        }
    }

    private fun openLocalHtmlUri(uri: Uri) {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val maxBytes = 2 * 1024 * 1024 // 2 MB cap to guard memory
                val html = runCatching {
                    contentResolver.openInputStream(uri)?.use { input ->
                        val out = ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        var total = 0
                        while (total < maxBytes) {
                            val read = input.read(buffer, 0, minOf(buffer.size, maxBytes - total))
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                            total += read
                        }
                        out.toString(Charsets.UTF_8.name())
                    }
                }.getOrNull()
                val displayName = resolveUriDisplayName(uri) ?: uri.lastPathSegment ?: "Local Document"
                html to displayName
            }

            val (html, displayName) = result
            if (!html.isNullOrBlank()) {
                viewModel.openLocalHtmlContent(displayName, html)
            } else {
                viewModel.showMessage("Could not open local HTML file")
            }
        }
    }

    private fun resolveUriDisplayName(uri: Uri): String? {
        return runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    companion object {
        private val webViewWarmedUp = AtomicBoolean(false)

        const val ACTION_SHORTCUT_NEW_TAB = "com.ashgranger.fevro.action.SHORTCUT_NEW_TAB"
        const val ACTION_SHORTCUT_INCOGNITO = "com.ashgranger.fevro.action.SHORTCUT_INCOGNITO"
        const val ACTION_SHORTCUT_READING_LIST = "com.ashgranger.fevro.action.SHORTCUT_READING_LIST"
        const val ACTION_OPEN_DOWNLOADS = "com.ashgranger.fevro.action.OPEN_DOWNLOADS"

        private const val ACTION_PIP_REWIND_10 = "com.ashgranger.fevro.pip.REWIND_10"
        private const val ACTION_PIP_PLAY_PAUSE = "com.ashgranger.fevro.pip.PLAY_PAUSE"
        private const val ACTION_PIP_FORWARD_10 = "com.ashgranger.fevro.pip.FORWARD_10"

        private const val PIP_REQ_REWIND = 5101
        private const val PIP_REQ_PLAY_PAUSE = 5102
        private const val PIP_REQ_FORWARD = 5103
    }
}
