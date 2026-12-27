package com.forumhub.nativeapp

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.forumhub.core.AccountIdentity
import com.forumhub.core.HubDeepLink
import com.forumhub.core.SiteModule
import com.forumhub.nativeapp.ui.HubSearchScreen
import com.forumhub.nativeapp.ui.SiteAccountSwitcherSheet
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Holds an isolated ViewModelStore + NavHost savedState Bundle for one (siteId, accountId) session
 * so switching sites or accounts restores the exact prior page, scroll offset, and tab cache.
 */
private class SessionSlot(
    val key: String,
    val siteId: String,
    val accountId: String
) : ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()
    var savedNavState: Bundle? = null
}

class MainActivity : ComponentActivity() {

    private val vault get() = HubApplication.instance.accountVault
    private val networkRecoveryTick = MutableStateFlow(0)
    private val openHubSearchRequest = MutableStateFlow(false)

    private var hasPausedOnce = false
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    // LRU map of live per-(site, account) ViewModelStoreOwners (capped to protect RAM)
    private val sessionSlots = LinkedHashMap<String, SessionSlot>(8, 0.75f, true)
    private val pendingDeepLinks = mutableMapOf<String, HubDeepLink>()
    private val deepLinkTick = MutableStateFlow(0)

    private fun sessionKey(siteId: String, accountId: String): String = "$siteId::$accountId"

    private fun getOrCreateSlot(siteId: String, accountId: String): SessionSlot {
        val k = sessionKey(siteId, accountId)
        val existing = sessionSlots[k]
        if (existing != null) return existing
        val created = SessionSlot(k, siteId, accountId)
        sessionSlots[k] = created
        if (sessionSlots.size > MAX_LIVE_SESSIONS) {
            val activeKey = sessionKey(
                vault.getActiveSiteId(SiteRegistry.defaultSite.siteId),
                vault.getActiveAccount(vault.getActiveSiteId(SiteRegistry.defaultSite.siteId)).accountId
            )
            val eldestKey = sessionSlots.keys.firstOrNull { it != activeKey }
            if (eldestKey != null) {
                val evicted = sessionSlots.remove(eldestKey)
                evicted?.viewModelStore?.clear()
            }
        }
        return created
    }

    private fun disposeAccountSlot(siteId: String, accountId: String) {
        val k = sessionKey(siteId, accountId)
        pendingDeepLinks.remove(k)
        val removed = sessionSlots.remove(k)
        removed?.viewModelStore?.clear()
    }

    private fun performSwitch(targetSiteId: String, targetAccountId: String, deepLink: HubDeepLink? = null) {
        val currentSiteId = vault.getActiveSiteId(SiteRegistry.defaultSite.siteId)
        val currentSite = SiteRegistry.findById(currentSiteId) ?: SiteRegistry.defaultSite
        val currentAccount = vault.getActiveAccount(currentSite.siteId)

        val targetSite = SiteRegistry.findById(targetSiteId) ?: SiteRegistry.defaultSite
        val targetAccount = vault.getAccount(targetSite.siteId, targetAccountId)
            ?: vault.getActiveAccount(targetSite.siteId)

        val isChangingSession = currentSite.siteId != targetSite.siteId ||
            currentAccount.accountId != targetAccount.accountId

        if (isChangingSession) {
            // Preserve outgoing scene & immediately close outgoing TCP/TLS sockets for anti-correlation
            currentSite.onAccountSwitchingAway(currentAccount.accountId)
            vault.setActiveSite(targetSite.siteId)
            val activated = vault.setActiveAccount(targetSite.siteId, targetAccount.accountId)
            targetSite.activateAccount(activated)
        }

        if (deepLink != null) {
            pendingDeepLinks[sessionKey(targetSite.siteId, targetAccount.accountId)] = deepLink
            deepLinkTick.value += 1
        }
    }

