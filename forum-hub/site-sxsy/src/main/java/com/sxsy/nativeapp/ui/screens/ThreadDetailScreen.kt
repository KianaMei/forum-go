package com.sxsy.nativeapp.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.core.AppThemeMode
import com.sxsy.nativeapp.core.AuthRequiredException
import com.sxsy.nativeapp.core.CloudflareChallengeException
import com.sxsy.nativeapp.data.AddToCollectionMeta
import com.sxsy.nativeapp.data.AttachPayPreview
import com.sxsy.nativeapp.data.AttachPayPreviewResult
import com.sxsy.nativeapp.data.AttachmentDownloadOutcome
import com.sxsy.nativeapp.data.AttachmentPayRequiredException
import com.sxsy.nativeapp.data.CommentQuote
import com.sxsy.nativeapp.data.ContentBlock
import com.sxsy.nativeapp.data.DownloadedAttachment
import com.sxsy.nativeapp.data.PostFloor
import com.sxsy.nativeapp.data.RewardInfo
import com.sxsy.nativeapp.data.SxsyHtmlParser
import com.sxsy.nativeapp.data.ThreadAttachment
import com.sxsy.nativeapp.data.ThreadDetailPage
import com.sxsy.nativeapp.data.ThreadTag
import com.sxsy.nativeapp.ui.components.AttachmentCard
import com.sxsy.nativeapp.ui.components.ImageViewerDialog
import com.sxsy.nativeapp.ui.components.JumpToPageDialog
import com.sxsy.nativeapp.ui.components.LoadingView
import com.sxsy.nativeapp.ui.components.ReplyComposerSheet
import com.sxsy.nativeapp.ui.components.StateErrorView
import com.sxsy.nativeapp.ui.components.TonalCircleIconButton
import com.sxsy.nativeapp.ui.components.UserAvatar
import com.sxsy.nativeapp.ui.components.saveBytesToDownloads
import com.sxsy.nativeapp.ui.components.saveStreamToDownloads
import com.sxsy.nativeapp.ui.state.MainTabViewModel
import com.sxsy.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.URLDecoder
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadDetailScreen(
    tid: String,
    targetPid: String = "",
    vm: MainTabViewModel,
    onBack: () -> Unit,
    onOpenThread: (tid: String) -> Unit,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onOpenCollection: (ctid: String, name: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenTag: (tag: ThreadTag) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCloudflare: (url: String) -> Unit
) {
    val context = LocalContext.current
    val repo = SxsyApp.instance.repository
    val settingsStore = SxsyApp.instance.settingsStore
    val historyStore = SxsyApp.instance.historyStore
    val fontScale by settingsStore.readerFontScale.collectAsState()
    val themeMode by settingsStore.themeMode.collectAsState()
    val shieldVerifiedTick by SxsyApp.instance.shieldCoordinator.verifiedTick.collectAsState()
    val initialShieldTick = remember(tid, targetPid) { shieldVerifiedTick }
    val windowInfo = rememberAdaptiveWindowInfo()
    val scope = rememberCoroutineScope()

    // Last-read page memory banner
    val initialSavedPage = remember(tid) { historyStore.getLastReadThreadPage(tid) }
    val threadState = remember(tid, targetPid) {
        vm.getThreadDetailState("$tid|$targetPid", initialSavedPage > 1)
    }
    val mainListState = threadState.mainListState
    val commentListState = threadState.commentListState

    var showComments by threadState.showCommentsState
    var onlyOpMode by threadState.onlyOpModeState
    var orderDesc by threadState.orderDescState
    var treeMode by threadState.treeModeState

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

    var currentPage by threadState.currentPageState
    var detail by threadState.detailState
    var cachedMainPost by threadState.cachedMainPostState
    var loading by remember(tid, targetPid) { mutableStateOf(threadState.detailState.value == null) }
    var commentLoading by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }

    var showResumeBanner by threadState.showResumeBannerState

    var threadFavorited by threadState.threadFavoritedState
    var togglingFavorite by remember { mutableStateOf(false) }
    var busyAttachmentAid by remember { mutableStateOf<String?>(null) }
    var purchasingThread by remember { mutableStateOf(false) }

    // Native attach-pay confirmation dialog
    var attachPayPreview by remember { mutableStateOf<AttachPayPreview?>(null) }
    var buyAllChecked by remember { mutableStateOf(false) }
    var confirmingAttachPay by remember { mutableStateOf(false) }

    // Native TXT attachment reader dialog
    var txtViewerAttachment by remember { mutableStateOf<DownloadedAttachment?>(null) }

    // Native Add-to-Collection dialog
    var showAddCollectionDialog by remember { mutableStateOf(false) }
    var addColMeta by remember { mutableStateOf<AddToCollectionMeta?>(null) }
    var addColLoading by remember { mutableStateOf(false) }
    var selectedCtid by remember { mutableStateOf("") }
    var addColReason by remember { mutableStateOf("") }
    var submittingAddCol by remember { mutableStateOf(false) }
    var quickCreateColMode by remember { mutableStateOf(false) }
    var quickColTitle by remember { mutableStateOf("") }
    var quickColDesc by remember { mutableStateOf("") }

    // External link copy dialog (zero WebView!)
    var externalLinkPrompt by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showJumpDialog by remember { mutableStateOf(false) }

    var previewImageUrl by remember { mutableStateOf<String?>(null) }
    var showReaderSheet by remember { mutableStateOf(false) }

    var showReplyDialog by remember { mutableStateOf(false) }
    var replyTargetFloor by remember { mutableStateOf<PostFloor?>(null) }
    var submittingReply by remember { mutableStateOf(false) }

    var editingFloor by remember { mutableStateOf<PostFloor?>(null) }
    var editText by remember { mutableStateOf("") }
    var submittingEdit by remember { mutableStateOf(false) }

    var deletingFloor by remember { mutableStateOf<PostFloor?>(null) }
    var submittingDelete by remember { mutableStateOf(false) }

    var reportingTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var reportReason by remember { mutableStateOf("") }
    var submittingReport by remember { mutableStateOf(false) }

    val likedCommentPids = remember { mutableStateMapOf<String, Int>() }
    val tidRegex = remember { Regex("""tid=(\d+)""") }
    val fidRegex = remember { Regex("""fid=(\d+)""") }
    val ctidRegex = remember { Regex("""ctid=(\d+)""") }
    val uidRegex = remember { Regex("""uid=(\d+)""") }
    val tagIdRegex = remember { Regex("""[?&]id=(\d+)""") }
    val tagNameRegex = remember { Regex("""[?&](?:name|tagname1)=([^&]+)""") }

    fun copyText(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "已复制: $label", Toast.LENGTH_SHORT).show()
    }

    BackHandler(enabled = showComments && windowInfo.isExpanded) {
        showComments = false
    }

    fun loadThread(
        targetPage: Int,
        isRefresh: Boolean = false,
        commentsOnly: Boolean = false,
        desc: Boolean = orderDesc,
        onlyOp: Boolean = onlyOpMode,
        scrollToPidAfterLoad: String? = null,
        bypassCache: Boolean = false,
        refreshMainPostIfNeeded: Boolean = false,
        onLoaded: ((ThreadDetailPage?) -> Unit)? = null
    ) {
        scope.launch {
            when {
                isRefresh -> refreshing = true
                commentsOnly -> commentLoading = true
                else -> loading = true
            }
            error = null

            val opUid = if (onlyOp) (cachedMainPost ?: detail?.mainPost)?.authorUid.orEmpty() else ""
            var loadedPage: ThreadDetailPage? = null
            runCatching {
                repo.fetchThreadDetail(
                    tid = tid,
                    page = targetPage,
                    orderDesc = desc,
                    onlyOpUid = opUid,
                    bypassCache = bypassCache
                )
            }
                .onSuccess { res ->
                    loadedPage = res
                    currentPage = res.page
                    detail = res
                    if (res.page == 1 && !desc && res.mainPost != null) {
                        cachedMainPost = res.mainPost
                    } else if (refreshMainPostIfNeeded) {
                        runCatching {
                            repo.fetchThreadDetail(
                                tid = tid,
                                page = 1,
                                orderDesc = false,
                                onlyOpUid = "",
                                bypassCache = true
                            )
                        }.onSuccess { p1 ->
                            if (p1.mainPost != null) cachedMainPost = p1.mainPost
                        }
                    }
                    if (!desc && !onlyOp) {
                        historyStore.recordView(res, res.page)
                    } else if (res.page == 1 && cachedMainPost != null) {
                        historyStore.recordView(res.copy(mainPost = cachedMainPost), res.page)
                    }
                    if (res.page > 1) showResumeBanner = false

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
            onLoaded?.invoke(loadedPage)
        }
    }

    LaunchedEffect(tid, targetPid) {
        if (detail != null) {
            loading = false
            return@LaunchedEffect
        }
        cachedMainPost = null
        showComments = false
        orderDesc = false
        onlyOpMode = false
        returnAnchorStack.clear()
        highlightedPid = null
        pendingScrollPid = null
        expandedTreeRoots.clear()
        threadFavorited = false
        if (targetPid.isNotBlank()) {
            loading = true
            error = null
            runCatching { repo.fetchThreadByFindPost(tid, targetPid) }
                .onSuccess { res ->
                    currentPage = res.page
                    detail = res
                    if (res.page == 1 && res.mainPost != null) {
                        cachedMainPost = res.mainPost
                        historyStore.recordView(res, res.page)
                    } else {
                        scope.launch {
                            runCatching { repo.fetchThreadDetail(tid, 1) }.onSuccess { p1 ->
                                if (p1.mainPost != null) cachedMainPost = p1.mainPost
                                historyStore.recordView(p1, 1)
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
                    loadThread(1, desc = false, onlyOp = false)
                }
        } else {
            loadThread(1, desc = false, onlyOp = false)
        }
    }

    LaunchedEffect(shieldVerifiedTick) {
        if (shieldVerifiedTick > initialShieldTick) {
            val mp = cachedMainPost ?: detail?.mainPost
            val emptyBody = detail == null || mp == null ||
                (mp.blocks.isEmpty() && mp.attachments.isEmpty() && detail?.purchaseInfo == null)
            if (error != null || emptyBody) {
                loadThread(currentPage, isRefresh = detail != null, bypassCache = true, refreshMainPostIfNeeded = true)
            }
        }
    }

    fun handleToggleOnlyOp() {
        val opUid = (cachedMainPost ?: detail?.mainPost)?.authorUid.orEmpty()
        val next = !onlyOpMode
        onlyOpMode = next
        if (next && orderDesc) orderDesc = false
        returnAnchorStack.clear()
        if (opUid.isNotBlank()) {
            loadThread(1, commentsOnly = showComments, desc = false, onlyOp = next)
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
        showReplyDialog = true
    }

    fun openAddToCollection() {
        showAddCollectionDialog = true
        addColLoading = true
        quickCreateColMode = false
        addColReason = ""
        scope.launch {
            runCatching { repo.fetchAddToCollectionMeta(tid) }
                .onSuccess { m ->
                    addColMeta = m
                    selectedCtid = m.collections.firstOrNull()?.ctid.orEmpty()
                    if (m.collections.isEmpty()) quickCreateColMode = true
                }
                .onFailure {
                    Toast.makeText(context, it.message ?: "读取我的淘专辑失败", Toast.LENGTH_SHORT).show()
                    showAddCollectionDialog = false
                }
            addColLoading = false
        }
    }

    fun findAttachmentByAid(page: ThreadDetailPage?, aid: String): ThreadAttachment? {
        if (aid.isBlank()) return null
        val floors = buildList {
            cachedMainPost?.let(::add)
            page?.mainPost?.let(::add)
            page?.comments?.let(::addAll)
        }
        return floors.asSequence()
            .flatMap { it.attachments.asSequence() }
            .firstOrNull { it.aid == aid && !it.isPaid && it.downloadUrl.isNotBlank() }
    }

    fun patchAttachmentUnlocked(aid: String, downloadUrl: String) {
        if (downloadUrl.isBlank() || aid.isBlank()) return
        fun updateList(list: List<ThreadAttachment>): List<ThreadAttachment> = list.map { item ->
            if (item.aid == aid) item.copy(isPaid = false, downloadUrl = downloadUrl) else item
        }
        cachedMainPost = cachedMainPost?.let { it.copy(attachments = updateList(it.attachments)) }
        detail = detail?.let { d ->
            d.copy(
                mainPost = d.mainPost?.let { it.copy(attachments = updateList(it.attachments)) },
                comments = d.comments.map { it.copy(attachments = updateList(it.attachments)) }
            )
        }
    }

    fun handleDownloadAttachment(att: ThreadAttachment) {
        val url = att.downloadUrl
        if (url.isBlank()) {
            Toast.makeText(context, "暂无可用附件下载地址，请刷新帖子重试", Toast.LENGTH_SHORT).show()
            return
        }
        if (busyAttachmentAid != null) {
            Toast.makeText(context, "正在处理其他附件，请稍候", Toast.LENGTH_SHORT).show()
            return
        }
        busyAttachmentAid = att.uiKey
        scope.launch {
            runCatching {
                repo.downloadAttachment(
                    url = url,
                    fallbackName = att.filename,
                    tid = tid,
                    saveBinary = { resolvedName, mimeType, body ->
                        saveStreamToDownloads(context, resolvedName, mimeType, body.byteStream())
                    }
                )
            }
                .onSuccess { outcome ->
                    busyAttachmentAid = null
                    when (outcome) {
                        is AttachmentDownloadOutcome.TextContent -> {
                            txtViewerAttachment = outcome.attachment
                        }
                        is AttachmentDownloadOutcome.SavedFile -> {
                            Toast.makeText(context, "已保存到 ${outcome.displayPath}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
                .onFailure { ex ->
                    busyAttachmentAid = null
                    when (ex) {
                        is CloudflareChallengeException -> onOpenCloudflare(ex.challengeUrl)
                        is AttachmentPayRequiredException -> {
                            Toast.makeText(context, ex.message ?: "该附件需要购买后才能下载", Toast.LENGTH_LONG).show()
                            loadThread(currentPage, isRefresh = true, bypassCache = true, refreshMainPostIfNeeded = true)
                        }
                        else -> Toast.makeText(context, ex.message ?: "附件下载失败", Toast.LENGTH_LONG).show()
                    }
                }
        }
    }

    fun handleBuyAttachment(att: ThreadAttachment) {
        if (att.aid.isBlank() && att.buyUrl.isBlank()) {
            Toast.makeText(context, "未获取到附件 ID 或购买链接，请刷新帖子重试", Toast.LENGTH_SHORT).show()
            return
        }
        if (busyAttachmentAid != null) {
            Toast.makeText(context, "正在处理其他附件，请稍候", Toast.LENGTH_SHORT).show()
            return
        }
        busyAttachmentAid = att.uiKey
        scope.launch {
            runCatching { repo.fetchAttachPayPreview(att, tid) }
                .onSuccess { result ->
                    busyAttachmentAid = null
                    when (result) {
                        is AttachPayPreviewResult.Ready -> {
                            buyAllChecked = false
                            attachPayPreview = result.preview.copy(
                                filename = result.preview.filename.ifBlank { att.filename },
                                priceText = result.preview.priceText.ifBlank { att.priceText }
                            )
                        }
                        is AttachPayPreviewResult.AlreadyUnlocked -> {
                            Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                            if (result.downloadUrl.isNotBlank() && att.aid.isNotBlank()) {
                                patchAttachmentUnlocked(att.aid, result.downloadUrl)
                            }
                            loadThread(
                                targetPage = currentPage,
                                isRefresh = true,
                                bypassCache = true,
                                refreshMainPostIfNeeded = true
                            ) { refreshed ->
                                val unlocked = findAttachmentByAid(refreshed, att.aid)
                                val targetUrl = result.downloadUrl.ifBlank { unlocked?.downloadUrl.orEmpty() }
                                if (targetUrl.isNotBlank()) {
                                    handleDownloadAttachment(
                                        (unlocked ?: att).copy(isPaid = false, downloadUrl = targetUrl)
                                    )
                                }
                            }
                        }
                        is AttachPayPreviewResult.Failed -> {
                            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
                .onFailure { ex ->
                    busyAttachmentAid = null
                    when (ex) {
                        is CloudflareChallengeException -> onOpenCloudflare(ex.challengeUrl)
                        is AuthRequiredException -> Toast.makeText(context, ex.message ?: "请先登录", Toast.LENGTH_LONG).show()
                        else -> Toast.makeText(context, ex.message ?: "读取购买信息失败", Toast.LENGTH_LONG).show()
                    }
                }
        }
    }

    val handleLinkClick: (String, String) -> Unit = { label, url ->
        when {
            url.contains("mod=viewthread") && !url.contains("from=album") -> {
                val linkedTid = tidRegex.find(url)?.groupValues?.getOrNull(1)
                if (!linkedTid.isNullOrBlank()) onOpenThread(linkedTid)
                else externalLinkPrompt = label to url
            }

            url.contains("mod=forumdisplay") -> {
                val linkedFid = fidRegex.find(url)?.groupValues?.getOrNull(1)
                if (!linkedFid.isNullOrBlank()) onOpenBoard(linkedFid, label)
                else externalLinkPrompt = label to url
            }

            url.contains("mod=collection") && url.contains("ctid=") -> {
                val linkedCtid = ctidRegex.find(url)?.groupValues?.getOrNull(1)
                if (!linkedCtid.isNullOrBlank()) onOpenCollection(linkedCtid, label)
                else externalLinkPrompt = label to url
            }

            url.contains("mod=space") && url.contains("uid=") -> {
                val linkedUid = uidRegex.find(url)?.groupValues?.getOrNull(1)
                if (!linkedUid.isNullOrBlank()) onOpenUser(linkedUid, label)
                else externalLinkPrompt = label to url
            }

            url.contains("mod=tag") -> {
                val tId = tagIdRegex.find(url)?.groupValues?.getOrNull(1).orEmpty()
                val rawName = tagNameRegex.find(url)?.groupValues?.getOrNull(1).orEmpty()
                val decoded = runCatching { URLDecoder.decode(rawName, "UTF-8") }.getOrDefault(label)
                onOpenTag(ThreadTag(name = decoded.ifBlank { label }, url = url, tagId = tId))
            }

            url.contains("action=attachpay", ignoreCase = true) && !url.contains("viewattachpayments", ignoreCase = true) -> {
                val aid = SxsyHtmlParser.extractNumericAid(url)
                handleBuyAttachment(
                    ThreadAttachment(
                        aid = aid,
                        filename = label.ifBlank { if (aid.isNotBlank()) "附件 #$aid" else "付费附件" },
                        isPaid = true,
                        buyUrl = url
                    )
                )
            }

            url.contains("mod=attachment", ignoreCase = true) ||
                url.contains("attachment.php", ignoreCase = true) ||
                url.contains("autodl=1", ignoreCase = true) -> {
                val aid = SxsyHtmlParser.extractNumericAid(url)
                handleDownloadAttachment(
                    ThreadAttachment(
                        aid = aid,
                        filename = label.ifBlank { "附件" },
                        isPaid = false,
                        downloadUrl = url
                    )
                )
            }

            else -> {
                externalLinkPrompt = label to url
            }
        }
    }

    if (previewImageUrl != null) {
        ImageViewerDialog(
            imageUrl = previewImageUrl!!,
            onDismiss = { previewImageUrl = null }
        )
    }

    if (externalLinkPrompt != null) {
        val (lbl, url) = externalLinkPrompt!!
        AlertDialog(
            onDismissRequest = { externalLinkPrompt = null },
            title = { Text(lbl.ifBlank { "站外链接" }, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                SelectionContainer {
                    Text(url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(onClick = {
                    copyText("链接", url)
                    externalLinkPrompt = null
                }) { Text("复制链接") }
            },
            dismissButton = {
                TextButton(onClick = { externalLinkPrompt = null }) { Text("关闭") }
            }
        )
    }

    if (showJumpDialog && detail != null) {
        JumpToPageDialog(
            currentPage = currentPage,
            totalPages = detail!!.totalPages,
            onDismiss = { showJumpDialog = false },
            onJump = { p ->
                showJumpDialog = false
                returnAnchorStack.clear()
                loadThread(p, commentsOnly = showComments)
            }
        )
    }

    // Native Paid Attachment Confirmation Dialog
    if (attachPayPreview != null) {
        val pv = attachPayPreview!!
        AlertDialog(
            onDismissRequest = { if (!confirmingAttachPay) attachPayPreview = null },
            title = { Text("确认原生购买附件") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(pv.filename.ifBlank { "附件 #${pv.aid}" }, style = MaterialTheme.typography.titleSmall)
                    if (pv.author.isNotBlank()) {
                        Text("作者：${pv.author}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (pv.priceText.isNotBlank()) {
                        Text("价格：${pv.priceText}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                    if (pv.balanceAfterText.isNotBlank()) {
                        Text("购买后余额：${pv.balanceAfterText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (pv.allowBuyAll) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { buyAllChecked = !buyAllChecked }
                        ) {
                            Checkbox(checked = buyAllChecked, onCheckedChange = { buyAllChecked = it })
                            Text("同时购买本帖全部付费附件", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !confirmingAttachPay,
                    onClick = {
                        val buyAllNow = buyAllChecked
                        confirmingAttachPay = true
                        scope.launch {
                            runCatching {
                                repo.purchaseAttachment(
                                    preview = pv,
                                    tid = tid,
                                    fallbackFormHash = detail?.formHash.orEmpty(),
                                    buyAll = buyAllNow
                                )
                            }.onSuccess { res ->
                                var effectiveSuccess = res.success
                                var effectiveDirectUrl = res.directDownloadUrl
                                var effectiveMsg = res.message
                                var verifiedPage: ThreadDetailPage? = null

                                if (!effectiveSuccess && res.needsVerify) {
                                    verifiedPage = runCatching {
                                        repo.fetchThreadDetail(
                                            tid = tid,
                                            page = currentPage,
                                            orderDesc = orderDesc,
                                            onlyOpUid = if (onlyOpMode) (cachedMainPost ?: detail?.mainPost)?.authorUid.orEmpty() else "",
                                            bypassCache = true
                                        )
                                    }.getOrNull()
                                    val unlockedNow = findAttachmentByAid(verifiedPage, pv.aid)
                                    if (unlockedNow != null) {
                                        effectiveSuccess = true
                                        effectiveDirectUrl = unlockedNow.downloadUrl
                                        effectiveMsg = "附件购买成功，已解锁"
                                    }
                                }

                                confirmingAttachPay = false
                                if (effectiveSuccess) {
                                    attachPayPreview = null
                                    detail?.let { historyStore.recordPurchase(it) }
                                    if (effectiveDirectUrl.isNotBlank() && pv.aid.isNotBlank()) {
                                        patchAttachmentUnlocked(pv.aid, effectiveDirectUrl)
                                    }
                                    val notice = if (buyAllNow) {
                                        "$effectiveMsg，正在刷新全部附件..."
                                    } else {
                                        "$effectiveMsg，正在刷新并准备下载..."
                                    }
                                    Toast.makeText(context, notice, Toast.LENGTH_SHORT).show()
                                    loadThread(
                                        targetPage = currentPage,
                                        isRefresh = true,
                                        bypassCache = true,
                                        refreshMainPostIfNeeded = true
                                    ) { refreshed ->
                                        if (!buyAllNow) {
                                            val unlocked = findAttachmentByAid(refreshed ?: verifiedPage, pv.aid)
                                            val targetUrl = unlocked?.downloadUrl.orEmpty().ifBlank { effectiveDirectUrl }
                                            if (targetUrl.isNotBlank()) {
                                                handleDownloadAttachment(
                                                    (unlocked ?: ThreadAttachment(
                                                        aid = pv.aid,
                                                        filename = pv.filename.ifBlank { "附件 #${pv.aid}" },
                                                        isPaid = false,
                                                        downloadUrl = targetUrl
                                                    )).copy(isPaid = false, downloadUrl = targetUrl)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Toast.makeText(context, effectiveMsg, Toast.LENGTH_LONG).show()
                                }
                            }.onFailure { ex ->
                                confirmingAttachPay = false
                                when (ex) {
                                    is CloudflareChallengeException -> {
                                        attachPayPreview = null
                                        onOpenCloudflare(ex.challengeUrl)
                                    }
                                    is AuthRequiredException -> {
                                        attachPayPreview = null
                                        Toast.makeText(context, ex.message ?: "请先登录", Toast.LENGTH_LONG).show()
                                    }
                                    else -> {
                                        Toast.makeText(context, ex.message ?: "购买请求失败", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        }
                    }
                ) {
                    Text(if (confirmingAttachPay) "购买中..." else "确认购买")
                }
            },
            dismissButton = {
                TextButton(enabled = !confirmingAttachPay, onClick = { attachPayPreview = null }) { Text("取消") }
            }
        )
    }

    // Native TXT Attachment Reader Dialog
    if (txtViewerAttachment != null) {
        val dl = txtViewerAttachment!!
        val txtScrollState = rememberScrollState()
        val txtTopTapTracker = remember { DoubleTapTracker() }
        Dialog(
            onDismissRequest = { txtViewerAttachment = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        modifier = Modifier.observeUnconsumedDoubleTap(
                            tracker = txtTopTapTracker,
                            key1 = txtScrollState
                        ) {
                            scope.launch {
                                if (txtScrollState.value > 0) {
                                    if (txtScrollState.value > 3500) {
                                        txtScrollState.scrollTo(3500)
                                    }
                                    txtScrollState.animateScrollTo(0)
                                }
                            }
                        },
                        title = {
                            Text(
                                text = dl.filename,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = { txtViewerAttachment = null }) {
                                Icon(Icons.Outlined.Close, contentDescription = "关闭")
                            }
                        },
                        actions = {
                            IconButton(onClick = { copyText(dl.filename, dl.textContent.orEmpty()) }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "复制正文")
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    val saved = saveBytesToDownloads(context, dl.filename, dl.mimeType, dl.bytes)
                                    Toast.makeText(
                                        context,
                                        if (saved) "已保存到 Downloads/Sxsy/${dl.filename}" else "保存失败",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }) {
                                Icon(Icons.Outlined.Download, contentDescription = "保存到本地")
                            }
                        }
                    )
                }
            ) { innerPad ->
                SelectionContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPad)
                            .verticalScroll(txtScrollState)
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = dl.textContent.orEmpty(),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = (16f * fontScale).sp,
                                lineHeight = (29f * fontScale).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    // Native Add-To-Collection Dialog
    if (showAddCollectionDialog) {
        AlertDialog(
            onDismissRequest = { if (!submittingAddCol) showAddCollectionDialog = false },
            title = { Text("加入我的淘专辑") },
            text = {
                when {
                    addColLoading -> {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
                        }
                    }

                    quickCreateColMode -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "先创建一个自己的淘专辑，创建后即可把本帖收入其中：",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = quickColTitle,
                                onValueChange = { quickColTitle = it },
                                singleLine = true,
                                label = { Text("专辑名称") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = quickColDesc,
                                onValueChange = { quickColDesc = it },
                                minLines = 2,
                                label = { Text("专辑简介（可选）") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (!addColMeta?.collections.isNullOrEmpty()) {
                                TextButton(onClick = { quickCreateColMode = false }) { Text("返回选择已有专辑") }
                            }
                        }
                    }

                    else -> {
                        val m = addColMeta
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            m?.collections?.forEach { opt ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { selectedCtid = opt.ctid }
                                        .padding(vertical = 4.dp)
                                ) {
                                    RadioButton(selected = selectedCtid == opt.ctid, onClick = { selectedCtid = opt.ctid })
                                    Text(opt.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OutlinedTextField(
                                value = addColReason,
                                onValueChange = { addColReason = it },
                                singleLine = true,
                                label = { Text("推荐理由（可选）") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            TextButton(onClick = { quickCreateColMode = true }) {
                                Text("+ 新建一个淘专辑")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (quickCreateColMode) {
                    Button(
                        enabled = !submittingAddCol && quickColTitle.trim().isNotEmpty(),
                        onClick = {
                            submittingAddCol = true
                            scope.launch {
                                val res = repo.createCollection(quickColTitle.trim(), quickColDesc.trim(), "")
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                if (res.success) {
                                    vm.invalidateMyCollections()
                                    quickColTitle = ""
                                    quickColDesc = ""
                                    quickCreateColMode = false
                                    runCatching { repo.fetchAddToCollectionMeta(tid) }.onSuccess {
                                        addColMeta = it
                                        selectedCtid = it.collections.firstOrNull()?.ctid.orEmpty()
                                    }
                                }
                                submittingAddCol = false
                            }
                        }
                    ) { Text(if (submittingAddCol) "创建中..." else "创建专辑") }
                } else {
                    Button(
                        enabled = !submittingAddCol && !addColLoading && selectedCtid.isNotBlank(),
                        onClick = {
                            val fh = addColMeta?.formHash.orEmpty().ifBlank { detail?.formHash.orEmpty() }
                            submittingAddCol = true
                            scope.launch {
                                val res = repo.addThreadToCollection(tid, selectedCtid, addColReason.trim(), fh)
                                submittingAddCol = false
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                if (res.success) {
                                    vm.invalidateMyCollections()
                                    showAddCollectionDialog = false
                                }
                            }
                        }
                    ) { Text(if (submittingAddCol) "加入中..." else "加入专辑") }
                }
            },
            dismissButton = {
                TextButton(enabled = !submittingAddCol, onClick = { showAddCollectionDialog = false }) { Text("取消") }
            }
        )
    }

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
                            val res = repo.editPost(d.fid, tid, floor.pid, editText.trim(), d.formHash, currentPage)
                            submittingEdit = false
                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            if (res.success) {
                                editingFloor = null
                                loadThread(currentPage, commentsOnly = true)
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
                            val res = repo.deletePost(d.fid, tid, floor.pid, d.formHash, currentPage)
                            submittingDelete = false
                            Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            if (res.success) {
                                deletingFloor = null
                                loadThread(currentPage, commentsOnly = true)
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
                            val res = repo.reportPost(tid, targetPid, reportReason.trim(), d.formHash)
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
                Text("阅读排版与配色", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(14.dp))
                Text("正文字号：${(fontScale * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = fontScale,
                    onValueChange = { settingsStore.setReaderFontScale(it) },
                    valueRange = 0.75f..1.5f,
                    steps = 14
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("配色主题", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppThemeMode.entries) { mode ->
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

    val handleSupportComment: (PostFloor) -> Unit = { floor ->
        val fh = detail?.formHash.orEmpty()
        if (likedCommentPids.containsKey(floor.pid)) {
            Toast.makeText(context, "已经支持过该楼层", Toast.LENGTH_SHORT).show()
        } else if (fh.isNotBlank()) {
            scope.launch {
                val res = repo.supportPost(tid, floor.pid, fh, support = true)
                if (res.success) {
                    val prev = floor.supportCount.toIntOrNull() ?: 0
                    likedCommentPids[floor.pid] = prev + 1
                } else if (res.message.contains("已")) {
                    likedCommentPids[floor.pid] = floor.supportCount.toIntOrNull() ?: 1
                }
                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val handleEditComment: (PostFloor) -> Unit = { floor ->
        editText = floor.blocks
            .filterIsInstance<ContentBlock.Paragraph>()
            .joinToString("\n") { SxsyHtmlParser.stripSmileyMarkers(it.text).trim() }
            .trim()
        editingFloor = floor
    }

    val handleDeleteComment: (PostFloor) -> Unit = { floor -> deletingFloor = floor }

    val handleReportComment: (PostFloor) -> Unit = { floor ->
        reportReason = ""
        reportingTarget = floor.pid to "#${floor.floorNumber} 评论"
    }

    val handleJumpToQuote: (PostFloor, CommentQuote) -> Unit = { fromFloor, quote ->
        val targetPid = quote.targetPid
        val mainPid = (cachedMainPost ?: detail?.mainPost)?.pid.orEmpty()
        if (targetPid.isBlank()) {
            val matchedLocal = detail?.comments?.firstOrNull {
                it.authorName.equals(quote.authorName, ignoreCase = true) && it.pid != fromFloor.pid
            }
            if (matchedLocal != null) {
                val anchor = CommentJumpAnchor(currentPage, fromFloor.pid, fromFloor.floorNumber)
                if (returnAnchorStack.lastOrNull()?.pid != anchor.pid) returnAnchorStack.add(anchor)
                pendingScrollPid = matchedLocal.pid
            } else {
                Toast.makeText(context, "该引用指向 ${quote.authorName}（不含楼层锚点）", Toast.LENGTH_SHORT).show()
            }
        } else if (targetPid == fromFloor.pid) {
            highlightedPid = targetPid
        } else if (mainPid.isNotBlank() && targetPid == mainPid) {
            Toast.makeText(context, "该引用指向楼主 1 楼正文", Toast.LENGTH_SHORT).show()
        } else {
            val anchor = CommentJumpAnchor(currentPage, fromFloor.pid, fromFloor.floorNumber)
            val targetLocal = detail?.comments?.firstOrNull { it.pid == targetPid }
            if (targetLocal != null) {
                if (returnAnchorStack.lastOrNull()?.pid != anchor.pid) returnAnchorStack.add(anchor)
                pendingScrollPid = targetPid
            } else {
                if (onlyOpMode) onlyOpMode = false
                commentLoading = true
                scope.launch {
                    runCatching { repo.fetchThreadByFindPost(tid, targetPid) }
                        .onSuccess { res ->
                            if (res.comments.any { it.pid == targetPid }) {
                                if (returnAnchorStack.lastOrNull()?.pid != anchor.pid) returnAnchorStack.add(anchor)
                                currentPage = res.page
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
            if (anchor.page == currentPage) {
                pendingScrollPid = anchor.pid
            } else {
                loadThread(targetPage = anchor.page, commentsOnly = true, scrollToPidAfterLoad = anchor.pid)
            }
        }
    }

    val currentDetail = detail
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
                    onlyOp = onlyOpMode,
                    onToggleOnlyOp = ::handleToggleOnlyOp,
                    orderDesc = orderDesc,
                    onToggleOrder = {
                        orderDesc = !orderDesc
                        if (orderDesc && onlyOpMode) onlyOpMode = false
                        returnAnchorStack.clear()
                        loadThread(1, commentsOnly = true, desc = orderDesc, onlyOp = onlyOpMode)
                    },
                    treeMode = treeMode,
                    onToggleTreeMode = { treeMode = !treeMode },
                    page = currentPage,
                    loading = commentLoading,
                    fontScale = fontScale,
                    busyAttachmentAid = busyAttachmentAid,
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
                    onOpenAuthor = onOpenUser,
                    onPrevPage = {
                        returnAnchorStack.clear()
                        loadThread(currentPage - 1, commentsOnly = true)
                    },
                    onNextPage = {
                        returnAnchorStack.clear()
                        loadThread(currentPage + 1, commentsOnly = true)
                    },
                    onJumpPageClick = { showJumpDialog = true },
                    onLikeComment = handleSupportComment,
                    onReplyComment = { openReplyComposer(it) },
                    onEditComment = handleEditComment,
                    onDeleteComment = handleDeleteComment,
                    onReportComment = handleReportComment,
                    onImageClick = { previewImageUrl = it },
                    onLinkClick = handleLinkClick,
                    onBuyAttachment = ::handleBuyAttachment,
                    onDownloadAttachment = ::handleDownloadAttachment,
                    onWriteReply = { openReplyComposer(null) },
                    onCollapse = { showComments = false }
                )
            }
        }
    }

    if (showReplyDialog && currentDetail != null) {
        val target = replyTargetFloor
        val quoteExcerpt = remember(target) {
            target?.blocks
                ?.filterIsInstance<ContentBlock.Paragraph>()
                ?.firstOrNull()
                ?.text
                ?.let { SxsyHtmlParser.stripSmileyMarkers(it, "[表情]") }
                ?.replace('\n', ' ')
                ?.trim()
                ?.take(90)
                .orEmpty()
        }
        ReplyComposerSheet(
            title = if (target != null) {
                "回复 ${target.floorBadge.ifBlank { "#${target.floorNumber}" }} ${target.authorName}"
            } else {
                "发表回复"
            },
            quoteAuthor = target?.authorName.orEmpty(),
            quoteExcerpt = quoteExcerpt,
            fid = currentDetail.fid,
            tid = tid,
            formHash = currentDetail.formHash,
            submitting = submittingReply,
            onDismiss = { if (!submittingReply) showReplyDialog = false },
            onSubmit = { msg, attachedAids ->
                submittingReply = true
                scope.launch {
                    val res = repo.submitReply(
                        fid = currentDetail.fid,
                        tid = tid,
                        message = msg,
                        formHash = currentDetail.formHash,
                        quotePid = target?.pid,
                        page = currentPage,
                        attachedAids = attachedAids
                    )
                    submittingReply = false
                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                    if (res.success) {
                        showReplyDialog = false
                        loadThread(currentPage, commentsOnly = showComments)
                    }
                }
            }
        )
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
                                    if (detail!!.totalComments > 0) "${detail!!.totalComments} 回复" else "",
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
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        if (detail != null) {
                            SmallToggleChip(
                                label = if (onlyOpMode) "只看楼主中" else "只看楼主",
                                active = onlyOpMode,
                                onClick = ::handleToggleOnlyOp
                            )
                        }
                        TonalCircleIconButton(
                            icon = Icons.Outlined.Security,
                            contentDescription = "手动过盾",
                            size = 36.dp,
                            iconSize = 18.dp,
                            onClick = {
                                onOpenCloudflare("${settingsStore.activeBaseUrl()}/forum.php?mod=viewthread&tid=$tid&page=$currentPage&mobile=2")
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
                                val pageSuffix = if (currentPage > 1) "&page=$currentPage" else ""
                                val threadUrl = "${settingsStore.activeBaseUrl()}/forum.php?mod=viewthread&tid=$tid$pageSuffix"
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
                    favoriteCountText = currentDetail.favoriteCountText,
                    isFavorited = threadFavorited,
                    commentsCount = currentDetail.totalComments,
                    commentsOpen = showComments,
                    actionsEnabled = currentDetail.formHash.isNotBlank(),
                    onWriteReply = { openReplyComposer(null) },
                    onFavoriteClick = ::handleToggleFavorite,
                    onCollectionClick = ::openAddToCollection,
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
                loading && detail == null -> LoadingView("正在加载正文...")
                error != null && detail == null -> StateErrorView(
                    error = error,
                    onRetry = { loadThread(1) },
                    onOpenSettings = onOpenSettings,
                    onOpenCloudflare = { url ->
                        onOpenCloudflare(url.ifBlank { "${settingsStore.activeBaseUrl()}/forum.php?mod=viewthread&tid=$tid&page=$currentPage&mobile=2" })
                    }
                )

                else -> {
                    val data = detail ?: return@Box
                    val effectiveMain = cachedMainPost ?: data.mainPost

                    PullToRefreshBox(
                        isRefreshing = refreshing,
                        onRefresh = { loadThread(currentPage, isRefresh = true) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MainPostPane(
                            data = data,
                            mainPost = effectiveMain,
                            onlyOpMode = onlyOpMode,
                            currentPage = currentPage,
                            savedResumePage = if (showResumeBanner && initialSavedPage > 1 && data.totalPages >= initialSavedPage) initialSavedPage else 0,
                            busyAttachmentAid = busyAttachmentAid,
                            purchasingThread = purchasingThread,
                            fontScale = fontScale,
                            isExpanded = windowInfo.isExpanded,
                            listState = mainListState,
                            isFavorited = threadFavorited,
                            commentsOpen = showComments,
                            onResumeSavedPage = { target ->
                                showResumeBanner = false
                                loadThread(target)
                            },
                            onDismissResume = { showResumeBanner = false },
                            onToggleOnlyOp = ::handleToggleOnlyOp,
                            onFavoriteClick = ::handleToggleFavorite,
                            onToggleComments = { showComments = !showComments },
                            onOpenBoard = onOpenBoard,
                            onOpenAuthor = {
                                val uid = effectiveMain?.authorUid.orEmpty()
                                if (uid.isNotBlank()) onOpenUser(uid, effectiveMain?.authorName.orEmpty())
                            },
                            onReportMain = {
                                reportReason = ""
                                reportingTarget = (effectiveMain?.pid.orEmpty()) to "楼主主题"
                            },
                            onTagClick = onOpenTag,
                            onImageClick = { previewImageUrl = it },
                            onLinkClick = handleLinkClick,
                            onBuyAttachment = ::handleBuyAttachment,
                            onDownloadAttachment = ::handleDownloadAttachment,
                            onUnlockPaywall = { openReplyComposer(null) },
                            onAnswerReward = { openReplyComposer(null) },
                            onBuyThread = {
                                val fh = data.purchaseInfo?.formHash.orEmpty().ifBlank { data.formHash }
                                if (fh.isBlank() || purchasingThread) return@MainPostPane
                                purchasingThread = true
                                scope.launch {
                                    val res = repo.purchaseThread(tid, fh)
                                    purchasingThread = false
                                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                    if (res.success) {
                                        historyStore.recordPurchase(data)
                                        loadThread(1, isRefresh = true)
                                    }
                                }
                            },
                            onPrevPage = { loadThread((currentPage - 1).coerceAtLeast(1)) },
                            onNextPage = { loadThread(currentPage + 1) },
                            onJumpPageClick = { showJumpDialog = true },
                            onManualShield = {
                                onOpenCloudflare("${settingsStore.activeBaseUrl()}/forum.php?mod=viewthread&tid=$tid&page=$currentPage&mobile=2")
                            },
                            onReloadThread = {
                                loadThread(currentPage, isRefresh = true, bypassCache = true, refreshMainPostIfNeeded = true)
                            }
                        )
                    }

                    if (windowInfo.isExpanded) {
                        androidx.compose.animation.AnimatedVisibility(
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

                        androidx.compose.animation.AnimatedVisibility(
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
                                    onlyOp = onlyOpMode,
                                    onToggleOnlyOp = ::handleToggleOnlyOp,
                                    orderDesc = orderDesc,
                                    onToggleOrder = {
                                        orderDesc = !orderDesc
                                        if (orderDesc && onlyOpMode) onlyOpMode = false
                                        returnAnchorStack.clear()
                                        loadThread(1, commentsOnly = true, desc = orderDesc, onlyOp = onlyOpMode)
                                    },
                                    treeMode = treeMode,
                                    onToggleTreeMode = { treeMode = !treeMode },
                                    page = currentPage,
                                    loading = commentLoading,
                                    fontScale = fontScale,
                                    busyAttachmentAid = busyAttachmentAid,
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
                                    onOpenAuthor = onOpenUser,
                                    onPrevPage = {
                                        returnAnchorStack.clear()
                                        loadThread(currentPage - 1, commentsOnly = true)
                                    },
                                    onNextPage = {
                                        returnAnchorStack.clear()
                                        loadThread(currentPage + 1, commentsOnly = true)
                                    },
                                    onJumpPageClick = { showJumpDialog = true },
                                    onLikeComment = handleSupportComment,
                                    onReplyComment = { openReplyComposer(it) },
                                    onEditComment = handleEditComment,
                                    onDeleteComment = handleDeleteComment,
                                    onReportComment = handleReportComment,
                                    onImageClick = { previewImageUrl = it },
                                    onLinkClick = handleLinkClick,
                                    onBuyAttachment = ::handleBuyAttachment,
                                    onDownloadAttachment = ::handleDownloadAttachment,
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
private fun RewardBannerCard(
    reward: RewardInfo,
    onAnswerClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (reward.isResolved) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
        },
        border = BorderStroke(
            0.75.dp,
            if (reward.isResolved) MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Icon(
                Icons.Outlined.EmojiEvents,
                contentDescription = null,
                tint = if (reward.isResolved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "悬赏求助 · ${reward.amountText}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "状态：${reward.statusText}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!reward.isResolved) {
                Button(
                    onClick = onAnswerClick,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("我来回答", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ThreadBottomActionBar(
    favoriteCountText: String,
    isFavorited: Boolean,
    commentsCount: Int,
    commentsOpen: Boolean,
    actionsEnabled: Boolean,
    onWriteReply: () -> Unit,
    onFavoriteClick: () -> Unit,
    onCollectionClick: () -> Unit,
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
                        Icon(Icons.Outlined.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "写回复...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                BottomBarActionItem(
                    icon = if (isFavorited) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    label = when {
                        isFavorited -> "已收藏"
                        favoriteCountText.isNotBlank() -> "${favoriteCountText}藏"
                        else -> "收藏"
                    },
                    active = isFavorited,
                    enabled = actionsEnabled,
                    onClick = onFavoriteClick
                )

                BottomBarActionItem(
                    icon = Icons.Outlined.CollectionsBookmark,
                    label = "淘帖",
                    active = false,
                    enabled = true,
                    onClick = onCollectionClick
                )

                BottomBarActionItem(
                    icon = if (commentsOpen) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                    label = if (commentsCount > 0) commentsCount.toString() else "回复",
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
    val containerColor = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface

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
                .widthIn(min = 52.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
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
    onlyOpMode: Boolean,
    currentPage: Int,
    savedResumePage: Int,
    busyAttachmentAid: String?,
    purchasingThread: Boolean,
    fontScale: Float,
    isExpanded: Boolean,
    listState: LazyListState,
    isFavorited: Boolean,
    commentsOpen: Boolean,
    onResumeSavedPage: (Int) -> Unit,
    onDismissResume: () -> Unit,
    onToggleOnlyOp: () -> Unit,
    onFavoriteClick: () -> Unit,
    onToggleComments: () -> Unit,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onOpenAuthor: () -> Unit,
    onReportMain: () -> Unit,
    onTagClick: (ThreadTag) -> Unit,
    onImageClick: (String) -> Unit,
    onLinkClick: (label: String, url: String) -> Unit,
    onBuyAttachment: (ThreadAttachment) -> Unit,
    onDownloadAttachment: (ThreadAttachment) -> Unit,
    onUnlockPaywall: () -> Unit,
    onAnswerReward: () -> Unit,
    onBuyThread: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onJumpPageClick: () -> Unit,
    onManualShield: () -> Unit,
    onReloadThread: () -> Unit
) {
    val bodyFontSize = (16.5f * fontScale).sp
    val bodyLineHeight = (30f * fontScale).sp
    val sideMargin = if (isExpanded) 28.dp else 18.dp

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = if (isExpanded) RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp) else RoundedCornerShape(0.dp),
            border = if (isExpanded) BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)) else null,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isExpanded) Modifier.padding(top = 8.dp, start = 16.dp, end = 16.dp).widthIn(max = 760.dp)
                    else Modifier
                )
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = sideMargin, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (savedResumePage > 1 && currentPage == 1) {
                    item(key = "resume_banner") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "上次读到第 $savedResumePage 页",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onResumeSavedPage(savedResumePage) }) { Text("继续阅读") }
                                IconButton(onClick = onDismissResume, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Outlined.Close, contentDescription = "关闭", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                item(key = "title_block") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (data.boardName.isNotBlank() || data.categoryName.isNotBlank()) {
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
                                    Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                        Text(
                                            text = data.categoryName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        Text(
                            text = data.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = (22.5f * fontScale.coerceAtMost(1.22f)).sp,
                                lineHeight = (32f * fontScale.coerceAtMost(1.22f)).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        val formattedWords = remember(data.wordCount) {
                            if (data.wordCount > 0) "正文 ${NumberFormat.getNumberInstance(Locale.US).format(data.wordCount)} 字" else ""
                        }
                        if (data.viewsText.isNotBlank() || data.totalComments > 0 || data.wordCount > 0 || data.imageCount > 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (data.viewsText.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.Visibility, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(data.viewsText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.ChatBubbleOutline, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("${data.totalComments} 回复", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (formattedWords.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.AutoMirrored.Outlined.Article, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(formattedWords, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                if (data.imageCount > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.Image, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("${data.imageCount} 图", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        if (data.tags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                data.tags.forEach { tag ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.clickable { onTagClick(tag) }
                                    ) {
                                        Text(
                                            text = "#${tag.name}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (data.rewardInfo != null) {
                    item(key = "reward_banner") {
                        RewardBannerCard(reward = data.rewardInfo, onAnswerClick = onAnswerReward)
                    }
                }

                if (mainPost != null) {
                    item(key = "op_bar") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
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
                                            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primary) {
                                                Text("楼主", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                            }
                                            if (mainPost.authorGroup.isNotBlank()) {
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                                    Text(mainPost.authorGroup, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = listOf(mainPost.authorCustomStatus, mainPost.timeText)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(onClick = onReportMain) {
                                    Icon(Icons.Outlined.Flag, contentDescription = "举报主题", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        }
                    }
                }

                // Floor 1 body — virtualized per content block so 20k-word novels stay locked at 120fps!
                if (mainPost != null && (!onlyOpMode || currentPage == 1)) {
                    if (mainPost.blocks.isNotEmpty()) {
                        itemsIndexed(
                            items = mainPost.blocks,
                            key = { idx, _ -> "mb_${mainPost.pid}_$idx" },
                            contentType = { _, block -> block::class.simpleName ?: "block" }
                        ) { _, block ->
                            RenderContentBlock(
                                block = block,
                                bodyFontSize = bodyFontSize,
                                bodyLineHeight = bodyLineHeight,
                                fontScale = fontScale,
                                onImageClick = onImageClick,
                                onLinkClick = onLinkClick,
                                onUnlockClick = onUnlockPaywall
                            )
                        }
                    }

                    if (mainPost.attachments.isNotEmpty()) {
                        item(key = "attachments_section") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("帖子附件 (${mainPost.attachments.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                mainPost.attachments.forEach { att ->
                                    AttachmentCard(
                                        attachment = att,
                                        busy = busyAttachmentAid == att.uiKey,
                                        onBuyClick = { onBuyAttachment(att) },
                                        onDownloadClick = { onDownloadAttachment(att) }
                                    )
                                }
                            }
                        }
                    }
                }

                if ((!onlyOpMode || currentPage == 1) &&
                    (mainPost == null || (mainPost.blocks.isEmpty() && mainPost.attachments.isEmpty() && data.purchaseInfo == null))
                ) {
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
                                    text = "可能触发 Cloudflare/防火墙验证、登录态受限或页面模板异常。点击下方「手动过盾验证」通过后将自动刷新正文。",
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

                // Serialized novel mode (只看楼主): virtualized per chapter header + per block!
                if (onlyOpMode) {
                    item(key = "onlyop_banner") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "连载只看楼主模式 · 第 $currentPage / ${data.totalPages} 页",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onToggleOnlyOp) { Text("退出") }
                            }
                        }
                    }

                    if (data.comments.isEmpty() && currentPage > 1) {
                        item(key = "onlyop_empty") {
                            Text(
                                text = "本页没有更多楼主续更内容",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        data.comments.forEach { contFloor ->
                            item(key = "op_hdr_${currentPage}_${contFloor.pid}", contentType = "op_hdr") {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.5.dp)
                                    Text(
                                        text = "楼主续更 · ${contFloor.floorBadge.ifBlank { "#${contFloor.floorNumber}" }}${if (contFloor.timeText.isNotBlank()) " · ${contFloor.timeText}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp)
                                            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(999.dp))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                    HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.5.dp)
                                }
                            }
                            itemsIndexed(
                                items = contFloor.blocks,
                                key = { bIdx, _ -> "op_b_${currentPage}_${contFloor.pid}_$bIdx" },
                                contentType = { _, block -> block::class.simpleName ?: "block" }
                            ) { _, block ->
                                RenderContentBlock(
                                    block = block,
                                    bodyFontSize = bodyFontSize,
                                    bodyLineHeight = bodyLineHeight,
                                    fontScale = fontScale,
                                    onImageClick = onImageClick,
                                    onLinkClick = onLinkClick,
                                    onUnlockClick = onUnlockPaywall
                                )
                            }
                            if (contFloor.attachments.isNotEmpty()) {
                                item(key = "op_att_${currentPage}_${contFloor.pid}", contentType = "op_att") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        contFloor.attachments.forEach { att ->
                                            AttachmentCard(
                                                attachment = att,
                                                busy = busyAttachmentAid == att.uiKey,
                                                onBuyClick = { onBuyAttachment(att) },
                                                onDownloadClick = { onDownloadAttachment(att) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (data.totalPages > 1) {
                        item(key = "onlyop_pager") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    TextButton(enabled = currentPage > 1, onClick = onPrevPage) { Text("上一页") }
                                    TextButton(onClick = onJumpPageClick) { Text("第 $currentPage / ${data.totalPages} 页 (跳页)") }
                                    TextButton(enabled = data.hasNext, onClick = onNextPage) { Text("下一页") }
                                }
                            }
                        }
                    }
                }

                if (data.purchaseInfo != null) {
                    item(key = "classic_pay_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(data.purchaseInfo.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(data.purchaseInfo.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(enabled = !purchasingThread, onClick = onBuyThread) {
                                    Text(if (purchasingThread) "购买解锁中..." else "原生购买解锁主题")
                                }
                            }
                        }
                    }
                }

                item(key = "post_end_actions") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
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
                                Text(if (isFavorited) "已收藏" else "收藏主题", maxLines = 1)
                            }

                            Button(
                                onClick = onToggleComments,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (commentsOpen) "收起评论" else "查看回复 (${data.totalComments})", maxLines = 1)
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
    orderDesc: Boolean,
    onToggleOrder: () -> Unit,
    treeMode: Boolean,
    onToggleTreeMode: () -> Unit,
    page: Int,
    loading: Boolean,
    fontScale: Float,
    busyAttachmentAid: String?,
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
    onBuyAttachment: (ThreadAttachment) -> Unit,
    onDownloadAttachment: (ThreadAttachment) -> Unit,
    onWriteReply: () -> Unit,
    onCollapse: () -> Unit
) {
    val visibleComments = remember(comments) { comments }
    val threadGroups = remember(visibleComments, treeMode) {
        if (treeMode) buildCommentThreadGroups(visibleComments) else emptyList()
    }
    val uidByName = remember(comments, mainPost) {
        buildMap {
            if (mainPost != null && mainPost.authorUid.isNotBlank()) put(mainPost.authorName, mainPost.authorUid)
            comments.forEach { c -> if (c.authorUid.isNotBlank()) put(c.authorName, c.authorUid) }
        }
    }
    val floorByPid = remember(comments) { comments.associateBy { it.pid } }
    val headerScope = rememberCoroutineScope()
    val headerDoubleTapTracker = remember { DoubleTapTracker() }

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
            Text("回复", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.width(5.dp))
            Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    text = "${data.totalComments}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            SmallToggleChip(label = if (orderDesc) "倒序" else "正序", active = orderDesc, onClick = onToggleOrder)
            Spacer(modifier = Modifier.width(5.dp))
            SmallToggleChip(label = if (treeMode) "树状" else "楼层", active = treeMode, onClick = onToggleTreeMode)
            Spacer(modifier = Modifier.width(5.dp))
            SmallToggleChip(label = "只看楼主", active = onlyOp, onClick = onToggleOnlyOp)
            Spacer(modifier = Modifier.width(2.dp))
            IconButton(onClick = onWriteReply, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Edit, contentDescription = "写回复", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onCollapse, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "收起评论区", modifier = Modifier.size(19.dp))
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

        Box(modifier = Modifier.weight(1f)) {
            when {
                loading -> LoadingView("正在加载第 $page 页回复...")
                visibleComments.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (onlyOp) "该帖当前页没有更多楼主楼层" else "暂无回复，快来抢沙发",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                treeMode -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = if (returnAnchor != null) 64.dp else 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(threadGroups, key = { "tree_${page}_${it.root.pid}" }) { group ->
                            val root = group.root
                            val isRootLiked = likedPids.containsKey(root.pid)
                            val isRootMine = data.currentUid.isNotBlank() && root.authorUid == data.currentUid
                            val isExpanded = expandedTreeRoots[root.pid] == true
                            CommentCard(
                                floor = root,
                                displayLikes = likedPids[root.pid]?.toString() ?: root.supportCount,
                                isLiked = isRootLiked,
                                isMine = isRootMine,
                                isHighlighted = highlightedPid == root.pid,
                                fontScale = fontScale,
                                busyAttachmentAid = busyAttachmentAid,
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
                                onLinkClick = onLinkClick,
                                onBuyAttachment = onBuyAttachment,
                                onDownloadAttachment = onDownloadAttachment
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = if (returnAnchor != null) 64.dp else 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(visibleComments, key = { "flat_${page}_${it.pid}" }) { comment ->
                            val isCommentLiked = likedPids.containsKey(comment.pid)
                            val isMine = data.currentUid.isNotBlank() && comment.authorUid == data.currentUid
                            CommentCard(
                                floor = comment,
                                displayLikes = likedPids[comment.pid]?.toString() ?: comment.supportCount,
                                isLiked = isCommentLiked,
                                isMine = isMine,
                                isHighlighted = highlightedPid == comment.pid,
                                fontScale = fontScale,
                                busyAttachmentAid = busyAttachmentAid,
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
                                onLinkClick = onLinkClick,
                                onBuyAttachment = onBuyAttachment,
                                onDownloadAttachment = onDownloadAttachment
                            )
                        }
                    }
                }
            }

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
                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "回到原位", modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("回到 #${anchor.floorNumber}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            TextButton(enabled = page > 1 && !loading, onClick = onPrevPage) { Text("上一页") }
            TextButton(enabled = data.totalPages > 1 && !loading, onClick = onJumpPageClick) {
                Text("第 $page / ${data.totalPages} 页${if (data.totalPages > 1) " ▾" else ""}")
            }
            TextButton(enabled = data.hasNext && !loading, onClick = onNextPage) { Text("下一页") }
        }
    }
}

@Composable
private fun SmallToggleChip(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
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
    busyAttachmentAid: String?,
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
    onLinkClick: (label: String, url: String) -> Unit,
    onBuyAttachment: (ThreadAttachment) -> Unit,
    onDownloadAttachment: (ThreadAttachment) -> Unit
) {
    val commentFontSize = (14.5f * fontScale.coerceIn(0.85f, 1.25f)).sp
    val commentLineHeight = (22f * fontScale.coerceIn(0.85f, 1.25f)).sp
    val cardBg = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow
    val cardBorder = if (isHighlighted) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = cardBorder
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = floor.authorUid.isNotBlank()) { onOpenAuthor(floor.authorUid, floor.authorName) }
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
                                Surface(shape = RoundedCornerShape(5.dp), color = MaterialTheme.colorScheme.primary) {
                                    Text("楼主", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                }
                            }
                            if (isMine) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Surface(shape = RoundedCornerShape(5.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                    Text("我", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                }
                            }
                            if (floor.authorGroup.isNotBlank()) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(floor.authorGroup, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                        if (floor.timeText.isNotBlank()) {
                            Text(floor.timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = floor.floorBadge.ifBlank { "#${floor.floorNumber}" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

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

            if (floor.attachments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    floor.attachments.forEach { att ->
                        AttachmentCard(
                            attachment = att,
                            busy = busyAttachmentAid == att.uiKey,
                            onBuyClick = { onBuyAttachment(att) },
                            onDownloadClick = { onDownloadAttachment(att) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CommentMiniAction(Icons.AutoMirrored.Outlined.Reply, "回复", false) { onReplyComment(floor) }
                if (isMine) {
                    CommentMiniAction(Icons.Outlined.Edit, "编辑", false) { onEditComment(floor) }
                    CommentMiniAction(Icons.Outlined.DeleteOutline, "删除", false) { onDeleteComment(floor) }
                } else {
                    CommentMiniAction(Icons.Outlined.Flag, "举报", false) { onReportComment(floor) }
                }
                CommentMiniAction(
                    icon = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                    label = displayLikes.ifBlank { if (isLiked) "已赞" else "支持" },
                    highlighted = isLiked,
                    onClick = { onLikeComment(floor) }
                )
            }

            if (nestedReplies.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                val visibleNested = if (nestedExpanded || nestedReplies.size <= 3) nestedReplies else nestedReplies.take(3)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(10.dp)) {
                        visibleNested.forEachIndexed { idx, child ->
                            if (idx > 0) {
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                            NestedReplyItem(
                                child = child,
                                isLiked = likedPids.containsKey(child.pid),
                                displayLikes = likedPids[child.pid]?.toString() ?: child.supportCount,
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
                                    text = if (nestedExpanded) "收起部分回复" else "展开全部 ${nestedReplies.size} 条回复",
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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Text("回复 ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "@${quote.authorName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .widthIn(max = 140.dp)
                                .then(if (onQuotedAuthorClick != null) Modifier.clickable(onClick = onQuotedAuthorClick) else Modifier)
                        )
                        if (targetFloorNumber != null) {
                            Text(" #$targetFloorNumber", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (quote.timeText.isNotBlank()) {
                            Text(" · ${quote.timeText}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (quote.targetPid.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("查看原楼", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                            Icon(Icons.Outlined.NorthEast, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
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
                } else Modifier
            )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = child.authorUid.isNotBlank()) { onOpenAuthor(child.authorUid, child.authorName) }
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
                if (quote != null) {
                    Text(" 回复 ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "@${quote.authorName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .then(if (quotedUid.isNotBlank()) Modifier.clickable { onOpenAuthor(quotedUid, quote.authorName) } else Modifier)
                    )
                }
            }
            Text(child.floorBadge.ifBlank { "#${child.floorNumber}" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                    Text(
                        text = quote.excerpt.ifBlank { "查看被引用原楼" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.Outlined.NorthEast, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                }
            }
        }

        if (child.blocks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                child.blocks.forEach { block ->
                    RenderContentBlock(block, bodyFontSize, bodyLineHeight, fontScale, onImageClick, onLinkClick) {}
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = child.timeText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                CommentMiniAction(Icons.AutoMirrored.Outlined.Reply, "回复", false, onReplyClick)
                if (isMine) {
                    CommentMiniAction(Icons.Outlined.Edit, "编辑", false, onEditClick)
                    CommentMiniAction(Icons.Outlined.DeleteOutline, "删除", false, onDeleteClick)
                } else {
                    CommentMiniAction(Icons.Outlined.Flag, "举报", false, onReportClick)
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
            SelectionContainer {
                SmileyText(
                    text = block.text,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = bodyFontSize, lineHeight = bodyLineHeight),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        is ContentBlock.Image -> {
            val context = LocalContext.current
            var retryNonce by remember(block.url) { mutableIntStateOf(0) }
            val imgReq = remember(block.url, retryNonce) {
                ImageRequest.Builder(context)
                    .data(block.url)
                    .memoryCacheKey(block.url)
                    .diskCacheKey(block.url)
                    .apply {
                        if (retryNonce > 0) {
                            memoryCachePolicy(CachePolicy.DISABLED)
                            diskCachePolicy(CachePolicy.DISABLED)
                        }
                    }
                    .size(1600, 3200)
                    .precision(Precision.INEXACT)
                    .build()
            }
            SubcomposeAsyncImage(
                model = imgReq,
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                            Text("加载图片中...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                error = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            .clickable { retryNonce++ },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.BrokenImage, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Text("图片加载失败，点击重试", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                },
                success = {
                    SubcomposeAsyncImageContent(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .clickable { onImageClick(block.url) }
                    )
                },
                modifier = Modifier.fillMaxWidth()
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
                    SelectionContainer {
                        SmileyText(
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
        }

        is ContentBlock.PaywallNotice -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("隐藏 / 权限内容", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(block.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    if (block.message.contains("回复")) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = onUnlockClick) { Text("原生回复解锁") }
                    }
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
                    Icon(Icons.Outlined.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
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

@Composable
private fun SmileyText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    if (!text.contains("⟦SM:")) {
        Text(text = text, style = style, color = color, modifier = modifier)
        return
    }
    val baseSp = if (style.fontSize.isSp) style.fontSize.value else 16f
    val smallSize = (baseSp * 1.3f).coerceIn(20f, 30f).sp
    val largeSize = (baseSp * 2.2f).coerceIn(34f, 48f).sp
    val parsed = remember(text, baseSp) {
        val urlToId = linkedMapOf<String, String>()
        val annotated = buildAnnotatedString {
            var lastIdx = 0
            for (m in SxsyHtmlParser.SMILEY_MARKER_REGEX.findAll(text)) {
                if (m.range.first > lastIdx) {
                    append(text.substring(lastIdx, m.range.first))
                }
                val url = m.groupValues[1]
                val id = urlToId.getOrPut(url) { "sm_${urlToId.size}" }
                appendInlineContent(id, "[表情]")
                lastIdx = m.range.last + 1
            }
            if (lastIdx < text.length) {
                append(text.substring(lastIdx))
            }
        }
        val inlineMap = urlToId.entries.associate { (url, id) ->
            val isDefaultPack = url.contains("/smiley/default/", ignoreCase = true)
            val sz = if (isDefaultPack) smallSize else largeSize
            id to InlineTextContent(
                placeholder = Placeholder(
                    width = sz,
                    height = sz,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                )
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = "表情",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        annotated to inlineMap
    }
    Text(
        text = parsed.first,
        inlineContent = parsed.second,
        style = style,
        color = color,
        modifier = modifier
    )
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
