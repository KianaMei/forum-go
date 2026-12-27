package com.sxsy.nativeapp.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.data.ThreadTag
import com.sxsy.nativeapp.ui.components.JumpToPageDialog
import com.sxsy.nativeapp.ui.components.LoadingView
import com.sxsy.nativeapp.ui.components.StateErrorView
import com.sxsy.nativeapp.ui.components.ThreadSummaryCard
import com.sxsy.nativeapp.ui.components.TonalCircleIconButton
import com.sxsy.nativeapp.ui.state.BoardThreadsCache
import com.sxsy.nativeapp.ui.state.MainTabViewModel
import com.sxsy.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumDisplayScreen(
    fid: String,
    initialTitle: String,
    vm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenThread: (tid: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenTag: (tag: ThreadTag) -> Unit,
    onOpenNewThread: (fid: String, name: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val context = LocalContext.current
    val repo = SxsyApp.instance.repository
    val scope = rememberCoroutineScope()
    val cached = vm.boardThreadsMap[fid]
    var boardTitle by remember(fid, cached?.boardName) {
        mutableStateOf(cached?.boardName.orEmpty().ifBlank { initialTitle.ifBlank { "版块 #$fid" } })
    }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpTargetPage by remember { mutableIntStateOf(0) }
    var favoritingBoard by remember { mutableStateOf(false) }

    if (showJumpDialog && cached != null && cached.totalPages > 1) {
        JumpToPageDialog(
            currentPage = cached.page,
            totalPages = cached.totalPages,
            onDismiss = { showJumpDialog = false },
            onJump = { p ->
                showJumpDialog = false
                jumpTargetPage = p
            }
        )
    }

    val statsLine = remember(cached?.todayCount, cached?.totalThreadsCount, cached?.boardRank) {
        listOf(
            if (!cached?.todayCount.isNullOrBlank()) "今日 ${cached?.todayCount}" else "",
            if (!cached?.totalThreadsCount.isNullOrBlank()) "主题 ${cached?.totalThreadsCount}" else "",
            if (!cached?.boardRank.isNullOrBlank()) "排名 #${cached?.boardRank}" else ""
        ).filter { it.isNotBlank() }.joinToString(" · ")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = boardTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (statsLine.isNotBlank()) {
                            Text(
                                text = statsLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (cached != null && cached.totalPages > 1) {
                        TextButton(onClick = { showJumpDialog = true }) {
                            Text("${cached.page}/${cached.totalPages}页")
                        }
                    }
                    IconButton(
                        enabled = !favoritingBoard && !cached?.formHash.isNullOrBlank(),
                        onClick = {
                            val fh = cached?.formHash.orEmpty()
                            if (fh.isBlank()) return@IconButton
                            favoritingBoard = true
                            scope.launch {
                                val res = repo.favoriteForum(fid, fh)
                                favoritingBoard = false
                                if (res.success) vm.favoriteForumsLoaded = false
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = "收藏版块")
                    }
                    IconButton(onClick = { onOpenNewThread(fid, boardTitle) }) {
                        Icon(Icons.Outlined.Create, contentDescription = "发帖")
                    }
                    IconButton(onClick = { refreshTrigger++ }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ForumDisplayContent(
                fid = fid,
                initialTitle = initialTitle,
                vm = vm,
                showEmbeddedHeader = false,
                refreshTrigger = refreshTrigger,
                jumpToPageRequest = jumpTargetPage,
                onJumpHandled = { jumpTargetPage = 0 },
                onTitleResolved = { boardTitle = it },
                onOpenThread = onOpenThread,
                onOpenUser = onOpenUser,
                onOpenTag = onOpenTag,
                onOpenNewThread = onOpenNewThread,
                onOpenSettings = onOpenSettings,
                onOpenCloudflare = onOpenCloudflare
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumDisplayContent(
    fid: String,
    initialTitle: String,
    vm: MainTabViewModel,
    showEmbeddedHeader: Boolean,
    refreshTrigger: Int = 0,
    jumpToPageRequest: Int = 0,
    onJumpHandled: () -> Unit = {},
    onTitleResolved: ((String) -> Unit)? = null,
    onOpenThread: (tid: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenTag: (tag: ThreadTag) -> Unit,
    onOpenNewThread: (fid: String, name: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val context = LocalContext.current
    val repo = SxsyApp.instance.repository
    val scope = rememberCoroutineScope()
    val windowInfo = rememberAdaptiveWindowInfo()
    val shieldVerifiedTick by SxsyApp.instance.shieldCoordinator.verifiedTick.collectAsState()
    val initialShieldTick = remember(fid) { shieldVerifiedTick }

    val cache = vm.boardThreadsMap[fid] ?: BoardThreadsCache(boardName = initialTitle.ifBlank { "版块 #$fid" })
    val gridState = vm.getBoardGridState(fid)

    var loading by remember(fid) { mutableStateOf(false) }
    var refreshing by remember(fid) { mutableStateOf(false) }
    var loadingMore by remember(fid) { mutableStateOf(false) }
    var error by remember(fid) { mutableStateOf<Throwable?>(null) }
    var rulesExpanded by remember(fid) { mutableStateOf(false) }
    var showEmbeddedJump by remember { mutableStateOf(false) }

    fun load(
        page: Int,
        append: Boolean,
        isRefresh: Boolean = false,
        filterUrl: String = cache.activeFilterUrl
    ) {
        scope.launch {
            if (isRefresh) refreshing = true
            else if (append) loadingMore = true
            else loading = true
            error = null

            runCatching { repo.fetchForumDisplay(fid, page, filterUrl) }
                .onSuccess { res ->
                    val resolvedName = res.boardName.ifBlank { cache.boardName }
                    onTitleResolved?.invoke(resolvedName)
                    val prev = vm.boardThreadsMap[fid]
                    val merged = if (append && prev != null) {
                        val existing = prev.threads.map { it.tid.ifBlank { it.externalUrl } }.toHashSet()
                        prev.threads + res.threads.filter { !it.isPinned && existing.add(it.tid.ifBlank { it.externalUrl }) }
                    } else {
                        res.threads
                    }
                    vm.putBoardThreads(
                        fid = fid,
                        cache = BoardThreadsCache(
                            boardName = resolvedName,
                            todayCount = res.todayCount.ifBlank { prev?.todayCount.orEmpty() },
                            totalThreadsCount = res.totalThreadsCount.ifBlank { prev?.totalThreadsCount.orEmpty() },
                            boardRank = res.boardRank.ifBlank { prev?.boardRank.orEmpty() },
                            favoriteCountText = res.favoriteCountText.ifBlank { prev?.favoriteCountText.orEmpty() },
                            formHash = res.formHash.ifBlank { prev?.formHash.orEmpty() },
                            forumRules = res.forumRules.ifBlank { prev?.forumRules.orEmpty() },
                            sortOptions = res.sortOptions.ifEmpty { prev?.sortOptions.orEmpty() },
                            typeOptions = res.typeOptions.ifEmpty { prev?.typeOptions.orEmpty() },
                            rewardOptions = res.rewardOptions.ifEmpty { prev?.rewardOptions.orEmpty() },
                            activeFilterUrl = filterUrl,
                            threads = merged,
                            page = res.page,
                            totalPages = res.totalPages,
                            hasNext = res.hasNext,
                            loaded = true
                        )
                    )
                    if (!append) {
                        gridState.scrollToItem(0)
                    }
                }
                .onFailure {
                    if (!append && cache.threads.isEmpty()) error = it
                }

            loading = false
            refreshing = false
            loadingMore = false
        }
    }

    LaunchedEffect(fid) {
        if (vm.boardThreadsMap[fid]?.loaded != true) {
            load(page = 1, append = false, filterUrl = "")
        } else {
            onTitleResolved?.invoke(vm.boardThreadsMap[fid]?.boardName.orEmpty())
        }
    }

    LaunchedEffect(shieldVerifiedTick) {
        if (shieldVerifiedTick > initialShieldTick && (error != null || cache.threads.isEmpty())) {
            load(page = 1, append = false, isRefresh = cache.threads.isNotEmpty())
        }
    }

    LaunchedEffect(refreshTrigger) {
        if (refreshTrigger > 0) {
            load(page = 1, append = false, isRefresh = true)
        }
    }

    LaunchedEffect(jumpToPageRequest) {
        if (jumpToPageRequest > 0) {
            load(page = jumpToPageRequest, append = false)
            onJumpHandled()
        }
    }

    val shouldLoadMore by remember(fid, cache.page, cache.hasNext, loading, loadingMore) {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 5 && cache.hasNext && !loading && !loadingMore
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            load(page = cache.page + 1, append = true)
        }
    }

    if (showEmbeddedJump && cache.totalPages > 1) {
        JumpToPageDialog(
            currentPage = cache.page,
            totalPages = cache.totalPages,
            onDismiss = { showEmbeddedJump = false },
            onJump = { p ->
                showEmbeddedJump = false
                load(page = p, append = false)
            }
        )
    }

    val cols = when {
        !showEmbeddedHeader -> windowInfo.feedColumns
        windowInfo.widthDp >= 820 -> 2
        else -> 1
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (showEmbeddedHeader) {
            Surface(color = MaterialTheme.colorScheme.background) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cache.boardName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOf(
                            if (cache.todayCount.isNotBlank()) "今日 ${cache.todayCount}" else "",
                            if (cache.totalThreadsCount.isNotBlank()) "主题 ${cache.totalThreadsCount}" else ""
                        ).filter { it.isNotBlank() }.joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (cache.totalPages > 1) {
                        TextButton(onClick = { showEmbeddedJump = true }) {
                            Text("${cache.page}/${cache.totalPages}页")
                        }
                    }
                    TonalCircleIconButton(
                        icon = Icons.Outlined.BookmarkAdd,
                        contentDescription = "收藏版块",
                        size = 36.dp,
                        iconSize = 18.dp,
                        onClick = {
                            if (cache.formHash.isNotBlank()) {
                                scope.launch {
                                    val res = repo.favoriteForum(fid, cache.formHash)
                                    if (res.success) vm.favoriteForumsLoaded = false
                                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                    TonalCircleIconButton(
                        icon = Icons.Outlined.Create,
                        contentDescription = "发帖",
                        size = 36.dp,
                        iconSize = 18.dp,
                        onClick = { onOpenNewThread(fid, cache.boardName) }
                    )
                    TonalCircleIconButton(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = "刷新",
                        size = 36.dp,
                        iconSize = 18.dp,
                        onClick = { load(1, append = false, isRefresh = true) }
                    )
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
        }

        // Row 1: Sort + Reward filter bar
        val combinedFilters = remember(cache.sortOptions, cache.rewardOptions) {
            cache.sortOptions + cache.rewardOptions
        }
        if (combinedFilters.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = windowInfo.horizontalPadding, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(combinedFilters, key = { "srt_${it.url}" }) { opt ->
                    val selected = if (cache.activeFilterUrl.isNotBlank()) {
                        cache.activeFilterUrl == opt.url
                    } else {
                        opt.isActive
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { load(page = 1, append = false, isRefresh = true, filterUrl = opt.url) },
                        label = { Text(opt.label) }
                    )
                }
            }
        }

        // Row 2: Genre / Topic type filter bar (.dhnavs_box: 纯爱/伦理/NTR被绿/短篇/加料...)
        if (cache.typeOptions.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = windowInfo.horizontalPadding, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(cache.typeOptions, key = { "typ_${it.url}" }) { opt ->
                    val selected = if (cache.activeFilterUrl.isNotBlank()) {
                        cache.activeFilterUrl == opt.url
                    } else {
                        opt.isActive
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { load(page = 1, append = false, isRefresh = true, filterUrl = opt.url) },
                        label = { Text(opt.label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when {
                loading && cache.threads.isEmpty() -> LoadingView("正在加载 ${cache.boardName}...")
                error != null && cache.threads.isEmpty() -> StateErrorView(
                    error = error,
                    onRetry = { load(page = 1, append = false) },
                    onOpenSettings = onOpenSettings,
                    onOpenCloudflare = onOpenCloudflare
                )

                else -> {
                    PullToRefreshBox(
                        isRefreshing = refreshing,
                        onRefresh = { load(page = 1, append = false, isRefresh = true) }
                    ) {
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(cols),
                            state = gridState,
                            contentPadding = PaddingValues(
                                horizontal = windowInfo.horizontalPadding,
                                vertical = 8.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(windowInfo.gridSpacing),
                            verticalItemSpacing = windowInfo.gridSpacing,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (cache.forumRules.isNotBlank()) {
                                item(key = "forum_rules", span = StaggeredGridItemSpan.FullLine) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { rulesExpanded = !rulesExpanded }
                                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                                            ) {
                                                Icon(
                                                    Icons.Outlined.Info,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "本版规则",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = if (rulesExpanded) "收起" else "展开",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Icon(
                                                    imageVector = if (rulesExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            AnimatedVisibility(visible = rulesExpanded) {
                                                Column {
                                                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                                                    Text(
                                                        text = cache.forumRules,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            items(
                                items = cache.threads,
                                key = { "${fid}_${it.isPinned}_${it.tid.ifBlank { it.externalUrl }}" },
                                contentType = { if (it.isPinned) "pinned_thread" else "thread_card" },
                                span = { item ->
                                    if (item.isPinned) StaggeredGridItemSpan.FullLine else StaggeredGridItemSpan.SingleLane
                                }
                            ) { item ->
                                ThreadSummaryCard(
                                    item = item,
                                    onClick = {
                                        if (item.tid.isNotBlank()) {
                                            onOpenThread(item.tid)
                                        } else {
                                            Toast.makeText(context, "该条目为外部推广链接，已拦截网页跳转", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onAuthorClick = onOpenUser,
                                    onCategoryClick = { url -> load(page = 1, append = false, isRefresh = true, filterUrl = url) },
                                    onTagClick = onOpenTag
                                )
                            }

                            item(key = "board_footer", span = StaggeredGridItemSpan.FullLine) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    when {
                                        loadingMore -> CircularProgressIndicator(
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(24.dp)
                                        )

                                        cache.hasNext -> OutlinedButton(onClick = { load(cache.page + 1, append = true) }) {
                                            Text("加载第 ${cache.page + 1} 页 (共 ${cache.totalPages} 页)")
                                        }

                                        else -> Text(
                                            text = "已到底部 · 第 ${cache.page} / ${cache.totalPages} 页",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
