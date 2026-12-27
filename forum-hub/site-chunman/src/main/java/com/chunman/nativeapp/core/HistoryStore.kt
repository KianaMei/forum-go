package com.chunman.nativeapp.core

import android.content.Context
import com.chunman.nativeapp.data.ContentBlock
import com.chunman.nativeapp.data.FeedPost
import com.chunman.nativeapp.data.ThreadDetailPage
import com.chunman.nativeapp.data.ThreadMeta
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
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
    val coverImage: String = "",
    val likes: Int = 0,
    val comments: Int = 0,
    val views: Int = 0,
    val visitedAtMs: Long = 0L
)

/**
 * Local persistent store for browsing history (足迹) and in-app purchase records (已购).
 * Official /app/vue/api.php?action=list&type=view returns "浏览记录由前端提供" with empty data.
 */
class HistoryStore(
    context: Context,
    prefsName: String = PREFS_NAME
) {

    private val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val listType = object : TypeToken<List<LocalHistoryRecord>>() {}.type
    private val metaMapType = object : TypeToken<LinkedHashMap<String, ThreadMeta>>() {}.type
    private val digitsRegex = Regex("""\d+""")

    private val _viewHistory = MutableStateFlow(loadRecords(KEY_VIEWS).map { it.toFeedPost() })
    val viewHistory: StateFlow<List<FeedPost>> = _viewHistory.asStateFlow()

    private val _purchaseHistory = MutableStateFlow(loadRecords(KEY_PURCHASES).map { it.toFeedPost() })
    val purchaseHistory: StateFlow<List<FeedPost>> = _purchaseHistory.asStateFlow()

    @Synchronized
    fun recordView(detail: ThreadDetailPage) {
        if (detail.tid.isBlank()) return
        val entry = detail.toHistoryRecord()
        val updated = upsertRecord(loadRecords(KEY_VIEWS), entry, MAX_VIEW_RECORDS)
        saveRecords(KEY_VIEWS, updated)
        _viewHistory.value = updated.map { it.toFeedPost() }
    }

    @Synchronized
    fun recordPurchase(detail: ThreadDetailPage) {
        if (detail.tid.isBlank()) return
        val entry = detail.toHistoryRecord()
        val updated = upsertRecord(loadRecords(KEY_PURCHASES), entry, MAX_PURCHASE_RECORDS)
        saveRecords(KEY_PURCHASES, updated)
        _purchaseHistory.value = updated.map { it.toFeedPost() }
    }

    @Synchronized
    fun removeView(tid: String) {
        val updated = loadRecords(KEY_VIEWS).filterNot { it.tid == tid }
        saveRecords(KEY_VIEWS, updated)
        _viewHistory.value = updated.map { it.toFeedPost() }
    }

    @Synchronized
    fun clearViews() {
        prefs.edit().remove(KEY_VIEWS).apply()
        _viewHistory.value = emptyList()
    }

    @Synchronized
    fun loadMetaMap(): Map<String, ThreadMeta> {
        val raw = prefs.getString(KEY_THREAD_META, null) ?: return emptyMap()
        return runCatching {
            gson.fromJson<LinkedHashMap<String, ThreadMeta>>(raw, metaMapType).orEmpty()
        }.getOrDefault(emptyMap())
    }

    @Synchronized
    fun saveMeta(meta: ThreadMeta) {
        if (meta.tid.isBlank()) return
        saveMetaBatch(mapOf(meta.tid to meta))
    }

    @Synchronized
    fun saveMetaBatch(batch: Map<String, ThreadMeta>) {
        if (batch.isEmpty()) return
        val merged = LinkedHashMap<String, ThreadMeta>(loadMetaMap())
        batch.forEach { (tid, meta) ->
            merged.remove(tid)
            merged[tid] = meta
        }
        while (merged.size > MAX_META_RECORDS) {
            val firstKey = merged.keys.firstOrNull() ?: break
            merged.remove(firstKey)
        }
        prefs.edit().putString(KEY_THREAD_META, gson.toJson(merged)).apply()
    }

    private fun upsertRecord(
        current: List<LocalHistoryRecord>,
        entry: LocalHistoryRecord,
        maxSize: Int
    ): List<LocalHistoryRecord> {
        val existing = current.firstOrNull { it.tid == entry.tid }
        val merged = entry.copy(
            coverImage = entry.coverImage.ifBlank { existing?.coverImage.orEmpty() },
            authorName = entry.authorName.ifBlank { existing?.authorName.orEmpty() },
            authorAvatar = entry.authorAvatar.ifBlank { existing?.authorAvatar.orEmpty() },
            boardName = entry.boardName.ifBlank { existing?.boardName.orEmpty() }
        )
        val filtered = current.filterNot { it.tid == entry.tid }
        return (listOf(merged) + filtered).take(maxSize)
    }

    private fun ThreadDetailPage.toHistoryRecord(): LocalHistoryRecord {
        val firstImage = mainPost?.blocks
            ?.filterIsInstance<ContentBlock.Image>()
            ?.firstOrNull()
            ?.url
            .orEmpty()
        val parsedViews = digitsRegex.find(viewsText)?.value?.toIntOrNull() ?: 0
        return LocalHistoryRecord(
            tid = tid,
            fid = fid,
            title = title.ifBlank { "帖子 #$tid" },
            authorName = mainPost?.authorName.orEmpty().ifBlank { "匿名" },
            authorId = mainPost?.authorUid.orEmpty(),
            authorAvatar = mainPost?.authorAvatar.orEmpty(),
            boardName = boardName,
            coverImage = firstImage,
            likes = likesCount,
            comments = totalComments,
            views = parsedViews,
            visitedAtMs = System.currentTimeMillis()
        )
    }

    private fun LocalHistoryRecord.toFeedPost(): FeedPost {
        return FeedPost(
            tid = tid,
            fid = fid,
            title = title.ifBlank { "帖子 #$tid" },
            authorName = authorName.ifBlank { "匿名" },
            authorId = authorId,
            authorAvatar = authorAvatar,
            boardName = boardName,
            tags = emptyList(),
            images = if (coverImage.isNotBlank()) listOf(coverImage) else emptyList(),
            likes = likes,
            comments = comments,
            views = views,
            timestamp = formatVisitTime(visitedAtMs)
        )
    }

    @Synchronized
    fun snapshotViewRecords(): List<LocalHistoryRecord> = loadRecords(KEY_VIEWS)

    @Synchronized
    fun snapshotPurchaseRecords(): List<LocalHistoryRecord> = loadRecords(KEY_PURCHASES)

    private fun formatVisitTime(ms: Long): String {
        if (ms <= 0L) return ""
        return SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
    }

    private fun loadRecords(key: String): List<LocalHistoryRecord> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            gson.fromJson<List<LocalHistoryRecord>>(raw, listType).orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun saveRecords(key: String, records: List<LocalHistoryRecord>) {
        prefs.edit().putString(key, gson.toJson(records)).apply()
    }

    companion object {
        private const val PREFS_NAME = "chunman_history"
        private const val KEY_VIEWS = "local_views_v1"
        private const val KEY_PURCHASES = "local_purchases_v1"
        private const val KEY_THREAD_META = "thread_meta_v1"
        private const val MAX_VIEW_RECORDS = 300
        private const val MAX_PURCHASE_RECORDS = 200
        private const val MAX_META_RECORDS = 600
    }
}
