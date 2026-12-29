package com.chunman.nativeapp.data

import android.util.Base64
import com.chunman.nativeapp.core.AppConfig
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import kotlin.math.ceil

object DiscuzHtmlParser {

    private const val CONTENT_DECRYPT_KEY = "KGDwiu49fgbi3gfDv34i"

    private val FID_REGEX = Regex("""fid=(\d+)""")
    private val GID_REGEX = Regex("""gid=(\d+)""")
    private val TID_REGEX = Regex("""tid=(\d+)""")
    private val PTID_REGEX = Regex("""ptid=(\d+)""")
    private val PID_REGEX = Regex("""pid=(\d+)""")
    private val UID_REGEX = Regex("""(?:uid=|space-uid-)(\d+)""")
    private val PAGE_REGEX = Regex("""page=(\d+)""")
    private val NUMBER_REGEX = Regex("""(\d+)""")
    private val REPLY_VIEW_REGEX = Regex("""(\d+)\s*回\s*/\s*(\d+)\s*看""")
    private val FORMHASH_REGEX = Regex("""(?:formhash['"]?\]?\s*[=:]\s*['"]|(?:form)?hash=)([a-fA-F0-9]{6,16})""")
    private val TOUID_REGEX = Regex("""touid=(\d+)""")
    private val PMID_REGEX = Regex("""pmid=(\d+)""")
    private val LEADING_INDEX_REGEX = Regex("""^\d+\.\s*""")
    private val ENCRYPTED_STRING_REGEX = Regex("""var\s+string\s*=\s*['"]([A-Za-z0-9+/=]+)['"]""")
    private val AMAXNUM_REGEX = Regex("""var\s+amaxnum\s*=\s*(\d+)""")
    private val APERPAGE_REGEX = Regex("""var\s+ainuo_forum_aperpage\s*=\s*(\d+)""")
    private val DISCUZ_UID_REGEX = Regex("""discuz_uid\s*=\s*'(\d+)'""")
    private val TITLE_WORDS_REGEX = Regex("""字数[：:]\s*(\d+)""")
    private val LIKES_NUM_REGEX = Regex("""id=["']ainuozannum["'][^>]*>\s*(\d+)\s*<""")
    private val BG_URL_REGEX = Regex("""url\((['"]?)([^'")]+)\1\)""")

    /**
     * Replicates static/js/no_robot.js decryption:
     * Base64 decode -> XOR with KGDwiu49fgbi3gfDv34i -> Base64 decode -> UTF-8 HTML.
     */
    fun decryptProtectedContent(encoded: String): String? {
        return runCatching {
            val first = Base64.decode(encoded, Base64.DEFAULT)
            val key = CONTENT_DECRYPT_KEY.toByteArray(Charsets.US_ASCII)
            val xored = ByteArray(first.size) { i ->
                (first[i].toInt() xor key[i % key.size].toInt()).toByte()
            }
            val second = Base64.decode(xored, Base64.DEFAULT)
            String(second, Charsets.UTF_8)
        }.getOrNull()
    }

    fun parseForumList(html: String, baseUrl: String): List<ForumCategory> {
        val doc = Jsoup.parse(html, baseUrl)
        val categories = mutableListOf<ForumCategory>()

        for (block in doc.select("div.cl.bbs_bm")) {
            val catAnchor = block.selectFirst(".bm_atit h2 a")
            val catName = (catAnchor?.text() ?: block.selectFirst(".bm_atit h2")?.text()).orEmpty().trim()
            val gid = catAnchor?.attr("href")?.let { extractId(GID_REGEX, it) }.orEmpty()
            val boards = mutableListOf<ForumBoard>()

            for (item in block.select("div.aline")) {
                val link = item.selectFirst("a[href*=\"fid=\"]") ?: continue
                val fid = extractId(FID_REGEX, link.attr("href"))
                if (fid.isEmpty()) continue

                val img = item.selectFirst("img")?.attr("src").orEmpty()
                val h2 = item.selectFirst("h2")
                val today = h2?.selectFirst("span.num")?.text()?.trim().orEmpty()
                val boardName = h2?.clone()?.apply { select("span").remove() }?.text()?.trim()
                    ?: item.selectFirst("img")?.attr("alt")?.trim().orEmpty()
                val total = item.selectFirst("p")?.text()?.replace("帖子:", "")?.trim().orEmpty()

                if (boardName.isNotEmpty()) {
                    boards.add(
                        ForumBoard(
                            fid = fid,
                            name = boardName,
                            iconUrl = AppConfig.resolveUrl(baseUrl, img),
                            todayPosts = today,
                            totalPosts = total
                        )
                    )
                }
            }

            if (boards.isNotEmpty()) {
                categories.add(
                    ForumCategory(
                        gid = gid.ifEmpty { catName },
                        name = catName.ifEmpty { "默认分区" },
                        boards = boards
                    )
                )
            }
        }
        return categories
    }

    fun parseForumDisplay(html: String, baseUrl: String, fid: String, page: Int): ThreadListPage {
        val doc = Jsoup.parse(html, baseUrl)
        val boardTitle = doc.title()
            .substringBefore(" -")
            .substringBefore("_")
            .trim()
            .ifEmpty { "板块 #$fid" }

        val threads = mutableListOf<ThreadSummary>()
        val seenTids = mutableSetOf<String>()

        // 1. Pinned / announcement threads: <li><span>置顶</span><a href="...tid=...">...</a></li>
        for (li in doc.select("li")) {
            if (li.hasClass("ainuo_piclist_zhineng")) continue
            val badge = li.children().firstOrNull { it.tagName().equals("span", true) }?.text()?.trim().orEmpty()
            val a = li.children().firstOrNull {
                it.tagName().equals("a", true) && it.attr("href").contains("tid=")
            } ?: continue
            if (badge.contains("置顶") || li.hasClass("stick")) {
                val tid = extractId(TID_REGEX, a.attr("href"))
                val title = a.text().trim()
                if (tid.isNotEmpty() && title.length > 1 && seenTids.add(tid)) {
                    threads.add(
                        ThreadSummary(
                            tid = tid,
                            title = title,
                            authorName = badge.ifEmpty { "置顶" },
                            authorUid = "",
                            authorAvatar = "",
                            authorLevel = "",
                            timeText = "",
                            viewsText = "",
                            likesCount = "",
                            repliesCount = "",
                            thumbnails = emptyList(),
                            isPinned = true
                        )
                    )
                }
            }
        }

        // 2. Standard Ainuo cards + video board cards (li.ainuo_piclist_zhineng OR any li containing a.litwo)
        val cardItems = doc.select("li.ainuo_piclist_zhineng, li:has(> a.litwo)")
        for (li in cardItems) {
            val threadLink = li.selectFirst("a.litwo[href*=\"tid=\"]")
                ?: li.selectFirst("a[href*=\"tid=\"]")
                ?: continue
            val tid = extractId(TID_REGEX, threadLink.attr("href"))
            if (tid.isEmpty() || !seenTids.add(tid)) continue

            val title = li.selectFirst(".atitle")?.text()?.trim()
                ?: threadLink.text().trim()

            val authorLink = li.selectFirst("a.lione")
            val authorUid = authorLink?.attr("href")?.let { extractId(UID_REGEX, it) }.orEmpty()
            val authorAvatar = authorLink?.selectFirst(".ava img")?.attr("src")
                ?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()
            val authorName = authorLink?.selectFirst(".aleft > span")?.text()?.trim()
                ?: authorLink?.text()?.trim().orEmpty()
            val authorLevel = authorLink?.selectFirst(".user-level span:last-child")?.text()?.trim().orEmpty()

            val thumbs = mutableListOf<String>()
            for (el in li.select(".apic")) {
                val raw = el.attr("data-original")
                    .ifBlank { el.selectFirst("img")?.attr("data-original").orEmpty() }
                    .ifBlank { el.selectFirst("img")?.attr("src").orEmpty() }
                if (raw.isNotBlank() && !raw.startsWith("data:")) {
                    val resolved = AppConfig.resolveUrl(baseUrl, raw)
                    if (resolved !in thumbs) thumbs.add(resolved)
                }
            }

            val leftSpans = li.select(".abot .al span")
            val timeText = leftSpans.getOrNull(0)?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
            val viewsText = leftSpans.getOrNull(1)?.text()?.trim().orEmpty()
            val likesCount = li.selectFirst(".abot .ar a.dianzan span")?.text()?.trim().orEmpty()
            val repliesCount = li.selectFirst(".abot .ar a.rp")?.text()?.trim().orEmpty()

            threads.add(
                ThreadSummary(
                    tid = tid,
                    title = title,
                    authorName = authorName.ifEmpty { "院友" },
                    authorUid = authorUid,
                    authorAvatar = authorAvatar,
                    authorLevel = authorLevel,
                    timeText = timeText,
                    viewsText = viewsText,
                    likesCount = likesCount,
                    repliesCount = repliesCount,
                    thumbnails = thumbs,
                    isPinned = false
                )
            )
        }

        // 2b. Circle / group thread cards: <li id="normalthread_*"><a class="normal">...<div class="list_thumb" data-original="...">...<p class="auth">...
        val circleCards = doc.select("li[id^=\"normalthread_\"], li:has(> a.normal)")
        for (li in circleCards) {
            val threadLink = li.selectFirst("a.normal[href*=\"tid=\"]")
                ?: li.selectFirst("a[href*=\"tid=\"]")
                ?: continue
            val tid = extractId(TID_REGEX, threadLink.attr("href"))
            if (tid.isEmpty() || !seenTids.add(tid)) continue

            val title = li.selectFirst("p.tit, .tit")?.text()?.trim()
                ?.ifBlank { null }
                ?: threadLink.text().trim()

            val thumbs = mutableListOf<String>()
            for (el in li.select(".list_pic .list_thumb, .list_thumb")) {
                val raw = el.attr("data-original")
                    .ifBlank { BG_URL_REGEX.find(el.attr("style"))?.groupValues?.getOrNull(2).orEmpty() }
                    .ifBlank { el.selectFirst("img")?.attr("data-original").orEmpty() }
                    .ifBlank { el.selectFirst("img")?.attr("src").orEmpty() }
                if (raw.isNotBlank() && !raw.startsWith("data:")) {
                    val resolved = AppConfig.resolveUrl(baseUrl, raw)
                    if (resolved !in thumbs) thumbs.add(resolved)
                }
            }
            if (thumbs.isEmpty()) {
                for (img in li.select(".list_pic img, .piclist img")) {
                    val raw = img.attr("data-original").ifBlank { img.attr("src") }
                    if (raw.isNotBlank() && !raw.startsWith("data:")) {
                        val resolved = AppConfig.resolveUrl(baseUrl, raw)
                        if (resolved !in thumbs) thumbs.add(resolved)
                    }
                }
            }

            val authEl = li.selectFirst("p.auth, .auth")
            val authorAvatar = authEl?.selectFirst("img")?.attr("src")
                ?.takeIf { it.isNotBlank() && !it.startsWith("data:") }
                ?.let { AppConfig.resolveUrl(baseUrl, it) }
                .orEmpty()
            val authSpans = authEl?.select("span").orEmpty()
            val authorName = authSpans.getOrNull(0)?.text()?.trim().orEmpty()
            val timeText = authSpans.getOrNull(1)?.text()
                ?.replace('\u00A0', ' ')
                ?.trim()
                ?.removePrefix("/")
                ?.trim()
                .orEmpty()

            var repliesCount = ""
            var viewsText = ""
            for (em in authEl?.select("em").orEmpty()) {
                val txt = em.text().trim()
                when {
                    txt.contains("评论") || txt.contains("回") ->
                        repliesCount = extractId(NUMBER_REGEX, txt).ifBlank { txt }

                    txt.contains("浏览") || txt.contains("阅") ->
                        viewsText = txt.replace("浏览", "").replace("阅", "").trim()
                }
            }

            threads.add(
                ThreadSummary(
                    tid = tid,
                    title = title,
                    authorName = authorName.ifEmpty { "院友" },
                    authorUid = "",
                    authorAvatar = authorAvatar,
                    authorLevel = "",
                    timeText = timeText,
                    viewsText = viewsText,
                    likesCount = "",
                    repliesCount = repliesCount,
                    thumbnails = thumbs,
                    isPinned = false
                )
            )
        }

        // 3. Fallback for boards using alternate simplified list templates
        if (threads.isEmpty()) {
            for (a in doc.select("a[href*=\"mod=viewthread\"]")) {
                val tid = extractId(TID_REGEX, a.attr("href"))
                val title = a.text().trim()
                if (tid.isNotEmpty() && title.length > 2 && seenTids.add(tid)) {
                    threads.add(
                        ThreadSummary(
                            tid = tid,
                            title = title,
                            authorName = "",
                            authorUid = "",
                            authorAvatar = "",
                            authorLevel = "",
                            timeText = "",
                            viewsText = "",
                            likesCount = "",
                            repliesCount = "",
                            thumbnails = emptyList()
                        )
                    )
                }
            }
        }

        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, html, page, hasNext)

