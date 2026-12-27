package com.sxsy.nativeapp.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.core.HistoryStore
import com.sxsy.nativeapp.core.LocalTagRecord
import com.sxsy.nativeapp.data.TagDetailPage
import com.sxsy.nativeapp.data.TagSummary
import com.sxsy.nativeapp.data.ThreadTag
import com.sxsy.nativeapp.ui.components.JumpToPageDialog
import com.sxsy.nativeapp.ui.components.LoadingView
import com.sxsy.nativeapp.ui.components.PaginationBar
import com.sxsy.nativeapp.ui.components.StateErrorView
import com.sxsy.nativeapp.ui.components.ThreadSummaryCard
import com.sxsy.nativeapp.ui.state.MainTabViewModel
import com.sxsy.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TagHubScreen(
    vm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenTag: (tagId: String, tagName1: String, tagName2: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val repo = SxsyApp.instance.repository
    val historyStore = SxsyApp.instance.historyStore
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val hubState = vm.tagHubCache
    val favoriteTags by historyStore.favoriteTags.collectAsState()
    val tagHistory by historyStore.tagHistory.collectAsState()

    var tags by hubState.tagsState
    var loaded by hubState.loadedState
    var loading by remember { mutableStateOf(!hubState.loadedState.value) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }

    var tag1 by hubState.tag1State
    var tag2 by hubState.tag2State

    fun load(isRefresh: Boolean = false) {
        scope.launch {
            if (isRefresh) refreshing = true else loading = true
            error = null
            runCatching { repo.fetchHotTags() }
                .onSuccess {
                    tags = it
                    loaded = true
                }
                .onFailure { if (tags.isEmpty()) error = it }
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(Unit) {
        if (!loaded || tags.isEmpty()) {
            load()
        } else {
            loading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("标签广场 · 双标签找书", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { load(isRefresh = true) }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                loading && tags.isEmpty() -> LoadingView("正在加载热门标签...")
                error != null && tags.isEmpty() -> StateErrorView(
                    error = error,
                    onRetry = { load() },
                    onOpenSettings = onOpenSettings,
                    onOpenCloudflare = onOpenCloudflare
                )

                else -> {
                    PullToRefreshBox(isRefreshing = refreshing, onRefresh = { load(true) }) {
                        LazyColumn(
                            state = hubState.listState,
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item(key = "dual_tag_box") {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = "多标签交集筛选（同时包含两个标签）",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            OutlinedTextField(
                                                value = tag1,
                                                onValueChange = { tag1 = it },
                                                singleLine = true,
                                                placeholder = { Text("标签 1 (如 后宫)") },
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            OutlinedTextField(
                                                value = tag2,
                                                onValueChange = { tag2 = it },
                                                singleLine = true,
                                                placeholder = { Text("标签 2 (可选)") },
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                                keyboardActions = KeyboardActions(onSearch = {
                                                    if (tag1.isNotBlank()) {
                                                        keyboard?.hide()
                                                        onOpenTag("", tag1.trim(), tag2.trim())
                                                    }
                                                }),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Button(
                                            onClick = {
                                                keyboard?.hide()
                                                onOpenTag("", tag1.trim(), tag2.trim())
                                            },
                                            enabled = tag1.isNotBlank(),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(if (tag2.isNotBlank()) "筛选同时包含「$tag1」+「$tag2」" else "检索标签「${tag1.ifBlank { "..." }}」")
                                        }
                                    }
                                }
                            }

                            if (favoriteTags.isNotEmpty()) {
                                item(key = "local_fav_tags_header") {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "本地收藏标签 (${favoriteTags.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                items(favoriteTags, key = { "hub_fav_${it.tagKey}" }) { rec ->
                                    SxsyLocalTagBookmarkCard(
                                        record = rec,
                                        visitTimeText = historyStore.formatTagVisitTime(rec.lastVisitedAtMs),
                                        showFavoriteToggle = false,
                                        onClick = { onOpenTag(rec.tagId, rec.tagName, rec.secondTagName) },
                                        onRemove = {
                                            historyStore.removeTagFavorite(rec.tagKey)
                                            Toast.makeText(context, "已取消收藏标签 #${rec.tagName}", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            }

                            if (tagHistory.isNotEmpty()) {
                                item(key = "local_hist_tags_header") {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "最近浏览标签 (${tagHistory.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                items(tagHistory.take(8), key = { "hub_hist_${it.tagKey}" }) { rec ->
                                    SxsyLocalTagBookmarkCard(
                                        record = rec,
                                        visitTimeText = historyStore.formatTagVisitTime(rec.lastVisitedAtMs),
                                        showFavoriteToggle = true,
                                        onClick = { onOpenTag(rec.tagId, rec.tagName, rec.secondTagName) },
                                        onToggleFavorite = {
                                            val nowFav = historyStore.toggleTagFavorite(
                                                tagId = rec.tagId,
                                                tagName = rec.tagName,
                                                secondTagName = rec.secondTagName,
                                                currentPage = rec.lastPage,
                                                serverPage = rec.lastServerPage,
                                                totalPages = rec.totalPages,
                                                newestFirst = rec.newestFirst,
                                                scrollIndex = rec.scrollIndex,
                                                scrollOffset = rec.scrollOffset,
                                                anchorTid = rec.lastAnchorTid,
                                                anchorTitle = rec.lastAnchorTitle,
                                                itemPosition = rec.lastItemPosition,
                                                pageItemCount = rec.pageItemCount
                                            )
                                            Toast.makeText(
                                                context,
                                                if (nowFav) "已收藏标签 #${rec.tagName}" else "已取消收藏标签 #${rec.tagName}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        onRemove = { historyStore.removeTagHistory(rec.tagKey) }
                                    )
                                }
                            }

                            item(key = "hot_tags_cloud") {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Outlined.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("全站热门标签 (${tags.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            tags.forEach { t ->
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .clickable { onOpenTag(t.id, t.name, "") }
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                    ) {
                                                        Text(
                                                            text = "#${t.name}",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        if (t.count.isNotBlank()) {
                                                            Spacer(modifier = Modifier.width(5.dp))
                                                            Text(
                                                                text = t.count,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagDetailScreen(
    tagId: String,
    initialTagName: String,
    initialSecondTag: String = "",
    vm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenThread: (tid: String) -> Unit,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenTag: (tag: ThreadTag) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val repo = SxsyApp.instance.repository
    val historyStore = SxsyApp.instance.historyStore
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val windowInfo = rememberAdaptiveWindowInfo()
    val favoriteTags by historyStore.favoriteTags.collectAsState()

    val tagState = remember(tagId, initialTagName, initialSecondTag) {
        vm.getTagDetailState("$tagId|$initialTagName|$initialSecondTag", initialSecondTag)
    }
    val gridState = tagState.gridState

    var secondTagInput by tagState.secondTagInputState
    var activeSecondTag by tagState.activeSecondTagState
    var newestFirst by tagState.newestFirstState
    var resumedBanner by tagState.resumedBannerState
    var lastAnchorTid by tagState.lastAnchorTidState

    val detail = tagState.buckets[activeSecondTag]
    var loading by remember(tagId, initialTagName, activeSecondTag) { mutableStateOf(detail == null) }
    var refreshing by remember(tagId, initialTagName) { mutableStateOf(false) }
    var loadingMore by remember(tagId, initialTagName) { mutableStateOf(false) }
    var error by remember(tagId, initialTagName) { mutableStateOf<Throwable?>(null) }
    var showJumpDialog by remember { mutableStateOf(false) }

    val resolvedPrimaryName = detail?.tagName?.ifBlank { initialTagName } ?: initialTagName
    val currentTagKey = remember(tagId, resolvedPrimaryName, activeSecondTag) {
        HistoryStore.normalizeTagKey(
            tagId = if (activeSecondTag.isBlank()) tagId else "",
            tagName = resolvedPrimaryName,
            secondTagName = activeSecondTag
        )
    }
    val isFavorited = remember(favoriteTags, currentTagKey, resolvedPrimaryName, activeSecondTag) {
        favoriteTags.any {
            it.tagKey == currentTagKey ||
                (resolvedPrimaryName.isNotBlank() &&
                    it.tagName.equals(resolvedPrimaryName, ignoreCase = true) &&
                    it.secondTagName.equals(activeSecondTag.trim(), ignoreCase = true))
        }
    }

    fun persistProgress(
        pageObj: TagDetailPage,
        tag2: String = activeSecondTag,
        overrideIndex: Int? = null,
        overrideOffset: Int? = null,
        overrideTid: String? = null,
        overrideTitle: String? = null
    ) {
        val threads = pageObj.threads
        val rawIdx = overrideIndex ?: gridState.firstVisibleItemIndex
        val safeIdx = if (threads.isNotEmpty()) rawIdx.coerceIn(0, threads.lastIndex) else 0
        val safeOffset = overrideOffset ?: gridState.firstVisibleItemScrollOffset.coerceAtLeast(0)
        val anchor = threads.getOrNull(safeIdx)
        val tidToSave = overrideTid?.takeIf { it.isNotBlank() } ?: anchor?.tid.orEmpty()
        val titleToSave = overrideTitle?.takeIf { it.isNotBlank() } ?: anchor?.title.orEmpty()
        historyStore.recordTagProgress(
            tagId = if (tag2.isBlank()) pageObj.tagId.ifBlank { tagId } else "",
            tagName = pageObj.tagName.ifBlank { initialTagName },
            secondTagName = tag2,
            page = pageObj.page,
            serverPage = pageObj.serverPage,
            totalPages = pageObj.totalPages,
            newestFirst = pageObj.newestFirst,
            scrollIndex = safeIdx,
            scrollOffset = safeOffset,
            anchorTid = tidToSave,
            anchorTitle = titleToSave,
            itemPosition = if (threads.isNotEmpty()) safeIdx + 1 else 0,
            pageItemCount = threads.size
        )
    }

    fun load(
        targetPage: Int,
        append: Boolean,
        isRefresh: Boolean = false,
        tag2: String = activeSecondTag,
        orderNewestFirst: Boolean = newestFirst,
        explicitServerPage: Int = 0,
        restoreScrollIndex: Int = -1,
        restoreScrollOffset: Int = 0,
        restoreAnchorTid: String = "",
        restoreBannerNote: String? = null
    ) {
        scope.launch {
            val prev = tagState.buckets[tag2]
            val isPageSwitch = !isRefresh && !append && prev != null && prev.threads.isNotEmpty()
            when {
                isRefresh -> refreshing = true
                append || isPageSwitch -> loadingMore = true
                else -> loading = true
            }
            error = null
            val effectiveTag1 = if (tag2.isNotBlank()) (prev?.tagName?.ifBlank { initialTagName } ?: initialTagName) else initialTagName
            val effectiveId = if (tag2.isNotBlank()) "" else tagId
            val knownTotal = if (isRefresh || targetPage <= 1 || explicitServerPage > 0) 0 else (tagState.serverTotalPagesMap[tag2] ?: 0)
            val knownAsc = if (isRefresh) null else tagState.serverAscendingMap[tag2]
            runCatching {
                repo.fetchTagThreads(
                    tagId = effectiveId,
                    tagName1 = effectiveTag1,
                    tagName2 = tag2,
                    page = targetPage,
                    newestFirst = orderNewestFirst,
                    knownServerTotalPages = knownTotal,
                    knownServerIsAscending = knownAsc,
                    explicitServerPage = explicitServerPage
                )
            }
                .onSuccess { res ->
                    tagState.serverTotalPagesMap[tag2] = res.totalPages
                    tagState.serverAscendingMap[tag2] = res.serverIsAscending
                    val updatedPage = if (append && prev != null) {
                        val seen = prev.threads.map { it.tid }.toHashSet()
                        prev.copy(
                            threads = prev.threads + res.threads.filter { seen.add(it.tid) },
                            page = res.page,
                            totalPages = res.totalPages,
                            hasNext = res.hasNext,
                            serverPage = res.serverPage,
                            newestFirst = res.newestFirst,
                            serverIsAscending = res.serverIsAscending
                        )
                    } else {
                        res
                    }
                    tagState.buckets[tag2] = updatedPage
                    if (!append) {
                        val anchorMatchIdx = if (restoreAnchorTid.isNotBlank()) {
                            updatedPage.threads.indexOfFirst { it.tid == restoreAnchorTid }
                        } else -1
                        val targetScrollIdx = when {
                            anchorMatchIdx >= 0 -> anchorMatchIdx
                            restoreScrollIndex >= 0 && updatedPage.threads.isNotEmpty() -> restoreScrollIndex.coerceIn(0, updatedPage.threads.lastIndex)
                            else -> 0
                        }
                        val targetScrollOffset = if (anchorMatchIdx >= 0) 0 else restoreScrollOffset.coerceAtLeast(0)
                        gridState.scrollToItem(targetScrollIdx, targetScrollOffset)
                        if (restoreBannerNote != null) {
                            resumedBanner = buildString {
                                append("已续看：第 ${updatedPage.page} / ${updatedPage.totalPages} 页")
                                if (targetScrollIdx > 0 || anchorMatchIdx >= 0) {
                                    append(" · 第 ${targetScrollIdx + 1} 条")
                                }
                                if (restoreBannerNote.isNotBlank()) {
                                    append("（$restoreBannerNote）")
                                }
                            }
                        } else {
                            resumedBanner = null
                        }
                        persistProgress(
                            pageObj = updatedPage,
                            tag2 = tag2,
                            overrideIndex = targetScrollIdx,
                            overrideOffset = targetScrollOffset,
                            overrideTid = updatedPage.threads.getOrNull(targetScrollIdx)?.tid.orEmpty(),
                            overrideTitle = updatedPage.threads.getOrNull(targetScrollIdx)?.title.orEmpty()
                        )
                    }
                }
                .onFailure {
                    if (!append && prev == null) error = it
                }
            loading = false
            refreshing = false
            loadingMore = false
        }
    }

    LaunchedEffect(tagId, initialTagName, activeSecondTag) {
        val initKey = "$tagId|$initialTagName|$activeSecondTag"
        if (tagState.buckets[activeSecondTag] == null || tagState.initializedKeys[initKey] != true) {
            tagState.initializedKeys[initKey] = true
            val saved = historyStore.getTagRecord(
                tagId = if (activeSecondTag.isBlank()) tagId else "",
                tagName = initialTagName,
                secondTagName = activeSecondTag
            )
            if (saved != null) {
                newestFirst = saved.newestFirst
                lastAnchorTid = saved.lastAnchorTid
                val hasProgress = saved.lastPage > 1 || saved.scrollIndex > 0 || saved.lastAnchorTid.isNotBlank()
                if (hasProgress) {
                    load(
                        targetPage = saved.lastPage,
                        append = false,
                        tag2 = activeSecondTag,
                        orderNewestFirst = saved.newestFirst,
                        explicitServerPage = saved.lastServerPage,
                        restoreScrollIndex = saved.scrollIndex,
                        restoreScrollOffset = saved.scrollOffset,
                        restoreAnchorTid = saved.lastAnchorTid,
                        restoreBannerNote = saved.lastAnchorTitle.take(18)
                    )
                } else {
                    load(1, append = false, tag2 = activeSecondTag, orderNewestFirst = saved.newestFirst)
                }
            } else {
                newestFirst = true
                load(1, append = false, tag2 = activeSecondTag, orderNewestFirst = true)
            }
        } else {
            loading = false
        }
    }

    LaunchedEffect(gridState, detail, activeSecondTag) {
        val cur = detail ?: return@LaunchedEffect
        snapshotFlow { gridState.isScrollInProgress }
            .collect { scrolling ->
                if (!scrolling && !loading && !loadingMore && cur.threads.isNotEmpty()) {
                    persistProgress(cur, tag2 = activeSecondTag)
                }
            }
    }

    DisposableEffect(tagId, initialTagName, activeSecondTag) {
        onDispose {
            tagState.buckets[activeSecondTag]?.takeIf { it.threads.isNotEmpty() }?.let { cur ->
                persistProgress(cur, tag2 = activeSecondTag)
            }
        }
    }

    val data = detail

    if (showJumpDialog && data != null) {
        JumpToPageDialog(
            currentPage = data.page,
            totalPages = data.totalPages,
            onDismiss = { showJumpDialog = false },
            onJump = { target ->
                showJumpDialog = false
                load(target, append = false)
            }
        )
    }

    val headerLabel = buildString {
        append("#${data?.tagName?.ifBlank { initialTagName } ?: initialTagName.ifBlank { "标签" }}")
        if (activeSecondTag.isNotBlank()) append(" + #$activeSecondTag")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(headerLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        val sub = buildList {
                            data?.let { add("第 ${it.page} / ${it.totalPages} 页") }
                            add(if (newestFirst) "最新优先" else "最早优先")
                            if (!data?.totalCountText.isNullOrBlank()) add(data!!.totalCountText)
                        }.joinToString(" · ")
                        if (sub.isNotBlank()) {
                            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val cur = data
                            val idx = gridState.firstVisibleItemIndex.coerceAtLeast(0)
                            val anchor = cur?.threads?.getOrNull(idx)
                            val nowFav = historyStore.toggleTagFavorite(
                                tagId = if (activeSecondTag.isBlank()) (cur?.tagId?.ifBlank { tagId } ?: tagId) else "",
                                tagName = resolvedPrimaryName,
                                secondTagName = activeSecondTag,
                                currentPage = cur?.page ?: 1,
                                serverPage = cur?.serverPage ?: 1,
                                totalPages = cur?.totalPages ?: 1,
                                newestFirst = newestFirst,
                                scrollIndex = idx,
                                scrollOffset = gridState.firstVisibleItemScrollOffset.coerceAtLeast(0),
                                anchorTid = anchor?.tid.orEmpty(),
                                anchorTitle = anchor?.title.orEmpty(),
                                itemPosition = if (cur != null && cur.threads.isNotEmpty()) idx + 1 else 0,
                                pageItemCount = cur?.threads?.size ?: 0
                            )
                            Toast.makeText(
                                context,
                                if (nowFav) "已本地收藏标签 $headerLabel" else "已取消收藏标签 $headerLabel",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    ) {
                        Icon(
                            imageVector = if (isFavorited) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (isFavorited) "取消收藏标签" else "收藏标签",
                            tint = if (isFavorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (data != null && data.totalPages > 1) {
                        TextButton(onClick = { showJumpDialog = true }) {
                            Text("${data.page}/${data.totalPages}页")
                        }
                    }
                    IconButton(onClick = { load(1, append = false, isRefresh = true) }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Dual-tag AND filter bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = windowInfo.horizontalPadding, vertical = 6.dp)
            ) {
                OutlinedTextField(
                    value = secondTagInput,
                    onValueChange = { secondTagInput = it },
                    singleLine = true,
                    placeholder = { Text("叠加第二个标签（交集筛选）") },
                    trailingIcon = {
                        if (secondTagInput.isNotEmpty() || activeSecondTag.isNotEmpty()) {
                            IconButton(onClick = {
                                secondTagInput = ""
                                activeSecondTag = ""
                            }) {
                                Icon(Icons.Outlined.Close, contentDescription = "清除叠加")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        keyboard?.hide()
                        activeSecondTag = secondTagInput.trim()
                    }),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        keyboard?.hide()
                        activeSecondTag = secondTagInput.trim()
                    },
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text("叠加")
                }
            }

            // Sort order & quick reset bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = windowInfo.horizontalPadding, vertical = 2.dp)
            ) {
                FilterChip(
                    selected = newestFirst,
                    onClick = {
                        if (!newestFirst && !loadingMore) {
                            newestFirst = true
                            resumedBanner = null
                            load(1, append = false, orderNewestFirst = true)
                        }
                    },
                    label = { Text("最新优先") }
                )
                FilterChip(
                    selected = !newestFirst,
                    onClick = {
                        if (newestFirst && !loadingMore) {
                            newestFirst = false
                            resumedBanner = null
                            load(1, append = false, orderNewestFirst = false)
                        }
                    },
                    label = { Text("最早优先") }
                )
                Spacer(modifier = Modifier.weight(1f))
                if (data != null && data.page > 1) {
                    TextButton(
                        enabled = !loading && !loadingMore,
                        onClick = {
                            resumedBanner = null
                            load(1, append = false, orderNewestFirst = newestFirst)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("回第1页", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (!resumedBanner.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = windowInfo.horizontalPadding, vertical = 3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Text(
                            text = resumedBanner.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                resumedBanner = null
                                load(1, append = false, orderNewestFirst = newestFirst)
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text("从头看", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(
                            onClick = { resumedBanner = null },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "关闭提示",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            if (loadingMore) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && data == null -> LoadingView("正在检索标签主题...")
                    error != null && data == null -> StateErrorView(
                        error = error,
                        onRetry = { load(1, append = false) },
                        onOpenSettings = onOpenSettings,
                        onOpenCloudflare = onOpenCloudflare
                    )

                    data != null -> {
                        if (data.threads.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("没有同时满足条件的主题", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            PullToRefreshBox(isRefreshing = refreshing, onRefresh = { load(1, append = false, isRefresh = true) }) {
                                LazyVerticalStaggeredGrid(
                                    columns = StaggeredGridCells.Fixed(windowInfo.feedColumns),
                                    state = gridState,
                                    contentPadding = PaddingValues(horizontal = windowInfo.horizontalPadding, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(windowInfo.gridSpacing),
                                    verticalItemSpacing = windowInfo.gridSpacing,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    itemsIndexed(data.threads, key = { _, it -> "tg_${it.tid}" }) { idx, item ->
                                        val isLastViewed = lastAnchorTid.isNotBlank() && item.tid == lastAnchorTid
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            ThreadSummaryCard(
                                                item = item,
                                                onClick = {
                                                    lastAnchorTid = item.tid
                                                    persistProgress(
                                                        pageObj = data,
                                                        tag2 = activeSecondTag,
                                                        overrideIndex = idx,
                                                        overrideOffset = 0,
                                                        overrideTid = item.tid,
                                                        overrideTitle = item.title
                                                    )
                                                    onOpenThread(item.tid)
                                                },
                                                onBoardClick = onOpenBoard,
                                                onAuthorClick = onOpenUser,
                                                onTagClick = onOpenTag
                                            )
                                            if (isLastViewed) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(8.dp)
                                                ) {
                                                    Text(
                                                        text = "上次看到",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    item(key = "tg_footer", span = StaggeredGridItemSpan.FullLine) {
                                        PaginationBar(
                                            page = data.page,
                                            totalPages = data.totalPages,
                                            hasNext = data.hasNext,
                                            loading = loadingMore,
                                            isExpanded = windowInfo.isExpanded,
                                            onPrev = { load((data.page - 1).coerceAtLeast(1), append = false) },
                                            onNext = { load(data.page + 1, append = false) },
                                            onJumpPage = { target -> load(target, append = false) }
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

@Composable
fun SxsyLocalTagBookmarkCard(
    record: LocalTagRecord,
    visitTimeText: String,
    showFavoriteToggle: Boolean = false,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null
) {
    val label = buildString {
        append("#${record.tagName}")
        if (record.secondTagName.isNotBlank()) append(" + #${record.secondTagName}")
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(13.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            0.5.dp,
            if (record.isFavorited) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.LocalOffer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                    ) {
                        Text(
                            text = if (record.newestFirst) "最新优先" else "最早优先",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                val progressText = buildString {
                    append("已读至 第 ${record.lastPage} / ${maxOf(record.totalPages, record.lastPage)} 页")
                    if (record.lastItemPosition > 0) {
                        append(" · 第 ${record.lastItemPosition} 条")
                    }
                    if (visitTimeText.isNotBlank()) {
                        append(" · $visitTimeText")
                    }
                }
                Text(
                    text = progressText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (record.lastAnchorTitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "上次看到：${record.lastAnchorTitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (showFavoriteToggle && onToggleFavorite != null) {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (record.isFavorited) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (record.isFavorited) "取消收藏" else "收藏标签",
                        tint = if (record.isFavorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (onRemove != null) {
                IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (showFavoriteToggle) Icons.Outlined.Close else Icons.Outlined.DeleteOutline,
                        contentDescription = if (showFavoriteToggle) "删除记录" else "取消收藏",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}
