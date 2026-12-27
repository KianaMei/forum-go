package com.chunman.nativeapp.ui.state

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chunman.nativeapp.ChunmanApp
import com.chunman.nativeapp.ChunmanContainer
import com.chunman.nativeapp.core.ChunmanTabSnapshot
import com.chunman.nativeapp.core.ScrollPositionSnapshot
import com.chunman.nativeapp.data.CircleCategory
import com.chunman.nativeapp.data.ContentBlock
import com.chunman.nativeapp.data.FavoriteItem
import com.chunman.nativeapp.data.FeedPost
import com.chunman.nativeapp.data.FollowItem
import com.chunman.nativeapp.data.FollowPage
import com.chunman.nativeapp.data.FollowUsersPage
import com.chunman.nativeapp.data.FollowedAuthor
import com.chunman.nativeapp.data.ForumCategory
import com.chunman.nativeapp.data.FriendListPage
import com.chunman.nativeapp.data.HomeFeedTab
import com.chunman.nativeapp.data.MessageUnreadCounts
import com.chunman.nativeapp.data.NoticeItem
import com.chunman.nativeapp.data.PmItem
import com.chunman.nativeapp.data.PostFloor
import com.chunman.nativeapp.data.PurchaseInfo
import com.chunman.nativeapp.data.SearchResultItem
import com.chunman.nativeapp.data.TagThreadsPage
import com.chunman.nativeapp.data.ThreadDetailPage
import com.chunman.nativeapp.data.ThreadMeta
import com.chunman.nativeapp.data.ThreadSummary
import com.chunman.nativeapp.data.ThreadTag
import com.chunman.nativeapp.data.UserProfile
import com.chunman.nativeapp.data.UserRepliesPage
import com.chunman.nativeapp.data.UserReplyItem
import com.chunman.nativeapp.data.UserThreadItem
import com.chunman.nativeapp.data.UserThreadsPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class HomeBucketCache(
    val posts: List<FeedPost> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val apiMessage: String? = null,
    val loaded: Boolean = false
)

data class BoardThreadsCache(
    val boardName: String = "",
    val threads: List<ThreadSummary> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val loaded: Boolean = false
)

data class PersonalBucketCache(
    val items: List<FeedPost> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val loaded: Boolean = false
)

data class MyThreadsCache(
    val items: List<UserThreadItem> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val loaded: Boolean = false
)

data class MyRepliesCache(
    val items: List<UserReplyItem> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val loaded: Boolean = false
)

data class MyFavoritesCache(
    val items: List<FavoriteItem> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val formHash: String = "",
    val loaded: Boolean = false
)

/** In-memory navigation cache for UserSpaceScreen (paginated threads/replies + scroll position). */
class UserSpaceCacheState(initialProfile: UserProfile? = null) {
    val profileState = mutableStateOf(initialProfile)
    var profileLoaded by mutableStateOf(false)
    val selectedTabState = mutableIntStateOf(0)
    val threadFilterState = mutableStateOf("")
    val replyFilterState = mutableStateOf("")
    val currentThreadPageState = mutableIntStateOf(1)
    val currentReplyPageState = mutableIntStateOf(1)
    val threadPages = mutableStateMapOf<String, UserThreadsPage>()
    val replyPages = mutableStateMapOf<String, UserRepliesPage>()
    val gridState = LazyStaggeredGridState()
}

/** In-memory navigation cache for TagDetailScreen. */
class TagDetailCacheState {
    val dataState = mutableStateOf<TagThreadsPage?>(null)
    val newestFirstState = mutableStateOf(true)
    val serverTotalPagesState = mutableIntStateOf(0)
    val initializedFromSavedState = mutableStateOf(false)
    val resumedBannerState = mutableStateOf<String?>(null)
    val lastAnchorTidState = mutableStateOf("")
    val gridState = LazyStaggeredGridState()
}

/** In-memory navigation cache for SearchScreen. */
class SearchCacheState {
    val queryState = mutableStateOf("")
    val selectedFieldState = mutableStateOf("subject")
    val resultsState = mutableStateOf<List<SearchResultItem>>(emptyList())
    val pageState = mutableIntStateOf(1)
    val hasNextState = mutableStateOf(false)
    val searchedState = mutableStateOf(false)
    val gridState = LazyStaggeredGridState()
}

/** In-memory navigation cache for FollowUsersScreen. */
class FollowUsersCacheState(initialTab: Int) {
    val selectedIdxState = mutableIntStateOf(initialTab)
    val followPages = mutableStateMapOf<String, FollowUsersPage>()
    val friendPageState = mutableStateOf<FriendListPage?>(null)
    val listStates = mutableMapOf<String, LazyListState>()
    var syncedVersion: Int = -1

    fun getListState(mode: String): LazyListState =
        listStates.getOrPut(mode) { LazyListState() }
}

/** In-memory navigation cache for MessagesScreen. */
class MessagesCacheState {
    val selectedIdxState = mutableIntStateOf(0)
    val initializedUnreadState = mutableStateOf(false)
    val unreadCountsState = mutableStateOf(MessageUnreadCounts())
    val loadedCounts = mutableStateMapOf<String, Int>()
    val visitedTabKeys = mutableStateMapOf<String, Boolean>()
    val pmBuckets = mutableStateMapOf<String, List<PmItem>>()
    val noticeBuckets = mutableStateMapOf<String, List<NoticeItem>>()
    val gridStates = mutableMapOf<String, LazyStaggeredGridState>()

    fun getGridState(key: String): LazyStaggeredGridState =
        gridStates.getOrPut(key) { LazyStaggeredGridState() }

    fun clear() {
        selectedIdxState.intValue = 0
        initializedUnreadState.value = false
        unreadCountsState.value = MessageUnreadCounts()
        loadedCounts.clear()
        visitedTabKeys.clear()
        pmBuckets.clear()
        noticeBuckets.clear()
        gridStates.clear()
    }
}

/** In-memory navigation cache for ThreadDetailScreen so popping back from UserSpace/Tag restores exact scroll. */
class ThreadDetailCacheState {
    val detailState = mutableStateOf<ThreadDetailPage?>(null)
    val cachedMainPostState = mutableStateOf<PostFloor?>(null)
    val cachedPurchaseInfoState = mutableStateOf<PurchaseInfo?>(null)
    val commentPageState = mutableIntStateOf(1)
    val showCommentsState = mutableStateOf(false)
    val onlyOpCommentsState = mutableStateOf(false)
    val treeModeState = mutableStateOf(true)
    val threadLikesCountState = mutableIntStateOf(0)
    val threadLikedState = mutableStateOf(false)
    val threadFavoritedState = mutableStateOf(false)
    val isFollowingOpState = mutableStateOf(false)
    val mainListState = LazyListState()
    val commentListState = LazyListState()
}

/**
 * Activity-scoped in-memory cache + scroll-state holder for all 5 main tabs.
 * Switching tabs or navigating into a thread and popping back restores data
 * and exact pixel scroll positions instantaneously with zero redundant network requests.
 */
