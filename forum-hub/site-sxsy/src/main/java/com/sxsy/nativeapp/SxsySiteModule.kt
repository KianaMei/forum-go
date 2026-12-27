package com.sxsy.nativeapp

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
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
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
import com.forumhub.core.AccountIdentity
import com.forumhub.core.AccountVault
import com.forumhub.core.DailySignInState
import com.forumhub.core.HubDeepLink
import com.forumhub.core.HubOnlineSearchSiteOutcome
import com.forumhub.core.HubSearchItem
import com.forumhub.core.SiteAccountSummary
import com.forumhub.core.SiteModule
import com.sxsy.nativeapp.core.AppConfig
import com.sxsy.nativeapp.core.AuthRequiredException
import com.sxsy.nativeapp.core.CloudflareChallengeException
import com.sxsy.nativeapp.core.TabStateSnapshotStore
import com.sxsy.nativeapp.data.MessageUnreadCounts
import com.sxsy.nativeapp.data.ThreadTag
import com.sxsy.nativeapp.ui.components.CookieImportDialog
import com.sxsy.nativeapp.ui.components.LoginGateView
import com.sxsy.nativeapp.ui.components.TonalCircleIconButton
import com.sxsy.nativeapp.ui.components.WebViewScreen
import com.sxsy.nativeapp.ui.screens.AnnouncementsScreen
import com.sxsy.nativeapp.ui.screens.BoardsScreen
import com.sxsy.nativeapp.ui.screens.CollectionDetailScreen
import com.sxsy.nativeapp.ui.screens.CollectionScreen
import com.sxsy.nativeapp.ui.screens.CreditLogScreen
import com.sxsy.nativeapp.ui.screens.FeedScreen
import com.sxsy.nativeapp.ui.screens.ForumDisplayScreen
import com.sxsy.nativeapp.ui.screens.FriendsScreen
import com.sxsy.nativeapp.ui.screens.HomeScreen
import com.sxsy.nativeapp.ui.screens.MessagesScreen
import com.sxsy.nativeapp.ui.screens.NewThreadScreen
import com.sxsy.nativeapp.ui.screens.PERSONAL_TAB_KEYS
import com.sxsy.nativeapp.ui.screens.PmChatScreen
import com.sxsy.nativeapp.ui.screens.ProfileScreen
import com.sxsy.nativeapp.ui.screens.SearchScreen
import com.sxsy.nativeapp.ui.screens.SettingsScreen
import com.sxsy.nativeapp.ui.screens.SignInScreen
import com.sxsy.nativeapp.ui.screens.TagDetailScreen
import com.sxsy.nativeapp.ui.screens.TagHubScreen
import com.sxsy.nativeapp.ui.screens.TasksScreen
import com.sxsy.nativeapp.ui.screens.ThreadDetailScreen
import com.sxsy.nativeapp.ui.screens.UserSpaceScreen
import com.sxsy.nativeapp.ui.state.MainTabViewModel
import com.sxsy.nativeapp.ui.theme.SxsyTheme
import com.sxsy.nativeapp.ui.theme.isThemeDark
import com.sxsy.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap

object SxsySiteModule : SiteModule {
    const val SITE_ID = "sxsy"

    override val siteId: String = SITE_ID
    override val displayName: String = "尚香书苑"
    override val shortName: String = "尚香"
    override val subtitle: String = "小说与资源社区 · 淘帖 / 附件 / 多配色"
    override val accentColorArgb: Long = 0xFF2B7ACD
    override val logoResId: Int = R.drawable.ic_site_sxsy_logo
    override val prefBaseNames: List<String> = listOf(
        SxsyContainer.PREFS_SETTINGS_BASE,
        SxsyContainer.PREFS_COOKIES_BASE,
        SxsyContainer.PREFS_HISTORY_BASE
    )
    override val snapshotBaseFileNames: List<String> = listOf(TabStateSnapshotStore.FILE_NAME)

    private lateinit var vaultRef: AccountVault
    private val liveViewModels = ConcurrentHashMap<String, MainTabViewModel>()

    override fun initSite(appContext: Context, vault: AccountVault) {
        vaultRef = vault
        SxsyApp.initialize(appContext, vault)
    }

