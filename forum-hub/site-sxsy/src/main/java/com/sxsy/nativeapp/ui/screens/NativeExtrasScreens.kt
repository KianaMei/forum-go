package com.sxsy.nativeapp.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SentimentSatisfiedAlt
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.data.AnnouncementDetailItem
import com.sxsy.nativeapp.data.CreditLogItem
import com.sxsy.nativeapp.data.ForumTaskItem
import com.sxsy.nativeapp.data.FriendUserItem
import com.sxsy.nativeapp.data.MessageUnreadCounts
import com.sxsy.nativeapp.data.NewThreadFormMeta
import com.sxsy.nativeapp.data.NoticeItem
import com.sxsy.nativeapp.data.PmChatPage
import com.sxsy.nativeapp.data.PmMessageItem
import com.sxsy.nativeapp.data.PmThreadItem
import com.sxsy.nativeapp.data.SignInDetailPage
import com.sxsy.nativeapp.data.SmileyCategory
import com.sxsy.nativeapp.ui.components.LoadingView
import com.sxsy.nativeapp.ui.components.PendingImageStrip
import com.sxsy.nativeapp.ui.components.PendingImageUpload
import com.sxsy.nativeapp.ui.components.SectionTabSpec
import com.sxsy.nativeapp.ui.components.SegmentedSectionTabBar
import com.sxsy.nativeapp.ui.components.SmileyPickerPanel
import com.sxsy.nativeapp.ui.components.StateErrorView
import com.sxsy.nativeapp.ui.components.UserAvatar
import com.sxsy.nativeapp.ui.components.insertTextAtCursor
import com.sxsy.nativeapp.ui.components.prepareImageForUpload
import com.sxsy.nativeapp.ui.state.MainTabViewModel
import com.sxsy.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SignInScreen(
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val context = LocalContext.current
    val container = remember { SxsyApp.instance }
    val repo = container.repository
    val scope = rememberCoroutineScope()

    var detail by remember { mutableStateOf<SignInDetailPage?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var captchaInput by remember { mutableStateOf("") }
    var captchaSeed by remember { mutableStateOf(System.currentTimeMillis()) }
    var rankTab by remember { mutableIntStateOf(0) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            runCatching { repo.fetchSignInDetail() }
                .onSuccess {
                    detail = it
                    val hint = if (it.streakDays.isNotBlank() && it.streakDays != "0") "连签${it.streakDays}天" else ""
                    container.syncSignInStatus(it.isSigned, hint)
                }
                .onFailure { error = it }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("每日签到", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") } },
                actions = { IconButton(onClick = { load() }) { Icon(Icons.Outlined.Refresh, "刷新") } }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                loading && detail == null -> LoadingView("正在加载签到中心...")
                error != null && detail == null -> StateErrorView(error, { load() }, onOpenSettings, onOpenCloudflare)
                detail != null -> {
                    val d = detail!!
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(key = "signin_hero") {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (d.isSigned) Icons.Outlined.CheckCircle else Icons.Outlined.EventAvailable,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(d.statusText, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                                            if (d.rewardMsg.isNotBlank()) {
                                                Text(d.rewardMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("${d.streakDays} 天", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                            Text("连续签到", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("${d.totalDays} 天", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                            Text("累计签到", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (d.todayTotalUsers.isNotBlank()) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(d.todayTotalUsers, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                                Text("今日全站人数", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }

                                    if (!d.isSigned) {
                                        if (d.needsCaptcha && d.captchaUrl.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(14.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedTextField(
                                                    value = captchaInput,
                                                    onValueChange = { captchaInput = it },
                                                    singleLine = true,
                                                    label = { Text("签到验证码") },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                                    modifier = Modifier
                                                        .width(120.dp)
                                                        .height(48.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable {
                                                            captchaInput = ""
                                                            captchaSeed = System.currentTimeMillis()
                                                        }
                                                ) {
                                                    val captchaReq = remember(d.captchaUrl, captchaSeed) {
                                                        ImageRequest.Builder(context)
                                                            .data("${d.captchaUrl}&t=$captchaSeed")
                                                            .memoryCachePolicy(CachePolicy.DISABLED)
                                                            .diskCachePolicy(CachePolicy.DISABLED)
                                                            .build()
                                                    }
                                                    AsyncImage(
                                                        model = captchaReq,
                                                        contentDescription = "点击刷新验证码",
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Button(
                                            enabled = !submitting && (!d.needsCaptcha || captchaInput.isNotBlank()),
                                            onClick = {
                                                submitting = true
                                                scope.launch {
                                                    val res = repo.performDailySignInWithCaptcha(d.formHash, captchaInput.trim())
                                                    submitting = false
                                                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                                    if (res.success) {
                                                        captchaInput = ""
                                                        onSignedIn()
                                                        load()
                                                    } else {
                                                        captchaInput = ""
                                                        captchaSeed = System.currentTimeMillis()
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(if (submitting) "签到中..." else "立即原生签到")
                                        }
                                    }
                                }
                            }
                        }

                        if (d.calendarDays.isNotEmpty()) {
                            item(key = "signin_cal") {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text("本月签到日历", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.height(10.dp))
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            d.calendarDays.forEach { cell ->
                                                val bg = when (cell.status) {
                                                    "signed" -> MaterialTheme.colorScheme.primary
                                                    "makeup" -> MaterialTheme.colorScheme.tertiary
                                                    "missed" -> MaterialTheme.colorScheme.surfaceContainerHigh
                                                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                                                }
                                                val fg = when (cell.status) {
                                                    "signed", "makeup" -> MaterialTheme.colorScheme.onPrimary
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                                Surface(shape = CircleShape, color = bg, modifier = Modifier.size(34.dp)) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text("${cell.day}", style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (d.streakRanks.isNotEmpty() || d.totalRanks.isNotEmpty()) {
                            item(key = "signin_ranks") {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilterChip(selected = rankTab == 0, onClick = { rankTab = 0 }, label = { Text("连续签到榜") })
                                            FilterChip(selected = rankTab == 1, onClick = { rankTab = 1 }, label = { Text("累计签到榜") })
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        val list = if (rankTab == 0) d.streakRanks else d.totalRanks
                                        list.forEachIndexed { idx, row ->
                                            if (idx > 0) HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                                            ) {
                                                Text("#${row.rank}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
                                                Text(row.username, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                                Text(row.daysText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (d.rules.isNotEmpty()) {
                            item(key = "signin_rules") {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text("签到规则", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        d.rules.forEach { r ->
                                            Text("· $r", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 2.dp))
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

private val SXSY_MSG_TABS = listOf(
    "pm" to "站内私信",
    "announce" to "公共消息",
    "notice" to "我的提醒"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    vm: MainTabViewModel,
    currentUid: String = "",
    initialUnreadCounts: MessageUnreadCounts = MessageUnreadCounts(),
    onBack: () -> Unit,
    onOpenThread: (tid: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenPmChat: (uid: String, name: String) -> Unit,
    onUnreadChanged: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val context = LocalContext.current
    val repo = SxsyApp.instance.repository
    val scope = rememberCoroutineScope()
    val windowInfo = rememberAdaptiveWindowInfo()
    val msgState = vm.messagesCache

    var tabIdx by msgState.tabIdxState // 0=站内私信, 1=公共消息, 2=我的提醒
    var initializedUnread by msgState.initializedUnreadState
    var unreadCounts by msgState.unreadCountsState
    val loadedCounts = msgState.loadedCounts
    val visitedKeys = msgState.visitedKeys
    var notices by msgState.noticesState
    var noticesLoaded by msgState.noticesLoadedState

    val activeKeyNow = SXSY_MSG_TABS[tabIdx].first
    val pms = msgState.pmBuckets[activeKeyNow].orEmpty()
    val activeGridState = msgState.getGridState(activeKeyNow)

    var loading by remember {
        mutableStateOf(
            if (activeKeyNow == "notice") !noticesLoaded else !msgState.pmBuckets.containsKey(activeKeyNow)
        )
    }
    var error by remember { mutableStateOf<Throwable?>(null) }

    var showComposeDialog by remember { mutableStateOf(false) }
    var composeRecipient by remember { mutableStateOf("") }
    var composeMessage by remember { mutableStateOf("") }
    var composeSending by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { onUnreadChanged() }
    }

    fun loadTab(idx: Int, forceRefresh: Boolean = false) {
        val key = SXSY_MSG_TABS[idx].first
        val hasCached = if (key == "notice") noticesLoaded else msgState.pmBuckets.containsKey(key)
        if (!forceRefresh && hasCached) {
            loading = false
            error = null
            return
        }
        scope.launch {
            if (!hasCached || forceRefresh) loading = true
            error = null
            runCatching {
                when (key) {
                    "pm" -> {
                        val list = repo.fetchPmList("privatepm")
                        msgState.pmBuckets[key] = list
                        loadedCounts[key] = list.size
                        visitedKeys[key] = true
                    }
                    "announce" -> {
                        val list = repo.fetchPmList("announcepm")
                        msgState.pmBuckets[key] = list
                        loadedCounts[key] = list.size
                        visitedKeys[key] = true
                    }
                    else -> {
                        val list = repo.fetchNotices()
                        notices = list
                        noticesLoaded = true
                        loadedCounts[key] = list.size
                        visitedKeys[key] = true
                    }
                }
            }.onFailure { if (!hasCached) error = it }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        if (!initializedUnread && unreadCounts.totalAll == 0 && initialUnreadCounts.totalAll > 0) {
            unreadCounts = initialUnreadCounts
        }
        val fresh = runCatching { repo.fetchMessageUnreadCounts(currentUid) }.getOrNull()
        if (fresh != null) {
            unreadCounts = fresh
        }
        if (!initializedUnread) {
            val firstUnreadIdx = SXSY_MSG_TABS.indexOfFirst { (k, _) -> unreadCounts.countForKey(k) > 0 }
            if (firstUnreadIdx >= 0 && firstUnreadIdx != tabIdx) {
                tabIdx = firstUnreadIdx
            }
            initializedUnread = true
        }
    }

    LaunchedEffect(tabIdx, initializedUnread) {
        if (initializedUnread) {
            loadTab(tabIdx, forceRefresh = false)
        }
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
                    onClick = {
                        composeSending = true
                        scope.launch {
                            val res = runCatching {
                                repo.sendPm(toUid = "", toUsername = composeRecipient.trim(), message = composeMessage.trim())
                            }.getOrElse {
                                com.sxsy.nativeapp.data.ActionResult(false, it.message ?: "发送失败")
                            }
                            composeSending = false
                            Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                            if (res.success) {
                                showComposeDialog = false
                                composeRecipient = ""
                                composeMessage = ""
                                tabIdx = 0
                                loadTab(0, forceRefresh = true)
                            }
                        }
                    }
                ) { Text(if (composeSending) "发送中..." else "发送") }
            },
            dismissButton = {
                TextButton(enabled = !composeSending, onClick = { showComposeDialog = false }) { Text("取消") }
            }
        )
    }

    val tabSpecs = SXSY_MSG_TABS.map { (key, label) ->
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
                            Spacer(Modifier.width(8.dp))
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
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = { showComposeDialog = true }) { Icon(Icons.Outlined.Edit, "写私信") }
                    IconButton(onClick = {
                        scope.launch {
                            runCatching { repo.fetchMessageUnreadCounts(currentUid) }
                                .onSuccess { unreadCounts = it }
                            onUnreadChanged()
                        }
                        loadTab(tabIdx, forceRefresh = true)
                    }) { Icon(Icons.Outlined.Refresh, "刷新") }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SegmentedSectionTabBar(
                tabs = tabSpecs,
                selectedIndex = tabIdx,
                isExpanded = true,
                onSelect = { nextIdx ->
                    if (nextIdx != tabIdx) {
                        val leavingKey = SXSY_MSG_TABS[tabIdx].first
                        if (visitedKeys[leavingKey] == true && unreadCounts.countForKey(leavingKey) > 0) {
                            unreadCounts = unreadCounts.clearedForKey(leavingKey)
                        }
                        tabIdx = nextIdx
                    }
                },
                modifier = Modifier.padding(horizontal = windowInfo.horizontalPadding, vertical = 6.dp)
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> LoadingView("正在加载${SXSY_MSG_TABS[tabIdx].second}...")
                    error != null -> StateErrorView(error, { loadTab(tabIdx, forceRefresh = true) }, onOpenSettings, onOpenCloudflare)
                    tabIdx == 2 && notices.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("暂时没有新提醒", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    (tabIdx == 0 || tabIdx == 1) && pms.isEmpty() -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize().padding(24.dp)
                    ) {
                        Text(
                            text = if (tabIdx == 1) "暂时没有公共消息" else "暂时没有私信会话",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (tabIdx == 0) {
                            Spacer(Modifier.height(12.dp))
                            FilledTonalButton(onClick = { showComposeDialog = true }, shape = RoundedCornerShape(999.dp)) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("发送新私信")
                            }
                        }
                    }
                    tabIdx == 2 -> LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(windowInfo.feedColumns),
                        state = activeGridState,
                        contentPadding = PaddingValues(horizontal = windowInfo.horizontalPadding, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(windowInfo.gridSpacing),
                        verticalItemSpacing = 7.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(notices, key = { it.id }) { n ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable(enabled = n.tid.isNotBlank()) { onOpenThread(n.tid) },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(11.dp)) {
                                    Text(n.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                    if (n.timeText.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(n.timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    else -> LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(windowInfo.feedColumns),
                        state = activeGridState,
                        contentPadding = PaddingValues(horizontal = windowInfo.horizontalPadding, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(windowInfo.gridSpacing),
                        verticalItemSpacing = 7.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(pms, key = { "${it.uid}_${it.pmid}_${it.timeText}_${it.excerpt.hashCode()}" }) { pm ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !pm.isAnnounce && pm.uid.isNotBlank()) {
                                        onOpenPmChat(pm.uid, pm.authorName)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(
                                    width = if (pm.isUnread) 1.dp else 0.5.dp,
                                    color = if (pm.isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(11.dp)) {
                                    Box(modifier = Modifier.clickable(enabled = pm.uid.isNotBlank()) { onOpenUser(pm.uid, pm.authorName) }) {
                                        UserAvatar(pm.avatar, pm.authorName, size = 40.dp)
                                    }
                                    Spacer(Modifier.width(10.dp))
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
                                            if (pm.timeText.isNotBlank()) {
                                                Text(pm.timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(pm.excerpt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
    onOpenCloudflare: (url: String) -> Unit
) {
    val context = LocalContext.current
    val repo = SxsyApp.instance.repository
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var chatPage by remember(toUid) { mutableStateOf<PmChatPage?>(null) }
    var messages by remember(toUid) { mutableStateOf<List<PmMessageItem>>(emptyList()) }
    var loading by remember(toUid) { mutableStateOf(true) }
    var loadingMore by remember(toUid) { mutableStateOf(false) }
    var error by remember(toUid) { mutableStateOf<Throwable?>(null) }
    var draft by remember(toUid) { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    fun load(page: Int = 1, appendOlder: Boolean = false) {
        scope.launch {
            if (appendOlder) loadingMore = true else loading = true
            if (!appendOlder) error = null
            runCatching { repo.fetchPmChat(toUid = toUid, fallbackName = initialName, page = page) }
                .onSuccess { res ->
                    chatPage = res
                    messages = if (appendOlder) {
                        val seen = messages.map { it.id }.toHashSet()
                        res.messages.filter { seen.add(it.id) } + messages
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

    LaunchedEffect(toUid) { load(1, appendOlder = false) }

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
                        Text(titleName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("点此查看对方主页", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") } },
                actions = { IconButton(onClick = { load(1, appendOlder = false) }) { Icon(Icons.Outlined.Refresh, "刷新") } }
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
                    error != null && chatPage == null -> StateErrorView(error, { load(1) }, onOpenSettings, onOpenCloudflare)
                    else -> {
                        val page = chatPage
                        if (messages.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = page?.noticeMessage?.ifBlank { null } ?: "还没有私信记录，发一条消息打个招呼吧",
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
                                    item(key = "sxsy_pm_older") {
                                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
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
                                    Row(
                                        horizontalArrangement = if (msg.isSelf) Arrangement.End else Arrangement.Start,
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (!msg.isSelf) {
                                            Box(modifier = Modifier.clickable(enabled = msg.authorUid.isNotBlank()) { onOpenUser(msg.authorUid, msg.authorName) }) {
                                                UserAvatar(msg.authorAvatar, msg.authorName, size = 34.dp)
                                            }
                                            Spacer(Modifier.width(8.dp))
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
                                                Spacer(Modifier.height(3.dp))
                                                Text(msg.timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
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
                        onClick = {
                            val clean = draft.trim()
                            if (clean.isEmpty()) return@FilledIconButton
                            sending = true
                            scope.launch {
                                val page = chatPage
                                val res = runCatching {
                                    repo.sendPm(
                                        toUid = toUid,
                                        toUsername = titleName,
                                        message = clean,
                                        formHash = page?.formHash.orEmpty(),
                                        actionUrl = page?.actionUrl.orEmpty()
                                    )
                                }.getOrElse {
                                    com.sxsy.nativeapp.data.ActionResult(false, it.message ?: "发送失败")
                                }
                                sending = false
                                Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                if (res.success) {
                                    draft = ""
                                    val optimistic = PmMessageItem(
                                        id = "local_${System.currentTimeMillis()}",
                                        authorUid = page?.currentUid.orEmpty(),
                                        authorName = "我",
                                        message = clean,
                                        timeText = "刚刚",
                                        isSelf = true
                                    )
                                    messages = messages + optimistic
                                    listState.scrollToItem(messages.lastIndex)
                                    load(1, appendOlder = false)
                                }
                            }
                        },
                        modifier = Modifier.padding(bottom = 4.dp).size(44.dp)
                    ) {
                        if (sending) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "发送")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsScreen(
    vm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenPmChat: (uid: String, name: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val context = LocalContext.current
    val repo = SxsyApp.instance.repository
    val scope = rememberCoroutineScope()
    val tabs = listOf("" to "我的好友", "visitor" to "我的访客", "trace" to "我的足迹", "blacklist" to "黑名单")
    val frState = vm.friendsCache
    var selectedIdx by frState.selectedIdxState
    val activeKey = tabs[selectedIdx.coerceIn(0, tabs.lastIndex)].first
    val items = frState.buckets[activeKey].orEmpty()
    val activeListState = frState.getListState(activeKey)
    var loading by remember { mutableStateOf(!frState.buckets.containsKey(activeKey)) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var pendingRemove by remember { mutableStateOf<FriendUserItem?>(null) }

    fun load(forceRefresh: Boolean = false) {
        val key = tabs[selectedIdx.coerceIn(0, tabs.lastIndex)].first
        val hasCached = frState.buckets.containsKey(key)
        if (!forceRefresh && hasCached) {
            loading = false
            error = null
            return
        }
        scope.launch {
            loading = true
            error = null
            runCatching { repo.fetchFriends(key) }
                .onSuccess { frState.buckets[key] = it }
                .onFailure { if (!hasCached) error = it }
            loading = false
        }
    }

    LaunchedEffect(selectedIdx) { load(forceRefresh = false) }

    if (pendingRemove != null) {
        val target = pendingRemove!!
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text("解除好友关系") },
            text = { Text("确定将 ${target.username} 从好友列表中移除吗？") },
            confirmButton = {
                Button(onClick = {
                    pendingRemove = null
                    scope.launch {
                        val res = runCatching { repo.removeFriend(target.uid) }
                            .getOrElse { com.sxsy.nativeapp.data.ActionResult(false, it.message ?: "操作失败") }
                        Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                        if (res.success) load(forceRefresh = true)
                    }
                }) { Text("移除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) { Text("取消") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("好友与访客", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") } },
                actions = { IconButton(onClick = { load(forceRefresh = true) }) { Icon(Icons.Outlined.Refresh, "刷新") } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tabs.indices.toList()) { idx ->
                    FilterChip(
                        selected = selectedIdx == idx,
                        onClick = { selectedIdx = idx },
                        label = { Text(tabs[idx].second) }
                    )
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> LoadingView("正在加载${tabs[selectedIdx].second}...")
                    error != null -> StateErrorView(error, { load(forceRefresh = true) }, onOpenSettings, onOpenCloudflare)
                    items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("暂无${tabs[selectedIdx].second}记录", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> LazyColumn(
                        state = activeListState,
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items, key = { "${tabs[selectedIdx].first}_${it.uid}" }) { user ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenUser(user.uid, user.username) },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                                    UserAvatar(user.avatar, user.username, size = 40.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(user.username, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (user.subtitle.isNotBlank()) {
                                            Text(user.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    IconButton(onClick = { onOpenPmChat(user.uid, user.username) }) {
                                        Icon(Icons.Outlined.MailOutline, contentDescription = "发私信", modifier = Modifier.size(18.dp))
                                    }
                                    if (selectedIdx == 0) {
                                        IconButton(onClick = { pendingRemove = user }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除好友", modifier = Modifier.size(18.dp))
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
fun TasksScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val context = LocalContext.current
    val repo = SxsyApp.instance.repository
    val scope = rememberCoroutineScope()
    val tabs = listOf("new" to "新任务", "doing" to "进行中", "done" to "已完成", "failed" to "失败")
    var selectedIdx by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<ForumTaskItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<Throwable?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            runCatching { repo.fetchTasks(tabs[selectedIdx].first) }
                .onSuccess { items = it }
                .onFailure { error = it }
            loading = false
        }
    }

    LaunchedEffect(selectedIdx) { load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("任务中心", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") } },
                actions = { IconButton(onClick = { load() }) { Icon(Icons.Outlined.Refresh, "刷新") } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabs.indices.toList()) { idx ->
                    FilterChip(selected = selectedIdx == idx, onClick = { selectedIdx = idx }, label = { Text(tabs[idx].second) })
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> LoadingView("正在加载任务...")
                    error != null -> StateErrorView(error, { load() }, onOpenSettings, onOpenCloudflare)
                    items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("当前分类暂无任务", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(items, key = { "${it.id}_${it.name}" }) { task ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(task.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                            if (task.rewardText.isNotBlank()) {
                                                Text("奖励：${task.rewardText}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        if (task.actionUrl.isNotBlank() && task.actionLabel.isNotBlank()) {
                                            Button(
                                                onClick = {
                                                    scope.launch {
                                                        val res = repo.executeTaskAction(task.actionUrl)
                                                        Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                                        load()
                                                    }
                                                },
                                                shape = RoundedCornerShape(999.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text(task.actionLabel, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                    if (task.description.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(task.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
fun CreditLogScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val repo = SxsyApp.instance.repository
    val scope = rememberCoroutineScope()
    val filters = listOf("" to "全部", "1" to "收入", "-1" to "支出")
    var selectedIdx by remember { mutableIntStateOf(0) }
    var logs by remember { mutableStateOf<List<CreditLogItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<Throwable?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            runCatching { repo.fetchCreditLogs(filters[selectedIdx].first) }
                .onSuccess { logs = it }
                .onFailure { error = it }
            loading = false
        }
    }

    LaunchedEffect(selectedIdx) { load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("积分与金钱流水", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") } },
                actions = { IconButton(onClick = { load() }) { Icon(Icons.Outlined.Refresh, "刷新") } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                filters.forEachIndexed { idx, (_, label) ->
                    FilterChip(selected = selectedIdx == idx, onClick = { selectedIdx = idx }, label = { Text(label) })
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> LoadingView("正在加载积分流水...")
                    error != null -> StateErrorView(error, { load() }, onOpenSettings, onOpenCloudflare)
                    logs.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("暂无流水记录", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(logs.indices.toList()) { idx ->
                            val log = logs[idx]
                            val isIncome = log.deltaText.contains("+")
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(log.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                        if (log.timeText.isNotBlank()) {
                                            Text(log.timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (log.deltaText.isNotBlank()) {
                                        Text(
                                            text = log.deltaText,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isIncome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.Bold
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnouncementsScreen(
    vm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenThread: (tid: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val repo = SxsyApp.instance.repository
    val scope = rememberCoroutineScope()
    val annState = vm.announcementsCache
    var list by annState.itemsState
    var loaded by annState.loadedState
    var loading by remember { mutableStateOf(!annState.loadedState.value) }
    var error by remember { mutableStateOf<Throwable?>(null) }

    fun load(forceRefresh: Boolean = false) {
        if (!forceRefresh && loaded) {
            loading = false
            error = null
            return
        }
        scope.launch {
            loading = true
            error = null
            runCatching { repo.fetchAnnouncements() }
                .onSuccess {
                    list = it
                    loaded = true
                }
                .onFailure { if (!loaded) error = it }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load(forceRefresh = false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("站点公告", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") } },
                actions = { IconButton(onClick = { load(forceRefresh = true) }) { Icon(Icons.Outlined.Refresh, "刷新") } }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                loading -> LoadingView("正在加载公告...")
                error != null -> StateErrorView(error, { load(forceRefresh = true) }, onOpenSettings, onOpenCloudflare)
                list.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("暂无公告", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> LazyColumn(
                    state = annState.listState,
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(list, key = { it.id.ifBlank { it.title } }) { ann ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Campaign, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(ann.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("${ann.author} · ${ann.dateText}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (ann.content.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(ann.content, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                }
                                if (ann.tid.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(onClick = { onOpenThread(ann.tid) }, shape = RoundedCornerShape(999.dp)) {
                                        Text("查看关联帖子")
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
fun NewThreadScreen(
    fid: String,
    boardName: String,
    onBack: () -> Unit,
    onPublished: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val context = LocalContext.current
    val repo = SxsyApp.instance.repository
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var meta by remember { mutableStateOf<NewThreadFormMeta?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var selectedTypeId by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var message by remember { mutableStateOf(TextFieldValue("")) }
    var submitting by remember { mutableStateOf(false) }
    var showSmileyPanel by remember { mutableStateOf(false) }
    var smileyCategories by remember { mutableStateOf<List<SmileyCategory>>(emptyList()) }
    val pendingImages = remember { mutableStateListOf<PendingImageUpload>() }

    fun uploadOne(item: PendingImageUpload) {
        scope.launch {
            val prepared = prepareImageForUpload(context, item.localUri)
            if (prepared == null) {
                val idx = pendingImages.indexOfFirst { it.localId == item.localId }
                if (idx >= 0) pendingImages[idx] = pendingImages[idx].copy(uploading = false, errorMsg = "读取图片失败")
                return@launch
            }
            val res = repo.uploadPostImage(fid, "", prepared.filename, prepared.mimeType, prepared.bytes)
            val idx = pendingImages.indexOfFirst { it.localId == item.localId }
            if (idx >= 0) {
                if (res.success && res.aid.isNotBlank()) {
                    pendingImages[idx] = pendingImages[idx].copy(uploading = false, aid = res.aid, errorMsg = "")
                } else {
                    pendingImages[idx] = pendingImages[idx].copy(uploading = false, errorMsg = res.message.ifBlank { "上传失败" })
                    Toast.makeText(context, res.message.ifBlank { "图片上传失败" }, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(9)
    ) { uris ->
        uris.forEach { uri ->
            val entry = PendingImageUpload(localUri = uri, filename = "img.jpg")
            pendingImages.add(entry)
            uploadOne(entry)
        }
    }

    fun load() {
        scope.launch {
            loading = true
            error = null
            runCatching { repo.fetchNewThreadMeta(fid) }
                .onSuccess {
                    meta = it
                    if (selectedTypeId.isBlank() && it.typeOptions.isNotEmpty()) {
                        selectedTypeId = it.typeOptions.first().first
                    }
                }
                .onFailure { error = it }
            loading = false
        }
    }

    LaunchedEffect(fid) {
        load()
        smileyCategories = repo.fetchSmileys()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("在 ${boardName.ifBlank { "版块 #$fid" }} 发帖", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") } }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                loading -> LoadingView("正在检查发帖权限与表单...")
                error != null -> StateErrorView(error, { load() }, onOpenSettings, onOpenCloudflare)
                meta != null && meta!!.blockReason.isNotBlank() -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(meta!!.blockReason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                meta != null -> {
                    val m = meta!!
                    val uploadedAids = pendingImages.mapNotNull { it.aid.takeIf { id -> id.isNotBlank() } }
                    val anyUploading = pendingImages.any { it.uploading }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        if (m.typeOptions.isNotEmpty()) {
                            Text("选择分类", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(m.typeOptions) { (id, label) ->
                                    FilterChip(selected = selectedTypeId == id, onClick = { selectedTypeId = id }, label = { Text(label) })
                                }
                            }
                        }
                        OutlinedTextField(
                            value = subject,
                            onValueChange = { subject = it },
                            singleLine = true,
                            label = { Text("主题标题") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tags,
                            onValueChange = { tags = it },
                            singleLine = true,
                            label = { Text("标签（逗号或空格分隔，2~5 个）") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = message,
                            onValueChange = { message = it },
                            minLines = 8,
                            maxLines = 18,
                            label = { Text("正文内容（支持官方表情与上传配图）") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (!showSmileyPanel) {
                                        keyboard?.hide()
                                        if (smileyCategories.isEmpty()) {
                                            scope.launch { smileyCategories = repo.fetchSmileys() }
                                        }
                                    }
                                    showSmileyPanel = !showSmileyPanel
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (showSmileyPanel) Icons.Outlined.Keyboard else Icons.Outlined.SentimentSatisfiedAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(if (showSmileyPanel) "收起表情" else "官方表情")
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (uploadedAids.isEmpty()) "上传图片" else "图片 (${uploadedAids.size})")
                            }
                            Spacer(Modifier.weight(1f))
                            if (anyUploading) {
                                Text("上传中...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (pendingImages.isNotEmpty()) {
                            PendingImageStrip(
                                images = pendingImages,
                                onInsertTag = { aid ->
                                    message = insertTextAtCursor(message, "[attachimg]$aid[/attachimg]")
                                    Toast.makeText(context, "已插入图片标签到光标处", Toast.LENGTH_SHORT).show()
                                },
                                onRetry = { item ->
                                    val idx = pendingImages.indexOfFirst { it.localId == item.localId }
                                    if (idx >= 0) {
                                        val updated = pendingImages[idx].copy(uploading = true, errorMsg = "")
                                        pendingImages[idx] = updated
                                        uploadOne(updated)
                                    }
                                },
                                onRemove = { item ->
                                    pendingImages.removeAll { it.localId == item.localId }
                                    if (item.aid.isNotBlank()) {
                                        scope.launch { repo.deletePendingAttachment(item.aid, "", m.formHash) }
                                    }
                                }
                            )
                        }
                        AnimatedVisibility(visible = showSmileyPanel) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SmileyPickerPanel(
                                    categories = smileyCategories,
                                    onPick = { smiley ->
                                        message = insertTextAtCursor(message, smiley.code)
                                    }
                                )
                            }
                        }
                        Button(
                            enabled = !submitting && !anyUploading && subject.isNotBlank() && (message.text.isNotBlank() || uploadedAids.isNotEmpty()),
                            onClick = {
                                submitting = true
                                scope.launch {
                                    val res = repo.submitNewThread(
                                        fid = fid,
                                        subject = subject.trim(),
                                        message = message.text.trim(),
                                        tags = tags.trim().replace(' ', ','),
                                        typeId = selectedTypeId,
                                        formHash = m.formHash,
                                        postTime = m.postTime,
                                        attachedAids = uploadedAids
                                    )
                                    submitting = false
                                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                    if (res.success) {
                                        onPublished()
                                        onBack()
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (submitting) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(if (submitting) "发布中..." else "发布新主题")
                        }
                    }
                }
            }
        }
    }
}
