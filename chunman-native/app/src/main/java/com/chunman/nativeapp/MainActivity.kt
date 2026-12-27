package com.chunman.nativeapp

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
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.chunman.nativeapp.core.AppConfig
import com.chunman.nativeapp.data.HomeFeedTab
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
            val themeMode by ChunmanApp.instance.settingsStore.themeMode.collectAsState()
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

            ChunmanTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ChunmanNavRoot(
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
            // Returning from background / screen-off: drop stale half-closed sockets & auto-retry any failed tab
            ChunmanApp.instance.httpClient.evictStaleConnections()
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
                ChunmanApp.instance.httpClient.evictStaleConnections()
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
        // Re-lock highest refresh rate after folding / unfolding between inner & cover screens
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
            .filter {
                it.physicalWidth == activeMode.physicalWidth &&
                    it.physicalHeight == activeMode.physicalHeight
            }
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
        if (changed) {
            window.attributes = lp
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChunmanNavRoot(
    tabVm: MainTabViewModel,
    networkRecoveryTick: Int = 0
) {
    val navController = rememberNavController()
    val isLoggedIn by ChunmanApp.instance.cookieStore.isLoggedIn.collectAsState()
    val pendingShield by ChunmanApp.instance.shieldCoordinator.pendingPrompt.collectAsState()

    fun navigateToShieldVerify(url: String = "", reason: String = "") {
        val currentRoute = navController.currentBackStackEntry?.destination?.route.orEmpty()
        if (currentRoute.startsWith("shield_verify") || currentRoute.startsWith("login_verify")) return
        val targetUrl = url.ifBlank {
            "${ChunmanApp.instance.settingsStore.activeBaseUrl()}${AppConfig.PATH_FORUMLIST}&mobile=2"
        }
        navController.navigate("shield_verify?url=${Uri.encode(targetUrl)}&reason=${Uri.encode(reason)}")
    }

    // Automatically open shield verification WebView whenever any request hits Cloudflare / WAF shield
    LaunchedEffect(pendingShield?.id) {
        val event = pendingShield ?: return@LaunchedEffect
        ChunmanApp.instance.shieldCoordinator.consumePrompt(event.id)
        navigateToShieldVerify(event.url, event.reason)
    }

    // Auto-recover any tab sitting on an error state when returning from background or network/VPN reconnects
    LaunchedEffect(networkRecoveryTick) {
        if (networkRecoveryTick > 0) {
            tabVm.retryFailedTabsIfAny()
        }
    }

    // Proactively pre-warm Follow feed + tags/boards right after launch so switching to Follow is instant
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

    // Dedicated auth-only verification channel when logged out (closes automatically once _auth cookie syncs)
    fun navigateToLoginVerify() {
        navController.navigate("login_verify")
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
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                    contentDescription = "春满四合院",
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
                            TonalCircleIconButton(
                                icon = Icons.Outlined.Search,
                                contentDescription = "搜索",
                                onClick = { navController.navigate("search") }
                            )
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (currentTab == MainTab.HOME) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Text(
                                        text = if (currentTab == MainTab.HOME) "春满四合院" else currentTab.label,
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
                                    TonalCircleIconButton(
                                        icon = Icons.Outlined.Search,
                                        contentDescription = "搜索",
                                        size = 36.dp,
                                        iconSize = 18.dp,
                                        onClick = { navController.navigate("search") }
                                    )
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
                onBack = { navController.popBackStack() },
                onSignedIn = {
                    val key = PERSONAL_TAB_KEYS.getOrElse(tabVm.profileSubTabIdx) { "thread" }
                    tabVm.loadProfile(typeKey = key, isRefresh = true, forceProfile = true)
                },
                onOpenSettings = { navController.navigate("settings") },
                onOpenShieldVerify = { url -> navigateToShieldVerify(url) }
            )
        }

        composable("messages") {
            MessagesScreen(
                tabVm = tabVm,
                currentUid = tabVm.userProfile?.uid.orEmpty(),
                initialUnreadCounts = tabVm.userProfile?.unreadCounts ?: com.chunman.nativeapp.data.MessageUnreadCounts(),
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
                onOpenShieldVerify = { url -> navigateToShieldVerify(url) }
            )
        }

        composable("settings") {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenLoginVerify = ::navigateToLoginVerify,
                onOpenShieldVerify = { url -> navigateToShieldVerify(url) },
                onDataSourceChanged = { tabVm.clearAllCaches() },
                onAuthChanged = { tabVm.clearAuthCaches() }
            )
        }

        composable("login_verify") {
            val loginUrl = "${ChunmanApp.instance.settingsStore.activeBaseUrl()}${AppConfig.PATH_LOGIN}"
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
                .ifBlank { "${ChunmanApp.instance.settingsStore.activeBaseUrl()}${AppConfig.PATH_FORUMLIST}&mobile=2" }
            val reason = Uri.decode(entry.arguments?.getString("reason").orEmpty())
            androidx.compose.runtime.DisposableEffect(Unit) {
                ChunmanApp.instance.shieldCoordinator.markScreenOpened()
                onDispose {
                    if (ChunmanApp.instance.shieldCoordinator.isVerifyScreenOpen) {
                        ChunmanApp.instance.shieldCoordinator.markScreenClosed(verified = false)
                    }
                }
            }
            WebViewScreen(
                initialUrl = targetUrl,
                initialTitle = "安全过盾验证",
                isShieldVerifyMode = true,
                shieldReason = reason,
                onBack = {
                    ChunmanApp.instance.shieldCoordinator.markScreenClosed(verified = false)
                    navController.popBackStack()
                },
                onVerified = {
                    ChunmanApp.instance.httpClient.evictStaleConnections()
                    ChunmanApp.instance.shieldCoordinator.markScreenClosed(verified = true)
                    tabVm.retryFailedTabsIfAny()
                    navController.popBackStack()
                },
                onOpenThread = null
            )
        }
    }
}
