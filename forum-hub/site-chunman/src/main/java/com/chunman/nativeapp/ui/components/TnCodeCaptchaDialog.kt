package com.chunman.nativeapp.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.chunman.nativeapp.ChunmanApp
import com.chunman.nativeapp.data.TnTrackPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val TN_IMG_W = 240
private const val TN_IMG_H = 150
private const val TN_MARK_W = 50

private data class TnSlicedBitmaps(
    val bgWithHole: ImageBitmap,
    val puzzleMark: ImageBitmap
)

@Composable
fun TnCodeCaptchaDialog(
    onDismiss: () -> Unit,
    onVerified: (token: String) -> Unit
) {
    val repo = ChunmanApp.instance.repository
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var bitmaps by remember { mutableStateOf<TnSlicedBitmaps?>(null) }
    var loading by remember { mutableStateOf(true) }
    var verifying by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf("按住下方滑块向右拖动完成拼图") }
    var isError by remember { mutableStateOf(false) }

    // Normalized offset in original 240px coordinate space: [0f .. 190f]
    var markOffsetPx by remember { mutableFloatStateOf(0f) }
    var canvasWidthPx by remember { mutableFloatStateOf(0f) }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }

    fun loadCaptcha() {
        scope.launch {
            loading = true
            isError = false
            markOffsetPx = 0f
            statusMsg = "正在加载安全拼图..."
            runCatching {
                val bytes = repo.fetchTnCodeSpriteBytes()
                withContext(Dispatchers.Default) { sliceTnSprite(bytes) }
            }.onSuccess { sliced ->
                bitmaps = sliced
                statusMsg = "按住下方滑块向右拖动完成拼图"
            }.onFailure {
                isError = true
                statusMsg = it.message ?: "验证码加载失败，请点击刷新"
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadCaptcha() }

    AlertDialog(
        onDismissRequest = { if (!verifying) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "安全滑块验证",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    enabled = !loading && !verifying,
                    onClick = { loadCaptcha() }
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "刷新拼图")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(TN_IMG_W.toFloat() / TN_IMG_H.toFloat())
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .onSizeChanged { canvasWidthPx = it.width.toFloat() },
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = bitmaps
                    if (loading || bmp == null) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                    } else {
                        Image(
                            bitmap = bmp.bgWithHole,
                            contentDescription = "验证背景图",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                        val scale = if (canvasWidthPx > 0f) canvasWidthPx / TN_IMG_W.toFloat() else 1f
                        val pieceDisplayWidthDp = with(density) { (TN_MARK_W * scale).toDp() }
                        val pieceOffsetX = (markOffsetPx * scale).roundToInt()
                        Image(
                            bitmap = bmp.puzzleMark,
                            contentDescription = "拼图滑块",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset { IntOffset(pieceOffsetX, 0) }
                                .width(pieceDisplayWidthDp)
                                .fillMaxHeight()
                        )
                    }
                }

                // Draggable slider track
                val thumbSizeDp = 44.dp
                val thumbSizePx = with(density) { thumbSizeDp.toPx() }
                val maxLogical = (TN_IMG_W - TN_MARK_W).toFloat() // 190f
                val maxTrackTravel = (trackWidthPx - thumbSizePx).coerceAtLeast(1f)
                val thumbOffsetPx = ((markOffsetPx / maxLogical) * maxTrackTravel).roundToInt()

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .onSizeChanged { trackWidthPx = it.width.toFloat() }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(with(density) { (thumbOffsetPx + thumbSizePx * 0.5f).toDp() })
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                        )
                        Text(
                            text = if (verifying) "正在校验..." else if (markOffsetPx > 6f) "" else "向右拖动滑块",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.Center)
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .offset { IntOffset(thumbOffsetPx, 0) }
                                .size(thumbSizeDp)
                                .pointerInput(bitmaps, loading, verifying, trackWidthPx) {
                                    if (bitmaps == null || loading || verifying) return@pointerInput
                                    val points = mutableListOf<TnTrackPoint>()
                                    var startTime = 0L
                                    var currentDragPx = 0f
                                    var startOffset = 0f
                                    detectHorizontalDragGestures(
                                        onDragStart = { pos ->
                                            startTime = System.currentTimeMillis()
                                            currentDragPx = 0f
                                            startOffset = markOffsetPx
                                            points.clear()
                                            points.add(TnTrackPoint(x = pos.x, y = pos.y, t = 0L))
                                        },
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            currentDragPx += dragAmount
                                            val logicalDelta = (currentDragPx / maxTrackTravel) * maxLogical
                                            markOffsetPx = (startOffset + logicalDelta).coerceIn(0f, maxLogical)
                                            val elapsed = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                                            val baseStartX = points.firstOrNull()?.x ?: 0f
                                            points.add(
                                                TnTrackPoint(
                                                    x = baseStartX + currentDragPx,
                                                    y = change.position.y,
                                                    t = elapsed
                                                )
                                            )
                                        },
                                        onDragCancel = {
                                            markOffsetPx = 0f
                                        },
                                        onDragEnd = {
                                            if (markOffsetPx < 5f) {
                                                markOffsetPx = 0f
                                                return@detectHorizontalDragGestures
                                            }
                                            val finalOffset = markOffsetPx.toDouble()
                                            val captured = points.toList()
                                            verifying = true
                                            isError = false
                                            statusMsg = "正在提交校验..."
                                            scope.launch {
                                                val res = repo.verifyTnCode(finalOffset, captured)
                                                verifying = false
                                                if (res.success && res.token.isNotBlank()) {
                                                    statusMsg = "验证通过"
                                                    onVerified(res.token)
                                                } else {
                                                    isError = true
                                                    statusMsg = res.message.ifBlank { "位置不准确，请重试" }
                                                    markOffsetPx = 0f
                                                    loadCaptcha()
                                                }
                                            }
                                        }
                                    )
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (verifying) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "拖动滑块",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = statusMsg,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isError) FontWeight.Medium else FontWeight.Normal,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(enabled = !verifying, onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

/**
 * Slices the 240x450 sprite returned by /captcha/tncode.php into:
 * - top 240x150: background with cutout hole
 * - middle 50x150: slider piece with dark mask pixels (r+g+b < 200) keyed transparent
 */
private fun sliceTnSprite(bytes: ByteArray): TnSlicedBitmaps {
    val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
    val full = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        ?: throw IllegalStateException("验证码图片解码失败")
    val imgW = minOf(TN_IMG_W, full.width)
    val imgH = minOf(TN_IMG_H, full.height / 3).coerceAtLeast(1)
    val markW = minOf(TN_MARK_W, imgW)

    val bg = Bitmap.createBitmap(full, 0, 0, imgW, imgH)
    val rawMark = Bitmap.createBitmap(full, 0, imgH, markW, imgH)
    val mark = rawMark.copy(Bitmap.Config.ARGB_8888, true)
    rawMark.recycle()
    full.recycle()

    val pixels = IntArray(markW * imgH)
    mark.getPixels(pixels, 0, markW, 0, 0, markW, imgH)

    // Replicate tn_code.js _draw_mark edge transparency scan per row (left->inward, right->inward)
    for (row in 0 until imgH) {
        val rowStart = row * markW
        var step = 1
        var leftStop = -1
        var col = 0
        while (col in 0 until markW && col > leftStop) {
            val idx = rowStart + col
            val c = pixels[idx]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            col += step
            if (r + g + b < 200) {
                pixels[idx] = c and 0x00FFFFFF // alpha = 0
            } else {
                if (step == -1) break
                leftStop = col
                col = markW - 1
                step = -1
            }
        }
    }
    mark.setPixels(pixels, 0, markW, 0, 0, markW, imgH)

    return TnSlicedBitmaps(
        bgWithHole = bg.asImageBitmap(),
        puzzleMark = mark.asImageBitmap()
    )
}
