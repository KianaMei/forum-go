package com.chunman.nativeapp.core

import android.content.Context
import androidx.compose.runtime.Immutable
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

@Immutable
data class LocalTagRecord(
    val tagKey: String,
    val tagId: String = "",
    val tagName: String,
    val tagUrl: String = "",
    val isFavorited: Boolean = false,
    val favoritedAtMs: Long = 0L,
    val lastPage: Int = 1,
    val lastServerPage: Int = 1,
    val totalPages: Int = 1,
    val newestFirst: Boolean = true,
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0,
    val lastAnchorTid: String = "",
    val lastAnchorTitle: String = "",
    val lastItemPosition: Int = 0,
    val pageItemCount: Int = 0,
    val lastVisitedAtMs: Long = 0L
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
    private val tagListType = object : TypeToken<List<LocalTagRecord>>() {}.type
    private val metaMapType = object : TypeToken<LinkedHashMap<String, ThreadMeta>>() {}.type
    private val digitsRegex = Regex("""\d+""")

    private val _viewHistory = MutableStateFlow(loadRecords(KEY_VIEWS).map { it.toFeedPost() })
    val viewHistory: StateFlow<List<FeedPost>> = _viewHistory.asStateFlow()

    private val _purchaseHistory = MutableStateFlow(loadRecords(KEY_PURCHASES).map { it.toFeedPost() })
    val purchaseHistory: StateFlow<List<FeedPost>> = _purchaseHistory.asStateFlow()

    private val _favoriteTags = MutableStateFlow(buildFavoriteTags(loadTagRecords()))
    val favoriteTags: StateFlow<List<LocalTagRecord>> = _favoriteTags.asStateFlow()

    private val _tagHistory = MutableStateFlow(buildTagHistory(loadTagRecords()))
    val tagHistory: StateFlow<List<LocalTagRecord>> = _tagHistory.asStateFlow()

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

    @Synchronized
    fun getTagRecord(tagUrl: String, tagName: String): LocalTagRecord? {
        val key = normalizeTagKey(tagUrl, tagName)
        val cleanName = tagName.trim()
        val all = loadTagRecords()
        return all.firstOrNull { it.tagKey == key }
            ?: cleanName.takeIf { it.isNotBlank() }?.let { n ->
                all.firstOrNull { it.tagName.equals(n, ignoreCase = true) }
            }
    }

    @Synchronized
    fun toggleTagFavorite(
        tagUrl: String,
        tagName: String,
        currentPage: Int = 1,
        serverPage: Int = 1,
        totalPages: Int = 1,
        newestFirst: Boolean = true,
        scrollIndex: Int = 0,
        scrollOffset: Int = 0,
        anchorTid: String = "",
        anchorTitle: String = "",
        itemPosition: Int = 0,
        pageItemCount: Int = 0
    ): Boolean {
        val key = normalizeTagKey(tagUrl, tagName)
        if (key.isBlank()) return false
        val current = loadTagRecords()
        val existing = findMatchingTagRecord(current, key, tagName)
        val now = System.currentTimeMillis()
        val nextFav = !(existing?.isFavorited ?: false)
        val merged = LocalTagRecord(
            tagKey = existing?.tagKey?.takeIf { it.startsWith("id:") } ?: key,
            tagId = extractTagId(tagUrl).ifBlank { existing?.tagId.orEmpty() },
            tagName = tagName.trim().ifBlank { existing?.tagName.orEmpty().ifBlank { "标签" } },
            tagUrl = tagUrl.trim().ifBlank { existing?.tagUrl.orEmpty() },
            isFavorited = nextFav,
            favoritedAtMs = if (nextFav) now else 0L,
            lastPage = currentPage.coerceAtLeast(1),
            lastServerPage = serverPage.coerceAtLeast(1),
            totalPages = maxOf(totalPages, currentPage, 1),
            newestFirst = newestFirst,
            scrollIndex = scrollIndex.coerceAtLeast(0),
            scrollOffset = scrollOffset.coerceAtLeast(0),
            lastAnchorTid = anchorTid.ifBlank { existing?.lastAnchorTid.orEmpty() },
            lastAnchorTitle = anchorTitle.ifBlank { existing?.lastAnchorTitle.orEmpty() },
            lastItemPosition = if (itemPosition > 0) itemPosition else (existing?.lastItemPosition ?: 0),
            pageItemCount = if (pageItemCount > 0) pageItemCount else (existing?.pageItemCount ?: 0),
            lastVisitedAtMs = now
        )
        val updated = upsertTagRecord(current, existing, merged)
        saveTagRecords(updated)
        return nextFav
    }

    @Synchronized
    fun recordTagProgress(
        tagUrl: String,
        tagName: String,
        page: Int,
        serverPage: Int,
        totalPages: Int,
        newestFirst: Boolean,
        scrollIndex: Int,
        scrollOffset: Int,
        anchorTid: String = "",
        anchorTitle: String = "",
        itemPosition: Int = 0,
        pageItemCount: Int = 0
    ) {
        val key = normalizeTagKey(tagUrl, tagName)
        if (key.isBlank()) return
        val current = loadTagRecords()
        val existing = findMatchingTagRecord(current, key, tagName)
        val now = System.currentTimeMillis()
        val merged = LocalTagRecord(
            tagKey = existing?.tagKey?.takeIf { it.startsWith("id:") } ?: key,
            tagId = extractTagId(tagUrl).ifBlank { existing?.tagId.orEmpty() },
            tagName = tagName.trim().ifBlank { existing?.tagName.orEmpty().ifBlank { "标签" } },
            tagUrl = tagUrl.trim().ifBlank { existing?.tagUrl.orEmpty() },
            isFavorited = existing?.isFavorited ?: false,
            favoritedAtMs = existing?.favoritedAtMs ?: 0L,
            lastPage = page.coerceAtLeast(1),
            lastServerPage = serverPage.coerceAtLeast(1),
            totalPages = maxOf(totalPages, page, 1),
            newestFirst = newestFirst,
            scrollIndex = scrollIndex.coerceAtLeast(0),
            scrollOffset = scrollOffset.coerceAtLeast(0),
            lastAnchorTid = anchorTid.ifBlank { existing?.lastAnchorTid.orEmpty() },
            lastAnchorTitle = anchorTitle.ifBlank { existing?.lastAnchorTitle.orEmpty() },
            lastItemPosition = if (itemPosition > 0) itemPosition else (scrollIndex + 1).coerceAtLeast(1),
            pageItemCount = if (pageItemCount > 0) pageItemCount else (existing?.pageItemCount ?: 0),
            lastVisitedAtMs = now
        )
        val updated = upsertTagRecord(current, existing, merged)
        saveTagRecords(updated)
    }

    @Synchronized
    fun removeTagFavorite(tagKey: String) {
        val updated = loadTagRecords().map { rec ->
            if (rec.tagKey == tagKey) rec.copy(isFavorited = false, favoritedAtMs = 0L) else rec
        }
        saveTagRecords(updated)
    }

    @Synchronized
    fun removeTagHistory(tagKey: String) {
        val updated = loadTagRecords().mapNotNull { rec ->
            if (rec.tagKey != tagKey) rec
            else if (rec.isFavorited) rec.copy(lastVisitedAtMs = 0L)
            else null
        }
        saveTagRecords(updated)
    }

    @Synchronized
    fun clearTagHistory() {
        val updated = loadTagRecords().mapNotNull { rec ->
            if (rec.isFavorited) rec.copy(lastVisitedAtMs = 0L) else null
        }
        saveTagRecords(updated)
    }

    private fun findMatchingTagRecord(
        current: List<LocalTagRecord>,
        key: String,
        tagName: String
    ): LocalTagRecord? {
        val cleanName = tagName.trim()
        return current.firstOrNull { it.tagKey == key }
            ?: cleanName.takeIf { it.isNotBlank() }?.let { n ->
                current.firstOrNull { it.tagName.equals(n, ignoreCase = true) }
            }
    }

    private fun upsertTagRecord(
        current: List<LocalTagRecord>,
        existing: LocalTagRecord?,
        merged: LocalTagRecord
    ): List<LocalTagRecord> {
        val filtered = current.filterNot {
            it.tagKey == merged.tagKey || (existing != null && it.tagKey == existing.tagKey)
        }
        val combined = listOf(merged) + filtered
        val favs = combined.filter { it.isFavorited }
        val nonFavs = combined.filterNot { it.isFavorited }.take(MAX_TAG_HISTORY_RECORDS)
        return favs + nonFavs
    }

    private fun loadTagRecords(): List<LocalTagRecord> {
        val raw = prefs.getString(KEY_TAG_RECORDS, null) ?: return emptyList()
        return runCatching {
            gson.fromJson<List<LocalTagRecord>>(raw, tagListType).orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun saveTagRecords(records: List<LocalTagRecord>) {
        prefs.edit().putString(KEY_TAG_RECORDS, gson.toJson(records)).apply()
        _favoriteTags.value = buildFavoriteTags(records)
        _tagHistory.value = buildTagHistory(records)
    }

    private fun buildFavoriteTags(records: List<LocalTagRecord>): List<LocalTagRecord> =
        records.filter { it.isFavorited }
            .sortedByDescending { maxOf(it.lastVisitedAtMs, it.favoritedAtMs) }

    private fun buildTagHistory(records: List<LocalTagRecord>): List<LocalTagRecord> =
        records.filter { it.lastVisitedAtMs > 0L }
            .sortedByDescending { it.lastVisitedAtMs }

    fun formatTagVisitTime(ms: Long): String = formatVisitTime(ms)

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
        private const val KEY_TAG_RECORDS = "local_tags_v1"
        private const val MAX_VIEW_RECORDS = 300
        private const val MAX_PURCHASE_RECORDS = 200
        private const val MAX_META_RECORDS = 600
        private const val MAX_TAG_HISTORY_RECORDS = 200
        private val TAG_ID_REGEX = Regex("""[?&]id=(\d+)""", RegexOption.IGNORE_CASE)

        fun extractTagId(tagUrl: String): String =
            TAG_ID_REGEX.find(tagUrl)?.groupValues?.getOrNull(1).orEmpty()

        fun normalizeTagKey(tagUrl: String, tagName: String): String {
            val id = extractTagId(tagUrl)
            if (id.isNotBlank()) return "id:$id"
            val clean = tagName.trim().lowercase(Locale.ROOT)
            return if (clean.isNotBlank()) "name:$clean" else ""
        }
    }
}
