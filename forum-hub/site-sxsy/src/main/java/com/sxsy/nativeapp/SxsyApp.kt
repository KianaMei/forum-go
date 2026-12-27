package com.sxsy.nativeapp

import android.content.Context
import com.forumhub.core.AccountIdentity
import com.forumhub.core.AccountVault
import com.sxsy.nativeapp.core.AppConfig
import com.sxsy.nativeapp.core.CookieStore
import com.sxsy.nativeapp.core.HistoryStore
import com.sxsy.nativeapp.core.SettingsStore
import com.sxsy.nativeapp.core.ShieldChallengeCoordinator
import com.sxsy.nativeapp.core.SxsyHttpClient
import com.sxsy.nativeapp.core.TabStateSnapshotStore
import com.sxsy.nativeapp.data.SxsyRepository
import java.util.concurrent.ConcurrentHashMap

/**
 * Fully isolated per-account runtime container for 尚香书苑:
 * dedicated SharedPreferences, snapshot JSON, CookieStore, Chromium WebView Profile,
 * TLS SSLContext, OkHttp ConnectionPool, User-Agent, and ShieldCoordinator.
 */
class SxsyContainer(
    appContext: Context,
    private val vault: AccountVault,
    val accountId: String
) {
    private val initialIdentity: AccountIdentity =
        vault.getAccount(SxsySiteModule.SITE_ID, accountId) ?: vault.getActiveAccount(SxsySiteModule.SITE_ID)

    val webViewProfileName: String = initialIdentity.webViewProfileName

    fun identity(): AccountIdentity {
        return vault.getAccount(SxsySiteModule.SITE_ID, accountId) ?: initialIdentity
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
            vault.clearAccountProfileMeta(SxsySiteModule.SITE_ID, accountId)
        }
    )

    val historyStore: HistoryStore = HistoryStore(
        context = appContext,
        prefsName = initialIdentity.prefsName(PREFS_HISTORY_BASE)
    )

    val tabSnapshotStore: TabStateSnapshotStore = TabStateSnapshotStore(
        context = appContext,
        fileName = initialIdentity.snapshotFileName(TabStateSnapshotStore.FILE_NAME)
    )

    val shieldCoordinator: ShieldChallengeCoordinator = ShieldChallengeCoordinator()

    val httpClient: SxsyHttpClient = SxsyHttpClient(
        settingsStore = settingsStore,
        cookieStore = cookieStore,
        shieldCoordinator = shieldCoordinator,
        userAgentProvider = { identity().userAgent },
        acceptLanguageProvider = { identity().acceptLanguage }
    )

    val repository: SxsyRepository = SxsyRepository(
        http = httpClient,
        settingsStore = settingsStore,
        cookieStore = cookieStore,
        shieldCoordinator = shieldCoordinator
    )

    fun syncProfileMeta(username: String, uid: String, avatarUrl: String) {
        vault.syncAccountProfileMeta(SxsySiteModule.SITE_ID, accountId, username, uid, avatarUrl)
    }

    fun syncSignInStatus(isSigned: Boolean, hint: String = "") {
        vault.syncAccountSignInStatus(SxsySiteModule.SITE_ID, accountId, isSigned, hint)
    }

    fun evictConnections() {
        httpClient.evictStaleConnections()
    }

    companion object {
        const val PREFS_SETTINGS_BASE = "sxsy_settings"
        const val PREFS_COOKIES_BASE = "sxsy_cookies"
        const val PREFS_HISTORY_BASE = "sxsy_history"
    }
}

/**
 * Compatibility & multi-account container host for :site-sxsy.
 * Existing UI call sites referencing SxsyApp.instance automatically resolve to the active account's
 * isolated SxsyContainer, while long-lived ViewModels capture their own container at init time.
 */
object SxsyApp {
    private lateinit var appContext: Context
    private lateinit var accountVault: AccountVault
    private val containers = ConcurrentHashMap<String, SxsyContainer>()

    @Volatile
    private var activeContainerRef: SxsyContainer? = null

    val instance: SxsyContainer
        get() = activeContainerRef ?: synchronized(this) {
            activeContainerRef ?: run {
                val active = accountVault.getActiveAccount(SxsySiteModule.SITE_ID)
                getOrCreateContainer(active.accountId).also { activeContainerRef = it }
            }
        }

    fun initialize(context: Context, vault: AccountVault) {
        appContext = context.applicationContext
        accountVault = vault
        AppConfig.initRuntimeUserAgent(appContext)
        val active = vault.ensureSiteInitialized(SxsySiteModule.SITE_ID, defaultSiteIdFallback = true)
        activeContainerRef = getOrCreateContainer(active.accountId)
    }

    fun getOrCreateContainer(accountId: String): SxsyContainer {
        return containers.computeIfAbsent(accountId) { id ->
            SxsyContainer(appContext, accountVault, id)
        }
    }

    fun switchActiveAccount(accountId: String): SxsyContainer {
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
            val active = accountVault.getActiveAccount(SxsySiteModule.SITE_ID)
            activeContainerRef = getOrCreateContainer(active.accountId)
        }
    }

    fun initializedContainers(): Collection<SxsyContainer> = containers.values

    fun isInitialized(): Boolean = ::appContext.isInitialized
}