    override fun ownsHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        if (AppConfig.isForumHost(host)) return true
        if (!SxsyApp.isInitialized()) return false
        return SxsyApp.initializedContainers().any { c ->
            val activeHost = runCatching { Uri.parse(c.settingsStore.activeBaseUrl()).host }.getOrNull()
            !activeHost.isNullOrBlank() && host.equals(activeHost, ignoreCase = true)
        }
    }

    override fun domainUrlsFor(accountId: String): List<String> {
        return SxsyApp.getOrCreateContainer(accountId).cookieStore.domainUrls()
    }

    override fun activeAccountId(): String = SxsyApp.instance.accountId

    override fun activeMediaClient(): OkHttpClient = SxsyApp.instance.httpClient.mediaClient

    override fun accountSummary(account: AccountIdentity): SiteAccountSummary {
        val c = SxsyApp.getOrCreateContainer(account.accountId)
        return SiteAccountSummary(
            account = account,
            isLoggedIn = c.cookieStore.isLoggedIn.value,
            cookieCount = c.cookieStore.cookieCount.value,
            activeBaseUrl = c.settingsStore.activeBaseUrl()
        )
    }

    override fun activateAccount(account: AccountIdentity) {
        SxsyApp.switchActiveAccount(account.accountId)
    }

    override fun onAccountSwitchingAway(accountId: String) {
        liveViewModels[accountId]?.flushSnapshotNow(blocking = false)
        SxsyApp.getOrCreateContainer(accountId).evictConnections()
    }

    override fun onAccountDeleted(accountId: String) {
        liveViewModels.remove(accountId)
        SxsyApp.removeContainer(accountId)
    }

    override fun evictActiveConnections() {
        if (SxsyApp.isInitialized()) {
            SxsyApp.instance.evictConnections()
        }
    }

    override fun flushAllInitializedSnapshots(blocking: Boolean) {
        liveViewModels.values.forEach { vm ->
            runCatching { vm.flushSnapshotNow(blocking = blocking) }
        }
    }

    override suspend fun searchOnline(query: String, page: Int): HubOnlineSearchSiteOutcome {
        val container = SxsyApp.instance
        val identity = container.identity()
        if (!container.cookieStore.isLoggedIn.value) {
            return HubOnlineSearchSiteOutcome(
                siteId = siteId,
                siteName = displayName,
                siteAccentArgb = accentColorArgb,
                accountId = identity.accountId,
                accountLabel = identity.displayTitle(),
                errorMessage = "当前账号未登录尚香书苑，请先登录后搜索",
                requiresLogin = true
            )
        }
        return runCatching {
            val res = container.repository.searchThreads(query = query, page = page)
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
                    excerpt = item.excerpt,
                    coverImage = item.thumbnails.firstOrNull().orEmpty(),
                    repliesText = item.repliesCount,
                    viewsText = item.viewsText,
                    timeText = item.timeText,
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
                hasNext = res.hasNext,
                noticeMessage = res.noticeMessage
            )
        }.getOrElse { err ->
            HubOnlineSearchSiteOutcome(
                siteId = siteId,
                siteName = displayName,
                siteAccentArgb = accentColorArgb,
                accountId = identity.accountId,
                accountLabel = identity.displayTitle(),
                errorMessage = err.message ?: "尚香书苑搜索失败",
                requiresLogin = err is AuthRequiredException,
                requiresShield = err is CloudflareChallengeException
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
            val c = SxsyApp.getOrCreateContainer(acc.accountId)
            val label = acc.displayTitle()

            // 1. Purchase history
            c.historyStore.snapshotPurchaseRecords().forEach { rec ->
                if (matches(rec.title, rec.authorName, rec.boardName, rec.excerpt, rec.tid)) {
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
                                excerpt = rec.excerpt,
                                coverImage = rec.coverImage,
                                repliesText = rec.replies,
                                viewsText = rec.views,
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
                if (matches(rec.title, rec.authorName, rec.boardName, rec.excerpt, rec.tid)) {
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
                                excerpt = rec.excerpt,
                                coverImage = rec.coverImage,
                                repliesText = rec.replies,
                                viewsText = rec.views,
                                timeText = if (rec.lastReadPage > 1) "读至第${rec.lastReadPage}页" else "",
                                sourceTag = "浏览足迹",
                                isLocal = true,
                                timestampMs = rec.visitedAtMs
                            )
                        )
                    }
                }
            }

            // 3. Collection history
            c.historyStore.snapshotCollectionRecords().forEach { rec ->
                if (matches(rec.name, rec.description, rec.authorName, rec.ctid)) {
                    val key = "${acc.accountId}:c:${rec.ctid}"
                    if (seenKeys.add(key)) {
                        out.add(
                            HubSearchItem(
                                siteId = siteId,
                                siteName = displayName,
                                siteAccentArgb = accentColorArgb,
                                accountId = acc.accountId,
                                accountLabel = label,
                                ctid = rec.ctid,
                                title = rec.name.ifBlank { "淘专辑 #${rec.ctid}" },
                                authorName = rec.authorName,
                                boardName = "淘帖专辑",
                                excerpt = rec.description,
                                sourceTag = "淘帖足迹",
                                isLocal = true,
                                timestampMs = rec.visitedAtMs
                            )
                        )
                    }
                }
            }

            // 4. Cached threads from snapshot (home rankings + boards + personal)
            val snap = c.tabSnapshotStore.loadSnapshot(c.settingsStore.activeBaseUrl())
            if (snap != null) {
                snap.homeData?.tabs?.forEach { tab ->
                    tab.items.forEach { item ->
                        if (item.tid.isNotBlank() && matches(item.title, tab.title, item.metaBadge, item.tid)) {
                            val key = "${acc.accountId}:t:${item.tid}"
                            if (seenKeys.add(key)) {
                                out.add(
                                    HubSearchItem(
                                        siteId = siteId,
                                        siteName = displayName,
                                        siteAccentArgb = accentColorArgb,
                                        accountId = acc.accountId,
                                        accountLabel = label,
                                        tid = item.tid,
                                        title = item.title,
                                        boardName = tab.title,
                                        timeText = item.metaBadge,
                                        sourceTag = "本地缓存",
                                        isLocal = true,
                                        timestampMs = snap.savedAtMs
                                    )
                                )
                            }
                        }
                    }
                }
                val cachedThreads = buildList {
                    snap.boardThreadsMap.values.forEach { addAll(it.threads) }
                    snap.personalBuckets.values.forEach { addAll(it.items) }
                }
                cachedThreads.forEach { t ->
                    if (t.tid.isNotBlank() && matches(t.title, t.authorName, t.boardName, t.excerpt, t.tid)) {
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
                                    boardName = t.boardName,
                                    excerpt = t.excerpt,
                                    coverImage = t.thumbnails.firstOrNull().orEmpty(),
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
        }

        out.sortByDescending { it.timestampMs }
        return out
    }

    override suspend fun refreshSignInStatus(accountId: String): Boolean? {
        val c = SxsyApp.getOrCreateContainer(accountId)
        if (!c.cookieStore.isLoggedIn.value) return null
        val isActive = SxsyApp.isInitialized() && SxsyApp.instance.accountId == accountId
        return try {
            val detail = c.repository.fetchSignInDetail()
            val hint = if (detail.streakDays.isNotBlank() && detail.streakDays != "0") {
                "连签${detail.streakDays}天"
            } else {
                ""
            }
            c.syncSignInStatus(detail.isSigned, hint)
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
        val container = remember(accountId) { SxsyApp.getOrCreateContainer(accountId) }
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
            SxsyApp.switchActiveAccount(account.accountId)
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

        SxsyTheme(themeMode = themeMode) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                SxsyNavRoot(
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
    BOARDS("版块", Icons.Filled.Forum, Icons.Outlined.Forum),
    COLLECTION("淘帖", Icons.Filled.CollectionsBookmark, Icons.Outlined.CollectionsBookmark),
    FEED("动态", Icons.Filled.DynamicFeed, Icons.Outlined.DynamicFeed),
    PROFILE("我的", Icons.Filled.Person, Icons.Outlined.Person)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun SxsyNavRoot(
    container: SxsyContainer,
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
    var showLoginCookieImport by remember { mutableStateOf(false) }

    fun navigateToCloudflare(url: String, reason: String = "") {
        val currentRoute = navController.currentBackStackEntry?.destination?.route.orEmpty()
        if (currentRoute.startsWith("cloudflare")) return
        val targetUrl = url.ifBlank {
            "${container.settingsStore.activeBaseUrl()}${AppConfig.PATH_HOME}"
        }
        navController.navigate("cloudflare?url=${Uri.encode(targetUrl)}&reason=${Uri.encode(reason)}")
    }

    LaunchedEffect(pendingShield?.id) {
        val event = pendingShield ?: return@LaunchedEffect
        container.shieldCoordinator.consumePrompt(event.id)
        navigateToCloudflare(event.url, event.reason)
    }

    LaunchedEffect(networkRecoveryTick) {
        if (networkRecoveryTick > 0) {
            tabVm.retryFailedTabsIfAny()
        }
    }

    fun navigateToBoard(fid: String, name: String) {
        navController.navigate("board/$fid?name=${Uri.encode(name)}")
    }

    fun navigateToCollection(ctid: String, name: String) {
        navController.navigate("collection/$ctid?name=${Uri.encode(name)}")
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

    fun navigateToTagQuery(tagId: String, tagName1: String, tagName2: String = "") {
        navController.navigate(
            "tag?id=${Uri.encode(tagId)}&name=${Uri.encode(tagName1)}&name2=${Uri.encode(tagName2)}"
        )
    }

    fun navigateToTag(tag: ThreadTag) {
        navigateToTagQuery(tag.tagId, tag.name, "")
    }

    fun navigateToNewThread(fid: String, name: String) {
        navController.navigate("newthread/$fid?name=${Uri.encode(name)}")
    }

    LaunchedEffect(pendingDeepLink) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        when (link) {
            is HubDeepLink.OpenThread -> if (link.tid.isNotBlank()) navigateToThread(link.tid, link.pid)
            is HubDeepLink.OpenCollection -> if (link.ctid.isNotBlank()) navigateToCollection(link.ctid, link.name)
            is HubDeepLink.OpenBoard -> if (link.fid.isNotBlank()) navigateToBoard(link.fid, link.name)
            HubDeepLink.OpenSignIn -> navController.navigate("signin")
        }
        onDeepLinkConsumed()
    }

    fun refreshOnlyTab(tab: MainTab) {
        when (tab) {
            MainTab.HOME -> tabVm.loadHome(isRefresh = true)
            MainTab.BOARDS -> tabVm.loadBoards(isRefresh = true)
            MainTab.COLLECTION -> tabVm.loadCollections(page = 1, append = false, isRefresh = true)
            MainTab.FEED -> tabVm.loadFeed(isRefresh = true)
            MainTab.PROFILE -> {
                val key = PERSONAL_TAB_KEYS.getOrElse(tabVm.profileSubTabIdx) { "thread" }
                tabVm.loadProfile(typeKey = key, isRefresh = true, forceProfile = true)
            }
        }
    }

    if (showLoginCookieImport) {
        CookieImportDialog(
            onDismiss = { showLoginCookieImport = false },
            onImported = {
                showLoginCookieImport = false
                tabVm.clearAllCaches()
                tabVm.loadHome(isRefresh = false)
            }
        )
    }

    NavHost(navController = navController, startDestination = "main") {
        composable("main") {
            if (!isLoggedIn) {
                LoginGateView(
                    onLoginSuccess = {
                        tabVm.clearAllCaches()
                        tabVm.loadHome(isRefresh = false)
                    },
                    onCloudflareVerify = ::navigateToCloudflare,
                    onImportCookie = { showLoginCookieImport = true },
                    onOpenSettings = { navController.navigate("settings") },
                    onOpenSiteSwitcher = onOpenSiteSwitcher,
                    onOpenAccountManager = onOpenAccountManager
                )
                return@composable
            }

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
                            onOpenSignIn = { navController.navigate("signin") },
                            onOpenAnnouncements = { navController.navigate("announcements") },
                            onOpenTagHub = { navController.navigate("tags") },
                            onOpenSearch = { navController.navigate("search") },
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenCloudflare = ::navigateToCloudflare
                        )

                        MainTab.BOARDS -> BoardsScreen(
                            vm = tabVm,
                            onOpenBoard = ::navigateToBoard,
                            onOpenThread = { navigateToThread(it) },
                            onOpenUser = ::navigateToUser,
                            onOpenTag = ::navigateToTag,
                            onOpenNewThread = ::navigateToNewThread,
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenCloudflare = ::navigateToCloudflare
                        )

                        MainTab.COLLECTION -> CollectionScreen(
                            vm = tabVm,
                            onOpenCollection = ::navigateToCollection,
                            onOpenUser = ::navigateToUser,
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenCloudflare = ::navigateToCloudflare
                        )

                        MainTab.FEED -> FeedScreen(
                            vm = tabVm,
                            onOpenThread = { navigateToThread(it) },
                            onOpenUser = ::navigateToUser,
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenCloudflare = ::navigateToCloudflare
                        )

                        MainTab.PROFILE -> ProfileScreen(
                            vm = tabVm,
                            onOpenThread = ::navigateToThread,
                            onOpenBoard = ::navigateToBoard,
                            onOpenCollection = ::navigateToCollection,
                            onOpenUser = ::navigateToUser,
                            onOpenTag = ::navigateToTag,
                            onOpenTagQuery = ::navigateToTagQuery,
                            onOpenSignIn = { navController.navigate("signin") },
                            onOpenMessages = { navController.navigate("messages") },
                            onOpenFriends = { navController.navigate("friends") },
                            onOpenTasks = { navController.navigate("tasks") },
                            onOpenCreditLog = { navController.navigate("creditlog") },
                            onOpenTagHub = { navController.navigate("tags") },
                            onOpenAnnouncements = { navController.navigate("announcements") },
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenCloudflare = ::navigateToCloudflare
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
                                color = Color(0xFF2B7ACD),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .padding(vertical = 8.dp)
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenSiteSwitcher() }
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_site_sxsy_logo),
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
                                onClick = { if (selected) refreshOnlyTab(tab) else tabVm.selectedMainTab = idx },
                                colors = railColors,
                                icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                label = { Text(tab.label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) }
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
                                TonalCircleIconButton(Icons.Outlined.Search, "搜索（长按跨站搜）", { navController.navigate("search") })
                            }
                            TonalCircleIconButton(Icons.Outlined.Refresh, "刷新", { refreshOnlyTab(currentTab) })
                            TonalCircleIconButton(Icons.Outlined.Settings, "设置", { navController.navigate("settings") })
                        }
                    }

                    VerticalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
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
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF2B7ACD),
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_site_sxsy_logo),
                                            contentDescription = "切换站点与账号",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = if (currentTab == MainTab.HOME) "尚香书苑" else currentTab.label,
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
                                    TonalCircleIconButton(Icons.Outlined.Refresh, "刷新", { refreshOnlyTab(currentTab) }, size = 36.dp, iconSize = 18.dp)
                                    TonalCircleIconButton(Icons.Outlined.Settings, "设置", { navController.navigate("settings") }, size = 36.dp, iconSize = 18.dp)
                                }
                            }
                        )
                    },
                    bottomBar = {
                        Column {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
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
                                        onClick = { if (selected) refreshOnlyTab(tab) else tabVm.selectedMainTab = idx },
                                        colors = navColors,
                                        icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                        label = { Text(tab.label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    mainContent(Modifier.fillMaxSize().padding(innerPadding))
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
                onOpenUser = ::navigateToUser,
                onOpenTag = ::navigateToTag,
                onOpenNewThread = ::navigateToNewThread,
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare
            )
        }

        composable(
            route = "collection/{ctid}?name={name}",
            arguments = listOf(
                navArgument("ctid") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val ctid = entry.arguments?.getString("ctid").orEmpty()
            val name = Uri.decode(entry.arguments?.getString("name").orEmpty())
            CollectionDetailScreen(
                ctid = ctid,
                initialTitle = name,
                vm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenThread = { navigateToThread(it) },
                onOpenUser = ::navigateToUser,
                onOpenTag = ::navigateToTag,
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare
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
                vm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenThread = { navigateToThread(it) },
                onOpenBoard = ::navigateToBoard,
                onOpenCollection = ::navigateToCollection,
                onOpenUser = ::navigateToUser,
                onOpenTag = ::navigateToTag,
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare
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
                vm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenThread = ::navigateToThread,
                onOpenBoard = ::navigateToBoard,
                onOpenTag = ::navigateToTag,
                onOpenPmChat = ::navigateToPmChat,
                onOpenFriends = { navController.navigate("friends") },
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare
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
                onOpenCloudflare = ::navigateToCloudflare
            )
        }

        composable("friends") {
            FriendsScreen(
                vm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenUser = ::navigateToUser,
                onOpenPmChat = ::navigateToPmChat,
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare
            )
        }

        composable("tags") {
            TagHubScreen(
                vm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenTag = ::navigateToTagQuery,
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare
            )
        }

        composable(
            route = "tag?id={id}&name={name}&name2={name2}",
            arguments = listOf(
                navArgument("id") { type = NavType.StringType; defaultValue = "" },
                navArgument("name") { type = NavType.StringType; defaultValue = "" },
                navArgument("name2") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val tagId = Uri.decode(entry.arguments?.getString("id").orEmpty())
            val tagName = Uri.decode(entry.arguments?.getString("name").orEmpty())
            val tagName2 = Uri.decode(entry.arguments?.getString("name2").orEmpty())
            TagDetailScreen(
                tagId = tagId,
                initialTagName = tagName,
                initialSecondTag = tagName2,
                vm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenThread = { navigateToThread(it) },
                onOpenBoard = ::navigateToBoard,
                onOpenUser = ::navigateToUser,
                onOpenTag = ::navigateToTag,
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare
            )
        }

        composable("signin") {
            SignInScreen(
                onBack = { navController.popBackStack() },
                onSignedIn = { tabVm.loadHome(isRefresh = true) },
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare
            )
        }

        composable("messages") {
            MessagesScreen(
                vm = tabVm,
                currentUid = tabVm.userProfile?.uid.orEmpty(),
                initialUnreadCounts = tabVm.userProfile?.unreadCounts ?: MessageUnreadCounts(),
                onBack = { navController.popBackStack() },
                onOpenThread = { navigateToThread(it) },
                onOpenUser = ::navigateToUser,
                onOpenPmChat = ::navigateToPmChat,
                onUnreadChanged = { tabVm.refreshUnreadBadge() },
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare
            )
        }

        composable("tasks") {
            TasksScreen(
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare
            )
        }

        composable("creditlog") {
            CreditLogScreen(
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare
            )
        }

        composable("announcements") {
            AnnouncementsScreen(
                vm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenThread = { navigateToThread(it) },
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare
            )
        }

        composable(
            route = "newthread/{fid}?name={name}",
            arguments = listOf(
                navArgument("fid") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val fid = entry.arguments?.getString("fid").orEmpty()
            val name = Uri.decode(entry.arguments?.getString("name").orEmpty())
            NewThreadScreen(
                fid = fid,
                boardName = name,
                onBack = { navController.popBackStack() },
                onPublished = {
                    tabVm.removeBoardThreads(fid)
                    navController.popBackStack()
                },
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare
            )
        }

        composable("search") {
            SearchScreen(
                vm = tabVm,
                onBack = { navController.popBackStack() },
                onOpenThread = { navigateToThread(it) },
                onOpenBoard = ::navigateToBoard,
                onOpenUser = ::navigateToUser,
                onOpenTagHub = { navController.navigate("tags") },
                onOpenTag = ::navigateToTag,
                onOpenSettings = { navController.navigate("settings") },
                onOpenCloudflare = ::navigateToCloudflare,
                onOpenHubSearch = onOpenHubSearch
            )
        }

        composable("settings") {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenCloudflare = ::navigateToCloudflare,
                onDataSourceChanged = { tabVm.clearAllCaches() },
                onAuthChanged = { tabVm.clearAuthCaches() },
                onOpenAccountManager = onOpenAccountManager
            )
        }

        composable(
            route = "cloudflare?url={url}&reason={reason}",
            arguments = listOf(
                navArgument("url") { type = NavType.StringType; defaultValue = "" },
                navArgument("reason") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val url = Uri.decode(entry.arguments?.getString("url").orEmpty())
                .ifBlank { "${container.settingsStore.activeBaseUrl()}${AppConfig.PATH_HOME}" }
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
                initialUrl = url,
                initialTitle = "安全过盾验证",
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
                }
            )
        }
    }
}
