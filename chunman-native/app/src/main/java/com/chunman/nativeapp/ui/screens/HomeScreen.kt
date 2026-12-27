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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chunman.nativeapp.data.HomeFeedTab
import com.chunman.nativeapp.ui.components.FeedPostCard
import com.chunman.nativeapp.ui.components.LoadingView
import com.chunman.nativeapp.ui.components.StateErrorView
import com.chunman.nativeapp.ui.state.HomeBucketCache
import com.chunman.nativeapp.ui.state.MainTabViewModel
import com.chunman.nativeapp.ui.theme.rememberAdaptiveWindowInfo

private data class TimeRangeOption(val key: String, val label: String)

private val TIME_RANGES = listOf(
    TimeRangeOption("all", "全部"),
    TimeRangeOption("today", "今天"),
    TimeRangeOption("week", "本周"),
    TimeRangeOption("month", "本月"),
    TimeRangeOption("half_year", "近半年"),
    TimeRangeOption("year", "近一年")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: MainTabViewModel,
    onOpenThread: (tid: String) -> Unit,
    onOpenBoard: (fid: String, name: String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShieldVerify: (url: String) -> Unit = {}
) {
    val windowInfo = rememberAdaptiveWindowInfo()
    val selectedTabIndex = vm.homeTabIndex
    val selectedTimeRange = vm.homeTimeRange
    val selectedTab = HomeFeedTab.entries[selectedTabIndex]
    val bucketKey = vm.homeBucketKey(selectedTabIndex, selectedTimeRange)
    val bucket = vm.homeBuckets[bucketKey] ?: HomeBucketCache()
    val gridState = vm.getHomeGridState(bucketKey)

    // Only fetches if this tab/filter bucket is NOT yet cached! Zero reload on tab switch.
    LaunchedEffect(bucketKey) {
        vm.ensureHomeLoaded(selectedTabIndex, selectedTimeRange)
    }

    val shouldLoadMore by remember(bucketKey, bucket.page, bucket.totalPages, vm.homeLoading, vm.homeLoadingMore) {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            selectedTab != HomeFeedTab.RECOMMEND &&
                total > 0 &&
                lastVisible >= total - 5 &&
                !vm.homeLoading &&
                !vm.homeLoadingMore &&
                bucket.page < bucket.totalPages
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            vm.loadHome(page = bucket.page + 1, append = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Flagship editorial top header (clean underline tabs + borderless pills + search pill on foldable)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (windowInfo.isExpanded) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = windowInfo.horizontalPadding, vertical = 12.dp)
                ) {
                    EditorialTabStrip(
                        selectedIndex = selectedTabIndex,
                        onSelect = { vm.homeTabIndex = it }
                    )

                    Spacer(modifier = Modifier.width(20.dp))

                    if (selectedTab != HomeFeedTab.RECOMMEND) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(TIME_RANGES, key = { it.key }) { opt ->
                                SoftPillChip(
                                    label = opt.label,
                                    selected = selectedTimeRange == opt.key,
                                    onClick = { vm.homeTimeRange = opt.key }
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    vm.loadHome(page = 1, append = false, isRefresh = true, sendFeedback = true)
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "换一批推荐",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Quick search pill on unfolded foldable header
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .width(196.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenSearch)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = "搜索",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "搜索帖子 / 作者...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = windowInfo.horizontalPadding, vertical = 4.dp)
                ) {
                    EditorialTabStrip(
                        selectedIndex = selectedTabIndex,
                        onSelect = { vm.homeTabIndex = it }
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (selectedTab == HomeFeedTab.RECOMMEND) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    vm.loadHome(page = 1, append = false, isRefresh = true, sendFeedback = true)
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "换一批",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                if (selectedTab != HomeFeedTab.RECOMMEND) {
                    LazyRow(
                        contentPadding = PaddingValues(
                            horizontal = windowInfo.horizontalPadding,
                            vertical = 6.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(TIME_RANGES, key = { it.key }) { option ->
                            SoftPillChip(
                                label = option.label,
                                selected = selectedTimeRange == option.key,
                                onClick = { vm.homeTimeRange = option.key }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            when {
                vm.homeLoading && bucket.posts.isEmpty() -> LoadingView("正在加载${selectedTab.label}...")
                vm.homeError != null && bucket.posts.isEmpty() -> StateErrorView(
                    error = vm.homeError,
                    onRetry = { vm.loadHome(page = 1, append = false) },
                    onOpenSettings = onOpenSettings,
                    onOpenShieldVerify = onOpenShieldVerify
                )

                else -> {
                    PullToRefreshBox(
                        isRefreshing = vm.homeRefreshing,
                        onRefresh = {
                            vm.loadHome(
                                page = 1,
                                append = false,
                                isRefresh = true,
                                sendFeedback = selectedTab == HomeFeedTab.RECOMMEND
                            )
                        }
                    ) {
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(windowInfo.feedColumns),
                            state = gridState,
                            contentPadding = PaddingValues(
                                horizontal = windowInfo.horizontalPadding,
                                vertical = 8.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(windowInfo.gridSpacing),
                            verticalItemSpacing = windowInfo.gridSpacing,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (!bucket.apiMessage.isNullOrBlank()) {
                                item(
                                    key = "api_msg",
                                    span = StaggeredGridItemSpan.FullLine,
                                    contentType = "banner"
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = bucket.apiMessage.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }

                            items(
                                items = bucket.posts,
                                key = { "${bucketKey}_${it.tid}" },
                                contentType = { "feed_post" }
                            ) { post ->
                                FeedPostCard(
                                    post = post,
                                    onClick = { onOpenThread(post.tid) },
                                    onBoardClick = onOpenBoard
                                )
                            }

                            item(
                                key = "footer",
                                span = StaggeredGridItemSpan.FullLine,
                                contentType = "footer"
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        selectedTab == HomeFeedTab.RECOMMEND -> {
                                            Button(
                                                shape = RoundedCornerShape(999.dp),
                                                onClick = {
                                                    vm.loadHome(
                                                        page = 1,
                                                        append = false,
                                                        isRefresh = true,
                                                        sendFeedback = true
                                                    )
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Outlined.AutoAwesome,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("换一批推荐")
                                            }
                                        }

                                        vm.homeLoadingMore -> CircularProgressIndicator(
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(24.dp)
                                        )

                                        bucket.page < bucket.totalPages -> {
                                            OutlinedButton(
                                                shape = RoundedCornerShape(999.dp),
                                                onClick = { vm.loadHome(page = bucket.page + 1, append = true) }
                                            ) {
                                                Icon(
                                                    Icons.Outlined.Refresh,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("加载下一页 (${bucket.page}/${bucket.totalPages})")
                                            }
                                        }

                                        bucket.posts.isNotEmpty() -> {
                                            Text(
                                                text = "已浏览全部内容",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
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
}

@Composable
private fun EditorialTabStrip(
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        HomeFeedTab.entries.forEachIndexed { idx, tab ->
            val selected = selectedIndex == idx
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(idx) }
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            ) {
                Text(
                    text = tab.label,
                    fontSize = if (selected) 19.sp else 15.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(if (selected) 20.dp else 0.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
private fun SoftPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
        )
    }
}
