package com.sxsy.nativeapp.ui.state

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sxsy.nativeapp.SxsyApp
import com.sxsy.nativeapp.SxsyContainer
import com.sxsy.nativeapp.core.ScrollPositionSnapshot
import com.sxsy.nativeapp.core.SxsyTabSnapshot
import com.sxsy.nativeapp.data.AnnouncementDetailItem
import com.sxsy.nativeapp.data.BoardFilterOption
import com.sxsy.nativeapp.data.CollectionComment
import com.sxsy.nativeapp.data.CollectionDetailPage
import com.sxsy.nativeapp.data.CollectionFollower
import com.sxsy.nativeapp.data.CollectionPlazaOrder
import com.sxsy.nativeapp.data.CollectionSummary
import com.sxsy.nativeapp.data.CollectionTab
import com.sxsy.nativeapp.data.FavoriteBoardItem
import com.sxsy.nativeapp.data.FeedEventItem
import com.sxsy.nativeapp.data.FeedViewTab
import com.sxsy.nativeapp.data.ForumCategory
import com.sxsy.nativeapp.data.FriendUserItem
import com.sxsy.nativeapp.data.HomePageData
import com.sxsy.nativeapp.data.MessageUnreadCounts
import com.sxsy.nativeapp.data.NoticeItem
import com.sxsy.nativeapp.data.PmThreadItem
import com.sxsy.nativeapp.data.PostFloor
import com.sxsy.nativeapp.data.TagDetailPage
import com.sxsy.nativeapp.data.TagSummary
import com.sxsy.nativeapp.data.ThreadDetailPage
import com.sxsy.nativeapp.data.ThreadSummary
import com.sxsy.nativeapp.data.UserProfile
import com.sxsy.nativeapp.data.UserRepliesPage
import com.sxsy.nativeapp.data.UserReplyItem
import com.sxsy.nativeapp.data.UserSpacePage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class BoardThreadsCache(
    val boardName: String = "",
    val todayCount: String = "",
    val totalThreadsCount: String = "",
    val boardRank: String = "",
    val favoriteCountText: String = "",
    val formHash: String = "",
    val forumRules: String = "",
    val sortOptions: List<BoardFilterOption> = emptyList(),
    val typeOptions: List<BoardFilterOption> = emptyList(),
    val rewardOptions: List<BoardFilterOption> = emptyList(),
    val activeFilterUrl: String = "",
    val threads: List<ThreadSummary> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val loaded: Boolean = false
)

data class CollectionBucketCache(
    val items: List<CollectionSummary> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val loaded: Boolean = false
)

data class FeedBucketCache(
    val items: List<FeedEventItem> = emptyList(),
    val loaded: Boolean = false
)

data class PersonalThreadsCache(
    val items: List<ThreadSummary> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val loaded: Boolean = false
)

data class PersonalRepliesCache(
    val items: List<UserReplyItem> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val loaded: Boolean = false
)

/** In-memory navigation cache for UserSpaceScreen (paginated threads/replies + scroll position). */
class UserSpaceCacheState {
    val profileMetaState = mutableStateOf<UserSpacePage?>(null)
    val selectedTabState = mutableIntStateOf(0)
    val currentThreadPageState = mutableIntStateOf(1)
    val currentReplyPageState = mutableIntStateOf(1)
    val threadPages = mutableStateMapOf<Int, UserSpacePage>()
    val replyPages = mutableStateMapOf<Int, UserRepliesPage>()
    val gridState = LazyStaggeredGridState()
}

/** In-memory navigation cache for CollectionDetailScreen. */
class CollectionDetailCacheState {
    val detailState = mutableStateOf<CollectionDetailPage?>(null)
    val threadsState = mutableStateOf<List<ThreadSummary>>(emptyList())
    val pageState = mutableIntStateOf(1)
    val totalPagesState = mutableIntStateOf(1)
    val hasNextState = mutableStateOf(false)
    val isSubscribedState = mutableStateOf(false)
    val subTabState = mutableIntStateOf(0)
    val commentsState = mutableStateOf<List<CollectionComment>>(emptyList())
    val commentsLoadedState = mutableStateOf(false)
    val followersState = mutableStateOf<List<CollectionFollower>>(emptyList())
    val followersLoadedState = mutableStateOf(false)
    val gridState = LazyStaggeredGridState()
}

/** In-memory navigation cache for TagHubScreen. */
class TagHubCacheState {
    val tagsState = mutableStateOf<List<TagSummary>>(emptyList())
    val loadedState = mutableStateOf(false)
    val tag1State = mutableStateOf("")
    val tag2State = mutableStateOf("")
    val listState = LazyListState()

    fun clear() {
        tagsState.value = emptyList()
        loadedState.value = false
    }
}

