package com.chunman.nativeapp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chunman.nativeapp.ChunmanApp
import com.chunman.nativeapp.ui.components.LoadingView
import com.chunman.nativeapp.ui.components.StateErrorView
import com.chunman.nativeapp.ui.components.ThreadSummaryCard
import com.chunman.nativeapp.ui.components.TonalCircleIconButton
import com.chunman.nativeapp.ui.state.BoardThreadsCache
import com.chunman.nativeapp.ui.state.MainTabViewModel
import com.chunman.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumDisplayScreen(
    fid: String,
    initialTitle: String,
    vm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenThread: (tid: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit = {}
) {
    val cachedName = vm.boardThreadsMap[fid]?.boardName.orEmpty()
    var boardTitle by remember(fid, cachedName) {
        mutableStateOf(cachedName.ifBlank { initialTitle.ifBlank { "板块 #$fid" } })
    }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = boardTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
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
                onTitleResolved = { boardTitle = it },
                onOpenThread = onOpenThread,
                onOpenSettings = onOpenSettings,
                onOpenShieldVerify = onOpenShieldVerify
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
    onTitleResolved: ((String) -> Unit)? = null,
    onOpenThread: (tid: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit = {}
) {
    val repo = ChunmanApp.instance.repository
    val settingsStore = ChunmanApp.instance.settingsStore
    val scope = rememberCoroutineScope()
    val windowInfo = rememberAdaptiveWindowInfo()
    val shieldVerifiedTick by ChunmanApp.instance.shieldCoordinator.verifiedTick.collectAsState()
    val initialShieldTick = remember(fid) { shieldVerifiedTick }

    val cache = vm.boardThreadsMap[fid] ?: BoardThreadsCache(boardName = initialTitle.ifBlank { "板块 #$fid" })
    val gridState = vm.getBoardGridState(fid)

    var loading by remember(fid) { mutableStateOf(false) }
    var refreshing by remember(fid) { mutableStateOf(false) }
    var loadingMore by remember(fid) { mutableStateOf(false) }
    var error by remember(fid) { mutableStateOf<Throwable?>(null) }

    fun load(page: Int, append: Boolean, isRefresh: Boolean = false) {
        scope.launch {
            if (isRefresh) refreshing = true
            else if (append) loadingMore = true
            else loading = true
            error = null

            runCatching { repo.fetchForumDisplay(fid, page) }
                .onSuccess { res ->
                    val resolvedName = res.boardName.ifBlank { cache.boardName }
                    onTitleResolved?.invoke(resolvedName)
                    val prev = vm.boardThreadsMap[fid]
                    val merged = if (append && prev != null) {
                        val existing = prev.threads.map { it.tid }.toHashSet()
                        prev.threads + res.threads.filter { !it.isPinned && existing.add(it.tid) }
                    } else {
                        res.threads
                    }
                    vm.putBoardThreads(
                        fid = fid,
                        cache = BoardThreadsCache(
                            boardName = resolvedName,
                            threads = merged,
                            page = res.page,
                            totalPages = res.totalPages,
                            hasNext = res.hasNext,
                            loaded = true
                        )
                    )
                    if (!append && isRefresh) {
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

    // Only fetch on first visit when not cached!
    LaunchedEffect(fid) {
        if (vm.boardThreadsMap[fid]?.loaded != true) {
            load(page = 1, append = false)
        } else {
            onTitleResolved?.invoke(vm.boardThreadsMap[fid]?.boardName.orEmpty())
        }
    }

    // Explicit refresh icon tap
    LaunchedEffect(refreshTrigger) {
        if (refreshTrigger > 0) {
            load(page = 1, append = false, isRefresh = true)
        }
    }

    LaunchedEffect(shieldVerifiedTick) {
        if (shieldVerifiedTick > initialShieldTick && (error != null || cache.threads.isEmpty())) {
            load(page = 1, append = false, isRefresh = cache.threads.isNotEmpty())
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
                    Text(
                        text = cache.boardName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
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

        Box(modifier = Modifier.weight(1f)) {
            when {
                loading && cache.threads.isEmpty() -> LoadingView("正在加载 ${cache.boardName}...")
                error != null && cache.threads.isEmpty() -> StateErrorView(
                    error = error,
                    onRetry = { load(page = 1, append = false) },
                    onOpenSettings = onOpenSettings,
                    onOpenShieldVerify = { url ->
                        onOpenShieldVerify(url.ifBlank { "${settingsStore.activeBaseUrl()}/forum.php?mod=forumdisplay&fid=$fid&mobile=2" })
                    }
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
                            items(
                                items = cache.threads,
                                key = { "${fid}_${it.isPinned}_${it.tid}" },
                                contentType = { if (it.isPinned) "pinned_thread" else "thread_card" },
                                span = { item ->
                                    if (item.isPinned) StaggeredGridItemSpan.FullLine else StaggeredGridItemSpan.SingleLane
                                }
                            ) { item ->
                                ThreadSummaryCard(
                                    item = item,
                                    onClick = { onOpenThread(item.tid) }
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
