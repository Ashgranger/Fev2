package com.ashgranger.fevro.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["url"], unique = true)]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val folder: String = "General",
    val isSpeedDial: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Immutable
@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val url: String,
    val mimeType: String,
    val status: String = DownloadStatus.DOWNLOADING.name,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val localPath: String = "",
    val errorMessage: String = "",
    val timestamp: Long = System.currentTimeMillis()
) {
    val downloadStatus: DownloadStatus
        get() = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.FAILED)

    val progressFraction: Float
        get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
@Entity(tableName = "filter_subscriptions")
data class FilterSubscriptionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String, // ADS, TRACKERS, SOCIAL, ANNOYANCES, CUSTOM
    val sourceUrl: String,
    val isEnabled: Boolean = true,
    val ruleCount: Int = 0,
    val lastUpdatedAt: Long = 0L,
    val isBuiltIn: Boolean = true
)

@Immutable
@Entity(
    tableName = "filter_rules",
    primaryKeys = ["domain", "subscriptionId"]
)
data class FilterRuleEntity(
    val domain: String,
    val subscriptionId: String,
    val isUserCustom: Boolean = false
)

@Immutable
@Entity(tableName = "shield_allowlist")
data class ShieldAllowlistEntity(
    @PrimaryKey val host: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "custom_search_engines")
data class CustomSearchEngineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val searchUrlTemplate: String
)

enum class SitePermissionPolicy(val label: String) {
    DEFAULT("Default"),
    ASK("Ask"),
    ALLOW("Allow"),
    BLOCK("Block");

    companion object {
        fun fromName(raw: String?, fallback: SitePermissionPolicy): SitePermissionPolicy {
            return raw?.let { runCatching { valueOf(it) }.getOrNull() } ?: fallback
        }
    }
}

@Immutable
@Entity(tableName = "site_permissions")
data class SitePermissionEntity(
    @PrimaryKey val host: String,
    val javascript: String = SitePermissionPolicy.DEFAULT.name,
    val popups: String = SitePermissionPolicy.DEFAULT.name,
    val cookies: String = SitePermissionPolicy.DEFAULT.name,
    val autoplay: String = SitePermissionPolicy.DEFAULT.name,
    val camera: String = SitePermissionPolicy.ASK.name,
    val microphone: String = SitePermissionPolicy.ASK.name,
    val location: String = SitePermissionPolicy.ASK.name,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val javascriptPolicy: SitePermissionPolicy
        get() = SitePermissionPolicy.fromName(javascript, SitePermissionPolicy.DEFAULT)
    val popupsPolicy: SitePermissionPolicy
        get() = SitePermissionPolicy.fromName(popups, SitePermissionPolicy.DEFAULT)
    val cookiesPolicy: SitePermissionPolicy
        get() = SitePermissionPolicy.fromName(cookies, SitePermissionPolicy.DEFAULT)
    val autoplayPolicy: SitePermissionPolicy
        get() = SitePermissionPolicy.fromName(autoplay, SitePermissionPolicy.DEFAULT)
    val cameraPolicy: SitePermissionPolicy
        get() = SitePermissionPolicy.fromName(camera, SitePermissionPolicy.ASK)
    val microphonePolicy: SitePermissionPolicy
        get() = SitePermissionPolicy.fromName(microphone, SitePermissionPolicy.ASK)
    val locationPolicy: SitePermissionPolicy
        get() = SitePermissionPolicy.fromName(location, SitePermissionPolicy.ASK)

    val hasAnyCustomOverride: Boolean
        get() = javascriptPolicy != SitePermissionPolicy.DEFAULT ||
            popupsPolicy != SitePermissionPolicy.DEFAULT ||
            cookiesPolicy != SitePermissionPolicy.DEFAULT ||
            autoplayPolicy != SitePermissionPolicy.DEFAULT ||
            cameraPolicy != SitePermissionPolicy.ASK ||
            microphonePolicy != SitePermissionPolicy.ASK ||
            locationPolicy != SitePermissionPolicy.ASK
}

@Immutable
@Entity(
    tableName = "reading_list",
    indices = [Index(value = ["url"], unique = true)]
)
data class ReadingListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val siteName: String = "",
    val byline: String = "",
    val publishedDate: String = "",
    val leadImageUrl: String = "",
    val excerpt: String = "",
    val wordCount: Int = 0,
    val readingMinutes: Int = 1,
    val blocksJson: String = "[]",
    val isRead: Boolean = false,
    val savedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "tab_groups")
data class PersistedTabGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorName: String,
    val isCollapsed: Boolean = false,
    val orderIndex: Int = 0
)

@Immutable
@Entity(tableName = "open_tabs")
data class PersistedTabEntity(
    @PrimaryKey val id: String,
    val orderIndex: Int,
    val groupId: String? = null,
    val url: String = "",
    val title: String = "New Tab",
    val isDesktopMode: Boolean = false,
    val textZoomPercent: Int = 100,
    val parentTabId: String? = null,
    val isActive: Boolean = false
)

@Immutable
@Entity(tableName = "search_history")
data class SearchQueryHistoryEntity(
    @PrimaryKey val normalizedQuery: String,
    val query: String,
    val searchCount: Int = 1,
    val lastSearchedAt: Long = System.currentTimeMillis()
)

