package com.chunman.nativeapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.chunman.nativeapp.data.ForumBoard
import com.chunman.nativeapp.ui.components.LoadingView
import com.chunman.nativeapp.ui.components.StateErrorView
import com.chunman.nativeapp.ui.state.MainTabViewModel
import com.chunman.nativeapp.ui.theme.rememberAdaptiveWindowInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardsScreen(
    vm: MainTabViewModel,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onOpenThread: (tid: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit = {}
) {
    val windowInfo = rememberAdaptiveWindowInfo()
    val categories = vm.boardCategories

    LaunchedEffect(Unit) {
        vm.ensureBoardsLoaded()
    }

    when {
        vm.boardsLoading && categories.isEmpty() -> LoadingView("正在加载板块...")
        vm.boardsError != null && categories.isEmpty() -> StateErrorView(
            error = vm.boardsError,
            onRetry = { vm.loadBoards() },
            onOpenSettings = onOpenSettings,
            onOpenShieldVerify = onOpenShieldVerify
        )

        windowInfo.isExpanded -> {
            Row(modifier = Modifier.fillMaxSize()) {
                PullToRefreshBox(
                    isRefreshing = vm.boardsRefreshing,
                    onRefresh = { vm.loadBoards(isRefresh = true) },
                    modifier = Modifier
                        .width(284.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    LazyColumn(
                        state = vm.boardsListState,
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        categories.forEach { category ->
                            item(key = "cat_${category.gid}") {
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp)
                                )
                            }
                            items(category.boards, key = { "b_${it.fid}" }) { board ->
                                val isSelected = board.fid == vm.selectedBoardFid
                                BoardGridCard(
                                    board = board,
                                    selected = isSelected,
                                    onClick = {
                                        vm.selectedBoardFid = board.fid
                                        vm.selectedBoardName = board.name
                                    }
                                )
                            }
                        }
                    }
                }

                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (vm.selectedBoardFid.isNotBlank()) {
                        ForumDisplayContent(
                            fid = vm.selectedBoardFid,
                            initialTitle = vm.selectedBoardName,
                            vm = vm,
                            showEmbeddedHeader = true,
                            onOpenThread = onOpenThread,
                            onOpenSettings = onOpenSettings,
                            onOpenShieldVerify = onOpenShieldVerify
                        )
                    } else {
                        LoadingView("请选择左侧板块")
                    }
                }
            }
        }

        else -> {
            PullToRefreshBox(
                isRefreshing = vm.boardsRefreshing,
                onRefresh = { vm.loadBoards(isRefresh = true) },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    state = vm.boardsListState,
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(categories, key = { it.gid }) { category ->
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(16.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${category.boards.size} 个板块",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            category.boards.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { board ->
                                        BoardGridCard(
                                            board = board,
                                            selected = false,
                                            onClick = {
                                                vm.selectedBoardFid = board.fid
                                                vm.selectedBoardName = board.name
                                                onOpenBoard(board.fid, board.name)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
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

@Composable
private fun BoardGridCard(
    board: ForumBoard,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (selected) 1.dp else 0.5.dp,
            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(26.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = board.name.take(1),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                if (board.iconUrl.isNotBlank()) {
                    AsyncImage(
                        model = board.iconUrl,
                        contentDescription = board.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = board.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (board.totalPosts.isNotBlank()) {
                        Text(
                            text = "帖 ${board.totalPosts}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    if (board.todayPosts.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "+${board.todayPosts}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
