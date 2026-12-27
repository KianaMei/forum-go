package com.chunman.nativeapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chunman.nativeapp.ChunmanApp
import com.chunman.nativeapp.data.FollowPage
import com.chunman.nativeapp.data.ThreadTag
import com.chunman.nativeapp.ui.components.CookieImportDialog
import com.chunman.nativeapp.ui.components.LoadingView
import com.chunman.nativeapp.ui.components.LoginRequiredCard
import com.chunman.nativeapp.ui.components.StatItem
import com.chunman.nativeapp.ui.components.StateErrorView
import com.chunman.nativeapp.ui.components.ThumbnailStrip
import com.chunman.nativeapp.ui.components.UserAvatar
import com.chunman.nativeapp.ui.state.MainTabViewModel
import com.chunman.nativeapp.ui.theme.rememberAdaptiveWindowInfo
import java.util.Locale

private val TITLE_WORD_COUNT_REGEX = Regex("""字数[：:]\s*(\d+)""")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FollowScreen(
    vm: MainTabViewModel,
    onOpenThread: (tid: String) -> Unit,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    onOpenFollowUsers: (uid: String, tab: Int, name: String) -> Unit,
    onOpenTag: (tag: ThreadTag) -> Unit,
    onOpenLoginVerify: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit = {}
) {
    val cookieStore = ChunmanApp.instance.cookieStore
    val isLoggedIn by cookieStore.isLoggedIn.collectAsState()
    val windowInfo = rememberAdaptiveWindowInfo()

    var showImportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(isLoggedIn) {
        vm.ensureFollowLoaded()
    }

    if (showImportDialog) {
        CookieImportDialog(
            onDismiss = { showImportDialog = false },
            onImported = {
                showImportDialog = false
                vm.clearAuthCaches()
                vm.loadFollow()
            }
        )
    }

    if (!isLoggedIn || vm.followPage?.requiresLogin == true) {
        LoginRequiredCard(
            title = "登录后查看关注动态",
            onWebLogin = onOpenLoginVerify,
            onImportCookie = { showImportDialog = true }
        )
        return
    }

    when {
        vm.followLoading && vm.followPage == null -> LoadingView("正在加载关注动态...")
        vm.followError != null && vm.followPage == null -> StateErrorView(
            error = vm.followError,
            onRetry = { vm.loadFollow() },
            onOpenSettings = onOpenSettings,
            onOpenShieldVerify = onOpenShieldVerify
        )

        else -> {
            val page = vm.followPage ?: FollowPage(emptyList(), emptyList())
            PullToRefreshBox(
                isRefreshing = vm.followRefreshing,
                onRefresh = { vm.loadFollow(page = 1, append = false, isRefresh = true) },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(windowInfo.feedColumns),
                    state = vm.followGridState,
                    contentPadding = PaddingValues(
                        horizontal = windowInfo.horizontalPadding,
                        vertical = 8.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(windowInfo.gridSpacing),
                    verticalItemSpacing = windowInfo.gridSpacing,
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (page.authors.isNotEmpty()) {
                        item(
                            key = "authors_bar",
                            span = StaggeredGridItemSpan.FullLine,
                            contentType = "authors_strip"
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(vertical = 12.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Text(
                                            text = "已关注作者",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            val displayCount = vm.userProfile?.followingCount
                                                ?.takeIf { it.isNotBlank() && it != "0" }
                                                ?: "${page.authors.size}"
                                            Text(
                                                text = displayCount,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        TextButton(
                                            onClick = {
                                                onOpenFollowUsers(
                                                    vm.userProfile?.uid.orEmpty(),
                                                    0,
                                                    vm.userProfile?.username.orEmpty()
                                                )
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                        ) {
                                            Text("管理关注", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(page.authors, key = { it.uid }) { author ->
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .width(58.dp)
                                                    .clickable {
                                                        onOpenUser(author.uid, author.name)
                                                    }
                                            ) {
                                                UserAvatar(url = author.avatar, name = author.name, size = 46.dp)
                                                Spacer(modifier = Modifier.height(5.dp))
                                                Text(
                                                    text = author.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(
                        items = page.items,
                        key = { it.tid },
                        contentType = { "follow_item" }
                    ) { item ->
                        val boardName = item.boardName
                        val fid = item.fid
                        val categoryName = item.categoryName
                        val tags = item.tags
                        val wordCount = item.wordCount.takeIf { it > 0 }
                            ?: TITLE_WORD_COUNT_REGEX.find(item.title)?.groupValues?.getOrNull(1)?.toIntOrNull()
                            ?: 0
                        val displayViews = item.views.ifBlank { "0" }
                        val displayReplies = item.replies.ifBlank { "0" }
                        val displayLikes = item.likes.ifBlank { "0" }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenThread(item.tid) },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                        ) {
                            Column(modifier = Modifier.padding(11.dp)) {
                                // Author header + clickable board badge
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable(enabled = item.authorUid.isNotBlank()) {
                                                onOpenUser(item.authorUid, item.authorName)
                                            }
                                    ) {
                                        UserAvatar(url = item.authorAvatar, name = item.authorName, size = 28.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.authorName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.timeText.isNotBlank()) {
                                                Text(
                                                    text = item.timeText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    if (boardName.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                            modifier = Modifier.clickable(enabled = fid.isNotBlank()) {
                                                onOpenBoard(fid, boardName)
                                            }
                                        ) {
                                            Text(
                                                text = boardName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )

                                if (item.thumbnails.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(7.dp))
                                    ThumbnailStrip(images = item.thumbnails)
                                }

                                // Category + Word Count + Thread Tags
                                if (categoryName.isNotBlank() || wordCount > 0 || tags.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(7.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        if (categoryName.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(7.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = categoryName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (wordCount > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(7.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                                            ) {
                                                Text(
                                                    text = formatCompactWordCount(wordCount),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        tags.take(5).forEach { tag ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                modifier = Modifier.clickable(enabled = tag.url.isNotBlank()) {
                                                    onOpenTag(tag)
                                                }
                                            ) {
                                                Text(
                                                    text = "#${tag.name}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    StatItem(Icons.Outlined.Visibility, displayViews)
                                    StatItem(Icons.Outlined.ChatBubbleOutline, displayReplies)
                                    StatItem(Icons.Outlined.ThumbUp, displayLikes)
                                }
                            }
                        }
                    }

                    if (page.hasNext || vm.followLoadingMore) {
                        item(key = "follow_footer", span = StaggeredGridItemSpan.FullLine) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (vm.followLoadingMore) {
                                    CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
                                } else {
                                    OutlinedButton(onClick = { vm.loadFollow(page = page.page + 1, append = true) }) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("加载第 ${page.page + 1} 页")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatCompactWordCount(count: Int): String {
    return if (count >= 10000) {
        String.format(Locale.US, "%.1f万字", count / 10000.0)
    } else {
        "${count}字"
    }
}
