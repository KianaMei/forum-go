package com.sxsy.nativeapp.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.data.ThreadSummary
import com.sxsy.nativeapp.data.ThreadTag
import com.sxsy.nativeapp.ui.components.LoadingView
import com.sxsy.nativeapp.ui.components.PaginationBar
import com.sxsy.nativeapp.ui.components.StateErrorView
import com.sxsy.nativeapp.ui.components.ThreadSummaryCard
import com.sxsy.nativeapp.ui.state.MainTabViewModel
import com.sxsy.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import kotlinx.coroutines.launch

private data class SearchOrderOption(val key: String, val label: String)

private val SEARCH_ORDERS = listOf(
    SearchOrderOption("dateline", "最新发布"),
    SearchOrderOption("replies", "最多回复"),
    SearchOrderOption("views", "最多浏览")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    vm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenThread: (tid: String) -> Unit,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenTagHub: () -> Unit,
    onOpenTag: (tag: ThreadTag) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit,
    onOpenHubSearch: () -> Unit = {}
) {
    val repo = SxsyApp.instance.repository
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val windowInfo = rememberAdaptiveWindowInfo()
    val searchState = vm.searchCache

    var query by searchState.queryState
    var selectedOrder by searchState.selectedOrderState
    var searchId by searchState.searchIdState
    var results by searchState.resultsState
    var noticeMessage by searchState.noticeMessageState
    var page by searchState.pageState
    var totalPages by searchState.totalPagesState
    var hasNext by searchState.hasNextState
    var searched by searchState.searchedState
    val gridState = searchState.gridState
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }

    fun executeSearch(targetPage: Int, append: Boolean, reuseSearchId: Boolean = append) {
        val q = query.trim()
        if (q.isEmpty()) return
        keyboard?.hide()
        scope.launch {
            val isPageSwitch = !append && reuseSearchId && results.isNotEmpty()
            if (append || isPageSwitch) loadingMore = true else loading = true
            error = null
            noticeMessage = null
            searched = true
            val effectiveSearchId = if (reuseSearchId) searchId else ""
            runCatching { repo.searchThreads(q, targetPage, effectiveSearchId, selectedOrder) }
                .onSuccess { res ->
                    searchId = res.searchId
                    page = res.page
                    totalPages = res.totalPages
                    hasNext = res.hasNext
                    noticeMessage = res.noticeMessage
                    results = if (append) {
                        val existing = results.map { it.tid }.toHashSet()
                        results + res.items.filter { existing.add(it.tid) }
                    } else {
                        res.items
                    }
                    if (!append) {
                        gridState.scrollToItem(0)
                    }
                }
                .onFailure {
                    if (!append && results.isEmpty()) error = it
                }
            loading = false
            loadingMore = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text("全站搜索", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = onOpenHubSearch) {
                        Icon(Icons.Outlined.Hub, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("跨站搜")
                    }
                    TextButton(onClick = onOpenTagHub) {
                        Icon(Icons.Outlined.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("标签找书")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 780.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text("输入小说名、关键词或作者") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "清空")
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { executeSearch(1, append = false, reuseSearchId = false) }),
                        shape = RoundedCornerShape(999.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { executeSearch(1, append = false, reuseSearchId = false) },
                        enabled = query.isNotBlank(),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        Text("搜索")
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    SEARCH_ORDERS.forEach { opt ->
                        FilterChip(
                            selected = selectedOrder == opt.key,
                            onClick = {
                                selectedOrder = opt.key
                                if (query.isNotBlank() && searched) {
                                    executeSearch(1, append = false, reuseSearchId = searchId.isNotBlank())
                                }
                            },
                            label = { Text(opt.label) }
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> LoadingView("正在搜索尚香书苑...")
                    error != null -> StateErrorView(
                        error = error,
                        onRetry = { executeSearch(1, append = false, reuseSearchId = false) },
                        onOpenSettings = onOpenSettings,
                        onOpenCloudflare = onOpenCloudflare
                    )

                    !searched -> {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "输入关键词原生检索全站主题，或前往标签广场组合筛选",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(onClick = onOpenTagHub) {
                                    Icon(Icons.Outlined.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("打开标签广场 · 双标签找书")
                                }
                            }
                        }
                    }

                    results.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = noticeMessage ?: "未找到与「$query」匹配的主题",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    else -> {
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(windowInfo.feedColumns),
                            state = gridState,
                            contentPadding = PaddingValues(horizontal = windowInfo.horizontalPadding, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(windowInfo.gridSpacing),
                            verticalItemSpacing = windowInfo.gridSpacing,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(items = results, key = { "sr_${it.tid}" }) { item ->
                                ThreadSummaryCard(
                                    item = item,
                                    onClick = { onOpenThread(item.tid) },
                                    onBoardClick = onOpenBoard,
                                    onAuthorClick = onOpenUser,
                                    onTagClick = onOpenTag
                                )
                            }

                            item(key = "search_more", span = StaggeredGridItemSpan.FullLine) {
                                PaginationBar(
                                    page = page,
                                    totalPages = totalPages,
                                    hasNext = hasNext,
                                    loading = loadingMore,
                                    isExpanded = windowInfo.isExpanded,
                                    onPrev = {
                                        executeSearch(
                                            targetPage = (page - 1).coerceAtLeast(1),
                                            append = false,
                                            reuseSearchId = searchId.isNotBlank()
                                        )
                                    },
                                    onNext = {
                                        executeSearch(
                                            targetPage = page + 1,
                                            append = false,
                                            reuseSearchId = searchId.isNotBlank()
                                        )
                                    },
                                    onJumpPage = { target ->
                                        executeSearch(
                                            targetPage = target,
                                            append = false,
                                            reuseSearchId = searchId.isNotBlank()
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
