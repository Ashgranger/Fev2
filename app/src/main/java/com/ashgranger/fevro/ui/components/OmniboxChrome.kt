package com.ashgranger.fevro.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashgranger.fevro.R
import com.ashgranger.fevro.data.OmniboxPosition
import com.ashgranger.fevro.data.SearchQueryHistoryEntity
import com.ashgranger.fevro.data.ToolbarShortcutAction
import com.ashgranger.fevro.localization.LocalAppStrings
import com.ashgranger.fevro.ui.theme.MonoCodeStyle
import com.ashgranger.fevro.ui.theme.ShieldEmerald
import com.ashgranger.fevro.ui.theme.WarningAmber
import com.ashgranger.fevro.viewmodel.FindInPageState
import com.ashgranger.fevro.viewmodel.OmniboxSuggestion
import com.ashgranger.fevro.viewmodel.SearchEngine
import com.ashgranger.fevro.viewmodel.SuggestionKind
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashgranger.fevro.viewmodel.TabGroup
import com.ashgranger.fevro.viewmodel.TabSession
import kotlinx.coroutines.flow.StateFlow

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrowserOmniboxBar(
    tab: TabSession,
    activeTabGroup: TabGroup? = null,
    tabCount: Int,
    position: OmniboxPosition,
    isSiteProtected: Boolean,
    visible: Boolean,
    findInPage: FindInPageState,
    onOmniboxClick: () -> Unit,
    onShieldClick: () -> Unit,
    onSiteInfoClick: () -> Unit = {},
    onReaderClick: () -> Unit,
    onBackClick: () -> Unit,
    onBackLongClick: () -> Unit,
    onForwardClick: () -> Unit,
    onReloadOrStopClick: () -> Unit,
    onHomeClick: () -> Unit,
    onTabSwitcherClick: () -> Unit,
    onTabSwitcherLongClick: () -> Unit,
    onMenuClick: () -> Unit,
    onFindQueryChange: (String) -> Unit,
    onFindNext: (Boolean) -> Unit,
    onCloseFind: () -> Unit,
    onSwipeSwitchTab: (Int) -> Unit = {},
    swipeTabsEnabled: Boolean = true,
    swipeUpUrlBarForTabs: Boolean = true,
    quickAction1: ToolbarShortcutAction = ToolbarShortcutAction.NEW_TAB,
    quickAction2: ToolbarShortcutAction = ToolbarShortcutAction.NONE,
    onQuickActionClick: (ToolbarShortcutAction) -> Unit = {},
    progressFlow: StateFlow<Int>? = null
) {
    val isBottom = position == OmniboxPosition.BOTTOM
    val swipeThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }
    val activeQuickActions = remember(quickAction1, quickAction2) {
        buildList {
            if (quickAction1 != ToolbarShortcutAction.NONE) add(quickAction1)
            if (quickAction2 != ToolbarShortcutAction.NONE && quickAction2 != quickAction1) add(quickAction2)
        }
    }

    AnimatedVisibility(
        visible = visible || findInPage.isActive,
        enter = expandVertically(tween(150)) + fadeIn(tween(130)),
        exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isBottom) Modifier.navigationBarsPadding().imePadding()
                    else Modifier.statusBarsPadding()
                )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val showLoadProgress = !tab.isStartPage && tab.isLoading

                if (isBottom) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    )
                }

                if (findInPage.isActive) {
                    FindInPageStrip(
                        state = findInPage,
                        onQueryChange = onFindQueryChange,
                        onFindNext = onFindNext,
                        onClose = onCloseFind
                    )
                } else if (!tab.isStartPage) {
                    // Ultra-minimal Single-Row Browsing Bar (~48dp height) for maximum webpage space
                    val totalPageBlocked = tab.blockedCount + tab.strippedParamsCount

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .pointerInput(tab.id, tabCount, swipeTabsEnabled, swipeUpUrlBarForTabs) {
                                if (!swipeUpUrlBarForTabs && (!swipeTabsEnabled || tabCount <= 1)) return@pointerInput
                                var totalX = 0f
                                var totalY = 0f
                                var triggered = false
                                detectDragGestures(
                                    onDragStart = {
                                        totalX = 0f
                                        totalY = 0f
                                        triggered = false
                                    },
                                    onDrag = { _, dragAmount ->
                                        totalX += dragAmount.x
                                        totalY += dragAmount.y
                                        if (!triggered) {
                                            val absX = kotlin.math.abs(totalX)
                                            val absY = kotlin.math.abs(totalY)
                                            if (swipeUpUrlBarForTabs && totalY <= -swipeThresholdPx && absY > absX * 1.15f) {
                                                triggered = true
                                                onTabSwitcherClick()
                                            } else if (swipeTabsEnabled && tabCount > 1 && absX >= swipeThresholdPx && absX > absY * 1.2f) {
                                                triggered = true
                                                // Swipe left -> next tab (+1), swipe right -> previous tab (-1)
                                                onSwipeSwitchTab(if (totalX < 0f) 1 else -1)
                                            }
                                        }
                                    }
                                )
                            }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Back (Long-press shows tab history)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = onBackClick,
                                    onLongClick = onBackLongClick
                                )
                                .testTag("nav_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Go back",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Compact Floating URL Capsule with inline Shield, Domain, Reader (when eligible), and Reload
                        Surface(
                            shape = RoundedCornerShape(21.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (tab.isIncognito) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(21.dp))
                                .clickable(onClick = onOmniboxClick)
                                .testTag("omnibox_pill")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                OmniboxLoadProgressFill(
                                    showLoadProgress = showLoadProgress,
                                    fallbackProgress = tab.progress,
                                    progressFlow = progressFlow
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 4.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    // Inline SwiftShield button
                                    Surface(
                                        onClick = onShieldClick,
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSiteProtected) {
                                            ShieldEmerald.copy(alpha = 0.14f)
                                        } else {
                                            WarningAmber.copy(alpha = 0.14f)
                                        },
                                        modifier = Modifier
                                            .height(30.dp)
                                            .testTag("shield_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isSiteProtected) Icons.Filled.Shield else Icons.Outlined.Shield,
                                                contentDescription = "Fevro Shield status",
                                                tint = if (isSiteProtected) ShieldEmerald else WarningAmber,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            if (totalPageBlocked > 0) {
                                                Text(
                                                    text = totalPageBlocked.toString(),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (isSiteProtected) ShieldEmerald else WarningAmber
                                                )
                                            }
                                        }
                                    }

                                    // Tappable Lock / Site Permissions Button
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable(onClick = onSiteInfoClick)
                                            .testTag("omnibox_site_info_button")
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                tab.isIncognito -> Icons.Filled.VisibilityOff
                                                tab.isSecure -> Icons.Filled.Lock
                                                else -> Icons.Filled.Public
                                            },
                                            contentDescription = "Site permissions and connection security",
                                            tint = when {
                                                tab.isIncognito -> MaterialTheme.colorScheme.primary
                                                tab.isSecure -> ShieldEmerald
                                                else -> WarningAmber
                                            },
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }

                                    Text(
                                        text = tab.displayHost,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )

                                    if (tab.isDesktopMode) {
                                        Icon(
                                            imageVector = Icons.Filled.DesktopWindows,
                                            contentDescription = "Desktop mode active",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }

                                    // Show 1-tap Reader icon only when article content is detected
                                    if (!tab.isLoading && tab.isReaderEligible) {
                                        IconButton(
                                            onClick = onReaderClick,
                                            modifier = Modifier
                                                .size(30.dp)
                                                .testTag("omnibox_reader_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Article,
                                                contentDescription = "Open Reading Mode",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = onReloadOrStopClick,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .testTag("reload_stop_button")
                                    ) {
                                        Icon(
                                            imageVector = if (tab.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                                            contentDescription = if (tab.isLoading) "Stop loading" else "Reload page",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Customizable 1-2 Quick Action Shortcuts next to the URL bar
                        activeQuickActions.forEach { action ->
                            val icon = when (action) {
                                ToolbarShortcutAction.NEW_TAB -> Icons.Rounded.Add
                                ToolbarShortcutAction.READER_MODE -> Icons.Filled.Article
                                ToolbarShortcutAction.SHARE -> Icons.Rounded.Share
                                ToolbarShortcutAction.TRANSLATE -> Icons.Rounded.Translate
                                ToolbarShortcutAction.BURN_SESSION -> Icons.Rounded.LocalFireDepartment
                                ToolbarShortcutAction.HOME -> Icons.Rounded.Home
                                ToolbarShortcutAction.BOOKMARK -> Icons.Filled.Bookmark
                                ToolbarShortcutAction.DOWNLOADS -> Icons.Rounded.Download
                                ToolbarShortcutAction.FIND_IN_PAGE -> Icons.Rounded.Search
                                ToolbarShortcutAction.INCOGNITO -> Icons.Rounded.VisibilityOff
                                ToolbarShortcutAction.NONE -> Icons.Rounded.Add
                            }
                            val tint = when (action) {
                                ToolbarShortcutAction.BURN_SESSION -> MaterialTheme.colorScheme.error
                                ToolbarShortcutAction.READER_MODE -> if (tab.isReaderEligible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            IconButton(
                                onClick = { onQuickActionClick(action) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("toolbar_quick_action_${action.name.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = action.label,
                                    tint = tint,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        // Compact Tab Switcher Counter (long-press opens new tab)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = onTabSwitcherClick,
                                    onLongClick = onTabSwitcherLongClick
                                )
                                .testTag("tab_switcher_button")
                        ) {
                            val groupAccent = activeTabGroup?.color?.color
                            val counterColor = when {
                                groupAccent != null -> groupAccent
                                tab.isIncognito -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(
                                            groupAccent?.copy(alpha = 0.14f)
                                                ?: androidx.compose.ui.graphics.Color.Transparent
                                        )
                                        .border(
                                            width = 1.8.dp,
                                            color = counterColor,
                                            shape = RoundedCornerShape(7.dp)
                                        )
                                ) {
                                    Text(
                                        text = if (tabCount > 99) "∞" else tabCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = counterColor
                                    )
                                }
                                if (groupAccent != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(groupAccent)
                                            .border(
                                                width = 1.2.dp,
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = CircleShape
                                            )
                                            .testTag("tab_switcher_group_dot")
                                    )
                                }
                            }
                        }

                        // Browser Tools Menu
                        IconButton(
                            onClick = onMenuClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("tools_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Browser tools and settings",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else {
                    // Slim single navigation row on Start Page (48dp height, zero wasted margin)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .pointerInput(tab.id, swipeUpUrlBarForTabs) {
                                if (!swipeUpUrlBarForTabs) return@pointerInput
                                var totalX = 0f
                                var totalY = 0f
                                var triggered = false
                                detectDragGestures(
                                    onDragStart = {
                                        totalX = 0f
                                        totalY = 0f
                                        triggered = false
                                    },
                                    onDrag = { _, dragAmount ->
                                        totalX += dragAmount.x
                                        totalY += dragAmount.y
                                        if (!triggered && totalY <= -swipeThresholdPx && kotlin.math.abs(totalY) > kotlin.math.abs(totalX) * 1.15f) {
                                            triggered = true
                                            onTabSwitcherClick()
                                        }
                                    }
                                )
                            }
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    enabled = false,
                                    onClick = onBackClick,
                                    onLongClick = onBackLongClick
                                )
                                .testTag("nav_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Go back",
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = onForwardClick,
                            enabled = tab.canGoForward,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("nav_forward_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Go forward",
                                tint = if (tab.canGoForward) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = onHomeClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("nav_home_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Home,
                                    contentDescription = "Start Page",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = onTabSwitcherClick,
                                    onLongClick = onTabSwitcherLongClick
                                )
                                .testTag("tab_switcher_button")
                        ) {
                            val groupAccent = activeTabGroup?.color?.color
                            val counterColor = when {
                                groupAccent != null -> groupAccent
                                tab.isIncognito -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(
                                            groupAccent?.copy(alpha = 0.14f)
                                                ?: androidx.compose.ui.graphics.Color.Transparent
                                        )
                                        .border(
                                            width = 1.8.dp,
                                            color = counterColor,
                                            shape = RoundedCornerShape(7.dp)
                                        )
                                ) {
                                    Text(
                                        text = if (tabCount > 99) "∞" else tabCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = counterColor
                                    )
                                }
                                if (groupAccent != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(groupAccent)
                                            .border(
                                                width = 1.2.dp,
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = CircleShape
                                            )
                                            .testTag("tab_switcher_group_dot")
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onMenuClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("tools_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Browser tools and settings",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (!isBottom) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

@Composable
fun FindInPageStrip(
    state: FindInPageState,
    onQueryChange: (String) -> Unit,
    onFindNext: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        BasicTextField(
            value = state.query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onFindNext(true) }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .testTag("find_in_page_input"),
            decorationBox = { inner ->
                if (state.query.isEmpty()) {
                    Text(
                        text = "Find in page...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                inner()
            }
        )
        Text(
            text = if (state.query.isBlank()) "" else "${state.activeMatchIndex}/${state.totalMatches}",
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        IconButton(
            onClick = { onFindNext(false) },
            enabled = state.totalMatches > 0,
            modifier = Modifier.size(40.dp).testTag("find_prev_button")
        ) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Previous match")
        }
        IconButton(
            onClick = { onFindNext(true) },
            enabled = state.totalMatches > 0,
            modifier = Modifier.size(40.dp).testTag("find_next_button")
        ) {
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Next match")
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier.size(40.dp).testTag("find_close_button")
        ) {
            Icon(Icons.Filled.Close, contentDescription = "Close find in page")
        }
    }
}

@Composable
fun OmniboxSearchOverlay(
    query: String,
    suggestions: List<OmniboxSuggestion>,
    isLoadingRemoteSuggestions: Boolean,
    liveSuggestionsEnabled: Boolean,
    instantAnswer: String?,
    matchingOpenTabs: List<TabSession>,
    searchEngines: List<SearchEngine>,
    activeSearchEngine: SearchEngine,
    isBottomBar: Boolean,
    isIncognito: Boolean,
    mostSearchedQueries: List<SearchQueryHistoryEntity> = emptyList(),
    onQueryChange: (String, String) -> Unit,
    onSubmit: (String, String?) -> Unit,
    onSuggestionClick: (String) -> Unit,
    onSwitchToOpenTab: (String) -> Unit,
    onCopyInstantAnswer: (String) -> Unit,
    onDeleteMostSearched: (String) -> Unit = {},
    onClearMostSearched: () -> Unit = {},
    consumedClipboardUrls: Set<String> = emptySet(),
    onConsumeClipboardUrl: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    // Check clipboard MIME metadata without reading clip content so Android 12+ never shows
    // an unprompted "pasted from your clipboard" privacy toast before the user taps Paste.
    val hasClipboardText = remember(context) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val desc = cm?.primaryClipDescription
            cm?.hasPrimaryClip() == true && (
                desc?.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) == true ||
                    desc?.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML) == true
                )
        }.getOrDefault(false)
    }
    var dismissedClipboardLocally by remember { mutableStateOf(false) }
    val _unusedConsumedClipboard = consumedClipboardUrls
    var selectedEngineId by remember(activeSearchEngine.id) { mutableStateOf(activeSearchEngine.id) }
    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = query, selection = TextRange(0, query.length)))
    }

    LaunchedEffect(query) {
        if (query != textFieldValue.text) {
            textFieldValue = TextFieldValue(query, TextRange(query.length))
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val inputCard: @Composable () -> Unit = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                width = 1.4.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 6.dp)
                            ) {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("omnibox_dismiss_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Cancel search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (isIncognito) {
                                    Icon(
                                        imageVector = Icons.Filled.VisibilityOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                BasicTextField(
                                    value = textFieldValue,
                                    onValueChange = {
                                        textFieldValue = it
                                        onQueryChange(it.text, selectedEngineId)
                                    },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(onGo = {
                                        onSubmit(textFieldValue.text, selectedEngineId)
                                    }),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 4.dp)
                                        .focusRequester(focusRequester)
                                        .testTag("omnibox_input"),
                                    decorationBox = { inner ->
                                        if (textFieldValue.text.isEmpty()) {
                                            Text(
                                                text = if (isIncognito) strings.privateSearchOrUrl else strings.searchOrEnterUrl,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        inner()
                                    }
                                )
                                if (textFieldValue.text.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            textFieldValue = TextFieldValue("")
                                            onQueryChange("", selectedEngineId)
                                        },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("omnibox_clear_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear URL",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Surface(
                                        onClick = { onSubmit(textFieldValue.text, selectedEngineId) },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("omnibox_go_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                contentDescription = "Go or search",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // Instant Search Engine Switcher Pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            searchEngines.forEach { engine ->
                                FilterChip(
                                    selected = selectedEngineId == engine.id,
                                    onClick = {
                                        selectedEngineId = engine.id
                                        onQueryChange(textFieldValue.text, engine.id)
                                    },
                                    label = { Text(engine.name, style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                        }

                        // Quick URL Suffix Helper Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("https://", ".com", ".org", ".dev", ".io", "/").forEach { token ->
                                AssistChip(
                                    onClick = {
                                        val next = textFieldValue.text + token
                                        textFieldValue = TextFieldValue(next, TextRange(next.length))
                                        onQueryChange(next, selectedEngineId)
                                    },
                                    label = { Text(token, style = MonoCodeStyle) }
                                )
                            }
                        }

                        if (isLoadingRemoteSuggestions) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .testTag("omnibox_suggestions_loading"),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        } else if (isIncognito && liveSuggestionsEnabled && textFieldValue.text.trim().length >= 2) {
                            Row(
                                modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VisibilityOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Live search suggestions paused in Incognito",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (!isBottomBar) {
                inputCard()
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                reverseLayout = isBottomBar,
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                // Chrome / Arc-inspired Instant Math Calculator Card
                if (instantAnswer != null) {
                    item(key = "instant_calculator_answer") {
                        Surface(
                            onClick = {
                                clipboard.setText(AnnotatedString(instantAnswer))
                                onCopyInstantAnswer(instantAnswer)
                            },
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("omnibox_instant_answer_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Calculate,
                                    contentDescription = null,
                                    tint = ShieldEmerald,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Instant Calculation",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = "= $instantAnswer",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy result",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Chrome / Firefox-inspired "Switch to Open Tab" Cards
                if (matchingOpenTabs.isNotEmpty()) {
                    items(matchingOpenTabs, key = { "open_tab_${it.id}" }) { openTab ->
                        Surface(
                            onClick = { onSwitchToOpenTab(openTab.id) },
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .testTag("omnibox_switch_tab_${openTab.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tab,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = openTab.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = openTab.displayHost,
                                        style = MonoCodeStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = "Switch Tab",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // User-initiated Paste & Go Chip (reads clipboard strictly on explicit tap)
                if (hasClipboardText && !dismissedClipboardLocally && textFieldValue.text.isBlank()) {
                    item(key = "clipboard_paste") {
                        Surface(
                            onClick = {
                                val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                dismissedClipboardLocally = true
                                if (pasted.isNotEmpty()) {
                                    onConsumeClipboardUrl(pasted)
                                    onSubmit(pasted, selectedEngineId)
                                }
                            },
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("clipboard_go_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Filled.ContentPaste,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Paste & Go",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Tap to open or search your copied text",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { dismissedClipboardLocally = true },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Dismiss paste option",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Most Searched Section when search box is empty (non-Incognito)
                if (!isIncognito && textFieldValue.text.isBlank() && mostSearchedQueries.isNotEmpty()) {
                    item(key = "most_searched_section") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("omnibox_most_searched_section"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.TrendingUp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Most Searched",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onClearMostSearched() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("omnibox_clear_most_searched")
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                mostSearchedQueries.take(8).forEach { entry ->
                                    Surface(
                                        onClick = { onSubmit(entry.query, selectedEngineId) },
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.testTag("omnibox_most_searched_chip")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.TrendingUp,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = entry.query,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            IconButton(
                                                onClick = { onDeleteMostSearched(entry.normalizedQuery) },
                                                modifier = Modifier.size(22.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Remove saved search",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                // Direct Search Action Row
                if (textFieldValue.text.isNotBlank()) {
                    item(key = "direct_go") {
                        val engineName = searchEngines.firstOrNull { it.id == selectedEngineId }?.name ?: "Web"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSubmit(textFieldValue.text, selectedEngineId) }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("omnibox_submit_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Go or search with $engineName: \"${textFieldValue.text}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                items(suggestions, key = { "${it.kind}_${it.url.ifBlank { it.title }}" }) { item ->
                    val isQuerySuggestion = item.kind == SuggestionKind.WEB_SEARCH || item.kind == SuggestionKind.MOST_SEARCHED
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (isQuerySuggestion) {
                                    onSubmit(item.title, selectedEngineId)
                                } else {
                                    onSuggestionClick(item.url)
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag(
                                when (item.kind) {
                                    SuggestionKind.MOST_SEARCHED -> "omnibox_most_searched_suggestion"
                                    SuggestionKind.WEB_SEARCH -> "omnibox_web_suggestion"
                                    else -> "omnibox_local_suggestion"
                                }
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = when (item.kind) {
                                SuggestionKind.MOST_SEARCHED -> Icons.Rounded.TrendingUp
                                SuggestionKind.BOOKMARK -> Icons.Filled.Bookmark
                                SuggestionKind.HISTORY -> Icons.Filled.History
                                SuggestionKind.WEB_SEARCH -> Icons.Filled.Search
                            },
                            contentDescription = null,
                            tint = when (item.kind) {
                                SuggestionKind.MOST_SEARCHED -> MaterialTheme.colorScheme.primary
                                SuggestionKind.BOOKMARK -> MaterialTheme.colorScheme.primary
                                SuggestionKind.WEB_SEARCH -> MaterialTheme.colorScheme.secondary
                                SuggestionKind.HISTORY -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isQuerySuggestion) FontWeight.Medium else FontWeight.Normal
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            when (item.kind) {
                                SuggestionKind.MOST_SEARCHED -> {
                                    Text(
                                        text = "Most searched",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                SuggestionKind.WEB_SEARCH -> {
                                    Text(
                                        text = if (item.engineName.isNotBlank()) "Search with ${item.engineName}" else "Web search suggestion",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                else -> {
                                    Text(
                                        text = item.url,
                                        style = MonoCodeStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = {
                                val insertText = if (isQuerySuggestion) "${item.title} " else item.url
                                textFieldValue = TextFieldValue(insertText, TextRange(insertText.length))
                                onQueryChange(insertText, selectedEngineId)
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NorthWest,
                                contentDescription = if (isQuerySuggestion) "Refine search query" else "Insert URL into search box",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (isBottomBar) {
                inputCard()
            }
        }
    }
}

@Composable
private fun OmniboxLoadProgressFill(
    showLoadProgress: Boolean,
    fallbackProgress: Int,
    progressFlow: StateFlow<Int>?
) {
    if (!showLoadProgress) return
    val liveProgress = if (progressFlow != null) {
        progressFlow.collectAsStateWithLifecycle().value
    } else {
        fallbackProgress
    }
    val animatedProgress by animateFloatAsState(
        targetValue = when {
            liveProgress <= 5 -> 0.08f
            else -> (liveProgress / 100f).coerceIn(0.08f, 0.99f)
        },
        animationSpec = tween(durationMillis = 150),
        label = "load_progress"
    )
    if (animatedProgress > 0.01f) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedProgress)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
        )
    }
}

