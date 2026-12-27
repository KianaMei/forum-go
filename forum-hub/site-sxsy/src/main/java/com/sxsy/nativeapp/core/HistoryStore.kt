package com.sxsy.nativeapp.core

import android.content.Context
import androidx.compose.runtime.Immutable
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sxsy.nativeapp.data.CollectionDetailPage
import com.sxsy.nativeapp.data.CollectionSummary
import com.sxsy.nativeapp.data.ContentBlock
import com.sxsy.nativeapp.data.SxsyHtmlParser
import com.sxsy.nativeapp.data.ThreadDetailPage
import com.sxsy.nativeapp.data.ThreadSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LocalHistoryRecord(
    val tid: String,
    val fid: String = "",
    val title: String = "",
    val authorName: String = "",
    val authorId: String = "",
    val authorAvatar: String = "",
    val boardName: String = "",
    val excerpt: String = "",
    val coverImage: String = "",
    val replies: String = "",
    val views: String = "",
    val lastReadPage: Int = 1,
    val visitedAtMs: Long = 0L
)

data class LocalCollectionHistoryRecord(
    val ctid: String,
    val name: String = "",
    val description: String = "",
    val authorName: String = "",
    val authorUid: String = "",
    val threadCount: String = "",
    val followCount: String = "",
    val commentCount: String = "",
    val lastReadPage: Int = 1,
    val visitedAtMs: Long = 0L
)

@Immutable
sealed interface HistoryEntry {
    val visitedAtMs: Long

    @Immutable
    data class ThreadItem(
        val summary: ThreadSummary,
        val lastReadPage: Int,
        override val visitedAtMs: Long
    ) : HistoryEntry

    @Immutable
    data class CollectionItem(
        val summary: CollectionSummary,
        val lastReadPage: Int,
        override val visitedAtMs: Long
    ) : HistoryEntry
}

