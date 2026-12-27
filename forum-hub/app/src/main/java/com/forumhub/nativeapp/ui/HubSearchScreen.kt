package com.forumhub.nativeapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chunman.nativeapp.ui.components.PaginationBar
import com.forumhub.core.HubDeepLink
import com.forumhub.core.HubOnlineSearchSiteOutcome
import com.forumhub.core.HubSearchItem
import com.forumhub.nativeapp.SiteRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubSearchScreen(
    onClose: () -> Unit,
    onOpenResult: (siteId: String, accountId: String, deepLink: HubDeepLink) -> Unit,
    onJumpToSite: (siteId: String) -> Unit
) {
    BackHandler(onBack = onClose)

    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var selectedModeTab by remember { mutableIntStateOf(0) } // 0 = 跨站在线聚合, 1 = 本地离线秒搜
    var query by remember { mutableStateOf("") }
    var selectedSiteFilter by remember { mutableStateOf("all") }

    // Online state
    val onlineListState = rememberLazyListState()
    var onlineLoading by remember { mutableStateOf(false) }
    var onlineLoadingMore by remember { mutableStateOf(false) }
    var onlinePage by remember { mutableIntStateOf(1) }
    var onlineTotalPages by remember { mutableIntStateOf(1) }
    var onlineSearched by remember { mutableStateOf(false) }
    var onlineOutcomes by remember { mutableStateOf<List<HubOnlineSearchSiteOutcome>>(emptyList()) }
    var onlineItems by remember { mutableStateOf<List<HubSearchItem>>(emptyList()) }

    // Local state
    var localSourceFilter by remember { mutableStateOf("all") }
    var includeAllAccounts by remember { mutableStateOf(false) }
    var localItems by remember { mutableStateOf<List<HubSearchItem>>(emptyList()) }
    var localLoading by remember { mutableStateOf(false) }

    fun runOnlineSearch(targetPage: Int, append: Boolean, keepCurrentWhilePaging: Boolean = false) {
        val q = query.trim()
        if (q.isEmpty()) return
        keyboard?.hide()
        scope.launch {
            val safeTarget = targetPage.coerceAtLeast(1)
            if (append || (keepCurrentWhilePaging && onlineItems.isNotEmpty())) {
                onlineLoadingMore = true
            } else {
                onlineLoading = true
            }
            onlineSearched = true
            val targets = SiteRegistry.modules.filter {
                selectedSiteFilter == "all" || it.siteId == selectedSiteFilter
            }
            val outcomes = coroutineScope {
                targets.map { site ->
                    async { site.searchOnline(q, safeTarget) }
                }.awaitAll()
            }
            onlineOutcomes = outcomes
            onlinePage = safeTarget
            val maxReportedPages = outcomes.maxOfOrNull { it.totalPages } ?: 1
            val anyNext = outcomes.any { it.hasNext }
            onlineTotalPages = maxOf(
                maxReportedPages,
                if (anyNext) safeTarget + 1 else safeTarget,
                1
            )

            // Interleave results across sites so all sites surface near top
            val interleaved = ArrayList<HubSearchItem>()
            val maxSize = outcomes.maxOfOrNull { it.items.size } ?: 0
            for (i in 0 until maxSize) {
                for (o in outcomes) {
                    if (i < o.items.size) interleaved.add(o.items[i])
                }
            }
            onlineItems = if (append) {
                val existing = onlineItems.map { it.stableKey }.toHashSet()
                onlineItems + interleaved.filter { existing.add(it.stableKey) }
            } else {
                interleaved
            }
            if (!append) {
                onlineListState.scrollToItem(0)
            }

            onlineLoading = false
            onlineLoadingMore = false
        }
    }

    LaunchedEffect(selectedModeTab, query, selectedSiteFilter, localSourceFilter, includeAllAccounts) {
        if (selectedModeTab != 1) return@LaunchedEffect
        localLoading = true
        val snapshot = withContext(Dispatchers.IO) {
            val targets = SiteRegistry.modules.filter {
                selectedSiteFilter == "all" || it.siteId == selectedSiteFilter
            }
            targets.flatMap { site ->
                site.searchLocal(query, includeAllAccounts)
            }.filter { item ->
                localSourceFilter == "all" || item.sourceTag == localSourceFilter
            }.sortedByDescending { it.timestampMs }
        }
        localItems = snapshot
        localLoading = false
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = {
                    Text(
                        text = "跨站聚合与本地搜索",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
            ) {
                TabRow(selectedTabIndex = selectedModeTab) {
                    Tab(
                        selected = selectedModeTab == 0,
                        onClick = { selectedModeTab = 0 },
                        icon = { Icon(Icons.Outlined.Cloud, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        text = { Text("跨站在线聚合") }
                    )
                    Tab(
                        selected = selectedModeTab == 1,
                        onClick = { selectedModeTab = 1 },
                        icon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        text = { Text("本地离线秒搜") }
                    )
                }

                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = {
                                Text(
                                    if (selectedModeTab == 0) "输入关键词同时搜索多个站点..."
                                    else "即时筛选全站浏览足迹 / 已购 / 本地缓存..."
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "清空")
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (selectedModeTab == 0) runOnlineSearch(1, false) else keyboard?.hide()
                                }
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        if (selectedModeTab == 0) {
                            Button(
                                enabled = query.isNotBlank() && !onlineLoading,
                                onClick = { runOnlineSearch(1, false) },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                Text("搜索")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Site filter chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = selectedSiteFilter == "all",
                            onClick = { selectedSiteFilter = "all" },
                            label = { Text("全部站点 (${SiteRegistry.modules.size})") }
                        )
                        SiteRegistry.modules.forEach { site ->
                            FilterChip(
                                selected = selectedSiteFilter == site.siteId,
                                onClick = { selectedSiteFilter = site.siteId },
                                label = { Text(site.displayName) }
                            )
                        }
                    }

                    if (selectedModeTab == 1) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            listOf(
                                "all" to "全部来源",
                                "已购记录" to "已购",
                                "浏览足迹" to "足迹",
                                "淘帖足迹" to "淘帖",
                                "本地缓存" to "本地缓存",
                                "收藏缓存" to "收藏"
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = localSourceFilter == key,
                                    onClick = { localSourceFilter = key },
                                    label = { Text(label) }
                                )
                            }
                            FilterChip(
                                selected = includeAllAccounts,
                                onClick = { includeAllAccounts = !includeAllAccounts },
                                label = { Text(if (includeAllAccounts) "范围: 全账号" else "范围: 当前账号") }
                            )
                        }
                    }
                }

                if (selectedModeTab == 0) {
                    // Online cross-site status strip
                    if (onlineOutcomes.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            onlineOutcomes.forEach { outcome ->
                                val accent = Color(outcome.siteAccentArgb)
                                val hasErr = !outcome.errorMessage.isNullOrBlank()
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (hasErr) {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                    } else {
                                        accent.copy(alpha = 0.14f)
                                    },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = hasErr) { onJumpToSite(outcome.siteId) }
                                ) {
                                    Text(
                                        text = if (hasErr) {
                                            "${outcome.siteName}: ${outcome.errorMessage}（点此前往）"
                                        } else {
                                            "${outcome.siteName} (${outcome.accountLabel}): ${outcome.items.size} 条"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hasErr) MaterialTheme.colorScheme.onErrorContainer else accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    when {
                        onlineLoading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator()
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("正在并发检索各站点...", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        !onlineSearched -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "输入关键词后将使用各站点当前隔离身份并发搜索\n点击结果将自动切换站点并直达帖子",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        onlineItems.isEmpty() -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "未找到匹配帖子（可检查上方各站登录或过盾状态）",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        else -> {
                            val canLoadMore = onlineOutcomes.any { it.hasNext }
                            val hasKnownTotal = onlineOutcomes.any { it.totalPages > 1 }
                            LazyColumn(
                                state = onlineListState,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(onlineItems, key = { it.stableKey }) { item ->
                                    HubSearchResultCard(
                                        item = item,
                                        onClick = {
                                            val link = if (item.ctid.isNotBlank()) {
                                                HubDeepLink.OpenCollection(item.ctid, item.title)
                                            } else {
                                                HubDeepLink.OpenThread(item.tid)
                                            }
                                            onOpenResult(item.siteId, item.accountId, link)
                                        }
                                    )
                                }
                                item(key = "online_pagination") {
                                    PaginationBar(
                                        page = onlinePage,
                                        totalPages = onlineTotalPages,
                                        hasNext = canLoadMore,
                                        loading = onlineLoadingMore,
                                        knownTotal = hasKnownTotal || !canLoadMore,
                                        onPrev = {
                                            runOnlineSearch(
                                                targetPage = (onlinePage - 1).coerceAtLeast(1),
                                                append = false,
                                                keepCurrentWhilePaging = true
                                            )
                                        },
                                        onNext = {
                                            runOnlineSearch(
                                                targetPage = onlinePage + 1,
                                                append = false,
                                                keepCurrentWhilePaging = true
                                            )
                                        },
                                        onJumpPage = { target ->
                                            runOnlineSearch(
                                                targetPage = target,
                                                append = false,
                                                keepCurrentWhilePaging = true
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Local instant offline search
                    if (localLoading) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else if (localItems.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (query.isBlank()) "暂无本地浏览足迹或缓存记录" else "本地记录中未匹配到「$query」",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item(key = "local_count") {
                                Text(
                                    text = "本地共命中 ${localItems.size} 条记录（离线瞬搜，零网络请求）",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            items(localItems, key = { it.stableKey }) { item ->
                                HubSearchResultCard(
                                    item = item,
                                    onClick = {
                                        val link = if (item.ctid.isNotBlank()) {
                                            HubDeepLink.OpenCollection(item.ctid, item.title)
                                        } else {
                                            HubDeepLink.OpenThread(item.tid)
                                        }
                                        onOpenResult(item.siteId, item.accountId, link)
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

@Composable
private fun HubSearchResultCard(
    item: HubSearchItem,
    onClick: () -> Unit
) {
    val accent = Color(item.siteAccentArgb)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = item.siteName,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (item.sourceTag.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = item.sourceTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (item.boardName.isNotBlank()) {
                    Text(
                        text = item.boardName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (item.accountLabel.isNotBlank() && item.isLocal) {
                    Text(
                        text = item.accountLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (item.excerpt.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.excerpt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val metaParts = buildList {
                if (item.authorName.isNotBlank()) add(item.authorName)
                if (item.repliesText.isNotBlank()) add("${item.repliesText}评")
                if (item.viewsText.isNotBlank()) add("${item.viewsText}阅")
                if (item.timeText.isNotBlank()) add(item.timeText)
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
