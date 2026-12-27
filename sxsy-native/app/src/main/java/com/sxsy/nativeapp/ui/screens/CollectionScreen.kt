package com.sxsy.nativeapp.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.data.CollectionComment
import com.sxsy.nativeapp.data.CollectionDetailPage
import com.sxsy.nativeapp.data.CollectionFollower
import com.sxsy.nativeapp.data.CollectionPlazaOrder
import com.sxsy.nativeapp.data.CollectionSummary
import com.sxsy.nativeapp.data.CollectionTab
import com.sxsy.nativeapp.data.ThreadSummary
import com.sxsy.nativeapp.data.ThreadTag
import com.sxsy.nativeapp.ui.components.JumpToPageDialog
import com.sxsy.nativeapp.ui.components.LoadingView
import com.sxsy.nativeapp.ui.components.StatItem
import com.sxsy.nativeapp.ui.components.StateErrorView
import com.sxsy.nativeapp.ui.components.ThreadSummaryCard
import com.sxsy.nativeapp.ui.components.UserAvatar
import com.sxsy.nativeapp.ui.state.CollectionBucketCache
import com.sxsy.nativeapp.ui.state.MainTabViewModel
import com.sxsy.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import kotlinx.coroutines.launch

private val MY_COLLECTION_FILTERS = listOf(
    "all" to "全部",
    "mysubscribe" to "我订阅的",
    "mycreate" to "我创建的",
    "myteam" to "我参与的"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionScreen(
    vm: MainTabViewModel,
    onOpenCollection: (ctid: String, name: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val context = LocalContext.current
    val repo = SxsyApp.instance.repository
    val scope = rememberCoroutineScope()
    val windowInfo = rememberAdaptiveWindowInfo()

    val tabIndex = vm.collectionTabIndex.coerceIn(0, CollectionTab.entries.lastIndex)
    val tab = CollectionTab.entries[tabIndex]
    val plazaOrder = vm.collectionPlazaOrder
    val bucketKey = vm.collectionBucketKey(tabIndex, plazaOrder)
    val bucket = vm.collectionBuckets[bucketKey] ?: CollectionBucketCache()
    val gridState = vm.getCollectionGridState(bucketKey)

    var showCreateDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }
    var newTags by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(tabIndex, plazaOrder) {
        vm.ensureCollectionLoaded(tabIndex, plazaOrder)
    }

    val displayedItems = remember(tab, bucket.items, vm.myCollectionFilter) {
        if (tab == CollectionTab.MY && vm.myCollectionFilter != "all") {
            bucket.items.filter { it.myCategory == vm.myCollectionFilter }
        } else {
            bucket.items
        }
    }

    val shouldLoadMore by remember(bucketKey, bucket.page, bucket.hasNext, vm.collectionLoading, vm.collectionLoadingMore) {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 5 && bucket.hasNext && !vm.collectionLoading && !vm.collectionLoadingMore
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            vm.loadCollections(tabIndex = tabIndex, order = plazaOrder, page = bucket.page + 1, append = true)
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { if (!creating) showCreateDialog = false },
            title = { Text("新建淘专辑") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        singleLine = true,
                        label = { Text("专辑名称") },
                        placeholder = { Text("例如：精品完结书单") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newDesc,
                        onValueChange = { newDesc = it },
                        minLines = 2,
                        maxLines = 4,
                        label = { Text("专辑简介") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newTags,
                        onValueChange = { newTags = it },
                        singleLine = true,
                        label = { Text("标签（空格分隔，可选）") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !creating && newTitle.trim().isNotEmpty(),
                    onClick = {
                        creating = true
                        scope.launch {
                            val res = repo.createCollection(newTitle.trim(), newDesc.trim(), newTags.trim())
                            creating = false
                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            if (res.success) {
                                showCreateDialog = false
                                newTitle = ""
                                newDesc = ""
                                newTags = ""
                                vm.invalidateMyCollections()
                                vm.collectionTabIndex = CollectionTab.MY.ordinal
                            }
                        }
                    }
                ) {
                    Text(if (creating) "创建中..." else "创建专辑")
                }
            },
            dismissButton = {
                TextButton(enabled = !creating, onClick = { showCreateDialog = false }) { Text("取消") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = windowInfo.horizontalPadding + 4.dp, vertical = 6.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.weight(1f)
            ) {
                CollectionTab.entries.forEachIndexed { idx, t ->
                    val selected = tabIndex == idx
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { vm.collectionTabIndex = idx }
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                    ) {
                        Text(
                            text = t.label,
                            fontSize = if (selected) 17.5.sp else 14.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(if (selected) 20.dp else 0.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
            TextButton(
                onClick = { showCreateDialog = true },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text("新建", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Sub-filter strip: Plaza sort order OR My-collections category filter
        if (tab == CollectionTab.ALL) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = windowInfo.horizontalPadding, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(CollectionPlazaOrder.entries, key = { it.name }) { ord ->
                    FilterChip(
                        selected = plazaOrder == ord,
                        onClick = { vm.collectionPlazaOrder = ord },
                        label = { Text(ord.label) }
                    )
                }
            }
        } else if (tab == CollectionTab.MY) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = windowInfo.horizontalPadding, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(MY_COLLECTION_FILTERS, key = { it.first }) { (key, label) ->
                    val count = if (key == "all") bucket.items.size else bucket.items.count { it.myCategory == key }
                    FilterChip(
                        selected = vm.myCollectionFilter == key,
                        onClick = { vm.myCollectionFilter = key },
                        label = { Text(if (count > 0) "$label ($count)" else label) }
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        )

        Box(modifier = Modifier.weight(1f)) {
            when {
                vm.collectionLoading && bucket.items.isEmpty() -> LoadingView("正在加载${tab.label}...")
                vm.collectionError != null && bucket.items.isEmpty() -> StateErrorView(
                    error = vm.collectionError,
                    onRetry = { vm.loadCollections(tabIndex = tabIndex, order = plazaOrder, page = 1, append = false) },
                    onOpenSettings = onOpenSettings,
                    onOpenCloudflare = onOpenCloudflare
                )

                bucket.loaded && displayedItems.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (tab == CollectionTab.MY && vm.myCollectionFilter == "mysubscribe") {
                                    "您还没有订阅任何淘专辑，可在「推荐专辑」或「淘专辑广场」点进任意专辑订阅收藏"
                                } else {
                                    "暂无${tab.label}内容"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (tab == CollectionTab.MY) {
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(onClick = { vm.collectionTabIndex = CollectionTab.ALL.ordinal }) {
                                    Text("去淘专辑广场逛逛")
                                }
                            }
                        }
                    }
                }

                else -> {
                    PullToRefreshBox(
                        isRefreshing = vm.collectionRefreshing,
                        onRefresh = {
                            vm.loadCollections(tabIndex = tabIndex, order = plazaOrder, page = 1, append = false, isRefresh = true)
                        }
                    ) {
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(windowInfo.feedColumns),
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
                                items = displayedItems,
                                key = { "${bucketKey}_${it.ctid}" },
                                contentType = { "collection_card" }
                            ) { item ->
                                CollectionCard(
                                    item = item,
                                    showCategoryBadge = tab == CollectionTab.MY,
                                    onClick = { onOpenCollection(item.ctid, item.name) },
                                    onAuthorClick = { uid, name -> onOpenUser(uid, name) }
                                )
                            }

                            item(key = "col_footer", span = StaggeredGridItemSpan.FullLine) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        vm.collectionLoadingMore -> CircularProgressIndicator(
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(24.dp)
                                        )

                                        bucket.hasNext -> OutlinedButton(
                                            onClick = { vm.loadCollections(tabIndex, plazaOrder, bucket.page + 1, append = true) }
                                        ) {
                                            Text("加载第 ${bucket.page + 1} 页 (共 ${bucket.totalPages} 页)")
                                        }

                                        displayedItems.isNotEmpty() -> Text(
                                            text = "已到底部 · 第 ${bucket.page} / ${bucket.totalPages} 页",
                                            style = MaterialTheme.typography.bodySmall,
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

private val CollectionCardShape = RoundedCornerShape(14.dp)
private val CollectionBadgeShape = RoundedCornerShape(5.dp)

@Composable
fun CollectionCard(
    item: CollectionSummary,
    showCategoryBadge: Boolean = false,
    onClick: () -> Unit,
    onAuthorClick: ((uid: String, name: String) -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CollectionCardShape)
            .background(cs.surface, CollectionCardShape)
            .border(0.5.dp, cs.outlineVariant.copy(alpha = 0.65f), CollectionCardShape)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .let { base ->
                        if (item.authorUid.isNotBlank() && onAuthorClick != null) {
                            base.clickable { onAuthorClick(item.authorUid, item.authorName) }
                        } else base
                    }
            ) {
                UserAvatar(url = item.authorAvatar, name = item.authorName, size = 24.dp)
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = item.authorName,
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showCategoryBadge && item.myCategory.isNotBlank()) {
                val badgeLabel = when (item.myCategory) {
                    "mysubscribe" -> "已订阅"
                    "mycreate" -> "我创建"
                    "myteam" -> "我参与"
                    else -> ""
                }
                if (badgeLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary,
                        modifier = Modifier
                            .background(cs.primaryContainer, CollectionBadgeShape)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            if (item.timeText.isNotBlank()) {
                Text(
                    text = item.timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.titleMedium,
            color = cs.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (item.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (item.threadCount.isNotBlank()) {
                StatItem(Icons.Outlined.CollectionsBookmark, "${item.threadCount} 帖")
            }
            if (item.followCount.isNotBlank()) {
                StatItem(Icons.Outlined.BookmarkBorder, "${item.followCount} 订阅")
            }
            if (item.commentCount.isNotBlank()) {
                StatItem(Icons.Outlined.ChatBubbleOutline, item.commentCount)
            }
            if (item.ratingText.isNotBlank()) {
                Text(
                    text = item.ratingText,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.tertiary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionDetailScreen(
    ctid: String,
    initialTitle: String,
    vm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenThread: (tid: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenTag: (tag: ThreadTag) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val context = LocalContext.current
    val repo = SxsyApp.instance.repository
    val historyStore = SxsyApp.instance.historyStore
    val scope = rememberCoroutineScope()
    val windowInfo = rememberAdaptiveWindowInfo()
    val colState = remember(ctid) { vm.getCollectionDetailState(ctid) }
    val gridState = colState.gridState

    var detail by colState.detailState
    var threads by colState.threadsState
    var page by colState.pageState
    var totalPages by colState.totalPagesState
    var hasNext by colState.hasNextState
    var loading by remember(ctid) { mutableStateOf(colState.detailState.value == null) }
    var refreshing by remember(ctid) { mutableStateOf(false) }
    var loadingMore by remember(ctid) { mutableStateOf(false) }
    var error by remember(ctid) { mutableStateOf<Throwable?>(null) }

    var isSubscribed by colState.isSubscribedState
    var togglingSub by remember(ctid) { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }

    // 0: threads, 1: comments & rating, 2: followers
    var subTab by colState.subTabState
    var comments by colState.commentsState
    var commentsLoading by remember(ctid) { mutableStateOf(false) }
    var commentsLoaded by colState.commentsLoadedState
    var followers by colState.followersState
    var followersLoading by remember(ctid) { mutableStateOf(false) }
    var followersLoaded by colState.followersLoadedState

    var commentDraft by remember(ctid) { mutableStateOf("") }
    var rateScore by remember(ctid) { mutableIntStateOf(5) }
    var submittingComment by remember(ctid) { mutableStateOf(false) }

    fun load(targetPage: Int, append: Boolean, isRefresh: Boolean = false) {
        scope.launch {
            when {
                isRefresh -> refreshing = true
                append -> loadingMore = true
                else -> loading = true
            }
            error = null
            runCatching { repo.fetchCollectionDetail(ctid, targetPage) }
                .onSuccess { res ->
                    detail = res
                    isSubscribed = res.isSubscribed
                    page = res.page
                    totalPages = res.totalPages
                    hasNext = res.hasNext
                    threads = if (append) {
                        val seen = threads.map { it.tid }.toHashSet()
                        threads + res.threads.filter { seen.add(it.tid) }
                    } else {
                        res.threads
                    }
                    // Record browsing history for 淘专辑 so it shows up in 我的 -> 足迹
                    historyStore.recordCollectionView(res, res.page)
                }
                .onFailure {
                    if (!append && threads.isEmpty()) error = it
                }
            loading = false
            refreshing = false
            loadingMore = false
        }
    }

    fun loadComments() {
        scope.launch {
            commentsLoading = true
            runCatching { repo.fetchCollectionComments(ctid) }
                .onSuccess {
                    comments = it
                    commentsLoaded = true
                }
            commentsLoading = false
        }
    }

    fun loadFollowers() {
        scope.launch {
            followersLoading = true
            runCatching { repo.fetchCollectionFollowers(ctid) }
                .onSuccess {
                    followers = it
                    followersLoaded = true
                }
            followersLoading = false
        }
    }

    fun handleToggleSubscribe() {
        val d = detail ?: return
        if (togglingSub) return
        togglingSub = true
        scope.launch {
            val res = repo.toggleCollectionFollow(
                ctid = ctid,
                formHash = d.formHash,
                currentlySubscribed = isSubscribed,
                customUrl = d.followActionUrl
            )
            togglingSub = false
            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
            if (res.success) {
                val nowSub = res.isFavorited
                isSubscribed = nowSub
                val curFollow = d.followCount.toIntOrNull()
                val nextFollow = if (curFollow != null) {
                    (curFollow + if (nowSub) 1 else -1).coerceAtLeast(0).toString()
                } else d.followCount
                detail = d.copy(
                    isSubscribed = nowSub,
                    followCount = nextFollow,
                    followActionUrl = ""
                )
                vm.invalidateMyCollections()
            }
        }
    }

    LaunchedEffect(ctid) {
        if (detail == null) {
            load(1, append = false)
        } else {
            loading = false
        }
    }

    LaunchedEffect(subTab) {
        if (subTab == 1 && !commentsLoaded) loadComments()
        if (subTab == 2 && !followersLoaded) loadFollowers()
    }

    val shouldLoadMore by remember(subTab, page, hasNext, loading, loadingMore) {
        derivedStateOf {
            if (subTab != 0) return@derivedStateOf false
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 5 && hasNext && !loading && !loadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) load(page + 1, append = true)
    }

    if (showJumpDialog && totalPages > 1) {
        JumpToPageDialog(
            currentPage = page,
            totalPages = totalPages,
            onDismiss = { showJumpDialog = false },
            onJump = { target ->
                showJumpDialog = false
                load(target, append = false)
            }
        )
    }

    val resolvedTitle = detail?.name?.ifBlank { initialTitle } ?: initialTitle.ifBlank { "淘专辑 #$ctid" }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = resolvedTitle,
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
                    if (subTab == 0 && totalPages > 1) {
                        TextButton(onClick = { showJumpDialog = true }) {
                            Text("$page/${totalPages}页")
                        }
                    }
                    IconButton(onClick = {
                        when (subTab) {
                            0 -> load(1, append = false, isRefresh = true)
                            1 -> loadComments()
                            2 -> loadFollowers()
                        }
                    }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (detail != null) {
                val d = detail!!
                val heroGradient = Brush.horizontalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.surface
                    )
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = windowInfo.horizontalPadding, vertical = 6.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(heroGradient)
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = d.name.ifBlank { resolvedTitle },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (d.creatorName.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "创建人：${d.creatorName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(enabled = d.creatorUid.isNotBlank()) {
                                                onOpenUser(d.creatorUid, d.creatorName)
                                            }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            if (isSubscribed) {
                                OutlinedButton(
                                    onClick = ::handleToggleSubscribe,
                                    enabled = !togglingSub,
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    if (togglingSub) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                                    } else {
                                        Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("已订阅")
                                    }
                                }
                            } else {
                                Button(
                                    onClick = ::handleToggleSubscribe,
                                    enabled = !togglingSub,
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    if (togglingSub) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    } else {
                                        Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("订阅专辑")
                                    }
                                }
                            }
                        }

                        if (d.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = d.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (d.threadCount.isNotBlank()) StatItem(Icons.Outlined.CollectionsBookmark, "${d.threadCount} 帖")
                            if (d.commentCount.isNotBlank()) StatItem(Icons.Outlined.ChatBubbleOutline, "${d.commentCount} 评")
                            if (d.followCount.isNotBlank()) StatItem(Icons.Outlined.PeopleOutline, "${d.followCount} 订阅")
                            if (d.ratingText.isNotBlank()) {
                                Text(d.ratingText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                    }
                }

                // 3 Native sub-tabs: Threads / Comments / Followers
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = windowInfo.horizontalPadding, vertical = 4.dp)
                ) {
                    FilterChip(
                        selected = subTab == 0,
                        onClick = { subTab = 0 },
                        label = { Text("专辑帖子${if (d.threadCount.isNotBlank()) " (${d.threadCount})" else ""}") }
                    )
                    FilterChip(
                        selected = subTab == 1,
                        onClick = { subTab = 1 },
                        label = { Text("评论评分${if (d.commentCount.isNotBlank()) " (${d.commentCount})" else ""}") }
                    )
                    FilterChip(
                        selected = subTab == 2,
                        onClick = { subTab = 2 },
                        label = { Text("订阅用户${if (d.followCount.isNotBlank()) " (${d.followCount})" else ""}") }
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && detail == null -> LoadingView("正在加载专辑书单...")
                    error != null && detail == null -> StateErrorView(
                        error = error,
                        onRetry = { load(1, append = false) },
                        onOpenSettings = onOpenSettings,
                        onOpenCloudflare = onOpenCloudflare
                    )

                    subTab == 0 -> {
                        PullToRefreshBox(
                            isRefreshing = refreshing,
                            onRefresh = { load(1, append = false, isRefresh = true) }
                        ) {
                            LazyVerticalStaggeredGrid(
                                columns = StaggeredGridCells.Fixed(windowInfo.feedColumns),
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
                                    items = threads,
                                    key = { "ct_${ctid}_${it.tid}" },
                                    contentType = { "thread_card" }
                                ) { item ->
                                    ThreadSummaryCard(
                                        item = item,
                                        onClick = { if (item.tid.isNotBlank()) onOpenThread(item.tid) },
                                        onAuthorClick = onOpenUser,
                                        onTagClick = onOpenTag
                                    )
                                }
                                item(key = "ct_footer", span = StaggeredGridItemSpan.FullLine) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when {
                                            loadingMore -> CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                                            hasNext -> OutlinedButton(onClick = { load(page + 1, append = true) }) {
                                                Text("加载第 ${page + 1} 页 (共 $totalPages 页)")
                                            }
                                            else -> Text(
                                                text = "共 $totalPages 页 · 已到底部",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    subTab == 1 -> {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = windowInfo.horizontalPadding, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item(key = "col_comment_composer") {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("给专辑评分：", style = MaterialTheme.typography.labelMedium)
                                            (1..5).forEach { star ->
                                                IconButton(
                                                    onClick = { rateScore = star },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (star <= rateScore) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                        contentDescription = "${star}星",
                                                        tint = if (star <= rateScore) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                        OutlinedTextField(
                                            value = commentDraft,
                                            onValueChange = { commentDraft = it },
                                            placeholder = { Text("写一句对这个淘专辑的评价...") },
                                            minLines = 2,
                                            maxLines = 4,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Button(
                                            enabled = !submittingComment && commentDraft.trim().isNotEmpty() && detail != null,
                                            onClick = {
                                                val d = detail ?: return@Button
                                                submittingComment = true
                                                scope.launch {
                                                    val res = repo.submitCollectionComment(ctid, commentDraft.trim(), rateScore, d.formHash)
                                                    submittingComment = false
                                                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                                    if (res.success) {
                                                        commentDraft = ""
                                                        loadComments()
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.align(Alignment.End)
                                        ) {
                                            Text(if (submittingComment) "提交中..." else "发表评价")
                                        }
                                    }
                                }
                            }

                            if (commentsLoading) {
                                item(key = "col_comments_loading") {
                                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
                                    }
                                }
                            } else if (comments.isEmpty()) {
                                item(key = "col_comments_empty") {
                                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Text("暂无专辑评论", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            } else {
                                items(comments, key = { it.cid }) { c ->
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable(enabled = c.authorUid.isNotBlank()) {
                                                        onOpenUser(c.authorUid, c.authorName)
                                                    }
                                            ) {
                                                UserAvatar(c.authorAvatar, c.authorName, size = 28.dp)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(c.authorName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                                if (c.timeText.isNotBlank()) {
                                                    Text(c.timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(c.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        if (followersLoading) {
                            LoadingView("正在加载订阅用户...")
                        } else if (followers.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("暂无订阅用户记录", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = windowInfo.horizontalPadding, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(followers, key = { it.uid }) { f ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = f.uid.isNotBlank()) { onOpenUser(f.uid, f.username) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(12.dp)
                                        ) {
                                            UserAvatar(f.avatar, f.username, size = 36.dp)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(f.username, style = MaterialTheme.typography.titleSmall)
                                                Text("UID: ${f.uid}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text("查看主页", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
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