        return ThreadListPage(
            fid = fid,
            boardName = boardTitle,
            threads = threads,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext
        )
    }

    fun parseThreadDetail(html: String, baseUrl: String, tid: String, page: Int): ThreadDetailPage {
        val doc = Jsoup.parse(html, baseUrl)

        val title = doc.selectFirst(".ainuo_vtitle h1")?.text()?.trim()
            ?: doc.selectFirst("h1")?.text()?.trim()
            ?: doc.title().substringBefore(" -").trim()

        val boardLink = doc.selectFirst(".ainuo_vtitle .bankuai a[href*=\"fid=\"]")
        val boardName = boardLink?.text()?.trim().orEmpty()
        val fid = boardLink?.attr("href")?.let { extractId(FID_REGEX, it) }.orEmpty()
        val categoryName = doc.selectFirst(".ainuo_vtitle .info .flei")?.text()?.trim().orEmpty()

        val infoRight = doc.select(".ainuo_vtitle .info span.y")
        val viewsText = infoRight.getOrNull(0)?.text()?.trim().orEmpty()
        val repliesText = infoRight.getOrNull(1)?.text()?.trim().orEmpty()

        val badges = doc.select(".ainuo_vtitle .info .displayorder, .ainuo_vtitle .info .recommend, .ainuo_vtitle .info .heats")
            .map { it.text().trim() }
            .filter { it.isNotEmpty() }

        val tags = parseThreadTags(doc, baseUrl)

        val formHash = doc.selectFirst("input[name=formhash]")?.attr("value").orEmpty()
            .ifBlank { extractId(FORMHASH_REGEX, html) }
        val currentUid = extractId(DISCUZ_UID_REGEX, html)
        val threadLikesCount = doc.getElementById("ainuozannum")?.text()?.trim()?.toIntOrNull() ?: 0
        val threadIsFavorited = doc.selectFirst("a.favbtn i.icon-favorfill") != null
        val threadIsLiked = doc.selectFirst("li.haop i.icon-appreciatefill, li.haop i.iconfontzanfill") != null
        val followAnchor = doc.selectFirst(
            ".ainuo_avatar a.ygz, .ainuo_avatar a.jgz, .ainuo_avatar a[class*=\"gz_\"], .ainuo_avatar a[onclick*=\"guanzhutis\"]"
        )
        val isFollowingOp = followAnchor != null && (
            followAnchor.hasClass("ygz") ||
                followAnchor.text().contains("已关注") ||
                followAnchor.text().contains("取消关注") ||
                followAnchor.text().contains("已收听")
            )

        // Parse native purchase card (#downcon + #paytipform + #hidebox + #hidebox1)
        val purchaseInfo = parsePurchaseInfo(doc, baseUrl, tid, formHash)

        // Check video embed/player presence
        val videoIframe = doc.selectFirst("iframe[src*=\"video\"], iframe[src*=\"player\"], iframe[src*=\"m3u8\"], .iframe iframe")
        val videoTag = doc.selectFirst("video source[src], video[src]")
        val videoEmbedUrl = (videoTag?.attr("src") ?: videoIframe?.attr("src"))
            ?.takeIf { it.isNotBlank() }
            ?.let { AppConfig.resolveUrl(baseUrl, it) }
        val hasVideoPlayer = videoEmbedUrl != null || doc.getElementById("video-loading") != null

        var mainPost: PostFloor? = null
        val comments = mutableListOf<PostFloor>()

        // 1. Main Post: div.plc[id^="pid"]
        val mainEl = doc.selectFirst("div.plc[id^=\"pid\"]")
        val opUid: String
        if (mainEl != null) {
            val pid = mainEl.id().removePrefix("pid")
            val avaBlock = mainEl.selectFirst(".ainuo_avatar")
            val authorAnchor = avaBlock?.selectFirst("h3 a[href*=\"uid=\"]")
                ?: avaBlock?.selectFirst("h3 a")
            val authorName = authorAnchor?.text()?.trim().orEmpty()
            val authorAvatar = avaBlock?.selectFirst(".ava img")?.attr("src")
                ?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()
            opUid = authorAnchor?.attr("href")?.let { extractId(UID_REGEX, it) }?.ifBlank { null }
                ?: avaBlock?.selectFirst(".ava a[href], a[href*=\"uid=\"], a[href*=\"space-uid-\"]")
                    ?.attr("href")?.let { extractId(UID_REGEX, it) }?.ifBlank { null }
                ?: extractId(UID_REGEX, authorAvatar)
            val authorLevel = avaBlock?.selectFirst(".ainuo_first_level")?.text()?.trim().orEmpty()
            val timeText = avaBlock?.selectFirst(".atopsecg")?.text()?.trim().orEmpty()
            val likesCount = mainEl.selectFirst("span[id^=\"review_support_\"]")?.text()?.trim().orEmpty()

            val blocks = extractMainPostBlocks(mainEl, baseUrl)
            mainPost = PostFloor(
                pid = pid,
                floorNumber = 1,
                isOp = true,
                authorName = authorName.ifEmpty { "楼主" },
                authorUid = opUid,
                authorAvatar = authorAvatar,
                authorLevel = authorLevel,
                timeText = timeText,
                likesCount = likesCount,
                blocks = blocks
            )
        } else {
            opUid = ""
        }

        // 2. Comments: strictly separated div.plcnotfirst[id^="pid"]
        val perPage = extractId(APERPAGE_REGEX, html).toIntOrNull()?.coerceAtLeast(1) ?: 10
        val commentNodes = doc.select("div.plcnotfirst[id^=\"pid\"]")
        commentNodes.forEachIndexed { idx, postEl ->
            val pid = postEl.id().removePrefix("pid")
            val authorAnchor = postEl.selectFirst("a.ausize")
            val authorName = authorAnchor?.text()?.trim().orEmpty()
            val authorAvatar = postEl.selectFirst("span.avatar img")?.attr("src")
                ?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()
            val authorUid = authorAnchor?.attr("href")?.let { extractId(UID_REGEX, it) }?.ifBlank { null }
                ?: postEl.selectFirst("span.avatar a[href], ul.authi a[href*=\"uid=\"], ul.authi a[href*=\"space-uid-\"]")
                    ?.attr("href")?.let { extractId(UID_REGEX, it) }?.ifBlank { null }
                ?: extractId(UID_REGEX, authorAvatar)
            val authorLevel = postEl.selectFirst(".ainuo_first_level")?.text()?.trim().orEmpty()
            val timeText = postEl.selectFirst(".atopsecg")?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
            val likesCount = postEl.selectFirst("span[id^=\"review_support_\"]")?.text()?.trim().orEmpty()
            val hasOpBadge = postEl.selectFirst("ul.authi")?.text()?.contains("楼主") == true ||
                (opUid.isNotEmpty() && authorUid == opUid)

            val messageEl = postEl.selectFirst("div.message")
            val (commentQuote, blocks) = if (messageEl != null) {
                val clonedMsg = messageEl.clone()
                val parsedQuote = extractCommentQuote(clonedMsg)
                val parsedBlocks = parseMessageBlocks(clonedMsg, baseUrl, includeParentAttachments = false)
                val parentAttachBlocks = parseSiblingAttachments(postEl, baseUrl, parsedBlocks)
                parsedQuote to (parsedBlocks + parentAttachBlocks)
            } else {
                null to emptyList()
            }

            if (authorName.isNotEmpty() || blocks.isNotEmpty() || commentQuote != null) {
                val floorNum = (page - 1) * perPage + idx + 2
                comments.add(
                    PostFloor(
                        pid = pid,
                        floorNumber = floorNum,
                        isOp = hasOpBadge,
                        authorName = authorName.ifEmpty { "院友" },
                        authorUid = authorUid,
                        authorAvatar = authorAvatar,
                        authorLevel = authorLevel,
                        timeText = timeText,
                        likesCount = likesCount,
                        quote = commentQuote,
                        blocks = blocks
                    )
                )
            }
        }

        // Compute accurate total comment count & total pages (from JS amaxnum + .reply_bot + .pg)
        val jsMaxComments = extractId(AMAXNUM_REGEX, html).toIntOrNull()
        val replyBotCount = doc.selectFirst(".reply_bot")?.text()?.let { extractId(NUMBER_REGEX, it).toIntOrNull() }
        val headerReplyCount = extractId(NUMBER_REGEX, repliesText).toIntOrNull()
        val totalComments = maxOf(
            jsMaxComments ?: 0,
            replyBotCount ?: 0,
            headerReplyCount ?: 0,
            comments.size
        )

        val jsTotalPages = if (jsMaxComments != null && jsMaxComments > 0) {
            ceil(jsMaxComments.toDouble() / perPage.toDouble()).toInt().coerceAtLeast(1)
        } else {
            1
        }
        val domHasNext = doc.selectFirst(".pg a.nxt") != null
        val domTotalPages = parseTotalPages(doc, html, page, domHasNext)
        val totalPages = maxOf(jsTotalPages, domTotalPages, page)
        val hasNext = domHasNext || page < totalPages

        val wordCount = mainPost?.blocks
            ?.filterIsInstance<ContentBlock.Paragraph>()
            ?.sumOf { p -> p.text.count { !it.isWhitespace() } }
            ?: 0
        val imageCount = mainPost?.blocks?.count { it is ContentBlock.Image } ?: 0

        return ThreadDetailPage(
            tid = tid,
            fid = fid,
            title = title.ifEmpty { "帖子 #$tid" },
            boardName = boardName,
            categoryName = categoryName,
            viewsText = viewsText,
            repliesText = repliesText.ifBlank { if (totalComments > 0) "$totalComments 评论" else "" },
            badges = badges,
            tags = tags,
            wordCount = wordCount,
            imageCount = imageCount,
            mainPost = mainPost,
            comments = comments,
            totalComments = totalComments,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext,
            formHash = formHash,
            currentUid = currentUid,
            likesCount = threadLikesCount,
            isLiked = threadIsLiked,
            isFavorited = threadIsFavorited,
            isFollowingOp = isFollowingOp,
            purchaseInfo = purchaseInfo,
            hasVideoPlayer = hasVideoPlayer,
            videoEmbedUrl = videoEmbedUrl
        )
    }

    /**
     * Fast header-only metadata parser for batch Follow enrichment:
     * skips comment floors and heavy content decryption when title already carries word count.
     */
    fun parseThreadMeta(html: String, baseUrl: String, tid: String): ThreadMeta {
        // Slice up to the 2nd floor so Jsoup skips comment floors without truncating long 0-reply posts
        val replyMarker = html.indexOf("plcnotfirst")
        val slice = if (replyMarker > 0) html.substring(0, replyMarker) else html.take(250_000)
        val doc = Jsoup.parse(slice, baseUrl)

        val boardLink = doc.selectFirst(".ainuo_vtitle .bankuai a[href*=\"fid=\"]")
            ?: doc.selectFirst("a[href*=\"mod=forumdisplay\"][href*=\"fid=\"]")
        val boardName = boardLink?.text()?.trim().orEmpty()
        val fid = boardLink?.attr("href")?.let { extractId(FID_REGEX, it) }.orEmpty()
        val categoryName = doc.selectFirst(".ainuo_vtitle .info .flei")?.text()?.trim().orEmpty()
        var tags = parseThreadTags(doc, baseUrl)
        if (tags.isEmpty()) {
            val tagIdx = html.indexOf("av_tag")
            if (tagIdx >= 0) {
                val tagFragment = html.substring(
                    (tagIdx - 64).coerceAtLeast(0),
                    (tagIdx + 8192).coerceAtMost(html.length)
                )
                tags = parseThreadTags(Jsoup.parseBodyFragment(tagFragment, baseUrl), baseUrl)
            }
        }

        val authorUid = doc.selectFirst("div.plc[id^=\"pid\"] a[href*=\"uid=\"], .ainuo_avatar a[href*=\"uid=\"]")
            ?.attr("href")
            ?.let { extractId(UID_REGEX, it) }
            .orEmpty()

        val infoRight = doc.select(".ainuo_vtitle .info span.y")
        val viewsText = infoRight.getOrNull(0)?.text()?.trim().orEmpty()
        val repliesText = infoRight.getOrNull(1)?.text()?.trim().orEmpty()
        val jsMaxComments = extractId(AMAXNUM_REGEX, html).toIntOrNull() ?: 0
        val headerReplies = extractId(NUMBER_REGEX, repliesText).toIntOrNull() ?: 0
        val repliesCount = maxOf(jsMaxComments, headerReplies)
        val likesCount = LIKES_NUM_REGEX.find(html)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: doc.getElementById("ainuozannum")?.text()?.trim()?.toIntOrNull()
            ?: 0

        val msgEl = doc.selectFirst("div.plc[id^=\"pid\"] div.message")
        val deiyg = msgEl?.getElementById("content_deiyg")
        val decryptedHtml = if (deiyg != null) {
            val scriptText = msgEl.select("script").joinToString("\n") { it.data().ifBlank { it.html() } }
            val enc = ENCRYPTED_STRING_REGEX.find(scriptText)?.groupValues?.getOrNull(1)
            enc?.let { decryptProtectedContent(it) }
        } else {
            null
        }
        val decryptedDoc = if (!decryptedHtml.isNullOrBlank()) {
            Jsoup.parseBodyFragment(decryptedHtml, baseUrl)
        } else {
            null
        }

        val titleText = doc.selectFirst(".ainuo_vtitle .tit h1")?.text().orEmpty()
        val titleWordCount = TITLE_WORDS_REGEX.find(titleText)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val wordCount = if (titleWordCount > 0) {
            titleWordCount
        } else if (decryptedDoc != null) {
            decryptedDoc.text().count { !it.isWhitespace() }
        } else {
            msgEl?.text()?.count { !it.isWhitespace() } ?: 0
        }

        val thumbnails = extractPostPreviewImages(msgEl, decryptedDoc, baseUrl)

        return ThreadMeta(
            tid = tid,
            fid = fid,
            boardName = boardName,
            categoryName = categoryName,
            tags = tags,
            viewsText = viewsText,
            repliesCount = repliesCount,
            likesCount = likesCount,
            wordCount = wordCount,
            authorUid = authorUid,
            thumbnails = thumbnails,
            hasImagesChecked = true
        )
    }

    private fun extractPostPreviewImages(
        msgEl: Element?,
        decryptedDoc: Document?,
        baseUrl: String,
        maxImages: Int = 24
    ): List<String> {
        val out = LinkedHashSet<String>()

        fun collectFrom(root: Element?) {
            if (root == null || out.size >= maxImages) return
            for (img in root.select("img")) {
                if (out.size >= maxImages) break
                val raw = img.attr("zoomfile")
                    .ifBlank { img.attr("file") }
                    .ifBlank { img.attr("data-original") }
                    .ifBlank { img.attr("data-src") }
                    .ifBlank { img.attr("src") }
                    .trim()
                if (raw.isBlank() || raw.startsWith("data:", ignoreCase = true)) continue
                if (img.hasAttr("smilieid")) continue
                val lower = raw.lowercase()
                if (lower.contains("smiley") ||
                    lower.contains("smilies") ||
                    lower.contains("noavatar") ||
                    lower.contains("/avatar") ||
                    lower.contains("static/image/common/") ||
                    lower.contains("static/image/filetype/") ||
                    lower.contains("loading.gif") ||
                    lower.endsWith("/none.gif")
                ) {
                    continue
                }
                val resolved = AppConfig.resolveUrl(baseUrl, raw)
                if (resolved.isNotBlank()) {
                    out.add(resolved)
                }
            }
        }

        // 1. Decrypted main content images first (if post uses content_deiyg)
        collectFrom(decryptedDoc?.body())
        // 2. Plain images inside div.message
        collectFrom(msgEl)
        // 3. Attachment image containers in the OP floor (outside div.message)
        val floorEl = msgEl?.parent()
        if (floorEl != null && out.size < maxImages) {
            for (container in floorEl.select(".img_list, .ainuo_attach, .mbn, .pattl")) {
                collectFrom(container)
                if (out.size >= maxImages) break
            }
        }

        return out.toList()
    }

    private fun parseThreadTags(doc: Document, baseUrl: String): List<ThreadTag> {
        val seen = mutableSetOf<String>()
        return doc.select(".av_tag a[href*=\"mod=tag\"], .av_tag a").mapNotNull { a ->
            val name = a.text().trim().ifBlank { a.attr("title").trim() }
            val href = a.attr("href").trim()
            if (name.isNotEmpty() && seen.add(name)) {
                ThreadTag(name = name, url = AppConfig.resolveUrl(baseUrl, href))
            } else {
                null
            }
        }
    }

    private fun extractCommentQuote(messageClone: Element): CommentQuote? {
        val quoteContainer = messageClone.selectFirst("div.quote, .grey.quote")
        val blockquote = quoteContainer?.selectFirst("blockquote")
            ?: messageClone.selectFirst("blockquote")
            ?: return null

        val bqCopy = blockquote.clone()
        val findPostLink = bqCopy.selectFirst("a[href*=\"findpost\"], a[href*=\"pid=\"]")
        val targetPid = findPostLink?.attr("href")?.let { extractId(PID_REGEX, it) }.orEmpty()
        val metaRaw = findPostLink?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()

        var quotedAuthor = ""
        var quotedTime = ""
        if (metaRaw.contains("发表于")) {
            val parts = metaRaw.split("发表于", limit = 2)
            quotedAuthor = parts[0].trim()
            quotedTime = parts.getOrNull(1)?.trim().orEmpty()
        } else if (metaRaw.isNotBlank()) {
            quotedAuthor = metaRaw
        }

        // Remove the meta link header so only clean quoted body text remains
        findPostLink?.let { link ->
            val parentFont = link.parent()?.takeIf { it.tagName().equals("font", true) }
            if (parentFont != null) parentFont.remove() else link.remove()
        }

        var excerpt = bqCopy.text()
            .replace('\u00A0', ' ')
            .trim()
            .removePrefix("引用:")
            .removePrefix("引用：")
            .trim()

        // Fallback if meta wasn't inside an <a> tag (plain "xxx 发表于 yyyy-MM-dd ...")
        if (quotedAuthor.isBlank() && excerpt.contains("发表于")) {
            val idx = excerpt.indexOf("发表于")
            val candidateAuthor = excerpt.substring(0, idx).trim()
            if (candidateAuthor.length in 1..30) {
                quotedAuthor = candidateAuthor
                val after = excerpt.substring(idx + 3).trim()
                val timeMatch = Regex("""^(\d{4}-\d{1,2}-\d{1,2}\s+\d{1,2}:\d{2}(?::\d{2})?)\s*""").find(after)
                if (timeMatch != null) {
                    quotedTime = timeMatch.groupValues[1]
                    excerpt = after.substring(timeMatch.range.last + 1).trim()
                }
            }
        }

        // Remove quote wrapper from cloned message so it won't render twice as a generic Quote block
        if (quoteContainer != null) quoteContainer.remove() else blockquote.remove()

        if (targetPid.isBlank() && quotedAuthor.isBlank() && excerpt.isBlank()) return null
        return CommentQuote(
            targetPid = targetPid,
            authorName = quotedAuthor.ifBlank { "原楼层" },
            timeText = quotedTime,
            excerpt = excerpt
        )
    }

    private fun parseSiblingAttachments(
        postEl: Element,
        baseUrl: String,
        existing: List<ContentBlock>
    ): List<ContentBlock> {
        val result = mutableListOf<ContentBlock>()
        val existingImgs = existing.filterIsInstance<ContentBlock.Image>().map { it.url }.toMutableSet()
        for (img in postEl.select(".img_list img, .ainuo_attach img, .mbn img")) {
            val raw = img.attr("zoomfile")
                .ifBlank { img.attr("file") }
                .ifBlank { img.attr("data-original") }
                .ifBlank { img.attr("src") }
            if (raw.isNotBlank() && !raw.startsWith("data:") && !raw.contains("smiley")) {
                val resolved = AppConfig.resolveUrl(baseUrl, raw)
                if (existingImgs.add(resolved)) {
                    result.add(ContentBlock.Image(resolved))
                }
            }
        }
        return result
    }

    private fun extractMainPostBlocks(mainEl: Element, baseUrl: String): List<ContentBlock> {
        val messageEl = mainEl.selectFirst("div.message") ?: return emptyList()

        // Check for protected content encrypted in <script>var string = '...';</script> for #content_deiyg
        val deiygDiv = messageEl.getElementById("content_deiyg")
        if (deiygDiv != null) {
            val scriptText = messageEl.select("script").joinToString("\n") { it.data().ifBlank { it.html() } }
            val match = ENCRYPTED_STRING_REGEX.find(scriptText)
            if (match != null) {
                val decryptedHtml = decryptProtectedContent(match.groupValues[1])
                if (!decryptedHtml.isNullOrBlank()) {
                    val decryptedDoc = Jsoup.parseBodyFragment(decryptedHtml, baseUrl)
                    val decryptedBlocks = parseMessageBlocks(decryptedDoc.body(), baseUrl, includeParentAttachments = false)
                    // Also append any pansell preview or sibling attachments if present
                    val extraBlocks = parseOutsideMediaAndPreview(mainEl, baseUrl, decryptedBlocks)
                    return decryptedBlocks + extraBlocks
                }
            }
        }

        // Remove temporary loading placeholder if present so user never sees "内容正在加载..."
        val cloned = messageEl.clone()
        cloned.getElementById("content_loading")?.remove()
        cloned.getElementById("downcon")?.remove()
        cloned.getElementById("hidebox")?.remove()
        cloned.getElementById("hidebox1")?.remove()
        cloned.getElementById("hidebg")?.remove()
        cloned.select(".pansell-fade").remove()

        val baseBlocks = parseMessageBlocks(cloned, baseUrl, includeParentAttachments = true)
        val extraBlocks = parseOutsideMediaAndPreview(mainEl, baseUrl, baseBlocks)
        return baseBlocks + extraBlocks
    }

    private fun parseOutsideMediaAndPreview(
        mainEl: Element,
        baseUrl: String,
        existing: List<ContentBlock>
    ): List<ContentBlock> {
        val extra = mutableListOf<ContentBlock>()
        val existingImgs = existing.filterIsInstance<ContentBlock.Image>().map { it.url }.toMutableSet()

        // Capture any sibling attachment image galleries outside .message
        for (img in mainEl.select(".img_list img, .ainuo_attach img, .mbn img, .pattl img")) {
            val raw = img.attr("zoomfile")
                .ifBlank { img.attr("file") }
                .ifBlank { img.attr("data-original") }
                .ifBlank { img.attr("src") }
            if (raw.isNotBlank() && !raw.startsWith("data:") && !raw.contains("smiley", ignoreCase = true)) {
                val resolved = AppConfig.resolveUrl(baseUrl, raw)
                if (existingImgs.add(resolved)) {
                    extra.add(ContentBlock.Image(resolved))
                }
            }
        }
        return extra
    }

    private fun parsePurchaseInfo(doc: Document, baseUrl: String, tid: String, fallbackFormHash: String): PurchaseInfo? {
        val downcon = doc.getElementById("downcon")
        val payForm = doc.getElementById("paytipform")
        val triggerBtn = downcon?.selectFirst("a.pv-btn") ?: doc.selectFirst("a.pv-btn")

        if (downcon == null && payForm == null) {
            // Also check classic Discuz pay link (mod=misc&action=pay)
            val classicPayLink = doc.selectFirst("a[href*=\"action=pay\"]") ?: return null
            val lockedText = doc.selectFirst(".locked")?.text()?.trim().orEmpty()
            return PurchaseInfo(
                title = "付费主题",
                priceText = lockedText.ifBlank { "需要购买" },
                buyersText = "",
                notes = lockedText,
                confirmMessage = "确认支付并解锁此主题？",
                actionUrl = AppConfig.resolveUrl(baseUrl, classicPayLink.attr("href")),
                formHash = fallbackFormHash,
                tid = tid,
                pid = "",
                canPurchase = true,
                blockReason = "",
                isVideo = false
            )
        }

        val title = downcon?.selectFirst(".pv-hd span")?.text()?.trim().orEmpty().ifBlank { "付费内容" }
        val buyersText = downcon?.selectFirst(".pv-hd em")?.text()?.trim().orEmpty()
        val priceText = downcon?.selectFirst(".pv-price")?.text()?.trim().orEmpty().ifBlank { "付费解锁" }
        val notes = downcon?.selectFirst(".pv-notes")?.clone()
            ?.apply { select("b").remove() }?.text()?.trim().orEmpty()

        val hidebox = doc.getElementById("hidebox")
        val hidebox1 = doc.getElementById("hidebox1")
        val confirmMessage = hidebox?.selectFirst(".pv-pop-msg")?.text()?.trim().orEmpty()
            .ifBlank { "确认支付 $priceText 并解锁完整内容？" }

        val onclickAttr = triggerBtn?.attr("onclick").orEmpty()
        val blockedByGroup = onclickAttr.contains("show1_pansell")
        val blockReason = hidebox1?.selectFirst(".pv-pop-msg")?.text()?.trim().orEmpty()

        val formAction = payForm?.attr("action")?.takeIf { it.isNotBlank() } ?: "plugin.php?id=jnpar_pansell:pay"
        val formHash = payForm?.selectFirst("input[name=formhash]")?.attr("value")?.takeIf { it.isNotBlank() }
            ?: fallbackFormHash
        val formTid = payForm?.selectFirst("input[name=tid]")?.attr("value")?.takeIf { it.isNotBlank() } ?: tid
        val formPid = payForm?.selectFirst("input[name=pid]")?.attr("value").orEmpty()

        return PurchaseInfo(
            title = title,
            priceText = priceText,
            buyersText = buyersText,
            notes = notes,
            confirmMessage = confirmMessage,
            actionUrl = AppConfig.resolveUrl(baseUrl, formAction),
            formHash = formHash,
            tid = formTid,
            pid = formPid,
            canPurchase = !blockedByGroup && payForm != null,
            blockReason = if (blockedByGroup) blockReason.ifBlank { "当前用户组暂无购买权限" } else "",
            isVideo = title.contains("视频") || doc.getElementById("video-loading") != null
        )
    }

    private fun parseMessageBlocks(
        messageEl: Element,
        baseUrl: String,
        includeParentAttachments: Boolean
    ): List<ContentBlock> {
        val result = mutableListOf<ContentBlock>()
        val textBuffer = StringBuilder()

        fun flushText() {
            val cleaned = textBuffer.toString()
                .replace('\u00A0', ' ')
                .replace(Regex("[ \\t]+\n"), "\n")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
            textBuffer.clear()
            if (cleaned.isNotEmpty()) {
                result.add(ContentBlock.Paragraph(cleaned))
            }
        }

        fun walk(node: Node) {
            when (node) {
                is TextNode -> {
                    val t = node.text()
                    if (t.isNotEmpty()) textBuffer.append(t)
                }

                is Element -> {
                    val tag = node.tagName().lowercase()
                    when {
                        tag == "script" || tag == "style" || tag == "canvas" -> return
                        node.id() in setOf("downcon", "hidebox", "hidebox1", "hidebg", "content_loading", "video-loading") -> return

                        tag == "br" -> textBuffer.append("\n")

                        node.hasClass("locked") || node.hasClass("showhide") -> {
                            flushText()
                            val msg = node.text().trim()
                            if (msg.isNotEmpty()) {
                                result.add(ContentBlock.PaywallNotice(msg))
                            }
                        }

                        tag == "blockquote" || node.hasClass("quote") -> {
                            flushText()
                            val quoteText = node.text().trim()
                            if (quoteText.isNotEmpty()) {
                                result.add(ContentBlock.Quote(quoteText))
                            }
                        }

                        tag == "img" -> {
                            val rawUrl = node.attr("zoomfile")
                                .ifBlank { node.attr("file") }
                                .ifBlank { node.attr("data-original") }
                                .ifBlank { node.attr("src") }
                            val isSmiley = rawUrl.contains("smiley", ignoreCase = true) ||
                                node.hasAttr("smilieid")
                            if (!isSmiley && rawUrl.isNotBlank() && !rawUrl.startsWith("data:")) {
                                flushText()
                                result.add(ContentBlock.Image(AppConfig.resolveUrl(baseUrl, rawUrl)))
                            }
                        }

                        tag == "a" -> {
                            val href = node.attr("href").trim()
                            val label = node.text().trim()
                            val isSpecialLink = href.startsWith("http") ||
                                href.contains("mod=attachment") ||
                                href.contains("dc_sell:pay") ||
                                href.contains("/pan/")
                            if (isSpecialLink && label.isNotEmpty()) {
                                flushText()
                                result.add(
                                    ContentBlock.Link(
                                        label = label,
                                        url = AppConfig.resolveUrl(baseUrl, href)
                                    )
                                )
                            } else {
                                node.childNodes().forEach(::walk)
                            }
                        }

                        tag == "p" || tag == "div" || tag == "li" || tag == "h1" || tag == "h2" || tag == "h3" -> {
                            if (textBuffer.isNotEmpty() && !textBuffer.endsWith("\n")) {
                                textBuffer.append("\n")
                            }
                            node.childNodes().forEach(::walk)
                            if (textBuffer.isNotEmpty() && !textBuffer.endsWith("\n")) {
                                textBuffer.append("\n")
                            }
                        }

                        else -> node.childNodes().forEach(::walk)
                    }
                }
            }
        }

        messageEl.childNodes().forEach(::walk)
        flushText()

        if (includeParentAttachments) {
            val parent = messageEl.parent()
            if (parent != null) {
                val existingImgs = result.filterIsInstance<ContentBlock.Image>().map { it.url }.toMutableSet()
                for (img in parent.select(".img_list img, .ainuo_attach img, .mbn img")) {
                    val raw = img.attr("zoomfile")
                        .ifBlank { img.attr("file") }
                        .ifBlank { img.attr("data-original") }
                        .ifBlank { img.attr("src") }
                    if (raw.isNotBlank() && !raw.startsWith("data:") && !raw.contains("smiley")) {
                        val resolved = AppConfig.resolveUrl(baseUrl, raw)
                        if (existingImgs.add(resolved)) {
                            result.add(ContentBlock.Image(resolved))
                        }
                    }
                }
            }
        }

        return result
    }

    fun parseCircles(html: String, baseUrl: String): List<CircleCategory> {
        val doc = Jsoup.parse(html, baseUrl)
        val categories = mutableListOf<CircleCategory>()

        val tabLinks = doc.select("ul#forum-plate-bar li.item a.tab-link")
        for (a in tabLinks) {
            val href = a.attr("href").trim()
            if (!href.startsWith("#")) continue
            val tabId = href.removePrefix("#")
            val catName = a.text().trim()
            val tabEl = doc.getElementById(tabId) ?: continue

            val items = mutableListOf<CircleItem>()
            for (row in tabEl.select("ul.fnav-list li a.fnav-row")) {
                val fid = extractId(FID_REGEX, row.attr("href"))
                if (fid.isEmpty()) continue
                val icon = row.selectFirst("img.cm-gico")?.attr("src").orEmpty()
                val name = row.selectFirst("h2")?.text()?.trim().orEmpty()
                val desc = row.selectFirst(".fnav-desc")?.text()?.trim()
                    ?: row.selectFirst("p")?.text()?.trim().orEmpty()
                if (name.isNotEmpty()) {
                    items.add(
                        CircleItem(
                            fid = fid,
                            name = name,
                            iconUrl = AppConfig.resolveUrl(baseUrl, icon),
                            subtitle = desc
                        )
                    )
                }
            }
            if (items.isNotEmpty()) {
                categories.add(CircleCategory(id = tabId, name = catName, items = items))
            }
        }
        return categories
    }

    fun parseFollowFeed(html: String, baseUrl: String, page: Int = 1): FollowPage {
        val doc = Jsoup.parse(html, baseUrl)
        if (html.contains("mod=logging&action=login") && doc.select("div.middle h3.subject").isEmpty()) {
            return FollowPage(emptyList(), emptyList(), page = page, hasNext = false, requiresLogin = true)
        }

        val authors = mutableListOf<FollowedAuthor>()
        val seenUids = mutableSetOf<String>()
        for (a in doc.select("a[href*=\"home.php?mod=space&uid=\"]")) {
            val img = a.selectFirst(".icon img") ?: continue
            val uid = extractId(UID_REGEX, a.attr("href"))
            val name = a.selectFirst("em.tit")?.text()?.trim().orEmpty()
            if (uid.isNotEmpty() && name.isNotEmpty() && seenUids.add(uid)) {
                authors.add(
                    FollowedAuthor(
                        uid = uid,
                        name = name,
                        avatar = AppConfig.resolveUrl(baseUrl, img.attr("src"))
                    )
                )
            }
        }

        val items = mutableListOf<FollowItem>()
        for (mid in doc.select("div.middle")) {
            val li = mid.parent() ?: continue
            val subjectLink = mid.selectFirst("h3.subject a[href*=\"tid=\"]") ?: continue
            val tid = extractId(TID_REGEX, subjectLink.attr("href"))
            if (tid.isEmpty()) continue

            val authorLink = li.selectFirst(".top .username a")
            val authorUid = authorLink?.attr("href")?.let { extractId(UID_REGEX, it) }.orEmpty()
            val authorName = authorLink?.text()?.trim().orEmpty()
            val authorAvatar = li.selectFirst(".top .avatar img")?.attr("src")
                ?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()
            val timeText = li.selectFirst(".top .datetime")?.text()?.trim().orEmpty()

            val thumbs = mid.select(".piclist img")
                .mapNotNull { img ->
                    val raw = img.attr("data-original").ifBlank { img.attr("src") }
                    if (raw.isBlank() || raw.startsWith("data:")) null else AppConfig.resolveUrl(baseUrl, raw)
                }
                .distinct()
                .take(4)

            val ems = li.select(".bottom em")
            val views = ems.getOrNull(0)?.text()?.trim().orEmpty()
            val replies = ems.getOrNull(1)?.text()?.trim().orEmpty()
            val likes = ems.getOrNull(2)?.text()?.trim().orEmpty()

            items.add(
                FollowItem(
                    tid = tid,
                    title = subjectLink.text().trim(),
                    authorUid = authorUid,
                    authorName = authorName.ifEmpty { "已关注" },
                    authorAvatar = authorAvatar,
                    timeText = timeText,
                    views = views,
                    replies = replies,
                    likes = likes,
                    thumbnails = thumbs
                )
            )
        }

        val hasNext = doc.selectFirst(".pg a.nxt") != null ||
            doc.select(".pg a[href*=\"page=\"]").any {
                (extractId(PAGE_REGEX, it.attr("href")).toIntOrNull() ?: 0) > page
            }
        val totalPages = parseTotalPages(doc, html, page, hasNext)

        return FollowPage(
            authors = authors,
            items = items,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext,
            requiresLogin = false
        )
    }

    fun parseProfile(html: String, baseUrl: String): UserProfile? {
        val doc = Jsoup.parse(html, baseUrl)
        val card = doc.selectFirst("div.avatar_m")

        val userAnchor = card?.selectFirst(".img_right h2 a")
        val username = userAnchor?.text()?.trim().orEmpty()
        val uid = userAnchor?.attr("href")?.let { extractId(UID_REGEX, it) }
            ?.ifEmpty {
                card.selectFirst(".img_right span.uid")?.text()?.replace("UID:", "")?.trim().orEmpty()
            }
            ?.ifEmpty { extractId(DISCUZ_UID_REGEX, html) }
            .orEmpty()
        if (username.isEmpty() && uid.isEmpty()) return null

        val avatar = card?.selectFirst(".img_left1 img")?.attr("src")
            ?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()

        val online = card?.select(".img_right h2 span")
            ?.lastOrNull { !it.hasClass("uid") }?.text()?.trim().orEmpty()

        val pills = card?.select(".img_right p a").orEmpty()
        var group = pills.getOrNull(0)?.text()?.trim().orEmpty()
        var following = pills.getOrNull(1)?.selectFirst("span")?.text()?.trim()
            ?: pills.getOrNull(1)?.text()?.replace("关注：", "")?.trim().orEmpty()
        var followers = pills.getOrNull(2)?.selectFirst("span")?.text()?.trim()
            ?: pills.getOrNull(2)?.text()?.replace("粉丝：", "")?.trim().orEmpty()

        val formHash = doc.selectFirst("input[name=formhash]")?.attr("value").orEmpty()
            .ifBlank { extractId(FORMHASH_REGEX, html) }
        val currentUid = extractId(DISCUZ_UID_REGEX, html)
        val followNode = card?.selectFirst("span[id^=\"tex_\"], .guanzhu a, a[id^=\"a_followmod_\"]")
        val isFollowing = followNode != null && (
            followNode.text().contains("已关注") ||
                followNode.text().contains("取消关注") ||
                followNode.text().contains("已收听") ||
                followNode.hasClass("ygz") ||
                followNode.hasClass("flw_btn_unfo") ||
                followNode.attr("href").contains("op=del") ||
                followNode.attr("ainuoto").contains("op=del")
            )
        val unreadNoticeText = doc.selectFirst(".ainuo_userinfo .section1 li.a2 span")?.text()?.trim().orEmpty()
        val parsedUnread = parseUnreadCounts(html)
        val mergedUnread = if (parsedUnread.totalAll == 0 && unreadNoticeText.isNotBlank()) {
            val n = extractId(NUMBER_REGEX, unreadNoticeText).toIntOrNull() ?: 0
            MessageUnreadCounts(totalNotice = n)
        } else {
            parsedUnread
        }

        var threadCount = ""
        var replyCount = ""
        var friendCount = ""
        var upgradeTip = ""
        var signature = ""
        var regDate = ""
        var lastVisit = ""
        var lastPost = ""
        var onlineTime = ""
        val credits = mutableListOf<CreditItem>()

        val profileSection = doc.selectFirst("div.ainuo_u_profile")
        if (profileSection != null) {
            for (a in profileSection.select("ul.tjxx li a")) {
                val valText = a.selectFirst("span")?.text()?.trim().orEmpty()
                val label = a.clone().apply { select("span").remove() }.text().trim()
                if (valText.isEmpty()) continue
                when {
                    label.contains("关注") -> following = valText
                    label.contains("粉丝") -> followers = valText
                    label.contains("好友") -> friendCount = valText
                    label.contains("回帖") -> replyCount = valText
                    label.contains("主题") -> threadCount = valText
                }
            }

            val creditLabels = setOf("积分", "威望", "金钱", "贡献", "元宝", "金元币", "元")
            for (li in profileSection.select("ul li")) {
                val emText = li.selectFirst("em")?.text()
                    ?.replace('\u00A0', ' ')
                    ?.trim()
                    ?.trimEnd('：', ':')
                    .orEmpty()
                if (emText.isEmpty()) continue
                val spanEl = li.selectFirst("span")
                val value = spanEl?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
                when {
                    emText == "个性签名" -> if (value.isNotBlank()) signature = value
                    emText in creditLabels -> if (value.isNotBlank()) credits.add(CreditItem(emText, value))
                    emText == "用户组" -> {
                        val tip = spanEl?.attr("tip")?.trim().orEmpty()
                        if (tip.isNotBlank()) upgradeTip = tip
                        val grpName = spanEl?.selectFirst("a")?.text()?.trim().orEmpty().ifBlank { value }
                        if (grpName.isNotBlank()) group = grpName
                    }
                    emText == "在线时间" -> onlineTime = value
                    emText == "注册时间" -> regDate = value
                    emText == "最后访问" -> lastVisit = value
                    emText == "上次发表时间" -> lastPost = value
                }
            }
        }

        return UserProfile(
            uid = uid,
            username = username.ifBlank { "UID $uid" },
            avatar = avatar,
            userGroup = group,
            followingCount = following.ifEmpty { "0" },
            followersCount = followers.ifEmpty { "0" },
            onlineStatus = online,
            threadCount = threadCount,
            replyCount = replyCount,
            friendCount = friendCount,
            credits = credits,
            upgradeTip = upgradeTip,
            signature = signature,
            regDate = regDate,
            lastVisit = lastVisit,
            lastPost = lastPost,
            onlineTime = onlineTime,
            unreadNoticeText = unreadNoticeText,
            unreadCounts = mergedUnread,
            formHash = formHash,
            currentUid = currentUid,
            isFollowing = isFollowing
        )
    }

    fun mergeProfileDetails(primary: UserProfile, detail: UserProfile?): UserProfile {
        if (detail == null) return primary
        val mergedCounts = if (detail.unreadCounts.totalAll > primary.unreadCounts.totalAll) {
            detail.unreadCounts
        } else {
            primary.unreadCounts
        }
        return primary.copy(
            avatar = primary.avatar.ifBlank { detail.avatar },
            userGroup = detail.userGroup.ifBlank { primary.userGroup },
            followingCount = detail.followingCount.takeIf { it.isNotBlank() && it != "0" } ?: primary.followingCount,
            followersCount = detail.followersCount.takeIf { it.isNotBlank() && it != "0" } ?: primary.followersCount,
            onlineStatus = primary.onlineStatus.ifBlank { detail.onlineStatus },
            threadCount = detail.threadCount.ifBlank { primary.threadCount },
            replyCount = detail.replyCount.ifBlank { primary.replyCount },
            friendCount = detail.friendCount.ifBlank { primary.friendCount },
            credits = detail.credits.ifEmpty { primary.credits },
            upgradeTip = detail.upgradeTip.ifBlank { primary.upgradeTip },
            signature = detail.signature.ifBlank { primary.signature },
            regDate = detail.regDate.ifBlank { primary.regDate },
            lastVisit = detail.lastVisit.ifBlank { primary.lastVisit },
            lastPost = detail.lastPost.ifBlank { primary.lastPost },
            onlineTime = detail.onlineTime.ifBlank { primary.onlineTime },
            unreadNoticeText = primary.unreadNoticeText.ifBlank { detail.unreadNoticeText },
            unreadCounts = mergedCounts,
            formHash = primary.formHash.ifBlank { detail.formHash },
            currentUid = primary.currentUid.ifBlank { detail.currentUid },
            isFollowing = detail.isFollowing || primary.isFollowing
        )
    }

    fun parseUnreadCounts(html: String): MessageUnreadCounts {
        val doc = Jsoup.parse(html)
        var pm = 0
        var announce = 0
        var mypost = 0
        var interactive = 0
        var system = 0
        var app = 0
        var totalNotice = 0

        // 1. Desktop Discuz #myprompt_menu gives exact per-category unread counts without marking anything read
        val menuLinks = doc.select("#myprompt_menu li a")
        for (a in menuLinks) {
            val href = a.attr("href")
            val rqNum = a.selectFirst("span.rq, em.rq")?.text()?.let { extractId(NUMBER_REGEX, it).toIntOrNull() }
            val parenNum = Regex("""[（(]\s*(\d+)\s*[）)]""").find(a.text())?.groupValues?.getOrNull(1)?.toIntOrNull()
            val count = rqNum ?: parenNum ?: 0
            when {
                href.contains("do=pm") && href.contains("announcepm") -> announce = maxOf(announce, count)
                href.contains("do=pm") -> {
                    val hasNewDot = a.selectFirst("em.prompt_news") != null && a.selectFirst("em.prompt_news_0") == null
                    pm = maxOf(pm, if (count > 0) count else if (hasNewDot) 1 else 0)
                }
                href.contains("view=mypost") -> mypost = maxOf(mypost, count)
                href.contains("view=interactive") -> interactive = maxOf(interactive, count)
                href.contains("view=system") -> system = maxOf(system, count)
                href.contains("view=app") -> app = maxOf(app, count)
            }
        }

        // 2. Desktop h5n.shownotification fallback ('notice_system', ..., '系统提醒 (102)')
        val h5Regex = Regex("""shownotification\(\s*'notice_(\w+)'[^)]*?\((\d+)\)""")
        for (m in h5Regex.findAll(html)) {
            val cat = m.groupValues[1]
            val n = m.groupValues[2].toIntOrNull() ?: 0
            when (cat) {
                "mypost" -> mypost = maxOf(mypost, n)
                "interactive" -> interactive = maxOf(interactive, n)
                "system" -> system = maxOf(system, n)
                "app" -> app = maxOf(app, n)
            }
        }

        // 3. Header #pm_ntc / #myprompt and mobile mycenter li.a2 span
        doc.getElementById("pm_ntc")?.let { el ->
            val n = extractId(NUMBER_REGEX, el.text()).toIntOrNull() ?: 0
            if (n > 0) pm = maxOf(pm, n)
            else if (el.hasClass("new") && pm == 0) pm = 1
        }
        doc.getElementById("myprompt")?.let { el ->
            val n = extractId(NUMBER_REGEX, el.text()).toIntOrNull() ?: 0
            if (n > 0) totalNotice = maxOf(totalNotice, n)
        }
        doc.selectFirst(".ainuo_userinfo .section1 li.a2 span")?.text()?.let { txt ->
            val n = extractId(NUMBER_REGEX, txt).toIntOrNull() ?: 0
            if (n > 0) totalNotice = maxOf(totalNotice, n)
        }
        doc.selectFirst(".ainuo_userinfo .section1 li.a1 span")?.text()?.let { txt ->
            val n = extractId(NUMBER_REGEX, txt).toIntOrNull() ?: 0
            if (n > 0) pm = maxOf(pm, n)
        }

        // 4. Mobile notice tabs dot fallback (.ainuo_usertb .tb li a em)
        for (li in doc.select(".ainuo_usertb ul.tb li")) {
            val a = li.selectFirst("a[href*=\"do=notice\"]") ?: continue
            val em = a.selectFirst("em") ?: continue
            val n = extractId(NUMBER_REGEX, em.text()).toIntOrNull() ?: 1
            val href = a.attr("href")
            when {
                href.contains("view=mypost") -> mypost = maxOf(mypost, n)
                href.contains("view=interactive") -> interactive = maxOf(interactive, n)
                href.contains("view=system") -> system = maxOf(system, n)
                href.contains("view=app") -> app = maxOf(app, n)
            }
        }

        val sumNotices = mypost + interactive + system + app
        totalNotice = maxOf(totalNotice, sumNotices)
        return MessageUnreadCounts(
            pm = pm,
            announce = announce,
            mypost = mypost,
            interactive = interactive,
            system = system,
            app = app,
            totalNotice = totalNotice
        )
    }

    fun parseUserThreads(html: String, baseUrl: String, filter: String, page: Int): UserThreadsPage {
        val doc = Jsoup.parse(html, baseUrl)
        val items = mutableListOf<UserThreadItem>()
        val seen = mutableSetOf<String>()

        for (li in doc.select("div.ainuo_userthreadlist > ul > li")) {
            if (li.hasClass("areply")) continue
            val link = li.selectFirst(".atit a[href*=\"tid=\"]") ?: continue
            val tid = extractId(TID_REGEX, link.attr("href"))
            if (tid.isEmpty() || !seen.add(tid)) continue

            val badges = li.select(".abadge")
                .map { it.text().trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val title = link.clone().apply { select(".abadge").remove() }.text().trim()
            if (title.isEmpty()) continue

            val meta = li.selectFirst("p.ameta")
            val numText = meta?.selectFirst(".num")?.text()?.trim().orEmpty()
            val numMatch = REPLY_VIEW_REGEX.find(numText)
            val repliesCount = numMatch?.groupValues?.getOrNull(1).orEmpty()
            val viewsCount = numMatch?.groupValues?.getOrNull(2).orEmpty()

            val hideBtnText = meta?.selectFirst(".ahide b")?.text()?.trim().orEmpty()
            val isHidden = badges.any { it.contains("隐藏") } || hideBtnText.contains("显示")

            val cleanMeta = meta?.clone()?.apply {
                select(".ahide, .num, .abadge").remove()
            }?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
            val metaParts = cleanMeta.split("·").map { it.trim() }.filter { it.isNotEmpty() }
            val boardName = metaParts.getOrNull(0).orEmpty()
            val timeText = metaParts.getOrNull(1).orEmpty()

            items.add(
                UserThreadItem(
                    tid = tid,
                    title = title,
                    boardName = boardName,
                    timeText = timeText,
                    repliesCount = repliesCount,
                    viewsCount = viewsCount,
                    statusBadges = badges,
                    isHidden = isHidden
                )
            )
        }

        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, html, page, hasNext)
        return UserThreadsPage(
            items = items,
            filter = filter,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext
        )
    }

    fun parseUserReplies(html: String, baseUrl: String, filter: String, page: Int): UserRepliesPage {
        val doc = Jsoup.parse(html, baseUrl)
        val items = mutableListOf<UserReplyItem>()
        val seen = mutableSetOf<String>()

        for (li in doc.select("div.ainuo_userthreadlist > ul > li.areply, div.ainuo_userthreadlist > ul > li:has(p.asub)")) {
            val link = li.selectFirst(".atit a[href]") ?: continue
            val href = link.attr("href")
            val tid = extractId(PTID_REGEX, href).ifBlank { extractId(TID_REGEX, href) }
            val pid = extractId(PID_REGEX, href)
            if (tid.isEmpty()) continue
            val key = "${tid}_${pid.ifBlank { items.size.toString() }}"
            if (!seen.add(key)) continue

            val badges = li.select(".abadge")
                .map { it.text().trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val replyText = link.clone().apply { select(".abadge").remove() }.text().trim()
            val threadTitle = li.selectFirst("p.asub")?.text()?.trim().orEmpty()

            val cleanMeta = li.selectFirst("p.ameta")?.clone()?.apply {
                select(".ahide, .num, .abadge").remove()
            }?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
            val metaParts = cleanMeta.split("·").map { it.trim() }.filter { it.isNotEmpty() }
            val boardName = metaParts.getOrNull(0).orEmpty()
            val timeText = metaParts.getOrNull(1).orEmpty()

            items.add(
                UserReplyItem(
                    tid = tid,
                    pid = pid,
                    replyText = replyText.ifBlank { "查看回复" },
                    threadTitle = threadTitle,
                    boardName = boardName,
                    timeText = timeText,
                    statusBadges = badges
                )
            )
        }

        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, html, page, hasNext)
        return UserRepliesPage(
            items = items,
            filter = filter,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext
        )
    }

    fun parseFavorites(html: String, baseUrl: String, type: String, page: Int): FavoritePage {
        val doc = Jsoup.parse(html, baseUrl)
        val formHash = doc.selectFirst("input[name=formhash]")?.attr("value").orEmpty()
            .ifBlank { extractId(FORMHASH_REGEX, html) }
        val items = mutableListOf<FavoriteItem>()

        for (li in doc.select("ul#favorite_ul > li[id^=\"fav_\"]")) {
            val favId = li.id().removePrefix("fav_").trim()
            val typeLabel = li.selectFirst("> span")?.text()?.trim().orEmpty()
            val targetLink = li.selectFirst("a[href*=\"tid=\"], a[href*=\"fid=\"]") ?: continue
            val href = targetLink.attr("href")
            val tid = extractId(TID_REGEX, href)
            val fid = extractId(FID_REGEX, href)
            val isBoard = tid.isEmpty() && fid.isNotEmpty()
            val targetId = if (isBoard) fid else tid
            if (targetId.isEmpty()) continue
            val title = targetLink.text().trim()
            val timeText = li.selectFirst("p.xg1")?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()

            items.add(
                FavoriteItem(
                    favId = favId,
                    typeLabel = typeLabel.ifBlank { if (isBoard) "版块" else "帖子" },
                    targetId = targetId,
                    title = title.ifBlank { if (isBoard) "版块 #$targetId" else "帖子 #$targetId" },
                    timeText = timeText,
                    isBoard = isBoard
                )
            )
        }

        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, html, page, hasNext)
        return FavoritePage(
            items = items,
            type = type,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext,
            formHash = formHash
        )
    }

    fun parseSignInDetail(html: String, baseUrl: String): SignInDetail {
        val doc = Jsoup.parse(html, baseUrl)
        val header = checkNotNull(doc.selectFirst(".k_misign_header")) { "未获取到签到详情" }
        val avatar = header.selectFirst("img")?.attr("src")
            ?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()
        val username = header.children()
            .firstOrNull { !it.hasClass("info") && it.selectFirst("img") == null && it.text().isNotBlank() }
            ?.text()?.trim().orEmpty()

        var recentReward = ""
        var signLevel = ""
        var streakDays = ""
        var totalDays = ""
        for (item in header.select(".info .item")) {
            val divs = item.children().map { it.text().trim() }.filter { it.isNotEmpty() }
            val label = divs.getOrNull(0).orEmpty()
            val value = divs.getOrNull(1).orEmpty()
            when {
                label.contains("最近奖励") -> recentReward = value
                label.contains("签到等级") -> signLevel = value
                label.contains("连续签到") -> streakDays = value
                label.contains("累计签到") -> totalDays = value
            }
        }

        val signButtons = doc.select(".k_misign_header ~ a, .k_misign_header a, .k_misign_header + * a")
        val actionLabel = Regex("(?:立即|马上|我要|点击|去|今日|今天|一键)?签到[!！]?")
        val statuses = signButtons.mapNotNull { button ->
            val label = button.text().replace(" ", "")
            when {
                label.contains("已签到") || label.contains("已经签到") || label.contains("签到成功") -> true
                actionLabel.matches(label) || button.attr("href").contains("operation=qiandao") -> button.hasClass("btn_visited")
                else -> null
            }
        }
        check(statuses.isNotEmpty()) { "未获取到签到状态" }
        val isSigned = true in statuses

        var todayUsers = ""
        var yesterdayUsers = ""
        var recordHigh = ""
        for (li in doc.select(".comiis_qdinfo ul li")) {
            val label = li.selectFirst("span.comiis_tm")?.text()?.trim().orEmpty()
            val value = li.clone().apply { select("span").remove() }.text().trim()
            when {
                label.contains("今日") -> todayUsers = value
                label.contains("昨日") -> yesterdayUsers = value
                label.contains("最高") -> recordHigh = value
            }
        }

        return SignInDetail(
            username = username,
            avatar = avatar,
            isSigned = isSigned,
            recentReward = recentReward.ifBlank { "-" },
            signLevel = signLevel.ifBlank { "-" },
            streakDays = streakDays.ifBlank { "0" },
            totalDays = totalDays.ifBlank { "0天" },
            todayTotalUsers = todayUsers,
            yesterdayTotalUsers = yesterdayUsers,
            recordHighUsers = recordHigh
        )
    }

    fun parseNotices(html: String, baseUrl: String): List<NoticeItem> {
        val doc = Jsoup.parse(html, baseUrl)
        val result = mutableListOf<NoticeItem>()
        for (el in doc.select(".nts .ntsimg")) {
            val id = el.attr("notice").ifBlank { "n_${result.size}" }
            val avatarImg = el.selectFirst(".img_l img")?.attr("src")
                ?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()
            val authorLink = el.selectFirst(".img_l a[href*=\"uid=\"]")
            val bodyEl = el.selectFirst(".ntc_body")
            val authorUid = authorLink?.attr("href")?.let { extractId(UID_REGEX, it) }
                ?.ifBlank { bodyEl?.selectFirst("a[href*=\"uid=\"]")?.attr("href")?.let { extractId(UID_REGEX, it) }.orEmpty() }
                .orEmpty()
            val authorName = bodyEl?.selectFirst("a[href*=\"uid=\"]")?.text()?.trim().orEmpty()
            val timeText = el.selectFirst(".atime")?.text()?.trim().orEmpty()
            val threadLink = bodyEl?.selectFirst("a[href*=\"ptid=\"], a[href*=\"tid=\"]")
            val threadHref = threadLink?.attr("href").orEmpty()
            val tid = extractId(PTID_REGEX, threadHref).ifBlank { extractId(TID_REGEX, threadHref) }
            val pid = extractId(PID_REGEX, threadHref)
            val bodyText = bodyEl?.clone()?.apply { select("a.lit").remove() }?.text()
                ?.replace('\u00A0', ' ')?.trim().orEmpty()
            if (bodyText.isNotBlank()) {
                result.add(
                    NoticeItem(
                        id = id,
                        authorUid = authorUid,
                        authorName = authorName,
                        authorAvatar = avatarImg,
                        timeText = timeText,
                        bodyText = bodyText,
                        tid = tid,
                        pid = pid
                    )
                )
            }
        }
        return result
    }

    fun parsePmList(html: String, baseUrl: String, isAnnounce: Boolean = false): List<PmItem> {
        val doc = Jsoup.parse(html, baseUrl)
        val result = mutableListOf<PmItem>()
        val seen = mutableSetOf<String>()
        val nodes = doc.select(
            ".ainuo_pmbox .pmbox ul li, .ainuo_pmbox ul.pm_list li, .ainuo_pmbox dl[id^=\"pmlist_\"], " +
                ".pmbox ul li, ul.pm_list li, #pmlist ul li, .ainuo_pmbox .ainuo_pm_list li"
        )
        for (item in nodes) {
            if (item.closest("ul.tb") != null || item.closest(".ainuo_usertb") != null) continue
            val link = item.selectFirst("a[href*=\"do=pm\"], a[href*=\"touid=\"], a[href*=\"pmid=\"], a[href]") ?: continue
            val href = link.attr("href")
            val uid = extractId(TOUID_REGEX, href).ifBlank { extractId(UID_REGEX, href) }
            val pmid = extractId(PMID_REGEX, href).ifBlank { item.id().removePrefix("pmlist_") }
            val avatar = item.selectFirst("img")?.attr("src")
                ?.takeIf { it.isNotBlank() && !it.startsWith("data:") }
                ?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()
            val author = item.selectFirst(".name, h3, h4, .cl .z a, .cl .z, .username, strong")?.text()?.trim().orEmpty()
            val timeText = item.selectFirst(".time, .atime, .xg1, em.y, span.y")?.text()?.trim().orEmpty()
            val excerpt = item.selectFirst("p, .grey, .pm_c, .con")?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
                .ifBlank {
                    item.clone().apply {
                        select(".name, h3, h4, .time, .atime, .num").remove()
                    }.text().replace('\u00A0', ' ').trim()
                }
            val isUnread = item.hasClass("newpm") ||
                item.selectFirst(".num, .new, .unread, em.newpm") != null ||
                item.text().contains("[未读]")
            val key = if (uid.isNotBlank()) "u_$uid" else "p_${pmid.ifBlank { "${author}_${excerpt.hashCode()}" }}"
            if ((author.isNotBlank() || excerpt.isNotBlank()) && seen.add(key)) {
                result.add(
                    PmItem(
                        uid = uid,
                        authorName = author.ifBlank { if (isAnnounce) "系统公告" else "站内私信" },
                        avatar = avatar,
                        excerpt = excerpt,
                        timeText = timeText,
                        isUnread = isUnread,
                        isAnnounce = isAnnounce,
                        pmid = pmid
                    )
                )
            }
        }
        return result
    }

    fun parsePmChat(
        html: String,
        baseUrl: String,
        toUid: String,
        fallbackName: String,
        page: Int = 1
    ): PmChatPage {
        val doc = Jsoup.parse(html, baseUrl)
        val currentUid = extractId(DISCUZ_UID_REGEX, html)
        val headerName = doc.selectFirst(".header .name, .header h2")?.text()?.trim().orEmpty()
            .removePrefix("正在与")
            .removeSuffix("聊天中……")
            .removeSuffix("聊天中...")
            .removeSuffix("聊天中")
            .trim()
        val resolvedToName = headerName.ifBlank { fallbackName.ifBlank { "用户 #$toUid" } }

        val form = doc.selectFirst("form[id^=\"pmform_\"], form[action*=\"ac=pm\"]")
        val rawAction = form?.attr("action")?.trim().orEmpty()
        val actionUrl = if (rawAction.isNotBlank()) AppConfig.resolveUrl(baseUrl, rawAction) else ""
        val formHash = form?.selectFirst("input[name=formhash]")?.attr("value").orEmpty()
            .ifBlank { doc.selectFirst("input[name=formhash]")?.attr("value").orEmpty() }
            .ifBlank { extractId(FORMHASH_REGEX, html) }
        val requiresCaptcha = form?.selectFirst(".tncode, #tncode, input[name=clicaptcha-submit-info]") != null
        val hasHistoryLink = doc.selectFirst("a[href*=\"talk=all\"]") != null
        val noticeMessage = doc.selectFirst(".jump_c p, .alert_error, .ainuo_msg p")?.text()?.trim().orEmpty()

        val messages = mutableListOf<PmMessageItem>()
        // 1. Ainuo mobile PM bubbles: ul.pmb#msglist > li
        val ainuoItems = doc.select("ul#msglist > li, .ainuo_nowpm ul.pmb > li, ul.pmb > li")
        ainuoItems.forEachIndexed { idx, li ->
            val avaLink = li.selectFirst(".auava a[href*=\"uid=\"], a[href*=\"uid=\"]")
            val authorUid = avaLink?.attr("href")?.let { extractId(UID_REGEX, it) }.orEmpty()
            val isSelf = li.hasClass("pmm") || li.hasClass("self_msg") ||
                (authorUid.isNotBlank() && authorUid == currentUid)
            val avatar = li.selectFirst(".auava img, img")?.attr("src")
                ?.takeIf { it.isNotBlank() && !it.startsWith("data:") }
                ?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()
            val pmtName = li.selectFirst(".pmt")?.text()?.trim().orEmpty()
            val bodyEl = li.selectFirst(".pmd")
            val msgText = extractMultilineText(bodyEl ?: li)
            val timeText = li.selectFirst(".adate, .date, .xg1")?.text()?.trim().orEmpty()
            if (msgText.isNotBlank()) {
                messages.add(
                    PmMessageItem(
                        id = li.id().ifBlank { "pm_${page}_$idx" },
                        authorUid = authorUid.ifBlank { if (isSelf) currentUid else toUid },
                        authorName = pmtName.ifBlank { if (isSelf) "我" else resolvedToName },
                        authorAvatar = avatar,
                        message = msgText,
                        timeText = timeText,
                        isSelf = isSelf
                    )
                )
            }
        }

        // 2. Standard Discuz touch msgbox fallback (.friend_msg / .self_msg)
        if (messages.isEmpty()) {
            doc.select("div.msgbox > div.friend_msg, div.msgbox > div.self_msg").forEachIndexed { idx, el ->
                val isSelf = el.hasClass("self_msg")
                val avatar = el.selectFirst(".avat img, img")?.attr("src")
                    ?.takeIf { it.isNotBlank() && !it.startsWith("data:") }
                    ?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()
                val bodyEl = el.selectFirst(".dialog_t, .dialog_c")
                val msgText = extractMultilineText(bodyEl ?: el)
                val timeText = el.selectFirst(".date")?.text()?.trim().orEmpty()
                if (msgText.isNotBlank()) {
                    messages.add(
                        PmMessageItem(
                            id = "pm_fb_${page}_$idx",
                            authorUid = if (isSelf) currentUid else toUid,
                            authorName = if (isSelf) "我" else resolvedToName,
                            authorAvatar = avatar,
                            message = msgText,
                            timeText = timeText,
                            isSelf = isSelf
                        )
                    )
                }
            }
        }

        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, html, page, hasNext)
        return PmChatPage(
            toUid = toUid,
            toUsername = resolvedToName,
            currentUid = currentUid,
            messages = messages,
            formHash = formHash,
            actionUrl = actionUrl,
            requiresCaptcha = requiresCaptcha,
            hasHistoryLink = hasHistoryLink,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext,
            noticeMessage = noticeMessage
        )
    }

    fun parseFollowUsers(
        html: String,
        baseUrl: String,
        mode: String,
        page: Int
    ): FollowUsersPage {
        val doc = Jsoup.parse(html, baseUrl)
        val formHash = doc.selectFirst("input[name=formhash]")?.attr("value").orEmpty()
            .ifBlank { extractId(FORMHASH_REGEX, html) }
        val items = mutableListOf<FollowUserItem>()
        val seen = mutableSetOf<String>()

        for (li in doc.select("div.ainuo_ufollow ul.flw_ulist > li, ul.flw_ulist > li")) {
            val avtLink = li.selectFirst("a.flw_avt[href*=\"uid=\"]")
                ?: li.selectFirst("h6 a[href*=\"uid=\"]")
                ?: continue
            val uid = extractId(UID_REGEX, avtLink.attr("href"))
            if (uid.isEmpty() || !seen.add(uid)) continue

            val username = li.selectFirst("h6 a[href*=\"uid=\"]")?.text()?.trim().orEmpty()
                .ifBlank { "UID $uid" }
            val avatar = li.selectFirst("a.flw_avt img, img")?.attr("src")
                ?.takeIf { it.isNotBlank() && !it.startsWith("data:") }
                ?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()

            val followBtn = li.selectFirst("a[id^=\"a_followmod_\"]")
            val btnHref = followBtn?.attr("ainuoto").orEmpty().ifBlank { followBtn?.attr("href").orEmpty() }
            val isFollowing = followBtn != null && (
                followBtn.hasClass("flw_btn_unfo") ||
                    followBtn.text().contains("取消") ||
                    followBtn.text().contains("已关注") ||
                    btnHref.contains("op=del")
                )

            var recentAction = ""
            var followersCount = ""
            var followingCount = ""
            for (p in li.select("p")) {
                val txt = p.text().replace('\u00A0', ' ').trim()
                when {
                    txt.contains("最近动作") -> {
                        recentAction = txt.substringAfter("最近动作：").substringAfter("最近动作:").trim()
                    }
                    txt.contains("粉丝") || txt.contains("关注") -> {
                        followersCount = Regex("""粉丝[：:]\s*(\d+)""").find(txt)?.groupValues?.getOrNull(1).orEmpty()
                        followingCount = Regex("""关注[：:]\s*(\d+)""").find(txt)?.groupValues?.getOrNull(1).orEmpty()
                    }
                }
            }

            items.add(
                FollowUserItem(
                    uid = uid,
                    username = username,
                    avatar = avatar,
                    recentAction = recentAction,
                    followersCount = followersCount,
                    followingCount = followingCount,
                    isFollowing = isFollowing
                )
            )
        }

        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, html, page, hasNext)
        return FollowUsersPage(
            items = items,
            mode = mode,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext,
            formHash = formHash
        )
    }

    fun parseFriendList(html: String, baseUrl: String): FriendListPage {
        val doc = Jsoup.parse(html, baseUrl)
        val formHash = doc.selectFirst("input[name=formhash]")?.attr("value").orEmpty()
            .ifBlank { extractId(FORMHASH_REGEX, html) }
        val totalCount = doc.selectFirst(".dashedtip p.y span.xw1, .dashedtip span.xw1")
            ?.text()?.let { extractId(NUMBER_REGEX, it) }.orEmpty().ifBlank { "0" }
        val friendUl = doc.getElementById("friend_ul")
        val isOnlineSuggestionsSection = friendUl?.selectFirst("h2")?.text()?.contains("在线成员") == true ||
            totalCount == "0"

        val friends = mutableListOf<FriendUserItem>()
        val suggestions = mutableListOf<FriendUserItem>()
        val seen = mutableSetOf<String>()

        for (li in doc.select("#friend_ul ul.buddy > li, ul.buddy > li")) {
            val link = li.selectFirst("h4 a[href*=\"uid=\"], .avt a[href*=\"uid=\"]") ?: continue
            val uid = extractId(UID_REGEX, link.attr("href"))
            if (uid.isEmpty() || !seen.add(uid)) continue
            val username = li.selectFirst("h4 a")?.text()?.trim().orEmpty().ifBlank { "UID $uid" }
            val avatar = li.selectFirst(".avt img, img")?.attr("src")
                ?.takeIf { it.isNotBlank() && !it.startsWith("data:") }
                ?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()
            val statusText = li.selectFirst("em.gol")?.attr("title")?.trim().orEmpty()
                .ifBlank { li.selectFirst("p.maxh")?.text()?.trim().orEmpty() }
            val followBtn = li.selectFirst("a[id^=\"a_followmod_\"]")
            val isFollowing = followBtn != null && (
                followBtn.hasClass("flw_btn_unfo") ||
                    followBtn.text().contains("取消") ||
                    followBtn.text().contains("已关注") ||
                    followBtn.attr("ainuoto").contains("op=del")
                )
            val hasAddFriendBtn = li.selectFirst("a.addf, a[href*=\"op=add\"], a[ainuoto*=\"op=add\"]") != null
            val isActualFriend = !isOnlineSuggestionsSection && !hasAddFriendBtn
            val item = FriendUserItem(
                uid = uid,
                username = username,
                avatar = avatar,
                statusText = statusText,
                isFriend = isActualFriend,
                isFollowing = isFollowing
            )
            if (isActualFriend) friends.add(item) else suggestions.add(item)
        }

        return FriendListPage(
            friends = friends,
            onlineSuggestions = suggestions,
            totalFriendsCount = totalCount,
            formHash = formHash
        )
    }

    private fun extractMultilineText(el: Element): String {
        val clone = el.clone()
        clone.select("script, style, .adate, .date, .auava, .pmt").remove()
        clone.select("br").after("\n")
        clone.select("p, div").after("\n")
        return clone.wholeText()
            .replace('\u00A0', ' ')
            .lines()
            .map { it.trim() }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun parseTagThreads(
        html: String,
        baseUrl: String,
        fallbackTagName: String,
        tagUrl: String,
        page: Int
    ): TagThreadsPage {
        val doc = Jsoup.parse(html, baseUrl)
        val resolvedName = doc.selectFirst(".header .name")?.text()
            ?.removePrefix("标签:")?.removePrefix("标签：")?.trim()
            ?.ifBlank { null }
            ?: fallbackTagName.ifBlank { "标签" }

        val threads = mutableListOf<ThreadSummary>()
        val seen = mutableSetOf<String>()
        for (li in doc.select(".threadlist ul li:has(> a.normal), li:has(> a.normal)")) {
            val a = li.selectFirst("a.normal[href*=\"tid=\"]") ?: continue
            val tid = extractId(TID_REGEX, a.attr("href"))
            if (tid.isEmpty() || !seen.add(tid)) continue
            val title = a.selectFirst("p.tit, .tit")?.text()?.trim().orEmpty().ifBlank { a.text().trim() }
            val authEl = a.selectFirst("p.auth, .auth")
            val avatar = authEl?.selectFirst("img")?.attr("src")
                ?.takeIf { it.isNotBlank() && !it.startsWith("data:") }
                ?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()
            val spans = authEl?.select("span").orEmpty()
            val authorName = spans.getOrNull(0)?.text()?.trim().orEmpty()
            val timeText = spans.getOrNull(1)?.text()
                ?.replace('\u00A0', ' ')?.trim()?.removePrefix("/")?.trim().orEmpty()

            var replies = ""
            var views = ""
            for (em in authEl?.select("em").orEmpty()) {
                val txt = em.text().trim()
                when {
                    em.selectFirst("i.icon-reply") != null || txt.contains("回") || txt.contains("评") ->
                        replies = extractId(NUMBER_REGEX, txt).ifBlank { txt }
                    em.selectFirst("i.icon-view") != null || txt.contains("浏览") || txt.contains("阅") ->
                        views = extractId(NUMBER_REGEX, txt).ifBlank { txt }
                }
            }
            threads.add(
                ThreadSummary(
                    tid = tid,
                    title = title,
                    authorName = authorName.ifBlank { "院友" },
                    authorUid = "",
                    authorAvatar = avatar,
                    authorLevel = "",
                    timeText = timeText,
                    viewsText = views,
                    likesCount = "",
                    repliesCount = replies,
                    thumbnails = emptyList()
                )
            )
        }

        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, html, page, hasNext)
        return TagThreadsPage(
            tagName = resolvedName,
            tagUrl = tagUrl,
            threads = threads,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext
        )
    }

    fun parseSearchResults(html: String, baseUrl: String, query: String, page: Int): SearchPage {
        val doc = Jsoup.parse(html, baseUrl)
        val items = mutableListOf<SearchResultItem>()
        val dl = doc.selectFirst("dl.result-list")

        if (dl != null) {
            val children = dl.children()
            var i = 0
            while (i < children.size) {
                val el = children[i]
                if (el.tagName().equals("dt", ignoreCase = true)) {
                    val a = el.selectFirst("a[href*=\"tid=\"]")
                    val dd = children.getOrNull(i + 1)?.takeIf { it.tagName().equals("dd", ignoreCase = true) }
                    if (a != null) {
                        val tid = extractId(TID_REGEX, a.attr("href"))
                        val h4 = a.selectFirst("h4")
                        val relevance = h4?.selectFirst("small")?.text()?.trim().orEmpty()
                        val rawTitle = h4?.clone()?.apply { select("small").remove() }?.text()?.trim()
                            ?: a.text().trim()
                        val cleanTitle = rawTitle.replace(LEADING_INDEX_REGEX, "").trim()

                        val snippet = dd?.selectFirst("p.message")?.text()?.trim().orEmpty()
                        val metaSpans = dd?.select("p.field-info span").orEmpty()
                        var boardName = ""
                        var authorName = ""
                        var dateText = ""
                        for (sp in metaSpans) {
                            val t = sp.text().trim()
                            when {
                                t.startsWith("板块:") -> boardName = t.removePrefix("板块:").trim()
                                t.startsWith("作者:") -> authorName = t.removePrefix("作者:").trim()
                                t.startsWith("发表时间:") -> dateText = t.removePrefix("发表时间:").trim()
                            }
                        }
                        if (tid.isNotEmpty()) {
                            items.add(
                                SearchResultItem(
                                    tid = tid,
                                    title = cleanTitle,
                                    relevance = relevance,
                                    snippet = snippet,
                                    boardName = boardName,
                                    authorName = authorName,
                                    dateText = dateText
                                )
                            )
                        }
                    }
                }
                i++
            }
        }

        val hasNext = doc.select("a").any { it.text().contains("下一页") }
        val maxSearchP = doc.select("a[href*=\"p=\"]").mapNotNull { a ->
            Regex("""[?&]p=(\d+)""").find(a.attr("href"))?.groupValues?.getOrNull(1)?.toIntOrNull()
        }.maxOrNull() ?: 0
        val totalPages = maxOf(
            parseTotalPages(doc, html, page, hasNext),
            maxSearchP,
            if (hasNext) page + 1 else page,
            1
        )
        return SearchPage(
            query = query,
            items = items,
            page = page,
            hasNext = hasNext,
            totalPages = totalPages
        )
    }

    private fun parseTotalPages(doc: Document, html: String, currentPage: Int, hasNext: Boolean): Int {
        val lastText = doc.selectFirst(".pg a.last")?.text().orEmpty()
        extractId(NUMBER_REGEX, lastText).toIntOrNull()?.let { return it }

        val spanTitle = doc.selectFirst(".pg span[title]")?.attr("title").orEmpty()
        extractId(NUMBER_REGEX, spanTitle).toIntOrNull()?.let { return it }

        val maxPageLink = doc.select(".pg a[href*=\"page=\"]")
            .mapNotNull { extractId(PAGE_REGEX, it.attr("href")).toIntOrNull() }
            .maxOrNull()
        if (maxPageLink != null) return maxOf(maxPageLink, currentPage)

        val jsMax = extractId(AMAXNUM_REGEX, html).toIntOrNull()
        val jsPer = extractId(APERPAGE_REGEX, html).toIntOrNull()?.coerceAtLeast(1) ?: 10
        if (jsMax != null && jsMax > 0) {
            return maxOf(ceil(jsMax.toDouble() / jsPer.toDouble()).toInt(), currentPage)
        }

        return if (hasNext) currentPage + 1 else currentPage
    }

    private fun extractId(regex: Regex, text: String): String =
        regex.find(text)?.groupValues?.getOrNull(1).orEmpty()
}
