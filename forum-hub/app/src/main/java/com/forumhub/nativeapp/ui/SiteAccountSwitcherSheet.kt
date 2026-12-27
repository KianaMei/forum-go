package com.forumhub.nativeapp.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.forumhub.core.AccountIdentity
import com.forumhub.core.AccountVault
import com.forumhub.core.DailySignInState
import com.forumhub.core.SiteModule
import com.forumhub.core.UserAgentPresets
import com.forumhub.core.WebViewProfileBridge
import com.forumhub.nativeapp.HubShortcuts
import com.forumhub.nativeapp.SiteRegistry
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteAccountSwitcherSheet(
    vault: AccountVault,
    activeSiteId: String,
    activeAccountId: String,
    onDismiss: () -> Unit,
    onSwitchTarget: (siteId: String, accountId: String) -> Unit,
    onOpenAccountSignIn: (siteId: String, accountId: String) -> Unit,
    onDeleteAccount: (site: SiteModule, account: AccountIdentity) -> Unit,
    onOpenHubSearch: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val vaultState by vault.state.collectAsState()
    val scope = rememberCoroutineScope()

    var creatingForSite by remember { mutableStateOf<SiteModule?>(null) }
    var editingPair by remember { mutableStateOf<Pair<SiteModule, AccountIdentity>?>(null) }
    var deletingPair by remember { mutableStateOf<Pair<SiteModule, AccountIdentity>?>(null) }
    var checkingKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var refreshingAllSignIn by remember { mutableStateOf(false) }

    fun checkSingleAccountSignIn(site: SiteModule, account: AccountIdentity) {
        val key = "${site.siteId}::${account.accountId}"
        if (key in checkingKeys) return
        scope.launch {
            checkingKeys = checkingKeys + key
            site.refreshSignInStatus(account.accountId)
            checkingKeys = checkingKeys - key
        }
    }

    fun refreshAllLoggedInSignIn() {
        if (refreshingAllSignIn) return
        scope.launch {
            refreshingAllSignIn = true
            try {
                // Probe strictly sequentially so sibling accounts on the same site never hold concurrent sockets
                for (site in SiteRegistry.modules) {
                    val accounts = vault.getAccounts(site.siteId)
                    for (acc in accounts) {
                        val summary = site.accountSummary(acc)
                        if (!summary.isLoggedIn) continue
                        val key = "${site.siteId}::${acc.accountId}"
                        checkingKeys = checkingKeys + key
                        site.refreshSignInStatus(acc.accountId)
                        checkingKeys = checkingKeys - key
                    }
                }
            } finally {
                refreshingAllSignIn = false
            }
        }
    }

    // Auto-check today's sign-in status once for each site's active logged-in account if not checked today
    LaunchedEffect(Unit) {
        val today = AccountVault.todayDateString()
        for (site in SiteRegistry.modules) {
            val activeAcc = vault.getActiveAccount(site.siteId)
            val summary = site.accountSummary(activeAcc)
            if (summary.isLoggedIn && activeAcc.dailySignInState(today) == DailySignInState.UNKNOWN) {
                val key = "${site.siteId}::${activeAcc.accountId}"
                checkingKeys = checkingKeys + key
                site.refreshSignInStatus(activeAcc.accountId)
                checkingKeys = checkingKeys - key
            }
        }
    }

    creatingForSite?.let { site ->
        val existingAccounts = vaultState.accountsBySite[site.siteId].orEmpty()
        CreateAccountDialog(
            site = site,
            existingAccounts = existingAccounts,
            onDismiss = { creatingForSite = null },
            onCreated = { label, ua, presetName, acceptLang, switchImmediately ->
                val created = vault.createAccount(
                    siteId = site.siteId,
                    label = label,
                    customUserAgent = ua,
                    presetName = presetName,
                    acceptLanguage = acceptLang
                )
                creatingForSite = null
                Toast.makeText(
                    context,
                    "已为「${site.displayName}」创建独立身份：${created.label}",
                    Toast.LENGTH_SHORT
                ).show()
                if (switchImmediately) {
                    onDismiss()
                    onSwitchTarget(site.siteId, created.accountId)
                }
            }
        )
    }

    editingPair?.let { (site, account) ->
        val totalAccounts = vaultState.accountsBySite[site.siteId].orEmpty().size
        EditAccountIdentityDialog(
            site = site,
            account = account,
            canDelete = totalAccounts > 1,
            onDismiss = { editingPair = null },
            onSave = { newLabel, newUa, newPreset, newLang ->
                vault.updateAccountIdentity(
                    siteId = site.siteId,
                    accountId = account.accountId,
                    label = newLabel,
                    userAgent = newUa,
                    uaPresetName = newPreset,
                    acceptLanguage = newLang
                )
                site.onAccountSwitchingAway(account.accountId)
                editingPair = null
                Toast.makeText(context, "账号身份与独立 UA 已更新", Toast.LENGTH_SHORT).show()
            },
            onRequestDelete = {
                editingPair = null
                deletingPair = site to account
            }
        )
    }

    deletingPair?.let { (site, account) ->
        AlertDialog(
            onDismissRequest = { deletingPair = null },
            title = { Text("彻底销毁隔离账号？") },
            text = {
                Text(
                    "将删除「${site.displayName} · ${account.displayTitle()}」的全部本地数据：\n" +
                        "1. Cookie 与登录凭证\n" +
                        "2. 独立 Chromium WebView Profile（LocalStorage / 缓存）\n" +
                        "3. 独立阅读设置、浏览历史与页面现场快照\n\n" +
                        "不会影响其他账号或站点。"
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        deletingPair = null
                        onDeleteAccount(site, account)
                        Toast.makeText(context, "已彻底清理该账号及本地痕迹", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("确认销毁")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPair = null }) {
                    Text("取消")
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "切换站点与账号",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = WebViewProfileBridge.isolationModeLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !refreshingAllSignIn) { refreshAllLoggedInSignIn() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        if (refreshingAllSignIn) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.EventAvailable,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (refreshingAllSignIn) "查签中" else "查签到",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                FilledHubSearchChip(
                    onClick = {
                        onDismiss()
                        onOpenHubSearch()
                    }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val today = remember { AccountVault.todayDateString() }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp)
            ) {
                items(SiteRegistry.modules, key = { it.siteId }) { site ->
                    val isCurrentSite = site.siteId == activeSiteId
                    val accounts = vaultState.accountsBySite[site.siteId].orEmpty()
                        .ifEmpty { vault.getAccounts(site.siteId) }
                    val siteActiveAccId = vaultState.activeAccountBySite[site.siteId]
                        ?: accounts.first().accountId

                    SiteSwitcherCard(
                        site = site,
                        today = today,
                        isCurrentSite = isCurrentSite,
                        activeSiteAccountId = if (isCurrentSite) activeAccountId else siteActiveAccId,
                        accounts = accounts,
                        checkingKeys = checkingKeys,
                        onSelectSite = {
                            onDismiss()
                            onSwitchTarget(site.siteId, siteActiveAccId)
                        },
                        onSelectAccount = { acc ->
                            onDismiss()
                            onSwitchTarget(site.siteId, acc.accountId)
                        },
                        onCheckAccountSignIn = { acc ->
                            checkSingleAccountSignIn(site, acc)
                        },
                        onGoAccountSignIn = { acc ->
                            onDismiss()
                            onOpenAccountSignIn(site.siteId, acc.accountId)
                        },
                        onEditAccount = { acc -> editingPair = site to acc },
                        onCreateAccount = { creatingForSite = site },
                        onPinShortcut = { HubShortcuts.pinSiteShortcut(context, site) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilledHubSearchChip(onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Hub,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "跨站搜",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SignInStatusBadge(
    isLoggedIn: Boolean,
    checking: Boolean,
    state: DailySignInState,
    hint: String,
    onCheck: () -> Unit,
    onGoSignIn: () -> Unit
) {
    when {
        !isLoggedIn -> {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = "未登录",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        checking -> {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    CircularProgressIndicator(strokeWidth = 1.6.dp, modifier = Modifier.size(10.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "查询中",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        state == DailySignInState.SIGNED_TODAY -> {
            val label = if (hint.isNotBlank() && hint.length <= 10) "今日已签 · $hint" else "今日已签"
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF1F9D55).copy(alpha = 0.14f)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF15803D),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        state == DailySignInState.NOT_SIGNED_TODAY -> {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFD97706).copy(alpha = 0.16f),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onGoSignIn)
            ) {
                Text(
                    text = "今日未签 · 去签到",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB45309),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        else -> {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCheck)
            ) {
                Text(
                    text = "签到待查",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun SiteSwitcherCard(
    site: SiteModule,
    today: String,
    isCurrentSite: Boolean,
    activeSiteAccountId: String,
    accounts: List<AccountIdentity>,
    checkingKeys: Set<String>,
    onSelectSite: () -> Unit,
    onSelectAccount: (AccountIdentity) -> Unit,
    onCheckAccountSignIn: (AccountIdentity) -> Unit,
    onGoAccountSignIn: (AccountIdentity) -> Unit,
    onEditAccount: (AccountIdentity) -> Unit,
    onCreateAccount: () -> Unit,
    onPinShortcut: () -> Unit
) {
    val accent = Color(site.accentColorArgb)
    val summaries = accounts.associateWith { acc -> site.accountSummary(acc) }
    val activeAcc = accounts.firstOrNull { it.accountId == activeSiteAccountId } ?: accounts.first()
    val activeSummary = summaries[activeAcc]
    val loggedInCount = summaries.values.count { it.isLoggedIn }
    val signedTodayCount = accounts.count { acc ->
        summaries[acc]?.isLoggedIn == true && acc.dailySignInState(today) == DailySignInState.SIGNED_TODAY
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentSite) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = BorderStroke(
            width = if (isCurrentSite) 1.5.dp else 0.6.dp,
            color = if (isCurrentSite) accent else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onSelectSite)
                    .padding(vertical = 2.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent,
                    modifier = Modifier.size(40.dp)
                ) {
                    Image(
                        painter = painterResource(id = site.logoResId),
                        contentDescription = site.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = site.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (isCurrentSite) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "当前站点",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val activeSignTag = activeAcc.signInShortLabel(activeSummary?.isLoggedIn == true, today)
                    val siteAccountLine = buildString {
                        append("账号：")
                        append(activeAcc.displayTitle())
                        append("（")
                        append(activeSignTag)
                        append("）")
                        if (accounts.size > 1) {
                            append(" · 共")
                            append(accounts.size)
                            append("号 ")
                            append(signedTodayCount)
                            append("/")
                            append(loggedInCount.coerceAtLeast(1))
                            append("已签")
                        }
                    }
                    Text(
                        text = siteAccountLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onPinShortcut, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.AddToHomeScreen,
                        contentDescription = "添加桌面快捷方式",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(vertical = 10.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                accounts.forEach { acc ->
                    val summary = summaries[acc] ?: site.accountSummary(acc)
                    val isSelected = isCurrentSite && acc.accountId == activeSiteAccountId
                    val isSiteDefaultActive = !isCurrentSite && acc.accountId == activeSiteAccountId
                    val checking = "${site.siteId}::${acc.accountId}" in checkingKeys
                    val signInState = acc.dailySignInState(today)

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.2.dp else 0.5.dp,
                            color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectAccount(acc) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (summary.isLoggedIn) Color(0xFF1F9D55) else Color(0xFF9AA4B2)
                                    )
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = acc.displayTitle(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (acc.uid.isNotBlank()) {
                                        Text(
                                            text = "UID:${acc.uid}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    if (isSiteDefaultActive) {
                                        Text(
                                            text = "上次活跃",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SignInStatusBadge(
                                        isLoggedIn = summary.isLoggedIn,
                                        checking = checking,
                                        state = signInState,
                                        hint = acc.signInHint,
                                        onCheck = { onCheckAccountSignIn(acc) },
                                        onGoSignIn = { onGoAccountSignIn(acc) }
                                    )
                                    Text(
                                        text = "UA: ${acc.shortUaTag()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = "当前活跃",
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onEditAccount(acc) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = "编辑身份与 UA",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onCreateAccount,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("为「${site.shortName}」新建隔离账号（独立 UA + 独立档案）")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateAccountDialog(
    site: SiteModule,
    existingAccounts: List<AccountIdentity>,
    onDismiss: () -> Unit,
    onCreated: (
        label: String,
        userAgent: String,
        presetName: String,
        acceptLanguage: String,
        switchImmediately: Boolean
    ) -> Unit
) {
    val initialPreset = remember(existingAccounts) {
        UserAgentPresets.pickDistinctPreset(existingAccounts.map { it.userAgent })
    }
    var label by remember { mutableStateOf("小号 ${existingAccounts.size}") }
    var selectedPresetName by remember { mutableStateOf(initialPreset.label) }
    var uaInput by remember { mutableStateOf(initialPreset.userAgent) }
    var acceptLang by remember { mutableStateOf("zh-CN,zh;q=0.9") }
    var switchNow by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建隔离账号 · ${site.displayName}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "每个新账号自动分配独立 Chromium WebView Profile、独立 TLS 会话池、独立 Cookie/历史/现场快照及专属 UA 指纹。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("账号备注名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "专属 UA 指纹（已避开同站已有账号）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(
                        onClick = {
                            val next = UserAgentPresets.pickDistinctPreset(
                                existingAccounts.map { it.userAgent } + uaInput
                            )
                            selectedPresetName = next.label
                            uaInput = next.userAgent
                        }
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("换一个")
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    UserAgentPresets.presets.take(6).forEach { preset ->
                        FilterChip(
                            selected = uaInput == preset.userAgent,
                            onClick = {
                                selectedPresetName = preset.label
                                uaInput = preset.userAgent
                            },
                            label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = uaInput,
                    onValueChange = {
                        uaInput = it
                        selectedPresetName = UserAgentPresets.PRESET_CUSTOM
                    },
                    label = { Text("完整 User-Agent") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = acceptLang,
                    onValueChange = { acceptLang = it },
                    label = { Text("Accept-Language") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { switchNow = !switchNow }
                ) {
                    Checkbox(checked = switchNow, onCheckedChange = { switchNow = it })
                    Text("创建后立即切换到此账号（原账号现场自动保留）", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = uaInput.isNotBlank(),
                onClick = {
                    onCreated(label.trim(), uaInput.trim(), selectedPresetName, acceptLang.trim(), switchNow)
                }
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("创建")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditAccountIdentityDialog(
    site: SiteModule,
    account: AccountIdentity,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (label: String, ua: String, presetName: String, acceptLanguage: String) -> Unit,
    onRequestDelete: () -> Unit
) {
    val context = LocalContext.current
    var label by remember(account.accountId) { mutableStateOf(account.label) }
    var uaInput by remember(account.accountId) { mutableStateOf(account.userAgent) }
    var presetName by remember(account.accountId) { mutableStateOf(account.uaPresetName) }
    var acceptLang by remember(account.accountId) { mutableStateOf(account.acceptLanguage) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("账号身份与隔离配置") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "${site.displayName} · Profile: ${account.webViewProfileName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "已启用：独立 Cookie / 独立 WebView 档案 / 独立 TLS 会话上下文 / 独立本地快照",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("备注名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("独立 User-Agent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Row {
                        TextButton(
                            onClick = {
                                val next = UserAgentPresets.pickDistinctPreset(listOf(uaInput))
                                presetName = next.label
                                uaInput = next.userAgent
                            }
                        ) {
                            Text("随机换新")
                        }
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("UA", uaInput))
                                Toast.makeText(context, "已复制 UA", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "复制 UA", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = presetName == UserAgentPresets.PRESET_SYSTEM_DEFAULT,
                        onClick = {
                            presetName = UserAgentPresets.PRESET_SYSTEM_DEFAULT
                            uaInput = UserAgentPresets.systemWebViewUserAgent(context)
                        },
                        label = { Text("本机默认", style = MaterialTheme.typography.labelSmall) }
                    )
                    UserAgentPresets.presets.take(5).forEach { preset ->
                        FilterChip(
                            selected = uaInput == preset.userAgent,
                            onClick = {
                                presetName = preset.label
                                uaInput = preset.userAgent
                            },
                            label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = uaInput,
                    onValueChange = {
                        uaInput = it
                        presetName = UserAgentPresets.PRESET_CUSTOM
                    },
                    label = { Text("完整 User-Agent") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = acceptLang,
                    onValueChange = { acceptLang = it },
                    label = { Text("Accept-Language") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (canDelete) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    TextButton(
                        onClick = onRequestDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("销毁此账号及全部隔离存储")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = uaInput.isNotBlank(),
                onClick = {
                    onSave(label.trim(), uaInput.trim(), presetName, acceptLang.trim())
                }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
