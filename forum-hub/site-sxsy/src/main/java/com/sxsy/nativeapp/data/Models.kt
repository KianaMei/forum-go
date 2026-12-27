package com.sxsy.nativeapp.data

import androidx.compose.runtime.Immutable

@Immutable
data class SignInStatus(
    val isSigned: Boolean = false,
    val statusText: String = "",
    val metaText: String = "",
    val progressPercent: Int = 0,
    val pageUrl: String = ""
)

@Immutable
data class SiteAnnouncement(
    val title: String,
    val dateText: String = "",
    val url: String = "",
    val tid: String = ""
)

@Immutable
data class HomeRankItem(
    val tid: String,
    val title: String,
    val metaBadge: String = "",
    val rankNumber: String = "",
    val accentColorHex: String = ""
)

@Immutable
data class HomeRankTab(
    val title: String,
    val items: List<HomeRankItem>
)

@Immutable
data class HomePageData(
    val signIn: SignInStatus?,
    val announcements: List<SiteAnnouncement>,
    val tabs: List<HomeRankTab>,
    val categories: List<ForumCategory>,
    val formHash: String = "",
    val currentUid: String = ""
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
    val iconUrl: String = "",
    val todayPosts: String = "",
    val totalPosts: String = "",
    val isExternal: Boolean = false
)

@Immutable
data class FavoriteBoardItem(
    val fid: String,
    val name: String,
    val favId: String = ""
)

@Immutable
data class BoardFilterOption(
    val label: String,
    val url: String,
    val isActive: Boolean = false
)

@Immutable
data class ThreadTag(
    val name: String,
    val url: String = "",
    val tagId: String = ""
)

@Immutable
data class TagSummary(
    val id: String,
    val name: String,
    val count: String = ""
)

@Immutable
data class TagDetailPage(
    val tagId: String,
    val tagName: String,
    val secondTagName: String = "",
    val totalCountText: String = "",
    val threads: List<ThreadSummary>,
    val page: Int,
    val totalPages: Int,
    val hasNext: Boolean,
    val serverPage: Int = page,
    val newestFirst: Boolean = true,
    val serverIsAscending: Boolean = false
)

@Immutable
data class ThreadSummary(
    val tid: String,
    val fid: String = "",
    val boardName: String = "",
    val title: String,
    val excerpt: String = "",
    val authorName: String = "",
    val authorUid: String = "",
    val authorAvatar: String = "",
    val authorCustomStatus: String = "",
    val timeText: String = "",
    val viewsText: String = "",
    val repliesCount: String = "",
    val categoryName: String = "",
    val categoryUrl: String = "",
    val badges: List<String> = emptyList(),
    val tags: List<ThreadTag> = emptyList(),
    val thumbnails: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val externalUrl: String = ""
)

