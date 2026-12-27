package com.chunman.nativeapp.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.chunman.nativeapp.ChunmanApp
import com.chunman.nativeapp.data.UserProfile
import com.chunman.nativeapp.data.UserRepliesPage
import com.chunman.nativeapp.data.UserReplyItem
import com.chunman.nativeapp.data.UserThreadItem
import com.chunman.nativeapp.data.UserThreadsPage
import com.chunman.nativeapp.ui.components.CompactJumpToPageDialog
import com.chunman.nativeapp.ui.components.CompactSubFilterBar
import com.chunman.nativeapp.ui.components.LoadingView
import com.chunman.nativeapp.ui.components.PaginationBar
import com.chunman.nativeapp.ui.components.SectionTabSpec
import com.chunman.nativeapp.ui.components.SegmentedSectionTabBar
import com.chunman.nativeapp.ui.components.StatItem
import com.chunman.nativeapp.ui.components.StateErrorView
import com.chunman.nativeapp.ui.components.UserAvatar
import com.chunman.nativeapp.ui.state.MainTabViewModel
import com.chunman.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import kotlinx.coroutines.launch

internal val THREAD_STATUS_FILTERS = listOf(
    "" to "全部",
    "common" to "已审核",
    "aduit" to "待审核",
    "ignored" to "未通过",
    "hidden" to "隐藏",
    "recyclebin" to "已删除"
)

internal val REPLY_STATUS_FILTERS = listOf(
    "" to "全部",
    "common" to "已审核",
    "aduit" to "待审核",
    "ignored" to "未通过",
    "recyclebin" to "已删除"
)

