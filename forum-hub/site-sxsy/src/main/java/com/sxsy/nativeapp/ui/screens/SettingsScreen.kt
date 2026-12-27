package com.sxsy.nativeapp.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import com.forumhub.core.HubAppInfo
import com.forumhub.core.WebViewProfileBridge
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.core.AppConfig
import com.sxsy.nativeapp.core.AppThemeMode
import com.sxsy.nativeapp.core.SxsyLine
import com.sxsy.nativeapp.ui.components.CookieImportDialog
import com.sxsy.nativeapp.ui.theme.themeSwatchPair

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit,
    onDataSourceChanged: () -> Unit = {},
    onAuthChanged: () -> Unit = {},
    onOpenAccountManager: () -> Unit = {}
) {
    val context = LocalContext.current
    val container = remember { SxsyApp.instance }
    val settingsStore = container.settingsStore
    val cookieStore = container.cookieStore
    val identity = container.identity()

    val selectedLine by settingsStore.selectedLine.collectAsState()
    val customBaseUrl by settingsStore.customBaseUrl.collectAsState()
    val themeMode by settingsStore.themeMode.collectAsState()
    val fontScale by settingsStore.readerFontScale.collectAsState()
    val filterAdBoards by settingsStore.filterAdBoards.collectAsState()
    val isLoggedIn by cookieStore.isLoggedIn.collectAsState()
    val cookieCount by cookieStore.cookieCount.collectAsState()

    var customUrlInput by remember(customBaseUrl) { mutableStateOf(customBaseUrl) }
    var showImportDialog by remember { mutableStateOf(false) }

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
                    SettingsCard(title = "站点域名与线路") {
                        SxsyLine.entries.forEach { line ->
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
                                    Text(line.desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                        Text("自定义新域名/镜像地址（留空则使用上方线路）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = customUrlInput,
                                onValueChange = { customUrlInput = it },
                                placeholder = { Text("https://sxsy33.com") },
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

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("过滤外部广告跳链版块", style = MaterialTheme.typography.titleSmall)
                                Text("自动隐藏版块列表中“链接到外部地址”的推广项", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = filterAdBoards,
                                onCheckedChange = {
                                    settingsStore.setFilterAdBoards(it)
                                    onDataSourceChanged()
                                }
                            )
                        }
                    }
                }

                item(key = "section_appearance") {
                    SettingsCard(title = "界面配色与阅读排版") {
                        Text("主题色系（对齐站内 6 色系 + 护眼纸，即时生效）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                        AppThemeMode.entries.chunked(4).forEach { rowModes ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            ) {
                                rowModes.forEach { mode ->
                                    val selected = themeMode == mode
                                    val (bgSwatch, accentSwatch) = themeSwatchPair(mode)
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceContainerLow,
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
                                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(accentSwatch))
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
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text("正文阅读字号：${(fontScale * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Slider(
                            value = fontScale,
                            onValueChange = { settingsStore.setReaderFontScale(it) },
                            valueRange = 0.75f..1.5f,
                            steps = 14
                        )
                        Text(
                            text = "字号预览：尚香书苑原生 Kotlin Compose 小说与论坛排版。",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = (16f * fontScale).sp,
                                lineHeight = (26f * fontScale).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                item(key = "section_account") {
                    SettingsCard(title = "登录态、Cookie 与 Cloudflare 放行") {
                        Text(
                            text = if (isLoggedIn) {
                                "状态：已登录（已保存 $cookieCount 条 Cookie，全站 100% 原生请求）"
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
                            OutlinedButton(onClick = {
                                onOpenCloudflare("${settingsStore.activeBaseUrl()}${AppConfig.PATH_HOME}")
                            }) {
                                Text("手动过盾 / 验证通道")
                            }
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
                    SettingsCard(title = "缓存与关于") {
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

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                        Text("尚香书苑模块 · Forum Go v${HubAppInfo.versionName}", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "包名：${HubAppInfo.applicationId}\n当前站点：${settingsStore.activeBaseUrl()}\n架构：多模块原生 Jetpack Compose + 账号级隔离容器",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}