@Immutable
data class ThreadListPage(
    val fid: String,
    val boardName: String,
    val todayCount: String = "",
    val totalThreadsCount: String = "",
    val boardRank: String = "",
    val favoriteCountText: String = "",
    val formHash: String = "",
    val forumRules: String = "",
    val sortOptions: List<BoardFilterOption> = emptyList(),
    val typeOptions: List<BoardFilterOption> = emptyList(),
    val rewardOptions: List<BoardFilterOption> = emptyList(),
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
data class RewardInfo(
    val amountText: String,
    val statusText: String,
    val isResolved: Boolean
)

@Immutable
data class ThreadAttachment(
    val aid: String,
    val filename: String,
    val uploadInfo: String = "",
    val sizeAndDownloads: String = "",
    val priceText: String = "",
    /** true means payment is still required (not yet unlocked/downloadable). */
    val isPaid: Boolean = false,
    val buyUrl: String = "",
    val downloadUrl: String = ""
) {
    val uiKey: String
        get() = aid.ifBlank { downloadUrl.ifBlank { buyUrl.ifBlank { filename } } }
}

@Immutable
data class AttachPayPreview(
    val aid: String,
    val tid: String,
    val formHash: String,
    val actionUrl: String = "",
    val refererUrl: String = "",
    val author: String = "",
    val filename: String = "",
    val priceText: String = "",
    val balanceAfterText: String = "",
    val allowBuyAll: Boolean = false,
    val buyAllValue: String = "yes",
    val hiddenFields: Map<String, String> = emptyMap()
)

@Immutable
sealed interface AttachPayPreviewResult {
    @Immutable
    data class Ready(val preview: AttachPayPreview) : AttachPayPreviewResult

    @Immutable
    data class AlreadyUnlocked(
        val downloadUrl: String = "",
        val message: String = "该附件已购买或可直接下载，正在刷新..."
    ) : AttachPayPreviewResult

    @Immutable
    data class Failed(
        val message: String
    ) : AttachPayPreviewResult
}

@Immutable
data class AttachPurchaseResult(
    val success: Boolean,
    val message: String,
    val alreadyPurchased: Boolean = false,
    val directDownloadUrl: String = "",
    val needsVerify: Boolean = false
)

@Immutable
data class PurchaseInfo(
    val title: String,
    val priceText: String,
    val notes: String,
    val actionUrl: String,
    val formHash: String,
    val tid: String
)

@Immutable
data class ActionResult(
    val success: Boolean,
    val message: String,
    val requiresWebFallback: Boolean = false
)

@Immutable
data class FavoriteResult(
    val success: Boolean,
    val isFavorited: Boolean,
    val message: String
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
    val floorBadge: String = "",
    val isOp: Boolean,
    val authorName: String,
    val authorUid: String,
    val authorAvatar: String,
    val authorGroup: String = "",
    val authorCustomStatus: String = "",
    val medals: List<String> = emptyList(),
    val timeText: String,
    val supportCount: String = "",
    val againstCount: String = "",
    val quote: CommentQuote? = null,
    val blocks: List<ContentBlock>,
    val attachments: List<ThreadAttachment> = emptyList()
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
    val favoriteCountText: String = "",
    val tags: List<ThreadTag> = emptyList(),
    val wordCount: Int = 0,
    val imageCount: Int = 0,
    val rewardInfo: RewardInfo? = null,
    val mainPost: PostFloor?,
    val comments: List<PostFloor>,
    val totalComments: Int,
    val page: Int,
    val totalPages: Int,
    val hasNext: Boolean,
    val formHash: String,
    val currentUid: String = "",
    val purchaseInfo: PurchaseInfo? = null,
    val orderDesc: Boolean = false,
    val onlyOpUid: String = ""
)

@Immutable
data class CollectionSummary(
    val ctid: String,
    val name: String,
    val description: String = "",
    val authorName: String = "",
    val authorUid: String = "",
    val authorAvatar: String = "",
    val timeText: String = "",
    val ratingText: String = "",
    val followCount: String = "",
    val threadCount: String = "",
    val commentCount: String = "",
    val myCategory: String = ""
)

@Immutable
data class CollectionListPage(
    val items: List<CollectionSummary>,
    val page: Int,
    val totalPages: Int,
    val hasNext: Boolean
)

@Immutable
data class CollectionComment(
    val cid: String,
    val authorName: String,
    val authorUid: String,
    val authorAvatar: String,
    val timeText: String,
    val message: String
)

@Immutable
data class CollectionDetailPage(
    val ctid: String,
    val name: String,
    val description: String = "",
    val creatorName: String = "",
    val creatorUid: String = "",
    val threadCount: String = "",
    val commentCount: String = "",
    val followCount: String = "",
    val ratingText: String = "",
    val isSubscribed: Boolean = false,
    val followActionUrl: String = "",
    val formHash: String = "",
    val threads: List<ThreadSummary>,
    val page: Int,
    val totalPages: Int,
    val hasNext: Boolean
)

@Immutable
data class FeedEventItem(
    val id: String,
    val dateGroup: String,
    val authorUid: String,
    val authorName: String,
    val authorAvatar: String,
    val actionText: String,
    val timeText: String,
    val threadTid: String = "",
    val threadTitle: String = "",
    val excerpt: String = ""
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
    val notice: Int = 0,
    val mypost: Int = 0,
    val interactive: Int = 0,
    val system: Int = 0
) {
    val effectiveNotice: Int
        get() = maxOf(notice, mypost + interactive + system)

    val totalAll: Int
        get() = pm + announce + effectiveNotice

    fun countForKey(key: String): Int = when (key) {
        "pm" -> pm
        "announce" -> announce
        "notice" -> effectiveNotice
        "mypost" -> mypost
        "interactive" -> interactive
        "system" -> system
        else -> 0
    }

    fun clearedForKey(key: String): MessageUnreadCounts = when (key) {
        "pm" -> copy(pm = 0)
        "announce" -> copy(announce = 0)
        "notice" -> copy(notice = 0, mypost = 0, interactive = 0, system = 0)
        else -> this
    }
}

@Immutable
data class UserProfile(
    val uid: String,
    val username: String,
    val avatar: String,
    val userGroup: String = "",
    val upgradeTip: String = "",
    val threadCount: String = "",
    val replyCount: String = "",
    val friendCount: String = "",
    val regDate: String = "",
    val lastVisit: String = "",
    val onlineStatus: String = "",
    val unreadCounts: MessageUnreadCounts = MessageUnreadCounts(),
    val credits: List<CreditItem> = emptyList()
)

@Immutable
data class UserReplyItem(
    val tid: String,
    val pid: String,
    val threadTitle: String,
    val replyText: String,
    val boardName: String = "",
    val fid: String = "",
    val timeText: String = ""
)

@Immutable
data class UserRepliesPage(
    val items: List<UserReplyItem>,
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false
)

@Immutable
data class PagedThreadsResult(
    val items: List<ThreadSummary>,
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false
)

@Immutable
data class SearchPage(
    val query: String,
    val searchId: String = "",
    val orderBy: String = "dateline",
    val items: List<ThreadSummary>,
    val page: Int,
    val totalPages: Int,
    val hasNext: Boolean,
    val noticeMessage: String? = null
)

@Immutable
data class UserSpacePage(
    val uid: String,
    val username: String,
    val avatar: String = "",
    val profileHint: String = "",
    val userGroup: String = "",
    val upgradeTip: String = "",
    val threadCount: String = "",
    val replyCount: String = "",
    val friendCount: String = "",
    val regDate: String = "",
    val lastVisit: String = "",
    val onlineStatus: String = "",
    val isSelf: Boolean = false,
    val isFriend: Boolean = false,
    val formHash: String = "",
    val credits: List<CreditItem> = emptyList(),
    val threads: List<ThreadSummary> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false
)

@Immutable
data class CollectionFollower(
    val uid: String,
    val username: String,
    val avatar: String = ""
)

@Immutable
data class UserCollectionOption(
    val ctid: String,
    val name: String
)

@Immutable
data class AddToCollectionMeta(
    val formHash: String,
    val collections: List<UserCollectionOption>,
    val remainCreateNum: Int = 0
)

@Immutable
data class SignInDayCell(
    val day: Int,
    val status: String // "signed", "makeup", "missed", "future"
)

@Immutable
data class SignInRankEntry(
    val rank: String,
    val username: String,
    val daysText: String
)

@Immutable
data class SignInDetailPage(
    val isSigned: Boolean,
    val statusText: String,
    val rewardMsg: String = "",
    val streakDays: String = "0",
    val totalDays: String = "0",
    val todayTotalUsers: String = "",
    val calendarDays: List<SignInDayCell> = emptyList(),
    val streakRanks: List<SignInRankEntry> = emptyList(),
    val totalRanks: List<SignInRankEntry> = emptyList(),
    val rules: List<String> = emptyList(),
    val formHash: String = "",
    val needsCaptcha: Boolean = false,
    val captchaUrl: String = ""
)

@Immutable
data class ForumTaskItem(
    val id: String,
    val name: String,
    val rewardText: String = "",
    val description: String = "",
    val actionLabel: String = "",
    val actionUrl: String = ""
)

@Immutable
data class CreditLogItem(
    val title: String,
    val deltaText: String,
    val timeText: String,
    val detailText: String = ""
)

@Immutable
data class AnnouncementDetailItem(
    val id: String,
    val title: String,
    val author: String = "",
    val dateText: String = "",
    val content: String = "",
    val tid: String = ""
)

@Immutable
data class NoticeItem(
    val id: String,
    val timeText: String = "",
    val text: String,
    val tid: String = ""
)

@Immutable
data class PmThreadItem(
    val uid: String,
    val authorName: String,
    val avatar: String = "",
    val excerpt: String = "",
    val timeText: String = "",
    val isUnread: Boolean = false,
    val isAnnounce: Boolean = false,
    val pmid: String = ""
)

@Immutable
data class PmMessageItem(
    val id: String,
    val authorUid: String,
    val authorName: String,
    val authorAvatar: String = "",
    val message: String,
    val timeText: String = "",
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
    val noticeMessage: String = "",
    val page: Int = 1,
    val totalPages: Int = 1,
    val hasNext: Boolean = false
)

@Immutable
data class FriendUserItem(
    val uid: String,
    val username: String,
    val avatar: String = "",
    val subtitle: String = ""
)

@Immutable
data class NewThreadFormMeta(
    val fid: String,
    val boardName: String = "",
    val formHash: String = "",
    val postTime: String = "",
    val typeOptions: List<Pair<String, String>> = emptyList(),
    val blockReason: String = ""
)

@Immutable
data class NativeLoginMeta(
    val formHash: String,
    val loginHash: String,
    val actionUrl: String,
    val seccodeIdHash: String = "",
    val seccodeImageUrl: String = ""
)

data class DownloadedAttachment(
    val filename: String,
    val mimeType: String,
    val bytes: ByteArray,
    val textContent: String? = null
)

sealed interface AttachmentDownloadOutcome {
    data class TextContent(val attachment: DownloadedAttachment) : AttachmentDownloadOutcome
    data class SavedFile(val filename: String, val mimeType: String, val displayPath: String) : AttachmentDownloadOutcome
}

@Immutable
data class SmileyItem(
    val id: String,
    val code: String,
    val imageUrl: String
)

@Immutable
data class SmileyCategory(
    val id: String,
    val name: String,
    val dir: String,
    val items: List<SmileyItem>
)

@Immutable
data class UploadCredentials(
    val uid: String,
    val hash: String,
    val maxFileSizeKb: Int = 20480
)

@Immutable
data class UploadedImageResult(
    val success: Boolean,
    val aid: String = "",
    val previewUrl: String = "",
    val message: String = ""
)
