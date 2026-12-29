package com.forumhub.core

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class DailySignInState {
    SIGNED_TODAY,
    NOT_SIGNED_TODAY,
    UNKNOWN
}

data class AccountIdentity(
    val accountId: String,
    val siteId: String,
    val label: String,
    val username: String = "",
    val uid: String = "",
    val avatarUrl: String = "",
    val userAgent: String,
    val uaPresetName: String = "",
    val acceptLanguage: String = "zh-CN,zh;q=0.9",
    val webViewProfileName: String = WebViewProfileBridge.profileNameFor(siteId, accountId),
    val lastSignedDate: String = "",
    val signInCheckedDate: String = "",
    val signInHint: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val lastActiveAtMs: Long = System.currentTimeMillis()
) {
    val isDefaultAccount: Boolean get() = accountId == AccountVault.DEFAULT_ACCOUNT_ID

    fun dailySignInState(today: String = AccountVault.todayDateString()): DailySignInState {
        return when {
            lastSignedDate == today -> DailySignInState.SIGNED_TODAY
            signInCheckedDate == today -> DailySignInState.NOT_SIGNED_TODAY
            else -> DailySignInState.UNKNOWN
        }
    }

    fun signInShortLabel(isLoggedIn: Boolean, today: String = AccountVault.todayDateString()): String {
        if (!isLoggedIn) return "未登录"
        return when (dailySignInState(today)) {
            DailySignInState.SIGNED_TODAY -> "已签"
            DailySignInState.NOT_SIGNED_TODAY -> "未签"
            DailySignInState.UNKNOWN -> "待查"
        }
    }

    fun displayTitle(): String {
        val nick = username.trim()
        val alias = label.trim()
        return when {
            nick.isNotBlank() && alias.isNotBlank() && nick != alias && alias != "主账号" -> "$alias ($nick)"
            nick.isNotBlank() -> nick
            alias.isNotBlank() -> alias
            else -> "账号 $accountId"
        }
    }

    fun shortUaTag(): String = UserAgentPresets.shortLabelFor(userAgent, uaPresetName)

    /**
     * Returns isolated SharedPreferences file name.
     * Primary/default account keeps legacy file names for zero-friction data migration.
     */
    fun prefsName(baseName: String): String {
        return if (isDefaultAccount) baseName else "${baseName}__${accountId}"
    }

    /**
     * Returns isolated snapshot JSON file name.
     * Primary/default account keeps legacy file names for zero-friction data migration.
     */
    fun snapshotFileName(baseFileName: String): String {
        if (isDefaultAccount) return baseFileName
        val stem = baseFileName.removeSuffix(".json")
        return "${stem}__${accountId}.json"
    }
}

data class HubVaultState(
    val activeSiteId: String = "",
    val accountsBySite: Map<String, List<AccountIdentity>> = emptyMap(),
    val activeAccountBySite: Map<String, String> = emptyMap()
)

/**
 * Central multi-site, multi-account identity registry & storage isolator.
 */
