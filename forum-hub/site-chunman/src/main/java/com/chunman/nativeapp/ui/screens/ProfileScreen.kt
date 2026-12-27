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
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.chunman.nativeapp.ChunmanApp
import com.chunman.nativeapp.data.FavoriteItem
import com.chunman.nativeapp.data.ThreadTag
import com.chunman.nativeapp.ui.components.CompactSubFilterBar
import com.chunman.nativeapp.ui.components.CookieImportDialog
import com.chunman.nativeapp.ui.components.FeedPostCard
import com.chunman.nativeapp.ui.components.LoginRequiredCard
import com.chunman.nativeapp.ui.components.PaginationBar
import com.chunman.nativeapp.ui.components.SectionTabSpec
import com.chunman.nativeapp.ui.components.SegmentedSectionTabBar
import com.chunman.nativeapp.ui.components.UserAvatar
import com.chunman.nativeapp.ui.components.formatBadgeNumber
import com.chunman.nativeapp.ui.state.MainTabViewModel
import com.chunman.nativeapp.ui.state.MyFavoritesCache
import com.chunman.nativeapp.ui.state.MyRepliesCache
import com.chunman.nativeapp.ui.state.MyThreadsCache
import com.chunman.nativeapp.ui.state.PersonalBucketCache
import com.chunman.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import kotlinx.coroutines.launch

val PERSONAL_TAB_KEYS = listOf("thread", "reply", "favorite", "view", "like", "purchase")
private val PERSONAL_TAB_LABELS = listOf("我的帖子", "我的回复", "收藏", "足迹", "点赞", "已购")

