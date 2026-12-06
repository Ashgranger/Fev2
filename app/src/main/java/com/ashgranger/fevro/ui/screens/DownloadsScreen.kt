package com.ashgranger.fevro.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.ashgranger.fevro.data.DownloadEntity
import com.ashgranger.fevro.data.DownloadStatus
import com.ashgranger.fevro.localization.LocalAppStrings
import com.ashgranger.fevro.ui.theme.DangerCrimson
import com.ashgranger.fevro.ui.theme.MonoCodeStyle
import com.ashgranger.fevro.ui.theme.ShieldEmerald
import com.ashgranger.fevro.ui.theme.WarningAmber
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DownloadFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCS("Documents"),
    APPS("Apps"),
    ARCHIVES("Archives"),
    FAILED("Failed")
}

private enum class DownloadSortOption(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    LARGEST("Largest"),
    SMALLEST("Smallest"),
    NAME_ASC("Name (A–Z)")
}

internal fun isApkDownload(fileName: String, mimeType: String): Boolean {
    val name = fileName.lowercase()
    val mime = mimeType.lowercase()
    return name.endsWith(".apk") ||
        name.endsWith(".apks") ||
        name.endsWith(".xapk") ||
        name.endsWith(".aab") ||
        mime.contains("android.package-archive")
}

private fun isImageDownload(fileName: String, mimeType: String): Boolean {
    val name = fileName.lowercase()
    val mime = mimeType.lowercase()
    return mime.startsWith("image/") ||
        name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") ||
        name.endsWith(".webp") || name.endsWith(".gif") || name.endsWith(".heic") || name.endsWith(".svg")
}

private fun isVideoDownload(fileName: String, mimeType: String): Boolean {
    val name = fileName.lowercase()
    val mime = mimeType.lowercase()
    return mime.startsWith("video/") ||
        name.endsWith(".mp4") || name.endsWith(".mkv") || name.endsWith(".webm") ||
        name.endsWith(".mov") || name.endsWith(".avi")
}

private fun isAudioDownload(fileName: String, mimeType: String): Boolean {
    val name = fileName.lowercase()
    val mime = mimeType.lowercase()
    return mime.startsWith("audio/") ||
        name.endsWith(".mp3") || name.endsWith(".wav") || name.endsWith(".flac") ||
        name.endsWith(".m4a") || name.endsWith(".ogg") || name.endsWith(".aac")
}

private fun isDocumentDownload(fileName: String, mimeType: String): Boolean {
    val name = fileName.lowercase()
    val mime = mimeType.lowercase()
    return mime.contains("pdf") || mime.startsWith("text/") || mime.contains("document") ||
        mime.contains("spreadsheet") || mime.contains("presentation") ||
        name.endsWith(".pdf") || name.endsWith(".txt") || name.endsWith(".doc") || name.endsWith(".docx") ||
        name.endsWith(".xls") || name.endsWith(".xlsx") || name.endsWith(".ppt") || name.endsWith(".pptx") ||
        name.endsWith(".csv") || name.endsWith(".epub") || name.endsWith(".md")
}

private fun isArchiveDownload(fileName: String, mimeType: String): Boolean {
    val name = fileName.lowercase()
    val mime = mimeType.lowercase()
    return mime.contains("zip") || mime.contains("rar") || mime.contains("tar") || mime.contains("7z") ||
        mime.contains("gzip") || name.endsWith(".zip") || name.endsWith(".rar") ||
        name.endsWith(".7z") || name.endsWith(".tar") || name.endsWith(".gz")
}

private data class FileCategoryVisual(
    val icon: ImageVector,
    val tint: Color
)

