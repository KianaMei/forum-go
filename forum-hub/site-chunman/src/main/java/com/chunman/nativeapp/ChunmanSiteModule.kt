package com.chunman.nativeapp

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.chunman.nativeapp.core.AppConfig
import com.chunman.nativeapp.core.ShieldChallengeException
import com.chunman.nativeapp.core.TabStateSnapshotStore
import com.chunman.nativeapp.data.HomeFeedTab
import com.chunman.nativeapp.data.MessageUnreadCounts
import com.chunman.nativeapp.data.ThreadTag
import com.chunman.nativeapp.ui.components.TonalCircleIconButton
import com.chunman.nativeapp.ui.components.WebViewScreen
import com.chunman.nativeapp.ui.screens.BoardsScreen
import com.chunman.nativeapp.ui.screens.CircleScreen
import com.chunman.nativeapp.ui.screens.FollowScreen
import com.chunman.nativeapp.ui.screens.FollowUsersScreen
import com.chunman.nativeapp.ui.screens.ForumDisplayScreen
import com.chunman.nativeapp.ui.screens.HomeScreen
import com.chunman.nativeapp.ui.screens.MessagesScreen
import com.chunman.nativeapp.ui.screens.PERSONAL_TAB_KEYS
import com.chunman.nativeapp.ui.screens.PmChatScreen
import com.chunman.nativeapp.ui.screens.ProfileScreen
import com.chunman.nativeapp.ui.screens.SearchScreen
import com.chunman.nativeapp.ui.screens.SettingsScreen
import com.chunman.nativeapp.ui.screens.SignInScreen
import com.chunman.nativeapp.ui.screens.TagDetailScreen
import com.chunman.nativeapp.ui.screens.ThreadDetailScreen
import com.chunman.nativeapp.ui.screens.UserSpaceScreen
import com.chunman.nativeapp.ui.state.MainTabViewModel
import com.chunman.nativeapp.ui.theme.ChunmanTheme
import com.chunman.nativeapp.ui.theme.isThemeDark
import com.chunman.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import com.forumhub.core.AccountIdentity
import com.forumhub.core.AccountVault
import com.forumhub.core.DailySignInState
import com.forumhub.core.HubDeepLink
import com.forumhub.core.HubOnlineSearchSiteOutcome
import com.forumhub.core.HubSearchItem
import com.forumhub.core.SiteAccountSummary
import com.forumhub.core.SiteModule
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap

object ChunmanSiteModule : SiteModule {
    const val SITE_ID = "chunman"

    override val siteId: String = SITE_ID
    override val displayName: String = "春满四合院"
    override val shortName: String = "春满"
    override val subtitle: String = "综合论坛社区 · 圈子 / 关注 / 防劫持"
    override val accentColorArgb: Long = 0xFFB0312C
    override val logoResId: Int = R.drawable.ic_site_chunman_logo
    override val prefBaseNames: List<String> = listOf(
        ChunmanContainer.PREFS_SETTINGS_BASE,
        ChunmanContainer.PREFS_COOKIES_BASE,
        ChunmanContainer.PREFS_HISTORY_BASE
    )
    override val snapshotBaseFileNames: List<String> = listOf(TabStateSnapshotStore.FILE_NAME)

    private lateinit var vaultRef: AccountVault
    private val liveViewModels = ConcurrentHashMap<String, MainTabViewModel>()

    override fun initSite(appContext: Context, vault: AccountVault) {
        vaultRef = vault
        ChunmanApp.initialize(appContext, vault)
    }

