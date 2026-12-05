package com.example.ui.components

import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Native touch-aware FrameLayout that intercepts downward pull gestures ONLY when
 * the hosted WebView is scrolled to the very top (scrollY == 0), ensuring reliable
 * pull-to-refresh on WebViews (which do not participate in Compose NestedScroll)
 * without interfering with normal scrolling, horizontal carousels, or pinch-to-zoom.
 */
private class PullToRefreshWebViewHost(context: Context) : FrameLayout(context) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val triggerDistancePx = 92f * resources.displayMetrics.density
    private val maxPullPx = 156f * resources.displayMetrics.density

    var pullEnabled: Boolean = true
    var isRefreshing: Boolean = false
    var onPullProgressChanged: (Float) -> Unit = {}
    var onRefreshTriggered: () -> Unit = {}

    private var startX = 0f
    private var startY = 0f
    private var isDraggingDown = false
    private var currentPullPx = 0f

    private fun hostedWebView(): WebView? {
        return (0 until childCount).firstNotNullOfOrNull { getChildAt(it) as? WebView }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!pullEnabled || isRefreshing || ev.pointerCount > 1) {
            if (isDraggingDown) resetPull(trigger = false)
            return false
        }
        val wv = hostedWebView() ?: return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = ev.x
                startY = ev.y
                isDraggingDown = false
                currentPullPx = 0f
            }
            MotionEvent.ACTION_MOVE -> {
                val dy = ev.y - startY
                val dx = ev.x - startX
                val atVeryTop = wv.scrollY <= 0 && !wv.canScrollVertically(-1)
                if (atVeryTop && dy > touchSlop * 1.5f && dy > abs(dx) * 1.4f) {
                    isDraggingDown = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDraggingDown = false
            }
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isDraggingDown) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val rawDy = (event.y - startY).coerceAtLeast(0f)
                // Smooth rubber-band damping
                currentPullPx = (rawDy * 0.52f).coerceIn(0f, maxPullPx)
                val fraction = (currentPullPx / triggerDistancePx).coerceIn(0f, 1.25f)
                onPullProgressChanged(fraction)
                return true
            }
            MotionEvent.ACTION_UP -> {
                val shouldRefresh = currentPullPx >= triggerDistancePx
                resetPull(trigger = shouldRefresh)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                resetPull(trigger = false)
                return true
            }
        }
        return true
    }

    private fun resetPull(trigger: Boolean) {
        isDraggingDown = false
        currentPullPx = 0f
        onPullProgressChanged(0f)
        if (trigger) {
            onRefreshTriggered()
        }
    }
}

/**
 * Hosts a WebView with reliable native pull-to-refresh gesture support.
 * Page-load progress is rendered solely by the active omnibox bar to avoid
 * duplicate top and bottom progress indicators.
 */
@Composable
fun WebViewViewportWithRefreshAndProgress(
    webView: WebView,
    isLoading: Boolean,
    @Suppress("UNUSED_PARAMETER") loadProgress: Int,
    pullToRefreshEnabled: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pullFraction by remember { mutableFloatStateOf(0f) }
    var triggeredRefresh by remember(webView) { mutableStateOf(false) }

    if (!isLoading && triggeredRefresh) {
        triggeredRefresh = false
    }

    val density = LocalDensity.current
    val maxIndicatorOffsetPx = with(density) { 56.dp.toPx() }
    val showPullIndicator = pullFraction > 0.04f || (triggeredRefresh && isLoading)
    val indicatorOffsetY = if (triggeredRefresh && isLoading) {
        with(density) { 18.dp.toPx() }.roundToInt()
    } else {
        (pullFraction.coerceIn(0f, 1.15f) * maxIndicatorOffsetPx - with(density) { 20.dp.toPx() }).roundToInt()
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                PullToRefreshWebViewHost(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { host ->
                host.pullEnabled = pullToRefreshEnabled
                host.isRefreshing = triggeredRefresh && isLoading
                host.onPullProgressChanged = { pullFraction = it }
                host.onRefreshTriggered = {
                    triggeredRefresh = true
                    onRefresh()
                }
                if (host.childCount != 1 || host.getChildAt(0) !== webView) {
                    host.removeAllViews()
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    host.addView(
                        webView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("webview_host")
        )

        // Smooth Material 3 Pull-to-Refresh floating indicator pill
        if (showPullIndicator) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, indicatorOffsetY) }
                    .size(40.dp)
                    .alpha(if (triggeredRefresh && isLoading) 1f else pullFraction.coerceIn(0.25f, 1f))
                    .testTag("webview_pull_refresh_indicator")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (triggeredRefresh && isLoading) {
                        CircularProgressIndicator(
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Pull to refresh",
                            tint = if (pullFraction >= 1f) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(pullFraction * 270f)
                        )
                    }
                }
            }
        }
    }
}