/** In-memory navigation cache for TagDetailScreen. */
class TagDetailCacheState(initialSecondTag: String) {
    val secondTagInputState = mutableStateOf(initialSecondTag)
    val activeSecondTagState = mutableStateOf(initialSecondTag)
    val newestFirstState = mutableStateOf(true)
    val serverTotalPagesMap = mutableStateMapOf<String, Int>()
    val serverAscendingMap = mutableStateMapOf<String, Boolean>()
    val initializedKeys = mutableStateMapOf<String, Boolean>()
    val resumedBannerState = mutableStateOf<String?>(null)
    val lastAnchorTidState = mutableStateOf("")
    val buckets = mutableStateMapOf<String, TagDetailPage>()
    val gridState = LazyStaggeredGridState()
}

/** In-memory navigation cache for SearchScreen. */
class SearchCacheState {
    val queryState = mutableStateOf("")
    val selectedOrderState = mutableStateOf("dateline")
    val searchIdState = mutableStateOf("")
    val resultsState = mutableStateOf<List<ThreadSummary>>(emptyList())
    val noticeMessageState = mutableStateOf<String?>(null)
    val pageState = mutableIntStateOf(1)
    val totalPagesState = mutableIntStateOf(1)
    val hasNextState = mutableStateOf(false)
    val searchedState = mutableStateOf(false)
    val gridState = LazyStaggeredGridState()

    fun clear() {
        searchIdState.value = ""
        resultsState.value = emptyList()
        noticeMessageState.value = null
        pageState.intValue = 1
        totalPagesState.intValue = 1
        hasNextState.value = false
        searchedState.value = false
    }
}

/** In-memory navigation cache for FriendsScreen. */
class FriendsCacheState {
    val selectedIdxState = mutableIntStateOf(0)
    val buckets = mutableStateMapOf<String, List<FriendUserItem>>()
    val listStates = mutableMapOf<String, LazyListState>()

    fun getListState(key: String): LazyListState =
        listStates.getOrPut(key) { LazyListState() }

    fun clear() {
        selectedIdxState.intValue = 0
        buckets.clear()
        listStates.clear()
    }
}

/** In-memory navigation cache for MessagesScreen. */
class MessagesCacheState {
    val tabIdxState = mutableIntStateOf(0)
    val initializedUnreadState = mutableStateOf(false)
    val unreadCountsState = mutableStateOf(MessageUnreadCounts())
    val loadedCounts = mutableStateMapOf<String, Int>()
    val visitedKeys = mutableStateMapOf<String, Boolean>()
    val pmBuckets = mutableStateMapOf<String, List<PmThreadItem>>()
    val noticesState = mutableStateOf<List<NoticeItem>>(emptyList())
    val noticesLoadedState = mutableStateOf(false)
    val gridStates = mutableMapOf<String, LazyStaggeredGridState>()

    fun getGridState(key: String): LazyStaggeredGridState =
        gridStates.getOrPut(key) { LazyStaggeredGridState() }

    fun clear() {
        tabIdxState.intValue = 0
        initializedUnreadState.value = false
        unreadCountsState.value = MessageUnreadCounts()
        loadedCounts.clear()
        visitedKeys.clear()
        pmBuckets.clear()
        noticesState.value = emptyList()
        noticesLoadedState.value = false
        gridStates.clear()
    }
}

/** In-memory navigation cache for AnnouncementsScreen. */
class AnnouncementsCacheState {
    val itemsState = mutableStateOf<List<AnnouncementDetailItem>>(emptyList())
    val loadedState = mutableStateOf(false)
    val listState = LazyListState()

    fun clear() {
        itemsState.value = emptyList()
        loadedState.value = false
    }
}

/** In-memory navigation cache for ThreadDetailScreen (preserves unlocked attachments + exact scroll on back). */
class ThreadDetailCacheState(initialShowResume: Boolean) {
    val detailState = mutableStateOf<ThreadDetailPage?>(null)
    val cachedMainPostState = mutableStateOf<PostFloor?>(null)
    val currentPageState = mutableIntStateOf(1)
    val showCommentsState = mutableStateOf(false)
    val onlyOpModeState = mutableStateOf(false)
    val orderDescState = mutableStateOf(false)
    val treeModeState = mutableStateOf(true)
    val threadFavoritedState = mutableStateOf(false)
    val showResumeBannerState = mutableStateOf(initialShowResume)
    val mainListState = LazyListState()
    val commentListState = LazyListState()
}

