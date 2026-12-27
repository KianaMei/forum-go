package com.chunman.nativeapp.data

import androidx.compose.runtime.Immutable
import com.google.gson.annotations.SerializedName

// --- /app/vue/api.php JSON DTOs ---

data class VueApiResponse<T>(
    val success: Boolean = false,
    val message: String? = null,
    val data: T? = null,
    val total: Int = 0,
    val page: Int = 1,
    val pageSize: Int = 20,
    val totalPages: Int = 1
)

data class VuePostDto(
    val id: String = "",
    val authorid: String = "",
    val fid: String = "",
    val author: VueAuthorDto? = null,
    val title: String = "",
    val images: List<String>? = null,
    val board: String = "",
    val tags: List<String>? = null,
    val stats: VueStatsDto? = null,
    val timestamp: String = "",
    val time: Long = 0L,
    val postTime: Long = 0L,
    val isgroup: String = "0",
    val category: String = "",
    val isBlacklisted: Boolean = false
)

data class VueAuthorDto(
    val name: String = "",
    val avatar: String = ""
)

data class VueStatsDto(
    val likes: Int = 0,
    val comments: Int = 0,
    val views: Int = 0
)

// --- Domain Models ---

@Immutable
data class FeedPost(
    val tid: String,
    val fid: String,
    val title: String,
    val authorName: String,
    val authorId: String,
    val authorAvatar: String,
    val boardName: String,
    val tags: List<String>,
    val images: List<String>,
    val likes: Int,
    val comments: Int,
    val views: Int,
    val timestamp: String
)

@Immutable
data class FeedPage(
    val items: List<FeedPost>,
    val page: Int,
    val totalPages: Int,
    val message: String? = null
)

@Immutable
data class ForumCategory(
    val gid: String,
    val name: String,
    val boards: List<ForumBoard>
)

@Immutable
data class ForumBoard(
    val fid: String,
    val name: String,
    val iconUrl: String,
    val todayPosts: String,
    val totalPosts: String
)

@Immutable
data class ThreadSummary(
    val tid: String,
    val title: String,
    val authorName: String,
    val authorUid: String,
    val authorAvatar: String,
    val authorLevel: String,
    val timeText: String,
    val viewsText: String,
    val likesCount: String,
    val repliesCount: String,
    val thumbnails: List<String>,
    val isPinned: Boolean = false,
    val fid: String = "",
    val boardName: String = "",
    val categoryName: String = "",
    val tags: List<ThreadTag> = emptyList(),
    val wordCount: Int = 0
)

@Immutable
data class ThreadListPage(
    val fid: String,
    val boardName: String,
    val threads: List<ThreadSummary>,
    val page: Int,
    val totalPages: Int,
    val hasNext: Boolean
)

@Immutable
sealed interface ContentBlock {
    @Immutable data class Paragraph(val text: String) : ContentBlock
    @Immutable data class Image(val url: String) : ContentBlock
    @Immutable data class Quote(val text: String) : ContentBlock
    @Immutable data class Link(val label: String, val url: String) : ContentBlock
    @Immutable data class PaywallNotice(val message: String) : ContentBlock
}

@Immutable
data class PurchaseInfo(
    val title: String,
    val priceText: String,
    val buyersText: String,
    val notes: String,
    val confirmMessage: String,
    val actionUrl: String,
    val formHash: String,
    val tid: String,
    val pid: String,
    val canPurchase: Boolean,
    val blockReason: String,
    val isVideo: Boolean
)

@Immutable
data class PurchaseResult(
    val success: Boolean,
    val message: String
)

@Immutable
data class ActionResult(
    val success: Boolean,
    val message: String,
    val requiresWebFallback: Boolean = false,
    val requiresCaptcha: Boolean = false
)

@Immutable
data class FavoriteResult(
    val success: Boolean,
    val isFavorited: Boolean,
    val message: String
)

@Immutable
data class FollowToggleResult(
    val success: Boolean,
    val isFollowing: Boolean,
    val message: String
)

@Immutable
data class ThreadTag(
    val name: String,
    val url: String
)

@Immutable
data class ThreadMeta(
    val tid: String,
    val fid: String = "",
    val boardName: String = "",
    val categoryName: String = "",
    val tags: List<ThreadTag> = emptyList(),
    val viewsText: String = "",
    val repliesCount: Int = 0,
    val likesCount: Int = 0,
    val wordCount: Int = 0,
    val authorUid: String = "",
    val thumbnails: List<String> = emptyList(),
    val hasImagesChecked: Boolean = false
)

