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
data class LocalTagRecord(
    val tagKey: String,
    val tagId: String = "",
    val tagName: String,
    val secondTagName: String = "",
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
    private val tagListType = object : TypeToken<List<LocalTagRecord>>() {}.type

    private val _viewHistory = MutableStateFlow(loadThreadRecords(KEY_VIEWS).map { it.toThreadSummary() })
    val viewHistory: StateFlow<List<ThreadSummary>> = _viewHistory.asStateFlow()

    private val _collectionHistory = MutableStateFlow(loadCollectionRecords().map { it.toCollectionSummary() })
    val collectionHistory: StateFlow<List<CollectionSummary>> = _collectionHistory.asStateFlow()

    private val _combinedHistory = MutableStateFlow(buildCombinedHistory())
    val combinedHistory: StateFlow<List<HistoryEntry>> = _combinedHistory.asStateFlow()

    private val _purchaseHistory = MutableStateFlow(loadThreadRecords(KEY_PURCHASES).map { it.toThreadSummary() })
    val purchaseHistory: StateFlow<List<ThreadSummary>> = _purchaseHistory.asStateFlow()

    private val _favoriteTags = MutableStateFlow(buildFavoriteTags(loadTagRecords()))
    val favoriteTags: StateFlow<List<LocalTagRecord>> = _favoriteTags.asStateFlow()

    private val _tagHistory = MutableStateFlow(buildTagHistory(loadTagRecords()))
    val tagHistory: StateFlow<List<LocalTagRecord>> = _tagHistory.asStateFlow()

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

    @Synchronized
    fun getTagRecord(tagId: String, tagName: String, secondTagName: String = ""): LocalTagRecord? {
        val key = normalizeTagKey(tagId, tagName, secondTagName)
        val cleanName = tagName.trim()
        val cleanSecond = secondTagName.trim()
        val all = loadTagRecords()
        return all.firstOrNull { it.tagKey == key }
            ?: cleanName.takeIf { it.isNotBlank() }?.let { n ->
                all.firstOrNull {
                    it.tagName.equals(n, ignoreCase = true) &&
                        it.secondTagName.equals(cleanSecond, ignoreCase = true)
                }
            }
    }

    @Synchronized
    fun toggleTagFavorite(
        tagId: String,
        tagName: String,
        secondTagName: String = "",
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
        val key = normalizeTagKey(tagId, tagName, secondTagName)
        if (key.isBlank()) return false
        val current = loadTagRecords()
        val existing = findMatchingTagRecord(current, key, tagName, secondTagName)
        val now = System.currentTimeMillis()
        val nextFav = !(existing?.isFavorited ?: false)
        val merged = LocalTagRecord(
            tagKey = existing?.tagKey?.takeIf { it.startsWith("id:") && secondTagName.isBlank() } ?: key,
            tagId = tagId.trim().ifBlank { existing?.tagId.orEmpty() },
            tagName = tagName.trim().ifBlank { existing?.tagName.orEmpty().ifBlank { "标签 #$tagId" } },
            secondTagName = secondTagName.trim(),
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
        tagId: String,
        tagName: String,
        secondTagName: String = "",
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
        val key = normalizeTagKey(tagId, tagName, secondTagName)
        if (key.isBlank()) return
        val current = loadTagRecords()
        val existing = findMatchingTagRecord(current, key, tagName, secondTagName)
        val now = System.currentTimeMillis()
        val merged = LocalTagRecord(
            tagKey = existing?.tagKey?.takeIf { it.startsWith("id:") && secondTagName.isBlank() } ?: key,
            tagId = tagId.trim().ifBlank { existing?.tagId.orEmpty() },
            tagName = tagName.trim().ifBlank { existing?.tagName.orEmpty().ifBlank { "标签 #$tagId" } },
            secondTagName = secondTagName.trim(),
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
        tagName: String,
        secondTagName: String
    ): LocalTagRecord? {
        val cleanName = tagName.trim()
        val cleanSecond = secondTagName.trim()
        return current.firstOrNull { it.tagKey == key }
            ?: cleanName.takeIf { it.isNotBlank() }?.let { n ->
                current.firstOrNull {
                    it.tagName.equals(n, ignoreCase = true) &&
                        it.secondTagName.equals(cleanSecond, ignoreCase = true)
                }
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
        private const val KEY_TAG_RECORDS = "local_tags_v1"
        private const val MAX_VIEW_RECORDS = 300
        private const val MAX_COLLECTION_RECORDS = 200
        private const val MAX_PURCHASE_RECORDS = 200
        private const val MAX_TAG_HISTORY_RECORDS = 200

        fun normalizeTagKey(tagId: String, tagName: String, secondTagName: String = ""): String {
            val cleanSecond = secondTagName.trim().lowercase(Locale.ROOT)
            val cleanName = tagName.trim().lowercase(Locale.ROOT)
            val cleanId = tagId.trim()
            if (cleanSecond.isNotBlank()) {
                val primary = cleanName.ifBlank { "id:$cleanId" }
                return "dual:$primary|$cleanSecond"
            }
            if (cleanId.isNotBlank()) return "id:$cleanId"
            return if (cleanName.isNotBlank()) "name:$cleanName" else ""
        }
    }
}