@Composable
private fun fileVisualFor(mimeType: String, fileName: String): FileCategoryVisual {
    return when {
        isApkDownload(fileName, mimeType) -> FileCategoryVisual(Icons.Rounded.Android, ShieldEmerald)
        isImageDownload(fileName, mimeType) -> FileCategoryVisual(Icons.Rounded.Image, MaterialTheme.colorScheme.primary)
        isVideoDownload(fileName, mimeType) -> FileCategoryVisual(Icons.Rounded.VideoFile, MaterialTheme.colorScheme.secondary)
        isAudioDownload(fileName, mimeType) -> FileCategoryVisual(Icons.Rounded.AudioFile, MaterialTheme.colorScheme.tertiary)
        isDocumentDownload(fileName, mimeType) -> FileCategoryVisual(Icons.Rounded.Description, MaterialTheme.colorScheme.primary)
        isArchiveDownload(fileName, mimeType) -> FileCategoryVisual(Icons.Rounded.FolderZip, WarningAmber)
        else -> FileCategoryVisual(Icons.Rounded.InsertDriveFile, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    downloads: List<DownloadEntity>,
    speedsById: Map<Long, Long>,
    wifiOnlyEnabled: Boolean,
    onToggleWifiOnly: (Boolean) -> Unit = {},
    onStartManualDownload: (String) -> Unit,
    onPauseDownload: (Long) -> Unit,
    onPauseAllDownloads: () -> Unit,
    onResumeDownload: (Long) -> Unit,
    onResumeAllDownloads: () -> Unit,
    onCancelDownload: (Long) -> Unit,
    onDeleteDownload: (id: Long, deleteLocalFile: Boolean) -> Unit,
    onClearCompletedDownloads: () -> Unit,
    onClearFailedDownloads: () -> Unit,
    onOpenFile: (DownloadEntity) -> Unit,
    onShareFile: (DownloadEntity) -> Unit,
    onOpenSourceUrl: (String) -> Unit,
    onOpenDownloadSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(DownloadFilter.ALL) }
    var sortOption by remember { mutableStateOf(DownloadSortOption.NEWEST) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showNewDownloadDialog by remember { mutableStateOf(false) }
    var inspectedDownload by remember { mutableStateOf<DownloadEntity?>(null) }

    val liveDownloadingCount = remember(downloads) { downloads.count { it.downloadStatus == DownloadStatus.DOWNLOADING } }
    val queuedCount = remember(downloads) { downloads.count { it.downloadStatus == DownloadStatus.QUEUED } }
    val pausedCount = remember(downloads) { downloads.count { it.downloadStatus == DownloadStatus.PAUSED } }
    val completedCount = remember(downloads) { downloads.count { it.downloadStatus == DownloadStatus.COMPLETED } }
    val failedCount = remember(downloads) {
        downloads.count { it.downloadStatus == DownloadStatus.FAILED || it.downloadStatus == DownloadStatus.CANCELLED }
    }

    val totalSpeedBytesPerSec = remember(downloads, speedsById) {
        downloads
            .filter { it.downloadStatus == DownloadStatus.DOWNLOADING }
            .sumOf { speedsById[it.id] ?: 0L }
    }

    val storageBreakdown = remember(downloads) {
        val completed = downloads.filter { it.downloadStatus == DownloadStatus.COMPLETED }
        fun sizeOf(d: DownloadEntity) = d.bytesDownloaded.coerceAtLeast(d.totalBytes.coerceAtLeast(0L))
        var mediaBytes = 0L
        var docsBytes = 0L
        var appsBytes = 0L
        var otherBytes = 0L
        completed.forEach { d ->
            val sz = sizeOf(d)
            when {
                isImageDownload(d.fileName, d.mimeType) || isVideoDownload(d.fileName, d.mimeType) || isAudioDownload(d.fileName, d.mimeType) ->
                    mediaBytes += sz
                isDocumentDownload(d.fileName, d.mimeType) -> docsBytes += sz
                isApkDownload(d.fileName, d.mimeType) -> appsBytes += sz
                else -> otherBytes += sz
            }
        }
        StorageBreakdown(
            totalBytes = mediaBytes + docsBytes + appsBytes + otherBytes,
            mediaBytes = mediaBytes,
            docsBytes = docsBytes,
            appsBytes = appsBytes,
            otherBytes = otherBytes
        )
    }

    val filterCounts = remember(downloads) {
        mapOf(
            DownloadFilter.ALL to downloads.size,
            DownloadFilter.ACTIVE to downloads.count {
                it.downloadStatus == DownloadStatus.DOWNLOADING ||
                    it.downloadStatus == DownloadStatus.QUEUED ||
                    it.downloadStatus == DownloadStatus.PAUSED
            },
            DownloadFilter.IMAGES to downloads.count { isImageDownload(it.fileName, it.mimeType) },
            DownloadFilter.VIDEOS to downloads.count { isVideoDownload(it.fileName, it.mimeType) },
            DownloadFilter.AUDIO to downloads.count { isAudioDownload(it.fileName, it.mimeType) },
            DownloadFilter.DOCS to downloads.count { isDocumentDownload(it.fileName, it.mimeType) },
            DownloadFilter.APPS to downloads.count { isApkDownload(it.fileName, it.mimeType) },
            DownloadFilter.ARCHIVES to downloads.count { isArchiveDownload(it.fileName, it.mimeType) },
            DownloadFilter.FAILED to downloads.count {
                it.downloadStatus == DownloadStatus.FAILED || it.downloadStatus == DownloadStatus.CANCELLED
            }
        )
    }

    val visibleFilters = remember(filterCounts, selectedFilter) {
        DownloadFilter.entries.filter { filter ->
            filter == DownloadFilter.ALL || filter == selectedFilter || (filterCounts[filter] ?: 0) > 0
        }
    }

    val filteredAndSorted = remember(downloads, searchQuery, selectedFilter, sortOption) {
        val byQuery = if (searchQuery.isBlank()) downloads
        else downloads.filter {
            it.fileName.contains(searchQuery, ignoreCase = true) ||
                it.url.contains(searchQuery, ignoreCase = true) ||
                it.mimeType.contains(searchQuery, ignoreCase = true)
        }
        val byCategory = when (selectedFilter) {
            DownloadFilter.ALL -> byQuery
            DownloadFilter.ACTIVE -> byQuery.filter {
                it.downloadStatus == DownloadStatus.DOWNLOADING ||
                    it.downloadStatus == DownloadStatus.QUEUED ||
                    it.downloadStatus == DownloadStatus.PAUSED
            }
            DownloadFilter.IMAGES -> byQuery.filter { isImageDownload(it.fileName, it.mimeType) }
            DownloadFilter.VIDEOS -> byQuery.filter { isVideoDownload(it.fileName, it.mimeType) }
            DownloadFilter.AUDIO -> byQuery.filter { isAudioDownload(it.fileName, it.mimeType) }
            DownloadFilter.DOCS -> byQuery.filter { isDocumentDownload(it.fileName, it.mimeType) }
            DownloadFilter.APPS -> byQuery.filter { isApkDownload(it.fileName, it.mimeType) }
            DownloadFilter.ARCHIVES -> byQuery.filter { isArchiveDownload(it.fileName, it.mimeType) }
            DownloadFilter.FAILED -> byQuery.filter {
                it.downloadStatus == DownloadStatus.FAILED || it.downloadStatus == DownloadStatus.CANCELLED
            }
        }
        fun effectiveSize(d: DownloadEntity) = d.bytesDownloaded.coerceAtLeast(d.totalBytes.coerceAtLeast(0L))
        when (sortOption) {
            DownloadSortOption.NEWEST -> byCategory.sortedByDescending { it.timestamp }
            DownloadSortOption.OLDEST -> byCategory.sortedBy { it.timestamp }
            DownloadSortOption.LARGEST -> byCategory.sortedByDescending(::effectiveSize)
            DownloadSortOption.SMALLEST -> byCategory.sortedBy(::effectiveSize)
            DownloadSortOption.NAME_ASC -> byCategory.sortedBy { it.fileName.lowercase() }
        }
    }

    val activeTransfers = remember(filteredAndSorted) {
        filteredAndSorted.filter { it.downloadStatus != DownloadStatus.COMPLETED }
    }
    val completedFiles = remember(filteredAndSorted) {
        filteredAndSorted.filter { it.downloadStatus == DownloadStatus.COMPLETED }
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("downloads_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Close downloads"
                        )
                    }

                    Text(
                        text = strings.downloads,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    )

                    IconButton(
                        onClick = { showNewDownloadDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("downloads_top_add_url")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Download from URL")
                    }

                    if (downloads.isNotEmpty()) {
                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("downloads_sort_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort downloads")
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                DownloadSortOption.entries.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text(opt.label) },
                                        trailingIcon = if (sortOption == opt) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                        } else null,
                                        onClick = {
                                            sortOption = opt
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("downloads_overflow_button")
                        ) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More download options")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            if (liveDownloadingCount + queuedCount > 0) {
                                DropdownMenuItem(
                                    text = { Text("Pause All") },
                                    leadingIcon = { Icon(Icons.Rounded.PauseCircle, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onPauseAllDownloads()
                                    }
                                )
                            }
                            if (pausedCount + failedCount > 0) {
                                DropdownMenuItem(
                                    text = { Text("Resume All") },
                                    leadingIcon = { Icon(Icons.Rounded.PlayCircle, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onResumeAllDownloads()
                                    }
                                )
                            }
                            if (completedCount > 0) {
                                DropdownMenuItem(
                                    text = { Text("Clear Completed") },
                                    leadingIcon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onClearCompletedDownloads()
                                    }
                                )
                            }
                            if (failedCount > 0) {
                                DropdownMenuItem(
                                    text = { Text("Clear Failed") },
                                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onClearFailedDownloads()
                                    }
                                )
                            }
                            if (downloads.isNotEmpty()) {
                                HorizontalDivider()
                            }
                            DropdownMenuItem(
                                text = { Text("Wi-Fi Only") },
                                leadingIcon = { Icon(Icons.Rounded.Wifi, contentDescription = null) },
                                trailingIcon = if (wifiOnlyEnabled) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                } else null,
                                onClick = {
                                    showOverflowMenu = false
                                    onToggleWifiOnly(!wifiOnlyEnabled)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenDownloadSettings()
                                }
                            )
                        }
                    }
                }

                if (downloads.isNotEmpty() || searchQuery.isNotEmpty()) {
                    ModernSearchPill(
                        query = searchQuery,
                        placeholder = strings.searchDownloadsHint,
                        onQueryChange = { searchQuery = it },
                        testTagName = "downloads_search_input",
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                if (downloads.isNotEmpty()) {
                    CompactTransferSummaryBar(
                        liveDownloadingCount = liveDownloadingCount,
                        totalSpeedBytesPerSec = totalSpeedBytesPerSec,
                        breakdown = storageBreakdown,
                        wifiOnlyEnabled = wifiOnlyEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )

                    if (visibleFilters.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            visibleFilters.forEach { filter ->
                                val isSelected = selectedFilter == filter
                                val localizedLabel = when (filter) {
                                    DownloadFilter.ALL -> strings.filterAll
                                    DownloadFilter.ACTIVE -> strings.filterActive
                                    DownloadFilter.IMAGES -> strings.filterImages
                                    DownloadFilter.VIDEOS -> strings.filterVideos
                                    DownloadFilter.AUDIO -> strings.filterAudio
                                    DownloadFilter.DOCS -> strings.filterDocuments
                                    DownloadFilter.APPS -> strings.filterApps
                                    DownloadFilter.ARCHIVES -> strings.filterArchives
                                    DownloadFilter.FAILED -> strings.filterFailed
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { selectedFilter = filter }
                                        .testTag("downloads_filter_${filter.name.lowercase()}")
                                ) {
                                    Text(
                                        text = localizedLabel,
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
                }

                if (filteredAndSorted.isEmpty()) {
                    EmptyLibraryState(
                        icon = Icons.Rounded.CloudDownload,
                        title = if (downloads.isEmpty()) "No Downloads" else "No Results",
                        subtitle = "",
                        accentColor = MaterialTheme.colorScheme.primary,
                        ctaLabel = if (downloads.isEmpty()) strings.downloadUrl else null,
                        onCtaClick = if (downloads.isEmpty()) {
                            { showNewDownloadDialog = true }
                        } else null
                    )
                } else {
                    val dateFmt = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
                    val showSectionLabels = activeTransfers.isNotEmpty() && completedFiles.isNotEmpty()

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (activeTransfers.isNotEmpty()) {
                            if (showSectionLabels) {
                                item(key = "section_active") {
                                    Text(
                                        text = strings.filterActive,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp)
                                    )
                                }
                            }
                            items(activeTransfers, key = { "active_${it.id}" }) { item ->
                                ActiveDownloadCard(
                                    item = item,
                                    speedBytesPerSec = speedsById[item.id] ?: 0L,
                                    onPause = { onPauseDownload(item.id) },
                                    onResume = { onResumeDownload(item.id) },
                                    onCancel = { onCancelDownload(item.id) },
                                    onInspect = { inspectedDownload = item },
                                    onDelete = { onDeleteDownload(item.id, true) }
                                )
                            }
                        }

                        if (completedFiles.isNotEmpty()) {
                            if (showSectionLabels) {
                                item(key = "section_completed") {
                                    Text(
                                        text = "Saved",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
                                    )
                                }
                            }
                            items(completedFiles, key = { "done_${it.id}" }) { item ->
                                CompletedDownloadRow(
                                    item = item,
                                    formattedDate = dateFmt.format(Date(item.timestamp)),
                                    onOpen = { onOpenFile(item) },
                                    onInspect = { inspectedDownload = item }
                                )
                            }
                        }
                        item { Spacer(Modifier.height(8.dp)) }
                    }
                }
            }
        }
    }

    if (showNewDownloadDialog) {
        var urlInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewDownloadDialog = false },
            title = { Text(strings.downloadUrl, fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("https://example.com/file.zip") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_download_url_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onStartManualDownload(urlInput)
                        showNewDownloadDialog = false
                    },
                    enabled = urlInput.isNotBlank(),
                    modifier = Modifier.testTag("manual_download_start_button")
                ) {
                    Text(strings.download)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewDownloadDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    inspectedDownload?.let { item ->
        val fileExists = remember(item.localPath, item.status) {
            item.localPath.isNotBlank() && File(item.localPath).exists()
        }
        val dateFull = remember(item.timestamp) {
            SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(item.timestamp))
        }
        val sizeStr = formatBytes(item.bytesDownloaded.coerceAtLeast(item.totalBytes.coerceAtLeast(0L)))

        ModalBottomSheet(
            onDismissRequest = { inspectedDownload = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailMetaRow("Size", sizeStr)
                        DetailMetaRow("Date", dateFull)
                        DetailMetaRow("Source", extractCleanHost(item.url).ifBlank { item.url })
                        if (!fileExists && item.downloadStatus == DownloadStatus.COMPLETED) {
                            DetailMetaRow("File", "Missing on storage")
                        }
                    }
                }

                if (item.downloadStatus == DownloadStatus.COMPLETED && fileExists) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                inspectedDownload = null
                                onOpenFile(item)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("download_detail_open")
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isApkDownload(item.fileName, item.mimeType)) "Install" else "Open")
                        }
                        FilledTonalButton(
                            onClick = {
                                inspectedDownload = null
                                onShareFile(item)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("download_detail_share")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.share)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(item.url))
                            onShowMessage("Link copied")
                            inspectedDownload = null
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Link")
                    }
                    OutlinedButton(
                        onClick = {
                            inspectedDownload = null
                            onOpenSourceUrl(item.url)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Source")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val id = item.id
                            inspectedDownload = null
                            onDeleteDownload(id, false)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("download_detail_remove_entry")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Remove")
                    }
                    Button(
                        onClick = {
                            val id = item.id
                            inspectedDownload = null
                            onDeleteDownload(id, true)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("download_detail_delete_file")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete File")
                    }
                }
            }
        }
    }
}