class AccountVault(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val lock = Any()

    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<HubVaultState> = _state.asStateFlow()

    private fun loadState(): HubVaultState {
        val raw = prefs.getString(KEY_VAULT_JSON, null) ?: return HubVaultState()
        val parsed = runCatching { gson.fromJson(raw, HubVaultState::class.java) }.getOrNull()
            ?: return HubVaultState()
        val fixedAccounts = parsed.accountsBySite.mapValues { (siteId, list) ->
            list.map { acc ->
                acc.copy(
                    webViewProfileName = acc.webViewProfileName.orEmpty().ifBlank {
                        WebViewProfileBridge.profileNameFor(siteId, acc.accountId)
                    },
                    lastSignedDate = acc.lastSignedDate.orEmpty(),
                    signInCheckedDate = acc.signInCheckedDate.orEmpty(),
                    signInHint = acc.signInHint.orEmpty()
                )
            }
        }
        return parsed.copy(accountsBySite = fixedAccounts)
    }

    private fun saveStateLocked(newState: HubVaultState) {
        _state.value = newState
        prefs.edit().putString(KEY_VAULT_JSON, gson.toJson(newState)).apply()
    }

    fun ensureSiteInitialized(siteId: String, defaultSiteIdFallback: Boolean = false): AccountIdentity =
        synchronized(lock) {
            val current = _state.value
            val existingList = current.accountsBySite[siteId].orEmpty()
            val updatedAccounts = if (existingList.isEmpty()) {
                val defaultAcc = AccountIdentity(
                    accountId = DEFAULT_ACCOUNT_ID,
                    siteId = siteId,
                    label = "主账号",
                    userAgent = UserAgentPresets.systemWebViewUserAgent(appContext),
                    uaPresetName = UserAgentPresets.PRESET_SYSTEM_DEFAULT,
                    webViewProfileName = WebViewProfileBridge.profileNameFor(siteId, DEFAULT_ACCOUNT_ID)
                )
                current.accountsBySite + (siteId to listOf(defaultAcc))
            } else {
                current.accountsBySite
            }
            val siteAccounts = updatedAccounts[siteId].orEmpty()
            val currentActiveId = current.activeAccountBySite[siteId]
            val resolvedActiveId = if (siteAccounts.any { it.accountId == currentActiveId }) {
                currentActiveId!!
            } else {
                siteAccounts.first().accountId
            }
            val updatedActiveAccounts = current.activeAccountBySite + (siteId to resolvedActiveId)
            val resolvedActiveSite = when {
                current.activeSiteId.isNotBlank() -> current.activeSiteId
                defaultSiteIdFallback -> siteId
                else -> current.activeSiteId
            }
            val next = current.copy(
                activeSiteId = resolvedActiveSite,
                accountsBySite = updatedAccounts,
                activeAccountBySite = updatedActiveAccounts
            )
            if (next != current) {
                saveStateLocked(next)
            }
            siteAccounts.first { it.accountId == resolvedActiveId }
        }

    fun getAccounts(siteId: String): List<AccountIdentity> {
        val existing = _state.value.accountsBySite[siteId]
        if (!existing.isNullOrEmpty()) return existing
        ensureSiteInitialized(siteId)
        return _state.value.accountsBySite[siteId].orEmpty()
    }

    fun getAccount(siteId: String, accountId: String): AccountIdentity? {
        return getAccounts(siteId).firstOrNull { it.accountId == accountId }
    }

    fun getActiveAccount(siteId: String): AccountIdentity {
        val list = getAccounts(siteId)
        val activeId = _state.value.activeAccountBySite[siteId]
        return list.firstOrNull { it.accountId == activeId } ?: list.first()
    }

    fun getActiveSiteId(defaultSiteId: String): String {
        val stored = _state.value.activeSiteId
        return stored.ifBlank {
            setActiveSite(defaultSiteId)
            defaultSiteId
        }
    }

    fun setActiveSite(siteId: String) = synchronized(lock) {
        val current = _state.value
        if (current.activeSiteId == siteId) return
        saveStateLocked(current.copy(activeSiteId = siteId))
    }

    fun setActiveAccount(siteId: String, accountId: String): AccountIdentity = synchronized(lock) {
        ensureSiteInitialized(siteId)
        val current = _state.value
        val list = current.accountsBySite[siteId].orEmpty()
        val target = list.firstOrNull { it.accountId == accountId } ?: list.first()
        val now = System.currentTimeMillis()
        val updatedList = list.map { acc ->
            if (acc.accountId == target.accountId) acc.copy(lastActiveAtMs = now) else acc
        }
        val next = current.copy(
            accountsBySite = current.accountsBySite + (siteId to updatedList),
            activeAccountBySite = current.activeAccountBySite + (siteId to target.accountId)
        )
        saveStateLocked(next)
        updatedList.first { it.accountId == target.accountId }
    }

    fun createAccount(
        siteId: String,
        label: String,
        customUserAgent: String? = null,
        presetName: String? = null,
        acceptLanguage: String = "zh-CN,zh;q=0.9"
    ): AccountIdentity = synchronized(lock) {
        ensureSiteInitialized(siteId)
        val current = _state.value
        val existing = current.accountsBySite[siteId].orEmpty()
        val newId = "acc_" + UUID.randomUUID().toString().replace("-", "").take(8)
        val cleanedLabel = label.trim().ifBlank { "账号 ${existing.size + 1}" }
        val (resolvedUa, resolvedPreset) = if (!customUserAgent.isNullOrBlank()) {
            customUserAgent.trim() to (presetName?.takeIf { it.isNotBlank() } ?: UserAgentPresets.PRESET_CUSTOM)
        } else {
            val distinct = UserAgentPresets.pickDistinctPreset(existing.map { it.userAgent })
            distinct.userAgent to distinct.label
        }
        val identity = AccountIdentity(
            accountId = newId,
            siteId = siteId,
            label = cleanedLabel,
            userAgent = resolvedUa,
            uaPresetName = resolvedPreset,
            acceptLanguage = acceptLanguage.trim().ifBlank { "zh-CN,zh;q=0.9" },
            webViewProfileName = WebViewProfileBridge.profileNameFor(siteId, newId),
            createdAtMs = System.currentTimeMillis(),
            lastActiveAtMs = System.currentTimeMillis()
        )
        val next = current.copy(
            accountsBySite = current.accountsBySite + (siteId to (existing + identity))
        )
        saveStateLocked(next)
        identity
    }

    fun updateAccountIdentity(
        siteId: String,
        accountId: String,
        label: String? = null,
        userAgent: String? = null,
        uaPresetName: String? = null,
        acceptLanguage: String? = null
    ): AccountIdentity? = synchronized(lock) {
        val current = _state.value
        val list = current.accountsBySite[siteId].orEmpty()
        var updated: AccountIdentity? = null
        val newList = list.map { acc ->
            if (acc.accountId == accountId) {
                val nextAcc = acc.copy(
                    label = label?.trim()?.takeIf { it.isNotBlank() } ?: acc.label,
                    userAgent = userAgent?.trim()?.takeIf { it.isNotBlank() } ?: acc.userAgent,
                    uaPresetName = uaPresetName ?: acc.uaPresetName,
                    acceptLanguage = acceptLanguage?.trim()?.takeIf { it.isNotBlank() } ?: acc.acceptLanguage
                )
                updated = nextAcc
                nextAcc
            } else acc
        }
        if (updated != null) {
            saveStateLocked(current.copy(accountsBySite = current.accountsBySite + (siteId to newList)))
        }
        updated
    }

    /**
     * Updates auto-detected forum username/uid/avatar when a profile loads,
     * preserving the user's custom alias label and UA fingerprint.
     */
    fun syncAccountProfileMeta(
        siteId: String,
        accountId: String,
        username: String,
        uid: String,
        avatarUrl: String
    ) = synchronized(lock) {
        val current = _state.value
        val list = current.accountsBySite[siteId].orEmpty()
        var changed = false
        val newList = list.map { acc ->
            if (acc.accountId == accountId) {
                val cleanName = username.trim()
                val cleanUid = uid.trim()
                val cleanAvatar = avatarUrl.trim()
                val nextName = cleanName.ifBlank { acc.username }
                val nextUid = cleanUid.ifBlank { acc.uid }
                val nextAvatar = cleanAvatar.ifBlank { acc.avatarUrl }
                if (nextName != acc.username || nextUid != acc.uid || nextAvatar != acc.avatarUrl) {
                    changed = true
                    acc.copy(username = nextName, uid = nextUid, avatarUrl = nextAvatar)
                } else acc
            } else acc
        }
        if (changed) {
            saveStateLocked(current.copy(accountsBySite = current.accountsBySite + (siteId to newList)))
        }
    }

    fun syncAccountSignInStatus(
        siteId: String,
        accountId: String,
        isSigned: Boolean,
        hint: String = ""
    ) = synchronized(lock) {
        val current = _state.value
        val list = current.accountsBySite[siteId].orEmpty()
        val today = todayDateString()
        val cleanHint = hint.trim()
        var changed = false
        val newList = list.map { acc ->
            if (acc.accountId == accountId) {
                val nextSignedDate = if (isSigned) {
                    today
                } else if (acc.lastSignedDate == today) {
                    ""
                } else {
                    acc.lastSignedDate
                }
                val nextHint = cleanHint.ifBlank { if (isSigned) acc.signInHint else "" }
                if (nextSignedDate != acc.lastSignedDate ||
                    acc.signInCheckedDate != today ||
                    nextHint != acc.signInHint
                ) {
                    changed = true
                    acc.copy(
                        lastSignedDate = nextSignedDate,
                        signInCheckedDate = today,
                        signInHint = nextHint
                    )
                } else acc
            } else acc
        }
        if (changed) {
            saveStateLocked(current.copy(accountsBySite = current.accountsBySite + (siteId to newList)))
        }
    }

    fun clearAccountProfileMeta(siteId: String, accountId: String) = synchronized(lock) {
        val current = _state.value
        val list = current.accountsBySite[siteId].orEmpty()
        var changed = false
        val newList = list.map { acc ->
            if (acc.accountId == accountId && (
                    acc.username.isNotBlank() ||
                        acc.uid.isNotBlank() ||
                        acc.avatarUrl.isNotBlank() ||
                        acc.lastSignedDate.isNotBlank() ||
                        acc.signInCheckedDate.isNotBlank() ||
                        acc.signInHint.isNotBlank()
                    )
            ) {
                changed = true
                acc.copy(
                    username = "",
                    uid = "",
                    avatarUrl = "",
                    lastSignedDate = "",
                    signInCheckedDate = "",
                    signInHint = ""
                )
            } else acc
        }
        if (changed) {
            saveStateLocked(current.copy(accountsBySite = current.accountsBySite + (siteId to newList)))
        }
    }

    /**
     * Deletes an isolated account and purges its SharedPreferences, tab snapshots, and WebView profile.
     * Refuses to delete if it is the sole remaining account on that site.
     */
    fun deleteAccount(
        siteId: String,
        accountId: String,
        prefBaseNames: List<String>,
        snapshotBaseFileNames: List<String>,
        domainUrls: Collection<String>
    ): AccountIdentity? = synchronized(lock) {
        val current = _state.value
        val list = current.accountsBySite[siteId].orEmpty()
        if (list.size <= 1) return null
        val target = list.firstOrNull { it.accountId == accountId } ?: return null
        val remaining = list.filterNot { it.accountId == accountId }
        val nextActive = if (current.activeAccountBySite[siteId] == accountId) {
            remaining.first()
        } else {
            remaining.firstOrNull { it.accountId == current.activeAccountBySite[siteId] } ?: remaining.first()
        }

        // Purge isolated local storage files
        for (base in prefBaseNames) {
            runCatching { appContext.deleteSharedPreferences(target.prefsName(base)) }
        }
        for (snap in snapshotBaseFileNames) {
            val fileName = target.snapshotFileName(snap)
            runCatching { File(appContext.filesDir, fileName).delete() }
            runCatching { File(appContext.filesDir, "$fileName.tmp").delete() }
        }
        WebViewProfileBridge.deleteAccountProfile(target.webViewProfileName, domainUrls)

        saveStateLocked(
            current.copy(
                accountsBySite = current.accountsBySite + (siteId to remaining),
                activeAccountBySite = current.activeAccountBySite + (siteId to nextActive.accountId)
            )
        )
        nextActive
    }

    companion object {
        const val DEFAULT_ACCOUNT_ID = "default"
        private const val PREFS_NAME = "hub_accounts_vault_v1"
        private const val KEY_VAULT_JSON = "vault_state_json"

        fun todayDateString(): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }
    }
}
