package com.chunman.nativeapp

import android.content.Context
import com.chunman.nativeapp.core.AppConfig
import com.chunman.nativeapp.core.CookieStore
import com.chunman.nativeapp.core.ForumHttpClient
import com.chunman.nativeapp.core.HistoryStore
import com.chunman.nativeapp.core.SettingsStore
import com.chunman.nativeapp.core.ShieldChallengeCoordinator
import com.chunman.nativeapp.core.TabStateSnapshotStore
import com.chunman.nativeapp.data.ForumRepository
import com.forumhub.core.AccountIdentity
import com.forumhub.core.AccountVault
import java.util.concurrent.ConcurrentHashMap

/**
 * Fully isolated per-account runtime container for 春满四合院.
 */
class ChunmanContainer(
    appContext: Context,
    private val vault: AccountVault,
    val accountId: String
) {
    private val initialIdentity: AccountIdentity =
        vault.getAccount(ChunmanSiteModule.SITE_ID, accountId)
            ?: vault.getActiveAccount(ChunmanSiteModule.SITE_ID)

    val webViewProfileName: String = initialIdentity.webViewProfileName

    fun identity(): AccountIdentity {
        return vault.getAccount(ChunmanSiteModule.SITE_ID, accountId) ?: initialIdentity
    }

    val settingsStore: SettingsStore = SettingsStore(
        context = appContext,
        prefsName = initialIdentity.prefsName(PREFS_SETTINGS_BASE)
    )

    val cookieStore: CookieStore = CookieStore(
        context = appContext,
        settingsStore = settingsStore,
        prefsName = initialIdentity.prefsName(PREFS_COOKIES_BASE),
        webViewProfileName = webViewProfileName,
        onSessionCleared = {
            vault.clearAccountProfileMeta(ChunmanSiteModule.SITE_ID, accountId)
        }
    )

    val historyStore: HistoryStore = HistoryStore(
        context = appContext,
        prefsName = initialIdentity.prefsName(PREFS_HISTORY_BASE)
    )

    val tabSnapshotStore: TabStateSnapshotStore = TabStateSnapshotStore(
        context = appContext,
        fileName = initialIdentity.snapshotFileName(TabStateSnapshotStore.FILE_NAME)
    ).also { store ->
        if (cookieStore.purgedPoisonedTemplateCookieOnStart) {
            store.clearSnapshot()
        }
    }

    val shieldCoordinator: ShieldChallengeCoordinator = ShieldChallengeCoordinator()

    val httpClient: ForumHttpClient = ForumHttpClient(
        settingsStore = settingsStore,
        cookieStore = cookieStore,
        shieldCoordinator = shieldCoordinator,
        userAgentProvider = { identity().userAgent },
        acceptLanguageProvider = { identity().acceptLanguage }
    )

    val repository: ForumRepository = ForumRepository(
        http = httpClient,
        settingsStore = settingsStore
    )

    fun syncProfileMeta(username: String, uid: String, avatarUrl: String) {
        vault.syncAccountProfileMeta(ChunmanSiteModule.SITE_ID, accountId, username, uid, avatarUrl)
    }

    fun syncSignInStatus(isSigned: Boolean, hint: String = "") {
        vault.syncAccountSignInStatus(ChunmanSiteModule.SITE_ID, accountId, isSigned, hint)
    }

    fun evictConnections() {
        httpClient.evictStaleConnections()
    }

    companion object {
        const val PREFS_SETTINGS_BASE = "chunman_settings"
        const val PREFS_COOKIES_BASE = "chunman_cookies"
        const val PREFS_HISTORY_BASE = "chunman_history"
    }
}

object ChunmanApp {
    private lateinit var appContext: Context
    private lateinit var accountVault: AccountVault
    private val containers = ConcurrentHashMap<String, ChunmanContainer>()

    @Volatile
    private var activeContainerRef: ChunmanContainer? = null

    val instance: ChunmanContainer
        get() = activeContainerRef ?: synchronized(this) {
            activeContainerRef ?: run {
                val active = accountVault.getActiveAccount(ChunmanSiteModule.SITE_ID)
                getOrCreateContainer(active.accountId).also { activeContainerRef = it }
            }
        }

    fun initialize(context: Context, vault: AccountVault) {
        appContext = context.applicationContext
        accountVault = vault
        AppConfig.initRuntimeUserAgent(appContext)
        val active = vault.ensureSiteInitialized(ChunmanSiteModule.SITE_ID, defaultSiteIdFallback = false)
        activeContainerRef = getOrCreateContainer(active.accountId)
    }

    fun getOrCreateContainer(accountId: String): ChunmanContainer {
        return containers.computeIfAbsent(accountId) { id ->
            ChunmanContainer(appContext, accountVault, id)
        }
    }

    fun switchActiveAccount(accountId: String): ChunmanContainer {
        val prev = activeContainerRef
        if (prev != null && prev.accountId != accountId) {
            prev.evictConnections()
        }
        val next = getOrCreateContainer(accountId)
        activeContainerRef = next
        return next
    }

    fun removeContainer(accountId: String) {
        val removed = containers.remove(accountId)
        removed?.evictConnections()
        if (activeContainerRef?.accountId == accountId) {
            val active = accountVault.getActiveAccount(ChunmanSiteModule.SITE_ID)
            activeContainerRef = getOrCreateContainer(active.accountId)
        }
    }

    fun initializedContainers(): Collection<ChunmanContainer> = containers.values

    fun isInitialized(): Boolean = ::appContext.isInitialized
}
