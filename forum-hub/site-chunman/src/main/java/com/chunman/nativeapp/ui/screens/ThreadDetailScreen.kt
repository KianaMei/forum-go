package com.chunman.nativeapp.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.chunman.nativeapp.ChunmanApp
import com.chunman.nativeapp.core.AppThemeMode
import com.chunman.nativeapp.data.CommentQuote
import com.chunman.nativeapp.data.ContentBlock
import com.chunman.nativeapp.data.PostFloor
import com.chunman.nativeapp.data.PurchaseInfo
import com.chunman.nativeapp.data.ThreadDetailPage
import com.chunman.nativeapp.data.ThreadTag
import com.chunman.nativeapp.ui.components.CompactJumpToPageDialog
import com.chunman.nativeapp.ui.components.ImageViewerDialog
import com.chunman.nativeapp.ui.components.LoadingView
import com.chunman.nativeapp.ui.components.PurchaseCard
import com.chunman.nativeapp.ui.components.StateErrorView
import com.chunman.nativeapp.ui.components.TonalCircleIconButton
import com.chunman.nativeapp.ui.components.UserAvatar
import com.chunman.nativeapp.ui.state.MainTabViewModel
import com.chunman.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadDetailScreen(
    tid: String,
    targetPid: String = "",
    tabVm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenThread: (tid: String) -> Unit,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenTag: (tag: ThreadTag) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit = {}
) {
    val context = LocalContext.current
    val repo = ChunmanApp.instance.repository
    val settingsStore = ChunmanApp.instance.settingsStore
    val historyStore = ChunmanApp.instance.historyStore
    val fontScale by settingsStore.readerFontScale.collectAsState()
    val themeMode by settingsStore.themeMode.collectAsState()
    val shieldVerifiedTick by ChunmanApp.instance.shieldCoordinator.verifiedTick.collectAsState()
    val initialShieldTick = remember(tid, targetPid) { shieldVerifiedTick }
    val windowInfo = rememberAdaptiveWindowInfo()
    val scope = rememberCoroutineScope()

    val threadState = remember(tid, targetPid) {
        tabVm.getThreadDetailState("$tid|$targetPid")
    }
    val mainListState = threadState.mainListState
    val commentListState = threadState.commentListState

    // Floating overlay comments: closed by default, never reflows main post text.
    var showComments by threadState.showCommentsState
    var onlyOpComments by threadState.onlyOpCommentsState
    var treeMode by threadState.treeModeState

    // Comment quote-jump + highlight + return-to-origin floating down-arrow stack
    var highlightedPid by remember { mutableStateOf<String?>(null) }
    var pendingScrollPid by remember { mutableStateOf<String?>(null) }
    val returnAnchorStack = remember { mutableStateListOf<CommentJumpAnchor>() }
    val expandedTreeRoots = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(highlightedPid) {
        if (highlightedPid != null) {
            delay(2400L)
            highlightedPid = null
        }
    }

    var commentPage by threadState.commentPageState
    var detail by threadState.detailState
    var cachedMainPost by threadState.cachedMainPostState
    var cachedPurchaseInfo by threadState.cachedPurchaseInfoState
    var loading by remember(tid, targetPid) { mutableStateOf(threadState.detailState.value == null) }
    var commentLoading by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }

    // Interactive main-post states
    var threadLikesCount by threadState.threadLikesCountState
    var threadLiked by threadState.threadLikedState
    var threadFavorited by threadState.threadFavoritedState
    var isFollowingOp by threadState.isFollowingOpState
    var likingThread by remember { mutableStateOf(false) }
    var togglingFavorite by remember { mutableStateOf(false) }
    var togglingFollow by remember { mutableStateOf(false) }

    // Interactive dialogs
    var previewImageUrl by remember { mutableStateOf<String?>(null) }
    var showReaderSheet by remember { mutableStateOf(false) }
    var showCommentJumpDialog by remember { mutableStateOf(false) }
    var pendingPurchaseConfirm by remember { mutableStateOf<PurchaseInfo?>(null) }
    var purchasing by remember { mutableStateOf(false) }
    var purchaseErrorMsg by remember { mutableStateOf<String?>(null) }
    var pendingExternalLink by remember { mutableStateOf<Pair<String, String>?>(null) }

    // Comment CRUD dialogs
    var showReplyDialog by remember { mutableStateOf(false) }
    var replyTargetFloor by remember { mutableStateOf<PostFloor?>(null) }
    var replyText by remember { mutableStateOf("") }
    var submittingReply by remember { mutableStateOf(false) }

    var editingFloor by remember { mutableStateOf<PostFloor?>(null) }
    var editText by remember { mutableStateOf("") }
    var submittingEdit by remember { mutableStateOf(false) }

    var deletingFloor by remember { mutableStateOf<PostFloor?>(null) }
    var submittingDelete by remember { mutableStateOf(false) }

    var reportingTarget by remember { mutableStateOf<Pair<String, String>?>(null) } // (pid, displayTitle)
    var reportReason by remember { mutableStateOf("") }
    var submittingReport by remember { mutableStateOf(false) }

    val likedCommentPids = remember { mutableStateMapOf<String, Int>() }
    val tidRegex = remember { Regex("""tid=(\d+)""") }
    val fidRegex = remember { Regex("""fid=(\d+)""") }
    val uidRegex = remember { Regex("""(?:uid=|space-uid-)(\d+)""") }

    // Pressing system Back while floating comments overlay is open collapses it first.
    BackHandler(enabled = showComments && windowInfo.isExpanded) {
        showComments = false
    }

    fun loadThread(
        targetPage: Int,
        isRefresh: Boolean = false,
        commentsOnly: Boolean = false,
        scrollToPidAfterLoad: String? = null
    ) {
        scope.launch {
            when {
                isRefresh -> refreshing = true
                commentsOnly -> commentLoading = true
                else -> loading = true
            }
            error = null

            runCatching { repo.fetchThreadDetail(tid, targetPage) }
                .onSuccess { res ->
                    commentPage = res.page
                    detail = res
                    if (res.page == 1) {
                        if (res.mainPost != null) cachedMainPost = res.mainPost
                        cachedPurchaseInfo = res.purchaseInfo
                        threadLikesCount = res.likesCount
                        if (res.isLiked) threadLiked = true
                        threadFavorited = res.isFavorited
                        isFollowingOp = res.isFollowingOp
                        val hasValidBody = res.mainPost != null &&
                            (res.mainPost.blocks.isNotEmpty() || res.purchaseInfo != null || res.hasVideoPlayer)
                        if (hasValidBody) {
                            tabVm.cacheThreadMetaFromDetail(res)
                            historyStore.recordView(res)
                        }
                    }
                    if (!scrollToPidAfterLoad.isNullOrBlank()) {
                        pendingScrollPid = scrollToPidAfterLoad
                    } else if (commentsOnly) {
                        commentListState.scrollToItem(0)
                    } else if (!isRefresh) {
                        mainListState.scrollToItem(0)
                    }
                }
                .onFailure {
                    if (detail == null) error = it
                    else Toast.makeText(context, it.message ?: "加载失败", Toast.LENGTH_SHORT).show()
                }

            loading = false
            commentLoading = false
            refreshing = false
        }
    }

    LaunchedEffect(tid, targetPid) {
        if (detail != null) {
            loading = false
            val opUid = (cachedMainPost ?: detail?.mainPost)?.authorUid.orEmpty()
            if (opUid.isNotBlank() && tabVm.followedAuthorUids.containsKey(opUid)) {
                isFollowingOp = tabVm.followedAuthorUids[opUid] == true
            }
            return@LaunchedEffect
        }
        cachedMainPost = null
        cachedPurchaseInfo = null
        showComments = false
        returnAnchorStack.clear()
        highlightedPid = null
        pendingScrollPid = null
        expandedTreeRoots.clear()
        threadLiked = false
        threadFavorited = false
        isFollowingOp = false
        threadLikesCount = 0
        if (targetPid.isNotBlank()) {
            loading = true
            error = null
            runCatching { repo.fetchThreadByFindPost(tid, targetPid) }
                .onSuccess { res ->
                    commentPage = res.page
                    detail = res
                    if (res.page == 1 && res.mainPost != null) {
                        cachedMainPost = res.mainPost
                        cachedPurchaseInfo = res.purchaseInfo
                        threadLikesCount = res.likesCount
                        if (res.isLiked) threadLiked = true
                        threadFavorited = res.isFavorited
                        isFollowingOp = res.isFollowingOp
                        tabVm.cacheThreadMetaFromDetail(res)
                        historyStore.recordView(res)
                    } else {
                        // Also fetch page 1 silently so OP content stays populated behind comments
                        scope.launch {
                            runCatching { repo.fetchThreadDetail(tid, 1) }.onSuccess { p1 ->
                                if (p1.mainPost != null) cachedMainPost = p1.mainPost
                                cachedPurchaseInfo = p1.purchaseInfo
                                threadLikesCount = p1.likesCount
                                if (p1.isLiked) threadLiked = true
                                threadFavorited = p1.isFavorited
                                isFollowingOp = p1.isFollowingOp
                                tabVm.cacheThreadMetaFromDetail(p1)
                                historyStore.recordView(p1)
                            }
                        }
                    }
                    if (res.comments.any { it.pid == targetPid }) {
                        showComments = true
                        pendingScrollPid = targetPid
                    }
                    loading = false
                }
                .onFailure {
                    loadThread(1)
                }
        } else {
            loadThread(1)
        }
    }

    LaunchedEffect(shieldVerifiedTick) {
        if (shieldVerifiedTick > initialShieldTick) {
            val mp = cachedMainPost ?: detail?.mainPost
            val emptyBody = detail == null || mp == null ||
                (mp.blocks.isEmpty() && (cachedPurchaseInfo ?: detail?.purchaseInfo) == null && detail?.hasVideoPlayer != true)
            if (error != null || emptyBody) {
                loadThread(targetPage = commentPage, isRefresh = detail != null)
            }
        }
    }

    val base = settingsStore.activeBaseUrl()

    fun handleLikeThread() {
        val fh = detail?.formHash.orEmpty()
        if (fh.isBlank() || likingThread) return
        if (threadLiked) {
            Toast.makeText(context, "已点赞（论坛服务端暂不支持取消点赞）", Toast.LENGTH_SHORT).show()
            return
        }
        likingThread = true
        scope.launch {
            val res = repo.recommendThread(tid, fh)
            likingThread = false
            if (res.success) {
                threadLikesCount += 1
                threadLiked = true
            } else if (res.message.contains("已点赞")) {
                threadLiked = true
            }
            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
        }
    }

    fun handleToggleFavorite() {
        val fh = detail?.formHash.orEmpty()
        if (fh.isBlank() || togglingFavorite) return
        togglingFavorite = true
        scope.launch {
            val res = repo.toggleFavoriteThread(tid, fh, currentlyFavorited = threadFavorited)
            togglingFavorite = false
            if (res.success) {
                threadFavorited = res.isFavorited
            }
            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
        }
    }

    fun openReplyComposer(target: PostFloor? = null) {
        replyTargetFloor = target
        replyText = ""
        showReplyDialog = true
    }

    if (previewImageUrl != null) {
        ImageViewerDialog(
            imageUrl = previewImageUrl!!,
            onDismiss = { previewImageUrl = null }
        )
    }

    if (pendingPurchaseConfirm != null) {
        val info = pendingPurchaseConfirm!!
        AlertDialog(
            onDismissRequest = { if (!purchasing) pendingPurchaseConfirm = null },
            title = { Text("确认购买") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = info.confirmMessage, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "支付金额：${info.priceText}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (info.notes.isNotBlank()) {
                        Text(
                            text = info.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !purchasing,
                    onClick = {
                        pendingPurchaseConfirm = null
                        purchasing = true
                        scope.launch {
                            val result = repo.purchaseThread(info)
                            purchasing = false
                            if (result.success) {
                                detail?.let { historyStore.recordPurchase(it) }
                                Toast.makeText(context, "购买成功，正在解锁完整内容...", Toast.LENGTH_SHORT).show()
                                loadThread(targetPage = 1, isRefresh = true)
                            } else {
                                purchaseErrorMsg = result.message
                            }
                        }
                    }
                ) { Text("确认支付") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPurchaseConfirm = null }) { Text("取消") }
            }
        )
    }

    if (purchaseErrorMsg != null) {
        AlertDialog(
            onDismissRequest = { purchaseErrorMsg = null },
            title = { Text("购买提示") },
            text = { Text(purchaseErrorMsg.orEmpty()) },
            confirmButton = {
                Button(onClick = {
                    purchaseErrorMsg = null
                    loadThread(targetPage = 1, isRefresh = true)
                }) { Text("刷新帖子") }
            },
            dismissButton = {
                TextButton(onClick = { purchaseErrorMsg = null }) { Text("关闭") }
            }
        )
    }

    if (pendingExternalLink != null) {
        val (linkLabel, linkUrl) = pendingExternalLink!!
        AlertDialog(
            onDismissRequest = { pendingExternalLink = null },
            title = { Text(linkLabel.ifBlank { "外部链接" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = { Text(linkUrl, style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                Button(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(linkLabel, linkUrl))
                    Toast.makeText(context, "已复制链接", Toast.LENGTH_SHORT).show()
                    pendingExternalLink = null
                }) { Text("复制链接") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(linkUrl)))
                        }.onFailure {
                            Toast.makeText(context, "无法调用外部应用打开", Toast.LENGTH_SHORT).show()
                        }
                        pendingExternalLink = null
                    }) { Text("外部打开") }
                    TextButton(onClick = { pendingExternalLink = null }) { Text("取消") }
                }
            }
        )
    }

    // Native Reply / Quote-Reply Dialog
    if (showReplyDialog) {
        val target = replyTargetFloor
        val data = detail
        AlertDialog(
            onDismissRequest = { if (!submittingReply) showReplyDialog = false },
            title = {
                Text(
                    if (target != null) "回复 #${target.floorNumber} ${target.authorName}"
                    else "发表评论"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text("输入评论内容...") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !submittingReply && replyText.trim().isNotEmpty() && data != null,
                    onClick = {
                        val d = data ?: return@Button
                        val msg = replyText.trim()
                        submittingReply = true
                        scope.launch {
                            val res = repo.submitReply(
                                fid = d.fid,
                                tid = tid,
                                message = msg,
                                formHash = d.formHash,
                                quotePid = target?.pid,
                                page = commentPage
                            )
                            submittingReply = false
                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            if (res.success) {
                                showReplyDialog = false
                                loadThread(commentPage, commentsOnly = true)
                            }
                        }
                    }
                ) {
                    Text(if (submittingReply) "发送中..." else "发送")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !submittingReply,
                    onClick = { showReplyDialog = false }
                ) { Text("取消") }
            }
        )
    }

    // Native Edit Own Comment Dialog
    if (editingFloor != null) {
        val floor = editingFloor!!
        val data = detail
        AlertDialog(
            onDismissRequest = { if (!submittingEdit) editingFloor = null },
            title = { Text("编辑评论 (#${floor.floorNumber})") },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = !submittingEdit && editText.trim().isNotEmpty() && data != null,
                    onClick = {
                        val d = data ?: return@Button
                        submittingEdit = true
                        scope.launch {
                            val res = repo.editPost(
                                fid = d.fid,
                                tid = tid,
                                pid = floor.pid,
                                newMessage = editText.trim(),
                                formHash = d.formHash,
                                page = commentPage
                            )
                            submittingEdit = false
                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            if (res.success) {
                                editingFloor = null
                                loadThread(commentPage, commentsOnly = true)
                            }
                        }
                    }
                ) { Text(if (submittingEdit) "保存中..." else "保存") }
            },
            dismissButton = {
                TextButton(enabled = !submittingEdit, onClick = { editingFloor = null }) { Text("取消") }
            }
        )
    }

    // Native Delete Own Comment Confirmation Dialog
    if (deletingFloor != null) {
        val floor = deletingFloor!!
        val data = detail
        AlertDialog(
            onDismissRequest = { if (!submittingDelete) deletingFloor = null },
            title = { Text("删除评论") },
            text = { Text("确定删除你在 #${floor.floorNumber} 楼发表的这条评论吗？") },
            confirmButton = {
                Button(
                    enabled = !submittingDelete && data != null,
                    onClick = {
                        val d = data ?: return@Button
                        submittingDelete = true
                        scope.launch {
                            val res = repo.deletePost(
                                fid = d.fid,
                                tid = tid,
                                pid = floor.pid,
                                formHash = d.formHash,
                                page = commentPage
                            )
                            submittingDelete = false
                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            if (res.success) {
                                deletingFloor = null
                                loadThread(commentPage, commentsOnly = true)
                            }
                        }
                    }
                ) { Text(if (submittingDelete) "删除中..." else "确认删除") }
            },
            dismissButton = {
                TextButton(enabled = !submittingDelete, onClick = { deletingFloor = null }) { Text("取消") }
            }
        )
    }

    // Native Report Dialog (thread or comment)
    if (reportingTarget != null) {
        val (targetPid, targetLabel) = reportingTarget!!
        val data = detail
        AlertDialog(
            onDismissRequest = { if (!submittingReport) reportingTarget = null },
            title = { Text("举报 $targetLabel") },
            text = {
                OutlinedTextField(
                    value = reportReason,
                    onValueChange = { reportReason = it },
                    placeholder = { Text("请填写举报理由...") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = !submittingReport && reportReason.trim().isNotEmpty() && data != null,
                    onClick = {
                        val d = data ?: return@Button
                        submittingReport = true
                        scope.launch {
                            val res = repo.reportPost(
                                tid = tid,
                                pid = targetPid,
                                reason = reportReason.trim(),
                                formHash = d.formHash
                            )
                            submittingReport = false
                            reportingTarget = null
                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text(if (submittingReport) "提交中..." else "提交举报") }
            },
            dismissButton = {
                TextButton(enabled = !submittingReport, onClick = { reportingTarget = null }) { Text("取消") }
            }
        )
    }

    if (showReaderSheet) {
        ModalBottomSheet(onDismissRequest = { showReaderSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "阅读排版设置",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "正文字号：${(fontScale * 100).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = fontScale,
                    onValueChange = { settingsStore.setReaderFontScale(it) },
                    valueRange = 0.75f..1.5f,
                    steps = 14
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "配色主题",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { settingsStore.setThemeMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    val handleLinkClick: (String, String) -> Unit = { label, url ->
        val linkedTid = tidRegex.find(url)?.groupValues?.getOrNull(1)
        val linkedFid = fidRegex.find(url)?.groupValues?.getOrNull(1)
        val linkedUid = uidRegex.find(url)?.groupValues?.getOrNull(1)
        when {
            !linkedTid.isNullOrBlank() && url.contains("mod=viewthread") -> onOpenThread(linkedTid)
            !linkedFid.isNullOrBlank() && url.contains("mod=forumdisplay") -> onOpenBoard(linkedFid, label)
            !linkedUid.isNullOrBlank() && (url.contains("mod=space") || url.contains("space-uid-")) -> onOpenUser(linkedUid, label)
            url.contains("mod=tag") -> onOpenTag(ThreadTag(name = label.removePrefix("#"), url = url))
            else -> pendingExternalLink = label to url
        }
    }

    val handleSupportComment: (PostFloor) -> Unit = { floor ->
        val fh = detail?.formHash.orEmpty()
        if (likedCommentPids.containsKey(floor.pid)) {
            Toast.makeText(context, "已点赞（服务端暂不支持取消）", Toast.LENGTH_SHORT).show()
        } else if (fh.isNotBlank()) {
            scope.launch {
                val res = repo.supportPost(tid, floor.pid, fh)
                if (res.success) {
                    val prev = floor.likesCount.toIntOrNull() ?: 0
                    likedCommentPids[floor.pid] = prev + 1
                } else if (res.message.contains("已点赞")) {
                    likedCommentPids[floor.pid] = floor.likesCount.toIntOrNull() ?: 1
                }
                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val handleEditComment: (PostFloor) -> Unit = { floor ->
        editText = floor.blocks.filterIsInstance<ContentBlock.Paragraph>().joinToString("\n") { it.text }
        editingFloor = floor
    }

    val handleDeleteComment: (PostFloor) -> Unit = { floor ->
        deletingFloor = floor
    }

    val handleReportComment: (PostFloor) -> Unit = { floor ->
        reportReason = ""
        reportingTarget = floor.pid to "#${floor.floorNumber} 评论"
    }

    val handleOpenUserProfile: (String, String) -> Unit = { uid, name ->
        if (uid.isNotBlank()) {
            onOpenUser(uid, name.ifBlank { "用户主页" })
        }
    }

    val handleJumpToQuote: (PostFloor, CommentQuote) -> Unit = { fromFloor, quote ->
        val targetPid = quote.targetPid
        val mainPid = (cachedMainPost ?: detail?.mainPost)?.pid.orEmpty()
        if (targetPid.isBlank()) {
            Toast.makeText(context, "该引用不含楼层定位信息", Toast.LENGTH_SHORT).show()
        } else if (targetPid == fromFloor.pid) {
            highlightedPid = targetPid
        } else if (mainPid.isNotBlank() && targetPid == mainPid) {
            Toast.makeText(context, "该引用指向楼主 1 楼正文", Toast.LENGTH_SHORT).show()
        } else {
            val anchor = CommentJumpAnchor(
                page = commentPage,
                pid = fromFloor.pid,
                floorNumber = fromFloor.floorNumber
            )
            val currentList = detail?.comments.orEmpty()
            val targetLocal = currentList.firstOrNull { it.pid == targetPid }
            if (targetLocal != null) {
                if (returnAnchorStack.lastOrNull()?.pid != anchor.pid) {
                    returnAnchorStack.add(anchor)
                }
                if (onlyOpComments && !targetLocal.isOp) {
                    onlyOpComments = false
                }
                pendingScrollPid = targetPid
            } else {
                // Cross-page jump via Discuz findpost redirect
                if (onlyOpComments) onlyOpComments = false
                commentLoading = true
                scope.launch {
                    runCatching { repo.fetchThreadByFindPost(tid, targetPid) }
                        .onSuccess { res ->
                            if (res.comments.any { it.pid == targetPid }) {
                                if (returnAnchorStack.lastOrNull()?.pid != anchor.pid) {
                                    returnAnchorStack.add(anchor)
                                }
                                commentPage = res.page
                                detail = res
                                pendingScrollPid = targetPid
                            } else {
                                Toast.makeText(context, "原楼层可能已删除或为楼主主贴", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .onFailure {
                            Toast.makeText(context, "定位原楼层失败：${it.message ?: "网络异常"}", Toast.LENGTH_SHORT).show()
                        }
                    commentLoading = false
                }
            }
        }
    }

    val handleReturnFromJump: () -> Unit = {
        if (returnAnchorStack.isNotEmpty()) {
            val anchor = returnAnchorStack.removeAt(returnAnchorStack.lastIndex)
            if (anchor.page == commentPage) {
                val targetFloor = detail?.comments?.firstOrNull { it.pid == anchor.pid }
                if (onlyOpComments && targetFloor?.isOp != true) {
                    onlyOpComments = false
                }
                pendingScrollPid = anchor.pid
            } else {
                if (onlyOpComments) onlyOpComments = false
                loadThread(
                    targetPage = anchor.page,
                    commentsOnly = true,
                    scrollToPidAfterLoad = anchor.pid
                )
            }
        }
    }

    // Compact / Cover screen: floating ModalBottomSheet (never reflows main post)
    val currentDetail = detail
    if (showCommentJumpDialog && currentDetail != null) {
        CompactJumpToPageDialog(
            currentPage = commentPage,
            totalPages = maxOf(currentDetail.totalPages, if (currentDetail.hasNext) commentPage + 1 else commentPage),
            onDismiss = { showCommentJumpDialog = false },
            onJump = { target ->
                showCommentJumpDialog = false
                returnAnchorStack.clear()
                loadThread(target, commentsOnly = true)
            }
        )
    }

    if (showComments && !windowInfo.isExpanded && currentDetail != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showComments = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.84f)
                    .navigationBarsPadding()
            ) {
                CommentsPane(
                    data = currentDetail,
                    comments = currentDetail.comments,
                    mainPost = cachedMainPost ?: currentDetail.mainPost,
                    onlyOp = onlyOpComments,
                    onToggleOnlyOp = { onlyOpComments = !onlyOpComments },
                    treeMode = treeMode,
                    onToggleTreeMode = { treeMode = !treeMode },
                    page = commentPage,
                    loading = commentLoading,
                    fontScale = fontScale,
                    listState = commentListState,
                    likedPids = likedCommentPids,
                    highlightedPid = highlightedPid,
                    pendingScrollPid = pendingScrollPid,
                    returnAnchor = returnAnchorStack.lastOrNull(),
                    expandedTreeRoots = expandedTreeRoots,
                    onHighlightPid = { highlightedPid = it },
                    onClearPendingScroll = { pendingScrollPid = null },
                    onJumpToQuote = handleJumpToQuote,
                    onReturnFromJump = handleReturnFromJump,
                    onOpenAuthor = handleOpenUserProfile,
                    onPrevPage = {
                        returnAnchorStack.clear()
                        loadThread(commentPage - 1, commentsOnly = true)
                    },
                    onNextPage = {
                        returnAnchorStack.clear()
                        loadThread(commentPage + 1, commentsOnly = true)
                    },
                    onJumpPageClick = { showCommentJumpDialog = true },
                    onLikeComment = handleSupportComment,
                    onReplyComment = { openReplyComposer(it) },
                    onEditComment = handleEditComment,
                    onDeleteComment = handleDeleteComment,
                    onReportComment = handleReportComment,
                    onImageClick = { previewImageUrl = it },
                    onLinkClick = handleLinkClick,
                    onWriteReply = { openReplyComposer(null) },
                    onCollapse = { showComments = false }
                )
            }
        }
    }

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val topDoubleTapTracker = remember { DoubleTapTracker() }
    val scrollToTopJobHolder = remember { mutableStateOf<Job?>(null) }

    fun scrollMainToTop() {
        scrollToTopJobHolder.value?.cancel()
        scrollToTopJobHolder.value = scope.launch {
            launch {
                val startOffset = scrollBehavior.state.heightOffset
                if (startOffset != 0f) {
                    animate(initialValue = startOffset, targetValue = 0f) { value, _ ->
                        scrollBehavior.state.heightOffset = value
                    }
                }
                scrollBehavior.state.heightOffset = 0f
                scrollBehavior.state.contentOffset = 0f
            }
            mainListState.smoothScrollToTop()
            scrollBehavior.state.heightOffset = 0f
            scrollBehavior.state.contentOffset = 0f
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = if (windowInfo.isExpanded) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                modifier = Modifier.observeUnconsumedDoubleTap(
                    tracker = topDoubleTapTracker,
                    key1 = mainListState,
                    key2 = scrollBehavior,
                    onDoubleTap = ::scrollMainToTop
                ),
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (windowInfo.isExpanded) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Column {
                        Text(
                            text = detail?.boardName?.ifBlank { "帖子详情" } ?: "帖子详情",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (detail != null && (detail!!.viewsText.isNotBlank() || detail!!.totalComments > 0 || detail!!.wordCount > 0)) {
                            Text(
                                text = listOf(
                                    detail!!.viewsText,
                                    if (detail!!.totalComments > 0) "${detail!!.totalComments} 评论" else "",
                                    if (detail!!.wordCount > 0) formatWordCountShort(detail!!.wordCount) else ""
                                ).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        TonalCircleIconButton(
                            icon = Icons.Outlined.Security,
                            contentDescription = "手动过盾",
                            size = 36.dp,
                            iconSize = 18.dp,
                            onClick = {
                                onOpenShieldVerify("$base/forum.php?mod=viewthread&tid=$tid&page=$commentPage&mobile=2")
                            }
                        )
                        TonalCircleIconButton(
                            icon = Icons.Outlined.FormatSize,
                            contentDescription = "阅读设置",
                            size = 36.dp,
                            iconSize = 18.dp,
                            onClick = { showReaderSheet = true }
                        )
                        TonalCircleIconButton(
                            icon = Icons.Outlined.OpenInBrowser,
                            contentDescription = "浏览器打开",
                            size = 36.dp,
                            iconSize = 18.dp,
                            onClick = {
                                val pageSuffix = if (commentPage > 1) "&page=$commentPage" else ""
                                val threadUrl = "$base/forum.php?mod=viewthread&tid=$tid$pageSuffix"
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(threadUrl)))
                                }.onFailure {
                                    Toast.makeText(context, "无法调用外部浏览器打开", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (currentDetail != null) {
                ThreadBottomActionBar(
                    likesCount = threadLikesCount,
                    isLiked = threadLiked,
                    isFavorited = threadFavorited,
                    commentsCount = currentDetail.totalComments,
                    commentsOpen = showComments,
                    actionsEnabled = currentDetail.formHash.isNotBlank(),
                    onWriteReply = { openReplyComposer(null) },
                    onLikeClick = ::handleLikeThread,
                    onFavoriteClick = ::handleToggleFavorite,
                    onCommentsClick = { showComments = !showComments }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .observeUnconsumedDoubleTap(
                    tracker = topDoubleTapTracker,
                    key1 = mainListState,
                    key2 = scrollBehavior,
                    maxYDp = 32.dp,
                    enabled = { scrollBehavior.state.collapsedFraction >= 0.5f },
                    onDoubleTap = ::scrollMainToTop
                )
        ) {
            when {
                loading && detail == null -> LoadingView("正在加载并解密正文...")
                error != null && detail == null -> StateErrorView(
                    error = error,
                    onRetry = { loadThread(1) },
                    onOpenSettings = onOpenSettings,
                    onOpenShieldVerify = { url ->
                        onOpenShieldVerify(url.ifBlank { "$base/forum.php?mod=viewthread&tid=$tid&page=$commentPage&mobile=2" })
                    }
                )

                else -> {
                    val data = detail ?: return@Box
                    val effectiveMain = cachedMainPost ?: data.mainPost
                    val effectivePurchase = cachedPurchaseInfo ?: data.purchaseInfo

                    val opUid = effectiveMain?.authorUid.orEmpty()
                    val effectiveIsFollowingOp = if (opUid.isNotBlank() && tabVm.followedAuthorUids.containsKey(opUid)) {
                        tabVm.followedAuthorUids[opUid] == true
                    } else {
                        isFollowingOp
                    }

                    val handleFollowOp: () -> Unit = {
                        val uid = opUid
                        val fh = data.formHash
                        if (uid.isNotBlank() && !togglingFollow) {
                            togglingFollow = true
                            scope.launch {
                                val res = repo.toggleFollowAuthor(uid, fh, effectiveIsFollowingOp)
                                togglingFollow = false
                                if (res.success) {
                                    isFollowingOp = res.isFollowing
                                    tabVm.onFollowStateChanged(uid, res.isFollowing)
                                }
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }

                    val handleOpenAuthor: () -> Unit = {
                        val uid = effectiveMain?.authorUid.orEmpty()
                        if (uid.isNotBlank()) {
                            onOpenUser(uid, effectiveMain?.authorName.orEmpty().ifBlank { "作者主页" })
                        }
                    }

                    // BASE LAYER: MainPostPane ALWAYS stays fixed at full width - NEVER reflows!
                    PullToRefreshBox(
                        isRefreshing = refreshing,
                        onRefresh = { loadThread(commentPage, isRefresh = true) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MainPostPane(
                            data = data,
                            mainPost = effectiveMain,
                            purchaseInfo = effectivePurchase,
                            purchasing = purchasing,
                            fontScale = fontScale,
                            isExpanded = windowInfo.isExpanded,
                            listState = mainListState,
                            likesCount = threadLikesCount,
                            isLiked = threadLiked,
                            isFavorited = threadFavorited,
                            isFollowingOp = effectiveIsFollowingOp,
                            togglingFollow = togglingFollow,
                            commentsOpen = showComments,
                            onLikeClick = ::handleLikeThread,
                            onFavoriteClick = ::handleToggleFavorite,
                            onToggleComments = { showComments = !showComments },
                            onOpenBoard = onOpenBoard,
                            onFollowOp = handleFollowOp,
                            onOpenAuthor = handleOpenAuthor,
                            onTagClick = { tag ->
                                if (tag.url.isNotBlank()) onOpenTag(tag)
                            },
                            onImageClick = { previewImageUrl = it },
                            onLinkClick = handleLinkClick,
                            onBuyClick = { info -> pendingPurchaseConfirm = info },
                            onUnlockHint = {
                                Toast.makeText(context, "该隐藏内容需发表评论或满足权限后可见", Toast.LENGTH_SHORT).show()
                            },
                            onVideoClick = {
                                val vUrl = data.videoEmbedUrl?.takeIf { it.isNotBlank() }
                                    ?: "$base/forum.php?mod=viewthread&tid=$tid"
                                pendingExternalLink = "视频链接" to vUrl
                            },
                            onManualShield = {
                                onOpenShieldVerify("$base/forum.php?mod=viewthread&tid=$tid&page=$commentPage&mobile=2")
                            },
                            onReloadThread = {
                                loadThread(targetPage = commentPage, isRefresh = true)
                            }
                        )
                    }

                    // OVERLAY LAYER (Foldable / Wide screen): Floating right-side drawer sheet over scrim
                    if (windowInfo.isExpanded) {
                        AnimatedVisibility(
                            visible = showComments,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.28f))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { showComments = false }
                                    )
                            )
                        }

                        AnimatedVisibility(
                            visible = showComments,
                            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                shadowElevation = 18.dp,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .width(420.dp)
                                    .fillMaxHeight()
                            ) {
                                CommentsPane(
                                    data = data,
                                    comments = data.comments,
                                    mainPost = effectiveMain,
                                    onlyOp = onlyOpComments,
                                    onToggleOnlyOp = { onlyOpComments = !onlyOpComments },
                                    treeMode = treeMode,
                                    onToggleTreeMode = { treeMode = !treeMode },
                                    page = commentPage,
                                    loading = commentLoading,
                                    fontScale = fontScale,
                                    listState = commentListState,
                                    likedPids = likedCommentPids,
                                    highlightedPid = highlightedPid,
                                    pendingScrollPid = pendingScrollPid,
                                    returnAnchor = returnAnchorStack.lastOrNull(),
                                    expandedTreeRoots = expandedTreeRoots,
                                    onHighlightPid = { highlightedPid = it },
                                    onClearPendingScroll = { pendingScrollPid = null },
                                    onJumpToQuote = handleJumpToQuote,
                                    onReturnFromJump = handleReturnFromJump,
                                    onOpenAuthor = handleOpenUserProfile,
                                    onPrevPage = {
                                        returnAnchorStack.clear()
                                        loadThread(commentPage - 1, commentsOnly = true)
                                    },
                                    onNextPage = {
                                        returnAnchorStack.clear()
                                        loadThread(commentPage + 1, commentsOnly = true)
                                    },
                                    onJumpPageClick = { showCommentJumpDialog = true },
                                    onLikeComment = handleSupportComment,
                                    onReplyComment = { openReplyComposer(it) },
                                    onEditComment = handleEditComment,
                                    onDeleteComment = handleDeleteComment,
                                    onReportComment = handleReportComment,
                                    onImageClick = { previewImageUrl = it },
                                    onLinkClick = handleLinkClick,
                                    onWriteReply = { openReplyComposer(null) },
                                    onCollapse = { showComments = false }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadBottomActionBar(
    likesCount: Int,
    isLiked: Boolean,
    isFavorited: Boolean,
    commentsCount: Int,
    commentsOpen: Boolean,
    actionsEnabled: Boolean,
    onWriteReply: () -> Unit,
    onLikeClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onCommentsClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onWriteReply)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "说点什么...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                BottomBarActionItem(
                    icon = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                    label = when {
                        isLiked && likesCount > 0 -> "已赞 $likesCount"
                        isLiked -> "已赞"
                        likesCount > 0 -> likesCount.toString()
                        else -> "点赞"
                    },
                    active = isLiked,
                    enabled = actionsEnabled,
                    onClick = onLikeClick
                )

                BottomBarActionItem(
                    icon = if (isFavorited) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    label = if (isFavorited) "已收藏" else "收藏",
                    active = isFavorited,
                    enabled = actionsEnabled,
                    onClick = onFavoriteClick
                )

                BottomBarActionItem(
                    icon = if (commentsOpen) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                    label = if (commentsCount > 0) commentsCount.toString() else "评论",
                    active = commentsOpen,
                    enabled = true,
                    onClick = onCommentsClick
                )
            }
        }
    }
}

@Composable
private fun BottomBarActionItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        active -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val containerColor = if (active) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .widthIn(min = 54.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MainPostPane(
    data: ThreadDetailPage,
    mainPost: PostFloor?,
    purchaseInfo: PurchaseInfo?,
    purchasing: Boolean,
    fontScale: Float,
    isExpanded: Boolean,
    listState: LazyListState,
    likesCount: Int,
    isLiked: Boolean,
    isFavorited: Boolean,
    isFollowingOp: Boolean,
    togglingFollow: Boolean,
    commentsOpen: Boolean,
    onLikeClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onToggleComments: () -> Unit,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onFollowOp: () -> Unit,
    onOpenAuthor: () -> Unit,
    onTagClick: (ThreadTag) -> Unit,
    onImageClick: (String) -> Unit,
    onLinkClick: (label: String, url: String) -> Unit,
    onBuyClick: (PurchaseInfo) -> Unit,
    onUnlockHint: () -> Unit,
    onVideoClick: () -> Unit,
    onManualShield: () -> Unit,
    onReloadThread: () -> Unit
) {
    val bodyFontSize = (16.5f * fontScale).sp
    val bodyLineHeight = (30f * fontScale).sp
    val sideMargin = if (isExpanded) 28.dp else 18.dp

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = if (isExpanded) RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp) else RoundedCornerShape(0.dp),
            border = if (isExpanded) BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)) else null,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isExpanded) {
                        Modifier
                            .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                            .widthIn(max = 760.dp)
                    } else {
                        Modifier
                    }
                )
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = sideMargin, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "title_block") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Top category + board eyebrow strip
                        if (data.boardName.isNotBlank() || data.categoryName.isNotBlank() || data.badges.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (data.boardName.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.clickable(enabled = data.fid.isNotBlank()) {
                                            onOpenBoard(data.fid, data.boardName)
                                        }
                                    ) {
                                        Text(
                                            text = data.boardName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (data.categoryName.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = data.categoryName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                data.badges.take(3).forEach { badge ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer
                                    ) {
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        // Magazine Headline
                        Text(
                            text = data.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = (23f * fontScale.coerceAtMost(1.22f)).sp,
                                lineHeight = (33f * fontScale.coerceAtMost(1.22f)).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // Clean editorial metrics row (views · comments · exact word count · images)
                        val formattedWords = remember(data.wordCount) {
                            if (data.wordCount > 0) "正文 ${NumberFormat.getNumberInstance(Locale.US).format(data.wordCount)} 字" else ""
                        }
                        if (data.viewsText.isNotBlank() || data.totalComments > 0 || data.wordCount > 0 || data.imageCount > 0) {
                            Spacer(modifier = Modifier.height(12.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (data.viewsText.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Outlined.Visibility,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = data.viewsText,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Outlined.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${data.totalComments} 评论",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (formattedWords.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.AutoMirrored.Outlined.Article,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = formattedWords,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                if (data.imageCount > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Outlined.Image,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${data.imageCount} 图",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (data.tags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                data.tags.forEach { tag ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.clickable(enabled = tag.url.isNotBlank()) {
                                            onTagClick(tag)
                                        }
                                    ) {
                                        Text(
                                            text = "#${tag.name}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Seamless Editorial Author Byline (no boxed card-inside-card)
                if (mainPost != null) {
                    item(key = "op_bar") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(enabled = mainPost.authorUid.isNotBlank(), onClick = onOpenAuthor)
                                ) {
                                    UserAvatar(url = mainPost.authorAvatar, name = mainPost.authorName, size = 42.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = mainPost.authorName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primary
                                            ) {
                                                Text(
                                                    text = "楼主",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = listOf(mainPost.authorLevel, mainPost.timeText)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (mainPost.authorUid.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    if (isFollowingOp) {
                                        FilledTonalButton(
                                            onClick = onFollowOp,
                                            enabled = !togglingFollow,
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("已关注", style = MaterialTheme.typography.labelMedium)
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = onFollowOp,
                                            enabled = !togglingFollow,
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("关注", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                            )
                        }
                    }
                }

                if (data.hasVideoPlayer && purchaseInfo == null) {
                    item(key = "video_card") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onVideoClick)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.PlayCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "包含在线视频内容",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "点击复制视频链接或使用外部播放器打开",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                                Icon(
                                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Direct seamless editorial prose directly on paper surface (zero wasted nested padding)
                if (mainPost != null && mainPost.blocks.isNotEmpty()) {
                    item(key = "main_content_card") {
                        SelectionContainer {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                mainPost.blocks.forEach { block ->
                                    RenderContentBlock(
                                        block = block,
                                        bodyFontSize = bodyFontSize,
                                        bodyLineHeight = bodyLineHeight,
                                        fontScale = fontScale,
                                        onImageClick = onImageClick,
                                        onLinkClick = onLinkClick,
                                        onUnlockClick = {
                                            if (purchaseInfo != null) onBuyClick(purchaseInfo)
                                            else onUnlockHint()
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else if (purchaseInfo == null && !data.hasVideoPlayer) {
                    item(key = "empty_body_recovery") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "未解析到帖子正文内容",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "可能触发站点防CC/人机验证、模板切换或权限提示。点击下方「手动过盾验证」通过后将自动刷新正文。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(onClick = onManualShield) {
                                        Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("手动过盾验证")
                                    }
                                    OutlinedButton(onClick = onReloadThread) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("重新加载")
                                    }
                                }
                            }
                        }
                    }
                }

                if (purchaseInfo != null) {
                    item(key = "native_purchase_card") {
                        PurchaseCard(
                            info = purchaseInfo,
                            purchasing = purchasing,
                            onBuyClick = { onBuyClick(purchaseInfo) }
                        )
                    }
                }

                item(key = "post_end_actions") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = onLikeClick,
                                enabled = data.formHash.isNotBlank(),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                    contentDescription = null,
                                    tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isLiked && likesCount > 0 -> "已赞 $likesCount"
                                        isLiked -> "已赞"
                                        likesCount > 0 -> "点赞 $likesCount"
                                        else -> "点赞"
                                    },
                                    maxLines = 1
                                )
                            }

                            OutlinedButton(
                                onClick = onFavoriteClick,
                                enabled = data.formHash.isNotBlank(),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isFavorited) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = null,
                                    tint = if (isFavorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isFavorited) "已收藏" else "收藏",
                                    maxLines = 1
                                )
                            }

                            Button(
                                onClick = onToggleComments,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1.2f)
                            ) {
                                Icon(
                                    Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (commentsOpen) "收起评论" else "评论 (${data.totalComments})",
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

private data class CommentJumpAnchor(
    val page: Int,
    val pid: String,
    val floorNumber: Int
)

private data class CommentThreadGroup(
    val root: PostFloor,
    val replies: List<PostFloor>
)

/**
 * Groups comments into a Bilibili-style 2-level tree (root comments + nested sub-replies).
 * Replies quoting a comment on another page stay as standalone root cards with a cross-page jump box.
 */
private fun buildCommentThreadGroups(comments: List<PostFloor>): List<CommentThreadGroup> {
    if (comments.isEmpty()) return emptyList()
    val byPid = comments.associateBy { it.pid }
    val childrenMap = LinkedHashMap<String, MutableList<PostFloor>>()
    val roots = mutableListOf<PostFloor>()

    fun resolveRootPid(floor: PostFloor): String {
        var cur = floor
        val visited = HashSet<String>()
        while (visited.add(cur.pid)) {
            val parentPid = cur.quote?.targetPid.orEmpty()
            val parent = if (parentPid.isNotBlank()) byPid[parentPid] else null
            if (parent == null) return cur.pid
            cur = parent
        }
        return floor.pid
    }

    for (c in comments) {
        val rootPid = resolveRootPid(c)
        if (rootPid == c.pid) {
            roots.add(c)
        } else {
            childrenMap.getOrPut(rootPid) { mutableListOf() }.add(c)
        }
    }

    return roots.map { root ->
        CommentThreadGroup(root = root, replies = childrenMap[root.pid].orEmpty())
    }
}

@Composable
private fun CommentsPane(
    data: ThreadDetailPage,
    comments: List<PostFloor>,
    mainPost: PostFloor?,
    onlyOp: Boolean,
    onToggleOnlyOp: () -> Unit,
    treeMode: Boolean,
    onToggleTreeMode: () -> Unit,
    page: Int,
    loading: Boolean,
    fontScale: Float,
    listState: LazyListState,
    likedPids: Map<String, Int>,
    highlightedPid: String?,
    pendingScrollPid: String?,
    returnAnchor: CommentJumpAnchor?,
    expandedTreeRoots: MutableMap<String, Boolean>,
    onHighlightPid: (String) -> Unit,
    onClearPendingScroll: () -> Unit,
    onJumpToQuote: (fromFloor: PostFloor, quote: CommentQuote) -> Unit,
    onReturnFromJump: () -> Unit,
    onOpenAuthor: (uid: String, name: String) -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onJumpPageClick: () -> Unit,
    onLikeComment: (PostFloor) -> Unit,
    onReplyComment: (PostFloor) -> Unit,
    onEditComment: (PostFloor) -> Unit,
    onDeleteComment: (PostFloor) -> Unit,
    onReportComment: (PostFloor) -> Unit,
    onImageClick: (String) -> Unit,
    onLinkClick: (label: String, url: String) -> Unit,
    onWriteReply: () -> Unit,
    onCollapse: () -> Unit
) {
    val visibleComments = remember(comments, onlyOp) {
        if (onlyOp) comments.filter { it.isOp } else comments
    }
    val threadGroups = remember(visibleComments, treeMode) {
        if (treeMode) buildCommentThreadGroups(visibleComments) else emptyList()
    }
    val uidByName = remember(comments, mainPost) {
        buildMap {
            if (mainPost != null && mainPost.authorUid.isNotBlank()) {
                put(mainPost.authorName, mainPost.authorUid)
            }
            comments.forEach { c ->
                if (c.authorUid.isNotBlank()) put(c.authorName, c.authorUid)
            }
        }
    }
    val floorByPid = remember(comments) { comments.associateBy { it.pid } }
    val headerScope = rememberCoroutineScope()
    val headerDoubleTapTracker = remember { DoubleTapTracker() }

    // Scroll straight to target pid (same-page or post-findpost cross-page) and auto-expand its tree if nested
    LaunchedEffect(pendingScrollPid, visibleComments, treeMode) {
        val target = pendingScrollPid ?: return@LaunchedEffect
        var expandedNow = false
        val targetIndex = if (treeMode) {
            threadGroups.indexOfFirst { g ->
                if (g.root.pid == target) {
                    true
                } else if (g.replies.any { it.pid == target }) {
                    if (expandedTreeRoots[g.root.pid] != true) {
                        expandedTreeRoots[g.root.pid] = true
                        expandedNow = true
                    }
                    true
                } else {
                    false
                }
            }
        } else {
            visibleComments.indexOfFirst { it.pid == target }
        }
        if (targetIndex >= 0) {
            if (expandedNow) delay(16L)
            listState.animateScrollToItem(targetIndex)
            onHighlightPid(target)
        }
        onClearPendingScroll()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .observeUnconsumedDoubleTap(
                    tracker = headerDoubleTapTracker,
                    key1 = listState
                ) {
                    headerScope.launch { listState.smoothScrollToTop() }
                }
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Text(
                text = "评论",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(5.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "${data.totalComments}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            // Toggle between Bilibili Tree view and Chronological Floor view
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (treeMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onToggleTreeMode)
            ) {
                Text(
                    text = if (treeMode) "树状" else "楼层",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (treeMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (onlyOp) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onToggleOnlyOp)
            ) {
                Text(
                    text = "只看楼主",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (onlyOp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (onlyOp) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.width(2.dp))
            IconButton(onClick = onWriteReply, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.Edit, contentDescription = "写评论", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onCollapse, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "收起评论区", modifier = Modifier.size(20.dp))
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        )

        Box(modifier = Modifier.weight(1f)) {
            when {
                loading -> LoadingView("正在加载第 $page 页评论...")
                visibleComments.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Outlined.ChatBubbleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (onlyOp) "当前页没有楼主回复" else "暂无评论，快来抢沙发",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                treeMode -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 10.dp,
                            end = 10.dp,
                            top = 10.dp,
                            bottom = if (returnAnchor != null) 64.dp else 12.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = threadGroups,
                            key = { "tree_${page}_${it.root.pid}" },
                            contentType = { "comment_tree" }
                        ) { group ->
                            val root = group.root
                            val isRootLiked = likedPids.containsKey(root.pid)
                            val isRootMine = data.currentUid.isNotBlank() && root.authorUid == data.currentUid
                            val isExpanded = expandedTreeRoots[root.pid] == true
                            CommentCard(
                                floor = root,
                                displayLikes = likedPids[root.pid]?.toString() ?: root.likesCount,
                                isLiked = isRootLiked,
                                isMine = isRootMine,
                                isHighlighted = highlightedPid == root.pid,
                                fontScale = fontScale,
                                uidByName = uidByName,
                                floorByPid = floorByPid,
                                nestedReplies = group.replies,
                                nestedExpanded = isExpanded,
                                onToggleNestedExpanded = { expandedTreeRoots[root.pid] = !isExpanded },
                                currentUid = data.currentUid,
                                likedPids = likedPids,
                                highlightedPid = highlightedPid,
                                onOpenAuthor = onOpenAuthor,
                                onJumpToQuote = onJumpToQuote,
                                onLikeComment = onLikeComment,
                                onReplyComment = onReplyComment,
                                onEditComment = onEditComment,
                                onDeleteComment = onDeleteComment,
                                onReportComment = onReportComment,
                                onImageClick = onImageClick,
                                onLinkClick = onLinkClick
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 10.dp,
                            end = 10.dp,
                            top = 10.dp,
                            bottom = if (returnAnchor != null) 64.dp else 12.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = visibleComments,
                            key = { "flat_${page}_${it.pid}" },
                            contentType = { "comment_flat" }
                        ) { comment ->
                            val isCommentLiked = likedPids.containsKey(comment.pid)
                            val isMine = data.currentUid.isNotBlank() && comment.authorUid == data.currentUid
                            CommentCard(
                                floor = comment,
                                displayLikes = likedPids[comment.pid]?.toString() ?: comment.likesCount,
                                isLiked = isCommentLiked,
                                isMine = isMine,
                                isHighlighted = highlightedPid == comment.pid,
                                fontScale = fontScale,
                                uidByName = uidByName,
                                floorByPid = floorByPid,
                                nestedReplies = emptyList(),
                                nestedExpanded = false,
                                onToggleNestedExpanded = {},
                                currentUid = data.currentUid,
                                likedPids = likedPids,
                                highlightedPid = highlightedPid,
                                onOpenAuthor = onOpenAuthor,
                                onJumpToQuote = onJumpToQuote,
                                onLikeComment = onLikeComment,
                                onReplyComment = onReplyComment,
                                onEditComment = onEditComment,
                                onDeleteComment = onDeleteComment,
                                onReportComment = onReportComment,
                                onImageClick = onImageClick,
                                onLinkClick = onLinkClick
                            )
                        }
                    }
                }
            }

            // Floating Down-Arrow Return FAB at bottom-right corner of comments pane after jumping to a quote
            androidx.compose.animation.AnimatedVisibility(
                visible = returnAnchor != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 12.dp)
            ) {
                val anchor = returnAnchor
                if (anchor != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onReturnFromJump)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = "回到原回复位置",
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "回到 #${anchor.floorNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            TextButton(enabled = page > 1 && !loading, onClick = onPrevPage) { Text("上一页") }
            TextButton(
                enabled = (data.totalPages > 1 || page > 1) && !loading,
                onClick = onJumpPageClick
            ) {
                Text(
                    text = "第 $page / ${maxOf(data.totalPages, page)} 页",
                    style = MaterialTheme.typography.labelMedium
                )
            }
            TextButton(enabled = data.hasNext && !loading, onClick = onNextPage) { Text("下一页") }
        }
    }
}

@Composable
private fun CommentCard(
    floor: PostFloor,
    displayLikes: String,
    isLiked: Boolean,
    isMine: Boolean,
    isHighlighted: Boolean,
    fontScale: Float,
    uidByName: Map<String, String>,
    floorByPid: Map<String, PostFloor>,
    nestedReplies: List<PostFloor>,
    nestedExpanded: Boolean,
    onToggleNestedExpanded: () -> Unit,
    currentUid: String,
    likedPids: Map<String, Int>,
    highlightedPid: String?,
    onOpenAuthor: (uid: String, name: String) -> Unit,
    onJumpToQuote: (fromFloor: PostFloor, quote: CommentQuote) -> Unit,
    onLikeComment: (PostFloor) -> Unit,
    onReplyComment: (PostFloor) -> Unit,
    onEditComment: (PostFloor) -> Unit,
    onDeleteComment: (PostFloor) -> Unit,
    onReportComment: (PostFloor) -> Unit,
    onImageClick: (String) -> Unit,
    onLinkClick: (label: String, url: String) -> Unit
) {
    val commentFontSize = (14.5f * fontScale.coerceIn(0.85f, 1.25f)).sp
    val commentLineHeight = (22f * fontScale.coerceIn(0.85f, 1.25f)).sp
    val cardBg = if (isHighlighted) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val cardBorder = if (isHighlighted) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = cardBorder
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
            // Commenter header: clickable avatar & name -> open user homepage
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = floor.authorUid.isNotBlank()) {
                            onOpenAuthor(floor.authorUid, floor.authorName)
                        }
                ) {
                    UserAvatar(url = floor.authorAvatar, name = floor.authorName, size = 32.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = floor.authorName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (floor.isOp) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = "楼主",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (isMine) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "我",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (floor.authorLevel.isNotBlank()) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = floor.authorLevel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (floor.timeText.isNotBlank()) {
                            Text(
                                text = floor.timeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "#${floor.floorNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Clear Reply Attribution + Clickable Quote Jump Box
            if (floor.quote != null) {
                Spacer(modifier = Modifier.height(8.dp))
                val targetFloorNum = floorByPid[floor.quote.targetPid]?.floorNumber
                val quotedUid = floorByPid[floor.quote.targetPid]?.authorUid?.ifBlank { null }
                    ?: uidByName[floor.quote.authorName].orEmpty()
                QuoteJumpBox(
                    quote = floor.quote,
                    targetFloorNumber = targetFloorNum,
                    onJumpClick = { onJumpToQuote(floor, floor.quote) },
                    onQuotedAuthorClick = if (quotedUid.isNotBlank()) {
                        { onOpenAuthor(quotedUid, floor.quote.authorName) }
                    } else null
                )
            }

            if (floor.blocks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        floor.blocks.forEach { block ->
                            RenderContentBlock(
                                block = block,
                                bodyFontSize = commentFontSize,
                                bodyLineHeight = commentLineHeight,
                                fontScale = fontScale,
                                onImageClick = onImageClick,
                                onLinkClick = onLinkClick,
                                onUnlockClick = {}
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CommentMiniAction(
                    icon = Icons.AutoMirrored.Outlined.Reply,
                    label = "回复",
                    highlighted = false,
                    onClick = { onReplyComment(floor) }
                )
                if (isMine) {
                    CommentMiniAction(
                        icon = Icons.Outlined.Edit,
                        label = "编辑",
                        highlighted = false,
                        onClick = { onEditComment(floor) }
                    )
                    CommentMiniAction(
                        icon = Icons.Outlined.DeleteOutline,
                        label = "删除",
                        highlighted = false,
                        onClick = { onDeleteComment(floor) }
                    )
                } else {
                    CommentMiniAction(
                        icon = Icons.Outlined.Flag,
                        label = "举报",
                        highlighted = false,
                        onClick = { onReportComment(floor) }
                    )
                }
                CommentMiniAction(
                    icon = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                    label = displayLikes.ifBlank { if (isLiked) "已赞" else "赞" },
                    highlighted = isLiked,
                    onClick = { onLikeComment(floor) }
                )
            }

            // Bilibili-style nested sub-replies container (楼中楼)
            if (nestedReplies.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                val visibleNested = if (nestedExpanded || nestedReplies.size <= 3) {
                    nestedReplies
                } else {
                    nestedReplies.take(3)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        visibleNested.forEachIndexed { idx, child ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                            }
                            NestedReplyItem(
                                child = child,
                                rootPid = floor.pid,
                                isLiked = likedPids.containsKey(child.pid),
                                displayLikes = likedPids[child.pid]?.toString() ?: child.likesCount,
                                isMine = currentUid.isNotBlank() && child.authorUid == currentUid,
                                isHighlighted = highlightedPid == child.pid,
                                fontScale = fontScale,
                                uidByName = uidByName,
                                floorByPid = floorByPid,
                                onOpenAuthor = onOpenAuthor,
                                onJumpToQuote = onJumpToQuote,
                                onLikeClick = { onLikeComment(child) },
                                onReplyClick = { onReplyComment(child) },
                                onEditClick = { onEditComment(child) },
                                onDeleteClick = { onDeleteComment(child) },
                                onReportClick = { onReportComment(child) },
                                onImageClick = onImageClick,
                                onLinkClick = onLinkClick
                            )
                        }

                        if (nestedReplies.size > 3) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onToggleNestedExpanded)
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (nestedExpanded) {
                                        "收起部分回复"
                                    } else {
                                        "展开全部 ${nestedReplies.size} 条回复"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Icon(
                                    imageVector = if (nestedExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuoteJumpBox(
    quote: CommentQuote,
    targetFloorNumber: Int?,
    onJumpClick: () -> Unit,
    onQuotedAuthorClick: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onJumpClick)
    ) {
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "回复 ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "@${quote.authorName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .widthIn(max = 140.dp)
                                .then(
                                    if (onQuotedAuthorClick != null) {
                                        Modifier.clickable(onClick = onQuotedAuthorClick)
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                        if (targetFloorNumber != null) {
                            Text(
                                text = " #$targetFloorNumber",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        } else if (quote.timeText.isNotBlank()) {
                            Text(
                                text = " · ${quote.timeText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (quote.targetPid.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "查看原楼",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                            Icon(
                                imageVector = Icons.Outlined.NorthEast,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                if (quote.excerpt.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = quote.excerpt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun NestedReplyItem(
    child: PostFloor,
    rootPid: String,
    isLiked: Boolean,
    displayLikes: String,
    isMine: Boolean,
    isHighlighted: Boolean,
    fontScale: Float,
    uidByName: Map<String, String>,
    floorByPid: Map<String, PostFloor>,
    onOpenAuthor: (uid: String, name: String) -> Unit,
    onJumpToQuote: (fromFloor: PostFloor, quote: CommentQuote) -> Unit,
    onLikeClick: () -> Unit,
    onReplyClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onReportClick: () -> Unit,
    onImageClick: (String) -> Unit,
    onLinkClick: (label: String, url: String) -> Unit
) {
    val bodyFontSize = (13.5f * fontScale.coerceIn(0.85f, 1.2f)).sp
    val bodyLineHeight = (20.5f * fontScale.coerceIn(0.85f, 1.2f)).sp
    val quote = child.quote
    val quotedUid = quote?.let { q ->
        floorByPid[q.targetPid]?.authorUid?.ifBlank { null } ?: uidByName[q.authorName].orEmpty()
    }.orEmpty()
    val targetFloorNum = quote?.let { floorByPid[it.targetPid]?.floorNumber }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isHighlighted) {
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                        .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                        .padding(8.dp)
                } else {
                    Modifier
                }
            )
    ) {
        // Clickable avatar + "A 回复 @B" attribution + #floor
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = child.authorUid.isNotBlank()) {
                            onOpenAuthor(child.authorUid, child.authorName)
                        }
                ) {
                    UserAvatar(url = child.authorAvatar, name = child.authorName, size = 24.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = child.authorName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (quote != null) Modifier.widthIn(max = 120.dp) else Modifier
                    )
                }
                if (child.isOp) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = "楼主",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                if (quote != null) {
                    Text(
                        text = " 回复 ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "@${quote.authorName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .then(
                                if (quotedUid.isNotBlank()) {
                                    Modifier.clickable { onOpenAuthor(quotedUid, quote.authorName) }
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "#${child.floorNumber}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Compact clickable quote preview / jump chip (always shown if excerpt or targetPid exists)
        if (quote != null && (quote.excerpt.isNotBlank() || quote.targetPid.isNotBlank())) {
            Spacer(modifier = Modifier.height(5.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onJumpToQuote(child, quote) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = buildString {
                            if (targetFloorNum != null && (quote.targetPid != rootPid || quote.excerpt.isBlank())) {
                                append("#$targetFloorNum ")
                            }
                            append(quote.excerpt.ifBlank { "查看被引用原楼" })
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Outlined.NorthEast,
                        contentDescription = "跳转到原楼层",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        if (child.blocks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    child.blocks.forEach { block ->
                        RenderContentBlock(
                            block = block,
                            bodyFontSize = bodyFontSize,
                            bodyLineHeight = bodyLineHeight,
                            fontScale = fontScale,
                            onImageClick = onImageClick,
                            onLinkClick = onLinkClick,
                            onUnlockClick = {}
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (child.timeText.isNotBlank()) {
                Text(
                    text = child.timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                CommentMiniAction(
                    icon = Icons.AutoMirrored.Outlined.Reply,
                    label = "回复",
                    highlighted = false,
                    onClick = onReplyClick
                )
                if (isMine) {
                    CommentMiniAction(
                        icon = Icons.Outlined.Edit,
                        label = "编辑",
                        highlighted = false,
                        onClick = onEditClick
                    )
                    CommentMiniAction(
                        icon = Icons.Outlined.DeleteOutline,
                        label = "删除",
                        highlighted = false,
                        onClick = onDeleteClick
                    )
                } else {
                    CommentMiniAction(
                        icon = Icons.Outlined.Flag,
                        label = "举报",
                        highlighted = false,
                        onClick = onReportClick
                    )
                }
                CommentMiniAction(
                    icon = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                    label = displayLikes.ifBlank { if (isLiked) "已赞" else "赞" },
                    highlighted = isLiked,
                    onClick = onLikeClick
                )
            }
        }
    }
}

@Composable
private fun CommentMiniAction(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
}

@Composable
private fun RenderContentBlock(
    block: ContentBlock,
    bodyFontSize: androidx.compose.ui.unit.TextUnit,
    bodyLineHeight: androidx.compose.ui.unit.TextUnit,
    fontScale: Float,
    onImageClick: (String) -> Unit,
    onLinkClick: (label: String, url: String) -> Unit,
    onUnlockClick: () -> Unit
) {
    when (block) {
        is ContentBlock.Paragraph -> {
            Text(
                text = block.text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = bodyFontSize,
                    lineHeight = bodyLineHeight
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        is ContentBlock.Image -> {
            AsyncImage(
                model = block.url,
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .clickable { onImageClick(block.url) }
            )
        }

        is ContentBlock.Quote -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(10.dp)) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = block.text,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = (13f * fontScale.coerceIn(0.85f, 1.2f)).sp,
                            lineHeight = (19f * fontScale.coerceIn(0.85f, 1.2f)).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is ContentBlock.PaywallNotice -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "隐藏内容提示",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = block.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onUnlockClick) { Text("去解锁 / 购买") }
                }
            }
        }

        is ContentBlock.Link -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.clickable { onLinkClick(block.label, block.url) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(
                        Icons.Outlined.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = block.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatWordCountShort(count: Int): String {
    return if (count >= 10000) {
        String.format(Locale.US, "约%.1f万字", count / 10000.0)
    } else {
        "${count}字"
    }
}

private class DoubleTapTracker {
    private var lastUpTimeMs: Long = 0L

    fun onTap(downTimeMs: Long, upTimeMs: Long, timeoutMs: Long): Boolean {
        val delta = downTimeMs - lastUpTimeMs
        if (lastUpTimeMs > 0L && delta in 20L..timeoutMs) {
            lastUpTimeMs = 0L
            return true
        }
        lastUpTimeMs = upTimeMs
        return false
    }
}

private suspend fun LazyListState.smoothScrollToTop() {
    if (firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0) return
    if (firstVisibleItemIndex > 12) {
        scrollToItem(12)
    } else if (firstVisibleItemScrollOffset > 3500) {
        scrollToItem(firstVisibleItemIndex, 3500)
    }
    animateScrollToItem(0)
}

private fun Modifier.observeUnconsumedDoubleTap(
    tracker: DoubleTapTracker,
    key1: Any? = Unit,
    key2: Any? = Unit,
    maxYDp: Dp? = null,
    enabled: () -> Boolean = { true },
    onDoubleTap: () -> Unit
): Modifier = pointerInput(tracker, key1, key2) {
    val touchSlop = viewConfiguration.touchSlop
    val longPressTimeout = viewConfiguration.longPressTimeoutMillis
    val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis.coerceAtLeast(350L)
    val maxYPx = maxYDp?.toPx()
    awaitPointerEventScope {
        while (true) {
            val downEvent = awaitPointerEvent(PointerEventPass.Main)
            if (downEvent.changes.size != 1) continue
            val down = downEvent.changes[0]
            if (!down.changedToDown() || !enabled()) continue
            if (maxYPx != null && down.position.y > maxYPx) continue

            val downId = down.id
            val downPos = down.position
            val downTime = down.uptimeMillis
            var upTime = -1L

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                if (event.changes.any { it.id != downId && it.pressed }) break
                val change = event.changes.firstOrNull { it.id == downId } ?: break
                if (change.isConsumed || (change.position - downPos).getDistance() > touchSlop) break
                if (change.changedToUp()) {
                    if (change.uptimeMillis - downTime <= longPressTimeout) {
                        upTime = change.uptimeMillis
                    }
                    break
                }
            }

            if (upTime >= 0L && tracker.onTap(downTime, upTime, doubleTapTimeout)) {
                onDoubleTap()
            }
        }
    }
}