class MainTabViewModel(
    val container: ChunmanContainer = ChunmanApp.instance
) : ViewModel() {

    private val repo = container.repository
    private val cookieStore = container.cookieStore
    private val historyStore = container.historyStore
    private val settingsStore = container.settingsStore
    private val tabSnapshotStore = container.tabSnapshotStore

    private val initialSnapshot: ChunmanTabSnapshot? = runCatching {
        tabSnapshotStore.loadSnapshot(settingsStore.activeBaseUrl())
    }.getOrNull()

    private val restoredHomeScrolls = mutableMapOf<String, ScrollPositionSnapshot>()
    private val restoredBoardScrolls = mutableMapOf<String, ScrollPositionSnapshot>()
    private val boardTouchOrder = LinkedHashSet<String>()
    private var saveDebounceJob: Job? = null
    private var hydrating = true

    // Top-level bottom/rail tab selection (0=首页, 1=板块, 2=圈子, 3=关注, 4=我的)
    private var _selectedMainTab by mutableIntStateOf(0)
    var selectedMainTab: Int
        get() = _selectedMainTab
        set(value) {
            val clamped = value.coerceIn(0, 4)
            if (_selectedMainTab != clamped) {
                _selectedMainTab = clamped
                scheduleSnapshotSave()
            }
        }

    // Shared reactive metadata cache (tid -> boardName, categoryName, tags, wordCount, accurate stats)
    val threadMetaCache = mutableStateMapOf<String, ThreadMeta>()
    val followedAuthorUids = mutableStateMapOf<String, Boolean>()
    private val enrichSemaphore = Semaphore(12)
    private var followPrefetchStarted = false

    // --- Tab 0: Home ---
    private var _homeTabIndex by mutableIntStateOf(0)
    var homeTabIndex: Int
        get() = _homeTabIndex
        set(value) {
            val clamped = value.coerceIn(0, HomeFeedTab.entries.lastIndex)
            if (_homeTabIndex != clamped) {
                _homeTabIndex = clamped
                scheduleSnapshotSave()
            }
        }

    private var _homeTimeRange by mutableStateOf("all")
    var homeTimeRange: String
        get() = _homeTimeRange
        set(value) {
            if (_homeTimeRange != value) {
                _homeTimeRange = value
                scheduleSnapshotSave()
            }
        }

    val homeBuckets = mutableStateMapOf<String, HomeBucketCache>()
    val homeGridStates = mutableMapOf<String, LazyStaggeredGridState>()
    var homeLoading by mutableStateOf(false)
    var homeRefreshing by mutableStateOf(false)
    var homeLoadingMore by mutableStateOf(false)
    var homeError by mutableStateOf<Throwable?>(null)

    fun homeBucketKey(tabIndex: Int = homeTabIndex, timeRange: String = homeTimeRange): String {
        val tab = HomeFeedTab.entries[tabIndex]
        return if (tab == HomeFeedTab.RECOMMEND) tab.key else "${tab.key}_$timeRange"
    }

    fun getHomeGridState(key: String): LazyStaggeredGridState =
        homeGridStates.getOrPut(key) {
            val saved = restoredHomeScrolls[key]
            LazyStaggeredGridState(
                initialFirstVisibleItemIndex = saved?.index?.coerceAtLeast(0) ?: 0,
                initialFirstVisibleItemOffset = saved?.offset?.coerceAtLeast(0) ?: 0
            )
        }

    fun ensureHomeLoaded(tabIndex: Int = homeTabIndex, timeRange: String = homeTimeRange) {
        val key = homeBucketKey(tabIndex, timeRange)
        if (homeBuckets[key]?.loaded == true) return
        loadHome(tabIndex = tabIndex, timeRange = timeRange, page = 1, append = false)
    }

    fun loadHome(
        tabIndex: Int = homeTabIndex,
        timeRange: String = homeTimeRange,
        page: Int = 1,
        append: Boolean = false,
        isRefresh: Boolean = false,
        sendFeedback: Boolean = false
    ) {
        val tab = HomeFeedTab.entries[tabIndex]
        val key = homeBucketKey(tabIndex, timeRange)
        val existingBucket = homeBuckets[key]

        viewModelScope.launch {
            val isPageSwitch = !isRefresh && !append && !existingBucket?.posts.isNullOrEmpty()
            if (isRefresh) homeRefreshing = true
            else if (append || isPageSwitch) homeLoadingMore = true
            else homeLoading = true
            homeError = null

            runCatching {
                if (sendFeedback && !existingBucket?.posts.isNullOrEmpty()) {
                    repo.submitRecommendFeedback(existingBucket!!.posts.map { it.tid })
                }
                repo.fetchHomeFeed(tab = tab, page = page, timeRange = timeRange)
            }.onSuccess { result ->
                val merged = if (append && existingBucket != null) {
                    val seen = existingBucket.posts.map { it.tid }.toHashSet()
                    existingBucket.posts + result.items.filter { seen.add(it.tid) }
                } else {
                    result.items
                }
                homeBuckets[key] = HomeBucketCache(
                    posts = merged,
                    page = result.page,
                    totalPages = result.totalPages,
                    apiMessage = result.message,
                    loaded = true
                )
                if (!append) {
                    getHomeGridState(key).scrollToItem(0)
                }
                scheduleSnapshotSave()
            }.onFailure {
                if (!append && existingBucket?.posts.isNullOrEmpty()) {
                    homeError = it
                }
            }

            homeLoading = false
            homeRefreshing = false
            homeLoadingMore = false
        }
    }

    // --- Tab 1: Boards ---
    var boardCategories by mutableStateOf<List<ForumCategory>>(emptyList())
    var boardsLoaded by mutableStateOf(false)
    var boardsLoading by mutableStateOf(false)
    var boardsRefreshing by mutableStateOf(false)
    var boardsError by mutableStateOf<Throwable?>(null)
    private var _selectedBoardFid by mutableStateOf("")
    var selectedBoardFid: String
        get() = _selectedBoardFid
        set(value) {
            if (_selectedBoardFid != value) {
                _selectedBoardFid = value
                scheduleSnapshotSave()
            }
        }
    private var _selectedBoardName by mutableStateOf("")
    var selectedBoardName: String
        get() = _selectedBoardName
        set(value) {
            if (_selectedBoardName != value) {
                _selectedBoardName = value
                scheduleSnapshotSave()
            }
        }
    val boardsListState = LazyListState(
        firstVisibleItemIndex = initialSnapshot?.boardsListScroll?.index?.coerceAtLeast(0) ?: 0,
        firstVisibleItemScrollOffset = initialSnapshot?.boardsListScroll?.offset?.coerceAtLeast(0) ?: 0
    )

    fun ensureBoardsLoaded() {
        if (boardsLoaded && boardCategories.isNotEmpty()) return
        loadBoards(isRefresh = false)
    }

    fun loadBoards(isRefresh: Boolean = false) {
        viewModelScope.launch {
            if (isRefresh) boardsRefreshing = true else boardsLoading = true
            boardsError = null
            runCatching { repo.fetchForumList() }
                .onSuccess { list ->
                    boardCategories = list
                    boardsLoaded = true
                    if (selectedBoardFid.isBlank()) {
                        val first = list.firstOrNull()?.boards?.firstOrNull()
                        if (first != null) {
                            _selectedBoardFid = first.fid
                            _selectedBoardName = first.name
                        }
                    }
                    scheduleSnapshotSave()
                }
                .onFailure {
                    if (boardCategories.isEmpty()) boardsError = it
                }
            boardsLoading = false
            boardsRefreshing = false
        }
    }

    // Shared per-fid thread cache (used by Boards split pane, Circle split pane, and ForumDisplayScreen!)
    val boardThreadsMap = mutableStateMapOf<String, BoardThreadsCache>()
    val boardGridStates = mutableMapOf<String, LazyStaggeredGridState>()

    fun putBoardThreads(fid: String, cache: BoardThreadsCache) {
        boardThreadsMap[fid] = cache
        boardTouchOrder.remove(fid)
        boardTouchOrder.add(fid)
        scheduleSnapshotSave()
    }

    fun getBoardGridState(fid: String): LazyStaggeredGridState =
        boardGridStates.getOrPut(fid) {
            val saved = restoredBoardScrolls[fid]
            LazyStaggeredGridState(
                initialFirstVisibleItemIndex = saved?.index?.coerceAtLeast(0) ?: 0,
                initialFirstVisibleItemOffset = saved?.offset?.coerceAtLeast(0) ?: 0
            )
        }

    // --- Tab 2: Circle ---
    var circleCategories by mutableStateOf<List<CircleCategory>>(emptyList())
    var circlesLoaded by mutableStateOf(false)
    var circlesLoading by mutableStateOf(false)
    var circlesRefreshing by mutableStateOf(false)
    var circlesError by mutableStateOf<Throwable?>(null)
    private var _selectedCircleTabIdx by mutableIntStateOf(0)
    var selectedCircleTabIdx: Int
        get() = _selectedCircleTabIdx
        set(value) {
            val clamped = value.coerceAtLeast(0)
            if (_selectedCircleTabIdx != clamped) {
                _selectedCircleTabIdx = clamped
                scheduleSnapshotSave()
            }
        }
    private var _selectedCircleFid by mutableStateOf("")
    var selectedCircleFid: String
        get() = _selectedCircleFid
        set(value) {
            if (_selectedCircleFid != value) {
                _selectedCircleFid = value
                scheduleSnapshotSave()
            }
        }
    private var _selectedCircleName by mutableStateOf("")
    var selectedCircleName: String
        get() = _selectedCircleName
        set(value) {
            if (_selectedCircleName != value) {
                _selectedCircleName = value
                scheduleSnapshotSave()
            }
        }
    val circleListState = LazyListState(
        firstVisibleItemIndex = initialSnapshot?.circleListScroll?.index?.coerceAtLeast(0) ?: 0,
        firstVisibleItemScrollOffset = initialSnapshot?.circleListScroll?.offset?.coerceAtLeast(0) ?: 0
    )

    fun ensureCirclesLoaded() {
        if (circlesLoaded && circleCategories.isNotEmpty()) return
        loadCircles(isRefresh = false)
    }

    fun loadCircles(isRefresh: Boolean = false) {
        viewModelScope.launch {
            if (isRefresh) circlesRefreshing = true else circlesLoading = true
            circlesError = null
            runCatching { repo.fetchCircles() }
                .onSuccess { list ->
                    circleCategories = list
                    circlesLoaded = true
                    if (_selectedCircleTabIdx >= list.size) _selectedCircleTabIdx = 0
                    if (_selectedCircleFid.isBlank()) {
                        val first = list.firstOrNull()?.items?.firstOrNull()
                        if (first != null) {
                            _selectedCircleFid = first.fid
                            _selectedCircleName = first.name
                        }
                    }
                    scheduleSnapshotSave()
                }
                .onFailure {
                    if (circleCategories.isEmpty()) circlesError = it
                }
            circlesLoading = false
            circlesRefreshing = false
        }
    }

    // --- Tab 3: Follow ---
    var followPage by mutableStateOf<FollowPage?>(null)
    var followLoaded by mutableStateOf(false)
    var followLoading by mutableStateOf(false)
    var followLoadingMore by mutableStateOf(false)
    var followRefreshing by mutableStateOf(false)
    var followError by mutableStateOf<Throwable?>(null)
    val followGridState = LazyStaggeredGridState(
        initialFirstVisibleItemIndex = if (cookieStore.isLoggedIn.value) {
            initialSnapshot?.followScroll?.index?.coerceAtLeast(0) ?: 0
        } else 0,
        initialFirstVisibleItemOffset = if (cookieStore.isLoggedIn.value) {
            initialSnapshot?.followScroll?.offset?.coerceAtLeast(0) ?: 0
        } else 0
    )

    fun cacheThreadMetaFromDetail(detail: ThreadDetailPage) {
        val mainImages = detail.mainPost?.blocks
            ?.filterIsInstance<ContentBlock.Image>()
            ?.map { it.url }
            ?.distinct()
            ?.take(24)
            .orEmpty()
        val meta = ThreadMeta(
            tid = detail.tid,
            fid = detail.fid,
            boardName = detail.boardName,
            categoryName = detail.categoryName,
            tags = detail.tags,
            viewsText = detail.viewsText,
            repliesCount = detail.totalComments,
            likesCount = detail.likesCount,
            wordCount = detail.wordCount,
            authorUid = detail.mainPost?.authorUid.orEmpty(),
            thumbnails = mainImages,
            hasImagesChecked = true
        )
        threadMetaCache[detail.tid] = meta
        historyStore.saveMeta(meta)
        val opUid = detail.mainPost?.authorUid.orEmpty()
        if (opUid.isNotBlank() && detail.currentUid.isNotBlank() && opUid != detail.currentUid) {
            syncAuthorFollowFromServer(opUid, detail.isFollowingOp)
        }
    }

    var followStateVersion by mutableIntStateOf(0)

    fun syncAuthorFollowFromServer(uid: String, isFollowing: Boolean) {
        if (uid.isBlank()) return
        val prev = followedAuthorUids[uid]
        followedAuthorUids[uid] = isFollowing
        userSpaceCaches[uid]?.let { space ->
            space.profileState.value?.let { p ->
                if (p.isFollowing != isFollowing) {
                    space.profileState.value = p.copy(isFollowing = isFollowing)
                }
            }
        }
        threadDetailCaches.values.forEach { cache ->
            val opUid = (cache.cachedMainPostState.value ?: cache.detailState.value?.mainPost)?.authorUid.orEmpty()
            if (opUid == uid) {
                cache.isFollowingOpState.value = isFollowing
            }
        }
        if (prev != isFollowing) {
            scheduleSnapshotSave()
        }
    }

    fun onFollowStateChanged(uid: String, isFollowing: Boolean) {
        if (uid.isNotBlank()) {
            followedAuthorUids[uid] = isFollowing
            followStateVersion += 1
            followUsersCaches.clear()
            userSpaceCaches[uid]?.let { space ->
                space.profileState.value?.let { p ->
                    space.profileState.value = p.copy(isFollowing = isFollowing)
                }
                space.profileLoaded = false
            }
            val myUid = userProfile?.uid.orEmpty()
            if (myUid.isNotBlank()) {
                userSpaceCaches[myUid]?.profileLoaded = false
            }
            threadDetailCaches.values.forEach { cache ->
                val opUid = (cache.cachedMainPostState.value ?: cache.detailState.value?.mainPost)?.authorUid.orEmpty()
                if (opUid == uid) {
                    cache.isFollowingOpState.value = isFollowing
                }
            }
            scheduleSnapshotSave()
        }
        if (cookieStore.isLoggedIn.value) {
            loadFollow(page = 1, append = false, isRefresh = true)
            viewModelScope.launch {
                runCatching { repo.fetchProfile() }.onSuccess { fetched ->
                    if (fetched != null) {
                        userProfile = fetched
                        profileLoaded = true
                        if (fetched.username.isNotBlank()) {
                            container.syncProfileMeta(fetched.username, fetched.uid, fetched.avatar)
                        }
                        scheduleSnapshotSave()
                    }
                }
            }
        }
    }

    fun prefetchFollowIfNeeded() {
        if (followPrefetchStarted || followLoaded || !cookieStore.isLoggedIn.value) return
        followPrefetchStarted = true
        viewModelScope.launch {
            delay(650L)
            if (!followLoaded && !followLoading && cookieStore.isLoggedIn.value) {
                loadFollow(page = 1, append = false, isRefresh = false)
            }
        }
    }

    fun ensureFollowLoaded() {
        if (!cookieStore.isLoggedIn.value) {
            followPage = null
            followLoaded = false
            return
        }
        if (followLoaded && followPage != null) return
        if (followLoading) return
        loadFollow(page = 1, append = false, isRefresh = false)
    }

    /**
     * Loads Follow feed and resolves ALL missing board/tag/stat metadata in parallel BEFORE
     * committing to UI state, so every card renders completely in one shot with zero pop-in.
     */
    fun loadFollow(page: Int = 1, append: Boolean = false, isRefresh: Boolean = false) {
        if (!cookieStore.isLoggedIn.value) return
        viewModelScope.launch {
            val isPageSwitch = !isRefresh && !append && followPage != null
            when {
                isRefresh -> followRefreshing = true
                append || isPageSwitch -> followLoadingMore = true
                else -> followLoading = true
            }
            followError = null
            runCatching {
                val (res, recentFollowingPage) = coroutineScope {
                    val feedDeferred = async { repo.fetchFollowFeed(page) }
                    val recentDeferred = if (page == 1 && !append) {
                        async {
                            runCatching {
                                repo.fetchFollowUsers(
                                    uid = userProfile?.uid.orEmpty(),
                                    mode = "following",
                                    page = 1
                                )
                            }.getOrNull()
                        }
                    } else null
                    feedDeferred.await() to recentDeferred?.await()
                }
                val mergedFreshAuthors = if (page == 1 && !append) {
                    val recentAuthors = recentFollowingPage?.items.orEmpty().map {
                        FollowedAuthor(uid = it.uid, name = it.username, avatar = it.avatar)
                    }
                    val seenAuthors = HashSet<String>()
                    buildList {
                        recentAuthors.forEach { if (seenAuthors.add(it.uid)) add(it) }
                        res.authors.forEach { if (seenAuthors.add(it.uid)) add(it) }
                    }
                } else {
                    res.authors
                }
                val resWithRecentAuthors = res.copy(authors = mergedFreshAuthors)
                val homeSeeded = collectMetaFromHomeBuckets(resWithRecentAuthors.items)
                val missingTids = resWithRecentAuthors.items.map { it.tid }
                    .distinct()
                    .filter { tid -> !threadMetaCache.containsKey(tid) && !homeSeeded.containsKey(tid) }

                val fetchedBatch = if (missingTids.isNotEmpty()) {
                    fetchThreadMetaBatch(missingTids)
                } else {
                    emptyMap()
                }
                Triple(resWithRecentAuthors, homeSeeded, fetchedBatch)
            }.onSuccess { (res, homeSeeded, fetchedBatch) ->
                val combinedMeta = LinkedHashMap<String, ThreadMeta>(homeSeeded.size + fetchedBatch.size)
                combinedMeta.putAll(homeSeeded)
                combinedMeta.putAll(fetchedBatch)
                if (combinedMeta.isNotEmpty()) {
                    threadMetaCache.putAll(combinedMeta)
                    historyStore.saveMetaBatch(combinedMeta)
                }

                // Bake resolved board/category/tags/stats directly into FollowItems for 1-shot atomic UI commit
                val enrichedNewItems = res.items.map { item ->
                    val meta = threadMetaCache[item.tid]
                    if (meta != null) {
                        item.copy(
                            fid = meta.fid.ifBlank { item.fid },
                            boardName = meta.boardName.ifBlank { item.boardName },
                            categoryName = meta.categoryName.ifBlank { item.categoryName },
                            tags = meta.tags.ifEmpty { item.tags },
                            views = meta.viewsText.removeSuffix("浏览").trim().ifBlank { item.views },
                            replies = if (meta.repliesCount > 0) meta.repliesCount.toString() else item.replies,
                            likes = if (meta.likesCount > 0) meta.likesCount.toString() else item.likes,
                            wordCount = meta.wordCount
                        )
                    } else {
                        item
                    }
                }

                val mergedItems = if (append && followPage != null) {
                    val seen = followPage!!.items.map { it.tid }.toHashSet()
                    followPage!!.items + enrichedNewItems.filter { seen.add(it.tid) }
                } else {
                    enrichedNewItems
                }
                val mergedAuthors = if (res.authors.isNotEmpty()) res.authors else followPage?.authors.orEmpty()
                followPage = res.copy(authors = mergedAuthors, items = mergedItems)
                followLoaded = true
                mergedAuthors.forEach { followedAuthorUids[it.uid] = true }
                if (!append) {
                    followGridState.scrollToItem(0)
                }
                scheduleSnapshotSave()
            }.onFailure {
                if (!append && followPage == null) followError = it
            }
            followLoading = false
            followLoadingMore = false
            followRefreshing = false
        }
    }

    private fun collectMetaFromHomeBucketsByTids(tids: Collection<String>): Map<String, ThreadMeta> {
        if (homeBuckets.isEmpty() || tids.isEmpty()) return emptyMap()
        val byTid = HashMap<String, FeedPost>()
        homeBuckets.values.forEach { bucket ->
            bucket.posts.forEach { post -> byTid.putIfAbsent(post.tid, post) }
        }
        val out = LinkedHashMap<String, ThreadMeta>()
        for (tid in tids) {
            if (threadMetaCache.containsKey(tid)) continue
            val post = byTid[tid] ?: continue
            if (post.boardName.isNotBlank() || post.tags.isNotEmpty() || post.images.isNotEmpty()) {
                out[tid] = ThreadMeta(
                    tid = tid,
                    fid = post.fid,
                    boardName = post.boardName,
                    tags = post.tags.map { ThreadTag(it, "") },
                    viewsText = if (post.views > 0) "${post.views} 浏览" else "",
                    repliesCount = post.comments,
                    likesCount = post.likes,
                    authorUid = post.authorId,
                    thumbnails = post.images,
                    hasImagesChecked = post.images.isNotEmpty()
                )
            }
        }
        return out
    }

    private fun collectMetaFromHomeBuckets(items: List<FollowItem>): Map<String, ThreadMeta> {
        return collectMetaFromHomeBucketsByTids(items.map { it.tid })
    }

    fun applyCachedMetaToTagThreads(threads: List<ThreadSummary>): List<ThreadSummary> {
        val homeSeeded = collectMetaFromHomeBucketsByTids(threads.map { it.tid })
        if (homeSeeded.isNotEmpty()) {
            threadMetaCache.putAll(homeSeeded)
        }
        return threads.map { item -> mergeThreadSummaryWithMeta(item, threadMetaCache[item.tid]) }
    }

    suspend fun enrichTagThreadsBatch(threads: List<ThreadSummary>): List<ThreadSummary> {
        if (threads.isEmpty()) return threads
        val tids = threads.map { it.tid }.distinct()
        val homeSeeded = collectMetaFromHomeBucketsByTids(tids)
        val missingTids = tids.filter { tid ->
            val cached = threadMetaCache[tid] ?: homeSeeded[tid]
            cached == null ||
                !cached.hasImagesChecked ||
                (cached.boardName.isBlank() && cached.tags.isEmpty())
        }
        val fetchedBatch = if (missingTids.isNotEmpty()) {
            fetchThreadMetaBatch(missingTids)
        } else {
            emptyMap()
        }
        val combined = LinkedHashMap<String, ThreadMeta>(homeSeeded.size + fetchedBatch.size)
        combined.putAll(homeSeeded)
        combined.putAll(fetchedBatch)
        if (combined.isNotEmpty()) {
            threadMetaCache.putAll(combined)
            historyStore.saveMetaBatch(combined)
        }
        return threads.map { item -> mergeThreadSummaryWithMeta(item, threadMetaCache[item.tid]) }
    }

    private fun mergeThreadSummaryWithMeta(item: ThreadSummary, meta: ThreadMeta?): ThreadSummary {
        if (meta == null) return item
        val safeMetaTags = meta.tags.orEmpty()
        val safeItemTags = item.tags.orEmpty()
        val safeMetaThumbs = meta.thumbnails.orEmpty()
        val safeItemThumbs = item.thumbnails.orEmpty()
        return item.copy(
            fid = meta.fid.orEmpty().ifBlank { item.fid.orEmpty() },
            boardName = meta.boardName.orEmpty().ifBlank { item.boardName.orEmpty() },
            categoryName = meta.categoryName.orEmpty().ifBlank { item.categoryName.orEmpty() },
            tags = if (safeMetaTags.isNotEmpty()) safeMetaTags else safeItemTags,
            viewsText = meta.viewsText.orEmpty().removeSuffix("浏览").trim().ifBlank { item.viewsText },
            repliesCount = if (meta.repliesCount > 0) meta.repliesCount.toString() else item.repliesCount,
            likesCount = if (meta.hasImagesChecked || meta.likesCount > 0) meta.likesCount.toString() else item.likesCount,
            wordCount = if (meta.wordCount > 0) meta.wordCount else item.wordCount,
            authorUid = meta.authorUid.orEmpty().ifBlank { item.authorUid },
            thumbnails = if (safeMetaThumbs.isNotEmpty()) safeMetaThumbs else safeItemThumbs
        )
    }

    private suspend fun fetchThreadMetaBatch(tids: List<String>): Map<String, ThreadMeta> =
        withContext(Dispatchers.IO) {
            coroutineScope {
                tids.map { tid ->
                    async {
                        enrichSemaphore.withPermit {
                            withTimeoutOrNull(5500L) {
                                runCatching { repo.fetchThreadMeta(tid) }.getOrNull()
                            }
                        }?.also { meta ->
                            if (meta.hasImagesChecked ||
                                meta.boardName.isNotBlank() ||
                                meta.tags.isNotEmpty() ||
                                meta.viewsText.isNotBlank() ||
                                meta.wordCount > 0 ||
                                meta.thumbnails.isNotEmpty()
                            ) {
                                withContext(Dispatchers.Main) {
                                    threadMetaCache[meta.tid] = meta
                                }
                            }
                        }
                    }
                }.awaitAll()
            }
                .filterNotNull()
                .filter {
                    it.hasImagesChecked ||
                        it.boardName.isNotBlank() ||
                        it.tags.isNotEmpty() ||
                        it.viewsText.isNotBlank() ||
                        it.wordCount > 0 ||
                        it.thumbnails.isNotEmpty()
                }
                .associateBy { it.tid }
        }

    // --- Tab 4: Profile ---
    var userProfile by mutableStateOf<UserProfile?>(null)
    var profileLoaded by mutableStateOf(false)
    private var _profileSubTabIdx by mutableIntStateOf(0)
    var profileSubTabIdx: Int
        get() = _profileSubTabIdx
        set(value) {
            val clamped = value.coerceIn(0, 5)
            if (_profileSubTabIdx != clamped) {
                _profileSubTabIdx = clamped
                scheduleSnapshotSave()
            }
        }
    private var _myThreadFilter by mutableStateOf("")
    var myThreadFilter: String
        get() = _myThreadFilter
        set(value) {
            if (_myThreadFilter != value) {
                _myThreadFilter = value
                scheduleSnapshotSave()
            }
        }
    private var _myReplyFilter by mutableStateOf("")
    var myReplyFilter: String
        get() = _myReplyFilter
        set(value) {
            if (_myReplyFilter != value) {
                _myReplyFilter = value
                scheduleSnapshotSave()
            }
        }
    private var _myFavoriteType by mutableStateOf("all")
    var myFavoriteType: String
        get() = _myFavoriteType
        set(value) {
            if (_myFavoriteType != value) {
                _myFavoriteType = value
                scheduleSnapshotSave()
            }
        }
    private var _profileHistoryFilter by mutableStateOf("all")
    var profileHistoryFilter: String
        get() = _profileHistoryFilter
        set(value) {
            if (_profileHistoryFilter != value) {
                _profileHistoryFilter = value
            }
        }
    val myThreadBuckets = mutableStateMapOf<String, MyThreadsCache>()
    val myReplyBuckets = mutableStateMapOf<String, MyRepliesCache>()
    val myFavoriteBuckets = mutableStateMapOf<String, MyFavoritesCache>()
    val personalBuckets = mutableStateMapOf<String, PersonalBucketCache>()
    var profileListLoading by mutableStateOf(false)
    var profileLoadingMore by mutableStateOf(false)
    var profileRefreshing by mutableStateOf(false)
    var profileError by mutableStateOf<Throwable?>(null)
    val profileGridState = LazyStaggeredGridState(
        initialFirstVisibleItemIndex = if (cookieStore.isLoggedIn.value) {
            initialSnapshot?.profileScroll?.index?.coerceAtLeast(0) ?: 0
        } else 0,
        initialFirstVisibleItemOffset = if (cookieStore.isLoggedIn.value) {
            initialSnapshot?.profileScroll?.offset?.coerceAtLeast(0) ?: 0
        } else 0
    )

    init {
        // Hydrate persisted thread metadata (board/category/tags/wordCount) immediately on startup
        threadMetaCache.putAll(historyStore.loadMetaMap())
        hydrateFromSnapshot(initialSnapshot)
        hydrating = false
    }

    private fun hydrateFromSnapshot(snap: ChunmanTabSnapshot?) {
        if (snap == null) return
        runCatching {
            _selectedMainTab = snap.selectedMainTab.coerceIn(0, 4)

            // Tab 0: Home
            _homeTabIndex = snap.homeTabIndex.coerceIn(0, HomeFeedTab.entries.lastIndex)
            _homeTimeRange = snap.homeTimeRange.orEmpty().ifBlank { "all" }
            snap.homeBuckets.orEmpty().forEach { (key, bucket) ->
                val posts = bucket.posts.orEmpty()
                if (posts.isNotEmpty() || bucket.loaded) {
                    homeBuckets[key] = bucket.copy(posts = posts, loaded = true)
                }
            }
            restoredHomeScrolls.putAll(snap.homeScrolls.orEmpty())

            // Tab 1: Boards & shared board threads
            val cats = snap.boardCategories.orEmpty()
            if (cats.isNotEmpty()) {
                boardCategories = cats
                boardsLoaded = true
            }
            _selectedBoardFid = snap.selectedBoardFid.orEmpty()
            _selectedBoardName = snap.selectedBoardName.orEmpty()
            snap.boardTouchOrder.orEmpty().forEach { fid ->
                if (fid.isNotBlank()) boardTouchOrder.add(fid)
            }
            snap.boardThreadsMap.orEmpty().forEach { (fid, cache) ->
                val threads = cache.threads.orEmpty()
                if (threads.isNotEmpty() || cache.loaded) {
                    boardThreadsMap[fid] = cache.copy(threads = threads, loaded = true)
                    boardTouchOrder.add(fid)
                }
            }
            restoredBoardScrolls.putAll(snap.boardGridScrolls.orEmpty())

            // Tab 2: Circle
            val circles = snap.circleCategories.orEmpty()
            if (circles.isNotEmpty()) {
                circleCategories = circles
                circlesLoaded = true
            }
            _selectedCircleTabIdx = snap.selectedCircleTabIdx.coerceIn(0, (circles.size - 1).coerceAtLeast(0))
            _selectedCircleFid = snap.selectedCircleFid.orEmpty()
            _selectedCircleName = snap.selectedCircleName.orEmpty()

            // Auth-scoped tabs: only restore when logged in
            if (cookieStore.isLoggedIn.value) {
                snap.followPage?.takeIf { !it.requiresLogin }?.let { page ->
                    val authors = page.authors.orEmpty()
                    val items = page.items.orEmpty()
                    if (snap.followLoaded || authors.isNotEmpty() || items.isNotEmpty()) {
                        followPage = page.copy(authors = authors, items = items)
                        followLoaded = true
                    }
                }
                val restoredFollowMap = if (snap.schemaVersion < ChunmanTabSnapshot.SCHEMA_VERSION) {
                    snap.followedAuthorUids.orEmpty().filterValues { it }
                } else {
                    snap.followedAuthorUids.orEmpty()
                }
                followedAuthorUids.putAll(restoredFollowMap)

                snap.userProfile?.let { profile ->
                    userProfile = profile
                    profileLoaded = true
                    if (profile.username.isNotBlank()) {
                        container.syncProfileMeta(profile.username, profile.uid, profile.avatar)
                    }
                }
                _profileSubTabIdx = snap.profileSubTabIdx.coerceIn(0, 5)
                _myThreadFilter = snap.myThreadFilter.orEmpty()
                _myReplyFilter = snap.myReplyFilter.orEmpty()
                _myFavoriteType = snap.myFavoriteType.orEmpty().ifBlank { "all" }

                snap.myThreadBuckets.orEmpty().forEach { (key, bucket) ->
                    val items = bucket.items.orEmpty()
                    if (bucket.loaded || items.isNotEmpty()) {
                        myThreadBuckets[key] = bucket.copy(items = items, loaded = true)
                    }
                }
                snap.myReplyBuckets.orEmpty().forEach { (key, bucket) ->
                    val items = bucket.items.orEmpty()
                    if (bucket.loaded || items.isNotEmpty()) {
                        myReplyBuckets[key] = bucket.copy(items = items, loaded = true)
                    }
                }
                snap.myFavoriteBuckets.orEmpty().forEach { (key, bucket) ->
                    val items = bucket.items.orEmpty()
                    if (bucket.loaded || items.isNotEmpty()) {
                        myFavoriteBuckets[key] = bucket.copy(items = items, loaded = true)
                    }
                }
                snap.personalBuckets.orEmpty().forEach { (key, bucket) ->
                    val items = bucket.items.orEmpty()
                    if (bucket.loaded || items.isNotEmpty()) {
                        personalBuckets[key] = bucket.copy(items = items, loaded = true)
                    }
                }
            }
        }
    }

    fun scheduleSnapshotSave() {
        if (hydrating) return
        saveDebounceJob?.cancel()
        saveDebounceJob = viewModelScope.launch {
            delay(SAVE_DEBOUNCE_MS)
            val snap = captureSnapshot()
            tabSnapshotStore.saveSnapshotAsync(snap)
        }
    }

    fun flushSnapshotNow(blocking: Boolean = false) {
        if (hydrating) return
        saveDebounceJob?.cancel()
        val snap = captureSnapshot()
        if (blocking) {
            tabSnapshotStore.saveSnapshotSync(snap)
        } else {
            tabSnapshotStore.saveSnapshotAsync(snap)
        }
    }

    private fun captureSnapshot(): ChunmanTabSnapshot {
        val loggedIn = cookieStore.isLoggedIn.value

        val cappedHomeBuckets = LinkedHashMap<String, HomeBucketCache>(homeBuckets.size)
        homeBuckets.forEach { (key, bucket) ->
            if (bucket.loaded || bucket.posts.isNotEmpty()) {
                cappedHomeBuckets[key] = bucket.copy(posts = bucket.posts.take(MAX_PERSISTED_ITEMS), loaded = true)
            }
        }
        val mergedHomeScrolls = LinkedHashMap<String, ScrollPositionSnapshot>(restoredHomeScrolls)
        homeGridStates.forEach { (key, state) ->
            mergedHomeScrolls[key] = ScrollPositionSnapshot(
                index = state.firstVisibleItemIndex,
                offset = state.firstVisibleItemScrollOffset
            )
        }

        // Keep up to MAX_PERSISTED_BOARDS most recently viewed boards (always retaining active selections)
        val orderedFids = LinkedHashSet<String>()
        boardTouchOrder.forEach { fid -> if (boardThreadsMap.containsKey(fid)) orderedFids.add(fid) }
        boardThreadsMap.keys.forEach { fid -> orderedFids.add(fid) }
        val keptFids = orderedFids.toList().takeLast(MAX_PERSISTED_BOARDS).toMutableSet()
        if (_selectedBoardFid.isNotBlank() && boardThreadsMap.containsKey(_selectedBoardFid)) {
            keptFids.add(_selectedBoardFid)
        }
        if (_selectedCircleFid.isNotBlank() && boardThreadsMap.containsKey(_selectedCircleFid)) {
            keptFids.add(_selectedCircleFid)
        }
        val cappedBoards = LinkedHashMap<String, BoardThreadsCache>(keptFids.size)
        keptFids.forEach { fid ->
            val cache = boardThreadsMap[fid]
            if (cache != null && (cache.loaded || cache.threads.isNotEmpty())) {
                cappedBoards[fid] = cache.copy(threads = cache.threads.take(MAX_PERSISTED_ITEMS), loaded = true)
            }
        }
        val mergedBoardScrolls = LinkedHashMap<String, ScrollPositionSnapshot>()
        restoredBoardScrolls.forEach { (fid, pos) ->
            if (cappedBoards.containsKey(fid)) mergedBoardScrolls[fid] = pos
        }
        boardGridStates.forEach { (fid, state) ->
            if (cappedBoards.containsKey(fid)) {
                mergedBoardScrolls[fid] = ScrollPositionSnapshot(
                    index = state.firstVisibleItemIndex,
                    offset = state.firstVisibleItemScrollOffset
                )
            }
        }

        val persistedFollowPage = if (loggedIn) {
            followPage?.takeIf { !it.requiresLogin }?.let { page ->
                page.copy(items = page.items.take(MAX_PERSISTED_ITEMS))
            }
        } else null

        val cappedMyThreads = LinkedHashMap<String, MyThreadsCache>()
        val cappedMyReplies = LinkedHashMap<String, MyRepliesCache>()
        val cappedMyFavs = LinkedHashMap<String, MyFavoritesCache>()
        val cappedPersonal = LinkedHashMap<String, PersonalBucketCache>()
        if (loggedIn) {
            myThreadBuckets.forEach { (k, v) ->
                if (v.loaded || v.items.isNotEmpty()) cappedMyThreads[k] = v.copy(items = v.items.take(MAX_PERSISTED_ITEMS), loaded = true)
            }
            myReplyBuckets.forEach { (k, v) ->
                if (v.loaded || v.items.isNotEmpty()) cappedMyReplies[k] = v.copy(items = v.items.take(MAX_PERSISTED_ITEMS), loaded = true)
            }
            myFavoriteBuckets.forEach { (k, v) ->
                if (v.loaded || v.items.isNotEmpty()) cappedMyFavs[k] = v.copy(items = v.items.take(MAX_PERSISTED_ITEMS), loaded = true)
            }
            personalBuckets.forEach { (k, v) ->
                if (v.loaded || v.items.isNotEmpty()) cappedPersonal[k] = v.copy(items = v.items.take(MAX_PERSISTED_ITEMS), loaded = true)
            }
        }

        return ChunmanTabSnapshot(
            schemaVersion = ChunmanTabSnapshot.SCHEMA_VERSION,
            baseUrl = settingsStore.activeBaseUrl(),
            savedAtMs = System.currentTimeMillis(),
            selectedMainTab = _selectedMainTab,
            homeTabIndex = _homeTabIndex,
            homeTimeRange = _homeTimeRange,
            homeBuckets = cappedHomeBuckets,
            homeScrolls = mergedHomeScrolls,
            boardCategories = boardCategories,
            boardsLoaded = boardsLoaded,
            selectedBoardFid = _selectedBoardFid,
            selectedBoardName = _selectedBoardName,
            boardsListScroll = ScrollPositionSnapshot(
                index = boardsListState.firstVisibleItemIndex,
                offset = boardsListState.firstVisibleItemScrollOffset
            ),
            boardThreadsMap = cappedBoards,
            boardTouchOrder = orderedFids.filter { cappedBoards.containsKey(it) },
            boardGridScrolls = mergedBoardScrolls,
            circleCategories = circleCategories,
            circlesLoaded = circlesLoaded,
            selectedCircleTabIdx = _selectedCircleTabIdx,
            selectedCircleFid = _selectedCircleFid,
            selectedCircleName = _selectedCircleName,
            circleListScroll = ScrollPositionSnapshot(
                index = circleListState.firstVisibleItemIndex,
                offset = circleListState.firstVisibleItemScrollOffset
            ),
            followPage = persistedFollowPage,
            followLoaded = loggedIn && followLoaded && persistedFollowPage != null,
            followedAuthorUids = if (loggedIn) LinkedHashMap(followedAuthorUids) else emptyMap(),
            followScroll = if (loggedIn) {
                ScrollPositionSnapshot(
                    index = followGridState.firstVisibleItemIndex,
                    offset = followGridState.firstVisibleItemScrollOffset
                )
            } else ScrollPositionSnapshot(),
            userProfile = if (loggedIn) userProfile else null,
            profileLoaded = loggedIn && profileLoaded && userProfile != null,
            profileSubTabIdx = _profileSubTabIdx,
            myThreadFilter = _myThreadFilter,
            myReplyFilter = _myReplyFilter,
            myFavoriteType = _myFavoriteType,
            myThreadBuckets = cappedMyThreads,
            myReplyBuckets = cappedMyReplies,
            myFavoriteBuckets = cappedMyFavs,
            personalBuckets = cappedPersonal,
            profileScroll = if (loggedIn) {
                ScrollPositionSnapshot(
                    index = profileGridState.firstVisibleItemIndex,
                    offset = profileGridState.firstVisibleItemScrollOffset
                )
            } else ScrollPositionSnapshot()
        )
    }

    fun ensureProfileLoaded(typeKey: String) {
        if (!cookieStore.isLoggedIn.value) {
            clearAuthCaches()
            return
        }
        val needProfile = !profileLoaded
        val needList = when (typeKey) {
            "thread" -> myThreadBuckets[myThreadFilter]?.loaded != true
            "reply" -> myReplyBuckets[myReplyFilter]?.loaded != true
            "favorite" -> myFavoriteType != "tag" && myFavoriteBuckets[myFavoriteType]?.loaded != true
            "view" -> false
            else -> personalBuckets[typeKey]?.loaded != true
        }
        if (!needProfile && !needList) return
        loadProfile(typeKey = typeKey, isRefresh = false, forceProfile = needProfile)
    }

    fun loadProfile(
        typeKey: String,
        isRefresh: Boolean = false,
        forceProfile: Boolean = true,
        page: Int = 1,
        append: Boolean = false
    ) {
        if (!cookieStore.isLoggedIn.value) return
        viewModelScope.launch {
            val hasExistingItems = when (typeKey) {
                "thread" -> !myThreadBuckets[myThreadFilter]?.items.isNullOrEmpty()
                "reply" -> !myReplyBuckets[myReplyFilter]?.items.isNullOrEmpty()
                "favorite" -> !myFavoriteBuckets[myFavoriteType]?.items.isNullOrEmpty()
                "view" -> false
                else -> !personalBuckets[typeKey]?.items.isNullOrEmpty()
            }
            val isPageSwitch = !isRefresh && !append && hasExistingItems && !forceProfile
            when {
                isRefresh -> profileRefreshing = true
                append || isPageSwitch -> profileLoadingMore = true
                else -> profileListLoading = true
            }
            if (!append) profileError = null

            if (forceProfile || isRefresh || userProfile == null) {
                runCatching { repo.fetchProfile() }.onSuccess {
                    if (it != null) {
                        userProfile = it
                        profileLoaded = true
                        if (it.username.isNotBlank()) {
                            container.syncProfileMeta(it.username, it.uid, it.avatar)
                        }
                    }
                }.onFailure {
                    if (userProfile == null) profileError = it
                }
            }

            val uid = userProfile?.uid.orEmpty()
            when (typeKey) {
                "thread" -> {
                    val filter = myThreadFilter
                    val prev = myThreadBuckets[filter]
                    runCatching { repo.fetchUserThreads(uid = uid, filter = filter, page = page) }
                        .onSuccess { res ->
                            val merged = if (append && prev != null) {
                                val seen = prev.items.map { it.tid }.toHashSet()
                                prev.items + res.items.filter { seen.add(it.tid) }
                            } else {
                                res.items
                            }
                            myThreadBuckets[filter] = MyThreadsCache(
                                items = merged,
                                page = res.page,
                                totalPages = res.totalPages,
                                hasNext = res.hasNext,
                                loaded = true
                            )
                            if (isPageSwitch) profileGridState.scrollToItem(0)
                        }
                        .onFailure {
                            if (!append && prev?.items.isNullOrEmpty()) profileError = it
                        }
                }

                "reply" -> {
                    val filter = myReplyFilter
                    val prev = myReplyBuckets[filter]
                    runCatching { repo.fetchUserReplies(uid = uid, filter = filter, page = page) }
                        .onSuccess { res ->
                            val merged = if (append && prev != null) {
                                val seen = prev.items.map { "${it.tid}_${it.pid}" }.toHashSet()
                                prev.items + res.items.filter { seen.add("${it.tid}_${it.pid}") }
                            } else {
                                res.items
                            }
                            myReplyBuckets[filter] = MyRepliesCache(
                                items = merged,
                                page = res.page,
                                totalPages = res.totalPages,
                                hasNext = res.hasNext,
                                loaded = true
                            )
                            if (isPageSwitch) profileGridState.scrollToItem(0)
                        }
                        .onFailure {
                            if (!append && prev?.items.isNullOrEmpty()) profileError = it
                        }
                }

                "favorite" -> {
                    val favType = myFavoriteType
                    if (favType != "tag") {
                        val prev = myFavoriteBuckets[favType]
                        runCatching { repo.fetchFavorites(type = favType, page = page) }
                            .onSuccess { res ->
                                val merged = if (append && prev != null) {
                                    val seen = prev.items.map { it.favId.ifBlank { "${it.isBoard}_${it.targetId}" } }.toHashSet()
                                    prev.items + res.items.filter { seen.add(it.favId.ifBlank { "${it.isBoard}_${it.targetId}" }) }
                                } else {
                                    res.items
                                }
                                myFavoriteBuckets[favType] = MyFavoritesCache(
                                    items = merged,
                                    page = res.page,
                                    totalPages = res.totalPages,
                                    hasNext = res.hasNext,
                                    formHash = res.formHash.ifBlank { prev?.formHash.orEmpty() },
                                    loaded = true
                                )
                                if (isPageSwitch) profileGridState.scrollToItem(0)
                            }
                            .onFailure {
                                if (!append && prev?.items.isNullOrEmpty()) profileError = it
                            }
                    }
                }

                "view" -> Unit

                else -> {
                    val prev = personalBuckets[typeKey]
                    runCatching { repo.fetchPersonalList(typeKey, page = page) }
                        .onSuccess { res ->
                            val merged = if (append && prev != null) {
                                val seen = prev.items.map { it.tid }.toHashSet()
                                prev.items + res.items.filter { seen.add(it.tid) }
                            } else {
                                res.items
                            }
                            personalBuckets[typeKey] = PersonalBucketCache(
                                items = merged,
                                page = res.page,
                                totalPages = res.totalPages,
                                loaded = true
                            )
                            if (isPageSwitch) profileGridState.scrollToItem(0)
                        }
                        .onFailure {
                            if (!append && prev?.items.isNullOrEmpty()) profileError = it
                        }
                }
            }
            profileRefreshing = false
            profileListLoading = false
            profileLoadingMore = false
            scheduleSnapshotSave()
        }
    }

    fun refreshUnreadBadge() {
        if (!cookieStore.isLoggedIn.value) return
        val uid = userProfile?.uid.orEmpty()
        viewModelScope.launch {
            runCatching { repo.fetchMessageUnreadCounts(uid) }.onSuccess { counts ->
                userProfile?.let { current ->
                    userProfile = current.copy(
                        unreadCounts = counts,
                        unreadNoticeText = if (counts.totalAll > 0) "${counts.totalAll}条新提醒" else ""
                    )
                    scheduleSnapshotSave()
                }
            }
        }
    }

    fun removeFavoriteFromCache(favId: String) {
        var changed = false
        myFavoriteBuckets.keys.toList().forEach { key ->
            val bucket = myFavoriteBuckets[key] ?: return@forEach
            val updated = bucket.items.filterNot { it.favId == favId }
            if (updated.size != bucket.items.size) {
                myFavoriteBuckets[key] = bucket.copy(items = updated)
                changed = true
            }
        }
        if (changed) scheduleSnapshotSave()
    }

    fun retryFailedTabsIfAny() {
        val currentHomeKey = homeBucketKey()
        if (homeError != null && homeBuckets[currentHomeKey]?.posts.isNullOrEmpty() && !homeLoading) {
            loadHome(page = 1, append = false, isRefresh = false)
        }
        if (boardsError != null && boardCategories.isEmpty() && !boardsLoading) {
            loadBoards(isRefresh = false)
        }
        if (circlesError != null && circleCategories.isEmpty() && !circlesLoading) {
            loadCircles(isRefresh = false)
        }
        if (followError != null && followPage == null && !followLoading && cookieStore.isLoggedIn.value) {
            loadFollow(page = 1, append = false, isRefresh = false)
        }
        if (profileError != null && userProfile == null && !profileListLoading && cookieStore.isLoggedIn.value) {
            val key = com.chunman.nativeapp.ui.screens.PERSONAL_TAB_KEYS.getOrElse(profileSubTabIdx) { "thread" }
            loadProfile(typeKey = key, isRefresh = false, forceProfile = true)
        }
        // Drop any cached empty thread detail shells so returning from shield always refetches full body
        val emptyKeys = threadDetailCaches.entries
            .filter { (_, cache) ->
                val d = cache.detailState.value
                val mp = cache.cachedMainPostState.value ?: d?.mainPost
                d != null && (mp == null || (mp.blocks.isEmpty() && d.purchaseInfo == null && !d.hasVideoPlayer))
            }
            .map { it.key }
        emptyKeys.forEach { threadDetailCaches.remove(it) }
    }

    // --- Secondary Screen In-Memory Navigation Caches (survive push/pop with exact scroll position) ---
    private val userSpaceCaches = LinkedHashMap<String, UserSpaceCacheState>()
    private val tagDetailCaches = LinkedHashMap<String, TagDetailCacheState>()
    private val followUsersCaches = LinkedHashMap<String, FollowUsersCacheState>()
    private val threadDetailCaches = LinkedHashMap<String, ThreadDetailCacheState>()
    val searchCache = SearchCacheState()
    val messagesCache = MessagesCacheState()

    private fun <K, V> LinkedHashMap<K, V>.getOrPutLru(key: K, maxSize: Int, create: () -> V): V {
        val existing = remove(key)
        if (existing != null) {
            put(key, existing)
            return existing
        }
        val created = create()
        put(key, created)
        while (size > maxSize) {
            val oldest = keys.firstOrNull() ?: break
            remove(oldest)
        }
        return created
    }

    fun getUserSpaceState(uid: String, initialProfile: UserProfile? = null): UserSpaceCacheState {
        val state = userSpaceCaches.getOrPutLru(uid, MAX_CACHED_SPACES) {
            UserSpaceCacheState(initialProfile)
        }
        if (state.profileState.value == null && initialProfile != null) {
            state.profileState.value = initialProfile
        }
        return state
    }

    fun getTagDetailState(key: String): TagDetailCacheState =
        tagDetailCaches.getOrPutLru(key, MAX_CACHED_TAGS) { TagDetailCacheState() }

    fun getFollowUsersState(key: String, initialTab: Int): FollowUsersCacheState =
        followUsersCaches.getOrPutLru(key, MAX_CACHED_FOLLOW_LISTS) { FollowUsersCacheState(initialTab) }

    fun getThreadDetailState(key: String): ThreadDetailCacheState =
        threadDetailCaches.getOrPutLru(key, MAX_CACHED_THREADS) { ThreadDetailCacheState() }

    fun clearAuthCaches() {
        followPage = null
        followLoaded = false
        followPrefetchStarted = false
        followedAuthorUids.clear()
        userProfile = null
        profileLoaded = false
        profileError = null
        myThreadBuckets.clear()
        myReplyBuckets.clear()
        myFavoriteBuckets.clear()
        personalBuckets.clear()
        userSpaceCaches.clear()
        followUsersCaches.clear()
        threadDetailCaches.clear()
        messagesCache.clear()
        flushSnapshotNow(blocking = false)
    }

    fun clearAllCaches() {
        saveDebounceJob?.cancel()
        _selectedMainTab = 0
        homeBuckets.clear()
        restoredHomeScrolls.clear()
        boardsLoaded = false
        boardCategories = emptyList()
        boardThreadsMap.clear()
        boardTouchOrder.clear()
        restoredBoardScrolls.clear()
        threadMetaCache.clear()
        circlesLoaded = false
        circleCategories = emptyList()
        followPage = null
        followLoaded = false
        followPrefetchStarted = false
        followedAuthorUids.clear()
        userProfile = null
        profileLoaded = false
        profileError = null
        myThreadBuckets.clear()
        myReplyBuckets.clear()
        myFavoriteBuckets.clear()
        personalBuckets.clear()
        userSpaceCaches.clear()
        tagDetailCaches.clear()
        followUsersCaches.clear()
        threadDetailCaches.clear()
        messagesCache.clear()
        searchCache.resultsState.value = emptyList()
        searchCache.searchedState.value = false
        tabSnapshotStore.clearSnapshot()
    }

    companion object {
        private const val SAVE_DEBOUNCE_MS = 350L
        private const val MAX_PERSISTED_ITEMS = 100
        private const val MAX_PERSISTED_BOARDS = 10
        private const val MAX_CACHED_SPACES = 24
        private const val MAX_CACHED_TAGS = 20
        private const val MAX_CACHED_FOLLOW_LISTS = 12
        private const val MAX_CACHED_THREADS = 12
    }
}
