package com.sxsy.nativeapp

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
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
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private lateinit var tabVm: MainTabViewModel
    private var hasPausedOnce = false
    private val networkRecoveryTick = MutableStateFlow(0)
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tabVm = ViewModelProvider(this)[MainTabViewModel::class.java]
        enableEdgeToEdge()
        requestHighestRefreshRate()
        registerNetworkRecovery()
        setContent {
            val themeMode by SxsyApp.instance.settingsStore.themeMode.collectAsState()
            val dark = isThemeDark(themeMode)
            val recoveryTick by networkRecoveryTick.collectAsState()

            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (dark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            SxsyTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SxsyNavRoot(
                        tabVm = tabVm,
                        networkRecoveryTick = recoveryTick
                    )
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        hasPausedOnce = true
        if (::tabVm.isInitialized) {
            tabVm.flushSnapshotNow(blocking = false)
        }
    }

    override fun onStop() {
        super.onStop()
        if (::tabVm.isInitialized) {
            tabVm.flushSnapshotNow(blocking = true)
        }
    }

    override fun onResume() {
        super.onResume()
        requestHighestRefreshRate()
        if (hasPausedOnce) {
            SxsyApp.instance.httpClient.evictStaleConnections()
            networkRecoveryTick.value += 1
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        networkCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
    }

    private fun registerNetworkRecovery() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        connectivityManager = cm
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                SxsyApp.instance.httpClient.evictStaleConnections()
                networkRecoveryTick.value += 1
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                    networkRecoveryTick.value += 1
                }
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(cb)
            networkCallback = cb
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) requestHighestRefreshRate()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        window.decorView.post { requestHighestRefreshRate() }
    }

    @Suppress("DEPRECATION")
    private fun requestHighestRefreshRate() {
        val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            windowManager.defaultDisplay
        } ?: return

        val modes = currentDisplay.supportedModes
        if (modes.isNullOrEmpty()) return
        val activeMode = currentDisplay.mode
        val bestMode = modes
            .filter { it.physicalWidth == activeMode.physicalWidth && it.physicalHeight == activeMode.physicalHeight }
            .maxByOrNull { it.refreshRate }
            ?: modes.maxByOrNull { it.refreshRate }
            ?: return

        val lp = window.attributes
        var changed = false
        if (lp.preferredDisplayModeId != bestMode.modeId) {
            lp.preferredDisplayModeId = bestMode.modeId
            changed = true
        }
        if (lp.preferredRefreshRate != bestMode.refreshRate) {
            lp.preferredRefreshRate = bestMode.refreshRate
            changed = true
        }
        if (changed) window.attributes = lp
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SxsyNavRoot(
    tabVm: MainTabViewModel,
    networkRecoveryTick: Int = 0
) {
    val navController = rememberNavController()
    val isLoggedIn by SxsyApp.instance.cookieStore.isLoggedIn.collectAsState()
    val pendingShield by SxsyApp.instance.shieldCoordinator.pendingPrompt.collectAsState()
    var showLoginCookieImport by remember { mutableStateOf(false) }

    // Dedicated Cloudflare / WAF challenge pass-through ONLY
    fun navigateToCloudflare(url: String, reason: String = "") {
        val currentRoute = navController.currentBackStackEntry?.destination?.route.orEmpty()
        if (currentRoute.startsWith("cloudflare")) return
        val targetUrl = url.ifBlank {
            "${SxsyApp.instance.settingsStore.activeBaseUrl()}${com.sxsy.nativeapp.core.AppConfig.PATH_HOME}"
        }
        navController.navigate("cloudflare?url=${Uri.encode(targetUrl)}&reason=${Uri.encode(reason)}")
    }

    LaunchedEffect(pendingShield?.id) {
        val event = pendingShield ?: return@LaunchedEffect
        SxsyApp.instance.shieldCoordinator.consumePrompt(event.id)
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
                    onOpenSettings = { navController.navigate("settings") }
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
                                color = androidx.compose.ui.graphics.Color(0xFF2B7ACD),
                                shadowElevation = 2.dp,
                                modifier = Modifier.padding(vertical = 8.dp).size(44.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                    contentDescription = "尚香书苑",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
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
                            TonalCircleIconButton(Icons.Outlined.Search, "搜索", { navController.navigate("search") })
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (currentTab == MainTab.HOME) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = androidx.compose.ui.graphics.Color(0xFF2B7ACD),
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Text(
                                        text = if (currentTab == MainTab.HOME) "尚香书苑" else currentTab.label,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            },
                            actions = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(end = 12.dp)
                                ) {
                                    TonalCircleIconButton(Icons.Outlined.Search, "搜索", { navController.navigate("search") }, size = 36.dp, iconSize = 18.dp)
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
                initialUnreadCounts = tabVm.userProfile?.unreadCounts ?: com.sxsy.nativeapp.data.MessageUnreadCounts(),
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
                onOpenCloudflare = ::navigateToCloudflare
            )
        }

        composable("settings") {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenCloudflare = ::navigateToCloudflare,
                onDataSourceChanged = { tabVm.clearAllCaches() },
                onAuthChanged = { tabVm.clearAuthCaches() }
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
                .ifBlank { "${SxsyApp.instance.settingsStore.activeBaseUrl()}${com.sxsy.nativeapp.core.AppConfig.PATH_HOME}" }
            val reason = Uri.decode(entry.arguments?.getString("reason").orEmpty())
            androidx.compose.runtime.DisposableEffect(Unit) {
                SxsyApp.instance.shieldCoordinator.markScreenOpened()
                onDispose {
                    if (SxsyApp.instance.shieldCoordinator.isVerifyScreenOpen) {
                        SxsyApp.instance.shieldCoordinator.markScreenClosed(verified = false)
                    }
                }
            }
            WebViewScreen(
                initialUrl = url,
                initialTitle = "安全过盾验证",
                shieldReason = reason,
                onBack = {
                    SxsyApp.instance.shieldCoordinator.markScreenClosed(verified = false)
                    navController.popBackStack()
                },
                onVerified = {
                    SxsyApp.instance.httpClient.evictStaleConnections()
                    SxsyApp.instance.shieldCoordinator.markScreenClosed(verified = true)
                    tabVm.retryFailedTabsIfAny()
                    navController.popBackStack()
                }
            )
        }
    }
}