private val FAVORITE_TYPE_FILTERS = listOf(
    "all" to "全部",
    "thread" to "帖子",
    "forum" to "版块",
    "group" to "圈子",
    "tag" to "标签"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    vm: MainTabViewModel,
    onOpenThread: (tid: String, targetPid: String) -> Unit,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenFollowUsers: (uid: String, tab: Int, name: String) -> Unit,
    onOpenTag: (tag: ThreadTag) -> Unit = {},
    onOpenSignIn: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenLoginVerify: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val cookieStore = ChunmanApp.instance.cookieStore
    val historyStore = ChunmanApp.instance.historyStore
    val repo = ChunmanApp.instance.repository
    val scope = rememberCoroutineScope()
    val isLoggedIn by cookieStore.isLoggedIn.collectAsState()
    val localViews by historyStore.viewHistory.collectAsState()
    val localPurchases by historyStore.purchaseHistory.collectAsState()
    val favoriteTags by historyStore.favoriteTags.collectAsState()
    val tagHistory by historyStore.tagHistory.collectAsState()
    val windowInfo = rememberAdaptiveWindowInfo()

    val selectedTabIdx = vm.profileSubTabIdx.coerceIn(0, PERSONAL_TAB_KEYS.lastIndex)
    val typeKey = PERSONAL_TAB_KEYS[selectedTabIdx]
    val profile = vm.userProfile

    val myThreadsBucket = vm.myThreadBuckets[vm.myThreadFilter] ?: MyThreadsCache()
    val myRepliesBucket = vm.myReplyBuckets[vm.myReplyFilter] ?: MyRepliesCache()
    val myFavBucket = vm.myFavoriteBuckets[vm.myFavoriteType] ?: MyFavoritesCache()
    val genericBucket = vm.personalBuckets[typeKey] ?: PersonalBucketCache()

    val displayedFeedItems = remember(typeKey, localViews, localPurchases, genericBucket.items) {
        when (typeKey) {
            "view" -> localViews
            "purchase" -> {
                val seen = localPurchases.map { it.tid }.toHashSet()
                localPurchases + genericBucket.items.filter { seen.add(it.tid) }
            }
            else -> genericBucket.items
        }
    }

    var showImportDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(isLoggedIn, typeKey, vm.myThreadFilter, vm.myReplyFilter, vm.myFavoriteType) {
        vm.ensureProfileLoaded(typeKey)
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
            text = { Text("将清除本地保存的所有 Cookie 与登录状态，确定继续吗？") },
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
            text = { Text("确定清除本地保存的所有浏览记录吗？") },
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

    if (!isLoggedIn) {
        LoginRequiredCard(
            title = "登录春满四合院",
            onWebLogin = onOpenLoginVerify,
            onImportCookie = { showImportDialog = true }
        )
        return
    }

    PullToRefreshBox(
        isRefreshing = vm.profileRefreshing,
        onRefresh = { vm.loadProfile(typeKey = typeKey, isRefresh = true, forceProfile = true) },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(windowInfo.feedColumns),
            state = vm.profileGridState,
            contentPadding = PaddingValues(
                horizontal = windowInfo.horizontalPadding,
                vertical = 6.dp
            ),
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
                val unreadBadge = remember(profile?.unreadCounts, profile?.unreadNoticeText) {
                    val count = profile?.unreadCounts?.totalAll ?: 0
                    if (count > 0) formatBadgeNumber(count)
                    else profile?.unreadNoticeText?.takeIf { it.isNotBlank() }?.let {
                        val n = Regex("""\d+""").find(it)?.value?.toIntOrNull() ?: 0
                        if (n > 0) formatBadgeNumber(n) else "新"
                    }
                }
                val keyCredits = remember(profile?.credits) {
                    val all = profile?.credits.orEmpty()
                    val preferred = all.filter {
                        it.label in setOf("积分", "金钱", "金元币", "元", "元宝") &&
                            (it.value != "0" || it.label in setOf("积分", "金钱", "金元币"))
                    }
                    preferred.ifEmpty { all.take(4) }
                }

                val metricsBox: @Composable (Modifier) -> Unit = { boxMod ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = boxMod
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                            ) {
                                ProfileMetricCell(
                                    label = "主题",
                                    value = profile?.threadCount?.ifBlank { "-" } ?: "-",
                                    onClick = { vm.profileSubTabIdx = 0 }
                                )
                                ProfileMetricCell(
                                    label = "回帖",
                                    value = profile?.replyCount?.ifBlank { "-" } ?: "-",
                                    onClick = { vm.profileSubTabIdx = 1 }
                                )
                                ProfileMetricCell(
                                    label = "关注",
                                    value = profile?.followingCount ?: "-",
                                    onClick = {
                                        val uid = profile?.uid.orEmpty()
                                        if (uid.isNotBlank()) onOpenFollowUsers(uid, 0, profile?.username.orEmpty())
                                    }
                                )
                                ProfileMetricCell(
                                    label = "粉丝",
                                    value = profile?.followersCount ?: "-",
                                    onClick = {
                                        val uid = profile?.uid.orEmpty()
                                        if (uid.isNotBlank()) onOpenFollowUsers(uid, 1, profile?.username.orEmpty())
                                    }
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

                val identityRow: @Composable (Modifier) -> Unit = { idMod ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = idMod
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !profile?.uid.isNullOrBlank()) {
                                val uid = profile?.uid.orEmpty()
                                if (uid.isNotBlank()) onOpenUser(uid, profile?.username.orEmpty())
                            }
                    ) {
                        UserAvatar(
                            url = profile?.avatar.orEmpty(),
                            name = profile?.username.orEmpty().ifBlank { "我" },
                            size = if (windowInfo.isExpanded) 56.dp else 52.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = profile?.username.orEmpty().ifBlank { "已登录用户" },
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
                                text = buildList {
                                    if (!profile?.uid.isNullOrBlank()) add("UID: ${profile!!.uid}")
                                    if (!profile?.onlineStatus.isNullOrBlank()) add(profile!!.onlineStatus)
                                    if (!profile?.lastVisit.isNullOrBlank()) add("活跃 ${profile!!.lastVisit}")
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
                        if (windowInfo.isExpanded) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                identityRow(Modifier.weight(1.1f))
                                metricsBox(Modifier.weight(1f))
                            }
                        } else {
                            identityRow(Modifier.fillMaxWidth())
                            Spacer(modifier = Modifier.height(10.dp))
                            metricsBox(Modifier.fillMaxWidth())
                        }

                        Spacer(modifier = Modifier.height(11.dp))

                        val quickActions = listOf(
                            Triple(Icons.Outlined.CalendarToday, "签到", null to onOpenSignIn),
                            Triple(Icons.Outlined.NotificationsNone, "消息", unreadBadge to onOpenMessages),
                            Triple(Icons.Outlined.PersonOutline, "主页", null to {
                                val uid = profile?.uid.orEmpty()
                                if (uid.isNotBlank()) onOpenUser(uid, profile?.username.orEmpty())
                                else Toast.makeText(context, "正在加载账号信息，请稍候", Toast.LENGTH_SHORT).show()
                            }),
                            Triple(Icons.Outlined.Key, "Cookie", null to { showImportDialog = true }),
                            Triple(Icons.Outlined.Settings, "设置", null to onOpenSettings),
                            Triple(Icons.AutoMirrored.Outlined.Logout, "退出", null to { showLogoutDialog = true })
                        )

                        if (windowInfo.isExpanded) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                quickActions.forEach { (icon, label, pair) ->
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
                            // 3x2 balanced grid on folded cover screens so tiles never crowd or clip
                            Row(modifier = Modifier.fillMaxWidth()) {
                                quickActions.take(3).forEach { (icon, label, pair) ->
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
                                quickActions.drop(3).forEach { (icon, label, pair) ->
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
                    localViews.size,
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
                                val total = localViews.size + tagHistory.size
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

                    when (typeKey) {
                        "thread" -> CompactSubFilterBar(
                            items = THREAD_STATUS_FILTERS,
                            selectedKey = vm.myThreadFilter,
                            onSelect = { vm.myThreadFilter = it }
                        )

                        "reply" -> CompactSubFilterBar(
                            items = REPLY_STATUS_FILTERS,
                            selectedKey = vm.myReplyFilter,
                            onSelect = { vm.myReplyFilter = it }
                        )

                        "favorite" -> CompactSubFilterBar(
                            items = FAVORITE_TYPE_FILTERS.map { (k, label) ->
                                if (k == "tag" && favoriteTags.isNotEmpty()) k to "$label (${favoriteTags.size})"
                                else k to label
                            },
                            selectedKey = vm.myFavoriteType,
                            onSelect = { vm.myFavoriteType = it }
                        )

                        "view" -> CompactSubFilterBar(
                            items = listOf(
                                "all" to "全部 ${localViews.size + tagHistory.size}",
                                "thread" to "帖子 ${localViews.size}",
                                "tag" to "标签 ${tagHistory.size}"
                            ),
                            selectedKey = vm.profileHistoryFilter,
                            onSelect = { vm.profileHistoryFilter = it },
                            trailingAction = if (localViews.isNotEmpty() || tagHistory.isNotEmpty()) {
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
                    }
                }
            }

            when (typeKey) {
                "thread" -> {
                    when {
                        vm.profileListLoading && myThreadsBucket.items.isEmpty() -> {
                            item(key = "loading_threads", span = StaggeredGridItemSpan.FullLine) {
                                ProfileListLoadingRow()
                            }
                        }
                        vm.profileError != null && myThreadsBucket.items.isEmpty() -> {
                            item(key = "err_threads", span = StaggeredGridItemSpan.FullLine) {
                                ProfileInlineError(
                                    message = vm.profileError?.message ?: "加载我的帖子失败",
                                    onRetry = { vm.loadProfile(typeKey = "thread", isRefresh = true, forceProfile = true) }
                                )
                            }
                        }
                        myThreadsBucket.items.isEmpty() -> {
                            item(key = "empty_threads", span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    text = "当前状态下暂无已发帖子",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                                )
                            }
                        }
                        else -> {
                            items(
                                items = myThreadsBucket.items,
                                key = { "myt_${vm.myThreadFilter}_${it.tid}" },
                                contentType = { "my_thread" }
                            ) { item ->
                                UserThreadItemCard(
                                    item = item,
                                    onClick = { onOpenThread(item.tid, "") }
                                )
                            }
                            item(key = "myt_footer", span = StaggeredGridItemSpan.FullLine) {
                                ProfilePagingFooter(
                                    loadingMore = vm.profileLoadingMore,
                                    hasNext = myThreadsBucket.hasNext,
                                    page = myThreadsBucket.page,
                                    totalPages = myThreadsBucket.totalPages,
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
                        vm.profileListLoading && myRepliesBucket.items.isEmpty() -> {
                            item(key = "loading_replies", span = StaggeredGridItemSpan.FullLine) {
                                ProfileListLoadingRow()
                            }
                        }
                        vm.profileError != null && myRepliesBucket.items.isEmpty() -> {
                            item(key = "err_replies", span = StaggeredGridItemSpan.FullLine) {
                                ProfileInlineError(
                                    message = vm.profileError?.message ?: "加载我的回复失败",
                                    onRetry = { vm.loadProfile(typeKey = "reply", isRefresh = true, forceProfile = false) }
                                )
                            }
                        }
                        myRepliesBucket.items.isEmpty() -> {
                            item(key = "empty_replies", span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    text = "当前状态下暂无回复记录",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                                )
                            }
                        }
                        else -> {
                            items(
                                items = myRepliesBucket.items,
                                key = { "myr_${vm.myReplyFilter}_${it.tid}_${it.pid}" },
                                contentType = { "my_reply" }
                            ) { item ->
                                UserReplyItemCard(
                                    item = item,
                                    onClick = { onOpenThread(item.tid, item.pid) }
                                )
                            }
                            item(key = "myr_footer", span = StaggeredGridItemSpan.FullLine) {
                                ProfilePagingFooter(
                                    loadingMore = vm.profileLoadingMore,
                                    hasNext = myRepliesBucket.hasNext,
                                    page = myRepliesBucket.page,
                                    totalPages = myRepliesBucket.totalPages,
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

                "favorite" -> {
                    when {
                        vm.myFavoriteType == "tag" -> {
                            if (favoriteTags.isEmpty()) {
                                item(key = "empty_fav_tags", span = StaggeredGridItemSpan.FullLine) {
                                    Text(
                                        text = "暂无本地收藏的标签，点进任意标签后点击右上角星标即可收藏并记录浏览页码",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                                    )
                                }
                            } else {
                                items(
                                    items = favoriteTags,
                                    key = { "fav_tag_${it.tagKey}" },
                                    contentType = { "fav_tag" }
                                ) { rec ->
                                    LocalTagBookmarkCard(
                                        record = rec,
                                        visitTimeText = historyStore.formatTagVisitTime(rec.lastVisitedAtMs),
                                        showFavoriteToggle = false,
                                        onClick = { onOpenTag(ThreadTag(name = rec.tagName, url = rec.tagUrl)) },
                                        onRemove = {
                                            historyStore.removeTagFavorite(rec.tagKey)
                                            Toast.makeText(context, "已取消收藏标签 #${rec.tagName}", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            }
                        }
                        vm.profileListLoading && myFavBucket.items.isEmpty() -> {
                            item(key = "loading_fav", span = StaggeredGridItemSpan.FullLine) {
                                ProfileListLoadingRow()
                            }
                        }
                        vm.profileError != null && myFavBucket.items.isEmpty() -> {
                            item(key = "err_fav", span = StaggeredGridItemSpan.FullLine) {
                                ProfileInlineError(
                                    message = vm.profileError?.message ?: "加载收藏失败",
                                    onRetry = { vm.loadProfile(typeKey = "favorite", isRefresh = true, forceProfile = false) }
                                )
                            }
                        }
                        myFavBucket.items.isEmpty() -> {
                            item(key = "empty_fav", span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    text = "暂无收藏内容",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                                )
                            }
                        }
                        else -> {
                            items(
                                items = myFavBucket.items,
                                key = { "fav_${vm.myFavoriteType}_${it.favId.ifBlank { it.targetId }}" },
                                contentType = { "my_fav" }
                            ) { fav ->
                                FavoriteItemCard(
                                    item = fav,
                                    onClick = {
                                        if (fav.isBoard) onOpenBoard(fav.targetId, fav.title)
                                        else onOpenThread(fav.targetId, "")
                                    },
                                    onDelete = {
                                        val fh = myFavBucket.formHash.ifBlank { profile?.formHash.orEmpty() }
                                        if (fav.favId.isNotBlank() && fh.isNotBlank()) {
                                            scope.launch {
                                                val res = repo.deleteFavorite(fav.favId, fh)
                                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                                if (res.success) vm.removeFavoriteFromCache(fav.favId)
                                            }
                                        }
                                    }
                                )
                            }
                            item(key = "fav_footer", span = StaggeredGridItemSpan.FullLine) {
                                ProfilePagingFooter(
                                    loadingMore = vm.profileLoadingMore,
                                    hasNext = myFavBucket.hasNext,
                                    page = myFavBucket.page,
                                    totalPages = myFavBucket.totalPages,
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
                }

                "view" -> {
                    val showTags = vm.profileHistoryFilter == "all" || vm.profileHistoryFilter == "tag"
                    val showThreads = vm.profileHistoryFilter == "all" || vm.profileHistoryFilter == "thread"
                    val visibleTags = if (showTags) tagHistory else emptyList()
                    val visibleThreads = if (showThreads) localViews else emptyList()
                    if (visibleTags.isEmpty() && visibleThreads.isEmpty()) {
                        item(key = "empty_view_list", span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                text = when (vm.profileHistoryFilter) {
                                    "tag" -> "暂无标签浏览足迹，点开任意标签后会自动记录页码与进度"
                                    "thread" -> "暂无帖子浏览足迹，打开任意帖子后将自动记录在这里"
                                    else -> "暂无本地足迹，打开任意帖子或标签后将自动记录在这里"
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
                                key = { "view_tag_${it.tagKey}" },
                                contentType = { "view_tag" }
                            ) { rec ->
                                LocalTagBookmarkCard(
                                    record = rec,
                                    visitTimeText = historyStore.formatTagVisitTime(rec.lastVisitedAtMs),
                                    showFavoriteToggle = true,
                                    onClick = { onOpenTag(ThreadTag(name = rec.tagName, url = rec.tagUrl)) },
                                    onToggleFavorite = {
                                        val nowFav = historyStore.toggleTagFavorite(
                                            tagUrl = rec.tagUrl,
                                            tagName = rec.tagName,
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
                        if (visibleThreads.isNotEmpty()) {
                            items(
                                items = visibleThreads,
                                key = { "view_${it.tid}" },
                                contentType = { "profile_post" }
                            ) { post ->
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    FeedPostCard(
                                        post = post,
                                        onClick = { onOpenThread(post.tid, "") },
                                        onBoardClick = onOpenBoard
                                    )
                                    IconButton(
                                        onClick = { historyStore.removeView(post.tid) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = "删除足迹",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (vm.profileListLoading && displayedFeedItems.isEmpty()) {
                        item(key = "loading_list", span = StaggeredGridItemSpan.FullLine) {
                            ProfileListLoadingRow()
                        }
                    } else if (displayedFeedItems.isEmpty()) {
                        item(key = "empty_list", span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                text = when (typeKey) {
                                    "purchase" -> "暂无已购记录，在 App 内购买的帖子会自动保存在这里"
                                    else -> "暂无${PERSONAL_TAB_LABELS[selectedTabIdx]}记录"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                            )
                        }
                    } else {
                        items(
                            items = displayedFeedItems,
                            key = { "${typeKey}_${it.tid}" },
                            contentType = { "profile_post" }
                        ) { post ->
                            FeedPostCard(
                                post = post,
                                onClick = { onOpenThread(post.tid, "") },
                                onBoardClick = onOpenBoard
                            )
                        }
                        if (genericBucket.totalPages > 1 || genericBucket.page > 1) {
                            item(key = "feed_footer_$typeKey", span = StaggeredGridItemSpan.FullLine) {
                                ProfilePagingFooter(
                                    loadingMore = vm.profileLoadingMore,
                                    hasNext = genericBucket.page < genericBucket.totalPages,
                                    page = genericBucket.page,
                                    totalPages = genericBucket.totalPages,
                                    isExpanded = windowInfo.isExpanded,
                                    onJumpPage = { target ->
                                        vm.loadProfile(
                                            typeKey = typeKey,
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
            }
        }
    }
}

@Composable
private fun FavoriteItemCard(
    item: FavoriteItem,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (item.isBoard) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (item.isBoard) Icons.Outlined.Forum else Icons.Outlined.BookmarkBorder,
                        contentDescription = null,
                        tint = if (item.isBoard) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.typeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    if (item.timeText.isNotBlank()) {
                        Text(
                            text = "· ${item.timeText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (item.favId.isNotBlank()) {
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "取消收藏",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileListLoadingRow() {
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
private fun ProfileInlineError(message: String, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)
    ) {
        Text(text = message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onRetry) { Text("重试") }
    }
}

@Composable
private fun ProfilePagingFooter(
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
private fun ProfileMetricCell(
    label: String,
    value: String,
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
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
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
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
    }
}
