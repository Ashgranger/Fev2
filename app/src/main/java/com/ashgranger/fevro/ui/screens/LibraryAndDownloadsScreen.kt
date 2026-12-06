package com.ashgranger.fevro.ui.screens

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashgranger.fevro.data.BookmarkEntity
import com.ashgranger.fevro.data.HistoryEntity
import com.ashgranger.fevro.localization.LocalAppStrings
import com.ashgranger.fevro.ui.components.FavoriteSiteIcon
import com.ashgranger.fevro.viewmodel.LibraryTab
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class HistoryRangeFilter(val label: String) {
    ALL("All"),
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    THIS_WEEK("Week"),
    OLDER("Older")
}

private enum class ClearTimeRange(val label: String, val durationMillis: Long?) {
    LAST_HOUR("1 Hour", 60L * 60L * 1000L),
    LAST_24H("24 Hours", 24L * 60L * 60L * 1000L),
    LAST_7D("7 Days", 7L * 24L * 60L * 60L * 1000L),
    ALL_TIME("All Time", null)
}

private enum class HistoryBucket(val title: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    THIS_WEEK("This Week"),
    OLDER("Older")
}

@Composable
fun LibraryAndDownloadsScreen(
    activeTab: LibraryTab,
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    onTabChange: (LibraryTab) -> Unit,
    onOpenUrl: (String) -> Unit,
    onAddBookmark: (title: String, url: String, folder: String, isSpeedDial: Boolean) -> Unit,
    onToggleSpeedDial: (BookmarkEntity) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDeleteHistoryItem: (Long) -> Unit,
    onClearBrowsingData: (clearHistory: Boolean, clearCache: Boolean, clearCookies: Boolean, sinceMillis: Long) -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var showAddBookmarkDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var historyRangeFilter by remember { mutableStateOf(HistoryRangeFilter.ALL) }
    var selectedBookmarkFolder by remember { mutableStateOf("All") }

    val hasItemsInActiveTab = when (activeTab) {
        LibraryTab.BOOKMARKS -> bookmarks.isNotEmpty()
        LibraryTab.HISTORY -> history.isNotEmpty()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(bottom = 6.dp)
            ) {
                // Unified minimalist top bar with inline segmented switcher (no duplicate title/subtitle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("library_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Close library"
                        )
                    }

                    LibrarySegmentedTabBar(
                        activeTab = activeTab,
                        onTabChange = {
                            searchQuery = ""
                            onTabChange(it)
                        },
                        modifier = Modifier.weight(1f)
                    )

                    when (activeTab) {
                        LibraryTab.BOOKMARKS -> {
                            IconButton(
                                onClick = { showAddBookmarkDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("library_add_bookmark")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add bookmark")
                            }
                        }
                        LibraryTab.HISTORY -> {
                            IconButton(
                                onClick = { showClearDataDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("library_clear_history")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Clear browsing data"
                                )
                            }
                        }
                    }
                }

                if (hasItemsInActiveTab || searchQuery.isNotEmpty()) {
                    ModernSearchPill(
                        query = searchQuery,
                        placeholder = when (activeTab) {
                            LibraryTab.BOOKMARKS -> strings.bookmarks
                            LibraryTab.HISTORY -> strings.history
                        },
                        onQueryChange = { searchQuery = it },
                        testTagName = "library_search_input",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                when (activeTab) {
                    LibraryTab.BOOKMARKS -> {
                        BookmarksTabContent(
                            bookmarks = bookmarks,
                            searchQuery = searchQuery,
                            selectedFolder = selectedBookmarkFolder,
                            onSelectFolder = { selectedBookmarkFolder = it },
                            onOpenUrl = onOpenUrl,
                            onToggleSpeedDial = onToggleSpeedDial,
                            onDeleteBookmark = onDeleteBookmark,
                            onAddBookmarkClick = { showAddBookmarkDialog = true }
                        )
                    }

                    LibraryTab.HISTORY -> {
                        HistoryTabContent(
                            history = history,
                            searchQuery = searchQuery,
                            selectedRange = historyRangeFilter,
                            onSelectRange = { historyRangeFilter = it },
                            onOpenUrl = onOpenUrl,
                            onDeleteHistoryItem = onDeleteHistoryItem
                        )
                    }
                }
            }
        }
    }

    if (showAddBookmarkDialog) {
        var title by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var folder by remember { mutableStateOf("General") }
        var pinDial by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddBookmarkDialog = false },
            title = { Text("Add Bookmark", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("URL") },
                        placeholder = { Text("https://example.com") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = folder,
                        onValueChange = { folder = it },
                        label = { Text("Folder") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { pinDial = !pinDial }
                            .padding(vertical = 2.dp)
                    ) {
                        Checkbox(checked = pinDial, onCheckedChange = { pinDial = it })
                        Text("Pin to Start Page", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddBookmark(title.ifBlank { url }, url, folder.ifBlank { "General" }, pinDial)
                        showAddBookmarkDialog = false
                    },
                    enabled = url.isNotBlank()
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showAddBookmarkDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showClearDataDialog) {
        var clearHist by remember { mutableStateOf(true) }
        var clearCache by remember { mutableStateOf(true) }
        var clearCookies by remember { mutableStateOf(false) }
        var selectedTimeRange by remember { mutableStateOf(ClearTimeRange.ALL_TIME) }

        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text("Clear Browsing Data", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ClearTimeRange.entries.forEach { range ->
                            val isSelected = selectedTimeRange == range
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { selectedTimeRange = range }
                            ) {
                                Text(
                                    text = range.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    ClearOptionRow(
                        checked = clearHist,
                        title = "Browsing History",
                        onToggle = { clearHist = !clearHist }
                    )
                    ClearOptionRow(
                        checked = clearCache,
                        title = "Cached Files",
                        onToggle = { clearCache = !clearCache }
                    )
                    ClearOptionRow(
                        checked = clearCookies,
                        title = "Cookies & Site Data",
                        onToggle = { clearCookies = !clearCookies }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val since = selectedTimeRange.durationMillis?.let {
                            (System.currentTimeMillis() - it).coerceAtLeast(0L)
                        } ?: 0L
                        onClearBrowsingData(clearHist, clearCache, clearCookies, since)
                        showClearDataDialog = false
                    },
                    enabled = clearHist || clearCache || clearCookies
                ) { Text(strings.clearData) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun ClearOptionRow(
    checked: Boolean,
    title: String,
    onToggle: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 2.dp)
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
        )
    }
}

@Composable
private fun LibrarySegmentedTabBar(
    activeTab: LibraryTab,
    onTabChange: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier.height(42.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            LibraryTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val bgColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "tab_bg_${tab.name}"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "tab_fg_${tab.name}"
                )
                val strings = LocalAppStrings.current
                val (label, icon) = when (tab) {
                    LibraryTab.BOOKMARKS -> strings.bookmarks to Icons.Rounded.Bookmarks
                    LibraryTab.HISTORY -> strings.history to Icons.Rounded.History
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = bgColor,
                    shadowElevation = if (selected) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(50))
                        .clickable { onTabChange(tab) }
                        .testTag("library_tab_${tab.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else contentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTabContent(
    history: List<HistoryEntity>,
    searchQuery: String,
    selectedRange: HistoryRangeFilter,
    onSelectRange: (HistoryRangeFilter) -> Unit,
    onOpenUrl: (String) -> Unit,
    onDeleteHistoryItem: (Long) -> Unit
) {
    val boundaries = remember(history.size) { computeHistoryDayBoundaries() }

    val filteredHistory = remember(history, searchQuery, selectedRange, boundaries) {
        val bySearch = if (searchQuery.isBlank()) history else history.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.url.contains(searchQuery, ignoreCase = true)
        }
        when (selectedRange) {
            HistoryRangeFilter.ALL -> bySearch
            HistoryRangeFilter.TODAY -> bySearch.filter { it.visitedAt >= boundaries.todayStart }
            HistoryRangeFilter.YESTERDAY -> bySearch.filter {
                it.visitedAt in boundaries.yesterdayStart until boundaries.todayStart
            }
            HistoryRangeFilter.THIS_WEEK -> bySearch.filter {
                it.visitedAt in boundaries.weekStart until boundaries.yesterdayStart
            }
            HistoryRangeFilter.OLDER -> bySearch.filter { it.visitedAt < boundaries.weekStart }
        }
    }

    val groupedHistory = remember(filteredHistory, boundaries) {
        val buckets = linkedMapOf<HistoryBucket, MutableList<HistoryEntity>>()
        filteredHistory.forEach { item ->
            val bucket = when {
                item.visitedAt >= boundaries.todayStart -> HistoryBucket.TODAY
                item.visitedAt >= boundaries.yesterdayStart -> HistoryBucket.YESTERDAY
                item.visitedAt >= boundaries.weekStart -> HistoryBucket.THIS_WEEK
                else -> HistoryBucket.OLDER
            }
            buckets.getOrPut(bucket) { mutableListOf() }.add(item)
        }
        buckets.toList()
    }

    val timeOnlyFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val dateTimeFmt = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (history.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryRangeFilter.entries.forEach { range ->
                    val isSelected = selectedRange == range
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelectRange(range) }
                            .testTag("history_filter_${range.name.lowercase()}")
                    ) {
                        Text(
                            text = range.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        if (filteredHistory.isEmpty()) {
            EmptyLibraryState(
                icon = Icons.Rounded.History,
                title = if (history.isEmpty()) "No History" else "No Results",
                subtitle = "",
                accentColor = MaterialTheme.colorScheme.primary
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                groupedHistory.forEach { (bucket, entries) ->
                    item(key = "history_group_${bucket.name}") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = bucket.title,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 6.dp, top = 2.dp)
                            )

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    entries.forEachIndexed { idx, item ->
                                        val timeText = if (bucket == HistoryBucket.TODAY || bucket == HistoryBucket.YESTERDAY) {
                                            timeOnlyFmt.format(Date(item.visitedAt))
                                        } else {
                                            dateTimeFmt.format(Date(item.visitedAt))
                                        }
                                        HistoryEntryRow(
                                            item = item,
                                            formattedTime = timeText,
                                            onClick = { onOpenUrl(item.url) },
                                            onDelete = { onDeleteHistoryItem(item.id) }
                                        )
                                        if (idx < entries.lastIndex) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                                modifier = Modifier.padding(start = 62.dp, end = 14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryEntryRow(
    item: HistoryEntity,
    formattedTime: String,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val host = remember(item.url) { extractCleanHost(item.url).ifBlank { item.url } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
            .testTag("history_entry_card_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FavoriteSiteIcon(
            title = item.title,
            url = item.url,
            size = 36.dp
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.title.ifBlank { host },
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$host • $formattedTime",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("history_delete_${item.id}")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Delete history entry",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BookmarksTabContent(
    bookmarks: List<BookmarkEntity>,
    searchQuery: String,
    selectedFolder: String,
    onSelectFolder: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onToggleSpeedDial: (BookmarkEntity) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onAddBookmarkClick: () -> Unit
) {
    val folders = remember(bookmarks) {
        val distinct = bookmarks.map { it.folder.ifBlank { "General" } }.distinct().sorted()
        if (distinct.size > 1) listOf("All") + distinct else emptyList()
    }
    val effectiveFolder = if (selectedFolder in folders || selectedFolder == "All") selectedFolder else "All"

    val filtered = remember(bookmarks, searchQuery, effectiveFolder) {
        bookmarks.filter { bm ->
            val matchesFolder = effectiveFolder == "All" || bm.folder.ifBlank { "General" } == effectiveFolder
            val matchesSearch = searchQuery.isBlank() ||
                bm.title.contains(searchQuery, ignoreCase = true) ||
                bm.url.contains(searchQuery, ignoreCase = true) ||
                bm.folder.contains(searchQuery, ignoreCase = true)
            matchesFolder && matchesSearch
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (folders.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                folders.forEach { folder ->
                    val isSelected = effectiveFolder == folder
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelectFolder(folder) }
                    ) {
                        Text(
                            text = folder,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            EmptyLibraryState(
                icon = Icons.Rounded.Bookmarks,
                title = if (bookmarks.isEmpty()) "No Bookmarks" else "No Results",
                subtitle = "",
                accentColor = MaterialTheme.colorScheme.primary,
                ctaLabel = if (bookmarks.isEmpty()) "Add Bookmark" else null,
                onCtaClick = if (bookmarks.isEmpty()) onAddBookmarkClick else null
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { "bm_${it.id}" }) { bm ->
                    val host = remember(bm.url) { extractCleanHost(bm.url).ifBlank { bm.url } }
                    val customFolder = bm.folder.trim().takeIf { it.isNotEmpty() && !it.equals("General", ignoreCase = true) }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenUrl(bm.url) }
                            .testTag("bookmark_card_${bm.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FavoriteSiteIcon(
                                title = bm.title,
                                url = bm.url,
                                size = 38.dp
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = bm.title.ifBlank { host },
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (customFolder != null) "$host • $customFolder" else host,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = { onToggleSpeedDial(bm) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (bm.isSpeedDial) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = if (bm.isSpeedDial) "Unpin from Start Page" else "Pin to Start Page",
                                    tint = if (bm.isSpeedDial) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteBookmark(bm.id) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete bookmark",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EmptyLibraryState(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    accentColor: Color = MaterialTheme.colorScheme.primary,
    ctaLabel: String? = null,
    onCtaClick: (() -> Unit)? = null
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 300.dp)
                .padding(32.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.10f),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            if (ctaLabel != null && onCtaClick != null) {
                Spacer(Modifier.height(2.dp))
                FilledTonalButton(
                    onClick = onCtaClick,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(ctaLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private data class HistoryDayBoundaries(
    val todayStart: Long,
    val yesterdayStart: Long,
    val weekStart: Long
)

private fun computeHistoryDayBoundaries(): HistoryDayBoundaries {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val todayStart = cal.timeInMillis
    cal.add(Calendar.DAY_OF_YEAR, -1)
    val yesterdayStart = cal.timeInMillis
    cal.add(Calendar.DAY_OF_YEAR, -6)
    val weekStart = cal.timeInMillis
    return HistoryDayBoundaries(
        todayStart = todayStart,
        yesterdayStart = yesterdayStart,
        weekStart = weekStart
    )
}

internal fun extractCleanHost(url: String): String {
    return runCatching {
        Uri.parse(url).host?.removePrefix("www.")
    }.getOrNull().orEmpty()
}