internal val FRIEND_GROUP_OPTIONS = listOf(
    "0" to "其他",
    "1" to "通过本站认识",
    "2" to "通过活动认识",
    "3" to "通过朋友认识",
    "4" to "亲人",
    "5" to "同事",
    "6" to "同学",
    "7" to "不认识"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserSpaceScreen(
    uid: String,
    initialName: String,
    tabVm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenThread: (tid: String, targetPid: String) -> Unit,
    onOpenPmChat: (uid: String, name: String) -> Unit,
    onOpenFollowUsers: (uid: String, tab: Int, name: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit = {}
) {
    val context = LocalContext.current
    val repo = ChunmanApp.instance.repository
    val scope = rememberCoroutineScope()
    val windowInfo = rememberAdaptiveWindowInfo()
    val shieldVerifiedTick by ChunmanApp.instance.shieldCoordinator.verifiedTick.collectAsState()
    val initialShieldTick = remember(uid) { shieldVerifiedTick }

    val spaceState = remember(uid) {
        val seed = if (uid.isNotBlank() && uid == tabVm.userProfile?.uid) tabVm.userProfile else null
        tabVm.getUserSpaceState(uid, seed)
    }
    val gridState = spaceState.gridState
    var profile by spaceState.profileState
    val isSelf = uid.isNotBlank() && (
        uid == tabVm.userProfile?.uid ||
            (profile?.currentUid?.isNotBlank() == true && uid == profile?.currentUid)
        )
    var selectedTab by spaceState.selectedTabState // 0=主题, 1=回复, 2=资料
    var threadFilter by spaceState.threadFilterState
    var replyFilter by spaceState.replyFilterState
    var currentThreadPage by spaceState.currentThreadPageState
    var currentReplyPage by spaceState.currentReplyPageState

    val effectiveThreadFilter = if (isSelf) threadFilter else ""
    val effectiveReplyFilter = if (isSelf) replyFilter else ""
    val threadsPage = spaceState.threadPages["$effectiveThreadFilter|$currentThreadPage"]
    val repliesPage = spaceState.replyPages["$effectiveReplyFilter|$currentReplyPage"]

    var loading by remember(uid) {
        mutableStateOf(
            when (selectedTab) {
                0 -> threadsPage == null
                1 -> repliesPage == null
                else -> false
            }
        )
    }
    var pageSwitching by remember(uid) { mutableStateOf(false) }
    var refreshing by remember(uid) { mutableStateOf(false) }
    var error by remember(uid) { mutableStateOf<Throwable?>(null) }
    var showTopJumpDialog by remember { mutableStateOf(false) }

    var localFollowing by remember(uid) {
        mutableStateOf(tabVm.followedAuthorUids[uid] == true || profile?.isFollowing == true)
    }
    val isFollowing = if (tabVm.followedAuthorUids.containsKey(uid)) {
        tabVm.followedAuthorUids[uid] == true
    } else {
        localFollowing
    }
    var togglingFollow by remember { mutableStateOf(false) }
    var showAddFriendDialog by remember { mutableStateOf(false) }
    var addingFriend by remember { mutableStateOf(false) }

    fun loadProfileInfo() {
        scope.launch {
            runCatching { repo.fetchUserProfile(uid) }.onSuccess { p ->
                if (p != null) {
                    profile = p
                    spaceState.profileLoaded = true
                    val selfDetected = uid.isNotBlank() && (uid == p.currentUid || uid == tabVm.userProfile?.uid)
                    if (!selfDetected) {
                        localFollowing = p.isFollowing
                        tabVm.syncAuthorFollowFromServer(uid, p.isFollowing)
                    }
                }
            }
        }
    }

    fun scrollToListTop() {
        scope.launch {
            if (gridState.firstVisibleItemIndex >= 1) {
                gridState.scrollToItem(1)
            }
        }
    }

    fun loadThreadsPage(
        page: Int,
        forceRefresh: Boolean = false,
        scrollAfterLoad: Boolean = false
    ) {
        val safePage = page.coerceAtLeast(1)
        val filterKey = if (isSelf) threadFilter else ""
        val cacheKey = "$filterKey|$safePage"
        val cached = spaceState.threadPages[cacheKey]
        if (!forceRefresh && cached != null) {
            currentThreadPage = safePage
            loading = false
            pageSwitching = false
            error = null
            if (scrollAfterLoad) scrollToListTop()
            return
        }
        scope.launch {
            val hasCurrentContent = threadsPage != null
            when {
                forceRefresh -> refreshing = true
                hasCurrentContent -> pageSwitching = true
                else -> loading = true
            }
            if (!hasCurrentContent) error = null
            runCatching { repo.fetchUserThreads(uid = uid, filter = filterKey, page = safePage) }
                .onSuccess { res ->
                    spaceState.threadPages["$filterKey|${res.page}"] = res
                    spaceState.threadPages[cacheKey] = res
                    currentThreadPage = res.page
                    if (scrollAfterLoad) {
                        if (gridState.firstVisibleItemIndex >= 1) gridState.scrollToItem(1)
                    }
                }
                .onFailure {
                    if (!hasCurrentContent) error = it
                    else Toast.makeText(context, it.message ?: "加载第 $safePage 页失败", Toast.LENGTH_SHORT).show()
                }
            loading = false
            pageSwitching = false
            refreshing = false
        }
    }

    fun loadRepliesPage(
        page: Int,
        forceRefresh: Boolean = false,
        scrollAfterLoad: Boolean = false
    ) {
        val safePage = page.coerceAtLeast(1)
        val filterKey = if (isSelf) replyFilter else ""
        val cacheKey = "$filterKey|$safePage"
        val cached = spaceState.replyPages[cacheKey]
        if (!forceRefresh && cached != null) {
            currentReplyPage = safePage
            loading = false
            pageSwitching = false
            error = null
            if (scrollAfterLoad) scrollToListTop()
            return
        }
        scope.launch {
            val hasCurrentContent = repliesPage != null
            when {
                forceRefresh -> refreshing = true
                hasCurrentContent -> pageSwitching = true
                else -> loading = true
            }
            if (!hasCurrentContent) error = null
            runCatching { repo.fetchUserReplies(uid = uid, filter = filterKey, page = safePage) }
                .onSuccess { res ->
                    spaceState.replyPages["$filterKey|${res.page}"] = res
                    spaceState.replyPages[cacheKey] = res
                    currentReplyPage = res.page
                    if (scrollAfterLoad) {
                        if (gridState.firstVisibleItemIndex >= 1) gridState.scrollToItem(1)
                    }
                }
                .onFailure {
                    if (!hasCurrentContent) error = it
                    else Toast.makeText(context, it.message ?: "加载第 $safePage 页失败", Toast.LENGTH_SHORT).show()
                }
            loading = false
            pageSwitching = false
            refreshing = false
        }
    }

    LaunchedEffect(uid) {
        if (!spaceState.profileLoaded) {
            loadProfileInfo()
        }
    }

    LaunchedEffect(uid, selectedTab, threadFilter, replyFilter) {
        when (selectedTab) {
            0 -> loadThreadsPage(page = currentThreadPage, forceRefresh = false, scrollAfterLoad = false)
            1 -> loadRepliesPage(page = currentReplyPage, forceRefresh = false, scrollAfterLoad = false)
            else -> loading = false
        }
    }

    LaunchedEffect(shieldVerifiedTick) {
        if (shieldVerifiedTick > initialShieldTick && error != null) {
            loadProfileInfo()
            when (selectedTab) {
                0 -> loadThreadsPage(page = currentThreadPage, forceRefresh = true, scrollAfterLoad = false)
                1 -> loadRepliesPage(page = currentReplyPage, forceRefresh = true, scrollAfterLoad = false)
            }
        }
    }

    val activePage = when (selectedTab) {
        0 -> threadsPage?.page ?: currentThreadPage
        1 -> repliesPage?.page ?: currentReplyPage
        else -> 1
    }
    val activeTotalPages = when (selectedTab) {
        0 -> maxOf(threadsPage?.totalPages ?: 1, if (threadsPage?.hasNext == true) activePage + 1 else activePage)
        1 -> maxOf(repliesPage?.totalPages ?: 1, if (repliesPage?.hasNext == true) activePage + 1 else activePage)
        else -> 1
    }

    if (showTopJumpDialog && selectedTab in 0..1) {
        CompactJumpToPageDialog(
            currentPage = activePage,
            totalPages = activeTotalPages,
            onDismiss = { showTopJumpDialog = false },
            onJump = { target ->
                showTopJumpDialog = false
                if (selectedTab == 0) loadThreadsPage(target, forceRefresh = false, scrollAfterLoad = true)
                else loadRepliesPage(target, forceRefresh = false, scrollAfterLoad = true)
            }
        )
    }

    val displayName = profile?.username?.ifBlank { initialName } ?: initialName.ifBlank { "用户 #$uid" }

    if (showAddFriendDialog) {
        var note by remember { mutableStateOf("") }
        var selectedGid by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { if (!addingFriend) showAddFriendDialog = false },
            title = { Text("添加 $displayName 为好友") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 50) note = it },
                        label = { Text("附言（可选）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "好友分组",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FRIEND_GROUP_OPTIONS.forEach { (gid, label) ->
                            FilterChip(
                                selected = selectedGid == gid,
                                onClick = { selectedGid = gid },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !addingFriend,
                    onClick = {
                        addingFriend = true
                        scope.launch {
                            val fh = profile?.formHash.orEmpty().ifBlank { tabVm.userProfile?.formHash.orEmpty() }
                            val res = repo.addFriend(uid = uid, note = note, gid = selectedGid, formHash = fh)
                            addingFriend = false
                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            if (res.success) {
                                showAddFriendDialog = false
                                loadProfileInfo()
                            }
                        }
                    }
                ) {
                    Text(if (addingFriend) "提交中..." else "发送请求")
                }
            },
            dismissButton = {
                TextButton(enabled = !addingFriend, onClick = { showAddFriendDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isSelf) "我的主页" else displayName,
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
                    if (selectedTab in 0..1 && (activeTotalPages > 1 || activePage > 1)) {
                        TextButton(onClick = { showTopJumpDialog = true }) {
                            Text("$activePage/${activeTotalPages}页")
                        }
                    }
                    IconButton(onClick = {
                        loadProfileInfo()
                        when (selectedTab) {
                            0 -> loadThreadsPage(currentThreadPage, forceRefresh = true, scrollAfterLoad = false)
                            1 -> loadRepliesPage(currentReplyPage, forceRefresh = true, scrollAfterLoad = false)
                        }
                    }) {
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
            if (loading && profile == null && threadsPage == null && repliesPage == null) {
                LoadingView("正在加载用户主页...")
            } else if (error != null && profile == null && threadsPage == null && repliesPage == null) {
                StateErrorView(
                    error = error,
                    onRetry = {
                        loadProfileInfo()
                        loadThreadsPage(currentThreadPage, forceRefresh = true)
                    },
                    onOpenSettings = onOpenSettings,
                    onOpenShieldVerify = onOpenShieldVerify
                )
            } else {
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = {
                        loadProfileInfo()
                        when (selectedTab) {
                            0 -> loadThreadsPage(currentThreadPage, forceRefresh = true, scrollAfterLoad = false)
                            1 -> loadRepliesPage(currentReplyPage, forceRefresh = true, scrollAfterLoad = false)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(windowInfo.feedColumns),
                        state = gridState,
                        contentPadding = PaddingValues(
                            horizontal = windowInfo.horizontalPadding,
                            vertical = 6.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(windowInfo.gridSpacing),
                        verticalItemSpacing = if (windowInfo.isExpanded) 8.dp else 6.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(key = "user_hero", span = StaggeredGridItemSpan.FullLine) {
                            val heroGradient = Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.56f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                            val keyCredits = remember(profile?.credits) {
                                val all = profile?.credits.orEmpty()
                                val preferred = all.filter {
                                    it.label in setOf("积分", "金钱", "金元币", "元", "元宝") &&
                                        (it.value != "0" || it.label in setOf("积分", "金钱", "金元币"))
                                }
                                preferred.ifEmpty { all.take(4) }
                            }
                            val metricsPanel: @Composable (Modifier) -> Unit = { mod ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                                    modifier = mod
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceEvenly,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp)
                                        ) {
                                            SpaceStatColumn(
                                                value = profile?.threadCount?.ifBlank { "-" } ?: "-",
                                                label = "主题",
                                                onClick = { selectedTab = 0 }
                                            )
                                            SpaceStatColumn(
                                                value = profile?.replyCount?.ifBlank { "-" } ?: "-",
                                                label = "回帖",
                                                onClick = { selectedTab = 1 }
                                            )
                                            SpaceStatColumn(
                                                value = profile?.followingCount?.ifBlank { "0" } ?: "-",
                                                label = "关注",
                                                onClick = { onOpenFollowUsers(uid, 0, displayName) }
                                            )
                                            SpaceStatColumn(
                                                value = profile?.followersCount?.ifBlank { "0" } ?: "-",
                                                label = "粉丝",
                                                onClick = { onOpenFollowUsers(uid, 1, displayName) }
                                            )
                                        }
                                        if (keyCredits.isNotEmpty()) {
                                            HorizontalDivider(
                                                thickness = 0.5.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceEvenly,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 7.dp, horizontal = 6.dp)
                                            ) {
                                                keyCredits.take(4).forEach { c ->
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Text(
                                                            text = c.value,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = c.label,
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
                            val identityAndActions: @Composable (Modifier) -> Unit = { mod ->
                                Column(modifier = mod) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        UserAvatar(
                                            url = profile?.avatar.orEmpty(),
                                            name = displayName,
                                            size = if (windowInfo.isExpanded) 56.dp else 52.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = displayName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (!profile?.userGroup.isNullOrBlank()) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = MaterialTheme.colorScheme.primary
                                                    ) {
                                                        Text(
                                                            text = profile?.userGroup.orEmpty(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onPrimary,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = listOf(
                                                    "UID: $uid",
                                                    profile?.onlineStatus.orEmpty()
                                                ).filter { it.isNotBlank() }.joinToString(" · "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (!profile?.upgradeTip.isNullOrBlank()) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = profile?.upgradeTip.orEmpty(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    if (!profile?.signature.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = profile?.signature.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (!isSelf && uid.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        val fh = profile?.formHash.orEmpty().ifBlank { tabVm.userProfile?.formHash.orEmpty() }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (isFollowing) {
                                                FilledTonalButton(
                                                    enabled = !togglingFollow,
                                                    onClick = {
                                                        togglingFollow = true
                                                        scope.launch {
                                                            val res = repo.toggleFollowAuthor(uid, fh, true)
                                                            togglingFollow = false
                                                            if (res.success) {
                                                                localFollowing = res.isFollowing
                                                                tabVm.onFollowStateChanged(uid, res.isFollowing)
                                                                loadProfileInfo()
                                                            }
                                                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                    shape = RoundedCornerShape(999.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Text(if (togglingFollow) "处理中" else "已关注·取关", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                                }
                                            } else {
                                                Button(
                                                    enabled = !togglingFollow,
                                                    onClick = {
                                                        togglingFollow = true
                                                        scope.launch {
                                                            val res = repo.toggleFollowAuthor(uid, fh, false)
                                                            togglingFollow = false
                                                            if (res.success) {
                                                                localFollowing = res.isFollowing
                                                                tabVm.onFollowStateChanged(uid, res.isFollowing)
                                                                loadProfileInfo()
                                                            }
                                                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                    shape = RoundedCornerShape(999.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Text(if (togglingFollow) "关注中" else "关注", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                                }
                                            }

                                            FilledTonalButton(
                                                onClick = { onOpenPmChat(uid, displayName) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Outlined.MailOutline, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("发私信", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                            }

                                            OutlinedButton(
                                                onClick = { showAddFriendDialog = true },
                                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Icon(Icons.Outlined.GroupAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("加好友", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(heroGradient)
                                        .padding(if (windowInfo.isExpanded) 16.dp else 13.dp)
                                ) {
                                    if (windowInfo.isExpanded) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            identityAndActions(Modifier.weight(1.15f))
                                            metricsPanel(Modifier.weight(1f))
                                        }
                                    } else {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            identityAndActions(Modifier.fillMaxWidth())
                                            Spacer(modifier = Modifier.height(10.dp))
                                            metricsPanel(Modifier.fillMaxWidth())
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "space_tabs", span = StaggeredGridItemSpan.FullLine) {
                            val spaceTabs = remember(isSelf, profile?.threadCount, profile?.replyCount) {
                                listOf(
                                    SectionTabSpec(
                                        key = "t",
                                        label = if (isSelf) "我的主题" else "Ta的主题",
                                        countText = profile?.threadCount?.takeIf { it.isNotBlank() && it != "0" }.orEmpty()
                                    ),
                                    SectionTabSpec(
                                        key = "r",
                                        label = if (isSelf) "我的回帖" else "Ta的回帖",
                                        countText = profile?.replyCount?.takeIf { it.isNotBlank() && it != "0" }.orEmpty()
                                    ),
                                    SectionTabSpec(key = "d", label = "详细资料")
                                )
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                            ) {
                                SegmentedSectionTabBar(
                                    tabs = spaceTabs,
                                    selectedIndex = selectedTab,
                                    isExpanded = true,
                                    onSelect = { selectedTab = it }
                                )

                                if (isSelf && selectedTab == 0) {
                                    CompactSubFilterBar(
                                        items = THREAD_STATUS_FILTERS,
                                        selectedKey = threadFilter,
                                        onSelect = {
                                            if (threadFilter != it) {
                                                threadFilter = it
                                                currentThreadPage = 1
                                            }
                                        }
                                    )
                                } else if (isSelf && selectedTab == 1) {
                                    CompactSubFilterBar(
                                        items = REPLY_STATUS_FILTERS,
                                        selectedKey = replyFilter,
                                        onSelect = {
                                            if (replyFilter != it) {
                                                replyFilter = it
                                                currentReplyPage = 1
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        when (selectedTab) {
                            0 -> {
                                val list = threadsPage?.items.orEmpty()
                                if (loading && list.isEmpty()) {
                                    item(key = "t_loading", span = StaggeredGridItemSpan.FullLine) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(24.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
                                        }
                                    }
                                } else if (list.isEmpty()) {
                                    item(key = "t_empty", span = StaggeredGridItemSpan.FullLine) {
                                        Text(
                                            text = if (isSelf) "当前状态下暂无主题" else "该用户暂无可见主题",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(list, key = { "ut_${currentThreadPage}_${it.tid}" }) { item ->
                                        UserThreadItemCard(
                                            item = item,
                                            onClick = { onOpenThread(item.tid, "") }
                                        )
                                    }
                                    val tp = threadsPage
                                    if (tp != null) {
                                        item(key = "t_footer", span = StaggeredGridItemSpan.FullLine) {
                                            PaginationBar(
                                                page = tp.page,
                                                totalPages = tp.totalPages,
                                                hasNext = tp.hasNext,
                                                loading = pageSwitching,
                                                isExpanded = windowInfo.isExpanded,
                                                onPrev = { loadThreadsPage(tp.page - 1, scrollAfterLoad = true) },
                                                onNext = { loadThreadsPage(tp.page + 1, scrollAfterLoad = true) },
                                                onJumpPage = { target -> loadThreadsPage(target, scrollAfterLoad = true) }
                                            )
                                        }
                                    }
                                }
                            }

                            1 -> {
                                val list = repliesPage?.items.orEmpty()
                                if (loading && list.isEmpty()) {
                                    item(key = "r_loading", span = StaggeredGridItemSpan.FullLine) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(24.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
                                        }
                                    }
                                } else if (list.isEmpty()) {
                                    item(key = "r_empty", span = StaggeredGridItemSpan.FullLine) {
                                        Text(
                                            text = if (isSelf) "当前状态下暂无回帖" else "该用户暂无可见回帖",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(list, key = { "ur_${currentReplyPage}_${it.tid}_${it.pid}" }) { item ->
                                        UserReplyItemCard(
                                            item = item,
                                            onClick = { onOpenThread(item.tid, item.pid) }
                                        )
                                    }
                                    val rp = repliesPage
                                    if (rp != null) {
                                        item(key = "r_footer", span = StaggeredGridItemSpan.FullLine) {
                                            PaginationBar(
                                                page = rp.page,
                                                totalPages = rp.totalPages,
                                                hasNext = rp.hasNext,
                                                loading = pageSwitching,
                                                isExpanded = windowInfo.isExpanded,
                                                onPrev = { loadRepliesPage(rp.page - 1, scrollAfterLoad = true) },
                                                onNext = { loadRepliesPage(rp.page + 1, scrollAfterLoad = true) },
                                                onJumpPage = { target -> loadRepliesPage(target, scrollAfterLoad = true) }
                                            )
                                        }
                                    }
                                }
                            }

                            else -> {
                                item(key = "detail_card", span = StaggeredGridItemSpan.FullLine) {
                                    UserDetailInfoCard(profile = profile, uid = uid, isExpanded = windowInfo.isExpanded)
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
private fun SpaceStatColumn(
    value: String,
    label: String,
    onClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun UserDetailInfoCard(profile: UserProfile?, uid: String, isExpanded: Boolean = false) {
    val rows = buildList {
        add("UID" to uid)
        if (!profile?.userGroup.isNullOrBlank()) add("用户组" to profile!!.userGroup)
        if (!profile?.upgradeTip.isNullOrBlank()) add("等级进度" to profile!!.upgradeTip)
        if (!profile?.friendCount.isNullOrBlank()) add("好友数" to profile!!.friendCount)
        if (!profile?.onlineTime.isNullOrBlank()) add("在线时间" to profile!!.onlineTime)
        if (!profile?.regDate.isNullOrBlank()) add("注册时间" to profile!!.regDate)
        if (!profile?.lastVisit.isNullOrBlank()) add("最后访问" to profile!!.lastVisit)
        if (!profile?.lastPost.isNullOrBlank()) add("上次发表" to profile!!.lastPost)
        if (!profile?.signature.isNullOrBlank()) add("个性签名" to profile!!.signature)
    }
    val accountCard: @Composable (Modifier) -> Unit = { mod ->
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = mod
        ) {
            Column(modifier = Modifier.padding(13.dp)) {
                Text("活跃与账号信息", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))
                rows.forEachIndexed { idx, (k, v) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(v, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                    }
                    if (idx < rows.lastIndex) {
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                }
            }
        }
    }
    val creditsCard: @Composable (Modifier) -> Unit = { mod ->
        if (!profile?.credits.isNullOrEmpty()) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = mod
            ) {
                Column(modifier = Modifier.padding(13.dp)) {
                    Text("资产与积分明细", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(6.dp))
                    profile!!.credits.forEachIndexed { idx, c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(c.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(c.value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        if (idx < profile.credits.lastIndex) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                    }
                }
            }
        }
    }

    if (isExpanded && !profile?.credits.isNullOrEmpty()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth()
        ) {
            accountCard(Modifier.weight(1.1f))
            creditsCard(Modifier.weight(0.9f))
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            accountCard(Modifier.fillMaxWidth())
            creditsCard(Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UserThreadItemCard(
    item: UserThreadItem,
    onClick: () -> Unit
) {
    val accentColor = when {
        item.statusBadges.any { it.contains("删") || it.contains("未") } -> MaterialTheme.colorScheme.error
        item.statusBadges.any { it.contains("待") } -> MaterialTheme.colorScheme.tertiary
        item.isHidden || item.statusBadges.any { it.contains("隐藏") } -> MaterialTheme.colorScheme.outline
        else -> MaterialTheme.colorScheme.primary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(accentColor.copy(alpha = 0.78f))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 11.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.statusBadges.isNotEmpty()) {
                        val badge = item.statusBadges.first()
                        val isAlert = badge.contains("删") || badge.contains("未") || badge.contains("待")
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isAlert) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isAlert) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(7.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (item.boardName.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        ) {
                            Text(
                                text = item.boardName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (item.timeText.isNotBlank()) {
                        Text(
                            text = item.timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    if (item.repliesCount.isNotBlank()) {
                        StatItem(Icons.Outlined.ChatBubbleOutline, item.repliesCount)
                    }
                    if (item.viewsCount.isNotBlank()) {
                        StatItem(Icons.Outlined.Visibility, item.viewsCount)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UserReplyItemCard(
    item: UserReplyItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp)) {
            if (item.boardName.isNotBlank() || item.statusBadges.isNotEmpty() || item.timeText.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (item.boardName.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                        ) {
                            Text(
                                text = item.boardName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    item.statusBadges.take(2).forEach { badge ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (item.timeText.isNotBlank()) {
                        Text(
                            text = item.timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            Text(
                text = item.replyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (item.threadTitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(7.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    )
                    Text(
                        text = "原帖 · ${item.threadTitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