    private fun handleShortcutIntent(intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            HubShortcuts.ACTION_OPEN_SITE -> {
                val siteId = intent.getStringExtra(HubShortcuts.EXTRA_SITE_ID)
                val targetSite = SiteRegistry.findById(siteId) ?: return
                val activeAcc = vault.getActiveAccount(targetSite.siteId)
                openHubSearchRequest.value = false
                performSwitch(targetSite.siteId, activeAcc.accountId)
            }

            HubShortcuts.ACTION_OPEN_HUB_SEARCH -> {
                openHubSearchRequest.value = true
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleShortcutIntent(intent)
        enableEdgeToEdge()
        requestHighestRefreshRate()
        registerNetworkRecovery()

        setContent {
            val vaultState by vault.state.collectAsState()
            val recoveryTick by networkRecoveryTick.collectAsState()
            val dlTick by deepLinkTick.collectAsState()
            val hubSearchRequested by openHubSearchRequest.collectAsState()

            val activeSiteId = vaultState.activeSiteId
                .takeIf { SiteRegistry.findById(it) != null }
                ?: SiteRegistry.defaultSite.siteId
            val activeSite = SiteRegistry.findById(activeSiteId) ?: SiteRegistry.defaultSite
            val siteAccounts = vaultState.accountsBySite[activeSite.siteId].orEmpty()
                .ifEmpty { vault.getAccounts(activeSite.siteId) }
            val activeAccountId = vaultState.activeAccountBySite[activeSite.siteId]
                ?.takeIf { id -> siteAccounts.any { it.accountId == id } }
                ?: siteAccounts.first().accountId
            val activeAccount = siteAccounts.first { it.accountId == activeAccountId }

            // Ensure active container is synchronized before composition
            LaunchedEffect(activeSite.siteId, activeAccount.accountId) {
                activeSite.activateAccount(activeAccount)
            }

            val dark = activeSite.isActiveThemeDark(activeAccount.accountId)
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

            val saveableStateHolder = rememberSaveableStateHolder()
            var showSwitcherSheet by remember { mutableStateOf(false) }
            var showHubSearch by remember { mutableStateOf(false) }

            LaunchedEffect(hubSearchRequested) {
                if (hubSearchRequested) {
                    showHubSearch = true
                    openHubSearchRequest.value = false
                }
            }

            val currentSessionKey = sessionKey(activeSite.siteId, activeAccount.accountId)
            val currentSlot = remember(currentSessionKey) {
                getOrCreateSlot(activeSite.siteId, activeAccount.accountId)
            }
            val pendingDeepLink = remember(currentSessionKey, dlTick) {
                pendingDeepLinks[currentSessionKey]
            }

            Box(modifier = Modifier.fillMaxSize()) {
                key(currentSessionKey) {
                    CompositionLocalProvider(LocalViewModelStoreOwner provides currentSlot) {
                        saveableStateHolder.SaveableStateProvider(currentSessionKey) {
                            activeSite.SiteRootContent(
                                account = activeAccount,
                                networkRecoveryTick = recoveryTick,
                                pendingDeepLink = pendingDeepLink,
                                onDeepLinkConsumed = {
                                    pendingDeepLinks.remove(currentSessionKey)
                                    deepLinkTick.value += 1
                                },
                                savedNavState = currentSlot.savedNavState,
                                onSaveNavState = { bundle ->
                                    currentSlot.savedNavState = bundle
                                },
                                onOpenSiteSwitcher = { showSwitcherSheet = true },
                                onOpenAccountManager = { showSwitcherSheet = true },
                                onOpenHubSearch = { showHubSearch = true }
                            )
                        }
                    }
                }

                if (showHubSearch) {
                    HubOverlayTheme(darkTheme = dark, accentArgb = activeSite.accentColorArgb) {
                        HubSearchScreen(
                            onClose = { showHubSearch = false },
                            onOpenResult = { siteId, accountId, deepLink ->
                                showHubSearch = false
                                performSwitch(siteId, accountId, deepLink)
                            },
                            onJumpToSite = { siteId ->
                                showHubSearch = false
                                val accId = vault.getActiveAccount(siteId).accountId
                                performSwitch(siteId, accId)
                            }
                        )
                    }
                }

                if (showSwitcherSheet) {
                    HubOverlayTheme(darkTheme = dark, accentArgb = activeSite.accentColorArgb) {
                        SiteAccountSwitcherSheet(
                            vault = vault,
                            activeSiteId = activeSite.siteId,
                            activeAccountId = activeAccount.accountId,
                            onDismiss = { showSwitcherSheet = false },
                            onSwitchTarget = { targetSiteId, targetAccId ->
                                performSwitch(targetSiteId, targetAccId)
                            },
                            onOpenAccountSignIn = { targetSiteId, targetAccId ->
                                performSwitch(targetSiteId, targetAccId, HubDeepLink.OpenSignIn)
                            },
                            onDeleteAccount = { site, account ->
                                handleDeleteAccount(site, account, saveableStateHolder)
                            },
                            onOpenHubSearch = {
                                showHubSearch = true
                            }
                        )
                    }
                }
            }
        }
    }

    private fun handleDeleteAccount(
        site: SiteModule,
        account: AccountIdentity,
        saveableStateHolder: androidx.compose.runtime.saveable.SaveableStateHolder
    ) {
        val domainUrls = site.domainUrlsFor(account.accountId)
        val nextActive = vault.deleteAccount(
            siteId = site.siteId,
            accountId = account.accountId,
            prefBaseNames = site.prefBaseNames,
            snapshotBaseFileNames = site.snapshotBaseFileNames,
            domainUrls = domainUrls
        ) ?: return
        disposeAccountSlot(site.siteId, account.accountId)
        saveableStateHolder.removeState(sessionKey(site.siteId, account.accountId))
        site.onAccountDeleted(account.accountId)
        site.activateAccount(nextActive)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    override fun onPause() {
        super.onPause()
        hasPausedOnce = true
        SiteRegistry.modules.forEach { it.flushAllInitializedSnapshots(blocking = false) }
    }

    override fun onStop() {
        super.onStop()
        SiteRegistry.modules.forEach { it.flushAllInitializedSnapshots(blocking = true) }
    }

    override fun onResume() {
        super.onResume()
        requestHighestRefreshRate()
        if (hasPausedOnce) {
            val activeSiteId = vault.getActiveSiteId(SiteRegistry.defaultSite.siteId)
            SiteRegistry.findById(activeSiteId)?.evictActiveConnections()
            networkRecoveryTick.value += 1
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        networkCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        if (isFinishing) {
            sessionSlots.values.forEach { it.viewModelStore.clear() }
            sessionSlots.clear()
        }
    }

    private fun registerNetworkRecovery() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        connectivityManager = cm
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val activeSiteId = vault.getActiveSiteId(SiteRegistry.defaultSite.siteId)
                SiteRegistry.findById(activeSiteId)?.evictActiveConnections()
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
        if (changed) window.attributes = lp
    }

    companion object {
        private const val MAX_LIVE_SESSIONS = 8
    }
}

@Composable
private fun HubOverlayTheme(
    darkTheme: Boolean,
    accentArgb: Long,
    content: @Composable () -> Unit
) {
    val accent = androidx.compose.ui.graphics.Color(accentArgb)
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = accent.copy(alpha = 0.95f),
            primaryContainer = accent.copy(alpha = 0.25f),
            background = androidx.compose.ui.graphics.Color(0xFF0E1117),
            surface = androidx.compose.ui.graphics.Color(0xFF161B24),
            surfaceContainerLow = androidx.compose.ui.graphics.Color(0xFF1B212D),
            surfaceContainerHigh = androidx.compose.ui.graphics.Color(0xFF232B3A)
        )
    } else {
        lightColorScheme(
            primary = accent,
            primaryContainer = accent.copy(alpha = 0.14f),
            background = androidx.compose.ui.graphics.Color(0xFFF5F6F8),
            surface = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
            surfaceContainerLow = androidx.compose.ui.graphics.Color(0xFFF8F9FB),
            surfaceContainerHigh = androidx.compose.ui.graphics.Color(0xFFEEF1F6)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