@Composable
internal fun ModernSearchPill(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    testTagName: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
        modifier = modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.size(19.dp)
            )
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTagName)
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

private data class StorageBreakdown(
    val totalBytes: Long,
    val mediaBytes: Long,
    val docsBytes: Long,
    val appsBytes: Long,
    val otherBytes: Long
)

@Composable
private fun CompactTransferSummaryBar(
    liveDownloadingCount: Int,
    totalSpeedBytesPerSec: Long,
    breakdown: StorageBreakdown,
    wifiOnlyEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val showBar = breakdown.totalBytes > 0L
    val showLive = liveDownloadingCount > 0
    if (!showBar && !showLive) return

    Column(
        modifier = modifier.padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (showLive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (totalSpeedBytesPerSec > 0L) {
                            "${formatBytes(totalSpeedBytesPerSec)}/s"
                        } else {
                            "$liveDownloadingCount active"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (wifiOnlyEnabled) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = "Wi-Fi only",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            if (showBar) {
                Text(
                    text = formatBytes(breakdown.totalBytes),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (showBar) {
            val total = breakdown.totalBytes.toFloat().coerceAtLeast(1f)
            val mediaFrac = (breakdown.mediaBytes / total).coerceIn(0f, 1f)
            val docsFrac = (breakdown.docsBytes / total).coerceIn(0f, 1f)
            val appsFrac = (breakdown.appsBytes / total).coerceIn(0f, 1f)
            val otherFrac = (breakdown.otherBytes / total).coerceIn(0f, 1f)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (mediaFrac > 0.01f) {
                    Box(
                        modifier = Modifier
                            .weight(mediaFrac)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
                if (docsFrac > 0.01f) {
                    Box(
                        modifier = Modifier
                            .weight(docsFrac)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.tertiary)
                    )
                }
                if (appsFrac > 0.01f) {
                    Box(
                        modifier = Modifier
                            .weight(appsFrac)
                            .fillMaxHeight()
                            .background(ShieldEmerald)
                    )
                }
                if (otherFrac > 0.01f) {
                    Box(
                        modifier = Modifier
                            .weight(otherFrac)
                            .fillMaxHeight()
                            .background(WarningAmber)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveDownloadCard(
    item: DownloadEntity,
    speedBytesPerSec: Long,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onInspect: () -> Unit,
    onDelete: () -> Unit
) {
    val status = item.downloadStatus
    val animatedProgress by animateFloatAsState(
        targetValue = item.progressFraction,
        label = "dl_progress_${item.id}"
    )
    val visual = fileVisualFor(item.mimeType, item.fileName)

    val (statusLabel, statusColor) = when (status) {
        DownloadStatus.QUEUED -> (item.errorMessage.ifBlank { "Queued" }) to MaterialTheme.colorScheme.secondary
        DownloadStatus.DOWNLOADING -> "Downloading" to MaterialTheme.colorScheme.primary
        DownloadStatus.PAUSED -> (item.errorMessage.ifBlank { "Paused" }) to WarningAmber
        DownloadStatus.FAILED -> (item.errorMessage.ifBlank { "Failed" }) to DangerCrimson
        DownloadStatus.CANCELLED -> "Cancelled" to MaterialTheme.colorScheme.onSurfaceVariant
        DownloadStatus.COMPLETED -> "Done" to ShieldEmerald
    }

    val etaText = remember(status, item.totalBytes, item.bytesDownloaded, speedBytesPerSec) {
        if (status == DownloadStatus.DOWNLOADING && item.totalBytes > item.bytesDownloaded && speedBytesPerSec > 0L) {
            val remainingSec = ((item.totalBytes - item.bytesDownloaded) / speedBytesPerSec).coerceAtLeast(1L)
            formatEta(remainingSec)
        } else null
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (status == DownloadStatus.DOWNLOADING) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onInspect)
            .testTag("active_download_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val iconTint = if (status == DownloadStatus.FAILED) DangerCrimson else visual.tint
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconTint.copy(alpha = 0.13f))
                ) {
                    Icon(
                        imageVector = when (status) {
                            DownloadStatus.FAILED -> Icons.Rounded.ErrorOutline
                            DownloadStatus.QUEUED -> Icons.Rounded.Schedule
                            else -> visual.icon
                        },
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(statusLabel)
                            if (status == DownloadStatus.DOWNLOADING && speedBytesPerSec > 0L) {
                                append(" • ${formatBytes(speedBytesPerSec)}/s")
                                if (etaText != null) append(" • $etaText")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                when (status) {
                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                        FilledTonalIconButton(
                            onClick = onPause,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("download_pause_${item.id}")
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = "Pause download", modifier = Modifier.size(20.dp))
                        }
                    }
                    DownloadStatus.PAUSED -> {
                        FilledTonalIconButton(
                            onClick = onResume,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("download_resume_${item.id}")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume download", modifier = Modifier.size(20.dp))
                        }
                    }
                    DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                        FilledTonalIconButton(
                            onClick = onResume,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("download_retry_${item.id}")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Retry download", modifier = Modifier.size(20.dp))
                        }
                    }
                    DownloadStatus.COMPLETED -> Unit
                }

                if (status == DownloadStatus.DOWNLOADING || status == DownloadStatus.QUEUED || status == DownloadStatus.PAUSED) {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("download_cancel_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel download",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("download_delete_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove download",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            if (status == DownloadStatus.DOWNLOADING || status == DownloadStatus.PAUSED || status == DownloadStatus.QUEUED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (item.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(50)),
                            color = statusColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(50)),
                            color = statusColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                    }

                    val sizeText = if (item.totalBytes > 0L) {
                        "${formatBytes(item.bytesDownloaded)} / ${formatBytes(item.totalBytes)}"
                    } else if (item.bytesDownloaded > 0L) {
                        formatBytes(item.bytesDownloaded)
                    } else ""

                    if (sizeText.isNotEmpty()) {
                        Text(
                            text = sizeText,
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompletedDownloadRow(
    item: DownloadEntity,
    formattedDate: String,
    onOpen: () -> Unit,
    onInspect: () -> Unit
) {
    val visual = fileVisualFor(item.mimeType, item.fileName)
    val sizeFormatted = remember(item.bytesDownloaded, item.totalBytes) {
        formatBytes(item.bytesDownloaded.coerceAtLeast(item.totalBytes.coerceAtLeast(0L)))
    }
    val localFile = remember(item.localPath) {
        if (item.localPath.isNotBlank()) File(item.localPath) else null
    }
    val fileExists = remember(localFile) { localFile?.exists() == true }
    val showImageThumb = fileExists && isImageDownload(item.fileName, item.mimeType)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = if (fileExists) onOpen else onInspect)
            .testTag("completed_download_card_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(visual.tint.copy(alpha = 0.13f))
            ) {
                if (showImageThumb && localFile != null) {
                    SubcomposeAsyncImage(
                        model = localFile,
                        contentDescription = item.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        error = {
                            Icon(
                                imageVector = visual.icon,
                                contentDescription = null,
                                tint = visual.tint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    )
                } else {
                    Icon(
                        imageVector = visual.icon,
                        contentDescription = null,
                        tint = visual.tint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = if (fileExists) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isApkDownload(item.fileName, item.mimeType)) {
                        ApkBadgePill()
                    }
                }
                Text(
                    text = if (fileExists) {
                        "$sizeFormatted • $formattedDate"
                    } else {
                        "$sizeFormatted • Missing"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (fileExists) MaterialTheme.colorScheme.onSurfaceVariant
                    else WarningAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onInspect,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("download_info_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "File options",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun ApkBadgePill() {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = ShieldEmerald.copy(alpha = 0.16f)
    ) {
        Text(
            text = "APK",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = ShieldEmerald,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

private fun formatEta(seconds: Long): String {
    return when {
        seconds < 60L -> "${seconds}s"
        seconds < 3600L -> "${seconds / 60L}m ${seconds % 60L}s"
        else -> "${seconds / 3600L}h ${(seconds % 3600L) / 60L}m"
    }
}

internal fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1.0) return "$bytes B"
    val mb = kb / 1024.0
    if (mb < 1.0) return String.format(Locale.US, "%.1f KB", kb)
    val gb = mb / 1024.0
    if (gb < 1.0) return String.format(Locale.US, "%.2f MB", mb)
    return String.format(Locale.US, "%.2f GB", gb)
}
