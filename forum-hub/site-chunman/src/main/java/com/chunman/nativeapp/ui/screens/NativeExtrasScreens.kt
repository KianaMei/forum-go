package com.chunman.nativeapp.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.chunman.nativeapp.ChunmanApp
import com.chunman.nativeapp.core.HistoryStore
import com.chunman.nativeapp.core.LocalTagRecord
import com.chunman.nativeapp.data.FollowUserItem
import com.chunman.nativeapp.data.FollowUsersPage
import com.chunman.nativeapp.data.FriendListPage
import com.chunman.nativeapp.data.FriendUserItem
import com.chunman.nativeapp.data.MessageUnreadCounts
import com.chunman.nativeapp.data.NoticeItem
import com.chunman.nativeapp.data.PmChatPage
import com.chunman.nativeapp.data.PmItem
import com.chunman.nativeapp.data.PmMessageItem
import com.chunman.nativeapp.data.SignInDetail
import com.chunman.nativeapp.data.TagThreadsPage
import com.chunman.nativeapp.data.ThreadMeta
import com.chunman.nativeapp.data.ThreadSummary
import com.chunman.nativeapp.data.ThreadTag
import com.chunman.nativeapp.ui.components.LoadingView
import com.chunman.nativeapp.ui.components.PaginationBar
import com.chunman.nativeapp.ui.components.SectionTabSpec
import com.chunman.nativeapp.ui.components.SegmentedSectionTabBar
import com.chunman.nativeapp.ui.components.StatItem
import com.chunman.nativeapp.ui.components.StateErrorView
import com.chunman.nativeapp.ui.components.ThreadSummaryCard
import com.chunman.nativeapp.ui.components.TnCodeCaptchaDialog
import com.chunman.nativeapp.ui.components.UserAvatar
import com.chunman.nativeapp.ui.state.MainTabViewModel
import com.chunman.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignInScreen(
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit = {}
) {
    val context = LocalContext.current
    val container = remember { ChunmanApp.instance }
    val repo = container.repository
    val scope = rememberCoroutineScope()
    val shieldVerifiedTick by container.shieldCoordinator.verifiedTick.collectAsState()
    val initialShieldTick = remember { shieldVerifiedTick }

    var detail by remember { mutableStateOf<SignInDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var signing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            runCatching { repo.fetchSignInDetail() }
                .onSuccess {
                    detail = it
                    val hint = if (it.streakDays.isNotBlank() && it.streakDays != "0") "连签${it.streakDays}天" else ""
                    container.syncSignInStatus(it.isSigned, hint)
                    if (it.username.isNotBlank()) {
                        container.syncProfileMeta(it.username, "", it.avatar)
                    }
                }
                .onFailure { if (detail == null) error = it }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    LaunchedEffect(shieldVerifiedTick) {
        if (shieldVerifiedTick > initialShieldTick && error != null) load()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("每日签到", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { load() }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                loading && detail == null -> LoadingView("正在加载签到状态...")
                error != null && detail == null -> StateErrorView(
                    error = error,
                    onRetry = { load() },
                    onOpenSettings = onOpenSettings,
                    onOpenShieldVerify = onOpenShieldVerify
                )
                detail != null -> {
                    val data = detail!!
                    val heroGradient = Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(heroGradient)
                                        .padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    UserAvatar(
                                        url = data.avatar,
                                        name = data.username.ifBlank { "我" },
                                        size = 64.dp
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    if (data.username.isNotBlank()) {
                                        Text(
                                            text = data.username,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }

                                    Button(
                                        enabled = !data.isSigned && !signing && data.formHash.isNotBlank(),
                                        onClick = {
                                            signing = true
                                            scope.launch {
                                                val res = repo.performDailySignIn(data.formHash)
                                                signing = false
                                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                                load()
                                                if (res.success) onSignedIn()
                                            }
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 10.dp)
                                    ) {
                                        if (data.isSigned) {
                                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("今日已签到")
                                        } else {
                                            Text(if (signing) "签到中..." else "立即签到")
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(18.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        SignStatCell("最近奖励", data.recentReward)
                                        SignStatCell("签到等级", data.signLevel)
                                        SignStatCell("连续签到", "${data.streakDays}天")
                                        SignStatCell("累计签到", data.totalDays)
                                    }
                                }
                            }
                        }

                        if (data.todayTotalUsers.isNotBlank() || data.yesterdayTotalUsers.isNotBlank() || data.recordHighUsers.isNotBlank()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("全站签到概况", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            SignStatCell("今日签到人数", data.todayTotalUsers.ifBlank { "-" })
                                            SignStatCell("昨日签到人数", data.yesterdayTotalUsers.ifBlank { "-" })
                                            SignStatCell("历史最高", data.recordHighUsers.ifBlank { "-" })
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

@Composable
private fun SignStatCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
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

private val NOTICE_TABS = listOf(
    "pm" to "站内私信",
    "announce" to "公共消息",
    "mypost" to "帖子提醒",
    "interactive" to "坛友互动",
    "system" to "系统提醒",
    "app" to "应用提醒"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    tabVm: MainTabViewModel,
    currentUid: String = "",
    initialUnreadCounts: MessageUnreadCounts = MessageUnreadCounts(),
    onBack: () -> Unit,
    onOpenThread: (tid: String, targetPid: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenPmChat: (uid: String, name: String) -> Unit,
    onUnreadChanged: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit = {}
) {
    val context = LocalContext.current
    val repo = ChunmanApp.instance.repository
    val scope = rememberCoroutineScope()
    val windowInfo = rememberAdaptiveWindowInfo()
    val msgState = tabVm.messagesCache
    val shieldVerifiedTick by ChunmanApp.instance.shieldCoordinator.verifiedTick.collectAsState()
    val initialShieldTick = remember { shieldVerifiedTick }

    var selectedIdx by msgState.selectedIdxState
    var initializedUnread by msgState.initializedUnreadState
    var unreadCounts by msgState.unreadCountsState
    val loadedCounts = msgState.loadedCounts
    val visitedTabKeys = msgState.visitedTabKeys

    val activeKeyNow = NOTICE_TABS[selectedIdx].first
    val isPmTabNow = activeKeyNow == "pm" || activeKeyNow == "announce"
    val pms = msgState.pmBuckets[activeKeyNow].orEmpty()
    val notices = msgState.noticeBuckets[activeKeyNow].orEmpty()
    val activeGridState = msgState.getGridState(activeKeyNow)

    var loading by remember {
        mutableStateOf(
            if (isPmTabNow) !msgState.pmBuckets.containsKey(activeKeyNow)
            else !msgState.noticeBuckets.containsKey(activeKeyNow)
        )
    }
    var error by remember { mutableStateOf<Throwable?>(null) }

    var showComposeDialog by remember { mutableStateOf(false) }
    var composeRecipient by remember { mutableStateOf("") }
    var composeMessage by remember { mutableStateOf("") }
    var composeSending by remember { mutableStateOf(false) }
    var showComposeCaptcha by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { onUnreadChanged() }
    }

    fun loadTab(idx: Int, forceRefresh: Boolean = false) {
        val key = NOTICE_TABS[idx].first
        val isPm = key == "pm" || key == "announce"
        val hasCached = if (isPm) msgState.pmBuckets.containsKey(key) else msgState.noticeBuckets.containsKey(key)
        if (!forceRefresh && hasCached) {
            loading = false
            error = null
            return
        }
        scope.launch {
            if (!hasCached || forceRefresh) loading = true
            error = null
            when (key) {
                "pm" -> runCatching { repo.fetchPmList("privatepm") }
                    .onSuccess {
                        msgState.pmBuckets[key] = it
                        loadedCounts[key] = it.size
                        visitedTabKeys[key] = true
                    }
                    .onFailure { if (!hasCached) error = it }
                "announce" -> runCatching { repo.fetchPmList("announcepm") }
                    .onSuccess {
                        msgState.pmBuckets[key] = it
                        loadedCounts[key] = it.size
                        visitedTabKeys[key] = true
                    }
                    .onFailure { if (!hasCached) error = it }
                else -> runCatching { repo.fetchNotices(key) }
                    .onSuccess {
                        msgState.noticeBuckets[key] = it
                        loadedCounts[key] = it.size
                        visitedTabKeys[key] = true
                    }
                    .onFailure { if (!hasCached) error = it }
            }
            loading = false
        }
    }

    // Fetch exact read-only unread breakdown FIRST so every tab shows its real unread badge,
    // and auto-select the first tab that actually has unread messages on initial entry.
    LaunchedEffect(Unit) {
        if (!initializedUnread && unreadCounts.totalAll == 0 && initialUnreadCounts.totalAll > 0) {
            unreadCounts = initialUnreadCounts
        }
        val fresh = runCatching { repo.fetchMessageUnreadCounts(currentUid) }.getOrNull()
        if (fresh != null) {
            unreadCounts = fresh
        }
        if (!initializedUnread) {
            val firstUnreadIdx = NOTICE_TABS.indexOfFirst { (k, _) -> unreadCounts.countForKey(k) > 0 }
            if (firstUnreadIdx >= 0 && firstUnreadIdx != selectedIdx) {
                selectedIdx = firstUnreadIdx
            }
            initializedUnread = true
        }
    }

    LaunchedEffect(selectedIdx, initializedUnread) {
        if (initializedUnread) {
            loadTab(selectedIdx, forceRefresh = false)
        }
    }

    LaunchedEffect(shieldVerifiedTick) {
        if (shieldVerifiedTick > initialShieldTick && error != null) {
            loadTab(selectedIdx, forceRefresh = true)
        }
    }

    fun submitNewPm(captchaToken: String = "") {
        val toName = composeRecipient.trim()
        val msg = composeMessage.trim()
        if (toName.isEmpty() || msg.isEmpty()) return
        composeSending = true
        scope.launch {
            val res = repo.sendPm(
                toUid = "",
                toUsername = toName,
                message = msg,
                captchaToken = captchaToken
            )
            composeSending = false
            if (res.success) {
                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                showComposeDialog = false
                composeRecipient = ""
                composeMessage = ""
                selectedIdx = 0
                loadTab(0, forceRefresh = true)
            } else if (res.requiresCaptcha) {
                showComposeCaptcha = true
            } else {
                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (showComposeCaptcha) {
        TnCodeCaptchaDialog(
            onDismiss = { showComposeCaptcha = false },
            onVerified = { token ->
                showComposeCaptcha = false
                submitNewPm(captchaToken = token)
            }
        )
    }

    if (showComposeDialog) {
        AlertDialog(
            onDismissRequest = { if (!composeSending) showComposeDialog = false },
            title = { Text("发送新私信") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = composeRecipient,
                        onValueChange = { composeRecipient = it },
                        label = { Text("收件人用户名") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = composeMessage,
                        onValueChange = { composeMessage = it },
                        label = { Text("私信内容") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !composeSending && composeRecipient.isNotBlank() && composeMessage.isNotBlank(),
                    onClick = { submitNewPm() }
                ) {
                    Text(if (composeSending) "发送中..." else "发送")
                }
            },
            dismissButton = {
                TextButton(enabled = !composeSending, onClick = { showComposeDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    val tabSpecs = NOTICE_TABS.map { (key, label) ->
        val unread = unreadCounts.countForKey(key)
        val loaded = loadedCounts[key] ?: 0
        SectionTabSpec(
            key = key,
            label = label,
            countText = if (unread == 0 && loaded > 0) loaded.toString() else "",
            unreadCount = unread
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val totalUnread = unreadCounts.totalAll
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("消息与私信", style = MaterialTheme.typography.titleMedium)
                        if (totalUnread > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = "${totalUnread} 条未读",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showComposeDialog = true }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "写私信")
                    }
                    IconButton(onClick = {
                        scope.launch {
                            runCatching { repo.fetchMessageUnreadCounts(currentUid) }
                                .onSuccess { unreadCounts = it }
                            onUnreadChanged()
                        }
                        loadTab(selectedIdx, forceRefresh = true)
                    }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SegmentedSectionTabBar(
                tabs = tabSpecs,
                selectedIndex = selectedIdx,
                isExpanded = windowInfo.isExpanded,
                onSelect = { nextIdx ->
                    if (nextIdx != selectedIdx) {
                        val leavingKey = NOTICE_TABS[selectedIdx].first
                        if (visitedTabKeys[leavingKey] == true && unreadCounts.countForKey(leavingKey) > 0) {
                            unreadCounts = unreadCounts.clearedForKey(leavingKey)
                        }
                        selectedIdx = nextIdx
                    }
                },
                modifier = Modifier.padding(horizontal = windowInfo.horizontalPadding, vertical = 6.dp)
            )

            Box(modifier = Modifier.weight(1f)) {
                val activeKey = NOTICE_TABS[selectedIdx].first
                val isPmTab = activeKey == "pm" || activeKey == "announce"
                when {
                    loading -> LoadingView("正在加载${NOTICE_TABS[selectedIdx].second}...")
                    error != null -> StateErrorView(
                        error = error,
                        onRetry = { loadTab(selectedIdx, forceRefresh = true) },
                        onOpenSettings = onOpenSettings,
                        onOpenShieldVerify = onOpenShieldVerify
                    )
                    isPmTab -> {
                        if (pms.isEmpty()) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize().padding(24.dp)
                            ) {
                                Text(
                                    text = if (activeKey == "announce") "当前没有公共消息" else "当前没有短消息会话",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (activeKey == "pm") {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    FilledTonalButton(
                                        onClick = { showComposeDialog = true },
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("发送新私信")
                                    }
                                }
                            }
                        } else {
                            LazyVerticalStaggeredGrid(
                                columns = StaggeredGridCells.Fixed(windowInfo.feedColumns),
                                state = activeGridState,
                                contentPadding = PaddingValues(horizontal = windowInfo.horizontalPadding, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(windowInfo.gridSpacing),
                                verticalItemSpacing = 7.dp,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(pms, key = { "${it.uid}_${it.pmid}_${it.timeText}_${it.excerpt.hashCode()}" }) { pm ->
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(
                                            width = if (pm.isUnread) 1.dp else 0.5.dp,
                                            color = if (pm.isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !pm.isAnnounce && pm.uid.isNotBlank()) {
                                                onOpenPmChat(pm.uid, pm.authorName)
                                            }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(11.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.clickable(enabled = pm.uid.isNotBlank()) {
                                                    onOpenUser(pm.uid, pm.authorName)
                                                }
                                            ) {
                                                UserAvatar(url = pm.avatar, name = pm.authorName, size = 40.dp)
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = pm.authorName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = if (pm.isUnread) FontWeight.Bold else FontWeight.Medium,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (pm.isUnread) {
                                                        Box(
                                                            modifier = Modifier
                                                                .padding(end = 6.dp)
                                                                .size(8.dp)
                                                                .clip(CircleShape)
                                                                .background(MaterialTheme.colorScheme.error)
                                                        )
                                                    }
                                                    Text(
                                                        text = pm.timeText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = pm.excerpt,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        if (notices.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("当前分类暂无提醒", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyVerticalStaggeredGrid(
                                columns = StaggeredGridCells.Fixed(windowInfo.feedColumns),
                                state = activeGridState,
                                contentPadding = PaddingValues(horizontal = windowInfo.horizontalPadding, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(windowInfo.gridSpacing),
                                verticalItemSpacing = 7.dp,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(notices, key = { it.id }) { item ->
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = item.tid.isNotBlank() || item.authorUid.isNotBlank()) {
                                                if (item.tid.isNotBlank()) {
                                                    onOpenThread(item.tid, item.pid)
                                                } else if (item.authorUid.isNotBlank()) {
                                                    onOpenUser(item.authorUid, item.authorName)
                                                }
                                            }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.Top,
                                            modifier = Modifier.padding(11.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.clickable(enabled = item.authorUid.isNotBlank()) {
                                                    onOpenUser(item.authorUid, item.authorName)
                                                }
                                            ) {
                                                UserAvatar(
                                                    url = item.authorAvatar,
                                                    name = item.authorName.ifBlank { "提" },
                                                    size = 36.dp
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                if (item.timeText.isNotBlank()) {
                                                    Text(
                                                        text = item.timeText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Spacer(modifier = Modifier.height(3.dp))
                                                }
                                                Text(
                                                    text = item.bodyText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PmChatScreen(
    toUid: String,
    initialName: String,
    onBack: () -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit = {}
) {
    val context = LocalContext.current
    val repo = ChunmanApp.instance.repository
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val shieldVerifiedTick by ChunmanApp.instance.shieldCoordinator.verifiedTick.collectAsState()
    val initialShieldTick = remember(toUid) { shieldVerifiedTick }

    var chatPage by remember(toUid) { mutableStateOf<PmChatPage?>(null) }
    var messages by remember(toUid) { mutableStateOf<List<PmMessageItem>>(emptyList()) }
    var showAllHistory by rememberSaveable(toUid) { mutableStateOf(false) }
    var loading by remember(toUid) { mutableStateOf(true) }
    var loadingMore by remember(toUid) { mutableStateOf(false) }
    var error by remember(toUid) { mutableStateOf<Throwable?>(null) }
    var draft by remember(toUid) { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var showCaptchaDialog by remember { mutableStateOf(false) }
    var pendingTextForCaptcha by remember { mutableStateOf("") }

    fun load(page: Int = 1, appendOlder: Boolean = false, allMode: Boolean = showAllHistory) {
        scope.launch {
            if (appendOlder) loadingMore = true else loading = true
            if (!appendOlder) error = null
            runCatching { repo.fetchPmChat(toUid = toUid, fallbackName = initialName, showAll = allMode, page = page) }
                .onSuccess { res ->
                    chatPage = res
                    messages = if (appendOlder) {
                        val existingIds = messages.map { it.id }.toHashSet()
                        res.messages.filter { existingIds.add(it.id) } + messages
                    } else {
                        res.messages
                    }
                    if (!appendOlder && messages.isNotEmpty()) {
                        listState.scrollToItem(messages.lastIndex)
                    }
                }
                .onFailure {
                    if (!appendOlder && chatPage == null) error = it
                }
            loading = false
            loadingMore = false
        }
    }

    LaunchedEffect(shieldVerifiedTick) {
        if (shieldVerifiedTick > initialShieldTick && error != null) {
            load(1, appendOlder = false, allMode = showAllHistory)
        }
    }

    fun doSend(text: String, captchaToken: String = "") {
        val clean = text.trim()
        if (clean.isEmpty() || sending) return
        sending = true
        scope.launch {
            val page = chatPage
            val res = repo.sendPm(
                toUid = toUid,
                toUsername = page?.toUsername ?: initialName,
                message = clean,
                formHash = page?.formHash.orEmpty(),
                actionUrl = page?.actionUrl.orEmpty(),
                captchaToken = captchaToken
            )
            sending = false
            if (res.success) {
                draft = ""
                pendingTextForCaptcha = ""
                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                val optimistic = PmMessageItem(
                    id = "local_${System.currentTimeMillis()}",
                    authorUid = page?.currentUid.orEmpty(),
                    authorName = "我",
                    authorAvatar = "",
                    message = clean,
                    timeText = "刚刚",
                    isSelf = true
                )
                messages = messages + optimistic
                listState.scrollToItem(messages.lastIndex)
                load(page = 1, appendOlder = false, allMode = showAllHistory)
            } else if (res.requiresCaptcha) {
                pendingTextForCaptcha = clean
                showCaptchaDialog = true
            } else {
                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(toUid, showAllHistory) { load(1, appendOlder = false, allMode = showAllHistory) }

    if (showCaptchaDialog) {
        TnCodeCaptchaDialog(
            onDismiss = { showCaptchaDialog = false },
            onVerified = { token ->
                showCaptchaDialog = false
                val msgToSend = pendingTextForCaptcha.ifBlank { draft }
                doSend(msgToSend, captchaToken = token)
            }
        )
    }

    val titleName = chatPage?.toUsername?.ifBlank { initialName } ?: initialName.ifBlank { "用户 #$toUid" }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(
                        modifier = Modifier.clickable(enabled = toUid.isNotBlank()) {
                            onOpenUser(toUid, titleName)
                        }
                    ) {
                        Text(
                            text = titleName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (showAllHistory) "全部聊天记录 · 点此查看主页" else "点此查看对方主页",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (chatPage?.hasHistoryLink == true || showAllHistory) {
                        IconButton(onClick = { showAllHistory = !showAllHistory }) {
                            Icon(Icons.Outlined.History, contentDescription = if (showAllHistory) "仅看最近" else "查看全部历史")
                        }
                    }
                    IconButton(onClick = { load(1, appendOlder = false, allMode = showAllHistory) }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && chatPage == null -> LoadingView("正在加载私信会话...")
                    error != null && chatPage == null -> StateErrorView(
                        error = error,
                        onRetry = { load(1, appendOlder = false, allMode = showAllHistory) },
                        onOpenSettings = onOpenSettings,
                        onOpenShieldVerify = onOpenShieldVerify
                    )
                    else -> {
                        val page = chatPage
                        if (messages.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = page?.noticeMessage?.ifBlank { null } ?: "还没有聊天记录，发一条私信打个招呼吧",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (page != null && page.hasNext) {
                                    item(key = "load_older") {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (loadingMore) {
                                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                            } else {
                                                TextButton(onClick = { load(page.page + 1, appendOlder = true) }) {
                                                    Text("加载更早记录")
                                                }
                                            }
                                        }
                                    }
                                }
                                items(messages, key = { it.id }) { msg ->
                                    PmBubbleRow(
                                        msg = msg,
                                        onAvatarClick = {
                                            if (msg.authorUid.isNotBlank()) {
                                                onOpenUser(msg.authorUid, msg.authorName)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding()
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("给 $titleName 发私信...") },
                        maxLines = 4,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f)
                    )
                    FilledIconButton(
                        enabled = !sending && draft.isNotBlank(),
                        onClick = { doSend(draft) },
                        modifier = Modifier.padding(bottom = 4.dp).size(44.dp)
                    ) {
                        if (sending) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "发送")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PmBubbleRow(
    msg: PmMessageItem,
    onAvatarClick: () -> Unit
) {
    Row(
        horizontalArrangement = if (msg.isSelf) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (!msg.isSelf) {
            Box(modifier = Modifier.clickable(onClick = onAvatarClick)) {
                UserAvatar(url = msg.authorAvatar, name = msg.authorName, size = 34.dp)
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column(
            horizontalAlignment = if (msg.isSelf) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = if (msg.isSelf) 16.dp else 4.dp,
                    topEnd = if (msg.isSelf) 4.dp else 16.dp,
                    bottomStart = 16.dp,
                    bottomEnd = 16.dp
                ),
                color = if (msg.isSelf) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = msg.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (msg.isSelf) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
            if (msg.timeText.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = msg.timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowUsersScreen(
    uid: String,
    initialTab: Int,
    userName: String,
    tabVm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenPmChat: (uid: String, name: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit = {}
) {
    val context = LocalContext.current
    val repo = ChunmanApp.instance.repository
    val scope = rememberCoroutineScope()
    val shieldVerifiedTick by ChunmanApp.instance.shieldCoordinator.verifiedTick.collectAsState()
    val initialShieldTick = remember(uid, initialTab) { shieldVerifiedTick }
    val effectiveUid = uid.ifBlank { tabVm.userProfile?.uid.orEmpty() }
    val isSelf = effectiveUid.isBlank() || effectiveUid == tabVm.userProfile?.uid

    val tabDefs = remember(isSelf) {
        if (isSelf) listOf("following" to "关注", "follower" to "粉丝", "friends" to "好友")
        else listOf("following" to "Ta的关注", "follower" to "Ta的粉丝")
    }
    val fuState = remember(effectiveUid, initialTab) {
        tabVm.getFollowUsersState("$effectiveUid|$initialTab", initialTab.coerceIn(0, tabDefs.lastIndex))
    }
    var selectedIdx by fuState.selectedIdxState
    val activeModeNow = tabDefs[selectedIdx.coerceIn(0, tabDefs.lastIndex)].first
    val followPage = fuState.followPages[activeModeNow]
    var friendPage by fuState.friendPageState
    val activeListState = fuState.getListState(activeModeNow)

    var loading by remember {
        mutableStateOf(
            if (activeModeNow == "friends") friendPage == null else followPage == null
        )
    }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    val localFollowMap = remember { mutableStateMapOf<String, Boolean>() }
    val busyUids = remember { mutableStateMapOf<String, Boolean>() }
    var pendingRemoveFriend by remember { mutableStateOf<FriendUserItem?>(null) }

    fun load(page: Int = 1, append: Boolean = false, forceRefresh: Boolean = false) {
        val mode = tabDefs[selectedIdx.coerceIn(0, tabDefs.lastIndex)].first
        if (!append && !forceRefresh) {
            if (mode == "friends" && friendPage != null) {
                loading = false
                error = null
                return
            }
            val cached = fuState.followPages[mode]
            if (mode != "friends" && cached != null && cached.page == page) {
                loading = false
                error = null
                return
            }
        }
        scope.launch {
            val isPageSwitch = !append && mode != "friends" && fuState.followPages[mode] != null
            if (append || isPageSwitch) loadingMore = true else loading = true
            if (!append) error = null
            if (mode == "friends") {
                runCatching { repo.fetchFriendList() }
                    .onSuccess { res ->
                        friendPage = res
                        (res.friends + res.onlineSuggestions).forEach {
                            localFollowMap[it.uid] = tabVm.followedAuthorUids[it.uid] ?: it.isFollowing
                        }
                        fuState.syncedVersion = tabVm.followStateVersion
                    }
                    .onFailure { if (friendPage == null) error = it }
            } else {
                val prev = fuState.followPages[mode]
                runCatching { repo.fetchFollowUsers(effectiveUid, mode = mode, page = page) }
                    .onSuccess { res ->
                        res.items.forEach {
                            localFollowMap[it.uid] = it.isFollowing
                            if (isSelf && mode == "following") {
                                tabVm.syncAuthorFollowFromServer(it.uid, it.isFollowing)
                            }
                        }
                        fuState.followPages[mode] = if (append && prev != null) {
                            val seen = prev.items.map { it.uid }.toHashSet()
                            res.copy(items = prev.items + res.items.filter { seen.add(it.uid) })
                        } else {
                            res
                        }
                        if (!append) {
                            fuState.getListState(mode).scrollToItem(0)
                        }
                        fuState.syncedVersion = tabVm.followStateVersion
                    }
                    .onFailure { if (!append && prev == null) error = it }
            }
            loading = false
            loadingMore = false
        }
    }

    LaunchedEffect(shieldVerifiedTick) {
        if (shieldVerifiedTick > initialShieldTick && error != null) {
            load(1, append = false, forceRefresh = true)
        }
    }

    fun toggleFollow(targetUid: String, currentFollowing: Boolean, formHash: String) {
        if (busyUids[targetUid] == true) return
        busyUids[targetUid] = true
        scope.launch {
            val res = repo.toggleFollowAuthor(targetUid, formHash, currentFollowing)
            busyUids.remove(targetUid)
            if (res.success) {
                localFollowMap[targetUid] = res.isFollowing
                tabVm.onFollowStateChanged(targetUid, res.isFollowing)
                fuState.syncedVersion = tabVm.followStateVersion
            }
            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(effectiveUid, selectedIdx, tabVm.followStateVersion) {
        val mode = tabDefs[selectedIdx.coerceIn(0, tabDefs.lastIndex)].first
        val needsVersionRefresh = isSelf && mode == "following" &&
            fuState.syncedVersion >= 0 &&
            fuState.syncedVersion != tabVm.followStateVersion
        load(1, append = false, forceRefresh = needsVersionRefresh)
    }

    if (pendingRemoveFriend != null) {
        val target = pendingRemoveFriend!!
        AlertDialog(
            onDismissRequest = { pendingRemoveFriend = null },
            title = { Text("删除好友") },
            text = { Text("确定将 ${target.username} 从好友列表中移除吗？") },
            confirmButton = {
                Button(onClick = {
                    pendingRemoveFriend = null
                    scope.launch {
                        val res = repo.removeFriend(target.uid, friendPage?.formHash.orEmpty())
                        Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                        if (res.success) load(1, append = false, forceRefresh = true)
                    }
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveFriend = null }) { Text("取消") }
            }
        )
    }

    val titleText = if (isSelf) "关注与好友" else "${userName.ifBlank { "用户 #$effectiveUid" }} 的关系"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(titleText, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { load(1, append = false, forceRefresh = true) }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                tabDefs.forEachIndexed { idx, (_, label) ->
                    FilterChip(
                        selected = selectedIdx == idx,
                        onClick = { selectedIdx = idx },
                        label = { Text(label) }
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val activeMode = tabDefs[selectedIdx].first
                when {
                    loading && ((activeMode == "friends" && friendPage == null) || (activeMode != "friends" && followPage == null)) ->
                        LoadingView("正在加载列表...")
                    error != null && ((activeMode == "friends" && friendPage == null) || (activeMode != "friends" && followPage == null)) ->
                        StateErrorView(
                            error = error,
                            onRetry = { load(1, append = false, forceRefresh = true) },
                            onOpenSettings = onOpenSettings,
                            onOpenShieldVerify = onOpenShieldVerify
                        )
                    activeMode == "friends" -> {
                        val fp = friendPage
                        LazyColumn(
                            state = activeListState,
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (fp == null || fp.friends.isEmpty()) {
                                item(key = "no_friends") {
                                    Text(
                                        text = "当前暂无好友",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 12.dp)
                                    )
                                }
                            } else {
                                items(fp.friends, key = { "fr_${it.uid}" }) { item ->
                                    FriendRowCard(
                                        item = item,
                                        isFollowing = tabVm.followedAuthorUids[item.uid] ?: localFollowMap[item.uid] ?: item.isFollowing,
                                        busy = busyUids[item.uid] == true,
                                        onOpenUser = { onOpenUser(item.uid, item.username) },
                                        onOpenPm = { onOpenPmChat(item.uid, item.username) },
                                        onToggleFollow = { cur -> toggleFollow(item.uid, cur, fp.formHash) },
                                        onAddOrRemoveFriend = { pendingRemoveFriend = item }
                                    )
                                }
                            }
                            if (!fp?.onlineSuggestions.isNullOrEmpty()) {
                                item(key = "online_header") {
                                    Text(
                                        text = "在线活跃成员",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                    )
                                }
                                items(fp!!.onlineSuggestions, key = { "on_${it.uid}" }) { item ->
                                    FriendRowCard(
                                        item = item,
                                        isFollowing = tabVm.followedAuthorUids[item.uid] ?: localFollowMap[item.uid] ?: item.isFollowing,
                                        busy = busyUids[item.uid] == true,
                                        onOpenUser = { onOpenUser(item.uid, item.username) },
                                        onOpenPm = { onOpenPmChat(item.uid, item.username) },
                                        onToggleFollow = { cur -> toggleFollow(item.uid, cur, fp.formHash) },
                                        onAddOrRemoveFriend = {
                                            scope.launch {
                                                val res = repo.addFriend(item.uid, formHash = fp.formHash)
                                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        val fp = followPage
                        val list = fp?.items.orEmpty()
                        if (list.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("暂无记录", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            val myUid = tabVm.userProfile?.uid.orEmpty()
                            LazyColumn(
                                state = activeListState,
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(list, key = { "fu_${activeMode}_${it.uid}" }) { user ->
                                    val followingNow = tabVm.followedAuthorUids[user.uid] ?: localFollowMap[user.uid] ?: user.isFollowing
                                    val busy = busyUids[user.uid] == true
                                    val isMe = myUid.isNotBlank() && user.uid == myUid
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenUser(user.uid, user.username) }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(12.dp)
                                        ) {
                                            UserAvatar(url = user.avatar, name = user.username, size = 44.dp)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = user.username,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (user.recentAction.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = user.recentAction,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                val statLine = buildList {
                                                    if (user.followersCount.isNotBlank()) add("粉丝 ${user.followersCount}")
                                                    if (user.followingCount.isNotBlank()) add("关注 ${user.followingCount}")
                                                }.joinToString(" · ")
                                                if (statLine.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = statLine,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (!isMe) {
                                                IconButton(onClick = { onOpenPmChat(user.uid, user.username) }) {
                                                    Icon(Icons.Outlined.MailOutline, contentDescription = "发私信", modifier = Modifier.size(18.dp))
                                                }
                                                if (followingNow) {
                                                    FilledTonalButton(
                                                        enabled = !busy,
                                                        onClick = { toggleFollow(user.uid, true, fp?.formHash.orEmpty()) },
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                        shape = RoundedCornerShape(999.dp)
                                                    ) {
                                                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(13.dp))
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Text("已关注", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                } else {
                                                    OutlinedButton(
                                                        enabled = !busy,
                                                        onClick = { toggleFollow(user.uid, false, fp?.formHash.orEmpty()) },
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                        shape = RoundedCornerShape(999.dp)
                                                    ) {
                                                        Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(13.dp))
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Text("关注", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (fp != null) {
                                    item(key = "fu_footer") {
                                        PaginationBar(
                                            page = fp.page,
                                            totalPages = fp.totalPages,
                                            hasNext = fp.hasNext,
                                            loading = loading || loadingMore,
                                            onPrev = {
                                                load((fp.page - 1).coerceAtLeast(1), append = false, forceRefresh = true)
                                            },
                                            onNext = {
                                                load(fp.page + 1, append = false, forceRefresh = true)
                                            },
                                            onJumpPage = { target ->
                                                load(target, append = false, forceRefresh = true)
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
}

@Composable
private fun FriendRowCard(
    item: FriendUserItem,
    isFollowing: Boolean,
    busy: Boolean,
    onOpenUser: () -> Unit,
    onOpenPm: () -> Unit,
    onToggleFollow: (currentlyFollowing: Boolean) -> Unit,
    onAddOrRemoveFriend: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenUser)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            UserAvatar(url = item.avatar, name = item.username, size = 42.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.username, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.statusText.isNotBlank()) {
                    Text(item.statusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onOpenPm) {
                Icon(Icons.Outlined.MailOutline, contentDescription = "发私信", modifier = Modifier.size(18.dp))
            }
            if (item.isFriend) {
                IconButton(onClick = onAddOrRemoveFriend) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除好友", modifier = Modifier.size(18.dp))
                }
            } else {
                IconButton(onClick = onAddOrRemoveFriend) {
                    Icon(Icons.Outlined.GroupAdd, contentDescription = "加好友", modifier = Modifier.size(18.dp))
                }
                if (isFollowing) {
                    FilledTonalButton(
                        enabled = !busy,
                        onClick = { onToggleFollow(true) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(999.dp)
                    ) { Text("已关注", style = MaterialTheme.typography.labelSmall) }
                } else {
                    OutlinedButton(
                        enabled = !busy,
                        onClick = { onToggleFollow(false) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(999.dp)
                    ) { Text("关注", style = MaterialTheme.typography.labelSmall) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagDetailScreen(
    tagUrl: String,
    initialTagName: String,
    tabVm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenThread: (tid: String, targetPid: String) -> Unit,
    onOpenBoard: (fid: String, name: String) -> Unit = { _, _ -> },
    onOpenUser: (uid: String, name: String) -> Unit = { _, _ -> },
    onOpenTag: (tag: ThreadTag) -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit = {}
) {
    val container = remember { ChunmanApp.instance }
    val repo = container.repository
    val historyStore = container.historyStore
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val windowInfo = rememberAdaptiveWindowInfo()
    val shieldVerifiedTick by container.shieldCoordinator.verifiedTick.collectAsState()
    val initialShieldTick = remember(tagUrl, initialTagName) { shieldVerifiedTick }
    val favoriteTags by historyStore.favoriteTags.collectAsState()
    val tagHistory by historyStore.tagHistory.collectAsState()

    val stableCacheKey = remember(tagUrl, initialTagName) {
        HistoryStore.normalizeTagKey(tagUrl, initialTagName).ifBlank { "$tagUrl|$initialTagName" }
    }
    val tagState = remember(stableCacheKey) {
        tabVm.getTagDetailState(stableCacheKey)
    }
    val gridState = tagState.gridState

    var data by tagState.dataState
    var newestFirst by tagState.newestFirstState
    var serverTotalPages by tagState.serverTotalPagesState
    var initializedFromSaved by tagState.initializedFromSavedState
    var resumedBanner by tagState.resumedBannerState
    var lastAnchorTid by tagState.lastAnchorTidState

    var loading by remember(stableCacheKey) { mutableStateOf(tagState.dataState.value == null) }
    var refreshing by remember(stableCacheKey) { mutableStateOf(false) }
    var loadingMore by remember(stableCacheKey) { mutableStateOf(false) }
    var enrichingMeta by remember(stableCacheKey) { mutableStateOf(false) }
    var error by remember(stableCacheKey) { mutableStateOf<Throwable?>(null) }
    var showTagBookmarksDialog by remember { mutableStateOf(false) }

    val resolvedTagTitle = data?.tagName?.ifBlank { initialTagName } ?: initialTagName
    val effectiveTagUrl = data?.tagUrl?.ifBlank { tagUrl } ?: tagUrl
    val currentTagKey = remember(effectiveTagUrl, resolvedTagTitle) {
        HistoryStore.normalizeTagKey(effectiveTagUrl, resolvedTagTitle)
    }
    val isFavorited = remember(favoriteTags, currentTagKey, resolvedTagTitle) {
        favoriteTags.any {
            it.tagKey == currentTagKey ||
                (resolvedTagTitle.isNotBlank() && it.tagName.equals(resolvedTagTitle, ignoreCase = true))
        }
    }

    fun persistProgress(
        pageObj: TagThreadsPage,
        overrideIndex: Int? = null,
        overrideOffset: Int? = null,
        overrideTid: String? = null,
        overrideTitle: String? = null
    ) {
        val threads = pageObj.threads
        val rawIdx = overrideIndex ?: gridState.firstVisibleItemIndex
        val safeIdx = if (threads.isNotEmpty()) rawIdx.coerceIn(0, threads.lastIndex) else 0
        val safeOffset = overrideOffset ?: gridState.firstVisibleItemScrollOffset.coerceAtLeast(0)
        val anchor = threads.getOrNull(safeIdx)
        val tidToSave = overrideTid?.takeIf { it.isNotBlank() } ?: anchor?.tid.orEmpty()
        val titleToSave = overrideTitle?.takeIf { it.isNotBlank() } ?: anchor?.title.orEmpty()
        historyStore.recordTagProgress(
            tagUrl = pageObj.tagUrl.ifBlank { tagUrl },
            tagName = pageObj.tagName.ifBlank { initialTagName },
            page = pageObj.page,
            serverPage = pageObj.serverPage,
            totalPages = pageObj.totalPages,
            newestFirst = pageObj.newestFirst,
            scrollIndex = safeIdx,
            scrollOffset = safeOffset,
            anchorTid = tidToSave,
            anchorTitle = titleToSave,
            itemPosition = if (threads.isNotEmpty()) safeIdx + 1 else 0,
            pageItemCount = threads.size
        )
    }

    fun triggerEnrich(threadsToEnrich: List<ThreadSummary>) {
        if (threadsToEnrich.isEmpty()) return
        scope.launch {
            enrichingMeta = true
            runCatching { tabVm.enrichTagThreadsBatch(threadsToEnrich) }
                .onSuccess { enriched ->
                    val byTid = enriched.associateBy { it.tid }
                    data?.let { cur ->
                        data = cur.copy(
                            threads = cur.threads.map { existing -> byTid[existing.tid] ?: existing }
                        )
                    }
                }
            enrichingMeta = false
        }
    }

    fun load(
        page: Int,
        append: Boolean,
        isRefresh: Boolean = false,
        orderNewestFirst: Boolean = newestFirst,
        explicitServerPage: Int = 0,
        restoreScrollIndex: Int = -1,
        restoreScrollOffset: Int = 0,
        restoreAnchorTid: String = "",
        restoreBannerNote: String? = null
    ) {
        scope.launch {
            val isPageSwitch = !isRefresh && !append && data != null
            when {
                isRefresh -> refreshing = true
                append || isPageSwitch -> loadingMore = true
                else -> loading = true
            }
            if (!append) error = null
            val knownTotal = if (isRefresh || page <= 1 || explicitServerPage > 0) 0 else serverTotalPages
            runCatching {
                repo.fetchTagThreads(
                    tagUrl = tagUrl,
                    tagName = initialTagName,
                    page = page,
                    newestFirst = orderNewestFirst,
                    knownServerTotalPages = knownTotal,
                    explicitServerPage = explicitServerPage
                )
            }
                .onSuccess { res ->
                    serverTotalPages = res.totalPages
                    val seeded = tabVm.applyCachedMetaToTagThreads(res.threads)
                    val seededRes = res.copy(threads = seeded)
                    data = if (append && data != null) {
                        val seen = data!!.threads.map { it.tid }.toHashSet()
                        seededRes.copy(threads = data!!.threads + seeded.filter { seen.add(it.tid) })
                    } else {
                        seededRes
                    }
                    if (!append) {
                        val anchorMatchIdx = if (restoreAnchorTid.isNotBlank()) {
                            seeded.indexOfFirst { it.tid == restoreAnchorTid }
                        } else -1
                        val targetScrollIdx = when {
                            anchorMatchIdx >= 0 -> anchorMatchIdx
                            restoreScrollIndex >= 0 && seeded.isNotEmpty() -> restoreScrollIndex.coerceIn(0, seeded.lastIndex)
                            else -> 0
                        }
                        val targetScrollOffset = if (anchorMatchIdx >= 0) 0 else restoreScrollOffset.coerceAtLeast(0)
                        gridState.scrollToItem(targetScrollIdx, targetScrollOffset)
                        if (restoreBannerNote != null) {
                            resumedBanner = buildString {
                                append("已续看：第 ${seededRes.page} / ${seededRes.totalPages} 页")
                                if (targetScrollIdx > 0 || anchorMatchIdx >= 0) {
                                    append(" · 第 ${targetScrollIdx + 1} 条")
                                }
                                if (restoreBannerNote.isNotBlank()) {
                                    append("（$restoreBannerNote）")
                                }
                            }
                        } else {
                            resumedBanner = null
                        }
                        persistProgress(
                            pageObj = seededRes,
                            overrideIndex = targetScrollIdx,
                            overrideOffset = targetScrollOffset,
                            overrideTid = seeded.getOrNull(targetScrollIdx)?.tid.orEmpty(),
                            overrideTitle = seeded.getOrNull(targetScrollIdx)?.title.orEmpty()
                        )
                    }
                    triggerEnrich(seeded)
                }
                .onFailure {
                    if (!append && data == null) error = it
                }
            loading = false
            refreshing = false
            loadingMore = false
        }
    }

    LaunchedEffect(stableCacheKey) {
        val existing = data
        if (existing == null || !initializedFromSaved) {
            initializedFromSaved = true
            val saved = historyStore.getTagRecord(tagUrl, initialTagName)
            if (saved != null) {
                newestFirst = saved.newestFirst
                lastAnchorTid = saved.lastAnchorTid
                val hasProgress = saved.lastPage > 1 || saved.scrollIndex > 0 || saved.lastAnchorTid.isNotBlank()
                if (hasProgress) {
                    load(
                        page = saved.lastPage,
                        append = false,
                        orderNewestFirst = saved.newestFirst,
                        explicitServerPage = saved.lastServerPage,
                        restoreScrollIndex = saved.scrollIndex,
                        restoreScrollOffset = saved.scrollOffset,
                        restoreAnchorTid = saved.lastAnchorTid,
                        restoreBannerNote = saved.lastAnchorTitle.take(18)
                    )
                } else {
                    load(1, append = false, orderNewestFirst = saved.newestFirst)
                }
            } else {
                newestFirst = true
                load(1, append = false, orderNewestFirst = true)
            }
        } else {
            loading = false
            val needsEnrich = existing.threads.filter { item ->
                val meta = tabVm.threadMetaCache[item.tid]
                meta == null || !meta.hasImagesChecked
            }
            if (needsEnrich.isNotEmpty()) {
                triggerEnrich(needsEnrich)
            }
        }
    }

    // Automatically persist reading step whenever scrolling settles on a loaded page
    LaunchedEffect(gridState, data) {
        val currentPageObj = data ?: return@LaunchedEffect
        snapshotFlow { gridState.isScrollInProgress }
            .collect { scrolling ->
                if (!scrolling && !loading && !loadingMore && currentPageObj.threads.isNotEmpty()) {
                    persistProgress(currentPageObj)
                }
            }
    }

    DisposableEffect(stableCacheKey) {
        onDispose {
            data?.takeIf { it.threads.isNotEmpty() }?.let { cur ->
                persistProgress(cur)
            }
        }
    }

    LaunchedEffect(shieldVerifiedTick) {
        if (shieldVerifiedTick > initialShieldTick && error != null) {
            load(1, append = false, isRefresh = data != null)
        }
    }

    if (showTagBookmarksDialog) {
        TagBookmarksBrowserDialog(
            favoriteTags = favoriteTags,
            tagHistory = tagHistory,
            currentTagKey = currentTagKey,
            formatTime = historyStore::formatTagVisitTime,
            onDismiss = { showTagBookmarksDialog = false },
            onSelectTag = { rec ->
                showTagBookmarksDialog = false
                if (rec.tagKey != currentTagKey) {
                    onOpenTag(ThreadTag(name = rec.tagName, url = rec.tagUrl))
                }
            },
            onToggleFavorite = { rec ->
                historyStore.toggleTagFavorite(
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
            },
            onRemoveHistory = { rec -> historyStore.removeTagHistory(rec.tagKey) }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "#$resolvedTagTitle",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                        data?.let { cur ->
                            Text(
                                text = "第 ${cur.page} / ${cur.totalPages} 页 · ${if (newestFirst) "最新优先" else "最早优先"}",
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
                    IconButton(
                        onClick = {
                            val cur = data
                            val idx = gridState.firstVisibleItemIndex.coerceAtLeast(0)
                            val anchor = cur?.threads?.getOrNull(idx)
                            val nowFav = historyStore.toggleTagFavorite(
                                tagUrl = effectiveTagUrl,
                                tagName = resolvedTagTitle,
                                currentPage = cur?.page ?: 1,
                                serverPage = cur?.serverPage ?: 1,
                                totalPages = cur?.totalPages ?: 1,
                                newestFirst = newestFirst,
                                scrollIndex = idx,
                                scrollOffset = gridState.firstVisibleItemScrollOffset.coerceAtLeast(0),
                                anchorTid = anchor?.tid.orEmpty(),
                                anchorTitle = anchor?.title.orEmpty(),
                                itemPosition = if (cur != null && cur.threads.isNotEmpty()) idx + 1 else 0,
                                pageItemCount = cur?.threads?.size ?: 0
                            )
                            Toast.makeText(
                                context,
                                if (nowFav) "已本地收藏标签 #$resolvedTagTitle" else "已取消收藏标签 #$resolvedTagTitle",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    ) {
                        Icon(
                            imageVector = if (isFavorited) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (isFavorited) "取消收藏标签" else "收藏标签",
                            tint = if (isFavorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showTagBookmarksDialog = true }) {
                        Icon(
                            imageVector = Icons.Outlined.LocalOffer,
                            contentDescription = "已收藏与浏览标签"
                        )
                    }
                    IconButton(onClick = { load(1, append = false, isRefresh = true) }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                loading && data == null -> LoadingView("正在加载标签帖子...")
                error != null && data == null -> StateErrorView(
                    error = error,
                    onRetry = { load(1, append = false) },
                    onOpenSettings = onOpenSettings,
                    onOpenShieldVerify = onOpenShieldVerify
                )
                data != null -> {
                    val pageData = data!!
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Sort order & quick reset bar
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = windowInfo.horizontalPadding, vertical = 4.dp)
                        ) {
                            FilterChip(
                                selected = newestFirst,
                                onClick = {
                                    if (!newestFirst && !loadingMore) {
                                        newestFirst = true
                                        resumedBanner = null
                                        load(1, append = false, orderNewestFirst = true)
                                    }
                                },
                                label = { Text("最新优先") }
                            )
                            FilterChip(
                                selected = !newestFirst,
                                onClick = {
                                    if (newestFirst && !loadingMore) {
                                        newestFirst = false
                                        resumedBanner = null
                                        load(1, append = false, orderNewestFirst = false)
                                    }
                                },
                                label = { Text("最早优先") }
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            if (pageData.page > 1) {
                                TextButton(
                                    enabled = !loading && !loadingMore,
                                    onClick = {
                                        resumedBanner = null
                                        load(1, append = false, orderNewestFirst = newestFirst)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("回第1页", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        if (!resumedBanner.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = windowInfo.horizontalPadding, vertical = 3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                                ) {
                                    Text(
                                        text = resumedBanner.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            resumedBanner = null
                                            load(1, append = false, orderNewestFirst = newestFirst)
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Text("从头看", style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(
                                        onClick = { resumedBanner = null },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = "关闭提示",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (enrichingMeta || loadingMore) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
                        }
                        PullToRefreshBox(
                            isRefreshing = refreshing,
                            onRefresh = { load(1, append = false, isRefresh = true) },
                            modifier = Modifier.fillMaxSize()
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
                                if (pageData.threads.isEmpty()) {
                                    item(key = "empty_tag", span = StaggeredGridItemSpan.FullLine) {
                                        Text(
                                            text = "该标签下暂无帖子",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(20.dp)
                                        )
                                    }
                                } else {
                                    itemsIndexed(pageData.threads, key = { _, it -> "tag_${it.tid}" }) { idx, item ->
                                        val liveMeta = tabVm.threadMetaCache[item.tid]
                                        TagThreadCard(
                                            item = item,
                                            liveMeta = liveMeta,
                                            currentTagName = resolvedTagTitle,
                                            isLastViewed = lastAnchorTid.isNotBlank() && item.tid == lastAnchorTid,
                                            onOpenThread = {
                                                lastAnchorTid = item.tid
                                                persistProgress(
                                                    pageObj = pageData,
                                                    overrideIndex = idx,
                                                    overrideOffset = 0,
                                                    overrideTid = item.tid,
                                                    overrideTitle = item.title
                                                )
                                                onOpenThread(item.tid, "")
                                            },
                                            onOpenBoard = onOpenBoard,
                                            onOpenUser = onOpenUser,
                                            onOpenTag = onOpenTag
                                        )
                                    }
                                }

                                item(key = "tag_footer", span = StaggeredGridItemSpan.FullLine) {
                                    PaginationBar(
                                        page = pageData.page,
                                        totalPages = pageData.totalPages,
                                        hasNext = pageData.hasNext,
                                        loading = loading || loadingMore,
                                        isExpanded = windowInfo.isExpanded,
                                        onPrev = {
                                            load((pageData.page - 1).coerceAtLeast(1), append = false)
                                        },
                                        onNext = {
                                            load(pageData.page + 1, append = false)
                                        },
                                        onJumpPage = { target ->
                                            load(target, append = false)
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
fun LocalTagBookmarkCard(
    record: LocalTagRecord,
    visitTimeText: String,
    showFavoriteToggle: Boolean = false,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(13.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            0.5.dp,
            if (record.isFavorited) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.LocalOffer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "#${record.tagName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                    ) {
                        Text(
                            text = if (record.newestFirst) "最新优先" else "最早优先",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                val progressText = buildString {
                    append("已读至 第 ${record.lastPage} / ${maxOf(record.totalPages, record.lastPage)} 页")
                    if (record.lastItemPosition > 0) {
                        append(" · 第 ${record.lastItemPosition} 条")
                    }
                    if (visitTimeText.isNotBlank()) {
                        append(" · $visitTimeText")
                    }
                }
                Text(
                    text = progressText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (record.lastAnchorTitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "上次看到：${record.lastAnchorTitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (showFavoriteToggle && onToggleFavorite != null) {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (record.isFavorited) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (record.isFavorited) "取消收藏" else "收藏标签",
                        tint = if (record.isFavorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (onRemove != null) {
                IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (showFavoriteToggle) Icons.Outlined.Close else Icons.Outlined.DeleteOutline,
                        contentDescription = if (showFavoriteToggle) "删除记录" else "取消收藏",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TagBookmarksBrowserDialog(
    favoriteTags: List<LocalTagRecord>,
    tagHistory: List<LocalTagRecord>,
    currentTagKey: String,
    formatTime: (Long) -> String,
    onDismiss: () -> Unit,
    onSelectTag: (LocalTagRecord) -> Unit,
    onToggleFavorite: (LocalTagRecord) -> Unit,
    onRemoveHistory: (LocalTagRecord) -> Unit
) {
    var tabIdx by remember { mutableIntStateOf(if (favoriteTags.isNotEmpty()) 0 else 1) }
    val activeList = if (tabIdx == 0) favoriteTags else tagHistory

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("本地标签收藏与进度", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = tabIdx == 0,
                        onClick = { tabIdx = 0 },
                        label = { Text("已收藏 (${favoriteTags.size})") }
                    )
                    FilterChip(
                        selected = tabIdx == 1,
                        onClick = { tabIdx = 1 },
                        label = { Text("最近浏览 (${tagHistory.size})") }
                    )
                }
                if (activeList.isEmpty()) {
                    Text(
                        text = if (tabIdx == 0) "暂无收藏的标签，点右上角星标即可收藏并记录浏览页码"
                        else "暂无标签浏览记录",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                    ) {
                        items(activeList, key = { "${tabIdx}_${it.tagKey}" }) { rec ->
                            LocalTagBookmarkCard(
                                record = rec,
                                visitTimeText = buildString {
                                    if (rec.tagKey == currentTagKey) append("当前 · ")
                                    append(formatTime(rec.lastVisitedAtMs))
                                },
                                showFavoriteToggle = tabIdx == 1,
                                onClick = { onSelectTag(rec) },
                                onToggleFavorite = { onToggleFavorite(rec) },
                                onRemove = {
                                    if (tabIdx == 0) onToggleFavorite(rec)
                                    else onRemoveHistory(rec)
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

private val TAG_TITLE_WORD_COUNT_REGEX = Regex("""字数[：:]\s*(\d+)""")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagThreadCard(
    item: ThreadSummary,
    liveMeta: ThreadMeta?,
    currentTagName: String,
    isLastViewed: Boolean = false,
    onOpenThread: () -> Unit,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenTag: (tag: ThreadTag) -> Unit
) {
    val fid = liveMeta?.fid.orEmpty().ifBlank { item.fid.orEmpty() }
    val boardName = liveMeta?.boardName.orEmpty().ifBlank { item.boardName.orEmpty() }
    val categoryName = liveMeta?.categoryName.orEmpty().ifBlank { item.categoryName.orEmpty() }
    val authorUid = liveMeta?.authorUid.orEmpty().ifBlank { item.authorUid }
    val wordCount = (liveMeta?.wordCount ?: 0).takeIf { it > 0 }
        ?: item.wordCount.takeIf { it > 0 }
        ?: TAG_TITLE_WORD_COUNT_REGEX.find(item.title)?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?: 0

    val images = remember(liveMeta?.thumbnails, item.thumbnails) {
        val fromMeta = liveMeta?.thumbnails.orEmpty()
        (if (fromMeta.isNotEmpty()) fromMeta else item.thumbnails.orEmpty()).distinct()
    }

    val resolvedTags = remember(liveMeta?.tags, item.tags, currentTagName) {
        val base = liveMeta?.tags.orEmpty().ifEmpty { item.tags.orEmpty() }
        val cleanCur = currentTagName.trim()
        if (cleanCur.isNotBlank() && base.none { it.name.equals(cleanCur, ignoreCase = true) }) {
            listOf(ThreadTag(name = cleanCur, url = "")) + base
        } else {
            base
        }
    }

    val displayViews = liveMeta?.viewsText.orEmpty().removeSuffix("浏览").trim()
        .ifBlank { item.viewsText.replace("阅", "").trim() }
        .ifBlank { "0" }
    val displayReplies = when {
        (liveMeta?.repliesCount ?: 0) > 0 -> liveMeta!!.repliesCount.toString()
        item.repliesCount.isNotBlank() -> item.repliesCount
        else -> "0"
    }
    val displayLikes = when {
        liveMeta != null && (liveMeta.hasImagesChecked || liveMeta.likesCount > 0) -> liveMeta.likesCount.toString()
        item.likesCount.isNotBlank() -> item.likesCount
        else -> "0"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenThread),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            if (isLastViewed) 1.dp else 0.5.dp,
            if (isLastViewed) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        )
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
            // Author header + clickable Board badge
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = authorUid.isNotBlank()) {
                            onOpenUser(authorUid, item.authorName)
                        }
                ) {
                    UserAvatar(url = item.authorAvatar, name = item.authorName, size = 26.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.authorName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.timeText.isNotBlank()) {
                            Text(
                                text = item.timeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (isLastViewed) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = "上次看到",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                if (boardName.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = fid.isNotBlank()) {
                                onOpenBoard(fid, boardName)
                            }
                    ) {
                        Text(
                            text = boardName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            // Full extracted post image gallery
            if (images.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                TagThreadImageGallery(images = images)
            }

            // Category + Word count + ALL Thread Tags (current tag highlighted, other tags clickable)
            if (categoryName.isNotBlank() || wordCount > 0 || resolvedTags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (categoryName.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = categoryName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (wordCount > 0) {
                        val wcText = if (wordCount >= 10000) {
                            String.format(Locale.US, "%.1f万字", wordCount / 10000.0)
                        } else {
                            "${wordCount}字"
                        }
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = wcText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    resolvedTags.forEach { tag ->
                        val isCurrent = currentTagName.isNotBlank() &&
                            tag.name.equals(currentTagName.trim(), ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !isCurrent && (tag.url.isNotBlank() || tag.name.isNotBlank())) {
                                    onOpenTag(tag)
                                }
                        ) {
                            Text(
                                text = "#${tag.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StatItem(Icons.Outlined.Visibility, displayViews)
                StatItem(Icons.Outlined.ChatBubbleOutline, displayReplies)
                StatItem(Icons.Outlined.ThumbUp, displayLikes)
                if (images.isNotEmpty()) {
                    Spacer(modifier = Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Collections,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${images.size}图",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TagThreadImageGallery(
    images: List<String>,
    modifier: Modifier = Modifier
) {
    if (images.isEmpty()) return
    val context = LocalContext.current
    val frameBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    when (images.size) {
        1 -> {
            val imgUrl = images[0]
            val request = remember(imgUrl) {
                ImageRequest.Builder(context)
                    .data(imgUrl)
                    .size(720, 450)
                    .precision(Precision.INEXACT)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9.5f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(0.5.dp, frameBorder, RoundedCornerShape(10.dp))
            )
        }

        2, 3 -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                images.forEach { imgUrl ->
                    val request = remember(imgUrl) {
                        ImageRequest.Builder(context)
                            .data(imgUrl)
                            .size(360, 270)
                            .precision(Precision.INEXACT)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(0.5.dp, frameBorder, RoundedCornerShape(8.dp))
                    )
                }
            }
        }

        else -> {
            Box(modifier = modifier.fillMaxWidth()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(images, key = { it }) { imgUrl ->
                        val request = remember(imgUrl) {
                            ImageRequest.Builder(context)
                                .data(imgUrl)
                                .size(360, 270)
                                .precision(Precision.INEXACT)
                                .build()
                        }
                        AsyncImage(
                            model = request,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(118.dp)
                                .height(92.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(0.5.dp, frameBorder, RoundedCornerShape(8.dp))
                        )
                    }
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.62f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "共 ${images.size} 图 · 横滑",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
