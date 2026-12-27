package com.sxsy.nativeapp.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.core.CloudflareChallengeException
import com.sxsy.nativeapp.core.HistoryEntry
import com.sxsy.nativeapp.data.CollectionSummary
import com.sxsy.nativeapp.data.CollectionTab
import com.sxsy.nativeapp.data.ThreadTag
import com.sxsy.nativeapp.ui.components.CompactSubFilterBar
import com.sxsy.nativeapp.ui.components.CookieImportDialog
import com.sxsy.nativeapp.ui.components.PaginationBar
import com.sxsy.nativeapp.ui.components.SectionTabSpec
import com.sxsy.nativeapp.ui.components.SegmentedSectionTabBar
import com.sxsy.nativeapp.ui.components.StatItem
import com.sxsy.nativeapp.ui.components.ThreadSummaryCard
import com.sxsy.nativeapp.ui.components.UserAvatar
import com.sxsy.nativeapp.ui.components.formatBadgeNumber
import com.sxsy.nativeapp.ui.state.MainTabViewModel
import com.sxsy.nativeapp.ui.state.PersonalThreadsCache
import com.sxsy.nativeapp.ui.theme.rememberAdaptiveWindowInfo

val PERSONAL_TAB_KEYS = listOf("thread", "reply", "favorite", "view", "purchase")
private val PERSONAL_TAB_LABELS = listOf("我的主题", "我的回复", "收藏", "足迹", "已购")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    vm: MainTabViewModel,
    onOpenThread: (tid: String, targetPid: String) -> Unit,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onOpenCollection: (ctid: String, name: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenTag: (tag: ThreadTag) -> Unit,
    onOpenTagQuery: (tagId: String, tagName1: String, tagName2: String) -> Unit = { id, n1, _ ->
        onOpenTag(ThreadTag(name = n1, tagId = id))
    },
    onOpenSignIn: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenCreditLog: () -> Unit,
    onOpenTagHub: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val context = LocalContext.current
    val cookieStore = SxsyApp.instance.cookieStore
    val historyStore = SxsyApp.instance.historyStore
    val isLoggedIn by cookieStore.isLoggedIn.collectAsState()
    val combinedHistory by historyStore.combinedHistory.collectAsState()
    val localPurchases by historyStore.purchaseHistory.collectAsState()
    val favoriteTags by historyStore.favoriteTags.collectAsState()
    val tagHistory by historyStore.tagHistory.collectAsState()
    val windowInfo = rememberAdaptiveWindowInfo()

    val selectedTabIdx = vm.profileSubTabIdx.coerceIn(0, PERSONAL_TAB_KEYS.lastIndex)
    val typeKey = PERSONAL_TAB_KEYS[selectedTabIdx]
    val bucket = vm.personalBuckets[typeKey] ?: PersonalThreadsCache()
    val repliesBucket = vm.personalReplies
    val profile = vm.userProfile

    // Sub-filters inside "足迹" (0=全部, 1=帖子, 2=淘专辑) and "收藏" (0=收藏帖子, 1=收藏版块, 2=订阅专辑)
    val historyFilter = vm.profileHistoryFilter
    val favoriteSubTab = vm.profileFavoriteSubTab

    var showImportDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(isLoggedIn, typeKey) {
        vm.ensureProfileLoaded(typeKey)
    }

    val filteredHistory = remember(combinedHistory, historyFilter) {
        when (historyFilter) {
            1 -> combinedHistory.filterIsInstance<HistoryEntry.ThreadItem>()
            2 -> combinedHistory.filterIsInstance<HistoryEntry.CollectionItem>()
            else -> combinedHistory
        }
    }

    val subscribedCollections = remember(vm.collectionBuckets[CollectionTab.MY.key]?.items) {
        val allMy = vm.collectionBuckets[CollectionTab.MY.key]?.items.orEmpty()
        val subs = allMy.filter { it.myCategory == "mysubscribe" }
        subs.ifEmpty { allMy }
    }

    if (showImportDialog) {
        CookieImportDialog(
            onDismiss = { showImportDialog = false },
            onImported = {
                showImportDialog = false
                vm.clearAuthCaches()
                vm.loadProfile(typeKey = typeKey, isRefresh = true, forceProfile = true)
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("退出登录") },
            text = { Text("将清除本地保存的所有 Cookie 登录状态，确定继续吗？") },
            confirmButton = {
                TextButton(onClick = {
                    cookieStore.clearAll()
                    vm.clearAuthCaches()
                    showLogoutDialog = false
                }) { Text("退出") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("取消") }
            }
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("清空本地足迹") },
            text = { Text("确定清除本地保存的所有帖子与淘专辑浏览足迹吗？") },
            confirmButton = {
                TextButton(onClick = {
                    historyStore.clearViews()
                    historyStore.clearTagHistory()
                    showClearHistoryDialog = false
                }) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) { Text("取消") }
            }
        )
    }

    PullToRefreshBox(
        isRefreshing = vm.profileRefreshing,
        onRefresh = { vm.loadProfile(typeKey = typeKey, isRefresh = true, forceProfile = true) },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(windowInfo.feedColumns),
            state = vm.profileGridState,
            contentPadding = PaddingValues(horizontal = windowInfo.horizontalPadding, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(windowInfo.gridSpacing),
            verticalItemSpacing = if (windowInfo.isExpanded) 8.dp else 6.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            item(
                key = "profile_header",
                span = StaggeredGridItemSpan.FullLine,
                contentType = "profile_hero"
            ) {
                val heroGradient = Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.56f),
                        MaterialTheme.colorScheme.surface
                    )
                )
                val unreadBadge = remember(profile?.unreadCounts) {
                    formatBadgeNumber(profile?.unreadCounts?.totalAll ?: 0).ifBlank { null }
                }
                val hasStatsOrCredits = !profile?.credits.isNullOrEmpty() ||
                    !profile?.threadCount.isNullOrBlank() ||
                    !profile?.replyCount.isNullOrBlank()

                val identityRow: @Composable (Modifier) -> Unit = { mod ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = mod) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !profile?.uid.isNullOrBlank()) {
                                    val uid = profile?.uid.orEmpty()
                                    if (uid.isNotBlank()) onOpenUser(uid, profile?.username.orEmpty())
                                }
                        ) {
                            UserAvatar(
                                url = profile?.avatar.orEmpty(),
                                name = profile?.username.orEmpty().ifBlank { "香" },
                                size = if (windowInfo.isExpanded) 56.dp else 52.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = profile?.username.orEmpty().ifBlank { "已登录书友" },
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
                                                text = profile!!.userGroup,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (!profile?.onlineStatus.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer
                                        ) {
                                            Text(
                                                text = profile!!.onlineStatus,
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
                                        if (!profile?.uid.isNullOrBlank()) add("UID: ${profile!!.uid}")
                                        if (!profile?.lastVisit.isNullOrBlank()) add("活跃 ${profile!!.lastVisit}")
                                        if (!profile?.regDate.isNullOrBlank() && windowInfo.isExpanded) add("注册 ${profile!!.regDate}")
                                    }.joinToString(" · ").ifBlank { "正在同步账号状态..." },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!profile?.upgradeTip.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = profile!!.upgradeTip,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { showLogoutDialog = true }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = "退出登录",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                val statsPanel: @Composable (Modifier) -> Unit = { mod ->
                    if (hasStatsOrCredits) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = mod
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (!profile?.threadCount.isNullOrBlank() ||
                                    !profile?.replyCount.isNullOrBlank() ||
                                    !profile?.friendCount.isNullOrBlank()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        SxsyProfileStatCell(
                                            value = profile?.threadCount?.ifBlank { "0" } ?: "-",
                                            label = "主题",
                                            onClick = { vm.profileSubTabIdx = 0 }
                                        )
                                        SxsyProfileStatCell(
                                            value = profile?.replyCount?.ifBlank { "0" } ?: "-",
                                            label = "回帖",
                                            onClick = { vm.profileSubTabIdx = 1 }
                                        )
                                        SxsyProfileStatCell(
                                            value = profile?.friendCount?.ifBlank { "0" } ?: "-",
                                            label = "好友",
                                            onClick = onOpenFriends
                                        )
                                    }
                                    if (!profile?.credits.isNullOrEmpty()) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                        )
                                    }
                                }
                                if (!profile?.credits.isNullOrEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(onClick = onOpenCreditLog)
                                            .padding(vertical = 7.dp, horizontal = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        profile?.credits?.take(4)?.forEach { c ->
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    c.value,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    c.label,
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
                                identityRow(Modifier.weight(1.1f))
                                statsPanel(Modifier.weight(1f))
                            }
                        } else {
                            identityRow(Modifier.fillMaxWidth())
                            if (hasStatsOrCredits) {
                                Spacer(modifier = Modifier.height(10.dp))
                                statsPanel(Modifier.fillMaxWidth())
                            }
                        }

                        Spacer(modifier = Modifier.height(11.dp))

                        val tiles = listOf(
                            Triple(Icons.Outlined.CalendarToday, "签到", null to onOpenSignIn),
                            Triple(Icons.Outlined.NotificationsNone, "消息", unreadBadge to onOpenMessages),
                            Triple(Icons.Outlined.TaskAlt, "任务", null to onOpenTasks),
                            Triple(Icons.AutoMirrored.Outlined.ReceiptLong, "积分流水", null to onOpenCreditLog),
                            Triple(Icons.Outlined.LocalOffer, "标签广场", null to onOpenTagHub),
                            Triple(Icons.Outlined.Campaign, "站点公告", null to onOpenAnnouncements),
                            Triple(Icons.Outlined.Key, "Cookie", null to { showImportDialog = true }),
                            Triple(Icons.Outlined.Settings, "设置", null to onOpenSettings)
                        )

                        if (windowInfo.isExpanded) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                tiles.forEach { (icon, label, pair) ->
                                    QuickActionTile(
                                        icon = icon,
                                        label = label,
                                        badgeText = pair.first,
                                        onClick = pair.second,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        } else {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                tiles.take(4).forEach { (icon, label, pair) ->
                                    QuickActionTile(
                                        icon = icon,
                                        label = label,
                                        badgeText = pair.first,
                                        onClick = pair.second,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth()) {
                                tiles.drop(4).forEach { (icon, label, pair) ->
                                    QuickActionTile(
                                        icon = icon,
                                        label = label,
                                        badgeText = pair.first,
                                        onClick = pair.second,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "personal_tabs", span = StaggeredGridItemSpan.FullLine) {
                val tabSpecs = remember(
                    profile?.threadCount,
                    profile?.replyCount,
                    combinedHistory.size,
                    tagHistory.size,
                    favoriteTags.size,
                    localPurchases.size
                ) {
                    PERSONAL_TAB_KEYS.mapIndexed { idx, key ->
                        val cnt = when (key) {
                            "thread" -> profile?.threadCount?.takeIf { it.isNotBlank() && it != "0" }.orEmpty()
                            "reply" -> profile?.replyCount?.takeIf { it.isNotBlank() && it != "0" }.orEmpty()
                            "favorite" -> if (favoriteTags.isNotEmpty()) "${favoriteTags.size}签" else ""
                            "view" -> {
                                val total = combinedHistory.size + tagHistory.size
                                if (total > 0) total.toString() else ""
                            }
                            "purchase" -> if (localPurchases.isNotEmpty()) localPurchases.size.toString() else ""
                            else -> ""
                        }
                        SectionTabSpec(key = key, label = PERSONAL_TAB_LABELS[idx], countText = cnt)
                    }
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                ) {
                    SegmentedSectionTabBar(
                        tabs = tabSpecs,
                        selectedIndex = selectedTabIdx,
                        isExpanded = windowInfo.isExpanded,
                        onSelect = { vm.profileSubTabIdx = it }
                    )

                    if (typeKey == "view") {
                        val threadCount = combinedHistory.count { it is HistoryEntry.ThreadItem }
                        val colCount = combinedHistory.count { it is HistoryEntry.CollectionItem }
                        CompactSubFilterBar(
                            items = listOf(
                                "0" to "全部 ${combinedHistory.size + tagHistory.size}",
                                "1" to "帖子 $threadCount",
                                "2" to "淘专辑 $colCount",
                                "3" to "标签 ${tagHistory.size}"
                            ),
                            selectedKey = historyFilter.toString(),
                            onSelect = { vm.profileHistoryFilter = it.toIntOrNull() ?: 0 },
                            trailingAction = if (combinedHistory.isNotEmpty() || tagHistory.isNotEmpty()) {
                                {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { showClearHistoryDialog = true }
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "清空",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            } else null
                        )
                    } else if (typeKey == "favorite") {
                        CompactSubFilterBar(
                            items = listOf(
                                "0" to "收藏帖子 ${bucket.items.size}",
                                "1" to "收藏版块 ${vm.favoriteForums.size}",
                                "2" to "订阅专辑 ${subscribedCollections.size}",
                                "3" to "收藏标签 ${favoriteTags.size}"
                            ),
                            selectedKey = favoriteSubTab.toString(),
                            onSelect = { vm.profileFavoriteSubTab = it.toIntOrNull() ?: 0 }
                        )
                    }
                }
            }

            when (typeKey) {
                "thread" -> {
                    when {
                        vm.profileListLoading && bucket.items.isEmpty() -> {
                            item(key = "loading_thread", span = StaggeredGridItemSpan.FullLine) {
                                SxsyProfileLoadingRow()
                            }
                        }
                        vm.profileError != null && bucket.items.isEmpty() -> {
                            item(key = "err_thread", span = StaggeredGridItemSpan.FullLine) {
                                SxsyProfileInlineError(
                                    error = vm.profileError,
                                    onRetry = { vm.loadProfile(typeKey = "thread", isRefresh = true, forceProfile = true) },
                                    onOpenCloudflare = onOpenCloudflare
                                )
                            }
                        }
                        bucket.items.isEmpty() -> {
                            item(key = "empty_thread", span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    "您还没有发表过主题",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                                )
                            }
                        }
                        else -> {
                            items(bucket.items, key = { "my_t_${it.tid}" }) { item ->
                                ThreadSummaryCard(
                                    item = item,
                                    onClick = { onOpenThread(item.tid, "") },
                                    onBoardClick = onOpenBoard,
                                    onAuthorClick = onOpenUser,
                                    onTagClick = onOpenTag
                                )
                            }
                            item(key = "my_t_footer", span = StaggeredGridItemSpan.FullLine) {
                                SxsyProfilePagingFooter(
                                    loadingMore = vm.profileLoadingMore,
                                    hasNext = bucket.hasNext,
                                    page = bucket.page,
                                    totalPages = bucket.totalPages,
                                    isExpanded = windowInfo.isExpanded,
                                    onJumpPage = { target ->
                                        vm.loadProfile(
                                            typeKey = "thread",
                                            isRefresh = false,
                                            forceProfile = false,
                                            page = target,
                                            append = false
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                "reply" -> {
                    when {
                        vm.profileListLoading && repliesBucket.items.isEmpty() -> {
                            item(key = "loading_reply", span = StaggeredGridItemSpan.FullLine) {
                                SxsyProfileLoadingRow()
                            }
                        }
                        vm.profileError != null && repliesBucket.items.isEmpty() -> {
                            item(key = "err_reply", span = StaggeredGridItemSpan.FullLine) {
                                SxsyProfileInlineError(
                                    error = vm.profileError,
                                    onRetry = { vm.loadProfile(typeKey = "reply", isRefresh = true, forceProfile = false) },
                                    onOpenCloudflare = onOpenCloudflare
                                )
                            }
                        }
                        repliesBucket.items.isEmpty() -> {
                            item(key = "empty_reply", span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    "您还没有发表过回复",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                                )
                            }
                        }
                        else -> {
                            items(repliesBucket.items, key = { "my_r_${it.tid}_${it.pid}" }) { item ->
                                SxsyUserReplyCard(
                                    item = item,
                                    onClick = { onOpenThread(item.tid, item.pid) },
                                    onBoardClick = onOpenBoard
                                )
                            }
                            item(key = "my_r_footer", span = StaggeredGridItemSpan.FullLine) {
                                SxsyProfilePagingFooter(
                                    loadingMore = vm.profileLoadingMore,
                                    hasNext = repliesBucket.hasNext,
                                    page = repliesBucket.page,
                                    totalPages = repliesBucket.totalPages,
                                    isExpanded = windowInfo.isExpanded,
                                    onJumpPage = { target ->
                                        vm.loadProfile(
                                            typeKey = "reply",
                                            isRefresh = false,
                                            forceProfile = false,
                                            page = target,
                                            append = false
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                "view" -> {
                    val showTags = historyFilter == 0 || historyFilter == 3
                    val showOther = historyFilter != 3
                    val visibleTags = if (showTags) tagHistory else emptyList()
                    val visibleOther = if (showOther) filteredHistory else emptyList()
                    if (visibleTags.isEmpty() && visibleOther.isEmpty()) {
                        item(key = "empty_history", span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                text = when (historyFilter) {
                                    1 -> "暂无帖子浏览足迹"
                                    2 -> "暂无淘专辑浏览足迹，点开任意淘专辑后会自动保存在这里"
                                    3 -> "暂无标签浏览足迹，点开任意标签后会自动记录页码与进度"
                                    else -> "暂无本地足迹，阅读帖子、淘专辑或标签后将自动保存在这里"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                            )
                        }
                    } else {
                        if (visibleTags.isNotEmpty()) {
                            items(
                                items = visibleTags,
                                key = { "htag_${it.tagKey}" },
                                contentType = { "history_tag" }
                            ) { rec ->
                                SxsyLocalTagBookmarkCard(
                                    record = rec,
                                    visitTimeText = historyStore.formatTagVisitTime(rec.lastVisitedAtMs),
                                    showFavoriteToggle = true,
                                    onClick = { onOpenTagQuery(rec.tagId, rec.tagName, rec.secondTagName) },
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
                        if (visibleOther.isNotEmpty()) {
                            items(
                                items = visibleOther,
                                key = {
                                    when (it) {
                                        is HistoryEntry.ThreadItem -> "ht_${it.summary.tid}"
                                        is HistoryEntry.CollectionItem -> "hc_${it.summary.ctid}"
                                    }
                                },
                                contentType = {
                                    when (it) {
                                        is HistoryEntry.ThreadItem -> "history_thread"
                                        is HistoryEntry.CollectionItem -> "history_col"
                                    }
                                }
                            ) { entry ->
                                when (entry) {
                                    is HistoryEntry.ThreadItem -> {
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            ThreadSummaryCard(
                                                item = entry.summary,
                                                onClick = { onOpenThread(entry.summary.tid, "") },
                                                onBoardClick = onOpenBoard,
                                                onAuthorClick = onOpenUser,
                                                onTagClick = onOpenTag
                                            )
                                            IconButton(
                                                onClick = { historyStore.removeView(entry.summary.tid) },
                                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(28.dp)
                                            ) {
                                                Icon(Icons.Outlined.Close, contentDescription = "删除足迹", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }

                                    is HistoryEntry.CollectionItem -> {
                                        CollectionHistoryCard(
                                            item = entry.summary,
                                            onClick = { onOpenCollection(entry.summary.ctid, entry.summary.name) },
                                            onDelete = { historyStore.removeCollectionView(entry.summary.ctid) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                "favorite" -> {
                    if (favoriteSubTab != 3 && vm.profileListLoading && bucket.items.isEmpty() && vm.favoriteForums.isEmpty() && subscribedCollections.isEmpty()) {
                        item(key = "loading_fav", span = StaggeredGridItemSpan.FullLine) {
                            SxsyProfileLoadingRow()
                        }
                    } else when (favoriteSubTab) {
                        0 -> {
                            if (bucket.items.isEmpty()) {
                                item(key = "empty_fav_thread", span = StaggeredGridItemSpan.FullLine) {
                                    Text("您还没有收藏任何帖子", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp))
                                }
                            } else {
                                items(bucket.items, key = { "fav_t_${it.tid}" }) { item ->
                                    ThreadSummaryCard(
                                        item = item,
                                        onClick = { onOpenThread(item.tid, "") },
                                        onBoardClick = onOpenBoard,
                                        onAuthorClick = onOpenUser,
                                        onTagClick = onOpenTag
                                    )
                                }
                                item(key = "fav_t_footer", span = StaggeredGridItemSpan.FullLine) {
                                    SxsyProfilePagingFooter(
                                        loadingMore = vm.profileLoadingMore,
                                        hasNext = bucket.hasNext,
                                        page = bucket.page,
                                        totalPages = bucket.totalPages,
                                        isExpanded = windowInfo.isExpanded,
                                        onJumpPage = { target ->
                                            vm.loadProfile(
                                                typeKey = "favorite",
                                                isRefresh = false,
                                                forceProfile = false,
                                                page = target,
                                                append = false
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        1 -> {
                            if (vm.favoriteForums.isEmpty()) {
                                item(key = "empty_fav_forum", span = StaggeredGridItemSpan.FullLine) {
                                    Text("您还没有收藏任何版块，可在版块页右上角点击收藏", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp))
                                }
                            } else {
                                items(vm.favoriteForums, key = { "fav_f_${it.fid}" }) { fb ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth().clickable { onOpenBoard(fb.fid, fb.name) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp)) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Outlined.Forum, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(fb.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                            Text("进入", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            if (subscribedCollections.isEmpty()) {
                                item(key = "empty_fav_col", span = StaggeredGridItemSpan.FullLine) {
                                    Text("您还没有订阅任何淘专辑，点进任意淘专辑即可点击「订阅专辑」", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp))
                                }
                            } else {
                                items(subscribedCollections, key = { "fav_c_${it.ctid}" }) { col ->
                                    CollectionCard(
                                        item = col,
                                        showCategoryBadge = true,
                                        onClick = { onOpenCollection(col.ctid, col.name) },
                                        onAuthorClick = onOpenUser
                                    )
                                }
                            }
                        }

                        else -> {
                            if (favoriteTags.isEmpty()) {
                                item(key = "empty_fav_tags", span = StaggeredGridItemSpan.FullLine) {
                                    Text("您还没有本地收藏任何标签，点进任意标签点击右上角星标即可收藏并记录页码进度", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp))
                                }
                            } else {
                                items(favoriteTags, key = { "fav_tag_${it.tagKey}" }) { rec ->
                                    SxsyLocalTagBookmarkCard(
                                        record = rec,
                                        visitTimeText = historyStore.formatTagVisitTime(rec.lastVisitedAtMs),
                                        showFavoriteToggle = false,
                                        onClick = { onOpenTagQuery(rec.tagId, rec.tagName, rec.secondTagName) },
                                        onRemove = {
                                            historyStore.removeTagFavorite(rec.tagKey)
                                            Toast.makeText(context, "已取消收藏标签 #${rec.tagName}", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (localPurchases.isEmpty()) {
                        item(key = "empty_purchase", span = StaggeredGridItemSpan.FullLine) {
                            Text("暂无本地已购记录", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp))
                        }
                    } else {
                        items(localPurchases, key = { "pur_${it.tid}" }) { item ->
                            ThreadSummaryCard(
                                item = item,
                                onClick = { onOpenThread(item.tid, "") },
                                onBoardClick = onOpenBoard,
                                onAuthorClick = onOpenUser,
                                onTagClick = onOpenTag
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SxsyProfileStatCell(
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
            color = MaterialTheme.colorScheme.onSurface,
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
private fun SxsyProfileLoadingRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SxsyProfileInlineError(
    error: Throwable?,
    onRetry: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)
    ) {
        Text(
            text = error?.message ?: "加载失败",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRetry) { Text("重试") }
            if (error is CloudflareChallengeException) {
                OutlinedButton(onClick = { onOpenCloudflare(error.challengeUrl) }) {
                    Text("安全验证")
                }
            }
        }
    }
}

@Composable
private fun SxsyProfilePagingFooter(
    loadingMore: Boolean,
    hasNext: Boolean,
    page: Int,
    totalPages: Int,
    isExpanded: Boolean,
    onJumpPage: (Int) -> Unit
) {
    PaginationBar(
        page = page,
        totalPages = totalPages,
        hasNext = hasNext,
        loading = loadingMore,
        isExpanded = isExpanded,
        onPrev = { onJumpPage((page - 1).coerceAtLeast(1)) },
        onNext = { onJumpPage(page + 1) },
        onJumpPage = onJumpPage
    )
}

@Composable
private fun CollectionHistoryCard(
    item: CollectionSummary,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 26.dp)
                ) {
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Outlined.CollectionsBookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("淘专辑", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(item.authorName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (item.timeText.isNotBlank()) {
                        Text(item.timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(modifier = Modifier.height(7.dp))
                Text(item.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (item.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (item.threadCount.isNotBlank()) StatItem(Icons.Outlined.CollectionsBookmark, "${item.threadCount} 帖")
                    if (item.followCount.isNotBlank()) StatItem(Icons.Outlined.BookmarkBorder, "${item.followCount} 订阅")
                    if (item.commentCount.isNotBlank()) StatItem(Icons.Outlined.ChatBubbleOutline, item.commentCount)
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(28.dp)
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "删除足迹", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    badgeText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 3.dp)
    ) {
        Box {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(imageVector = icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                }
            }
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        color = MaterialTheme.colorScheme.onError,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}