@Immutable
data class CommentQuote(
    val targetPid: String,
    val authorName: String,
    val timeText: String,
    val excerpt: String
)

@Immutable
data class PostFloor(
    val pid: String,
    val floorNumber: Int,
    val isOp: Boolean,
    val authorName: String,
    val authorUid: String,
    val authorAvatar: String,
    val authorLevel: String,
    val timeText: String,
    val likesCount: String,
    val quote: CommentQuote? = null,
    val blocks: List<ContentBlock>
)

@Immutable
data class ThreadDetailPage(
    val tid: String,
    val fid: String,
    val title: String,
    val boardName: String,
    val categoryName: String = "",
    val viewsText: String,
    val repliesText: String,
    val badges: List<String>,
    val tags: List<ThreadTag> = emptyList(),
    val wordCount: Int = 0,
    val imageCount: Int = 0,
    val mainPost: PostFloor?,
    val comments: List<PostFloor>,
    val totalComments: Int,
    val page: Int,
    val totalPages: Int,
    val hasNext: Boolean,
    val formHash: String,
    val currentUid: String = "",
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
    val isFavorited: Boolean = false,
    val isFollowingOp: Boolean = false,
    val purchaseInfo: PurchaseInfo?,
    val hasVideoPlayer: Boolean,
    val videoEmbedUrl: String?
)

@Immutable
data class CircleCategory(
    val id: String,
    val name: String,
    val items: List<CircleItem>
)

@Immutable
data class CircleItem(
    val fid: String,
    val name: String,
    val iconUrl: String,
    val subtitle: String
)

@Immutable
data class FollowedAuthor(
    val uid: String,
    val name: String,
    val avatar: String
)

@Immutable
data class FollowItem(
    val tid: String,
    val title: String,
    val authorUid: String,
    val authorName: String,
    val authorAvatar: String,
    val timeText: String,
    val views: String,
    val replies: String,
    val likes: String,
    val thumbnails: List<String> = emptyList(),
    val fid: String = "",
    val boardName: String = "",
    val categoryName: String = "",
    val tags: List<ThreadTag> = emptyList(),
    val wordCount: Int = 0
)

@Immutable
data class FollowPage(
    val authors: List<FollowedAuthor>,
    val items: List<FollowItem>,
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val requiresLogin: Boolean = false
)

@Immutable
data class CreditItem(
    val label: String,
    val value: String
)

@Immutable
data class MessageUnreadCounts(
    val pm: Int = 0,
    val announce: Int = 0,
    val mypost: Int = 0,
    val interactive: Int = 0,
    val system: Int = 0,
    val app: Int = 0,
    val totalNotice: Int = 0
) {
    val totalAll: Int
        get() = pm + announce + maxOf(totalNotice, mypost + interactive + system + app)

    fun countForKey(key: String): Int = when (key) {
        "pm" -> pm
        "announce" -> announce
        "mypost" -> mypost
        "interactive" -> interactive
        "system" -> system
        "app" -> app
        else -> 0
    }

    fun clearedForKey(key: String): MessageUnreadCounts {
        val dropped = countForKey(key)
        val next = when (key) {
            "pm" -> copy(pm = 0)
            "announce" -> copy(announce = 0)
            "mypost" -> copy(mypost = 0)
            "interactive" -> copy(interactive = 0)
            "system" -> copy(system = 0)
            "app" -> copy(app = 0)
            else -> this
        }
        return if (key != "pm" && key != "announce") {
            next.copy(totalNotice = (totalNotice - dropped).coerceAtLeast(next.mypost + next.interactive + next.system + next.app))
        } else {
            next
        }
    }
}

@Immutable
data class UserProfile(
    val uid: String,
    val username: String,
    val avatar: String,
    val userGroup: String,
    val followingCount: String,
    val followersCount: String,
    val onlineStatus: String,
    val threadCount: String = "",
    val replyCount: String = "",
    val friendCount: String = "",
    val credits: List<CreditItem> = emptyList(),
    val upgradeTip: String = "",
    val signature: String = "",
    val regDate: String = "",
    val lastVisit: String = "",
    val lastPost: String = "",
    val onlineTime: String = "",
    val unreadNoticeText: String = "",
    val unreadCounts: MessageUnreadCounts = MessageUnreadCounts(),
    val formHash: String = "",
    val currentUid: String = "",
    val isFollowing: Boolean = false
)

