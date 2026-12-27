package com.forumhub.core

import android.content.Context
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.CopyOnWriteArrayList

object HubAppInfo {
    @Volatile
    var versionName: String = "2.0.0"

    @Volatile
    var versionCode: Int = 1

    @Volatile
    var applicationId: String = "com.forumhub.nativeapp"

    @Volatile
    var buildType: String = "release"
}

sealed interface HubDeepLink {
    data class OpenThread(val tid: String, val pid: String = "") : HubDeepLink
    data class OpenCollection(val ctid: String, val name: String = "") : HubDeepLink
    data class OpenBoard(val fid: String, val name: String = "") : HubDeepLink
    data object OpenSignIn : HubDeepLink
}

@Immutable
data class HubSearchItem(
    val siteId: String,
    val siteName: String,
    val siteAccentArgb: Long,
    val accountId: String,
    val accountLabel: String,
    val tid: String = "",
    val ctid: String = "",
    val title: String,
    val authorName: String = "",
    val boardName: String = "",
    val excerpt: String = "",
    val coverImage: String = "",
    val repliesText: String = "",
    val viewsText: String = "",
    val timeText: String = "",
    val sourceTag: String = "",
    val isLocal: Boolean = false,
    val timestampMs: Long = 0L
) {
    val stableKey: String
        get() = "$siteId:$accountId:${if (ctid.isNotBlank()) "c_$ctid" else "t_$tid"}:$sourceTag"
}

data class HubOnlineSearchSiteOutcome(
    val siteId: String,
    val siteName: String,
    val siteAccentArgb: Long,
    val accountId: String,
    val accountLabel: String,
    val items: List<HubSearchItem> = emptyList(),
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val noticeMessage: String? = null,
    val errorMessage: String? = null,
    val requiresLogin: Boolean = false,
    val requiresShield: Boolean = false
)

data class SiteAccountSummary(
    val account: AccountIdentity,
    val isLoggedIn: Boolean,
    val cookieCount: Int,
    val activeBaseUrl: String
)

/**
 * Plugin contract implemented by every site module (:site-sxsy, :site-chunman, future :site-xxx).
 */
interface SiteModule {
    val siteId: String
    val displayName: String
    val shortName: String
    val subtitle: String
    val accentColorArgb: Long
    val logoResId: Int
    val prefBaseNames: List<String>
    val snapshotBaseFileNames: List<String>

    fun initSite(appContext: Context, vault: AccountVault)
    fun ownsHost(host: String?): Boolean
    fun domainUrlsFor(accountId: String): List<String>
    fun activeAccountId(): String
    fun activeMediaClient(): OkHttpClient
    fun accountSummary(account: AccountIdentity): SiteAccountSummary
    fun activateAccount(account: AccountIdentity)
    fun onAccountSwitchingAway(accountId: String)
    fun onAccountDeleted(accountId: String)
    fun evictActiveConnections()
    fun flushAllInitializedSnapshots(blocking: Boolean)

    suspend fun searchOnline(query: String, page: Int): HubOnlineSearchSiteOutcome
    fun searchLocal(query: String, includeAllAccounts: Boolean): List<HubSearchItem>
    suspend fun refreshSignInStatus(accountId: String): Boolean?

    @Composable
    fun isActiveThemeDark(accountId: String): Boolean

    @Composable
    fun SiteRootContent(
        account: AccountIdentity,
        networkRecoveryTick: Int,
        pendingDeepLink: HubDeepLink?,
        onDeepLinkConsumed: () -> Unit,
        savedNavState: Bundle?,
        onSaveNavState: (Bundle) -> Unit,
        onOpenSiteSwitcher: () -> Unit,
        onOpenAccountManager: () -> Unit,
        onOpenHubSearch: () -> Unit
    )
}

/**
 * Routes Coil image fetches & cache keys strictly to the owning site's active isolated account client.
 * Prevents cross-site and cross-account Cookie / UA / TLS / image-cache bleed.
 */
object HubMediaRouter {
    private val modules = CopyOnWriteArrayList<SiteModule>()

    @Volatile
    private var activeSiteIdProvider: () -> String = { "" }

    private val fallbackClient: OkHttpClient by lazy {
        IsolatedNetworkFactory.applyIsolatedTls(OkHttpClient.Builder()).build()
    }

    fun registerModules(siteModules: List<SiteModule>, activeSiteProvider: () -> String) {
        modules.clear()
        modules.addAll(siteModules)
        activeSiteIdProvider = activeSiteProvider
    }

    private fun resolveModuleForHost(host: String?): SiteModule? {
        if (!host.isNullOrBlank()) {
            val matched = modules.firstOrNull { it.ownsHost(host) }
            if (matched != null) return matched
        }
        val activeId = activeSiteIdProvider()
        return modules.firstOrNull { it.siteId == activeId } ?: modules.firstOrNull()
    }

    fun callFactory(): Call.Factory = Call.Factory { request: Request ->
        val module = resolveModuleForHost(request.url.host)
        val client = module?.activeMediaClient() ?: fallbackClient
        client.newCall(request)
    }

    fun cacheScopeForUrl(url: String): String {
        val host = runCatching { android.net.Uri.parse(url).host }.getOrNull()
        val module = resolveModuleForHost(host) ?: return "hub:default"
        return "${module.siteId}:${module.activeAccountId()}"
    }
}
