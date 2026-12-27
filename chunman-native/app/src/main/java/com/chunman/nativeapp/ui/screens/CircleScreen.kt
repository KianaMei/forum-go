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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.chunman.nativeapp.data.CircleItem
import com.chunman.nativeapp.ui.components.LoadingView
import com.chunman.nativeapp.ui.components.StateErrorView
import com.chunman.nativeapp.ui.state.MainTabViewModel
import com.chunman.nativeapp.ui.theme.rememberAdaptiveWindowInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CircleScreen(
    vm: MainTabViewModel,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onOpenThread: (tid: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit = {}
) {
    val windowInfo = rememberAdaptiveWindowInfo()
    val categories = vm.circleCategories

    LaunchedEffect(Unit) {
        vm.ensureCirclesLoaded()
    }

    when {
        vm.circlesLoading && categories.isEmpty() -> LoadingView("正在加载圈子...")
        vm.circlesError != null && categories.isEmpty() -> StateErrorView(
            error = vm.circlesError,
            onRetry = { vm.loadCircles() },
            onOpenSettings = onOpenSettings,
            onOpenShieldVerify = onOpenShieldVerify
        )

        windowInfo.isExpanded -> {
            val activeCategory = categories.getOrNull(vm.selectedCircleTabIdx)
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(310.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(categories) { idx, cat ->
                            FilterChip(
                                selected = vm.selectedCircleTabIdx == idx,
                                onClick = { vm.selectedCircleTabIdx = idx },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PullToRefreshBox(
                        isRefreshing = vm.circlesRefreshing,
                        onRefresh = { vm.loadCircles(isRefresh = true) },
                        modifier = Modifier.weight(1f)
                    ) {
                        LazyColumn(
                            state = vm.circleListState,
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                activeCategory?.items.orEmpty(),
                                key = { "${activeCategory?.id}_${it.fid}" }
                            ) { item ->
                                CircleRowCard(
                                    item = item,
                                    selected = item.fid == vm.selectedCircleFid,
                                    onClick = {
                                        vm.selectedCircleFid = item.fid
                                        vm.selectedCircleName = item.name
                                    }
                                )
                            }
                        }
                    }
                }

                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (vm.selectedCircleFid.isNotBlank()) {
                        ForumDisplayContent(
                            fid = vm.selectedCircleFid,
                            initialTitle = vm.selectedCircleName,
                            vm = vm,
                            showEmbeddedHeader = true,
                            onOpenThread = onOpenThread,
                            onOpenSettings = onOpenSettings,
                            onOpenShieldVerify = onOpenShieldVerify
                        )
                    } else {
                        LoadingView("请选择左侧圈子")
                    }
                }
            }
        }

        else -> {
            val activeCategory = categories.getOrNull(vm.selectedCircleTabIdx)
            Column(modifier = Modifier.fillMaxSize()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(categories) { idx, cat ->
                        FilterChip(
                            selected = vm.selectedCircleTabIdx == idx,
                            onClick = { vm.selectedCircleTabIdx = idx },
                            label = { Text(cat.name) }
                        )
                    }
                }

                PullToRefreshBox(
                    isRefreshing = vm.circlesRefreshing,
                    onRefresh = { vm.loadCircles(isRefresh = true) },
                    modifier = Modifier.weight(1f)
                ) {
                    LazyColumn(
                        state = vm.circleListState,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(activeCategory?.items.orEmpty(), key = { "${activeCategory?.id}_${it.fid}" }) { item ->
                            CircleRowCard(
                                item = item,
                                selected = false,
                                onClick = {
                                    vm.selectedCircleFid = item.fid
                                    vm.selectedCircleName = item.name
                                    onOpenBoard(item.fid, item.name)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CircleRowCard(
    item: CircleItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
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
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.name.take(1),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                if (item.iconUrl.isNotBlank()) {
                    AsyncImage(
                        model = item.iconUrl,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!selected) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
