package com.sxsy.nativeapp.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.SentimentSatisfiedAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.data.SmileyCategory
import com.sxsy.nativeapp.data.SmileyItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

data class PendingImageUpload(
    val localId: String = UUID.randomUUID().toString(),
    val localUri: Uri,
    val filename: String,
    val uploading: Boolean = true,
    val aid: String = "",
    val errorMsg: String = ""
)

fun insertTextAtCursor(current: TextFieldValue, insert: String): TextFieldValue {
    val start = current.selection.start.coerceIn(0, current.text.length)
    val end = current.selection.end.coerceIn(0, current.text.length)
    val lo = minOf(start, end)
    val hi = maxOf(start, end)
    val nextText = current.text.substring(0, lo) + insert + current.text.substring(hi)
    val nextCursor = lo + insert.length
    return TextFieldValue(text = nextText, selection = TextRange(nextCursor))
}

data class PreparedImageBytes(
    val filename: String,
    val mimeType: String,
    val bytes: ByteArray
)

suspend fun prepareImageForUpload(context: Context, uri: Uri): PreparedImageBytes? =
    withContext(Dispatchers.IO) {
        runCatching {
            val cr = context.contentResolver
            val mime = cr.getType(uri).orEmpty().ifBlank { "image/jpeg" }
            var name = ""
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) name = c.getString(0).orEmpty()
            }
            val rawBytes = cr.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null

            // Preserve GIF animation bytes untouched (within 10MB)
            if (mime.contains("gif", ignoreCase = true) || name.endsWith(".gif", ignoreCase = true)) {
                val safeName = name.ifBlank { "img_${System.currentTimeMillis()}.gif" }
                return@withContext PreparedImageBytes(safeName, "image/gif", rawBytes)
            }

            // If small JPEG/PNG (< 2.5MB), upload directly to preserve crisp quality
            if (rawBytes.size <= 2_500_000 && (mime.contains("jpeg") || mime.contains("jpg") || mime.contains("png"))) {
                val ext = if (mime.contains("png")) "png" else "jpg"
                val safeName = name.ifBlank { "img_${System.currentTimeMillis()}.$ext" }
                return@withContext PreparedImageBytes(safeName, mime, rawBytes)
            }

            // Downscale & compress large/HEIC/WEBP images cleanly to JPEG
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            val maxDim = 2048
            var sample = 1
            while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return@withContext PreparedImageBytes(
                    name.ifBlank { "img_${System.currentTimeMillis()}.jpg" },
                    "image/jpeg",
                    rawBytes
                )
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
            bmp.recycle()
            val baseName = name.substringBeforeLast('.').ifBlank { "img_${System.currentTimeMillis()}" }
            PreparedImageBytes("$baseName.jpg", "image/jpeg", out.toByteArray())
        }.getOrNull()
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplyComposerSheet(
    title: String,
    quoteAuthor: String = "",
    quoteExcerpt: String = "",
    fid: String,
    tid: String,
    formHash: String,
    submitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (message: String, attachedAids: List<String>) -> Unit
) {
    val context = LocalContext.current
    val repo = SxsyApp.instance.repository
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var textValue by remember { mutableStateOf(TextFieldValue("")) }
    var showSmileyPanel by remember { mutableStateOf(false) }
    var smileyCategories by remember { mutableStateOf<List<SmileyCategory>>(emptyList()) }
    val pendingImages = remember { mutableStateListOf<PendingImageUpload>() }
    val textInteractionSource = remember { MutableInteractionSource() }

    LaunchedEffect(textInteractionSource) {
        textInteractionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Press && showSmileyPanel) {
                showSmileyPanel = false
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(120L)
        runCatching { focusRequester.requestFocus() }
        smileyCategories = repo.fetchSmileys()
    }

    fun uploadOne(item: PendingImageUpload) {
        scope.launch {
            val prepared = prepareImageForUpload(context, item.localUri)
            if (prepared == null) {
                val idx = pendingImages.indexOfFirst { it.localId == item.localId }
                if (idx >= 0) pendingImages[idx] = pendingImages[idx].copy(uploading = false, errorMsg = "读取图片失败")
                return@launch
            }
            val res = repo.uploadPostImage(fid, tid, prepared.filename, prepared.mimeType, prepared.bytes)
            val idx = pendingImages.indexOfFirst { it.localId == item.localId }
            if (idx >= 0) {
                if (res.success && res.aid.isNotBlank()) {
                    pendingImages[idx] = pendingImages[idx].copy(uploading = false, aid = res.aid, errorMsg = "")
                } else {
                    pendingImages[idx] = pendingImages[idx].copy(uploading = false, errorMsg = res.message.ifBlank { "上传失败" })
                    Toast.makeText(context, res.message.ifBlank { "图片上传失败" }, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(9)
    ) { uris ->
        uris.forEach { uri ->
            val entry = PendingImageUpload(localUri = uri, filename = "img.jpg")
            pendingImages.add(entry)
            uploadOne(entry)
        }
    }

    val uploadedAids = pendingImages.mapNotNull { it.aid.takeIf { id -> id.isNotBlank() } }
    val anyUploading = pendingImages.any { it.uploading }
    val canSend = !submitting && !anyUploading && (textValue.text.trim().isNotEmpty() || uploadedAids.isNotEmpty())

    ModalBottomSheet(
        onDismissRequest = { if (!submitting) onDismiss() },
        sheetState = sheetState,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Subtle centered pill drag indicator
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                )
            }

            // Header bar: close + title + send pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                IconButton(enabled = !submitting, onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭", modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = canSend,
                    onClick = { onSubmit(textValue.text.trim(), uploadedAids) },
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 7.dp)
                ) {
                    if (submitting) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("发送中", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("发送", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Quote excerpt banner when replying to a specific floor
            if (quoteAuthor.isNotBlank() || quoteExcerpt.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(26.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            if (quoteAuthor.isNotBlank()) {
                                Text(
                                    text = "引用 @$quoteAuthor",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (quoteExcerpt.isNotBlank()) {
                                Text(
                                    text = quoteExcerpt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Soft borderless input area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .heightIn(min = 96.dp, max = 180.dp)
            ) {
                if (textValue.text.isEmpty()) {
                    Text(
                        text = "说点什么吧，支持官方表情与上传配图...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
                BasicTextField(
                    value = textValue,
                    onValueChange = { textValue = it },
                    interactionSource = textInteractionSource,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp, max = 160.dp)
                        .focusRequester(focusRequester)
                )
            }

            // Uploaded image thumbnail strip
            if (pendingImages.isNotEmpty()) {
                PendingImageStrip(
                    images = pendingImages,
                    onInsertTag = { aid ->
                        textValue = insertTextAtCursor(textValue, "[attachimg]$aid[/attachimg]")
                        Toast.makeText(context, "已插入图片标签到光标处", Toast.LENGTH_SHORT).show()
                    },
                    onRetry = { item ->
                        val idx = pendingImages.indexOfFirst { it.localId == item.localId }
                        if (idx >= 0) {
                            val updated = pendingImages[idx].copy(uploading = true, errorMsg = "")
                            pendingImages[idx] = updated
                            uploadOne(updated)
                        }
                    },
                    onRemove = { item ->
                        pendingImages.removeAll { it.localId == item.localId }
                        if (item.aid.isNotBlank()) {
                            scope.launch { repo.deletePendingAttachment(item.aid, tid, formHash) }
                        }
                    }
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Bottom action toolbar (Smileys + Photos + status)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = {
                        if (showSmileyPanel) {
                            showSmileyPanel = false
                            focusRequester.requestFocus()
                            keyboard?.show()
                        } else {
                            keyboard?.hide()
                            showSmileyPanel = true
                            if (smileyCategories.isEmpty()) {
                                scope.launch { smileyCategories = repo.fetchSmileys() }
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (showSmileyPanel) Icons.Outlined.Keyboard else Icons.Outlined.SentimentSatisfiedAlt,
                        contentDescription = if (showSmileyPanel) "切换键盘" else "官方表情",
                        tint = if (showSmileyPanel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = "上传图片",
                        tint = if (pendingImages.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                val statusLabel = buildString {
                    if (anyUploading) {
                        append("图片上传中...")
                    } else if (uploadedAids.isNotEmpty()) {
                        append("点图可插正文 · 已附 ${uploadedAids.size} 图")
                        if (textValue.text.isNotEmpty()) append(" · ")
                    }
                    if (!anyUploading && textValue.text.isNotEmpty()) {
                        append("${textValue.text.length} 字")
                    }
                }
                if (statusLabel.isNotEmpty()) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }

            // Official 3-pack Discuz Smiley Panel
            AnimatedVisibility(visible = showSmileyPanel) {
                SmileyPickerPanel(
                    categories = smileyCategories,
                    onPick = { smiley ->
                        textValue = insertTextAtCursor(textValue, smiley.code)
                    }
                )
            }
        }
    }
}

@Composable
fun PendingImageStrip(
    images: List<PendingImageUpload>,
    onInsertTag: (aid: String) -> Unit,
    onRetry: (PendingImageUpload) -> Unit,
    onRemove: (PendingImageUpload) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(images, key = { it.localId }) { img ->
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                    .clickable {
                        when {
                            img.errorMsg.isNotBlank() -> onRetry(img)
                            img.aid.isNotBlank() -> onInsertTag(img.aid)
                        }
                    }
            ) {
                AsyncImage(
                    model = img.localUri,
                    contentDescription = img.filename,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (img.uploading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else if (img.errorMsg.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("重试", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                } else if (img.aid.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = "已上传", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(12.dp))
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable { onRemove(img) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "移除", tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}

@Composable
fun SmileyPickerPanel(
    categories: List<SmileyCategory>,
    onPick: (SmileyItem) -> Unit
) {
    var selectedCatIdx by remember { mutableIntStateOf(0) }
    val activeCat = categories.getOrNull(selectedCatIdx.coerceIn(0, (categories.size - 1).coerceAtLeast(0)))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        if (categories.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories.indices.toList()) { idx ->
                    val cat = categories[idx]
                    FilterChip(
                        selected = selectedCatIdx == idx,
                        onClick = { selectedCatIdx = idx },
                        label = { Text("${cat.name} (${cat.items.size})") }
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            if (activeCat != null) {
                val isLarge = activeCat.dir != "default"
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (isLarge) 58.dp else 46.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    items(activeCat.items, key = { it.id }) { sm ->
                        Box(
                            modifier = Modifier
                                .size(if (isLarge) 54.dp else 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPick(sm) }
                                .padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = sm.imageUrl,
                                contentDescription = sm.code,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(if (isLarge) 44.dp else 28.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
