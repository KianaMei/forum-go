package com.sxsy.nativeapp.ui.components

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.SwitchAccount
import com.sxsy.nativeapp.R
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.core.AppConfig
import com.sxsy.nativeapp.core.AuthRequiredException
import com.sxsy.nativeapp.core.CloudflareChallengeException
import com.sxsy.nativeapp.data.NativeLoginMeta
import com.sxsy.nativeapp.data.ThreadAttachment
import com.sxsy.nativeapp.data.ThreadSummary
import com.sxsy.nativeapp.data.ThreadTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

@Composable
fun TonalCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    size: Dp = 38.dp,
    iconSize: Dp = 19.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

private val CardShape14 = RoundedCornerShape(14.dp)
private val CardShape12 = RoundedCornerShape(12.dp)
private val ThumbShape10 = RoundedCornerShape(10.dp)
private val ThumbShape8 = RoundedCornerShape(8.dp)
private val PillShape6 = RoundedCornerShape(6.dp)
private val PillShape5 = RoundedCornerShape(5.dp)

@Composable
fun UserAvatar(
    url: String,
    name: String,
    size: Dp = 32.dp
) {
    val initial = remember(name) { name.trim().take(1).uppercase().ifEmpty { "香" } }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Bold
        )
        if (!AppConfig.isDefaultNoAvatar(url)) {
            val context = LocalContext.current
            val request = remember(url) {
                ImageRequest.Builder(context)
                    .data(url)
                    .memoryCacheKey(url)
                    .diskCacheKey(url)
                    .size(128)
                    .precision(Precision.INEXACT)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun ThumbnailStrip(
    images: List<String>,
    modifier: Modifier = Modifier
) {
    if (images.isEmpty()) return
    val context = LocalContext.current
    val frameBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    when (images.size) {
        1 -> {
            val imgUrl = images[0]
            val request = remember(imgUrl) {
                ImageRequest.Builder(context)
                    .data(imgUrl)
                    .memoryCacheKey(imgUrl)
                    .diskCacheKey(imgUrl)
                    .size(720, 450)
                    .precision(Precision.INEXACT)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9.5f)
                    .clip(ThumbShape10)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(0.5.dp, frameBorder, ThumbShape10)
            )
        }

        else -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val visible = images.take(3)
                visible.forEachIndexed { idx, imgUrl ->
                    val request = remember(imgUrl) {
                        ImageRequest.Builder(context)
                            .data(imgUrl)
                            .memoryCacheKey(imgUrl)
                            .diskCacheKey(imgUrl)
                            .size(360, 270)
                            .precision(Precision.INEXACT)
                            .build()
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(4f / 3f)
                            .clip(ThumbShape8)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(0.5.dp, frameBorder, ThumbShape8)
                    ) {
                        AsyncImage(
                            model = request,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (idx == visible.lastIndex && images.size > 3) {
                            Text(
                                text = "+${images.size - 3}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .background(Color.Black.copy(alpha = 0.64f), ThumbShape8)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThreadSummaryCard(
    item: ThreadSummary,
    onClick: () -> Unit,
    onBoardClick: ((fid: String, name: String) -> Unit)? = null,
    onAuthorClick: ((uid: String, name: String) -> Unit)? = null,
    onCategoryClick: ((url: String) -> Unit)? = null,
    onTagClick: ((tag: ThreadTag) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    if (item.isPinned) {
        val badgeText = item.badges.firstOrNull().orEmpty().ifBlank { "置顶" }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier
                .fillMaxWidth()
                .clip(CardShape12)
                .background(cs.primaryContainer.copy(alpha = 0.45f), CardShape12)
                .border(0.5.dp, cs.primary.copy(alpha = 0.25f), CardShape12)
                .clickable(onClick = onClick)
                .padding(horizontal = 11.dp, vertical = 8.dp)
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(if (badgeText == "公告") cs.tertiary else cs.primary, PillShape5)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape14)
            .background(cs.surface, CardShape14)
            .border(0.5.dp, cs.outlineVariant.copy(alpha = 0.65f), CardShape14)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        if (item.authorName.isNotBlank() || item.timeText.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .let { base ->
                            if (item.authorUid.isNotBlank() && onAuthorClick != null) {
                                base.clickable { onAuthorClick(item.authorUid, item.authorName) }
                            } else base
                        }
                ) {
                    UserAvatar(url = item.authorAvatar, name = item.authorName, size = 24.dp)
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = item.authorName.ifBlank { "书友" },
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.authorCustomStatus.isNotBlank()) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = item.authorCustomStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .widthIn(max = 96.dp)
                            .background(cs.secondaryContainer, PillShape5)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (item.timeText.isNotBlank()) {
                    Text(
                        text = item.timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(7.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (item.badges.isNotEmpty()) {
                item.badges.take(2).forEach { badge ->
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.tertiary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .background(cs.tertiaryContainer, PillShape5)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = cs.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (item.excerpt.isNotBlank()) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = item.excerpt,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (item.thumbnails.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            ThumbnailStrip(images = item.thumbnails)
        }

        if (item.categoryName.isNotBlank() || item.tags.isNotEmpty() || (item.boardName.isNotBlank() && onBoardClick != null)) {
            Spacer(modifier = Modifier.height(7.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (item.boardName.isNotBlank() && onBoardClick != null && item.fid.isNotBlank()) {
                    Text(
                        text = item.boardName,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(PillShape6)
                            .background(cs.primaryContainer.copy(alpha = 0.75f), PillShape6)
                            .clickable { onBoardClick(item.fid, item.boardName) }
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                if (item.categoryName.isNotBlank()) {
                    Text(
                        text = "#${item.categoryName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary,
                        modifier = Modifier
                            .clip(PillShape6)
                            .background(cs.primaryContainer.copy(alpha = 0.65f), PillShape6)
                            .let { base ->
                                if (item.categoryUrl.isNotBlank() && onCategoryClick != null) {
                                    base.clickable { onCategoryClick(item.categoryUrl) }
                                } else base
                            }
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                item.tags.take(4).forEach { tag ->
                    Text(
                        text = "#${tag.name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier
                            .clip(PillShape6)
                            .background(cs.surfaceContainer, PillShape6)
                            .let { base ->
                                if (onTagClick != null) base.clickable { onTagClick(tag) } else base
                            }
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (item.viewsText.isNotBlank() || item.repliesCount.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (item.viewsText.isNotBlank()) {
                    StatItem(Icons.Outlined.Visibility, item.viewsText)
                }
                if (item.repliesCount.isNotBlank()) {
                    StatItem(Icons.Outlined.ChatBubbleOutline, item.repliesCount)
                }
            }
        }
    }
}

@Composable
fun AttachmentCard(
    attachment: ThreadAttachment,
    busy: Boolean,
    onBuyClick: () -> Unit,
    onDownloadClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (attachment.isPaid) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 0.75.dp,
            color = if (attachment.isPaid) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (attachment.isPaid) Icons.Outlined.ShoppingBag else Icons.Outlined.AttachFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = attachment.filename,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOf(attachment.sizeAndDownloads, attachment.uploadInfo)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (attachment.priceText.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    val unlockedWithPrice = !attachment.isPaid
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (unlockedWithPrice) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiary
                    ) {
                        Text(
                            text = if (unlockedWithPrice) "已解锁 · ${attachment.priceText}" else attachment.priceText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (unlockedWithPrice) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onTertiary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val canAct = attachment.isPaid || attachment.downloadUrl.isNotBlank()
            Button(
                onClick = if (attachment.isPaid) onBuyClick else onDownloadClick,
                enabled = !busy && canAct,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (attachment.isPaid) "读取价格..." else "下载中...")
                } else {
                    Icon(
                        imageVector = if (attachment.isPaid) Icons.Outlined.ShoppingBag else Icons.Outlined.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when {
                            attachment.isPaid -> "原生购买并解锁附件"
                            attachment.downloadUrl.isBlank() -> "暂无可用下载链接"
                            attachment.filename.endsWith(".txt", true) -> "打开阅读 / 保存 TXT 附件"
                            else -> "原生下载附件"
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun JumpToPageDialog(
    currentPage: Int,
    totalPages: Int,
    onDismiss: () -> Unit,
    onJump: (Int) -> Unit
) {
    CompactJumpToPageDialog(
        currentPage = currentPage,
        totalPages = totalPages,
        onDismiss = onDismiss,
        onJump = onJump
    )
}

@Composable
fun StatItem(
    icon: ImageVector,
    text: String
) {
    val quietTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = quietTint,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = quietTint
        )
    }
}

@Composable
fun LoadingView(message: String = "加载中...") {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(strokeWidth = 3.dp)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StateErrorView(
    error: Throwable?,
    onRetry: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    onOpenCloudflare: ((url: String) -> Unit)? = null
) {
    val isCf = error is CloudflareChallengeException
    val isAuth = error is AuthRequiredException
    val shieldUrl = (error as? CloudflareChallengeException)?.challengeUrl.orEmpty()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (isCf) Icons.Outlined.Security else Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = if (isCf || isAuth) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = when {
                    isCf -> "需要完成安全过盾验证"
                    isAuth -> "登录态已失效"
                    else -> "页面加载失败"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = formatFriendlyNetworkError(error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isCf && onOpenCloudflare != null) {
                    Button(onClick = { onOpenCloudflare(shieldUrl) }) {
                        Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("立即过盾验证")
                    }
                    OutlinedButton(onClick = onRetry) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("重试")
                    }
                } else {
                    Button(onClick = onRetry) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("重试")
                    }
                    if (onOpenCloudflare != null) {
                        OutlinedButton(onClick = { onOpenCloudflare(shieldUrl) }) {
                            Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("手动过盾")
                        }
                    }
                }
                if (onOpenSettings != null) {
                    OutlinedButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("线路/设置")
                    }
                }
            }
        }
    }
}

@Composable
fun LoginGateView(
    onLoginSuccess: () -> Unit,
    onCloudflareVerify: (url: String) -> Unit,
    onImportCookie: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSiteSwitcher: () -> Unit = {},
    onOpenAccountManager: () -> Unit = {}
) {
    val context = LocalContext.current
    val container = remember { SxsyApp.instance }
    val repo = container.repository
    val settingsStore = container.settingsStore
    val identity = container.identity()
    val scope = rememberCoroutineScope()

    var meta by remember { mutableStateOf<NativeLoginMeta?>(null) }
    var loadingMeta by remember { mutableStateOf(true) }
    var metaError by remember { mutableStateOf<Throwable?>(null) }

    var loginField by remember { mutableStateOf("username") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var seccode by remember { mutableStateOf("") }
    var seccodeImgUrl by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }

    fun loadForm() {
        scope.launch {
            loadingMeta = true
            metaError = null
            runCatching { repo.fetchNativeLoginMeta() }
                .onSuccess {
                    meta = it
                    seccodeImgUrl = it.seccodeImageUrl
                }
                .onFailure { metaError = it }
            loadingMeta = false
        }
    }

    LaunchedEffect(Unit) { loadForm() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 72.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier.widthIn(max = 460.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF2B7ACD),
                        shadowElevation = 3.dp,
                        modifier = Modifier.size(60.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_site_sxsy_logo),
                            contentDescription = "尚香书苑",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "登录尚香书苑 · ${identity.label}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "独立 UA：${identity.shortUaTag()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = loginField == "username",
                        onClick = { loginField = "username" },
                        label = { Text("用户名登录") }
                    )
                    FilterChip(
                        selected = loginField == "email",
                        onClick = { loginField = "email" },
                        label = { Text("邮箱登录") }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        if (it.contains('@')) loginField = "email"
                    },
                    singleLine = true,
                    label = { Text(if (loginField == "email") "邮箱" else "用户名") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("密码") },
                    modifier = Modifier.fillMaxWidth()
                )

                if (seccodeImgUrl.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = seccode,
                            onValueChange = { seccode = it },
                            singleLine = true,
                            label = { Text("图形验证码") },
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .width(116.dp)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val idHash = meta?.seccodeIdHash.orEmpty()
                                    if (idHash.isNotBlank()) {
                                        scope.launch { seccodeImgUrl = repo.refreshLoginSeccode(idHash) }
                                    }
                                }
                        ) {
                            val secReq = remember(seccodeImgUrl) {
                                ImageRequest.Builder(context)
                                    .data(seccodeImgUrl)
                                    .memoryCachePolicy(CachePolicy.DISABLED)
                                    .diskCachePolicy(CachePolicy.DISABLED)
                                    .build()
                            }
                            AsyncImage(
                                model = secReq,
                                contentDescription = "点击刷新验证码",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                } else if (loadingMeta) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("正在拉取登录表单与验证码...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (metaError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = formatFriendlyNetworkError(metaError),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        val m = meta
                        if (m == null) {
                            loadForm()
                            return@Button
                        }
                        submitting = true
                        scope.launch {
                            runCatching {
                                repo.submitNativeLogin(m, loginField, username.trim(), password, seccode.trim())
                            }.onSuccess { res ->
                                submitting = false
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                if (res.success) {
                                    onLoginSuccess()
                                } else if (m.seccodeIdHash.isNotBlank()) {
                                    seccode = ""
                                    seccodeImgUrl = repo.refreshLoginSeccode(m.seccodeIdHash)
                                }
                            }.onFailure { ex ->
                                submitting = false
                                if (ex is CloudflareChallengeException) {
                                    onCloudflareVerify(ex.challengeUrl)
                                } else {
                                    Toast.makeText(context, ex.message ?: "登录失败", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    enabled = !submitting && username.isNotBlank() && password.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 13.dp)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (submitting) "正在登录..." else "原生登录")
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onImportCookie,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("导入 Cookie (Netscape / Header)")
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("切换线路")
                    }
                    TextButton(onClick = {
                        onCloudflareVerify("${settingsStore.activeBaseUrl()}${AppConfig.PATH_LOGIN}")
                    }) {
                        Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cloudflare 验证通道")
                    }
                }
            }
        }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenSiteSwitcher() }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF2B7ACD),
                        modifier = Modifier.size(20.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_site_sxsy_logo),
                            contentDescription = "切换站点",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "尚香书苑",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenAccountManager() }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwitchAccount,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = identity.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
fun CookieImportDialog(
    onDismiss: () -> Unit,
    onImported: (count: Int) -> Unit
) {
    var rawText by remember { mutableStateOf("") }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("导入 Cookie") },
        text = {
            Column {
                Text(
                    text = "粘贴 Netscape HTTP Cookie File 全文或标准 Cookie 请求头（需包含 u52q_2132_auth 与 saltkey），导入后立即生效。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = { Text("粘贴 Netscape Cookie 或 k1=v1; k2=v2 ...") },
                    minLines = 6,
                    maxLines = 10,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val count = SxsyApp.instance.cookieStore.importRawCookies(rawText)
                    if (count > 0) {
                        Toast.makeText(context, "已导入 $count 条 Cookie", Toast.LENGTH_SHORT).show()
                        onImported(count)
                    } else {
                        Toast.makeText(context, "未识别到有效 Cookie", Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = rawText.isNotBlank()
            ) {
                Text("导入并生效")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
fun ImageViewerDialog(
    imageUrl: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = newScale
                        offset = if (newScale > 1f) offset + pan else Offset.Zero
                    }
                }
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = Color.White)
                }
                IconButton(
                    enabled = !saving,
                    onClick = {
                        saving = true
                        scope.launch {
                            val ok = saveImageToGallery(context, imageUrl)
                            saving = false
                            Toast.makeText(context, if (ok) "已保存到系统相册" else "保存失败", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    if (saving) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    } else {
                        Icon(Icons.Outlined.Download, contentDescription = "保存图片", tint = Color.White)
                    }
                }
            }
        }
    }
}

suspend fun saveBytesToDownloads(context: Context, filename: String, mimeType: String, bytes: ByteArray): Boolean =
    saveStreamToDownloads(context, filename, mimeType, bytes.inputStream())

suspend fun saveStreamToDownloads(
    context: Context,
    filename: String,
    mimeType: String,
    inputStream: InputStream
): Boolean = withContext(Dispatchers.IO) {
    val safeName = filename
        .replace(Regex("""[\\/:*?"<>|]"""), "_")
        .trim()
        .trimEnd('.')
        .ifBlank { "sxsy_${System.currentTimeMillis()}.txt" }
    val safeMime = when {
        safeName.endsWith(".txt", ignoreCase = true) -> "text/plain"
        mimeType.isNotBlank() -> mimeType
        else -> "application/octet-stream"
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, safeName)
            put(MediaStore.Downloads.MIME_TYPE, safeMime)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Sxsy")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
        return@withContext runCatching {
            val out = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("openOutputStream returned null")
            out.use { stream ->
                inputStream.use { src ->
                    src.copyTo(stream)
                    stream.flush()
                }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }.getOrElse {
            runCatching { resolver.delete(uri, null, null) }
            false
        }
    } else {
        return@withContext runCatching {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "Sxsy"
            ).apply { mkdirs() }
            FileOutputStream(File(dir, safeName)).use { out ->
                inputStream.use { src ->
                    src.copyTo(out)
                    out.flush()
                }
            }
            true
        }.getOrDefault(false)
    }
}

private suspend fun saveImageToGallery(context: Context, url: String): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url).get().build()
            SxsyApp.instance.httpClient.mediaClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext false
                val bytes = resp.body?.bytes() ?: return@withContext false
                val mime = resp.header("Content-Type")?.substringBefore(';')?.trim() ?: "image/jpeg"
                val ext = when {
                    mime.contains("png") -> "png"
                    mime.contains("gif") -> "gif"
                    mime.contains("webp") -> "webp"
                    else -> "jpg"
                }
                val fileName = "sxsy_${System.currentTimeMillis()}.$ext"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, mime)
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Sxsy")
                    }
                    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext false
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                } else {
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Sxsy").apply { mkdirs() }
                    FileOutputStream(File(dir, fileName)).use { it.write(bytes) }
                }
                true
            }
        }.getOrDefault(false)
    }

private fun formatFriendlyNetworkError(error: Throwable?): String {
    if (error == null) return "请检查网络、代理或切换线路后重试"
    val raw = error.message.orEmpty()
    return when {
        error is CloudflareChallengeException -> raw
        error is AuthRequiredException -> raw
        error is UnknownHostException || raw.contains("Unable to resolve host", ignoreCase = true) ->
            "域名解析失败，已自动重试与备用线路切换仍未连通，请检查网络或代理设置。"
        error is SocketTimeoutException || raw.contains("timeout", ignoreCase = true) ->
            "服务器响应超时，请检查代理节点状态后重试。"
        error is ConnectException || error is SSLException || error is EOFException ->
            "网络连接中断或握手失败，请检查代理/网络状态后重试。"
        raw.isNotBlank() -> raw
        else -> "请检查网络、代理或切换线路后重试"
    }
}