class HistoryStore(
    context: Context,
    prefsName: String = PREFS_NAME
) {

    private val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val threadListType = object : TypeToken<List<LocalHistoryRecord>>() {}.type
    private val collectionListType = object : TypeToken<List<LocalCollectionHistoryRecord>>() {}.type

    private val _viewHistory = MutableStateFlow(loadThreadRecords(KEY_VIEWS).map { it.toThreadSummary() })
    val viewHistory: StateFlow<List<ThreadSummary>> = _viewHistory.asStateFlow()

    private val _collectionHistory = MutableStateFlow(loadCollectionRecords().map { it.toCollectionSummary() })
    val collectionHistory: StateFlow<List<CollectionSummary>> = _collectionHistory.asStateFlow()

    private val _combinedHistory = MutableStateFlow(buildCombinedHistory())
    val combinedHistory: StateFlow<List<HistoryEntry>> = _combinedHistory.asStateFlow()

    private val _purchaseHistory = MutableStateFlow(loadThreadRecords(KEY_PURCHASES).map { it.toThreadSummary() })
    val purchaseHistory: StateFlow<List<ThreadSummary>> = _purchaseHistory.asStateFlow()

    @Synchronized
    fun recordView(detail: ThreadDetailPage, page: Int = detail.page) {
        if (detail.tid.isBlank()) return
        val current = loadThreadRecords(KEY_VIEWS)
        val existing = current.firstOrNull { it.tid == detail.tid }
        val entry = detail.toHistoryRecord(page.coerceAtLeast(1)).let { fresh ->
            fresh.copy(
                coverImage = fresh.coverImage.ifBlank { existing?.coverImage.orEmpty() },
                authorName = fresh.authorName.ifBlank { existing?.authorName.orEmpty() },
                authorAvatar = fresh.authorAvatar.ifBlank { existing?.authorAvatar.orEmpty() },
                boardName = fresh.boardName.ifBlank { existing?.boardName.orEmpty() },
                excerpt = fresh.excerpt.ifBlank { existing?.excerpt.orEmpty() }
            )
        }
        val updated = (listOf(entry) + current.filterNot { it.tid == detail.tid }).take(MAX_VIEW_RECORDS)
        saveThreadRecords(KEY_VIEWS, updated)
        refreshViewFlows(updated, loadCollectionRecords())
    }

    @Synchronized
    fun recordCollectionView(detail: CollectionDetailPage, page: Int = detail.page) {
        if (detail.ctid.isBlank()) return
        val current = loadCollectionRecords()
        val existing = current.firstOrNull { it.ctid == detail.ctid }
        val entry = LocalCollectionHistoryRecord(
            ctid = detail.ctid,
            name = detail.name.ifBlank { existing?.name.orEmpty().ifBlank { "淘专辑 #${detail.ctid}" } },
            description = detail.description.ifBlank { existing?.description.orEmpty() },
            authorName = detail.creatorName.ifBlank { existing?.authorName.orEmpty().ifBlank { "淘主" } },
            authorUid = detail.creatorUid.ifBlank { existing?.authorUid.orEmpty() },
            threadCount = detail.threadCount.ifBlank { existing?.threadCount.orEmpty() },
            followCount = detail.followCount.ifBlank { existing?.followCount.orEmpty() },
            commentCount = detail.commentCount.ifBlank { existing?.commentCount.orEmpty() },
            lastReadPage = page.coerceAtLeast(1),
            visitedAtMs = System.currentTimeMillis()
        )
        val updated = (listOf(entry) + current.filterNot { it.ctid == detail.ctid }).take(MAX_COLLECTION_RECORDS)
        saveCollectionRecords(updated)
        refreshViewFlows(loadThreadRecords(KEY_VIEWS), updated)
    }

    @Synchronized
    fun getLastReadThreadPage(tid: String): Int {
        if (tid.isBlank()) return 1
        return loadThreadRecords(KEY_VIEWS).firstOrNull { it.tid == tid }?.lastReadPage?.coerceAtLeast(1) ?: 1
    }

    @Synchronized
    fun recordPurchase(detail: ThreadDetailPage) {
        if (detail.tid.isBlank()) return
        val current = loadThreadRecords(KEY_PURCHASES)
        val entry = detail.toHistoryRecord(detail.page)
        val updated = (listOf(entry) + current.filterNot { it.tid == detail.tid }).take(MAX_PURCHASE_RECORDS)
        saveThreadRecords(KEY_PURCHASES, updated)
        _purchaseHistory.value = updated.map { it.toThreadSummary() }
    }

    @Synchronized
    fun removeView(tid: String) {
        val updated = loadThreadRecords(KEY_VIEWS).filterNot { it.tid == tid }
        saveThreadRecords(KEY_VIEWS, updated)
        refreshViewFlows(updated, loadCollectionRecords())
    }

    @Synchronized
    fun removeCollectionView(ctid: String) {
        val updated = loadCollectionRecords().filterNot { it.ctid == ctid }
        saveCollectionRecords(updated)
        refreshViewFlows(loadThreadRecords(KEY_VIEWS), updated)
    }

    @Synchronized
    fun clearViews() {
        prefs.edit().remove(KEY_VIEWS).remove(KEY_COLLECTION_VIEWS).apply()
        refreshViewFlows(emptyList(), emptyList())
    }

    private fun refreshViewFlows(
        threads: List<LocalHistoryRecord>,
        collections: List<LocalCollectionHistoryRecord>
    ) {
        _viewHistory.value = threads.map { it.toThreadSummary() }
        _collectionHistory.value = collections.map { it.toCollectionSummary() }
        _combinedHistory.value = buildCombinedHistory(threads, collections)
    }

    private fun buildCombinedHistory(
        threads: List<LocalHistoryRecord> = loadThreadRecords(KEY_VIEWS),
        collections: List<LocalCollectionHistoryRecord> = loadCollectionRecords()
    ): List<HistoryEntry> {
        val all = ArrayList<HistoryEntry>(threads.size + collections.size)
        threads.forEach { rec ->
            all.add(HistoryEntry.ThreadItem(rec.toThreadSummary(), rec.lastReadPage.coerceAtLeast(1), rec.visitedAtMs))
        }
        collections.forEach { rec ->
            all.add(HistoryEntry.CollectionItem(rec.toCollectionSummary(), rec.lastReadPage.coerceAtLeast(1), rec.visitedAtMs))
        }
        all.sortByDescending { it.visitedAtMs }
        return all
    }

    private fun ThreadDetailPage.toHistoryRecord(page: Int): LocalHistoryRecord {
        val firstImage = mainPost?.blocks
            ?.filterIsInstance<ContentBlock.Image>()
            ?.firstOrNull()
            ?.url
            .orEmpty()
        val firstExcerpt = mainPost?.blocks
            ?.filterIsInstance<ContentBlock.Paragraph>()
            ?.firstOrNull()
            ?.text
            ?.let { SxsyHtmlParser.stripSmileyMarkers(it, "[表情]") }
            ?.replace('\n', ' ')
            ?.take(90)
            .orEmpty()
        return LocalHistoryRecord(
            tid = tid,
            fid = fid,
            title = title.ifBlank { "帖子 #$tid" },
            authorName = mainPost?.authorName.orEmpty().ifBlank { "书友" },
            authorId = mainPost?.authorUid.orEmpty(),
            authorAvatar = mainPost?.authorAvatar.orEmpty(),
            boardName = boardName,
            excerpt = firstExcerpt,
            coverImage = firstImage,
            replies = if (totalComments > 0) totalComments.toString() else "",
            views = viewsText,
            lastReadPage = page.coerceAtLeast(1),
            visitedAtMs = System.currentTimeMillis()
        )
    }

    private fun LocalHistoryRecord.toThreadSummary(): ThreadSummary {
        val timeLabel = buildString {
            append(formatVisitTime(visitedAtMs))
            if (lastReadPage > 1) {
                if (isNotEmpty()) append(" · ")
                append("读至第${lastReadPage}页")
            }
        }
        return ThreadSummary(
            tid = tid,
            fid = fid,
            boardName = boardName,
            title = title.ifBlank { "帖子 #$tid" },
            excerpt = excerpt,
            authorName = authorName.ifBlank { "书友" },
            authorUid = authorId,
            authorAvatar = authorAvatar,
            timeText = timeLabel,
            viewsText = views,
            repliesCount = replies,
            thumbnails = if (coverImage.isNotBlank()) listOf(coverImage) else emptyList()
        )
    }

    private fun LocalCollectionHistoryRecord.toCollectionSummary(): CollectionSummary {
        val timeLabel = buildString {
            append(formatVisitTime(visitedAtMs))
            if (lastReadPage > 1) {
                if (isNotEmpty()) append(" · ")
                append("第${lastReadPage}页")
            }
        }
        return CollectionSummary(
            ctid = ctid,
            name = name.ifBlank { "淘专辑 #$ctid" },
            description = description,
            authorName = authorName.ifBlank { "淘主" },
            authorUid = authorUid,
            timeText = timeLabel,
            followCount = followCount,
            threadCount = threadCount,
            commentCount = commentCount
        )
    }

    @Synchronized
    fun snapshotViewRecords(): List<LocalHistoryRecord> = loadThreadRecords(KEY_VIEWS)

    @Synchronized
    fun snapshotPurchaseRecords(): List<LocalHistoryRecord> = loadThreadRecords(KEY_PURCHASES)

    @Synchronized
    fun snapshotCollectionRecords(): List<LocalCollectionHistoryRecord> = loadCollectionRecords()

    private fun formatVisitTime(ms: Long): String {
        if (ms <= 0L) return ""
        return SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
    }

    private fun loadThreadRecords(key: String): List<LocalHistoryRecord> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            gson.fromJson<List<LocalHistoryRecord>>(raw, threadListType).orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun saveThreadRecords(key: String, records: List<LocalHistoryRecord>) {
        prefs.edit().putString(key, gson.toJson(records)).apply()
    }

    private fun loadCollectionRecords(): List<LocalCollectionHistoryRecord> {
        val raw = prefs.getString(KEY_COLLECTION_VIEWS, null) ?: return emptyList()
        return runCatching {
            gson.fromJson<List<LocalCollectionHistoryRecord>>(raw, collectionListType).orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun saveCollectionRecords(records: List<LocalCollectionHistoryRecord>) {
        prefs.edit().putString(KEY_COLLECTION_VIEWS, gson.toJson(records)).apply()
    }

    companion object {
        private const val PREFS_NAME = "sxsy_history"
        private const val KEY_VIEWS = "local_views_v1"
        private const val KEY_COLLECTION_VIEWS = "local_collection_views_v1"
        private const val KEY_PURCHASES = "local_purchases_v1"
        private const val MAX_VIEW_RECORDS = 300
        private const val MAX_COLLECTION_RECORDS = 200
        private const val MAX_PURCHASE_RECORDS = 200
    }
}
