package com.sxsy.nativeapp.ui.screens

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
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.data.TagDetailPage
import com.sxsy.nativeapp.data.TagSummary
import com.sxsy.nativeapp.data.ThreadTag
import com.sxsy.nativeapp.ui.components.JumpToPageDialog
import com.sxsy.nativeapp.ui.components.LoadingView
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
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val hubState = vm.tagHubCache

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
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val windowInfo = rememberAdaptiveWindowInfo()

    val tagState = remember(tagId, initialTagName, initialSecondTag) {
        vm.getTagDetailState("$tagId|$initialTagName|$initialSecondTag", initialSecondTag)
    }
    val gridState = tagState.gridState

    var secondTagInput by tagState.secondTagInputState
    var activeSecondTag by tagState.activeSecondTagState
    val detail = tagState.buckets[activeSecondTag]
    var loading by remember(tagId, initialTagName, activeSecondTag) { mutableStateOf(detail == null) }
    var refreshing by remember(tagId, initialTagName) { mutableStateOf(false) }
    var loadingMore by remember(tagId, initialTagName) { mutableStateOf(false) }
    var error by remember(tagId, initialTagName) { mutableStateOf<Throwable?>(null) }
    var showJumpDialog by remember { mutableStateOf(false) }

    fun load(targetPage: Int, append: Boolean, isRefresh: Boolean = false, tag2: String = activeSecondTag) {
        scope.launch {
            val prev = tagState.buckets[tag2]
            when {
                isRefresh -> refreshing = true
                append -> loadingMore = true
                else -> loading = true
            }
            error = null
            val effectiveTag1 = if (tag2.isNotBlank()) (prev?.tagName?.ifBlank { initialTagName } ?: initialTagName) else initialTagName
            val effectiveId = if (tag2.isNotBlank()) "" else tagId
            runCatching { repo.fetchTagThreads(effectiveId, effectiveTag1, tag2, targetPage) }
                .onSuccess { res ->
                    tagState.buckets[tag2] = if (append && prev != null) {
                        val seen = prev.threads.map { it.tid }.toHashSet()
                        prev.copy(
                            threads = prev.threads + res.threads.filter { seen.add(it.tid) },
                            page = res.page,
                            totalPages = res.totalPages,
                            hasNext = res.hasNext
                        )
                    } else {
                        res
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
        if (tagState.buckets[activeSecondTag] == null) {
            load(1, append = false, tag2 = activeSecondTag)
        } else {
            loading = false
        }
    }

    val data = detail
    val page = data?.page ?: 1
    val shouldLoadMore by remember(page, data?.hasNext, loading, loadingMore) {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 5 && data?.hasNext == true && !loading && !loadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) load(page + 1, append = true)
    }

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
                        if (!data?.totalCountText.isNullOrBlank()) {
                            Text(data?.totalCountText.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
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
                                    items(data.threads, key = { "tg_${it.tid}" }) { item ->
                                        ThreadSummaryCard(
                                            item = item,
                                            onClick = { onOpenThread(item.tid) },
                                            onBoardClick = onOpenBoard,
                                            onAuthorClick = onOpenUser,
                                            onTagClick = onOpenTag
                                        )
                                    }
                                    item(key = "tg_footer", span = StaggeredGridItemSpan.FullLine) {
                                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                            when {
                                                loadingMore -> CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                                                data.hasNext -> OutlinedButton(onClick = { load(data.page + 1, append = true) }) {
                                                    Text("加载第 ${data.page + 1} 页 (共 ${data.totalPages} 页)")
                                                }
                                                else -> Text("第 ${data.page} / ${data.totalPages} 页 · 已到底部", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
