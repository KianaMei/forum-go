package com.chunman.nativeapp.core

import android.content.Context
import com.chunman.nativeapp.data.CircleCategory
import com.chunman.nativeapp.data.FollowPage
import com.chunman.nativeapp.data.ForumCategory
import com.chunman.nativeapp.data.UserProfile
import com.chunman.nativeapp.ui.state.BoardThreadsCache
import com.chunman.nativeapp.ui.state.HomeBucketCache
import com.chunman.nativeapp.ui.state.MyFavoritesCache
import com.chunman.nativeapp.ui.state.MyRepliesCache
import com.chunman.nativeapp.ui.state.MyThreadsCache
import com.chunman.nativeapp.ui.state.PersonalBucketCache
import com.google.gson.Gson
import java.io.File
import java.util.concurrent.Executors

data class ScrollPositionSnapshot(
    val index: Int = 0,
    val offset: Int = 0
)

data class ChunmanTabSnapshot(
    val schemaVersion: Int = SCHEMA_VERSION,
    val baseUrl: String = "",
    val savedAtMs: Long = 0L,
    val selectedMainTab: Int = 0,
    // Tab 0: Home
    val homeTabIndex: Int = 0,
    val homeTimeRange: String = "all",
    val homeBuckets: Map<String, HomeBucketCache> = emptyMap(),
    val homeScrolls: Map<String, ScrollPositionSnapshot> = emptyMap(),
    // Tab 1: Boards & shared fid threads cache
    val boardCategories: List<ForumCategory> = emptyList(),
    val boardsLoaded: Boolean = false,
    val selectedBoardFid: String = "",
    val selectedBoardName: String = "",
    val boardsListScroll: ScrollPositionSnapshot = ScrollPositionSnapshot(),
    val boardThreadsMap: Map<String, BoardThreadsCache> = emptyMap(),
    val boardTouchOrder: List<String> = emptyList(),
    val boardGridScrolls: Map<String, ScrollPositionSnapshot> = emptyMap(),
    // Tab 2: Circle
    val circleCategories: List<CircleCategory> = emptyList(),
    val circlesLoaded: Boolean = false,
    val selectedCircleTabIdx: Int = 0,
    val selectedCircleFid: String = "",
    val selectedCircleName: String = "",
    val circleListScroll: ScrollPositionSnapshot = ScrollPositionSnapshot(),
    // Tab 3: Follow
    val followPage: FollowPage? = null,
    val followLoaded: Boolean = false,
    val followedAuthorUids: Map<String, Boolean> = emptyMap(),
    val followScroll: ScrollPositionSnapshot = ScrollPositionSnapshot(),
    // Tab 4: Profile
    val userProfile: UserProfile? = null,
    val profileLoaded: Boolean = false,
    val profileSubTabIdx: Int = 0,
    val myThreadFilter: String = "",
    val myReplyFilter: String = "",
    val myFavoriteType: String = "all",
    val myThreadBuckets: Map<String, MyThreadsCache> = emptyMap(),
    val myReplyBuckets: Map<String, MyRepliesCache> = emptyMap(),
    val myFavoriteBuckets: Map<String, MyFavoritesCache> = emptyMap(),
    val personalBuckets: Map<String, PersonalBucketCache> = emptyMap(),
    val profileScroll: ScrollPositionSnapshot = ScrollPositionSnapshot()
) {
    companion object {
        const val SCHEMA_VERSION = 2
    }
}

/**
 * Atomic JSON file store for preserving all 5 main tabs (data, selections, filters,
 * and exact scroll positions) across cold launches.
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
        Thread(runnable, "chunman-tab-snapshot").apply { isDaemon = true }
    }

    fun loadSnapshot(expectedBaseUrl: String): ChunmanTabSnapshot? = synchronized(writeLock) {
        if (!file.exists() || file.length() <= 0L) return null
        val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        val parsed = runCatching { gson.fromJson(raw, ChunmanTabSnapshot::class.java) }.getOrNull()
            ?: return null
        if (parsed.schemaVersion !in 1..ChunmanTabSnapshot.SCHEMA_VERSION) return null
        if (parsed.baseUrl.isNotBlank() && expectedBaseUrl.isNotBlank() &&
            !parsed.baseUrl.equals(expectedBaseUrl, ignoreCase = true)
        ) {
            return null
        }
        parsed
    }

    fun saveSnapshotAsync(snapshot: ChunmanTabSnapshot) {
        runCatching {
            ioExecutor.execute { saveSnapshotSync(snapshot) }
        }
    }

    fun saveSnapshotSync(snapshot: ChunmanTabSnapshot) = synchronized(writeLock) {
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
        const val FILE_NAME = "chunman_tab_snapshot_v1.json"
    }
}
