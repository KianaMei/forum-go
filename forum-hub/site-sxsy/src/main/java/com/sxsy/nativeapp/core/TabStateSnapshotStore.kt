package com.sxsy.nativeapp.core

import android.content.Context
import com.google.gson.Gson
import com.sxsy.nativeapp.data.FavoriteBoardItem
import com.sxsy.nativeapp.data.ForumCategory
import com.sxsy.nativeapp.data.HomePageData
import com.sxsy.nativeapp.data.UserProfile
import com.sxsy.nativeapp.ui.state.BoardThreadsCache
import com.sxsy.nativeapp.ui.state.CollectionBucketCache
import com.sxsy.nativeapp.ui.state.FeedBucketCache
import com.sxsy.nativeapp.ui.state.PersonalRepliesCache
import com.sxsy.nativeapp.ui.state.PersonalThreadsCache
import java.io.File
import java.util.concurrent.Executors

data class ScrollPositionSnapshot(
    val index: Int = 0,
    val offset: Int = 0
)

data class SxsyTabSnapshot(
    val schemaVersion: Int = SCHEMA_VERSION,
    val baseUrl: String = "",
    val savedAtMs: Long = 0L,
    val selectedMainTab: Int = 0,
    // Tab 0: Home
    val homeData: HomePageData? = null,
    val homeRankTabIndex: Int = 0,
    val homeListScroll: ScrollPositionSnapshot = ScrollPositionSnapshot(),
    // Tab 1: Boards & per-fid thread cache
    val boardCategories: List<ForumCategory> = emptyList(),
    val boardsLoaded: Boolean = false,
    val selectedBoardFid: String = "",
    val selectedBoardName: String = "",
    val boardsListScroll: ScrollPositionSnapshot = ScrollPositionSnapshot(),
    val boardThreadsMap: Map<String, BoardThreadsCache> = emptyMap(),
    val boardTouchOrder: List<String> = emptyList(),
    val boardGridScrolls: Map<String, ScrollPositionSnapshot> = emptyMap(),
    // Tab 2: Collections (淘帖)
    val collectionTabIndex: Int = 0,
    val collectionPlazaOrderName: String = "",
    val myCollectionFilter: String = "all",
    val collectionBuckets: Map<String, CollectionBucketCache> = emptyMap(),
    val collectionGridScrolls: Map<String, ScrollPositionSnapshot> = emptyMap(),
    // Tab 3: Feed (动态)
    val feedTabIndex: Int = 0,
    val feedBuckets: Map<String, FeedBucketCache> = emptyMap(),
    val feedListScrolls: Map<String, ScrollPositionSnapshot> = emptyMap(),
    // Tab 4: Profile (我的)
    val userProfile: UserProfile? = null,
    val profileLoaded: Boolean = false,
    val profileSubTabIdx: Int = 0,
    val profileFavoriteSubTab: Int = 0,
    val profileHistoryFilter: Int = 0,
    val personalBuckets: Map<String, PersonalThreadsCache> = emptyMap(),
    val personalReplies: PersonalRepliesCache = PersonalRepliesCache(),
    val favoriteForums: List<FavoriteBoardItem> = emptyList(),
    val favoriteForumsLoaded: Boolean = false,
    val profileScroll: ScrollPositionSnapshot = ScrollPositionSnapshot()
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }
}

/**
 * Atomic JSON file store for preserving all 5 main tabs (首页/版块/淘帖/动态/我的),
 * sub-tab selections, filters, cached data, and scroll positions across cold launches.
 */
class TabStateSnapshotStore(
    context: Context,
    fileName: String = FILE_NAME
) {

    private val file = File(context.filesDir, fileName)
    private val tmpFile = File(context.filesDir, "$fileName.tmp")
    private val gson = Gson()
    private val writeLock = Any()
    private val ioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "sxsy-tab-snapshot").apply { isDaemon = true }
    }

    fun loadSnapshot(expectedBaseUrl: String): SxsyTabSnapshot? = synchronized(writeLock) {
        if (!file.exists() || file.length() <= 0L) return null
        val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        val parsed = runCatching { gson.fromJson(raw, SxsyTabSnapshot::class.java) }.getOrNull()
            ?: return null
        if (parsed.schemaVersion != SxsyTabSnapshot.SCHEMA_VERSION) return null
        if (parsed.baseUrl.isNotBlank() && expectedBaseUrl.isNotBlank() &&
            !parsed.baseUrl.equals(expectedBaseUrl, ignoreCase = true)
        ) {
            return null
        }
        parsed
    }

    fun saveSnapshotAsync(snapshot: SxsyTabSnapshot) {
        runCatching {
            ioExecutor.execute { saveSnapshotSync(snapshot) }
        }
    }

    fun saveSnapshotSync(snapshot: SxsyTabSnapshot) = synchronized(writeLock) {
        runCatching {
            val json = gson.toJson(snapshot)
            tmpFile.writeText(json, Charsets.UTF_8)
            if (!tmpFile.renameTo(file)) {
                tmpFile.copyTo(file, overwrite = true)
                tmpFile.delete()
            }
        }
        Unit
    }

    fun clearSnapshot() = synchronized(writeLock) {
        runCatching {
            if (file.exists()) file.delete()
            if (tmpFile.exists()) tmpFile.delete()
        }
        Unit
    }

    companion object {
        const val FILE_NAME = "sxsy_tab_snapshot_v1.json"
    }
}
