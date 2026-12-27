package com.chunman.nativeapp.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import com.chunman.nativeapp.ChunmanApp
import com.chunman.nativeapp.core.AppConfig
import com.chunman.nativeapp.core.AppThemeMode
import com.chunman.nativeapp.core.ForumLine
import com.chunman.nativeapp.data.UpdateInfo
import com.chunman.nativeapp.ui.components.CookieImportDialog
import com.forumhub.core.HubAppInfo
import com.forumhub.core.WebViewProfileBridge
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenLoginVerify: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit,
    onDataSourceChanged: () -> Unit = {},
    onAuthChanged: () -> Unit = {},
    onOpenAccountManager: () -> Unit = {}
) {
    val context = LocalContext.current
    val container = remember { ChunmanApp.instance }
    val settingsStore = container.settingsStore
    val cookieStore = container.cookieStore
    val repo = container.repository
    val identity = container.identity()
    val scope = rememberCoroutineScope()

    val selectedLine by settingsStore.selectedLine.collectAsState()
    val customBaseUrl by settingsStore.customBaseUrl.collectAsState()
    val themeMode by settingsStore.themeMode.collectAsState()
    val fontScale by settingsStore.readerFontScale.collectAsState()
    val securityCheck by settingsStore.securityCheckEnabled.collectAsState()
    val vpnUrl by settingsStore.vpnUrl.collectAsState()
    val isLoggedIn by cookieStore.isLoggedIn.collectAsState()
    val cookieCount by cookieStore.cookieCount.collectAsState()

    var customUrlInput by remember(customBaseUrl) { mutableStateOf(customBaseUrl) }
    var showImportDialog by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "已复制: $label", Toast.LENGTH_SHORT).show()
    }

    if (showImportDialog) {
        CookieImportDialog(
            onDismiss = { showImportDialog = false },
            onImported = {
                showImportDialog = false
                onAuthChanged()
            }
        )
    }

    if (updateInfo != null) {
        val info = updateInfo!!
        AlertDialog(
            onDismissRequest = { updateInfo = null },
            title = { Text(if (info.status == 1) "发现上游新版本" else "上游接口正常") },
            text = {
                Text(
                    buildString {
                        append(info.note?.takeIf { it.isNotBlank() } ?: "当前配置已同步。")
                        if (!info.vpnDomain.isNullOrBlank()) {
                            append("\n\n最新 VPN 引导地址：${info.vpnDomain}")
                        }
                    }
                )
            },
            confirmButton = {
                if (info.status == 1 && !info.url.isNullOrBlank()) {
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.url)))
                        }
                        updateInfo = null
                    }) { Text("浏览器打开") }
                } else {
                    TextButton(onClick = { updateInfo = null }) { Text("知道了") }
                }
            },
            dismissButton = {
                TextButton(onClick = { updateInfo = null }) { Text("关闭") }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text("设置", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
            item(key = "section_multi_account") {
                SettingsCard(title = "多账号与防关联身份") {
                    Text(
                        text = "当前身份：${identity.displayTitle()}" +
                            if (identity.uid.isNotBlank()) " (UID ${identity.uid})" else "",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "独立 UA：${identity.shortUaTag()}\n隔离策略：${WebViewProfileBridge.isolationModeLabel()}\n网络隔离：独立 TLS 会话上下文 + 独立连接池 + 独立本地快照",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = onOpenAccountManager) {
                        Text("管理 / 切换账号与 UA")
                    }
                }
            }

            item(key = "section_line") {
                SettingsCard(title = "网络线路与域名") {
                    ForumLine.entries.forEach { line ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    settingsStore.setCustomBaseUrl("")
                                    settingsStore.setLine(line)
                                    cookieStore.syncToWebView()
                                    onDataSourceChanged()
                                    Toast.makeText(context, "已切换至${line.label}", Toast.LENGTH_SHORT).show()
                                }
                                .padding(vertical = 6.dp)
                        ) {
                            RadioButton(
                                selected = customBaseUrl.isBlank() && selectedLine == line,
                                onClick = {
                                    settingsStore.setCustomBaseUrl("")
                                    settingsStore.setLine(line)
                                    cookieStore.syncToWebView()
                                    onDataSourceChanged()
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(line.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    line.desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Text(
                        text = "自定义反代/镜像域名（留空则使用上方线路）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customUrlInput,
                            onValueChange = { customUrlInput = it },
                            placeholder = { Text("https://chunman4.com") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = {
                            settingsStore.setCustomBaseUrl(customUrlInput)
                            cookieStore.syncToWebView()
                            onDataSourceChanged()
                            Toast.makeText(context, "当前地址: ${settingsStore.activeBaseUrl()}", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("应用")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("防劫持签名校验 (check-key)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "对主域名 GET 注入 nowtime 并核验 MD5 签名，使用自定义反代时可关闭",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = securityCheck,
                            onCheckedChange = { settingsStore.setSecurityCheckEnabled(it) }
                        )
                    }
                }
            }

            item(key = "section_appearance") {
                SettingsCard(title = "界面与阅读体验") {
                    Text(
                        text = "主题配色（即时生效）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = themeMode == mode
                            val (bgSwatch, accentSwatch) = when (mode) {
                                AppThemeMode.SYSTEM -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.primary
                                AppThemeMode.LIGHT -> Color(0xFFF4F1EC) to Color(0xFFB0312C)
                                AppThemeMode.DARK -> Color(0xFF15151A) to Color(0xFFE86B63)
                                AppThemeMode.SEPIA -> Color(0xFFEFE6D4) to Color(0xFF9F2D28)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 0.5.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { settingsStore.setThemeMode(mode) }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(bgSwatch)
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(accentSwatch)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "正文阅读字号：${(fontScale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = fontScale,
                        onValueChange = { settingsStore.setReaderFontScale(it) },
                        valueRange = 0.75f..1.5f,
                        steps = 14
                    )
                    Text(
                        text = "字号预览：春满四合院原生 Kotlin Compose 阅读排版。",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = (16f * fontScale).sp,
                            lineHeight = (26f * fontScale).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            item(key = "section_account") {
                SettingsCard(title = "登录态与 Cookie 管理") {
                    Text(
                        text = if (isLoggedIn) {
                            "状态：已登录（已保存 $cookieCount 条 Cookie，自动同步至原生与 WebView）"
                        } else {
                            "状态：未登录（缺少 _auth 凭证，当前已存 $cookieCount 条 Cookie）"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { showImportDialog = true }) {
                            Text("导入 Cookie")
                        }
                        OutlinedButton(onClick = onOpenLoginVerify) {
                            Text("登录验证通道")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            onOpenShieldVerify("${settingsStore.activeBaseUrl()}${AppConfig.PATH_FORUMLIST}&mobile=2")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("手动过盾 / 安全验证通道")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = cookieCount > 0,
                            onClick = { copyToClipboard("Cookie", cookieStore.exportHeaderString()) }
                        ) {
                            Text("复制当前 Cookie")
                        }
                        TextButton(
                            enabled = cookieCount > 0,
                            onClick = {
                                cookieStore.clearAll()
                                onAuthChanged()
                                Toast.makeText(context, "已清空所有 Cookie", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Text("清空登录态")
                        }
                    }
                }
            }

            item(key = "section_tools") {
                SettingsCard(title = "缓存、上游检测与关于") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            Coil.imageLoader(context).memoryCache?.clear()
                            WebViewProfileBridge.clearProfileCacheOnly(
                                container.webViewProfileName,
                                cookieStore.domainUrls()
                            )
                            Toast.makeText(context, "当前账号图片与网页缓存已清理（不影响其他站点/账号）", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("清理缓存")
                        }
                        OutlinedButton(
                            enabled = !checkingUpdate,
                            onClick = {
                                checkingUpdate = true
                                scope.launch {
                                    val info = repo.checkUpstreamUpdate()
                                    checkingUpdate = false
                                    if (info != null) {
                                        updateInfo = info
                                    } else {
                                        Toast.makeText(context, "5 个更新域名均无响应", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        ) {
                            Text(if (checkingUpdate) "检测中..." else "同步上游配置")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(vpnUrl)))
                        }
                    }) {
                        Text("打开 VPN 引导页 ($vpnUrl)")
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Text(
                        text = "春满四合院模块 · Forum Go v${HubAppInfo.versionName}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "永久域名：${AppConfig.PERMANENT_DOMAIN}\n管理邮箱：${AppConfig.ADMIN_EMAIL}\n最新地址邮箱：${AppConfig.LATEST_ADDRESS_EMAIL}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { copyToClipboard("管理邮箱", AppConfig.ADMIN_EMAIL) }) {
                            Text("复制管理邮箱")
                        }
                        TextButton(onClick = { copyToClipboard("地址邮箱", AppConfig.LATEST_ADDRESS_EMAIL) }) {
                            Text("复制地址邮箱")
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}