class MainTabViewModel(
    val container: SxsyContainer = SxsyApp.instance
) : ViewModel() {

    private val repo = container.repository
    private val cookieStore = container.cookieStore
    private val settingsStore = container.settingsStore
    private val tabSnapshotStore = container.tabSnapshotStore

    private val initialSnapshot: SxsyTabSnapshot? = if (cookieStore.isLoggedIn.value) {
        runCatching {
            tabSnapshotStore.loadSnapshot(settingsStore.activeBaseUrl())
        }.getOrNull()
    } else {
        null
    }

    private val restoredBoardScrolls = mutableMapOf<String, ScrollPositionSnapshot>()
    private val restoredCollectionScrolls = mutableMapOf<String, ScrollPositionSnapshot>()
    private val restoredFeedScrolls = mutableMapOf<String, ScrollPositionSnapshot>()
    private val boardTouchOrder = LinkedHashSet<String>()
    private var saveDebounceJob: Job? = null
    private var hydrating = true

    // Top-level bottom/rail tab selection (0=首页, 1=版块, 2=淘帖, 3=动态, 4=我的)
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

    // --- Tab 0: Home ---
    var homeData by mutableStateOf<HomePageData?>(null)
    private var _homeRankTabIndex by mutableIntStateOf(0)
    var homeRankTabIndex: Int
        get() = _homeRankTabIndex
        set(value) {
            val clamped = value.coerceAtLeast(0)
            if (_homeRankTabIndex != clamped) {
                _homeRankTabIndex = clamped
                scheduleSnapshotSave()
            }
        }
    var homeLoading by mutableStateOf(false)
    var homeRefreshing by mutableStateOf(false)
    var homeError by mutableStateOf<Throwable?>(null)
    val homeListState = LazyListState(
        firstVisibleItemIndex = initialSnapshot?.homeListScroll?.index?.coerceAtLeast(0) ?: 0,
        firstVisibleItemScrollOffset = initialSnapshot?.homeListScroll?.offset?.coerceAtLeast(0) ?: 0
    )

    fun ensureHomeLoaded() {
        if (!cookieStore.isLoggedIn.value) return
        if (homeData != null || homeLoading) return
        loadHome(isRefresh = false)
    }

    fun loadHome(isRefresh: Boolean = false) {
        if (!cookieStore.isLoggedIn.value) return
        viewModelScope.launch {
            if (isRefresh) homeRefreshing = true else homeLoading = true
            homeError = null
            runCatching { repo.fetchHomePage() }
                .onSuccess { data ->
                    homeData = data
                    data.signIn?.let { s ->
                        val hint = s.metaText.ifBlank { s.statusText }
                        container.syncSignInStatus(s.isSigned, hint)
                    }
                    if (_homeRankTabIndex >= data.tabs.size) _homeRankTabIndex = 0
                    if (data.categories.isNotEmpty()) {
                        boardCategories = data.categories
                        boardsLoaded = true
                        ensureDefaultSelectedBoard(data.categories)
                    }
                    scheduleSnapshotSave()
                }
                .onFailure {
                    if (homeData == null) homeError = it
                }
            homeLoading = false
            homeRefreshing = false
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

    val boardThreadsMap = mutableStateMapOf<String, BoardThreadsCache>()
    val boardGridStates = mutableMapOf<String, LazyStaggeredGridState>()

    fun putBoardThreads(fid: String, cache: BoardThreadsCache) {
        boardThreadsMap[fid] = cache
        boardTouchOrder.remove(fid)
        boardTouchOrder.add(fid)
        scheduleSnapshotSave()
    }

    fun removeBoardThreads(fid: String) {
        boardThreadsMap.remove(fid)
        boardTouchOrder.remove(fid)
        restoredBoardScrolls.remove(fid)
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

    private fun ensureDefaultSelectedBoard(list: List<ForumCategory>) {
        if (_selectedBoardFid.isBlank()) {
            val first = list.firstOrNull()?.boards?.firstOrNull()
            if (first != null) {
                _selectedBoardFid = first.fid
                _selectedBoardName = first.name
            }
        }
    }

    fun ensureBoardsLoaded() {
        if (!cookieStore.isLoggedIn.value) return
        if (boardsLoaded && boardCategories.isNotEmpty()) return
        loadBoards(isRefresh = false)
    }

    fun loadBoards(isRefresh: Boolean = false) {
        if (!cookieStore.isLoggedIn.value) return
        viewModelScope.launch {
            if (isRefresh) boardsRefreshing = true else boardsLoading = true
            boardsError = null
            runCatching { repo.fetchForumList() }
                .onSuccess { list ->
                    boardCategories = list
                    boardsLoaded = true
                    ensureDefaultSelectedBoard(list)
                    scheduleSnapshotSave()
                }
                .onFailure {
                    if (boardCategories.isEmpty()) boardsError = it
                }
            boardsLoading = false
            boardsRefreshing = false
        }
    }

    // --- Tab 2: Collections (淘帖) ---
    private var _collectionTabIndex by mutableIntStateOf(0)
    var collectionTabIndex: Int
        get() = _collectionTabIndex
        set(value) {
            val clamped = value.coerceIn(0, CollectionTab.entries.lastIndex)
            if (_collectionTabIndex != clamped) {
                _collectionTabIndex = clamped
                scheduleSnapshotSave()
            }
        }
    private var _collectionPlazaOrder by mutableStateOf(CollectionPlazaOrder.LATEST)
    var collectionPlazaOrder: CollectionPlazaOrder
        get() = _collectionPlazaOrder
        set(value) {
            if (_collectionPlazaOrder != value) {
                _collectionPlazaOrder = value
                scheduleSnapshotSave()
            }
        }
    private var _myCollectionFilter by mutableStateOf("all") // "all", "mysubscribe", "mycreate", "myteam"
    var myCollectionFilter: String
        get() = _myCollectionFilter
        set(value) {
            if (_myCollectionFilter != value) {
                _myCollectionFilter = value
                scheduleSnapshotSave()
            }
        }
    val collectionBuckets = mutableStateMapOf<String, CollectionBucketCache>()
    val collectionGridStates = mutableMapOf<String, LazyStaggeredGridState>()
    var collectionLoading by mutableStateOf(false)
    var collectionRefreshing by mutableStateOf(false)
    var collectionLoadingMore by mutableStateOf(false)
    var collectionError by mutableStateOf<Throwable?>(null)

    fun collectionBucketKey(
        tabIndex: Int = collectionTabIndex,
        order: CollectionPlazaOrder = collectionPlazaOrder
    ): String {
        val tab = CollectionTab.entries[tabIndex]
        return if (tab == CollectionTab.ALL) "${tab.key}_${order.key}" else tab.key
    }

    fun getCollectionGridState(key: String): LazyStaggeredGridState =
        collectionGridStates.getOrPut(key) {
            val saved = restoredCollectionScrolls[key]
            LazyStaggeredGridState(
                initialFirstVisibleItemIndex = saved?.index?.coerceAtLeast(0) ?: 0,
                initialFirstVisibleItemOffset = saved?.offset?.coerceAtLeast(0) ?: 0
            )
        }

    fun ensureCollectionLoaded(
        tabIndex: Int = collectionTabIndex,
        order: CollectionPlazaOrder = collectionPlazaOrder
    ) {
        if (!cookieStore.isLoggedIn.value) return
        val key = collectionBucketKey(tabIndex, order)
        if (collectionBuckets[key]?.loaded == true) return
        loadCollections(tabIndex = tabIndex, order = order, page = 1, append = false)
    }

    fun loadCollections(
        tabIndex: Int = collectionTabIndex,
        order: CollectionPlazaOrder = collectionPlazaOrder,
        page: Int = 1,
        append: Boolean = false,
        isRefresh: Boolean = false
    ) {
        if (!cookieStore.isLoggedIn.value) return
        val tab = CollectionTab.entries[tabIndex]
        val key = collectionBucketKey(tabIndex, order)
        val prev = collectionBuckets[key]
        viewModelScope.launch {
            val isPageSwitch = !isRefresh && !append && !prev?.items.isNullOrEmpty()
            when {
                isRefresh -> collectionRefreshing = true
                append || isPageSwitch -> collectionLoadingMore = true
                else -> collectionLoading = true
            }
            collectionError = null
            runCatching { repo.fetchCollections(tab, page, order) }
                .onSuccess { res ->
                    val merged = if (append && prev != null) {
                        val seen = prev.items.map { it.ctid }.toHashSet()
                        prev.items + res.items.filter { seen.add(it.ctid) }
                    } else {
                        res.items
                    }
                    collectionBuckets[key] = CollectionBucketCache(
                        items = merged,
                        page = res.page,
                        totalPages = res.totalPages,
                        hasNext = res.hasNext,
                        loaded = true
                    )
                    if (!append) {
                        getCollectionGridState(key).scrollToItem(0)
                    }
                    scheduleSnapshotSave()
                }
                .onFailure {
                    if (!append && prev?.items.isNullOrEmpty()) collectionError = it
                }
            collectionLoading = false
            collectionRefreshing = false
            collectionLoadingMore = false
        }
    }

    fun invalidateMyCollections() {
        collectionBuckets.remove(CollectionTab.MY.key)
        loadCollections(tabIndex = CollectionTab.MY.ordinal, page = 1, append = false, isRefresh = false)
    }

    // --- Tab 3: Feed (动态) ---
    private var _feedTabIndex by mutableIntStateOf(0)
    var feedTabIndex: Int
        get() = _feedTabIndex
        set(value) {
            val clamped = value.coerceIn(0, FeedViewTab.entries.lastIndex)
            if (_feedTabIndex != clamped) {
                _feedTabIndex = clamped
                scheduleSnapshotSave()
            }
        }
    val feedBuckets = mutableStateMapOf<String, FeedBucketCache>()
    val feedListStates = mutableMapOf<String, LazyListState>()
    var feedLoading by mutableStateOf(false)
    var feedRefreshing by mutableStateOf(false)
    var feedError by mutableStateOf<Throwable?>(null)

    fun getFeedListState(key: String): LazyListState =
        feedListStates.getOrPut(key) {
            val saved = restoredFeedScrolls[key]
            LazyListState(
                firstVisibleItemIndex = saved?.index?.coerceAtLeast(0) ?: 0,
                firstVisibleItemScrollOffset = saved?.offset?.coerceAtLeast(0) ?: 0
            )
        }

    fun ensureFeedLoaded(tabIndex: Int = feedTabIndex) {
        if (!cookieStore.isLoggedIn.value) return
        val tab = FeedViewTab.entries[tabIndex]
        if (feedBuckets[tab.key]?.loaded == true) return
        loadFeed(tabIndex = tabIndex, isRefresh = false)
    }

    fun loadFeed(tabIndex: Int = feedTabIndex, isRefresh: Boolean = false) {
        if (!cookieStore.isLoggedIn.value) return
        val tab = FeedViewTab.entries[tabIndex]
        viewModelScope.launch {
            if (isRefresh) feedRefreshing = true else feedLoading = true
            feedError = null
            runCatching { repo.fetchFeedHome(tab) }
                .onSuccess { items ->
                    feedBuckets[tab.key] = FeedBucketCache(items = items, loaded = true)
                    if (isRefresh) getFeedListState(tab.key).scrollToItem(0)
                    scheduleSnapshotSave()
                }
                .onFailure {
                    if (feedBuckets[tab.key]?.items.isNullOrEmpty()) feedError = it
                }
            feedLoading = false
            feedRefreshing = false
        }
    }

    // --- Tab 4: Profile (我的) ---
    var userProfile by mutableStateOf<UserProfile?>(null)
    var profileLoaded by mutableStateOf(false)
    private var _profileSubTabIdx by mutableIntStateOf(0)
    var profileSubTabIdx: Int
        get() = _profileSubTabIdx
        set(value) {
            val clamped = value.coerceIn(0, 4)
            if (_profileSubTabIdx != clamped) {
                _profileSubTabIdx = clamped
                scheduleSnapshotSave()
            }
        }
    private var _profileFavoriteSubTab by mutableIntStateOf(0)
    var profileFavoriteSubTab: Int
        get() = _profileFavoriteSubTab
        set(value) {
            val clamped = value.coerceIn(0, 3)
            if (_profileFavoriteSubTab != clamped) {
                _profileFavoriteSubTab = clamped
                scheduleSnapshotSave()
            }
        }
    private var _profileHistoryFilter by mutableIntStateOf(0)
    var profileHistoryFilter: Int
        get() = _profileHistoryFilter
        set(value) {
            val clamped = value.coerceIn(0, 3)
            if (_profileHistoryFilter != clamped) {
                _profileHistoryFilter = clamped
                scheduleSnapshotSave()
            }
        }
    val personalBuckets = mutableStateMapOf<String, PersonalThreadsCache>()
    var personalReplies by mutableStateOf(PersonalRepliesCache())
    var favoriteForums by mutableStateOf<List<FavoriteBoardItem>>(emptyList())
    var favoriteForumsLoaded by mutableStateOf(false)
    var profileListLoading by mutableStateOf(false)
    var profileLoadingMore by mutableStateOf(false)
    var profileRefreshing by mutableStateOf(false)
    var profileError by mutableStateOf<Throwable?>(null)
    val profileGridState = LazyStaggeredGridState(
        initialFirstVisibleItemIndex = initialSnapshot?.profileScroll?.index?.coerceAtLeast(0) ?: 0,
        initialFirstVisibleItemOffset = initialSnapshot?.profileScroll?.offset?.coerceAtLeast(0) ?: 0
    )

    init {
        hydrateFromSnapshot(initialSnapshot)
        hydrating = false
    }

    private fun hydrateFromSnapshot(snap: SxsyTabSnapshot?) {
        if (snap == null || !cookieStore.isLoggedIn.value) return
        runCatching {
            _selectedMainTab = snap.selectedMainTab.coerceIn(0, 4)

            // Tab 0: Home
            snap.homeData?.let { data ->
                homeData = data
                _homeRankTabIndex = snap.homeRankTabIndex.coerceIn(0, (data.tabs.size - 1).coerceAtLeast(0))
            }

            // Tab 1: Boards & per-fid thread cache
            val cats = snap.boardCategories.orEmpty()
            if (cats.isNotEmpty()) {
                boardCategories = cats
                boardsLoaded = true
            }
            _selectedBoardFid = snap.selectedBoardFid.orEmpty()
            _selectedBoardName = snap.selectedBoardName.orEmpty()
            if (_selectedBoardFid.isBlank() && cats.isNotEmpty()) {
                ensureDefaultSelectedBoard(cats)
            }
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

            // Tab 2: Collections (淘帖)
            _collectionTabIndex = snap.collectionTabIndex.coerceIn(0, CollectionTab.entries.lastIndex)
            _collectionPlazaOrder = CollectionPlazaOrder.entries.firstOrNull {
                it.name == snap.collectionPlazaOrderName
            } ?: CollectionPlazaOrder.LATEST
            _myCollectionFilter = snap.myCollectionFilter.orEmpty().ifBlank { "all" }
            snap.collectionBuckets.orEmpty().forEach { (key, bucket) ->
                val items = bucket.items.orEmpty()
                if (items.isNotEmpty() || bucket.loaded) {
                    collectionBuckets[key] = bucket.copy(items = items, loaded = true)
                }
            }
            restoredCollectionScrolls.putAll(snap.collectionGridScrolls.orEmpty())

            // Tab 3: Feed (动态)
            _feedTabIndex = snap.feedTabIndex.coerceIn(0, FeedViewTab.entries.lastIndex)
            snap.feedBuckets.orEmpty().forEach { (key, bucket) ->
                val items = bucket.items.orEmpty()
                if (items.isNotEmpty() || bucket.loaded) {
                    feedBuckets[key] = bucket.copy(items = items, loaded = true)
                }
            }
            restoredFeedScrolls.putAll(snap.feedListScrolls.orEmpty())

            // Tab 4: Profile (我的)
            snap.userProfile?.let { profile ->
                userProfile = profile
                profileLoaded = true
                if (profile.username.isNotBlank()) {
                    container.syncProfileMeta(profile.username, profile.uid, profile.avatar)
                }
            }
            _profileSubTabIdx = snap.profileSubTabIdx.coerceIn(0, 4)
            _profileFavoriteSubTab = snap.profileFavoriteSubTab.coerceIn(0, 3)
            _profileHistoryFilter = snap.profileHistoryFilter.coerceIn(0, 3)
            snap.personalBuckets.orEmpty().forEach { (key, bucket) ->
                val items = bucket.items.orEmpty()
                if (items.isNotEmpty() || bucket.loaded) {
                    personalBuckets[key] = bucket.copy(items = items, loaded = true)
                }
            }
            snap.personalReplies?.let { replies ->
                val items = replies.items.orEmpty()
                if (replies.loaded || items.isNotEmpty()) {
                    personalReplies = replies.copy(items = items, loaded = true)
                }
            }
            val favForums = snap.favoriteForums.orEmpty()
            if (snap.favoriteForumsLoaded || favForums.isNotEmpty()) {
                favoriteForums = favForums
                favoriteForumsLoaded = true
            }
        }
    }

    fun scheduleSnapshotSave() {
        if (hydrating || !cookieStore.isLoggedIn.value) return
        saveDebounceJob?.cancel()
        saveDebounceJob = viewModelScope.launch {
            delay(SAVE_DEBOUNCE_MS)
            val snap = captureSnapshot()
            tabSnapshotStore.saveSnapshotAsync(snap)
        }
    }

    fun flushSnapshotNow(blocking: Boolean = false) {
        if (hydrating || !cookieStore.isLoggedIn.value) return
        saveDebounceJob?.cancel()
        val snap = captureSnapshot()
        if (blocking) {
            tabSnapshotStore.saveSnapshotSync(snap)
        } else {
            tabSnapshotStore.saveSnapshotAsync(snap)
        }
    }

    private fun captureSnapshot(): SxsyTabSnapshot {
        val orderedFids = LinkedHashSet<String>()
        boardTouchOrder.forEach { fid -> if (boardThreadsMap.containsKey(fid)) orderedFids.add(fid) }
        boardThreadsMap.keys.forEach { fid -> orderedFids.add(fid) }
        val keptFids = orderedFids.toList().takeLast(MAX_PERSISTED_BOARDS).toMutableSet()
        if (_selectedBoardFid.isNotBlank() && boardThreadsMap.containsKey(_selectedBoardFid)) {
            keptFids.add(_selectedBoardFid)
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

        val cappedCollections = LinkedHashMap<String, CollectionBucketCache>(collectionBuckets.size)
        collectionBuckets.forEach { (key, bucket) ->
            if (bucket.loaded || bucket.items.isNotEmpty()) {
                cappedCollections[key] = bucket.copy(items = bucket.items.take(MAX_PERSISTED_ITEMS), loaded = true)
            }
        }
        val mergedCollectionScrolls = LinkedHashMap<String, ScrollPositionSnapshot>(restoredCollectionScrolls)
        collectionGridStates.forEach { (key, state) ->
            mergedCollectionScrolls[key] = ScrollPositionSnapshot(
                index = state.firstVisibleItemIndex,
                offset = state.firstVisibleItemScrollOffset
            )
        }

        val cappedFeeds = LinkedHashMap<String, FeedBucketCache>(feedBuckets.size)
        feedBuckets.forEach { (key, bucket) ->
            if (bucket.loaded || bucket.items.isNotEmpty()) {
                cappedFeeds[key] = bucket.copy(items = bucket.items.take(MAX_PERSISTED_ITEMS), loaded = true)
            }
        }
        val mergedFeedScrolls = LinkedHashMap<String, ScrollPositionSnapshot>(restoredFeedScrolls)
        feedListStates.forEach { (key, state) ->
            mergedFeedScrolls[key] = ScrollPositionSnapshot(
                index = state.firstVisibleItemIndex,
                offset = state.firstVisibleItemScrollOffset
            )
        }

        val cappedPersonal = LinkedHashMap<String, PersonalThreadsCache>(personalBuckets.size)
        personalBuckets.forEach { (key, bucket) ->
            if (bucket.loaded || bucket.items.isNotEmpty()) {
                cappedPersonal[key] = bucket.copy(items = bucket.items.take(MAX_PERSISTED_ITEMS), loaded = true)
            }
        }
        val cappedReplies = if (personalReplies.loaded || personalReplies.items.isNotEmpty()) {
            personalReplies.copy(items = personalReplies.items.take(MAX_PERSISTED_ITEMS), loaded = true)
        } else {
            PersonalRepliesCache()
        }

        return SxsyTabSnapshot(
            schemaVersion = SxsyTabSnapshot.SCHEMA_VERSION,
            baseUrl = settingsStore.activeBaseUrl(),
            savedAtMs = System.currentTimeMillis(),
            selectedMainTab = _selectedMainTab,
            homeData = homeData,
            homeRankTabIndex = _homeRankTabIndex,
            homeListScroll = ScrollPositionSnapshot(
                index = homeListState.firstVisibleItemIndex,
                offset = homeListState.firstVisibleItemScrollOffset
            ),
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
            collectionTabIndex = _collectionTabIndex,
            collectionPlazaOrderName = _collectionPlazaOrder.name,
            myCollectionFilter = _myCollectionFilter,
            collectionBuckets = cappedCollections,
            collectionGridScrolls = mergedCollectionScrolls,
            feedTabIndex = _feedTabIndex,
            feedBuckets = cappedFeeds,
            feedListScrolls = mergedFeedScrolls,
            userProfile = userProfile,
            profileLoaded = profileLoaded && userProfile != null,
            profileSubTabIdx = _profileSubTabIdx,
            profileFavoriteSubTab = _profileFavoriteSubTab,
            profileHistoryFilter = _profileHistoryFilter,
            personalBuckets = cappedPersonal,
            personalReplies = cappedReplies,
            favoriteForums = favoriteForums,
            favoriteForumsLoaded = favoriteForumsLoaded,
            profileScroll = ScrollPositionSnapshot(
                index = profileGridState.firstVisibleItemIndex,
                offset = profileGridState.firstVisibleItemScrollOffset
            )
        )
    }

    fun ensureProfileLoaded(typeKey: String) {
        if (!cookieStore.isLoggedIn.value) {
            clearAuthCaches()
            return
        }
        val needProfile = !profileLoaded
        val needRemoteList = when (typeKey) {
            "favorite" -> personalBuckets["favorite"]?.loaded != true || !favoriteForumsLoaded
            "thread" -> personalBuckets["thread"]?.loaded != true
            "reply" -> !personalReplies.loaded
            else -> false
        }
        if (!needProfile && !needRemoteList) return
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
                "favorite" -> !personalBuckets["favorite"]?.items.isNullOrEmpty()
                "thread" -> !personalBuckets["thread"]?.items.isNullOrEmpty()
                "reply" -> personalReplies.items.isNotEmpty()
                else -> false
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
                "favorite" -> {
                    val prev = personalBuckets["favorite"]
                    runCatching { repo.fetchUserFavoritesPage(page) }
                        .onSuccess { res ->
                            val merged = if (append && prev != null) {
                                val seen = prev.items.map { it.tid }.toHashSet()
                                prev.items + res.items.filter { seen.add(it.tid) }
                            } else {
                                res.items
                            }
                            personalBuckets["favorite"] = PersonalThreadsCache(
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
                    if (!append && !isPageSwitch) {
                        runCatching { repo.fetchUserFavoriteForums() }.onSuccess {
                            favoriteForums = it
                            favoriteForumsLoaded = true
                        }
                        if (collectionBuckets[CollectionTab.MY.key]?.loaded != true || isRefresh) {
                            runCatching { repo.fetchCollections(CollectionTab.MY, 1) }.onSuccess { res ->
                                collectionBuckets[CollectionTab.MY.key] = CollectionBucketCache(
                                    items = res.items,
                                    page = res.page,
                                    totalPages = res.totalPages,
                                    hasNext = res.hasNext,
                                    loaded = true
                                )
                            }
                        }
                    }
                }

                "thread" -> {
                    val prev = personalBuckets["thread"]
                    runCatching { repo.fetchUserThreadsPage(uid = uid, page = page) }
                        .onSuccess { res ->
                            val merged = if (append && prev != null) {
                                val seen = prev.items.map { it.tid }.toHashSet()
                                prev.items + res.items.filter { seen.add(it.tid) }
                            } else {
                                res.items
                            }
                            personalBuckets["thread"] = PersonalThreadsCache(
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
                    val prev = personalReplies
                    runCatching { repo.fetchUserRepliesPage(uid = uid, page = page) }
                        .onSuccess { res ->
                            val merged = if (append) {
                                val seen = prev.items.map { "${it.tid}_${it.pid}" }.toHashSet()
                                prev.items + res.items.filter { seen.add("${it.tid}_${it.pid}") }
                            } else {
                                res.items
                            }
                            personalReplies = PersonalRepliesCache(
                                items = merged,
                                page = res.page,
                                totalPages = res.totalPages,
                                hasNext = res.hasNext,
                                loaded = true
                            )
                            if (isPageSwitch) profileGridState.scrollToItem(0)
                        }
                        .onFailure {
                            if (!append && prev.items.isEmpty()) profileError = it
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
                userProfile?.let { cur ->
                    userProfile = cur.copy(unreadCounts = counts)
                    scheduleSnapshotSave()
                }
            }
        }
    }

    fun retryFailedTabsIfAny() {
        if (!cookieStore.isLoggedIn.value) return
        if (homeError != null && homeData == null && !homeLoading) loadHome(isRefresh = false)
        if (boardsError != null && boardCategories.isEmpty() && !boardsLoading) loadBoards(isRefresh = false)
        val colKey = collectionBucketKey()
        if (collectionError != null && collectionBuckets[colKey]?.items.isNullOrEmpty() && !collectionLoading) {
            loadCollections(tabIndex = collectionTabIndex, order = collectionPlazaOrder, page = 1, append = false)
        }
        val fTab = FeedViewTab.entries[feedTabIndex]
        if (feedError != null && feedBuckets[fTab.key]?.items.isNullOrEmpty() && !feedLoading) {
            loadFeed(tabIndex = feedTabIndex, isRefresh = false)
        }
        if (profileError != null && userProfile == null && !profileListLoading) {
            val key = com.sxsy.nativeapp.ui.screens.PERSONAL_TAB_KEYS.getOrElse(profileSubTabIdx) { "thread" }
            loadProfile(typeKey = key, isRefresh = false, forceProfile = true)
        }
        val emptyKeys = threadDetailCaches.entries
            .filter { (_, cache) ->
                val d = cache.detailState.value
                val mp = cache.cachedMainPostState.value ?: d?.mainPost
                d != null && (mp == null || (mp.blocks.isEmpty() && mp.attachments.isEmpty() && d.purchaseInfo == null))
            }
            .map { it.key }
        emptyKeys.forEach { threadDetailCaches.remove(it) }
    }

    // --- Secondary Screen In-Memory Navigation Caches (survive push/pop with exact scroll position) ---
    private val userSpaceCaches = LinkedHashMap<String, UserSpaceCacheState>()
    private val collectionDetailCaches = LinkedHashMap<String, CollectionDetailCacheState>()
    private val tagDetailCaches = LinkedHashMap<String, TagDetailCacheState>()
    private val threadDetailCaches = LinkedHashMap<String, ThreadDetailCacheState>()
    val tagHubCache = TagHubCacheState()
    val searchCache = SearchCacheState()
    val friendsCache = FriendsCacheState()
    val messagesCache = MessagesCacheState()
    val announcementsCache = AnnouncementsCacheState()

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

    fun getUserSpaceState(uid: String): UserSpaceCacheState =
        userSpaceCaches.getOrPutLru(uid, MAX_CACHED_SPACES) { UserSpaceCacheState() }

    fun getCollectionDetailState(ctid: String): CollectionDetailCacheState =
        collectionDetailCaches.getOrPutLru(ctid, MAX_CACHED_COLLECTIONS) { CollectionDetailCacheState() }

    fun getTagDetailState(key: String, initialSecondTag: String): TagDetailCacheState =
        tagDetailCaches.getOrPutLru(key, MAX_CACHED_TAGS) { TagDetailCacheState(initialSecondTag) }

    fun getThreadDetailState(key: String, initialShowResume: Boolean): ThreadDetailCacheState =
        threadDetailCaches.getOrPutLru(key, MAX_CACHED_THREADS) { ThreadDetailCacheState(initialShowResume) }

    fun clearAuthCaches() {
        saveDebounceJob?.cancel()
        _selectedMainTab = 0
        homeData = null
        homeError = null
        boardsLoaded = false
        boardCategories = emptyList()
        boardsError = null
        boardThreadsMap.clear()
        boardTouchOrder.clear()
        restoredBoardScrolls.clear()
        collectionBuckets.clear()
        restoredCollectionScrolls.clear()
        collectionError = null
        feedBuckets.clear()
        restoredFeedScrolls.clear()
        feedError = null
        userProfile = null
        profileLoaded = false
        profileError = null
        personalBuckets.clear()
        personalReplies = PersonalRepliesCache()
        favoriteForums = emptyList()
        favoriteForumsLoaded = false
        userSpaceCaches.clear()
        collectionDetailCaches.clear()
        tagDetailCaches.clear()
        threadDetailCaches.clear()
        tagHubCache.clear()
        searchCache.clear()
        friendsCache.clear()
        messagesCache.clear()
        announcementsCache.clear()
        tabSnapshotStore.clearSnapshot()
    }

    fun clearAllCaches() {
        clearAuthCaches()
    }

    companion object {
        private const val SAVE_DEBOUNCE_MS = 350L
        private const val MAX_PERSISTED_ITEMS = 100
        private const val MAX_PERSISTED_BOARDS = 10
        private const val MAX_CACHED_SPACES = 24
        private const val MAX_CACHED_COLLECTIONS = 20
        private const val MAX_CACHED_TAGS = 20
        private const val MAX_CACHED_THREADS = 12
    }
}