    override fun ownsHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        if (AppConfig.isForumHost(host)) return true
        if (AppConfig.UPDATE_DOMAINS.any { host.equals(it, ignoreCase = true) }) return true
        if (!ChunmanApp.isInitialized()) return false
        return ChunmanApp.initializedContainers().any { c ->
            val activeHost = runCatching { Uri.parse(c.settingsStore.activeBaseUrl()).host }.getOrNull()
            !activeHost.isNullOrBlank() && host.equals(activeHost, ignoreCase = true)
        }
    }

    override fun domainUrlsFor(accountId: String): List<String> {
        return ChunmanApp.getOrCreateContainer(accountId).cookieStore.domainUrls()
    }

    override fun activeAccountId(): String = ChunmanApp.instance.accountId

    override fun activeMediaClient(): OkHttpClient = ChunmanApp.instance.httpClient.mediaClient

    override fun accountSummary(account: AccountIdentity): SiteAccountSummary {
        val c = ChunmanApp.getOrCreateContainer(account.accountId)
        return SiteAccountSummary(
            account = account,
            isLoggedIn = c.cookieStore.isLoggedIn.value,
            cookieCount = c.cookieStore.cookieCount.value,
            activeBaseUrl = c.settingsStore.activeBaseUrl()
        )
    }

    override fun activateAccount(account: AccountIdentity) {
        ChunmanApp.switchActiveAccount(account.accountId)
    }

    override fun onAccountSwitchingAway(accountId: String) {
        liveViewModels[accountId]?.flushSnapshotNow(blocking = false)
        ChunmanApp.getOrCreateContainer(accountId).evictConnections()
    }

    override fun onAccountDeleted(accountId: String) {
        liveViewModels.remove(accountId)
        ChunmanApp.removeContainer(accountId)
    }

    override fun evictActiveConnections() {
        if (ChunmanApp.isInitialized()) {
            ChunmanApp.instance.evictConnections()
        }
    }

    override fun flushAllInitializedSnapshots(blocking: Boolean) {
        liveViewModels.values.forEach { vm ->
            runCatching { vm.flushSnapshotNow(blocking = blocking) }
        }
    }

    override suspend fun searchOnline(query: String, page: Int): HubOnlineSearchSiteOutcome {
        val container = ChunmanApp.instance
        val identity = container.identity()
        return runCatching {
            val res = container.repository.searchThreads(query = query, field = "subject", page = page)
            val mapped = res.items.map { item ->
                HubSearchItem(
                    siteId = siteId,
                    siteName = displayName,
                    siteAccentArgb = accentColorArgb,
                    accountId = identity.accountId,
                    accountLabel = identity.displayTitle(),
                    tid = item.tid,
                    title = item.title,
                    authorName = item.authorName,
                    boardName = item.boardName,
                    excerpt = item.snippet,
                    timeText = item.dateText,
                    sourceTag = "在线搜索",
                    isLocal = false
                )
            }
            HubOnlineSearchSiteOutcome(
                siteId = siteId,
                siteName = displayName,
                siteAccentArgb = accentColorArgb,
                accountId = identity.accountId,
                accountLabel = identity.displayTitle(),
                items = mapped,
                totalPages = res.totalPages,
                hasNext = res.hasNext
            )
        }.getOrElse { err ->
            HubOnlineSearchSiteOutcome(
                siteId = siteId,
                siteName = displayName,
                siteAccentArgb = accentColorArgb,
                accountId = identity.accountId,
                accountLabel = identity.displayTitle(),
                errorMessage = err.message ?: "春满四合院搜索失败",
                requiresShield = err is ShieldChallengeException
            )
        }
    }

    override fun searchLocal(query: String, includeAllAccounts: Boolean): List<HubSearchItem> {
        val q = query.trim().lowercase()
        val accounts = if (includeAllAccounts) {
            vaultRef.getAccounts(siteId)
        } else {
            listOf(vaultRef.getActiveAccount(siteId))
        }
        val out = ArrayList<HubSearchItem>()
        val seenKeys = HashSet<String>()

        fun matches(vararg fields: String): Boolean {
            if (q.isEmpty()) return true
            return fields.any { it.contains(q, ignoreCase = true) }
        }

        for (acc in accounts) {
            val c = ChunmanApp.getOrCreateContainer(acc.accountId)
            val label = acc.displayTitle()

            // 1. Purchase history
            c.historyStore.snapshotPurchaseRecords().forEach { rec ->
                if (matches(rec.title, rec.authorName, rec.boardName, rec.tid)) {
                    val key = "${acc.accountId}:t:${rec.tid}"
                    if (seenKeys.add(key)) {
                        out.add(
                            HubSearchItem(
                                siteId = siteId,
                                siteName = displayName,
                                siteAccentArgb = accentColorArgb,
                                accountId = acc.accountId,
                                accountLabel = label,
                                tid = rec.tid,
                                title = rec.title.ifBlank { "帖子 #${rec.tid}" },
                                authorName = rec.authorName,
                                boardName = rec.boardName,
                                coverImage = rec.coverImage,
                                repliesText = if (rec.comments > 0) rec.comments.toString() else "",
                                viewsText = if (rec.views > 0) rec.views.toString() else "",
                                sourceTag = "已购记录",
                                isLocal = true,
                                timestampMs = rec.visitedAtMs
                            )
                        )
                    }
                }
            }

            // 2. View history
            c.historyStore.snapshotViewRecords().forEach { rec ->
                if (matches(rec.title, rec.authorName, rec.boardName, rec.tid)) {
                    val key = "${acc.accountId}:t:${rec.tid}"
                    if (seenKeys.add(key)) {
                        out.add(
                            HubSearchItem(
                                siteId = siteId,
                                siteName = displayName,
                                siteAccentArgb = accentColorArgb,
                                accountId = acc.accountId,
                                accountLabel = label,
                                tid = rec.tid,
                                title = rec.title.ifBlank { "帖子 #${rec.tid}" },
                                authorName = rec.authorName,
                                boardName = rec.boardName,
                                coverImage = rec.coverImage,
                                repliesText = if (rec.comments > 0) rec.comments.toString() else "",
                                viewsText = if (rec.views > 0) rec.views.toString() else "",
                                sourceTag = "浏览足迹",
                                isLocal = true,
                                timestampMs = rec.visitedAtMs
                            )
                        )
                    }
                }
            }

            // 3. Cached snapshot items (home feeds + board threads + favorites)
            val snap = c.tabSnapshotStore.loadSnapshot(c.settingsStore.activeBaseUrl())
            if (snap != null) {
                snap.homeBuckets.values.forEach { bucket ->
                    bucket.posts.forEach { p ->
                        if (p.tid.isNotBlank() && matches(p.title, p.authorName, p.boardName, p.tid)) {
                            val key = "${acc.accountId}:t:${p.tid}"
                            if (seenKeys.add(key)) {
                                out.add(
                                    HubSearchItem(
                                        siteId = siteId,
                                        siteName = displayName,
                                        siteAccentArgb = accentColorArgb,
                                        accountId = acc.accountId,
                                        accountLabel = label,
                                        tid = p.tid,
                                        title = p.title,
                                        authorName = p.authorName,
                                        boardName = p.boardName,
                                        coverImage = p.images.firstOrNull().orEmpty(),
                                        repliesText = if (p.comments > 0) p.comments.toString() else "",
                                        viewsText = if (p.views > 0) p.views.toString() else "",
                                        timeText = p.timestamp,
                                        sourceTag = "本地缓存",
                                        isLocal = true,
                                        timestampMs = snap.savedAtMs
                                    )
                                )
                            }
                        }
                    }
                }
                snap.boardThreadsMap.values.forEach { bucket ->
                    bucket.threads.forEach { t ->
                        if (t.tid.isNotBlank() && matches(t.title, t.authorName, bucket.boardName, t.tid)) {
                            val key = "${acc.accountId}:t:${t.tid}"
                            if (seenKeys.add(key)) {
                                out.add(
                                    HubSearchItem(
                                        siteId = siteId,
                                        siteName = displayName,
                                        siteAccentArgb = accentColorArgb,
                                        accountId = acc.accountId,
                                        accountLabel = label,
                                        tid = t.tid,
                                        title = t.title,
                                        authorName = t.authorName,
                                        boardName = bucket.boardName,
                                        repliesText = t.repliesCount,
                                        viewsText = t.viewsText,
                                        timeText = t.timeText,
                                        sourceTag = "本地缓存",
                                        isLocal = true,
                                        timestampMs = snap.savedAtMs
                                    )
                                )
                            }
                        }
                    }
                }
                snap.myFavoriteBuckets.values.forEach { bucket ->
                    bucket.items.forEach { f ->
                        if (!f.isBoard && f.targetId.isNotBlank() && matches(f.title, f.typeLabel, f.targetId)) {
                            val key = "${acc.accountId}:t:${f.targetId}"
                            if (seenKeys.add(key)) {
                                out.add(
                                    HubSearchItem(
                                        siteId = siteId,
                                        siteName = displayName,
                                        siteAccentArgb = accentColorArgb,
                                        accountId = acc.accountId,
                                        accountLabel = label,
                                        tid = f.targetId,
                                        title = f.title,
                                        boardName = f.typeLabel,
                                        timeText = f.timeText,
                                        sourceTag = "收藏缓存",
                                        isLocal = true,
                                        timestampMs = snap.savedAtMs
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        out.sortByDescending { it.timestampMs }
        return out
    }

    override suspend fun refreshSignInStatus(accountId: String): Boolean? {
        val c = ChunmanApp.getOrCreateContainer(accountId)
        if (!c.cookieStore.isLoggedIn.value) return null
        val isActive = ChunmanApp.isInitialized() && ChunmanApp.instance.accountId == accountId
        return try {
            val detail = c.repository.fetchSignInDetail()
            val hint = if (detail.streakDays.isNotBlank() && detail.streakDays != "0") {
                "连签${detail.streakDays}天"
            } else {
                ""
            }
            c.syncSignInStatus(detail.isSigned, hint)
            if (detail.username.isNotBlank()) {
                c.syncProfileMeta(detail.username, "", detail.avatar)
            }
            detail.isSigned
        } catch (_: Throwable) {
            null
        } finally {
            if (!isActive) {
                c.evictConnections()
            }
        }
    }

    @Composable
    override fun isActiveThemeDark(accountId: String): Boolean {
        val container = remember(accountId) { ChunmanApp.getOrCreateContainer(accountId) }
        val themeMode by container.settingsStore.themeMode.collectAsState()
        return isThemeDark(themeMode)
    }

    @Composable
    override fun SiteRootContent(
        account: AccountIdentity,
        networkRecoveryTick: Int,
        pendingDeepLink: HubDeepLink?,
        onDeepLinkConsumed: () -> Unit,
        savedNavState: Bundle?,
        onSaveNavState: (Bundle) -> Unit,
        onOpenSiteSwitcher: () -> Unit,
        onOpenAccountManager: () -> Unit,
        onOpenHubSearch: () -> Unit
    ) {
        val container = remember(account.accountId) {
            ChunmanApp.switchActiveAccount(account.accountId)
        }
        val vmOwner = checkNotNull(LocalViewModelStoreOwner.current)
        val tabVm = remember(vmOwner, container.accountId) {
            ViewModelProvider(
                vmOwner,
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return MainTabViewModel(container) as T
                    }
                }
            )[MainTabViewModel::class.java]
        }

        DisposableEffect(container.accountId, tabVm) {
            liveViewModels[container.accountId] = tabVm
            onDispose {
                tabVm.flushSnapshotNow(blocking = false)
            }
        }

        val themeMode by container.settingsStore.themeMode.collectAsState()
        val vaultState by vaultRef.state.collectAsState()
        val siteAccounts = vaultState.accountsBySite[siteId].orEmpty()
        val currentIdentity = siteAccounts.firstOrNull { it.accountId == account.accountId } ?: account

        ChunmanTheme(themeMode = themeMode) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                ChunmanNavRoot(
                    container = container,
                    tabVm = tabVm,
                    activeIdentity = currentIdentity,
                    accountCount = siteAccounts.size,
                    networkRecoveryTick = networkRecoveryTick,
                    pendingDeepLink = pendingDeepLink,
                    onDeepLinkConsumed = onDeepLinkConsumed,
                    savedNavState = savedNavState,
                    onSaveNavState = onSaveNavState,
                    onOpenSiteSwitcher = onOpenSiteSwitcher,
                    onOpenAccountManager = onOpenAccountManager,
                    onOpenHubSearch = onOpenHubSearch
                )
            }
        }
    }
}

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("首页", Icons.Filled.Home, Icons.Outlined.Home),
    BOARDS("板块", Icons.Filled.Forum, Icons.Outlined.Forum),
    CIRCLE("圈子", Icons.Filled.Groups, Icons.Outlined.Groups),
    FOLLOW("关注", Icons.Filled.Subscriptions, Icons.Outlined.Subscriptions),
    PROFILE("我的", Icons.Filled.Person, Icons.Outlined.Person)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun ChunmanNavRoot(
    container: ChunmanContainer,
    tabVm: MainTabViewModel,
    activeIdentity: AccountIdentity,
    accountCount: Int,
    networkRecoveryTick: Int,
    pendingDeepLink: HubDeepLink?,
    onDeepLinkConsumed: () -> Unit,
    savedNavState: Bundle?,
    onSaveNavState: (Bundle) -> Unit,
    onOpenSiteSwitcher: () -> Unit,
    onOpenAccountManager: () -> Unit,
    onOpenHubSearch: () -> Unit
) {
    val navController = rememberNavController()
    var restoredOnce by remember(container.accountId) { mutableStateOf(false) }

    if (!restoredOnce && savedNavState != null) {
        navController.restoreState(savedNavState)
        restoredOnce = true
    } else if (!restoredOnce) {
        restoredOnce = true
    }

    DisposableEffect(navController, container.accountId) {
        onDispose {
            navController.saveState()?.let(onSaveNavState)
        }
    }

    val isLoggedIn by container.cookieStore.isLoggedIn.collectAsState()
    val pendingShield by container.shieldCoordinator.pendingPrompt.collectAsState()

    fun navigateToShieldVerify(url: String = "", reason: String = "") {
        val currentRoute = navController.currentBackStackEntry?.destination?.route.orEmpty()
        if (currentRoute.startsWith("shield_verify") || currentRoute.startsWith("login_verify")) return
        if (currentRoute == "signin") {
            val requested = Uri.parse(url)
            val signIn = Uri.parse(container.repository.signInPageUrl())
            if (requested.path == signIn.path && requested.getQueryParameter("id") == signIn.getQueryParameter("id")) return
        }
        val targetUrl = url.ifBlank {
            "${container.settingsStore.activeBaseUrl()}${AppConfig.PATH_FORUMLIST}&mobile=2"
        }
        navController.navigate("shield_verify?url=${Uri.encode(targetUrl)}&reason=${Uri.encode(reason)}")
    }

    LaunchedEffect(pendingShield?.id) {
        val event = pendingShield ?: return@LaunchedEffect
        container.shieldCoordinator.consumePrompt(event.id)
        navigateToShieldVerify(event.url, event.reason)
    }

    LaunchedEffect(networkRecoveryTick) {
        if (networkRecoveryTick > 0) {
            tabVm.retryFailedTabsIfAny()
        }
    }

    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) {
            tabVm.prefetchFollowIfNeeded()
        }
    }

    fun navigateToBoard(fid: String, name: String) {
        val encodedName = Uri.encode(name)
        navController.navigate("board/$fid?name=$encodedName")
    }

    fun navigateToThread(tid: String, targetPid: String = "") {
        if (targetPid.isNotBlank()) {
            navController.navigate("thread/$tid?pid=${Uri.encode(targetPid)}")
        } else {
            navController.navigate("thread/$tid")
        }
    }

    fun navigateToUser(uid: String, name: String) {
        if (uid.isBlank()) return
        navController.navigate("user/$uid?name=${Uri.encode(name)}")
    }

    fun navigateToPmChat(uid: String, name: String) {
        if (uid.isBlank()) return
        navController.navigate("pm_chat/$uid?name=${Uri.encode(name)}")
    }

    fun navigateToFollowUsers(uid: String, tab: Int, name: String) {
        val targetUid = uid.ifBlank { tabVm.userProfile?.uid.orEmpty() }
        navController.navigate("follow_users?uid=${Uri.encode(targetUid)}&tab=$tab&name=${Uri.encode(name)}")
    }

    fun navigateToTag(tag: ThreadTag) {
        navController.navigate("tag?url=${Uri.encode(tag.url)}&name=${Uri.encode(tag.name)}")
    }

    fun navigateToLoginVerify() {
        navController.navigate("login_verify")
    }

    LaunchedEffect(pendingDeepLink) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        when (link) {
            is HubDeepLink.OpenThread -> if (link.tid.isNotBlank()) navigateToThread(link.tid, link.pid)
            is HubDeepLink.OpenBoard -> if (link.fid.isNotBlank()) navigateToBoard(link.fid, link.name)
            is HubDeepLink.OpenCollection -> Unit
            HubDeepLink.OpenSignIn -> navController.navigate("signin")
        }
        onDeepLinkConsumed()
    }

    fun refreshOnlyTab(tab: MainTab) {
        when (tab) {
            MainTab.HOME -> {
                val isRec = HomeFeedTab.entries[tabVm.homeTabIndex] == HomeFeedTab.RECOMMEND
                tabVm.loadHome(page = 1, append = false, isRefresh = true, sendFeedback = isRec)
            }
            MainTab.BOARDS -> tabVm.loadBoards(isRefresh = true)
            MainTab.CIRCLE -> tabVm.loadCircles(isRefresh = true)
            MainTab.FOLLOW -> tabVm.loadFollow(isRefresh = true)
            MainTab.PROFILE -> {
                val key = PERSONAL_TAB_KEYS.getOrElse(tabVm.profileSubTabIdx) { "thread" }
                tabVm.loadProfile(typeKey = key, isRefresh = true, forceProfile = true)
            }
        }
    }

    NavHost(navController = navController, startDestination = "main") {
        composable("main") {
            val selectedTab = tabVm.selectedMainTab.coerceIn(0, MainTab.entries.lastIndex)
            val currentTab = MainTab.entries[selectedTab]
            val windowInfo = rememberAdaptiveWindowInfo()

            val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
                Box(modifier = contentModifier) {
                    when (currentTab) {
                        MainTab.HOME -> HomeScreen(
                            vm = tabVm,
                            onOpenThread = { navigateToThread(it) },
                            onOpenBoard = ::navigateToBoard,
                            onOpenSearch = { navController.navigate("search") },
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenShieldVerify = { url -> navigateToShieldVerify(url) }
                        )

                        MainTab.BOARDS -> BoardsScreen(
                            vm = tabVm,
                            onOpenBoard = ::navigateToBoard,
                            onOpenThread = { navigateToThread(it) },
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenShieldVerify = { url -> navigateToShieldVerify(url) }
                        )

                        MainTab.CIRCLE -> CircleScreen(
                            vm = tabVm,
                            onOpenBoard = ::navigateToBoard,
                            onOpenThread = { navigateToThread(it) },
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenShieldVerify = { url -> navigateToShieldVerify(url) }
                        )

                        MainTab.FOLLOW -> FollowScreen(
                            vm = tabVm,
                            onOpenThread = { navigateToThread(it) },
                            onOpenBoard = ::navigateToBoard,
                            onOpenUser = ::navigateToUser,
                            onOpenFollowUsers = ::navigateToFollowUsers,
                            onOpenTag = ::navigateToTag,
                            onOpenLoginVerify = ::navigateToLoginVerify,
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenShieldVerify = { url -> navigateToShieldVerify(url) }
                        )

                        MainTab.PROFILE -> ProfileScreen(
                            vm = tabVm,
                            onOpenThread = ::navigateToThread,
                            onOpenBoard = ::navigateToBoard,
                            onOpenUser = ::navigateToUser,
                            onOpenFollowUsers = ::navigateToFollowUsers,
                            onOpenTag = ::navigateToTag,
                            onOpenSignIn = { navController.navigate("signin") },
                            onOpenMessages = { navController.navigate("messages") },
                            onOpenLoginVerify = ::navigateToLoginVerify,
                            onOpenSettings = { navController.navigate("settings") }
                        )
                    }
                }
            }

            if (windowInfo.isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .safeDrawingPadding()
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        header = {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .padding(vertical = 8.dp)
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenSiteSwitcher() }
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_site_chunman_logo),
                                    contentDescription = "切换站点与账号",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (accountCount > 1) {
                                Text(
                                    text = activeIdentity.label.take(4),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        },
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        val railColors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MainTab.entries.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (selected) refreshOnlyTab(tab) else tabVm.selectedMainTab = idx
                                },
                                colors = railColors,
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(bottom = 14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .combinedClickable(
                                        onClick = { navController.navigate("search") },
                                        onLongClick = { onOpenHubSearch() }
                                    )
                            ) {
                                TonalCircleIconButton(
                                    icon = Icons.Outlined.Search,
                                    contentDescription = "搜索（长按跨站搜）",
                                    onClick = { navController.navigate("search") }
                                )
                            }
                            TonalCircleIconButton(
                                icon = Icons.Outlined.Refresh,
                                contentDescription = "刷新",
                                onClick = { refreshOnlyTab(currentTab) }
                            )
                            TonalCircleIconButton(
                                icon = Icons.Outlined.Settings,
                                contentDescription = "设置",
                                onClick = { navController.navigate("settings") }
                            )
                        }
                    }

                    VerticalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )

                    mainContent(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                scrolledContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onOpenSiteSwitcher() }
                                        .padding(end = 6.dp, top = 4.dp, bottom = 4.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_site_chunman_logo),
                                        contentDescription = "切换站点与账号",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = if (currentTab == MainTab.HOME) "春满四合院" else currentTab.label,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Icon(
                                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                                contentDescription = "切换站点",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        val signInTag = activeIdentity.signInShortLabel(isLoggedIn)
                                        val signInState = activeIdentity.dailySignInState()
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "${activeIdentity.displayTitle()} · $signInTag",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    !isLoggedIn -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    signInState == DailySignInState.SIGNED_TODAY -> Color(0xFF1F9D55)
                                                    signInState == DailySignInState.NOT_SIGNED_TODAY -> Color(0xFFD97706)
                                                    else -> MaterialTheme.colorScheme.primary
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 160.dp)
                                            )
                                        }
                                    }
                                }
                            },
                            actions = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(end = 12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .combinedClickable(
                                                onClick = { navController.navigate("search") },
                                                onLongClick = { onOpenHubSearch() }
                                            )
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Search,
                                                contentDescription = "搜索（长按跨站聚合搜索）",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    TonalCircleIconButton(
                                        icon = Icons.Outlined.Refresh,
                                        contentDescription = "刷新",
                                        size = 36.dp,
                                        iconSize = 18.dp,
                                        onClick = { refreshOnlyTab(currentTab) }
                                    )
                                    TonalCircleIconButton(
                                        icon = Icons.Outlined.Settings,
                                        contentDescription = "设置",
                                        size = 36.dp,
                                        iconSize = 18.dp,
                                        onClick = { navController.navigate("settings") }
                                    )
                                }
                            }
                        )
                    },
                    bottomBar = {
                        Column {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                val navColors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                MainTab.entries.forEachIndexed { idx, tab ->
                                    val selected = selectedTab == idx
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (selected) refreshOnlyTab(tab) else tabVm.selectedMainTab = idx
                                        },
                                        colors = navColors,
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    mainContent(
                        Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                }
            }
        }

        composable(
            route = "board/{fid}?name={name}",
            arguments = listOf(
                navArgument("fid") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val fid = entry.arguments?.getString("fid").orEmpty()
            val name = Uri.decode(entry.arguments?.getString("name").orEmpty())
            ForumDisplayScreen(
                fid = fid,
                initialTitle = name,
                vm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenThread = { navigateToThread(it) },
                onOpenSettings = { navController.navigate("settings") },
                onOpenShieldVerify = { url -> navigateToShieldVerify(url) }
            )
        }

        composable(
            route = "thread/{tid}?pid={pid}",
            arguments = listOf(
                navArgument("tid") { type = NavType.StringType },
                navArgument("pid") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val tid = entry.arguments?.getString("tid").orEmpty()
            val pid = Uri.decode(entry.arguments?.getString("pid").orEmpty())
            ThreadDetailScreen(
                tid = tid,
                targetPid = pid,
                tabVm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenThread = { navigateToThread(it) },
                onOpenBoard = ::navigateToBoard,
                onOpenUser = ::navigateToUser,
                onOpenTag = ::navigateToTag,
                onOpenSettings = { navController.navigate("settings") },
                onOpenShieldVerify = { url -> navigateToShieldVerify(url) }
            )
        }

        composable(
            route = "user/{uid}?name={name}",
            arguments = listOf(
                navArgument("uid") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val uid = entry.arguments?.getString("uid").orEmpty()
            val name = Uri.decode(entry.arguments?.getString("name").orEmpty())
            UserSpaceScreen(
                uid = uid,
                initialName = name,
                tabVm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenThread = ::navigateToThread,
                onOpenPmChat = ::navigateToPmChat,
                onOpenFollowUsers = ::navigateToFollowUsers,
                onOpenSettings = { navController.navigate("settings") },
                onOpenShieldVerify = { url -> navigateToShieldVerify(url) }
            )
        }

        composable(
            route = "pm_chat/{uid}?name={name}",
            arguments = listOf(
                navArgument("uid") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val uid = entry.arguments?.getString("uid").orEmpty()
            val name = Uri.decode(entry.arguments?.getString("name").orEmpty())
            PmChatScreen(
                toUid = uid,
                initialName = name,
                onBack = { navController.popBackStack() },
                onOpenUser = ::navigateToUser,
                onOpenSettings = { navController.navigate("settings") },
                onOpenShieldVerify = { url -> navigateToShieldVerify(url) }
            )
        }

        composable(
            route = "follow_users?uid={uid}&tab={tab}&name={name}",
            arguments = listOf(
                navArgument("uid") { type = NavType.StringType; defaultValue = "" },
                navArgument("tab") { type = NavType.IntType; defaultValue = 0 },
                navArgument("name") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val uid = Uri.decode(entry.arguments?.getString("uid").orEmpty())
            val tab = entry.arguments?.getInt("tab") ?: 0
            val name = Uri.decode(entry.arguments?.getString("name").orEmpty())
            FollowUsersScreen(
                uid = uid,
                initialTab = tab,
                userName = name,
                tabVm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenUser = ::navigateToUser,
                onOpenPmChat = ::navigateToPmChat,
                onOpenSettings = { navController.navigate("settings") },
                onOpenShieldVerify = { url -> navigateToShieldVerify(url) }
            )
        }

        composable("signin") {
            SignInScreen(
                container = container,
                onBack = { navController.popBackStack() },
                onSignedIn = {
                    val key = PERSONAL_TAB_KEYS.getOrElse(tabVm.profileSubTabIdx) { "thread" }
                    tabVm.loadProfile(typeKey = key, isRefresh = true, forceProfile = true)
                },
                onOpenSettings = { navController.navigate("settings") }
            )
        }

        composable("messages") {
            MessagesScreen(
                tabVm = tabVm,
                currentUid = tabVm.userProfile?.uid.orEmpty(),
                initialUnreadCounts = tabVm.userProfile?.unreadCounts ?: MessageUnreadCounts(),
                onBack = { navController.popBackStack() },
                onOpenThread = ::navigateToThread,
                onOpenUser = ::navigateToUser,
                onOpenPmChat = ::navigateToPmChat,
                onUnreadChanged = { tabVm.refreshUnreadBadge() },
                onOpenSettings = { navController.navigate("settings") },
                onOpenShieldVerify = { url -> navigateToShieldVerify(url) }
            )
        }

        composable(
            route = "tag?url={url}&name={name}",
            arguments = listOf(
                navArgument("url") { type = NavType.StringType; defaultValue = "" },
                navArgument("name") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val tagUrl = Uri.decode(entry.arguments?.getString("url").orEmpty())
            val tagName = Uri.decode(entry.arguments?.getString("name").orEmpty())
            TagDetailScreen(
                tagUrl = tagUrl,
                initialTagName = tagName,
                tabVm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenThread = ::navigateToThread,
                onOpenBoard = ::navigateToBoard,
                onOpenUser = ::navigateToUser,
                onOpenTag = ::navigateToTag,
                onOpenSettings = { navController.navigate("settings") },
                onOpenShieldVerify = { url -> navigateToShieldVerify(url) }
            )
        }

        composable("search") {
            SearchScreen(
                tabVm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenThread = { navigateToThread(it) },
                onOpenSettings = { navController.navigate("settings") },
                onOpenShieldVerify = { url -> navigateToShieldVerify(url) },
                onOpenHubSearch = onOpenHubSearch
            )
        }

        composable("settings") {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenLoginVerify = ::navigateToLoginVerify,
                onOpenShieldVerify = { url -> navigateToShieldVerify(url) },
                onDataSourceChanged = { tabVm.clearAllCaches() },
                onAuthChanged = { tabVm.clearAuthCaches() },
                onOpenAccountManager = onOpenAccountManager
            )
        }

        composable("login_verify") {
            val loginUrl = "${container.settingsStore.activeBaseUrl()}${AppConfig.PATH_LOGIN}"
            WebViewScreen(
                initialUrl = loginUrl,
                initialTitle = "账号登录验证",
                closeOnLoginSuccess = true,
                onBack = { navController.popBackStack() },
                onOpenThread = null
            )
        }

        composable(
            route = "shield_verify?url={url}&reason={reason}",
            arguments = listOf(
                navArgument("url") { type = NavType.StringType; defaultValue = "" },
                navArgument("reason") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val targetUrl = Uri.decode(entry.arguments?.getString("url").orEmpty())
                .ifBlank { "${container.settingsStore.activeBaseUrl()}${AppConfig.PATH_FORUMLIST}&mobile=2" }
            val reason = Uri.decode(entry.arguments?.getString("reason").orEmpty())
            DisposableEffect(Unit) {
                container.shieldCoordinator.markScreenOpened()
                onDispose {
                    if (container.shieldCoordinator.isVerifyScreenOpen) {
                        container.shieldCoordinator.markScreenClosed(verified = false)
                    }
                }
            }
            WebViewScreen(
                initialUrl = targetUrl,
                initialTitle = "安全过盾验证",
                isShieldVerifyMode = true,
                shieldReason = reason,
                onBack = {
                    container.shieldCoordinator.markScreenClosed(verified = false)
                    navController.popBackStack()
                },
                onVerified = {
                    container.httpClient.evictStaleConnections()
                    container.shieldCoordinator.markScreenClosed(verified = true)
                    tabVm.retryFailedTabsIfAny()
                    navController.popBackStack()
                },
                onOpenThread = null
            )
        }
    }
}
