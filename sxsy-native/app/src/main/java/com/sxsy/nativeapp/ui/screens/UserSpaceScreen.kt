package com.sxsy.nativeapp.ui.screens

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
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Refresh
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
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.data.ThreadTag
import com.sxsy.nativeapp.data.UserRepliesPage
import com.sxsy.nativeapp.data.UserReplyItem
import com.sxsy.nativeapp.data.UserSpacePage
import com.sxsy.nativeapp.ui.components.JumpToPageDialog
import com.sxsy.nativeapp.ui.components.LoadingView
import com.sxsy.nativeapp.ui.components.PaginationBar
import com.sxsy.nativeapp.ui.components.SectionTabSpec
import com.sxsy.nativeapp.ui.components.SegmentedSectionTabBar
import com.sxsy.nativeapp.ui.components.StateErrorView
import com.sxsy.nativeapp.ui.components.ThreadSummaryCard
import com.sxsy.nativeapp.ui.components.UserAvatar
import com.sxsy.nativeapp.ui.state.MainTabViewModel
import com.sxsy.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import kotlinx.coroutines.launch

private val SXSY_FRIEND_GROUPS = listOf(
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
    vm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenThread: (tid: String, targetPid: String) -> Unit,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onOpenTag: (tag: ThreadTag) -> Unit,
    onOpenPmChat: (uid: String, name: String) -> Unit,
    onOpenFriends: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val context = LocalContext.current
    val repo = SxsyApp.instance.repository
    val scope = rememberCoroutineScope()
    val windowInfo = rememberAdaptiveWindowInfo()

    val spaceState = remember(uid) { vm.getUserSpaceState(uid) }
    val gridState = spaceState.gridState
    var profileMeta by spaceState.profileMetaState
    var selectedTab by spaceState.selectedTabState // 0=主题, 1=回复
    var currentThreadPage by spaceState.currentThreadPageState
    var currentReplyPage by spaceState.currentReplyPageState

    val activeThreadsPage = spaceState.threadPages[currentThreadPage]
    val repliesPage = spaceState.replyPages[currentReplyPage]

    var loading by remember(uid) { mutableStateOf(activeThreadsPage == null && profileMeta == null) }
    var repliesLoading by remember(uid) { mutableStateOf(false) }
    var pageSwitching by remember(uid) { mutableStateOf(false) }
    var refreshing by remember(uid) { mutableStateOf(false) }
    var error by remember(uid) { mutableStateOf<Throwable?>(null) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showAddFriendDialog by remember { mutableStateOf(false) }
    var showRemoveFriendDialog by remember { mutableStateOf(false) }
    var friendSubmitting by remember { mutableStateOf(false) }

    fun mergeProfileMeta(res: UserSpacePage): UserSpacePage {
        val prev = profileMeta
        return res.copy(
            username = res.username.ifBlank { prev?.username.orEmpty() },
            avatar = res.avatar.ifBlank { prev?.avatar.orEmpty() },
            profileHint = res.profileHint.ifBlank { prev?.profileHint.orEmpty() },
            userGroup = res.userGroup.ifBlank { prev?.userGroup.orEmpty() },
            upgradeTip = res.upgradeTip.ifBlank { prev?.upgradeTip.orEmpty() },
            threadCount = res.threadCount.ifBlank { prev?.threadCount.orEmpty() },
            replyCount = res.replyCount.ifBlank { prev?.replyCount.orEmpty() },
            friendCount = res.friendCount.ifBlank { prev?.friendCount.orEmpty() },
            regDate = res.regDate.ifBlank { prev?.regDate.orEmpty() },
            lastVisit = res.lastVisit.ifBlank { prev?.lastVisit.orEmpty() },
            onlineStatus = res.onlineStatus.ifBlank { prev?.onlineStatus.orEmpty() },
            isSelf = res.isSelf || (prev?.isSelf == true),
            isFriend = if (res.page == 1) res.isFriend else (prev?.isFriend ?: res.isFriend),
            formHash = res.formHash.ifBlank { prev?.formHash.orEmpty() },
            credits = res.credits.ifEmpty { prev?.credits.orEmpty() }
        )
    }

    fun scrollToListTop() {
        scope.launch {
            if (gridState.firstVisibleItemIndex >= 1) {
                gridState.scrollToItem(1)
            }
        }
    }

    fun loadThreadsPage(
        targetPage: Int,
        forceRefresh: Boolean = false,
        scrollAfterLoad: Boolean = false
    ) {
        val safePage = targetPage.coerceAtLeast(1)
        val cached = spaceState.threadPages[safePage]
        if (!forceRefresh && cached != null) {
            currentThreadPage = safePage
            loading = false
            pageSwitching = false
            error = null
            if (scrollAfterLoad) scrollToListTop()
            return
        }
        scope.launch {
            val hasData = profileMeta != null || activeThreadsPage != null
            when {
                forceRefresh -> refreshing = true
                hasData -> pageSwitching = true
                else -> loading = true
            }
            if (!hasData) error = null
            runCatching { repo.fetchUserSpace(uid, initialName, safePage) }
                .onSuccess { res ->
                    val merged = mergeProfileMeta(res)
                    profileMeta = merged
                    spaceState.threadPages[merged.page] = merged
                    spaceState.threadPages[safePage] = merged
                    currentThreadPage = merged.page
                    if (scrollAfterLoad && gridState.firstVisibleItemIndex >= 1) {
                        gridState.scrollToItem(1)
                    }
                }
                .onFailure {
                    if (!hasData) error = it
                    else Toast.makeText(context, it.message ?: "加载第 $safePage 页失败", Toast.LENGTH_SHORT).show()
                }
            loading = false
            pageSwitching = false
            refreshing = false
        }
    }

    fun loadRepliesPage(
        targetPage: Int,
        forceRefresh: Boolean = false,
        scrollAfterLoad: Boolean = false
    ) {
        val safePage = targetPage.coerceAtLeast(1)
        val cached = spaceState.replyPages[safePage]
        if (!forceRefresh && cached != null) {
            currentReplyPage = safePage
            repliesLoading = false
            pageSwitching = false
            if (scrollAfterLoad) scrollToListTop()
            return
        }
        scope.launch {
            val hasData = repliesPage != null
            when {
                forceRefresh -> refreshing = true
                hasData -> pageSwitching = true
                else -> repliesLoading = true
            }
            runCatching { repo.fetchUserSpaceReplies(uid, safePage) }
                .onSuccess { res ->
                    spaceState.replyPages[res.page] = res
                    spaceState.replyPages[safePage] = res
                    currentReplyPage = res.page
                    if (scrollAfterLoad && gridState.firstVisibleItemIndex >= 1) {
                        gridState.scrollToItem(1)
                    }
                }
                .onFailure {
                    if (profileMeta == null && repliesPage == null) error = it
                    else Toast.makeText(context, it.message ?: "加载第 $safePage 页失败", Toast.LENGTH_SHORT).show()
                }
            repliesLoading = false
            pageSwitching = false
            refreshing = false
        }
    }

    LaunchedEffect(uid) {
        if (spaceState.threadPages[currentThreadPage] == null) {
            loadThreadsPage(currentThreadPage, forceRefresh = false, scrollAfterLoad = false)
        } else {
            loading = false
        }
    }
    LaunchedEffect(uid, selectedTab) {
        if (selectedTab == 1 && spaceState.replyPages[currentReplyPage] == null && !repliesLoading) {
            loadRepliesPage(currentReplyPage, forceRefresh = false, scrollAfterLoad = false)
        }
    }

    val data = activeThreadsPage?.let { pageObj ->
        val meta = profileMeta
        if (meta != null) {
            pageObj.copy(
                username = meta.username.ifBlank { pageObj.username },
                avatar = meta.avatar.ifBlank { pageObj.avatar },
                profileHint = meta.profileHint.ifBlank { pageObj.profileHint },
                userGroup = meta.userGroup.ifBlank { pageObj.userGroup },
                upgradeTip = meta.upgradeTip.ifBlank { pageObj.upgradeTip },
                threadCount = meta.threadCount.ifBlank { pageObj.threadCount },
                replyCount = meta.replyCount.ifBlank { pageObj.replyCount },
                friendCount = meta.friendCount.ifBlank { pageObj.friendCount },
                regDate = meta.regDate.ifBlank { pageObj.regDate },
                lastVisit = meta.lastVisit.ifBlank { pageObj.lastVisit },
                onlineStatus = meta.onlineStatus.ifBlank { pageObj.onlineStatus },
                isSelf = meta.isSelf,
                isFriend = meta.isFriend,
                formHash = meta.formHash.ifBlank { pageObj.formHash },
                credits = meta.credits.ifEmpty { pageObj.credits }
            )
        } else pageObj
    } ?: profileMeta

    val activePage = if (selectedTab == 0) data?.page ?: currentThreadPage else repliesPage?.page ?: currentReplyPage
    val activeHasNext = if (selectedTab == 0) data?.hasNext == true else repliesPage?.hasNext == true
    val activeTotalPages = if (selectedTab == 0) {
        maxOf(data?.totalPages ?: 1, if (activeHasNext) activePage + 1 else activePage)
    } else {
        maxOf(repliesPage?.totalPages ?: 1, if (activeHasNext) activePage + 1 else activePage)
    }

    if (showJumpDialog) {
        JumpToPageDialog(
            currentPage = activePage,
            totalPages = activeTotalPages,
            onDismiss = { showJumpDialog = false },
            onJump = { target ->
                showJumpDialog = false
                if (selectedTab == 0) loadThreadsPage(target, forceRefresh = false, scrollAfterLoad = true)
                else loadRepliesPage(target, forceRefresh = false, scrollAfterLoad = true)
            }
        )
    }

    val targetDisplayName = data?.username?.ifBlank { initialName } ?: initialName.ifBlank { "用户 #$uid" }

    if (showAddFriendDialog) {
        var note by remember { mutableStateOf("") }
        var selectedGid by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { if (!friendSubmitting) showAddFriendDialog = false },
            title = { Text("添加 $targetDisplayName 为好友") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 10) note = it },
                        label = { Text("附言（选填，最多 10 字）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("好友分组", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SXSY_FRIEND_GROUPS.forEach { (gid, label) ->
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
                    enabled = !friendSubmitting,
                    onClick = {
                        friendSubmitting = true
                        scope.launch {
                            val res = repo.addFriend(uid = uid, note = note, gid = selectedGid, formHash = data?.formHash.orEmpty())
                            friendSubmitting = false
                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            if (res.success) {
                                showAddFriendDialog = false
                                profileMeta = profileMeta?.copy(isFriend = true)
                                loadThreadsPage(1, forceRefresh = true, scrollAfterLoad = false)
                            }
                        }
                    }
                ) { Text(if (friendSubmitting) "发送中..." else "发送请求") }
            },
            dismissButton = {
                TextButton(enabled = !friendSubmitting, onClick = { showAddFriendDialog = false }) { Text("取消") }
            }
        )
    }

    if (showRemoveFriendDialog) {
        AlertDialog(
            onDismissRequest = { if (!friendSubmitting) showRemoveFriendDialog = false },
            title = { Text("解除好友关系") },
            text = { Text("确定将 $targetDisplayName 从好友列表中移除吗？") },
            confirmButton = {
                Button(
                    enabled = !friendSubmitting,
                    onClick = {
                        friendSubmitting = true
                        scope.launch {
                            val res = repo.removeFriend(uid = uid, formHash = data?.formHash.orEmpty())
                            friendSubmitting = false
                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            if (res.success) {
                                showRemoveFriendDialog = false
                                profileMeta = profileMeta?.copy(isFriend = false)
                            }
                        }
                    }
                ) { Text(if (friendSubmitting) "处理中..." else "确定解除") }
            },
            dismissButton = {
                TextButton(enabled = !friendSubmitting, onClick = { showRemoveFriendDialog = false }) { Text("取消") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val resolvedTitle = when {
                        data?.isSelf == true -> "我的主页"
                        !data?.username.isNullOrBlank() -> data!!.username
                        initialName.isNotBlank() -> initialName
                        else -> "用户主页"
                    }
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
                    if (activeTotalPages > 1 || activePage > 1) {
                        TextButton(onClick = { showJumpDialog = true }) {
                            Text("$activePage/${activeTotalPages}页")
                        }
                    }
                    IconButton(onClick = {
                        if (selectedTab == 0) loadThreadsPage(currentThreadPage, forceRefresh = true, scrollAfterLoad = false)
                        else loadRepliesPage(currentReplyPage, forceRefresh = true, scrollAfterLoad = false)
                    }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                loading && data == null -> LoadingView("正在加载用户主页...")
                error != null && data == null -> StateErrorView(
                    error = error,
                    onRetry = { loadThreadsPage(currentThreadPage, forceRefresh = true) },
                    onOpenSettings = onOpenSettings,
                    onOpenCloudflare = onOpenCloudflare
                )

                data != null -> {
                    PullToRefreshBox(
                        isRefreshing = refreshing,
                        onRefresh = {
                            loadThreadsPage(currentThreadPage, forceRefresh = true, scrollAfterLoad = false)
                            if (selectedTab == 1) loadRepliesPage(currentReplyPage, forceRefresh = true, scrollAfterLoad = false)
                        }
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
                                val hasStatsOrCredits = data.threadCount.isNotBlank() ||
                                    data.replyCount.isNotBlank() ||
                                    data.credits.isNotEmpty()

                                val identityAndActions: @Composable (Modifier) -> Unit = { mod ->
                                    Column(modifier = mod) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            UserAvatar(url = data.avatar, name = data.username, size = if (windowInfo.isExpanded) 56.dp else 52.dp)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = data.username,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (data.userGroup.isNotBlank()) {
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Surface(
                                                            shape = RoundedCornerShape(999.dp),
                                                            color = MaterialTheme.colorScheme.primary
                                                        ) {
                                                            Text(
                                                                text = data.userGroup,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onPrimary,
                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                    if (data.onlineStatus.isNotBlank()) {
                                                        Spacer(modifier = Modifier.width(5.dp))
                                                        Surface(
                                                            shape = RoundedCornerShape(999.dp),
                                                            color = MaterialTheme.colorScheme.tertiaryContainer
                                                        ) {
                                                            Text(
                                                                text = data.onlineStatus,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = buildList {
                                                        add("UID: ${data.uid}")
                                                        if (data.lastVisit.isNotBlank()) add("活跃 ${data.lastVisit}")
                                                        if (data.regDate.isNotBlank()) add("注册 ${data.regDate}")
                                                    }.joinToString(" · "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (data.upgradeTip.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = data.upgradeTip,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }

                                        if (!data.isSelf && uid.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                if (data.isFriend) {
                                                    FilledTonalButton(
                                                        onClick = { showRemoveFriendDialog = true },
                                                        shape = RoundedCornerShape(999.dp),
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(Icons.Outlined.PersonRemove, contentDescription = null, modifier = Modifier.size(15.dp))
                                                        Spacer(modifier = Modifier.width(5.dp))
                                                        Text("已是好友·解除", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                                    }
                                                } else {
                                                    Button(
                                                        onClick = { showAddFriendDialog = true },
                                                        shape = RoundedCornerShape(999.dp),
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(Icons.Outlined.GroupAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                                                        Spacer(modifier = Modifier.width(5.dp))
                                                        Text("加为好友", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                                    }
                                                }
                                                FilledTonalButton(
                                                    onClick = { onOpenPmChat(uid, targetDisplayName) },
                                                    shape = RoundedCornerShape(999.dp),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Outlined.MailOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text("发私信", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }

                                val statsCard: @Composable (Modifier) -> Unit = { mod ->
                                    if (hasStatsOrCredits) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                                            modifier = mod
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                if (data.threadCount.isNotBlank() || data.replyCount.isNotBlank() || data.friendCount.isNotBlank()) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                                                    ) {
                                                        Column(
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            modifier = Modifier.clickable { selectedTab = 0 }.padding(horizontal = 8.dp)
                                                        ) {
                                                            Text(data.threadCount.ifBlank { "0" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                            Text("主题", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                        Column(
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            modifier = Modifier.clickable { selectedTab = 1 }.padding(horizontal = 8.dp)
                                                        ) {
                                                            Text(data.replyCount.ifBlank { "0" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                            Text("回帖", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                        Column(
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            modifier = Modifier
                                                                .then(if (data.isSelf) Modifier.clickable(onClick = onOpenFriends) else Modifier)
                                                                .padding(horizontal = 8.dp)
                                                        ) {
                                                            Text(data.friendCount.ifBlank { "0" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                            Text("好友", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                    }
                                                    if (data.credits.isNotEmpty()) {
                                                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                                    }
                                                }
                                                if (data.credits.isNotEmpty()) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                                        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp, horizontal = 6.dp)
                                                    ) {
                                                        data.credits.take(4).forEach { c ->
                                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                                Text(c.value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                                                Text(c.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                            }
                                                        }
                                                    }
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
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(heroGradient)
                                            .padding(if (windowInfo.isExpanded) 16.dp else 13.dp)
                                    ) {
                                        if (windowInfo.isExpanded && hasStatsOrCredits) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                identityAndActions(Modifier.weight(1.15f))
                                                statsCard(Modifier.weight(1f))
                                            }
                                        } else {
                                            identityAndActions(Modifier.fillMaxWidth())
                                            if (hasStatsOrCredits) {
                                                Spacer(modifier = Modifier.height(10.dp))
                                                statsCard(Modifier.fillMaxWidth())
                                            }
                                        }

                                        if (data.profileHint.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.Info,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = data.profileHint,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item(key = "user_tabs", span = StaggeredGridItemSpan.FullLine) {
                                val threadCnt = data.threadCount.takeIf { it.isNotBlank() && it != "0" }
                                    ?: if (data.threads.isNotEmpty()) "${data.threads.size}${if (data.hasNext) "+" else ""}" else ""
                                val replyCnt = data.replyCount.takeIf { it.isNotBlank() && it != "0" }
                                    ?: repliesPage?.items?.takeIf { it.isNotEmpty() }?.let { "${it.size}${if (repliesPage?.hasNext == true) "+" else ""}" }.orEmpty()
                                val tabs = listOf(
                                    SectionTabSpec("t", if (data.isSelf) "我发布的主题" else "Ta 发布的主题", threadCnt),
                                    SectionTabSpec("r", if (data.isSelf) "我的回复" else "Ta 的回复", replyCnt)
                                )
                                SegmentedSectionTabBar(
                                    tabs = tabs,
                                    selectedIndex = selectedTab,
                                    isExpanded = true,
                                    onSelect = { selectedTab = it },
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }

                            if (selectedTab == 0) {
                                if (data.threads.isEmpty()) {
                                    item(key = "user_empty", span = StaggeredGridItemSpan.FullLine) {
                                        Text(
                                            text = if (data.isSelf) "您还没有发表过主题" else "该用户暂无可见主题",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(data.threads, key = { "ut_${uid}_${currentThreadPage}_${it.tid}" }) { item ->
                                        ThreadSummaryCard(
                                            item = item,
                                            onClick = { onOpenThread(item.tid, "") },
                                            onBoardClick = onOpenBoard,
                                            onTagClick = onOpenTag
                                        )
                                    }
                                }
                            } else {
                                val rItems = repliesPage?.items.orEmpty()
                                if (repliesLoading && rItems.isEmpty()) {
                                    item(key = "replies_loading", span = StaggeredGridItemSpan.FullLine) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
                                        }
                                    }
                                } else if (rItems.isEmpty()) {
                                    item(key = "replies_empty", span = StaggeredGridItemSpan.FullLine) {
                                        Text(
                                            text = if (data.isSelf) "您还没有发表过回复" else "该用户暂无可见回复",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(rItems, key = { "ur_${uid}_${currentReplyPage}_${it.tid}_${it.pid}" }) { item ->
                                        SxsyUserReplyCard(
                                            item = item,
                                            onClick = { onOpenThread(item.tid, item.pid) },
                                            onBoardClick = onOpenBoard
                                        )
                                    }
                                }
                            }

                            val hasContent = if (selectedTab == 0) data.threads.isNotEmpty() else !repliesPage?.items.isNullOrEmpty()
                            if (hasContent || activePage > 1) {
                                item(key = "user_footer", span = StaggeredGridItemSpan.FullLine) {
                                    PaginationBar(
                                        page = activePage,
                                        totalPages = activeTotalPages,
                                        hasNext = activeHasNext,
                                        loading = pageSwitching,
                                        isExpanded = windowInfo.isExpanded,
                                        onPrev = {
                                            if (selectedTab == 0) loadThreadsPage(activePage - 1, scrollAfterLoad = true)
                                            else loadRepliesPage(activePage - 1, scrollAfterLoad = true)
                                        },
                                        onNext = {
                                            if (selectedTab == 0) loadThreadsPage(activePage + 1, scrollAfterLoad = true)
                                            else loadRepliesPage(activePage + 1, scrollAfterLoad = true)
                                        },
                                        onJumpPage = { target ->
                                            if (selectedTab == 0) loadThreadsPage(target, scrollAfterLoad = true)
                                            else loadRepliesPage(target, scrollAfterLoad = true)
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
}

@Composable
internal fun SxsyUserReplyCard(
    item: UserReplyItem,
    onClick: () -> Unit,
    onBoardClick: ((fid: String, name: String) -> Unit)? = null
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
            if (item.boardName.isNotBlank() || item.timeText.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (item.boardName.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
                            modifier = Modifier.clickable(enabled = item.fid.isNotBlank() && onBoardClick != null) {
                                onBoardClick?.invoke(item.fid, item.boardName)
                            }
                        ) {
                            Text(
                                text = item.boardName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Medium,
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