@Immutable
data class FollowUserItem(
    val uid: String,
    val username: String,
    val avatar: String,
    val recentAction: String = "",
    val followersCount: String = "",
    val followingCount: String = "",
    val isFollowing: Boolean = false
)

@Immutable
data class FollowUsersPage(
    val items: List<FollowUserItem>,
    val mode: String, // "following" or "follower"
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val formHash: String = ""
)

@Immutable
data class FriendUserItem(
    val uid: String,
    val username: String,
    val avatar: String,
    val statusText: String = "",
    val isFriend: Boolean = true,
    val isFollowing: Boolean = false
)

@Immutable
data class FriendListPage(
    val friends: List<FriendUserItem>,
    val onlineSuggestions: List<FriendUserItem> = emptyList(),
    val totalFriendsCount: String = "0",
    val formHash: String = ""
)

@Immutable
data class UserThreadItem(
    val tid: String,
    val title: String,
    val boardName: String,
    val timeText: String,
    val repliesCount: String,
    val viewsCount: String,
    val statusBadges: List<String> = emptyList(),
    val isHidden: Boolean = false
)

@Immutable
data class UserThreadsPage(
    val items: List<UserThreadItem>,
    val filter: String = "",
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false
)

@Immutable
data class UserReplyItem(
    val tid: String,
    val pid: String,
    val replyText: String,
    val threadTitle: String,
    val boardName: String,
    val timeText: String,
    val statusBadges: List<String> = emptyList()
)

@Immutable
data class UserRepliesPage(
    val items: List<UserReplyItem>,
    val filter: String = "",
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false
)

@Immutable
data class FavoriteItem(
    val favId: String,
    val typeLabel: String,
    val targetId: String,
    val title: String,
    val timeText: String,
    val isBoard: Boolean
)

@Immutable
data class FavoritePage(
    val items: List<FavoriteItem>,
    val type: String = "all",
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val formHash: String = ""
)

@Immutable
data class SignInDetail(
    val username: String,
    val avatar: String,
    val isSigned: Boolean,
    val recentReward: String,
    val signLevel: String,
    val streakDays: String,
    val totalDays: String,
    val todayTotalUsers: String,
    val yesterdayTotalUsers: String,
    val recordHighUsers: String,
    val formHash: String
)

@Immutable
data class NoticeItem(
    val id: String,
    val authorUid: String,
    val authorName: String,
    val authorAvatar: String,
    val timeText: String,
    val bodyText: String,
    val tid: String,
    val pid: String
)

@Immutable
data class PmItem(
    val uid: String,
    val authorName: String,
    val avatar: String,
    val excerpt: String,
    val timeText: String,
    val isUnread: Boolean = false,
    val isAnnounce: Boolean = false,
    val pmid: String = ""
)

@Immutable
data class PmMessageItem(
    val id: String,
    val authorUid: String,
    val authorName: String,
    val authorAvatar: String,
    val message: String,
    val timeText: String,
    val isSelf: Boolean
)

@Immutable
data class PmChatPage(
    val toUid: String,
    val toUsername: String,
    val currentUid: String,
    val messages: List<PmMessageItem>,
    val formHash: String,
    val actionUrl: String,
    val requiresCaptcha: Boolean = false,
    val hasHistoryLink: Boolean = false,
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val noticeMessage: String = ""
)

@Immutable
data class TnTrackPoint(
    val x: Float,
    val y: Float,
    val t: Long
)

@Immutable
data class TnVerifyResult(
    val success: Boolean,
    val token: String = "",
    val message: String = ""
)

@Immutable
data class TagThreadsPage(
    val tagName: String,
    val tagUrl: String,
    val threads: List<ThreadSummary>,
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false,
    val serverPage: Int = page,
    val newestFirst: Boolean = true
)

@Immutable
data class SearchResultItem(
    val tid: String,
    val title: String,
    val relevance: String,
    val snippet: String,
    val boardName: String,
    val authorName: String,
    val dateText: String
)

@Immutable
data class SearchPage(
    val query: String,
    val items: List<SearchResultItem>,
    val page: Int,
    val hasNext: Boolean,
    val totalPages: Int = 1
)

data class UpdateInfo(
    val status: Int = 0,
    val note: String? = null,
    val url: String? = null,
    @SerializedName("yuming_vpn") val vpnDomain: String? = null
)
