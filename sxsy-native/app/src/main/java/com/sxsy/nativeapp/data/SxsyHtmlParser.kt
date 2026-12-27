package com.sxsy.nativeapp.data

import com.sxsy.nativeapp.core.AppConfig
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

object SxsyHtmlParser {

    private val FID_REGEX = Regex("""fid=(\d+)""")
    private val TID_REGEX = Regex("""tid=(\d+)""")
    private val PTID_REGEX = Regex("""ptid=(\d+)""")
    private val PID_REGEX = Regex("""pid=(\d+)""")
    private val AID_REGEX = Regex("""(?:[?&]|^)aid=(\d+)(?:&|$)""")
    private val ATTACH_ID_ATTR_REGEX = Regex("""(?:attach|aid)[_-]?(\d+)""", RegexOption.IGNORE_CASE)
    private val ONCLICK_URL_REGEX = Regex("""((?:https?://|/)?(?:forum\.php|attachment\.php)\?[^'"\s)]+)""", RegexOption.IGNORE_CASE)
    private val JS_REDIRECT_URL_REGEX = Regex("""(?:location(?:\.href)?\s*=\s*|location\.replace\(\s*)['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
    private val META_REFRESH_URL_REGEX = Regex("""url\s*=\s*['"]?([^'">\s]+)""", RegexOption.IGNORE_CASE)
    private val CDATA_REGEX = Regex("""<!\[CDATA\[([\s\S]*?)]]>""")
    private val CTID_REGEX = Regex("""ctid=(\d+)""")
    private val TAG_ID_REGEX = Regex("""[?&]id=(\d+)""")
    private val FAV_ID_REGEX = Regex("""favid=(\d+)""")
    private val UID_REGEX = Regex("""(?:uid=|space-uid-)(\d+)""")
    private val TOUID_REGEX = Regex("""touid=(\d+)""")
    private val PMID_REGEX = Regex("""pmid=(\d+)""")
    private val PAGE_REGEX = Regex("""page=(\d+)""")
    private val SEARCH_ID_REGEX = Regex("""searchid=(\d+)""")
    private val NUMBER_REGEX = Regex("""(\d+)""")
    private val WIDTH_PCT_REGEX = Regex("""width\s*:\s*(\d+)%""")
    private val DISCUZ_UID_REGEX = Regex("""discuz_uid\s*=\s*'(\d+)'""")
    private val FORMHASH_JSON_REGEX = Regex("""["']formhash["']\s*:\s*["']([a-fA-F0-9]{8})["']""")
    private val HASH_PARAM_REGEX = Regex("""(?:form)?hash=([a-fA-F0-9]{8})""")
    private val COLOR_STYLE_REGEX = Regex("""color\s*:\s*(#[0-9a-fA-F]{3,6})""")
    val SMILEY_MARKER_REGEX = Regex("""⟦SM:([^⟧]+)⟧""")

    fun stripSmileyMarkers(text: String, replacement: String = ""): String {
        return if (text.contains("⟦SM:")) SMILEY_MARKER_REGEX.replace(text, replacement) else text
    }

    fun isLoginWallHtml(html: String): Boolean {
        return html.contains("id=\"loginform\"") ||
            html.contains("name=\"fastloginfield\"") ||
            (html.contains("mod=logging&amp;action=login") && html.contains("class=\"loginbox"))
    }

    fun extractFormHash(doc: Document, html: String): String {
        doc.selectFirst("input[name=formhash]")?.attr("value")?.takeIf { it.isNotBlank() }?.let { return it }
        FORMHASH_JSON_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { return it }
        HASH_PARAM_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { return it }
        return ""
    }

    fun parseHomePage(html: String, baseUrl: String, filterExternalAds: Boolean = true): HomePageData {
        val doc = Jsoup.parse(html, baseUrl)

        val signIn = doc.getElementById("signin-mbar")?.let { bar ->
            val link = bar.selectFirst("a.signin-mbar-in")
            val statusEl = bar.selectFirst(".signin-mbar-status")
            val metaEl = bar.selectFirst(".signin-mbar-meta")
            val btnEl = bar.selectFirst(".signin-mbar-btn")
            val trackStyle = bar.selectFirst(".signin-mbar-track i")?.attr("style").orEmpty()
            val pct = WIDTH_PCT_REGEX.find(trackStyle)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val statusText = statusEl?.text()?.trim().orEmpty()
            val signed = statusEl?.hasClass("signed") == true ||
                btnEl?.hasClass("done") == true ||
                statusText.contains("已签到")
            SignInStatus(
                isSigned = signed,
                statusText = statusText.ifBlank { if (signed) "今日已签到" else "今日未签到" },
                metaText = metaEl?.text()?.trim().orEmpty(),
                progressPercent = pct.coerceIn(0, 100),
                pageUrl = AppConfig.resolveUrl(baseUrl, link?.attr("href").orEmpty().ifBlank { AppConfig.PATH_SIGNIN })
            )
        }

        val announcements = doc.select(".ann-box #ann li").mapNotNull { li ->
            val a = li.selectFirst("a") ?: return@mapNotNull null
            val title = a.text().trim()
            if (title.isEmpty()) return@mapNotNull null
            val href = a.attr("href")
            val dateText = li.selectFirst("em")?.text()?.trim()?.trim('(', ')').orEmpty()
            SiteAnnouncement(
                title = title,
                dateText = dateText,
                url = AppConfig.resolveUrl(baseUrl, href),
                tid = extractId(TID_REGEX, href)
            )
        }

        val tabTitles = doc.select(".tabs a").map { it.text().trim() }.filter { it.isNotEmpty() }
        val slides = doc.select("#tabs-box .swiper-slide")
        val tabs = slides.mapIndexedNotNull { idx, slide ->
            val tabName = tabTitles.getOrElse(idx) {
                when (idx) {
                    0 -> "最新主题"
                    1 -> "最新回复"
                    2 -> "论坛热帖"
                    3 -> "精华帖子"
                    else -> "推荐 ${idx + 1}"
                }
            }
            val items = slide.select("li a[href*=\"tid=\"]").mapNotNull { a ->
                val href = a.attr("href")
                val tid = extractId(TID_REGEX, href)
                if (tid.isEmpty()) return@mapNotNull null
                val metaBadge = a.selectFirst("span.mybk")?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
                val rankNum = a.selectFirst("span.mnum")?.text()?.trim().orEmpty()
                val accent = COLOR_STYLE_REGEX.find(a.attr("style"))?.groupValues?.getOrNull(1).orEmpty()
                val cleanTitle = a.clone().apply {
                    select("span.mybk, span.mico, span.mnum").remove()
                }.text().trim()
                if (cleanTitle.isEmpty()) return@mapNotNull null
                HomeRankItem(
                    tid = tid,
                    title = cleanTitle,
                    metaBadge = metaBadge,
                    rankNumber = rankNum,
                    accentColorHex = accent
                )
            }
            if (items.isNotEmpty()) HomeRankTab(tabName, items) else null
        }

        val categories = parseForumListDoc(doc, baseUrl, filterExternalAds)

        return HomePageData(
            signIn = signIn,
            announcements = announcements,
            tabs = tabs,
            categories = categories,
            formHash = extractFormHash(doc, html),
            currentUid = extractId(DISCUZ_UID_REGEX, html)
        )
    }

    fun parseForumList(html: String, baseUrl: String, filterExternalAds: Boolean = true): List<ForumCategory> {
        val doc = Jsoup.parse(html, baseUrl)
        return parseForumListDoc(doc, baseUrl, filterExternalAds)
    }

    private fun parseForumListDoc(
        doc: Document,
        baseUrl: String,
        filterExternalAds: Boolean
    ): List<ForumCategory> {
        val container = doc.selectFirst(".forumlist") ?: doc
        val categories = mutableListOf<ForumCategory>()
        val headers = container.select(".subforumshow")

        for (header in headers) {
            val catName = header.selectFirst("h2")?.text()?.trim().orEmpty()
            val targetId = header.attr("href").trim().removePrefix("#")
            val subDiv = if (targetId.isNotBlank()) doc.getElementById(targetId) else header.nextElementSibling()
            if (subDiv == null) continue

            val boards = mutableListOf<ForumBoard>()
            for (li in subDiv.select("li")) {
                val link = li.selectFirst("a.murl[href*=\"fid=\"]")
                    ?: li.selectFirst("a[href*=\"fid=\"]")
                    ?: continue
                val fid = extractId(FID_REGEX, link.attr("href"))
                if (fid.isEmpty()) continue

                val name = link.selectFirst(".mtit")?.text()?.trim().orEmpty()
                    .ifBlank { link.text().trim() }
                if (name.isEmpty()) continue

                val mtxtEl = link.selectFirst(".mtxt")
                val rawMtxt = mtxtEl?.text()?.trim().orEmpty()
                val isExternal = rawMtxt.contains("链接到外部地址") || rawMtxt.contains("外部链接")
                if (filterExternalAds && isExternal) continue

                val today = mtxtEl?.selectFirst(".mnum")?.text()
                    ?.replace("今日:", "")
                    ?.replace("今日：", "")
                    ?.trim()
                    .orEmpty()
                val total = mtxtEl?.clone()?.apply { select(".mnum").remove() }?.text()
                    ?.replace("帖数:", "")
                    ?.replace("帖数：", "")
                    ?.trim()
                    .orEmpty()
                val imgSrc = li.selectFirst(".micon img")?.attr("src").orEmpty()
                val iconUrl = if (imgSrc.isNotBlank() && !imgSrc.endsWith(".svg", ignoreCase = true)) {
                    AppConfig.resolveUrl(baseUrl, imgSrc)
                } else {
                    ""
                }

                boards.add(
                    ForumBoard(
                        fid = fid,
                        name = name,
                        iconUrl = iconUrl,
                        todayPosts = today,
                        totalPosts = total,
                        isExternal = isExternal
                    )
                )
            }

            if (boards.isNotEmpty()) {
                categories.add(
                    ForumCategory(
                        gid = targetId.ifBlank { catName },
                        name = catName.ifBlank { "论坛分区" },
                        boards = boards
                    )
                )
            }
        }
        return categories
    }

    fun parseForumDisplay(html: String, baseUrl: String, fid: String, page: Int): ThreadListPage {
        val doc = Jsoup.parse(html, baseUrl)
        val headerTitle = doc.selectFirst(".header h2")?.text()?.trim().orEmpty()
        val boardTitle = headerTitle.ifBlank {
            doc.title().substringBefore(" -").substringBefore("_").trim().ifEmpty { "版块 #$fid" }
        }

        // Top stats from .forumdisplay-top (今日/主题/排名/收藏数)
        val topBox = doc.selectFirst(".forumdisplay-top")
        val statSpans = topBox?.select("p span").orEmpty()
        val todayCount = statSpans.getOrNull(0)?.text()?.trim().orEmpty()
        val totalThreadsCount = statSpans.getOrNull(1)?.text()?.trim().orEmpty()
        val boardRank = statSpans.getOrNull(2)?.text()?.trim().orEmpty()
        val favCount = topBox?.selectFirst("#number_favorite_num")?.text()?.replace("+", "")?.trim().orEmpty()

        val rulesText = doc.selectFirst(".sxsy-forum-rules-content")?.let { el ->
            el.wholeText().lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
        }.orEmpty()

        val sortOptions = doc.select(".dhnav_box a").mapNotNull { a ->
            val label = a.text().trim()
            val href = a.attr("href").trim()
            if (label.isEmpty() || href.isEmpty()) null
            else BoardFilterOption(
                label = label,
                url = AppConfig.resolveUrl(baseUrl, href),
                isActive = a.hasClass("mon") || a.parent()?.hasClass("mon") == true
            )
        }

        // Thread type/genre chips (.dhnavs_box: 全部分类 / 纯爱 / 伦理 / NTR被绿 / 短篇 / 加料 ...)
        val typeOptions = doc.select(".dhnavs_box a").mapNotNull { a ->
            val label = a.text().trim()
            val href = a.attr("href").trim()
            if (label.isEmpty() || href.isEmpty()) null
            else BoardFilterOption(
                label = label,
                url = AppConfig.resolveUrl(baseUrl, href),
                isActive = a.hasClass("mon") || a.parent()?.hasClass("mon") == true
            )
        }

        val rewardOptions = doc.select(".sxsy-reward-filter a.sxsy-reward-filter-item").mapNotNull { a ->
            val label = a.text().trim()
            val href = a.attr("href").trim()
            if (label.isEmpty() || href.isEmpty()) null
            else BoardFilterOption(
                label = label,
                url = AppConfig.resolveUrl(baseUrl, href),
                isActive = a.hasClass("is-active")
            )
        }

        val threads = parseThreadListItems(doc, baseUrl, defaultFid = fid, defaultBoardName = boardTitle)
        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, page, hasNext)

        return ThreadListPage(
            fid = fid,
            boardName = boardTitle,
            todayCount = todayCount,
            totalThreadsCount = totalThreadsCount,
            boardRank = boardRank,
            favoriteCountText = favCount,
            formHash = extractFormHash(doc, html),
            forumRules = rulesText,
            sortOptions = sortOptions,
            typeOptions = typeOptions,
            rewardOptions = rewardOptions,
            threads = threads,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext
        )
    }

    fun parseThreadListItems(
        doc: Document,
        baseUrl: String,
        defaultFid: String = "",
        defaultBoardName: String = ""
    ): List<ThreadSummary> {
        val threads = mutableListOf<ThreadSummary>()
        val seenTids = mutableSetOf<String>()

        for (li in doc.select(".threadlist li.list_top")) {
            val a = li.selectFirst("a") ?: continue
            val href = a.attr("href").trim()
            val tid = extractId(TID_REGEX, href)
            val badge = a.selectFirst("span.micon")?.text()?.trim().orEmpty().ifBlank { "置顶" }
            val title = a.clone().apply { select("span.micon").remove() }.text().trim()
            if (title.isEmpty()) continue
            if (tid.isNotEmpty() && seenTids.add("pin_$tid")) {
                threads.add(
                    ThreadSummary(
                        tid = tid,
                        fid = defaultFid,
                        boardName = defaultBoardName,
                        title = title,
                        badges = listOf(badge),
                        isPinned = true
                    )
                )
            } else if (tid.isEmpty() && href.isNotEmpty()) {
                val resolved = AppConfig.resolveUrl(baseUrl, href)
                if (seenTids.add("ann_$resolved")) {
                    threads.add(
                        ThreadSummary(
                            tid = "",
                            title = title,
                            badges = listOf(badge),
                            isPinned = true,
                            externalUrl = resolved
                        )
                    )
                }
            }
        }

        for (li in doc.select(".threadlist li.list")) {
            val threadLink = li.selectFirst("a[href*=\"tid=\"]") ?: continue
            val tid = extractId(TID_REGEX, threadLink.attr("href"))
            if (tid.isEmpty() || !seenTids.add(tid)) continue

            val topEl = li.selectFirst(".threadlist_top")
            val avatarSrc = topEl?.selectFirst(".mimg img")?.attr("src").orEmpty()
            val authorAvatar = if (AppConfig.isDefaultNoAvatar(avatarSrc)) "" else AppConfig.resolveUrl(baseUrl, avatarSrc)
            val authorAnchor = topEl?.selectFirst(".muser a.mmc") ?: topEl?.selectFirst(".mimg")
            val authorUid = authorAnchor?.attr("href")?.let { extractId(UID_REGEX, it) }.orEmpty()
            val authorName = topEl?.selectFirst(".muser a.mmc")?.text()?.trim().orEmpty()
            val customStatus = topEl?.selectFirst(".sxsy-custom-status")?.text()?.trim().orEmpty()
            val timeText = topEl?.selectFirst(".muser .mtime")?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()

            // Tag result lists embed board name in .forum-name a.forum-link
            var boardFid = defaultFid
            var boardName = defaultBoardName
            topEl?.selectFirst(".forum-name a.forum-link")?.let { fl ->
                val fName = fl.text().trim()
                val fId = extractId(FID_REGEX, fl.attr("href"))
                if (fName.isNotBlank()) boardName = fName
                if (fId.isNotBlank()) boardFid = fId
            }

            val titEl = li.selectFirst(".threadlist_tit")
            val badges = titEl?.select("span.micon")?.map { it.text().trim() }?.filter { it.isNotEmpty() }.orEmpty()
            val title = titEl?.selectFirst("em")?.text()?.trim()
                ?.ifBlank { null }
                ?: titEl?.clone()?.apply { select("span.micon").remove() }?.text()?.trim()
                ?: threadLink.text().trim()

            val excerpt = li.selectFirst(".threadlist_mes")?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()

            val thumbs = mutableListOf<String>()
            for (img in li.select(".threadlist_imgs img, .threadlist_imgs1 img")) {
                val raw = img.attr("data-original").ifBlank { img.attr("src") }
                if (raw.isNotBlank() && !raw.startsWith("data:") && !raw.contains("smiley", ignoreCase = true)) {
                    val resolved = AppConfig.resolveUrl(baseUrl, raw)
                    if (resolved !in thumbs) thumbs.add(resolved)
                }
            }

            val footEl = li.selectFirst(".threadlist_foot")
            var viewsText = ""
            var repliesCount = ""
            var categoryName = ""
            var categoryUrl = ""
            val tags = mutableListOf<ThreadTag>()

            if (footEl != null) {
                for (fLi in footEl.select("ul > li")) {
                    when {
                        fLi.selectFirst("i.dm-eye-fill, i.dm-eye") != null ->
                            viewsText = extractId(NUMBER_REGEX, fLi.text()).ifBlank { fLi.text().trim() }

                        fLi.selectFirst("i.dm-chat-s-fill, i.dm-chat-s") != null ->
                            repliesCount = extractId(NUMBER_REGEX, fLi.text()).ifBlank { fLi.text().trim() }

                        else -> {
                            for (a in fLi.select("a")) {
                                val href = a.attr("href")
                                val txt = a.text().trim()
                                when {
                                    href.contains("filter=typeid") -> {
                                        categoryName = txt.removePrefix("#").trim()
                                        categoryUrl = AppConfig.resolveUrl(baseUrl, href)
                                    }

                                    href.contains("mod=forumdisplay") && boardName.isBlank() -> {
                                        boardFid = extractId(FID_REGEX, href)
                                        boardName = txt.removePrefix("#").trim()
                                    }

                                    href.contains("mod=tag") || a.hasClass("tag-required-tag") -> {
                                        val cleanTag = txt.removePrefix("#").trim()
                                        if (cleanTag.isNotEmpty() && tags.none { it.name == cleanTag }) {
                                            tags.add(
                                                ThreadTag(
                                                    name = cleanTag,
                                                    url = AppConfig.resolveUrl(baseUrl, href),
                                                    tagId = extractId(TAG_ID_REGEX, href)
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            threads.add(
                ThreadSummary(
                    tid = tid,
                    fid = boardFid,
                    boardName = boardName,
                    title = title,
                    excerpt = excerpt,
                    authorName = authorName.ifBlank { "书友" },
                    authorUid = authorUid,
                    authorAvatar = authorAvatar,
                    authorCustomStatus = customStatus,
                    timeText = timeText,
                    viewsText = viewsText,
                    repliesCount = repliesCount,
                    categoryName = categoryName,
                    categoryUrl = categoryUrl,
                    badges = badges,
                    tags = tags,
                    thumbnails = thumbs,
                    isPinned = false
                )
            )
        }

        if (threads.isEmpty()) {
            for (a in doc.select("a[href*=\"mod=viewthread\"]")) {
                if (a.closest(".mobile-adv") != null || a.closest(".ann-box") != null) continue
                val href = a.attr("href")
                val tid = extractId(TID_REGEX, href)
                val title = a.text().trim()
                if (tid.isNotEmpty() && title.length > 1 && seenTids.add(tid)) {
                    threads.add(
                        ThreadSummary(
                            tid = tid,
                            fid = defaultFid,
                            boardName = defaultBoardName,
                            title = title
                        )
                    )
                }
            }
        }

        return threads
    }

    fun parseThreadDetail(
        html: String,
        baseUrl: String,
        tid: String,
        page: Int,
        orderDesc: Boolean = false,
        onlyOpUid: String = ""
    ): ThreadDetailPage {
        val doc = Jsoup.parse(html, baseUrl)

        val boardLink = doc.selectFirst(".header h2 a[href*=\"fid=\"]")
        val boardName = boardLink?.text()?.trim().orEmpty()
        val fid = boardLink?.attr("href")?.let { extractId(FID_REGEX, it) }.orEmpty()

        val viewTit = doc.selectFirst(".view_tit")
        val categoryName = viewTit?.selectFirst("em")?.text()?.trim()?.trim('[', ']').orEmpty()
        val title = viewTit?.clone()?.apply { select("em, .hr-onlyop-badge").remove() }?.text()?.trim()
            ?.ifBlank { null }
            ?: doc.title().substringBefore(" -").trim()

        val formHash = extractFormHash(doc, html)
        val currentUid = extractId(DISCUZ_UID_REGEX, html)

        val favText = doc.selectFirst(".foot a[href*=\"ac=favorite\"]")?.text()?.trim().orEmpty()
        val favoriteCountText = extractId(NUMBER_REGEX, favText)

        val tags = mutableListOf<ThreadTag>()
        val seenTags = mutableSetOf<String>()
        for (a in doc.select(".tags a.tag-item, .tags a[href*=\"mod=tag\"]")) {
            val name = a.text().trim().ifBlank { a.attr("title").trim() }
            val href = a.attr("href")
            if (name.isNotEmpty() && seenTags.add(name)) {
                tags.add(
                    ThreadTag(
                        name = name,
                        url = AppConfig.resolveUrl(baseUrl, href),
                        tagId = extractId(TAG_ID_REGEX, href)
                    )
                )
            }
        }

        val purchaseInfo = parseClassicThreadPurchase(doc, baseUrl, tid, formHash)

        var mainPost: PostFloor? = null
        var rewardInfo: RewardInfo? = null
        val comments = mutableListOf<PostFloor>()
        var viewsText = ""
        var headerRepliesText = ""
        var opUid = onlyOpUid

        val plcNodes = doc.select("div.plc[id^=\"pid\"]")
        val perPage = 10

        plcNodes.forEachIndexed { idx, postEl ->
            val pid = postEl.id().removePrefix("pid")
            val isOpFloor = postEl.selectFirst(".display.pi.pione") != null ||
                (page == 1 && !orderDesc && idx == 0)

            val rawAvatar = postEl.selectFirst(".avatar img")?.attr("src").orEmpty()
            val authorAvatar = if (AppConfig.isDefaultNoAvatar(rawAvatar)) "" else AppConfig.resolveUrl(baseUrl, rawAvatar)

            val authi = postEl.selectFirst("ul.authi")
            val floorBadge = authi?.selectFirst("li.mtit span.y")?.text()?.trim().orEmpty()
            val authorAnchor = authi?.selectFirst("li.mtit span.z a[href*=\"uid=\"]")
                ?: authi?.selectFirst("li.mtit span.z a")
            val authorName = authorAnchor?.text()?.trim().orEmpty()
            val authorUid = authorAnchor?.attr("href")?.let { extractId(UID_REGEX, it) }.orEmpty()
            val customStatus = authi?.selectFirst(".sxsy-custom-status")?.text()?.trim().orEmpty()
            val authorGroup = authi?.selectFirst(".sxsy-author-group")?.text()?.trim().orEmpty()
            val medals = authi?.select(".sxsy-author-medal")
                ?.mapNotNull { it.attr("title").trim().ifBlank { it.selectFirst("img")?.attr("alt")?.trim() } }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                .orEmpty()

            val mtimeEl = authi?.selectFirst("li.mtime")
            if (isOpFloor && mtimeEl != null) {
                viewsText = mtimeEl.selectFirst("i.dm-eye + em")?.text()?.trim().orEmpty()
                headerRepliesText = mtimeEl.selectFirst("i.dm-chat-s + em")?.text()?.trim().orEmpty()
            }
            val timeText = mtimeEl?.clone()?.apply { select("span.y").remove() }?.text()
                ?.replace('\u00A0', ' ')?.trim().orEmpty()

            val supportCount = postEl.selectFirst("span[id^=\"review_support_\"]")?.text()?.trim().orEmpty()
            val againstCount = postEl.selectFirst("span[id^=\"review_against_\"]")?.text()?.trim().orEmpty()

            val attachments = parseAttachments(postEl, baseUrl)
            val messageEl = postEl.selectFirst("div.message")

            if (isOpFloor) {
                if (authorUid.isNotBlank()) opUid = authorUid
                val msgBlocks = if (messageEl != null) {
                    val cloned = messageEl.clone()
                    cloned.selectFirst("div.reward")?.let { rew ->
                        val rewardTxt = rew.selectFirst(".reward_txt")
                        val amount = rewardTxt?.selectFirst("strong")?.text()?.trim().orEmpty()
                        val status = rewardTxt?.selectFirst("span")?.text()?.trim().orEmpty()
                        if (amount.isNotBlank() || status.isNotBlank()) {
                            rewardInfo = RewardInfo(
                                amountText = if (amount.isNotBlank()) "$amount 金钱" else "悬赏",
                                statusText = status.ifBlank { "进行中" },
                                isResolved = status.contains("已解决")
                            )
                        }
                        rew.remove()
                    }
                    parseMessageBlocks(cloned, baseUrl)
                } else {
                    emptyList()
                }
                val existingImgs = msgBlocks.filterIsInstance<ContentBlock.Image>().map { it.url }.toHashSet()
                val attachedImgs = parseAttachedImages(postEl, baseUrl, existingImgs)
                val blocks = msgBlocks + attachedImgs
                mainPost = PostFloor(
                    pid = pid,
                    floorNumber = 1,
                    floorBadge = floorBadge.ifBlank { "楼主" },
                    isOp = true,
                    authorName = authorName.ifBlank { "楼主" },
                    authorUid = authorUid,
                    authorAvatar = authorAvatar,
                    authorGroup = authorGroup,
                    authorCustomStatus = customStatus,
                    medals = medals,
                    timeText = timeText,
                    supportCount = supportCount,
                    againstCount = againstCount,
                    blocks = blocks,
                    attachments = attachments
                )
            } else {
                val (commentQuote, msgBlocks) = if (messageEl != null) {
                    val clonedMsg = messageEl.clone()
                    val q = extractCommentQuote(clonedMsg)
                    val b = parseMessageBlocks(clonedMsg, baseUrl)
                    q to b
                } else {
                    null to emptyList()
                }
                val existingImgs = msgBlocks.filterIsInstance<ContentBlock.Image>().map { it.url }.toHashSet()
                val attachedImgs = parseAttachedImages(postEl, baseUrl, existingImgs)
                val blocks = msgBlocks + attachedImgs

                val isOpReply = floorBadge.contains("楼主") || (opUid.isNotEmpty() && authorUid == opUid)
                val parsedFloorNum = extractId(NUMBER_REGEX, floorBadge).toIntOrNull()
                    ?: when (floorBadge) {
                        "沙发" -> 2
                        "板凳" -> 3
                        "地板" -> 4
                        else -> (page - 1) * perPage + comments.size + 2
                    }

                if (authorName.isNotEmpty() || blocks.isNotEmpty() || commentQuote != null || attachments.isNotEmpty()) {
                    comments.add(
                        PostFloor(
                            pid = pid,
                            floorNumber = parsedFloorNum,
                            floorBadge = floorBadge.ifBlank { "#$parsedFloorNum" },
                            isOp = isOpReply,
                            authorName = authorName.ifBlank { "书友" },
                            authorUid = authorUid,
                            authorAvatar = authorAvatar,
                            authorGroup = authorGroup,
                            authorCustomStatus = customStatus,
                            medals = medals,
                            timeText = timeText,
                            supportCount = supportCount,
                            againstCount = againstCount,
                            quote = commentQuote,
                            blocks = blocks,
                            attachments = attachments
                        )
                    )
                }
            }
        }

        val txtListReplies = doc.selectFirst(".txtlist .mtit em")?.text()?.trim()?.toIntOrNull()
        val headerRepliesInt = headerRepliesText.toIntOrNull()
        val totalComments = maxOf(txtListReplies ?: 0, headerRepliesInt ?: 0, comments.size)

        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, page, hasNext)

        val wordCount = mainPost?.blocks
            ?.filterIsInstance<ContentBlock.Paragraph>()
            ?.sumOf { p -> stripSmileyMarkers(p.text).count { !it.isWhitespace() } }
            ?: 0
        val imageCount = mainPost?.blocks?.count { it is ContentBlock.Image } ?: 0

        return ThreadDetailPage(
            tid = tid,
            fid = fid,
            title = title.ifBlank { "帖子 #$tid" },
            boardName = boardName,
            categoryName = categoryName,
            viewsText = if (viewsText.isNotBlank()) "$viewsText 浏览" else "",
            repliesText = if (totalComments > 0) "$totalComments 回复" else "",
            favoriteCountText = favoriteCountText,
            tags = tags,
            wordCount = wordCount,
            imageCount = imageCount,
            rewardInfo = rewardInfo,
            mainPost = mainPost,
            comments = comments,
            totalComments = totalComments,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext,
            formHash = formHash,
            currentUid = currentUid,
            purchaseInfo = purchaseInfo,
            orderDesc = orderDesc,
            onlyOpUid = onlyOpUid
        )
    }

    fun extractNumericAid(raw: String): String = extractId(AID_REGEX, raw)

    fun extractAttachmentRedirectUrl(html: String, baseUrl: String): String {
        val effective = CDATA_REGEX.find(html)?.groupValues?.getOrNull(1) ?: html
        val doc = Jsoup.parse(effective, baseUrl)
        doc.selectFirst("meta[http-equiv~=refresh]")?.attr("content")?.let { content ->
            val rawUrl = META_REFRESH_URL_REGEX.find(content)?.groupValues?.getOrNull(1).orEmpty()
            if (isAttachmentDownloadHref(rawUrl)) {
                return AppConfig.resolveUrl(baseUrl, rawUrl)
            }
        }
        for (m in JS_REDIRECT_URL_REGEX.findAll(effective)) {
            val candidate = m.groupValues[1].trim()
            if (isAttachmentDownloadHref(candidate)) {
                return AppConfig.resolveUrl(baseUrl, candidate)
            }
        }
        doc.selectFirst("a[href*=\"mod=attachment\"], a[href*=\"attachment.php\"], a[href*=\"autodl=1\"]")
            ?.attr("href")
            ?.takeIf { isAttachmentDownloadHref(it) }
            ?.let { return AppConfig.resolveUrl(baseUrl, it) }
        return ""
    }

    fun parseAttachPayPreviewResult(
        html: String,
        baseUrl: String,
        aid: String,
        tid: String,
        pageUrl: String = ""
    ): AttachPayPreviewResult {
        val effective = CDATA_REGEX.find(html)?.groupValues?.getOrNull(1) ?: html
        val doc = Jsoup.parse(effective, baseUrl)
        val form = doc.selectFirst("form[action*=\"attachpay\"], form#attachpayform, form[name=\"attachpayform\"]")
            ?: doc.select("form").firstOrNull { f ->
                f.selectFirst("input[name=paysubmit], button[name=paysubmit], input[name=buyall]") != null
            }

        if (form == null) {
            val directDl = extractAttachmentRedirectUrl(effective, baseUrl)
            val msg = extractNoticeMessage(doc)
            val alreadyUnlocked = directDl.isNotBlank() ||
                msg.contains("已购买") ||
                msg.contains("已经购买") ||
                msg.contains("无需购买") ||
                msg.contains("无需重复") ||
                msg.contains("作者本人") ||
                msg.contains("自己的附件") ||
                msg.contains("可以直接下载")
            return if (alreadyUnlocked) {
                AttachPayPreviewResult.AlreadyUnlocked(
                    downloadUrl = directDl,
                    message = msg.ifBlank { "该附件已购买或可直接下载，正在刷新..." }
                )
            } else {
                AttachPayPreviewResult.Failed(
                    message = msg.ifBlank { "未能获取附件购买表单，请刷新帖子后重试" }
                )
            }
        }

        val hiddenFields = linkedMapOf<String, String>()
        for (input in form.select("input[type=hidden][name]")) {
            val name = input.attr("name").trim()
            if (name.isNotBlank()) {
                hiddenFields[name] = input.attr("value")
            }
        }

        val rawAction = form.attr("action").trim()
        val actionUrl = when {
            rawAction.isNotBlank() -> AppConfig.resolveUrl(baseUrl, rawAction)
            pageUrl.isNotBlank() -> pageUrl
            else -> AppConfig.resolveUrl(baseUrl, "/forum.php?mod=misc&action=attachpay&tid=$tid")
        }
        val fh = hiddenFields["formhash"]?.takeIf { it.isNotBlank() }
            ?: form.selectFirst("input[name=formhash]")?.attr("value")?.takeIf { it.isNotBlank() }
            ?: extractFormHash(doc, effective)
        val resolvedAid = hiddenFields["aid"]?.takeIf { it.isNotBlank() } ?: aid
        val resolvedTid = hiddenFields["tid"]?.takeIf { it.isNotBlank() } ?: tid
        val refererUrl = hiddenFields["referer"]?.takeIf { it.isNotBlank() }
            ?.let { AppConfig.resolveUrl(baseUrl, it) }
            .orEmpty()

        var author = ""
        var filename = ""
        var price = ""
        var balance = ""
        fun applyKv(labelRaw: String, valueRaw: String) {
            val label = labelRaw.replace('\u00A0', ' ').trim()
            val value = valueRaw.replace('\u00A0', ' ').trim()
            if (value.isBlank()) return
            when {
                label.startsWith("作者") && !label.startsWith("作者所得") && author.isBlank() -> author = value
                label.startsWith("附件") && filename.isBlank() -> filename = value
                label.startsWith("售价") && price.isBlank() -> price = value
                label.startsWith("购买后余额") && balance.isBlank() -> balance = value
            }
        }

        for (tr in form.select("tr")) {
            val cells = tr.select("th, td")
            if (cells.size >= 2) {
                applyKv(cells[0].text(), cells[1].text())
            }
        }
        for (row in form.select("li, p")) {
            val txt = row.text().replace('\u00A0', ' ').trim()
            if (txt.isEmpty()) continue
            val cleanVal = { prefix: String ->
                txt.removePrefix(prefix)
                    .replace(Regex("""^\s*\([^)]*\)|^\s*（[^）]*）"""), "")
                    .trimStart(':', '：', ' ')
                    .trim()
            }
            when {
                txt.startsWith("作者") && !txt.startsWith("作者所得") && author.isBlank() ->
                    author = cleanVal("作者")
                txt.startsWith("附件") && filename.isBlank() ->
                    filename = cleanVal("附件")
                txt.startsWith("售价") && price.isBlank() ->
                    price = cleanVal("售价")
                txt.startsWith("购买后余额") && balance.isBlank() ->
                    balance = cleanVal("购买后余额")
            }
        }

        val buyAllInput = form.selectFirst("input[name=buyall]")
        val formattedPrice = formatCreditValue(price)
        val formattedBalance = formatCreditValue(balance)
        return AttachPayPreviewResult.Ready(
            AttachPayPreview(
                aid = resolvedAid,
                tid = resolvedTid,
                formHash = fh,
                actionUrl = actionUrl,
                refererUrl = refererUrl,
                author = author,
                filename = filename,
                priceText = formattedPrice,
                balanceAfterText = formattedBalance,
                allowBuyAll = buyAllInput != null,
                buyAllValue = buyAllInput?.attr("value")?.ifBlank { "yes" } ?: "yes",
                hiddenFields = hiddenFields
            )
        )
    }

    private fun formatCreditValue(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return ""
        return if (cleaned.any { it in "金钱积分币元点贡献威望" }) cleaned else "$cleaned 金钱"
    }

    fun extractNoticeMessage(doc: Document): String {
        val candidates = listOf(
            ".jump_c p",
            ".jump_c",
            "#messagetext p",
            "#messagetext",
            ".alert_error",
            ".alert_right",
            ".alert_info",
            ".tip_c"
        )
        for (sel in candidates) {
            val txt = doc.selectFirst(sel)?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
            if (txt.isNotBlank()) return txt.substringBefore("如果您的浏览器").trim().take(160)
        }
        val bodyTxt = doc.body()?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
        return if (bodyTxt.length in 1..200) bodyTxt else ""
    }

    private fun isAttachmentDownloadHref(raw: String): Boolean {
        val h = raw.trim()
        if (h.isBlank() || h == "#" || h.startsWith("javascript:", ignoreCase = true)) return false
        if (h.contains("action=attachpay", ignoreCase = true)) return false
        if (h.contains("viewattachpayments", ignoreCase = true)) return false
        if (h.contains("mod=image", ignoreCase = true)) return false
        if (h.contains("mod=space", ignoreCase = true)) return false
        return h.contains("mod=attachment", ignoreCase = true) ||
            h.contains("attachment.php", ignoreCase = true) ||
            h.contains("autodl=1", ignoreCase = true)
    }

    private fun extractActionableHref(el: Element, baseUrl: String): String {
        val rawHref = el.attr("href").trim()
        if (rawHref.isNotBlank() && rawHref != "#" && !rawHref.startsWith("javascript:", ignoreCase = true)) {
            return AppConfig.resolveUrl(baseUrl, rawHref)
        }
        val onclick = el.attr("onclick").trim()
        if (onclick.isNotBlank()) {
            val matched = ONCLICK_URL_REGEX.find(onclick)?.groupValues?.getOrNull(1)
            if (!matched.isNullOrBlank()) {
                return AppConfig.resolveUrl(baseUrl, matched)
            }
        }
        return ""
    }

    private fun isGenericAttachActionLabel(label: String): Boolean {
        val t = label.trim()
        return t.isEmpty() || t in setOf("下载", "点击下载", "购买", "购买附件", "购买记录", "记录", "查看", "付费", "解锁")
    }

    private fun parseAttachments(postEl: Element, baseUrl: String): List<ThreadAttachment> {
        val list = mutableListOf<ThreadAttachment>()
        val seenKeys = mutableSetOf<String>()

        val primaryNodes = postEl.select("ul.post_attlist li")
        val fallbackNodes = postEl.select("dl.tattl, div.tattl, p.attnm, div.attnm")
            .filter { el ->
                el.closest("ul.post_attlist") == null &&
                    (el.tagName().equals("dl", true) || el.hasClass("tattl") || el.closest("dl.tattl, div.tattl") == null)
            }
        val candidates = (primaryNodes + fallbackNodes).filter { el ->
            el.closest(".mobile-adv") == null &&
                el.closest("ul.img_list, ul.img_one, ul.img_two, ul.post_imglist, div.img_list, div.post_imglist") == null
        }

        for (li in candidates) {
            val actionables = li.select("a[href], a[onclick], button[onclick], input[onclick]")
            var buyEl: Element? = null
            var buyUrl = ""
            var downloadEl: Element? = null
            var downloadUrl = ""

            for (el in actionables) {
                val url = extractActionableHref(el, baseUrl)
                if (url.isBlank()) continue
                when {
                    url.contains("action=attachpay", ignoreCase = true) &&
                        !url.contains("viewattachpayments", ignoreCase = true) &&
                        buyUrl.isBlank() -> {
                        buyEl = el
                        buyUrl = url
                    }

                    isAttachmentDownloadHref(url) && downloadUrl.isBlank() -> {
                        downloadEl = el
                        downloadUrl = url
                    }
                }
            }

            val rawTitle = li.selectFirst(".tit .link, .tit span.f_b, .tit a, .attnm a, dt a, p.attnm a")
                ?.text()?.trim().orEmpty()
                .takeIf { !isGenericAttachActionLabel(it) }
                ?: downloadEl?.text()?.trim()?.takeIf { !isGenericAttachActionLabel(it) }
                ?: buyEl?.text()?.trim()?.takeIf { !isGenericAttachActionLabel(it) }
                .orEmpty()

            val aidFromLinks = extractNumericAid(buyUrl)
                .ifBlank {
                    actionables.firstNotNullOfOrNull { el ->
                        val u = extractActionableHref(el, baseUrl)
                        if (u.contains("viewattachpayments", ignoreCase = true) || u.contains("action=attachpay", ignoreCase = true)) {
                            extractNumericAid(u).takeIf { it.isNotBlank() }
                        } else null
                    }.orEmpty()
                }
                .ifBlank { extractNumericAid(downloadUrl) }
                .ifBlank { ATTACH_ID_ATTR_REGEX.find(li.id())?.groupValues?.getOrNull(1).orEmpty() }

            if (rawTitle.isEmpty() && buyUrl.isEmpty() && downloadUrl.isEmpty()) continue

            val pLines = li.select("p, dd, .xg1")
                .map { it.text().replace('\u00A0', ' ').trim() }
                .filter { it.isNotEmpty() }
            val uploadInfo = pLines.firstOrNull { it.contains("上传") }.orEmpty()
            val sizeInfo = pLines.firstOrNull {
                it.contains("KB", true) || it.contains("MB", true) || it.contains("GB", true) ||
                    it.contains("Bytes", true) || it.contains("下载次数")
            }.orEmpty()
            val priceEl = li.selectFirst("strong.xi1")
            val priceText = priceEl?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()

            val fullText = li.text().replace('\u00A0', ' ')
            val explicitlyPurchased = fullText.contains("您已购买") ||
                fullText.contains("已购买") ||
                fullText.contains("无需购买")
            val hasRealDownload = downloadUrl.isNotBlank()
            val hasBuyAction = buyUrl.isNotBlank()
            val looksLockedPrice = !explicitlyPurchased &&
                !hasRealDownload &&
                priceText.isNotBlank() &&
                (fullText.contains("售价") || fullText.contains("购买") || fullText.contains("付费"))

            val needsPurchase = when {
                explicitlyPurchased && hasRealDownload -> false
                hasBuyAction && !hasRealDownload -> true
                hasBuyAction && hasRealDownload -> !explicitlyPurchased
                hasRealDownload -> false
                looksLockedPrice && aidFromLinks.isNotBlank() -> true
                else -> false
            }

            val dedupKey = when {
                buyUrl.isNotBlank() -> "buy:$buyUrl"
                downloadUrl.isNotBlank() -> "dl:$downloadUrl"
                else -> "fn:$rawTitle:$aidFromLinks"
            }
            if (!seenKeys.add(dedupKey)) continue

            list.add(
                ThreadAttachment(
                    aid = aidFromLinks,
                    filename = rawTitle.ifBlank { if (aidFromLinks.isNotBlank()) "附件 #$aidFromLinks" else "附件" },
                    uploadInfo = uploadInfo,
                    sizeAndDownloads = sizeInfo,
                    priceText = priceText,
                    isPaid = needsPurchase,
                    buyUrl = buyUrl,
                    downloadUrl = downloadUrl
                )
            )
        }
        return list
    }

    private fun parseClassicThreadPurchase(
        doc: Document,
        baseUrl: String,
        tid: String,
        formHash: String
    ): PurchaseInfo? {
        val payLink = doc.selectFirst("a[href*=\"action=pay\"]:not([href*=\"attachpay\"])") ?: return null
        val lockedText = doc.selectFirst(".locked")?.text()?.trim().orEmpty()
        return PurchaseInfo(
            title = "付费主题",
            priceText = lockedText.ifBlank { "需支付金钱解锁" },
            notes = lockedText,
            actionUrl = AppConfig.resolveUrl(baseUrl, payLink.attr("href")),
            formHash = formHash,
            tid = tid
        )
    }

    private fun extractCommentQuote(messageClone: Element): CommentQuote? {
        val quoteContainer = messageClone.selectFirst("div.quote")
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

        findPostLink?.let { link ->
            val parentFont = link.parent()?.takeIf { it.tagName().equals("font", true) }
            if (parentFont != null) parentFont.remove() else link.remove()
        }

        if (quotedAuthor.isBlank()) {
            val firstFont = bqCopy.selectFirst("font")
            val fontText = firstFont?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
            if (fontText.contains("发表于")) {
                val parts = fontText.split("发表于", limit = 2)
                quotedAuthor = parts[0].trim()
                quotedTime = parts.getOrNull(1)?.trim().orEmpty()
                firstFont?.remove()
            }
        }

        var excerpt = bqCopy.text()
            .replace('\u00A0', ' ')
            .trim()
            .removePrefix("引用:")
            .removePrefix("引用：")
            .trim()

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

        if (quoteContainer != null) quoteContainer.remove() else blockquote.remove()

        if (targetPid.isBlank() && quotedAuthor.isBlank() && excerpt.isBlank()) return null
        return CommentQuote(
            targetPid = targetPid,
            authorName = quotedAuthor.ifBlank { "原楼层" },
            timeText = quotedTime,
            excerpt = excerpt
        )
    }

    private fun extractContentImageUrl(node: Element, baseUrl: String): String {
        val candidates = listOf(
            node.attr("zoomfile"),
            node.attr("file"),
            node.attr("data-original"),
            node.attr("data-src"),
            node.attr("data-actualsrc"),
            node.attr("src")
        )
        val rawUrl = candidates.firstOrNull { url ->
            val u = url.trim()
            u.isNotEmpty() && !u.startsWith("data:") && !u.endsWith("/none.gif", ignoreCase = true)
        }?.trim().orEmpty()
        if (rawUrl.isEmpty()) return ""
        val isUiAsset = rawUrl.contains("smiley", ignoreCase = true) ||
            rawUrl.contains("static/image/smiley", ignoreCase = true) ||
            rawUrl.contains("static/image/common/", ignoreCase = true) ||
            rawUrl.contains("static/image/filetype/", ignoreCase = true) ||
            rawUrl.contains("data/avatar/", ignoreCase = true) ||
            rawUrl.contains("uc_server/avatar", ignoreCase = true) ||
            node.hasAttr("smilieid")
        if (isUiAsset) return ""
        return AppConfig.resolveUrl(baseUrl, rawUrl)
    }

    private fun parseAttachedImages(
        postEl: Element,
        baseUrl: String,
        existingUrls: MutableSet<String>
    ): List<ContentBlock.Image> {
        val result = mutableListOf<ContentBlock.Image>()
        val imgNodes = postEl.select(
            "ul.img_one img, ul.img_list img, div.img_list img, ul.img_two img, ul.post_imglist img, div.post_imglist img"
        )
        for (img in imgNodes) {
            if (img.closest(".mobile-adv") != null || img.closest("[id^=\"ratelog_\"]") != null) continue
            val resolved = extractContentImageUrl(img, baseUrl)
            if (resolved.isNotEmpty() && existingUrls.add(resolved)) {
                result.add(ContentBlock.Image(resolved))
            }
        }
        return result
    }

    private fun parseMessageBlocks(messageEl: Element, baseUrl: String): List<ContentBlock> {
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
                        node.hasClass("mobile-adv") -> return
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
                            val rawSrc = node.attr("src").trim()
                            val isSmileyImg = rawSrc.contains("static/image/smiley/", ignoreCase = true) ||
                                node.hasAttr("smilieid")
                            if (isSmileyImg && rawSrc.isNotBlank() && !rawSrc.startsWith("data:")) {
                                textBuffer.append("⟦SM:").append(AppConfig.resolveUrl(baseUrl, rawSrc)).append("⟧")
                            } else {
                                val resolved = extractContentImageUrl(node, baseUrl)
                                if (resolved.isNotEmpty()) {
                                    flushText()
                                    result.add(ContentBlock.Image(resolved))
                                }
                            }
                        }

                        tag == "a" -> {
                            if (node.selectFirst("img") != null) {
                                node.childNodes().forEach(::walk)
                                return
                            }
                            val href = node.attr("href").trim()
                            val label = node.text().trim()
                            val isSpecialLink = href.startsWith("http") ||
                                href.contains("mod=attachment", ignoreCase = true) ||
                                href.contains("attachment.php", ignoreCase = true) ||
                                href.contains("autodl=1", ignoreCase = true) ||
                                href.contains("action=attachpay", ignoreCase = true) ||
                                href.contains("mod=viewthread", ignoreCase = true) ||
                                href.contains("action=pay", ignoreCase = true)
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
        return result
    }

    fun parseCollections(html: String, baseUrl: String, page: Int): CollectionListPage {
        val doc = Jsoup.parse(html, baseUrl)
        val items = mutableListOf<CollectionSummary>()
        val seen = mutableSetOf<String>()

        for (li in doc.select(".threadlist li.list, .threadlist_box li.list")) {
            val link = li.selectFirst("a[href*=\"ctid=\"]") ?: continue
            val ctid = extractId(CTID_REGEX, link.attr("href"))
            if (ctid.isEmpty() || !seen.add(ctid)) continue

            val myCategory = when {
                li.hasClass("mysubscribe") -> "mysubscribe"
                li.hasClass("mycreate") -> "mycreate"
                li.hasClass("myteam") -> "myteam"
                else -> ""
            }

            val topEl = li.selectFirst(".threadlist_top")
            val rawAvatar = topEl?.selectFirst(".mimg img")?.attr("src").orEmpty()
            val avatar = if (AppConfig.isDefaultNoAvatar(rawAvatar)) "" else AppConfig.resolveUrl(baseUrl, rawAvatar)
            val authorAnchor = topEl?.selectFirst(".muser a.mmc")
            val authorName = authorAnchor?.text()?.trim().orEmpty()
            val authorUid = authorAnchor?.attr("href")?.let { extractId(UID_REGEX, it) }.orEmpty()

            val mtimeEl = topEl?.selectFirst(".muser .mtime")
            val ratingSpan = mtimeEl?.selectFirst("span.y")
            val starCount = ratingSpan?.select("i.dm-star-fill")?.size ?: 0
            val rawRatingText = ratingSpan?.text()?.trim().orEmpty()
            val ratingText = when {
                starCount > 0 -> "${starCount}星"
                rawRatingText.isNotBlank() && !rawRatingText.contains("暂时还没有") -> rawRatingText
                else -> ""
            }
            val timeText = mtimeEl?.clone()?.apply { select("span.y").remove() }?.text()
                ?.replace('\u00A0', ' ')?.trim().orEmpty()

            val name = li.selectFirst(".threadlist_tit em")?.text()?.trim()
                ?.ifBlank { null }
                ?: li.selectFirst(".threadlist_tit")?.text()?.trim().orEmpty()
            val desc = li.selectFirst(".threadlist_mes")?.text()?.trim().orEmpty()

            var followCount = ""
            var threadCount = ""
            var commentCount = ""
            for (fLi in li.select(".threadlist_foot ul > li")) {
                val num = extractId(NUMBER_REGEX, fLi.text())
                when {
                    fLi.selectFirst("i.dm-star-fill, i.dm-star") != null -> followCount = num
                    fLi.selectFirst("i.dm-explore") != null -> threadCount = num
                    fLi.selectFirst("i.dm-chat-s-fill, i.dm-chat-s") != null -> commentCount = num
                }
            }
            // Site mobile list template echoes follownum in both dm-star-fill and dm-explore
            if (threadCount.isNotBlank() && threadCount == followCount) {
                threadCount = ""
            }

            if (name.isNotEmpty()) {
                items.add(
                    CollectionSummary(
                        ctid = ctid,
                        name = name,
                        description = desc,
                        authorName = authorName.ifBlank { "淘主" },
                        authorUid = authorUid,
                        authorAvatar = avatar,
                        timeText = timeText,
                        ratingText = ratingText,
                        followCount = followCount,
                        threadCount = threadCount,
                        commentCount = commentCount,
                        myCategory = myCategory
                    )
                )
            }
        }

        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, page, hasNext)
        return CollectionListPage(items = items, page = page, totalPages = totalPages, hasNext = hasNext)
    }

    fun parseCollectionDetail(html: String, baseUrl: String, ctid: String, page: Int): CollectionDetailPage {
        val doc = Jsoup.parse(html, baseUrl)
        val topBox = doc.selectFirst(".forumdisplay-top")
        val favInput = topBox?.selectFirst("#a_favorite")
        val followHref = favInput?.attr("href").orEmpty()
        val favLabel = favInput?.attr("value").orEmpty().ifBlank { favInput?.text().orEmpty() }
        val isSubscribed = followHref.contains("op=unfo", ignoreCase = true) || favLabel.contains("取消")

        val name = doc.selectFirst(".header h2")?.text()?.trim()
            ?.ifBlank { null }
            ?: topBox?.selectFirst("h2")?.clone()?.apply { select("input, a").remove() }?.text()?.trim()
            ?.ifBlank { null }
            ?: doc.title().substringBefore(" -").trim().ifBlank { "淘专辑 #$ctid" }

        val statsSpans = topBox?.select("p:first-of-type span").orEmpty()
        val threadCount = statsSpans.getOrNull(0)?.text()?.trim().orEmpty()
        val commentCount = statsSpans.getOrNull(1)?.text()?.trim().orEmpty()
        val followCount = statsSpans.getOrNull(2)?.text()?.trim().orEmpty()

        val ratingText = topBox?.selectFirst("p.mt5 span.y")?.text()?.trim().orEmpty()
        val descText = topBox?.selectFirst("p.mt5")?.clone()?.apply { select("span.y").remove() }?.text()?.trim().orEmpty()

        val creatorAnchor = topBox?.selectFirst(".collection-meta a[href*=\"uid=\"]")
        val creatorName = creatorAnchor?.text()?.trim().orEmpty()
        val creatorUid = creatorAnchor?.attr("href")?.let { extractId(UID_REGEX, it) }.orEmpty()

        val threads = parseThreadListItems(doc, baseUrl)
        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, page, hasNext)

        return CollectionDetailPage(
            ctid = ctid,
            name = name,
            description = descText,
            creatorName = creatorName,
            creatorUid = creatorUid,
            threadCount = threadCount,
            commentCount = commentCount,
            followCount = followCount,
            ratingText = ratingText,
            isSubscribed = isSubscribed,
            followActionUrl = if (followHref.isNotBlank()) AppConfig.resolveUrl(baseUrl, followHref) else "",
            formHash = extractFormHash(doc, html),
            threads = threads,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext
        )
    }

    fun parseCollectionComments(html: String, baseUrl: String): List<CollectionComment> {
        val doc = Jsoup.parse(html, baseUrl)
        return doc.select(".viewthread div.plc[id^=\"cid\"]").mapNotNull { el ->
            val cid = el.id().removePrefix("cid")
            val rawAvatar = el.selectFirst(".avatar img")?.attr("src").orEmpty()
            val avatar = if (AppConfig.isDefaultNoAvatar(rawAvatar)) "" else AppConfig.resolveUrl(baseUrl, rawAvatar)
            val authorA = el.selectFirst(".authi .mtit a")
            val authorName = authorA?.text()?.trim().orEmpty()
            val authorUid = authorA?.attr("href")?.let { extractId(UID_REGEX, it) }.orEmpty()
            val timeText = el.selectFirst(".authi .mtime")?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
            val msg = el.selectFirst(".message")?.text()?.trim().orEmpty()
            if (msg.isEmpty() && authorName.isEmpty()) null
            else CollectionComment(
                cid = cid,
                authorName = authorName.ifBlank { "书友" },
                authorUid = authorUid,
                authorAvatar = avatar,
                timeText = timeText,
                message = msg
            )
        }
    }

    fun parseHotTags(html: String): List<TagSummary> {
        val doc = Jsoup.parse(html)
        val seen = mutableSetOf<String>()
        return doc.select(".tag-cloud a.tag-item, .tag-list a.tag-item").mapNotNull { a ->
            val id = extractId(TAG_ID_REGEX, a.attr("href"))
            val name = a.selectFirst(".tag-name")?.text()?.trim()
                ?.ifBlank { null }
                ?: a.text().trim()
            val count = a.selectFirst(".tag-count")?.text()?.trim().orEmpty()
            if (name.isNotEmpty() && seen.add(name)) {
                TagSummary(id = id, name = name, count = count)
            } else null
        }
    }

    fun parseTagDetail(
        html: String,
        baseUrl: String,
        tagId: String,
        tagName: String,
        secondTagName: String,
        page: Int
    ): TagDetailPage {
        val doc = Jsoup.parse(html, baseUrl)
        val resolvedName = doc.selectFirst(".tag-header h1")?.text()?.trim()
            ?.ifBlank { null }
            ?: tagName.ifBlank { doc.selectFirst(".header h2")?.text()?.removePrefix("标签:")?.trim().orEmpty() }
        val countText = doc.selectFirst(".tag-header .tag-count")?.text()?.trim().orEmpty()
        val threads = parseThreadListItems(doc, baseUrl)
        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, page, hasNext)
        return TagDetailPage(
            tagId = tagId,
            tagName = resolvedName.ifBlank { "标签 #$tagId" },
            secondTagName = secondTagName,
            totalCountText = countText,
            threads = threads,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext
        )
    }

    fun parseFavoriteForums(html: String, baseUrl: String): List<FavoriteBoardItem> {
        val doc = Jsoup.parse(html, baseUrl)
        val result = mutableListOf<FavoriteBoardItem>()
        val seen = mutableSetOf<String>()
        for (a in doc.select("a[href*=\"mod=forumdisplay\"]")) {
            if (a.closest(".mobile-adv") != null) continue
            val fid = extractId(FID_REGEX, a.attr("href"))
            val name = a.text().trim()
            if (fid.isNotEmpty() && name.isNotEmpty() && seen.add(fid)) {
                val favId = a.closest("li")?.selectFirst("a[href*=\"favid=\"]")
                    ?.attr("href")?.let { extractId(FAV_ID_REGEX, it) }.orEmpty()
                result.add(FavoriteBoardItem(fid = fid, name = name, favId = favId))
            }
        }
        return result
    }

    fun parseFeedHome(html: String, baseUrl: String): List<FeedEventItem> {
        val doc = Jsoup.parse(html, baseUrl)
        val result = mutableListOf<FeedEventItem>()
        var currentDateGroup = ""
        var seq = 0

        val feedContainer = doc.selectFirst(".home_feed") ?: return emptyList()
        for (itemUl in feedContainer.select("ul.home_feed_item")) {
            for (child in itemUl.children()) {
                if (child.hasClass("home_feed_time")) {
                    currentDateGroup = child.text().trim()
                } else if (child.hasClass("home_feed_ecs")) {
                    val rawAvatar = child.selectFirst("a.mimg img")?.attr("src").orEmpty()
                    val avatar = if (AppConfig.isDefaultNoAvatar(rawAvatar)) "" else AppConfig.resolveUrl(baseUrl, rawAvatar)
                    val titleP = child.selectFirst(".home_feed_title p")
                    val authorLink = titleP?.selectFirst("a[href*=\"uid=\"]")
                    val authorUid = authorLink?.attr("href")?.let { extractId(UID_REGEX, it) }.orEmpty()
                    val authorName = authorLink?.text()?.trim().orEmpty()
                    val timeText = titleP?.selectFirst("span")?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
                    val actionText = titleP?.clone()?.apply {
                        select("span").remove()
                        selectFirst("a[href*=\"uid=\"]")?.remove()
                    }?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()

                    val messEl = child.selectFirst(".home_mess")
                    val threadLink = messEl?.selectFirst("a[href*=\"tid=\"]")
                    val tid = threadLink?.attr("href")?.let { extractId(TID_REGEX, it) }.orEmpty()
                    val threadTitle = threadLink?.text()?.trim().orEmpty()
                    val excerpt = messEl?.clone()?.apply {
                        selectFirst("b, a[href*=\"tid=\"]")?.remove()
                    }?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()

                    if (authorName.isNotEmpty() || threadTitle.isNotEmpty() || actionText.isNotEmpty()) {
                        seq++
                        result.add(
                            FeedEventItem(
                                id = "${tid.ifBlank { authorUid }}_$seq",
                                dateGroup = currentDateGroup,
                                authorUid = authorUid,
                                authorName = authorName.ifBlank { "书友" },
                                authorAvatar = avatar,
                                actionText = actionText.ifBlank { "发布了动态" },
                                timeText = timeText,
                                threadTid = tid,
                                threadTitle = threadTitle,
                                excerpt = excerpt
                            )
                        )
                    }
                }
            }
        }
        return result
    }

    fun parseProfile(html: String, baseUrl: String): UserProfile? {
        val doc = Jsoup.parse(html, baseUrl)
        val userInfo = doc.selectFirst("div.userinfo") ?: return null
        val username = userInfo.selectFirst(".user_avatar h2.name")?.text()?.trim().orEmpty()
        val uid = extractId(DISCUZ_UID_REGEX, html).ifBlank {
            userInfo.selectFirst("a[href*=\"uid=\"]")?.attr("href")?.let { extractId(UID_REGEX, it) }.orEmpty()
        }
        if (username.isEmpty() && uid.isEmpty()) return null

        val rawAvatar = userInfo.selectFirst(".avatar_m img")?.attr("src").orEmpty()
        val avatar = if (AppConfig.isDefaultNoAvatar(rawAvatar)) "" else AppConfig.resolveUrl(baseUrl, rawAvatar)

        val credits = userInfo.select(".user_box ul li").mapNotNull { li ->
            val value = li.selectFirst("span")?.text()?.trim().orEmpty()
            val label = li.clone().apply { select("span").remove() }.text().trim()
            if (label.isNotEmpty() || value.isNotEmpty()) CreditItem(label = label, value = value.ifBlank { "0" })
            else null
        }

        var userGroup = ""
        var regDate = ""
        var lastVisit = ""
        for (li in userInfo.select(".myinfo_list ul li")) {
            val value = li.selectFirst("span")?.text()?.trim().orEmpty()
            val label = li.clone().apply { select("span").remove() }.text().trim()
            when {
                label.contains("用户组") && value.isNotBlank() -> userGroup = value
                label.contains("注册时间") && value.isNotBlank() -> regDate = value
                label.contains("最后访问") && value.isNotBlank() -> lastVisit = value
            }
        }

        return UserProfile(
            uid = uid,
            username = username.ifBlank { "UID $uid" },
            avatar = avatar,
            userGroup = userGroup,
            regDate = regDate,
            lastVisit = lastVisit,
            credits = credits
        )
    }

    data class ParsedUserProfileInfo(
        val hint: String = "",
        val username: String = "",
        val avatar: String = "",
        val userGroup: String = "",
        val upgradeTip: String = "",
        val threadCount: String = "",
        val replyCount: String = "",
        val friendCount: String = "",
        val regDate: String = "",
        val lastVisit: String = "",
        val onlineStatus: String = "",
        val isFriend: Boolean = false,
        val formHash: String = "",
        val unreadCounts: MessageUnreadCounts = MessageUnreadCounts(),
        val credits: List<CreditItem> = emptyList()
    )

    fun mergeProfileWithInfo(profile: UserProfile, info: ParsedUserProfileInfo?): UserProfile {
        if (info == null) return profile
        val mergedUnread = if (info.unreadCounts.totalAll > profile.unreadCounts.totalAll) {
            info.unreadCounts
        } else {
            profile.unreadCounts
        }
        return profile.copy(
            avatar = profile.avatar.ifBlank { info.avatar },
            userGroup = info.userGroup.ifBlank { profile.userGroup },
            upgradeTip = info.upgradeTip.ifBlank { profile.upgradeTip },
            threadCount = info.threadCount.ifBlank { profile.threadCount },
            replyCount = info.replyCount.ifBlank { profile.replyCount },
            friendCount = info.friendCount.ifBlank { profile.friendCount },
            regDate = info.regDate.ifBlank { profile.regDate },
            lastVisit = info.lastVisit.ifBlank { profile.lastVisit },
            onlineStatus = info.onlineStatus.ifBlank { profile.onlineStatus },
            unreadCounts = mergedUnread,
            credits = profile.credits.ifEmpty { info.credits }
        )
    }

    fun parseUnreadCounts(html: String): MessageUnreadCounts {
        val doc = Jsoup.parse(html)
        var pm = 0
        var announce = 0
        var notice = 0
        var mypost = 0
        var interactive = 0
        var system = 0

        for (a in doc.select("#myprompt_menu li a")) {
            val href = a.attr("href")
            val rqNum = a.selectFirst("span.rq, em.rq")?.text()?.let { extractId(NUMBER_REGEX, it).toIntOrNull() }
            val parenNum = Regex("""[（(]\s*(\d+)\s*[）)]""").find(a.text())?.groupValues?.getOrNull(1)?.toIntOrNull()
            val count = rqNum ?: parenNum ?: 0
            when {
                href.contains("do=pm") && href.contains("announcepm") -> announce = maxOf(announce, count)
                href.contains("do=pm") -> {
                    val hasNew = a.selectFirst("em.prompt_news") != null && a.selectFirst("em.prompt_news_0") == null
                    pm = maxOf(pm, if (count > 0) count else if (hasNew) 1 else 0)
                }
                href.contains("view=mypost") -> mypost = maxOf(mypost, count)
                href.contains("view=interactive") -> interactive = maxOf(interactive, count)
                href.contains("view=system") -> system = maxOf(system, count)
                href.contains("do=notice") -> notice = maxOf(notice, count)
            }
        }

        val h5Regex = Regex("""shownotification\(\s*'notice_(\w+)'[^)]*?\((\d+)\)""")
        for (m in h5Regex.findAll(html)) {
            val cat = m.groupValues[1]
            val n = m.groupValues[2].toIntOrNull() ?: 0
            when (cat) {
                "mypost" -> mypost = maxOf(mypost, n)
                "interactive" -> interactive = maxOf(interactive, n)
                "system" -> system = maxOf(system, n)
                else -> notice = maxOf(notice, n)
            }
        }

        doc.getElementById("pm_ntc")?.let { el ->
            val n = extractId(NUMBER_REGEX, el.text()).toIntOrNull() ?: 0
            if (n > 0) pm = maxOf(pm, n)
            else if (el.hasClass("new") && pm == 0) pm = 1
        }
        doc.getElementById("myprompt")?.let { el ->
            val n = extractId(NUMBER_REGEX, el.text()).toIntOrNull() ?: 0
            if (n > 0) notice = maxOf(notice, n)
        }
        val effectiveNotice = maxOf(notice, mypost + interactive + system)
        return MessageUnreadCounts(
            pm = pm,
            announce = announce,
            notice = effectiveNotice,
            mypost = mypost,
            interactive = interactive,
            system = system
        )
    }

    fun parsePagedThreads(html: String, baseUrl: String, page: Int): PagedThreadsResult {
        val doc = Jsoup.parse(html, baseUrl)
        val items = parseThreadListItems(doc, baseUrl)
        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, page, hasNext)
        return PagedThreadsResult(
            items = items,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext
        )
    }

    fun parseUserReplies(html: String, baseUrl: String, page: Int): UserRepliesPage {
        val doc = Jsoup.parse(html, baseUrl)
        val items = mutableListOf<UserReplyItem>()
        val seen = mutableSetOf<String>()

        // 1. Mobile Discuz space replies: .threadlist ul li.list
        for (li in doc.select(".threadlist ul li.list")) {
            val links = li.select("a[href]")
            val titleLink = links.firstOrNull { it.selectFirst(".threadlist_tit") != null }
                ?: links.firstOrNull { it.attr("href").contains("ptid=") || it.attr("href").contains("tid=") }
                ?: continue
            val replyLink = links.firstOrNull { it.selectFirst(".quote, blockquote") != null }
                ?: links.firstOrNull { extractId(PID_REGEX, it.attr("href")).isNotBlank() }

            val href = (replyLink ?: titleLink).attr("href")
            val tid = extractId(PTID_REGEX, href)
                .ifBlank { extractId(PTID_REGEX, titleLink.attr("href")) }
                .ifBlank { extractId(TID_REGEX, titleLink.attr("href")) }
            val pid = extractId(PID_REGEX, href)
            if (tid.isEmpty()) continue
            val key = "${tid}_${pid.ifBlank { items.size.toString() }}"
            if (!seen.add(key)) continue

            val threadTitle = titleLink.selectFirst(".threadlist_tit em")?.text()?.trim()
                ?.ifBlank { null }
                ?: titleLink.selectFirst(".threadlist_tit")?.text()?.trim()
                ?.ifBlank { null }
                ?: titleLink.text().trim()
            val replyText = replyLink?.selectFirst(".quote blockquote, blockquote, .quote")?.text()
                ?.replace('\u00A0', ' ')?.trim().orEmpty()

            items.add(
                UserReplyItem(
                    tid = tid,
                    pid = pid,
                    threadTitle = threadTitle.ifBlank { "帖子 #$tid" },
                    replyText = replyText.ifBlank { "查看该回复" }
                )
            )
        }

        // 2. Desktop Discuz space replies fallback (carries boardName, fid, lastpost time)
        if (items.isEmpty()) {
            val rows = doc.select("table tr")
            var i = 0
            while (i < rows.size) {
                val tr = rows[i]
                if (tr.hasClass("bw0_all")) {
                    val thLink = tr.selectFirst("th a[href*=\"findpost\"], th a[href*=\"tid=\"]")
                    val nextTr = rows.getOrNull(i + 1)
                    val quoteLink = nextTr?.selectFirst("a[href*=\"pid=\"]")
                    if (thLink != null) {
                        val tid = extractId(PTID_REGEX, thLink.attr("href"))
                            .ifBlank { extractId(TID_REGEX, thLink.attr("href")) }
                        val pid = quoteLink?.attr("href")?.let { extractId(PID_REGEX, it) }.orEmpty()
                        val key = "${tid}_${pid.ifBlank { items.size.toString() }}"
                        if (tid.isNotEmpty() && seen.add(key)) {
                            val boardLink = tr.selectFirst("td a[href*=\"fid=\"]")
                            val fid = boardLink?.attr("href")?.let { extractId(FID_REGEX, it) }.orEmpty()
                            val boardName = boardLink?.text()?.trim().orEmpty()
                            val timeText = tr.selectFirst("td.by em")?.text()?.trim().orEmpty()
                            val replyText = quoteLink?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
                            items.add(
                                UserReplyItem(
                                    tid = tid,
                                    pid = pid,
                                    threadTitle = thLink.text().trim().ifBlank { "帖子 #$tid" },
                                    replyText = replyText.ifBlank { "查看该回复" },
                                    boardName = boardName,
                                    fid = fid,
                                    timeText = timeText
                                )
                            )
                        }
                    }
                    i += 2
                } else {
                    i += 1
                }
            }
        }

        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, page, hasNext)
        return UserRepliesPage(
            items = items,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext
        )
    }

    fun parseSearchResults(
        html: String,
        baseUrl: String,
        query: String,
        page: Int,
        orderBy: String = "dateline",
        fallbackSearchId: String = ""
    ): SearchPage {
        val doc = Jsoup.parse(html, baseUrl)
        val jumpMsg = doc.selectFirst(".jump_c p, .jump_c")?.text()?.trim()
        val items = parseThreadListItems(doc, baseUrl)
        val searchId = doc.selectFirst("input#multipage_url")?.attr("value")
            ?.let { extractId(SEARCH_ID_REGEX, it) }
            ?.ifBlank { null }
            ?: doc.selectFirst(".pg a[href*=\"searchid=\"]")?.attr("href")
                ?.let { extractId(SEARCH_ID_REGEX, it) }
                ?.ifBlank { null }
            ?: fallbackSearchId

        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, page, hasNext)

        return SearchPage(
            query = query,
            searchId = searchId,
            orderBy = orderBy,
            items = items,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext,
            noticeMessage = if (items.isEmpty() && !jumpMsg.isNullOrBlank()) jumpMsg else null
        )
    }

    private fun parseTotalPages(doc: Document, currentPage: Int, hasNext: Boolean): Int {
        val lastText = doc.selectFirst(".pg a.last")?.text().orEmpty()
        extractId(NUMBER_REGEX, lastText).toIntOrNull()?.let { return maxOf(it, currentPage) }

        val spanTitle = doc.selectFirst(".pg span[title]")?.attr("title").orEmpty()
        extractId(NUMBER_REGEX, spanTitle).toIntOrNull()?.let { return maxOf(it, currentPage) }

        val maxPageLink = doc.select(".pg a[href*=\"page=\"]")
            .mapNotNull { extractId(PAGE_REGEX, it.attr("href")).toIntOrNull() }
            .maxOrNull()
        if (maxPageLink != null) return maxOf(maxPageLink, currentPage)

        return if (hasNext) currentPage + 1 else currentPage
    }

    private fun extractId(regex: Regex, text: String): String =
        regex.find(text)?.groupValues?.getOrNull(1).orEmpty()

    fun parseUserSpaceThreads(
        html: String,
        baseUrl: String,
        uid: String,
        fallbackName: String,
        page: Int
    ): UserSpacePage {
        val doc = Jsoup.parse(html, baseUrl)
        val currentUid = extractId(DISCUZ_UID_REGEX, html)
        val isSelf = currentUid.isNotBlank() && currentUid == uid
        val headerText = doc.selectFirst(".header h2")?.text()?.trim().orEmpty()
        val parsedHeaderName = headerText
            .substringBefore(" -")
            .removeSuffix("的主题")
            .trim()
            .takeIf { it.isNotBlank() && it != "我的" && it != "我的主题" }
        val resolvedName = parsedHeaderName ?: fallbackName.ifBlank { "用户 #$uid" }
        val threads = parseThreadListItems(doc, baseUrl)
        val firstAvatar = threads.firstOrNull { it.authorAvatar.isNotBlank() }?.authorAvatar.orEmpty()
        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, page, hasNext)
        return UserSpacePage(
            uid = uid,
            username = resolvedName,
            avatar = firstAvatar,
            isSelf = isSelf,
            formHash = extractFormHash(doc, html),
            threads = threads,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext
        )
    }

    fun parseUserProfileInfo(html: String, baseUrl: String): ParsedUserProfileInfo {
        val doc = Jsoup.parse(html, baseUrl)
        val fh = extractFormHash(doc, html)
        val unreadCounts = parseUnreadCounts(html)
        val jumpMsg = doc.selectFirst(".jump_c p, #messagetext p")?.text()?.trim().orEmpty()
        if (jumpMsg.isNotBlank() && doc.selectFirst(".userinfo, .u_profile") == null) {
            return ParsedUserProfileInfo(hint = jumpMsg, formHash = fh, unreadCounts = unreadCounts)
        }
        val isFriend = doc.selectFirst("a[href*=\"ac=friend\"][href*=\"op=ignore\"]") != null ||
            doc.select("a").any { it.text().contains("解除好友") }

        var username = ""
        var avatar = ""
        var userGroup = ""
        var upgradeTip = ""
        var threadCount = ""
        var replyCount = ""
        var friendCount = ""
        var regDate = ""
        var lastVisit = ""
        var onlineStatus = ""
        val credits = mutableListOf<CreditItem>()

        // 1. Desktop Discuz profile (.u_profile)
        val desktopProfile = doc.selectFirst("div.u_profile")
        if (desktopProfile != null) {
            val rawName = doc.selectFirst("#uhd h2.mt")?.text()?.trim().orEmpty()
            if (rawName.isNotBlank()) username = rawName
            val rawAvt = doc.selectFirst("#uhd .avt img")?.attr("src").orEmpty()
            if (rawAvt.isNotBlank() && !AppConfig.isDefaultNoAvatar(rawAvt)) {
                avatar = AppConfig.resolveUrl(baseUrl, rawAvt)
            }
            if (desktopProfile.selectFirst(".olicon") != null) {
                onlineStatus = "在线"
            }
            for (a in desktopProfile.select("a")) {
                val txt = a.text().replace('\u00A0', ' ').trim()
                when {
                    txt.startsWith("好友数") -> friendCount = extractId(NUMBER_REGEX, txt)
                    txt.startsWith("回帖数") -> replyCount = extractId(NUMBER_REGEX, txt)
                    txt.startsWith("主题数") -> threadCount = extractId(NUMBER_REGEX, txt)
                }
            }
            for (li in desktopProfile.select("ul li")) {
                val emText = li.selectFirst("em")?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
                if (emText.isEmpty()) continue
                val value = li.clone().apply { select("em").remove() }.text().replace('\u00A0', ' ').trim()
                when {
                    emText == "用户组" -> {
                        val tip = li.selectFirst("span[tip]")?.attr("tip")?.trim().orEmpty()
                        if (tip.isNotBlank()) upgradeTip = tip
                        userGroup = li.selectFirst("a")?.text()?.trim().orEmpty().ifBlank { value }
                    }
                    emText == "注册时间" -> regDate = value
                    emText == "最后访问" -> lastVisit = value
                }
            }
            for (li in desktopProfile.select("#psts ul li")) {
                val emText = li.selectFirst("em")?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
                if (emText.isEmpty() || emText.contains("空间")) continue
                val value = li.clone().apply { select("em").remove() }.text().replace('\u00A0', ' ').trim()
                if (value.isNotBlank()) {
                    credits.add(CreditItem(label = emText, value = value))
                }
            }
        }

        // 2. Mobile Discuz profile (.userinfo)
        val mobileInfo = doc.selectFirst("div.userinfo")
        if (mobileInfo != null) {
            if (username.isBlank()) {
                username = mobileInfo.selectFirst(".user_avatar h2.name")?.text()?.trim().orEmpty()
            }
            if (avatar.isBlank()) {
                val rawAvt = mobileInfo.selectFirst(".avatar_m img")?.attr("src").orEmpty()
                if (rawAvt.isNotBlank() && !AppConfig.isDefaultNoAvatar(rawAvt)) {
                    avatar = AppConfig.resolveUrl(baseUrl, rawAvt)
                }
            }
            if (credits.isEmpty()) {
                for (li in mobileInfo.select(".user_box ul li")) {
                    val v = li.selectFirst("span")?.text()?.trim().orEmpty()
                    val k = li.clone().apply { select("span").remove() }.text().trim()
                    if (k.isNotEmpty() && v.isNotEmpty()) credits.add(CreditItem(k, v))
                }
            }
            for (li in mobileInfo.select(".myinfo_list ul li")) {
                val v = li.selectFirst("span")?.text()?.trim().orEmpty()
                val k = li.clone().apply { select("span").remove() }.text().trim()
                when {
                    k.contains("用户组") && v.isNotBlank() && userGroup.isBlank() -> userGroup = v
                    k.contains("注册时间") && v.isNotBlank() && regDate.isBlank() -> regDate = v
                    k.contains("最后访问") && v.isNotBlank() && lastVisit.isBlank() -> lastVisit = v
                }
            }
        }

        return ParsedUserProfileInfo(
            hint = "",
            username = username,
            avatar = avatar,
            userGroup = userGroup,
            upgradeTip = upgradeTip,
            threadCount = threadCount,
            replyCount = replyCount,
            friendCount = friendCount,
            regDate = regDate,
            lastVisit = lastVisit,
            onlineStatus = onlineStatus,
            isFriend = isFriend,
            formHash = fh,
            unreadCounts = unreadCounts,
            credits = credits
        )
    }

    fun parseCollectionFollowers(html: String, baseUrl: String): List<CollectionFollower> {
        val doc = Jsoup.parse(html, baseUrl)
        val result = mutableListOf<CollectionFollower>()
        val seen = mutableSetOf<String>()
        for (li in doc.select(".imglist ul li")) {
            val a = li.selectFirst("a[href*=\"uid=\"]") ?: continue
            val uid = extractId(UID_REGEX, a.attr("href"))
            if (uid.isEmpty() || !seen.add(uid)) continue
            val rawAvatar = a.selectFirst("img")?.attr("src").orEmpty()
            val avatar = if (AppConfig.isDefaultNoAvatar(rawAvatar)) "" else AppConfig.resolveUrl(baseUrl, rawAvatar)
            val name = a.text().trim()
            if (name.isNotEmpty()) {
                result.add(CollectionFollower(uid = uid, username = name, avatar = avatar))
            }
        }
        return result
    }

    fun parseAddToCollectionMeta(html: String): AddToCollectionMeta {
        val doc = Jsoup.parse(html)
        val fh = extractFormHash(doc, html)
        val options = doc.select("#selectCollection option, select[name=ctid] option").mapNotNull { opt ->
            val ctid = opt.attr("value").trim()
            val name = opt.text().trim()
            if (ctid.isNotBlank() && ctid != "0" && name.isNotBlank()) UserCollectionOption(ctid, name) else null
        }
        val remain = doc.getElementById("reamincreatenum")?.text()?.trim()?.toIntOrNull() ?: 0
        return AddToCollectionMeta(formHash = fh, collections = options, remainCreateNum = remain)
    }

    fun parseSignInDetail(html: String, baseUrl: String): SignInDetailPage {
        val doc = Jsoup.parse(html, baseUrl)
        val statusText = doc.getElementById("signin-status-text")?.text()?.trim().orEmpty()
        val isSigned = statusText.contains("已签到") || html.contains("\"signed\":1")
        val rewardMsg = doc.getElementById("signin-credit-msg")?.text()?.trim().orEmpty()
        val stats = doc.select(".signin-stat .num").map { it.text().trim() }
        val streak = doc.getElementById("signin-streak")?.text()?.trim().orEmpty().ifBlank { stats.getOrElse(0) { "0" } }
        val total = stats.getOrElse(1) { "0" }
        val todayUsers = doc.selectFirst(".signin-today-count, .signin-status-card")?.text()
            ?.let { Regex("""今日已签到\s*(\d+)\s*人""").find(it)?.groupValues?.getOrNull(1) }
            .orEmpty()

        val dayEls = doc.select(".signin-calendar span.signin-day").ifEmpty {
            doc.select(".signin-calendar .day, .signin-calendar td, .signin-calendar li, .signin-cal-cell")
        }
        val days = dayEls.mapNotNull { el ->
            val dayNum = extractId(NUMBER_REGEX, el.text()).toIntOrNull() ?: return@mapNotNull null
            if (dayNum !in 1..31) return@mapNotNull null
            val dataStatus = el.attr("data-status").lowercase()
            val cls = el.className().lowercase()
            val st = when {
                dataStatus == "makeup" || cls.contains("makeup") -> "makeup"
                dataStatus == "signed" || cls.contains("signed") || cls.contains("done") -> "signed"
                dataStatus == "missed" || cls.contains("miss") -> "missed"
                else -> "future"
            }
            SignInDayCell(dayNum, st)
        }.distinctBy { it.day }

        val tables = doc.select(".signin-rank-card table")
        fun parseRankTable(table: Element?): List<SignInRankEntry> {
            if (table == null) return emptyList()
            return table.select("tbody tr, tr").mapNotNull { tr ->
                val tds = tr.select("td").map { it.text().trim() }
                if (tds.size >= 3) SignInRankEntry(tds[0], tds[1], tds[2]) else null
            }.take(15)
        }
        val streakRanks = parseRankTable(tables.getOrNull(0))
        val totalRanks = parseRankTable(tables.getOrNull(1))
        val rules = doc.select(".signin-rules li, .signin-rules p").map { it.text().trim() }.filter { it.isNotEmpty() }
        val needsCaptcha = html.contains("\"captcha\":1") || doc.getElementById("signin-captcha") != null
        val captchaUrl = Regex(""""captchaUrl"\s*:\s*"([^"]+)"""").find(html)
            ?.groupValues?.getOrNull(1)?.replace("\\/", "/").orEmpty()
            .ifBlank { AppConfig.resolveUrl(baseUrl, "/plugin.php?id=sx_signin:captcha") }
        val signinFormHash = Regex(""""formhash"\s*:\s*"([a-fA-F0-9]{6,16})"""").find(html)
            ?.groupValues?.getOrNull(1).orEmpty()
            .ifBlank { extractFormHash(doc, html) }

        return SignInDetailPage(
            isSigned = isSigned,
            statusText = statusText.ifBlank { if (isSigned) "今日已签到" else "今日未签到" },
            rewardMsg = rewardMsg,
            streakDays = streak,
            totalDays = total,
            todayTotalUsers = todayUsers,
            calendarDays = days,
            streakRanks = streakRanks,
            totalRanks = totalRanks,
            rules = rules,
            formHash = signinFormHash,
            needsCaptcha = needsCaptcha,
            captchaUrl = captchaUrl
        )
    }

    fun parseTasks(html: String, baseUrl: String): List<ForumTaskItem> {
        val doc = Jsoup.parse(html, baseUrl)
        return doc.select("li.task_list").mapNotNull { li ->
            val titleA = li.selectFirst(".mg_tit h3 a") ?: return@mapNotNull null
            val name = titleA.text().trim()
            val id = extractId(Regex("""id=(\d+)"""), titleA.attr("href"))
            val reward = li.selectFirst(".mg_tit span")?.text()?.trim().orEmpty()
            val desc = li.selectFirst(".medal_msg p")?.text()?.trim().orEmpty()
            val btnA = li.selectFirst(".medal_btn a")
            val actionLabel = btnA?.text()?.trim().orEmpty()
            val actionUrl = btnA?.attr("href")?.takeIf { it.isNotBlank() }?.let { AppConfig.resolveUrl(baseUrl, it) }.orEmpty()
            if (name.isEmpty()) null
            else ForumTaskItem(id, name, reward, desc, actionLabel, actionUrl)
        }
    }

    fun parseCreditLogs(html: String): List<CreditLogItem> {
        val doc = Jsoup.parse(html)
        val result = mutableListOf<CreditLogItem>()
        for (li in doc.select(".bodybox ul li.cl, .threadlist li.cl, .credit_list li")) {
            if (li.hasClass("swiper-slide")) continue
            val raw = li.text().replace('\u00A0', ' ').trim()
            if (raw.isBlank() || raw.contains("修改头像") || raw.contains("积分规则") && raw.length < 10) continue
            val timeMatch = Regex("""(\d{4}-\d{1,2}-\d{1,2}\s+\d{1,2}:\d{2})""").find(raw)
            val timeText = timeMatch?.groupValues?.getOrNull(1).orEmpty()
            val deltaMatch = Regex("""((?:金钱|积分|贡献|威望)\s*[+\-]\d+)""").find(raw)
            val deltaText = deltaMatch?.groupValues?.getOrNull(1).orEmpty()
            val titleText = raw
                .replace(timeText, "")
                .replace(deltaText, "")
                .replace(Regex("""\s{2,}"""), " ")
                .trim()
            if (titleText.isNotBlank() || deltaText.isNotBlank()) {
                result.add(CreditLogItem(title = titleText.ifBlank { "积分变动" }, deltaText = deltaText, timeText = timeText))
            }
        }
        return result
    }

    fun parseAnnouncements(html: String): List<AnnouncementDetailItem> {
        val doc = Jsoup.parse(html)
        return doc.select(".annlist ul li").mapNotNull { li ->
            val a = li.selectFirst("h2 a") ?: return@mapNotNull null
            val id = a.id().removePrefix("ann_")
            val title = a.text().trim()
            val dateText = li.selectFirst("h3 .my")?.text()?.trim().orEmpty()
            val author = li.selectFirst("h3 a")?.text()?.trim().orEmpty()
            val box = li.selectFirst(".annlist_box")
            val content = box?.text()?.trim().orEmpty()
            val tid = box?.selectFirst("a[href*=\"tid=\"]")?.attr("href")?.let { extractId(TID_REGEX, it) }.orEmpty()
            if (title.isEmpty()) null
            else AnnouncementDetailItem(id, title, author, dateText, content, tid)
        }
    }

    fun parseNotices(html: String): List<NoticeItem> {
        val doc = Jsoup.parse(html)
        val items = mutableListOf<NoticeItem>()
        var seq = 0
        for (li in doc.select(".noticelist li, .threadlist li, .nts dl, .bodybox ul li")) {
            if (li.closest(".mobile-adv") != null || li.closest(".dhnv") != null || li.closest(".foot") != null) continue
            val text = li.text().replace('\u00A0', ' ').trim()
            if (text.length < 4 || text.contains("暂时没有提醒")) continue
            val tid = li.selectFirst("a[href*=\"tid=\"]")?.attr("href")?.let { extractId(TID_REGEX, it) }.orEmpty()
            val timeText = li.selectFirst(".mtime, .xg1, span.y")?.text()?.trim().orEmpty()
            seq++
            items.add(NoticeItem(id = "n_$seq", timeText = timeText, text = text, tid = tid))
        }
        return items
    }

    fun parsePmList(html: String, baseUrl: String, isAnnounce: Boolean = false): List<PmThreadItem> {
        val doc = Jsoup.parse(html, baseUrl)
        val items = mutableListOf<PmThreadItem>()
        val seen = mutableSetOf<String>()
        for (li in doc.select("#pmlist ul li, .pmbox ul li, .imglist ul li")) {
            if (li.closest(".mobile-adv") != null || li.closest(".dhnv") != null || li.closest(".foot") != null) continue
            val a = li.selectFirst("a[href*=\"do=pm\"], a[href*=\"touid=\"], a[href*=\"pmid=\"], a[href]") ?: continue
            val href = a.attr("href")
            if (href.contains("mod=logging")) continue
            val uid = extractId(TOUID_REGEX, href).ifBlank { extractId(UID_REGEX, href) }
            val pmid = extractId(PMID_REGEX, href)
            val rawAvatar = li.selectFirst("img")?.attr("src").orEmpty()
            val avatar = if (AppConfig.isDefaultNoAvatar(rawAvatar)) "" else AppConfig.resolveUrl(baseUrl, rawAvatar)
            val name = li.selectFirst(".name, h3, h4, .cl .z, .mtit, strong")?.text()?.trim().orEmpty()
            val time = li.selectFirst(".time, .mtime, .xg1, span.y, em.y")?.text()?.trim().orEmpty()
            val excerpt = li.selectFirst("p, .grey, .mtxt, .pm_c")?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
                .ifBlank {
                    li.clone().apply { select(".name, h3, h4, .time, .mtime, .num").remove() }
                        .text().replace('\u00A0', ' ').trim()
                }
            val isUnread = li.hasClass("newpm") ||
                li.selectFirst("span.num, em.newpm, .unread") != null ||
                li.text().contains("[未读]")
            val key = if (uid.isNotBlank()) "u_$uid" else "p_${pmid.ifBlank { "${name}_${excerpt.hashCode()}" }}"
            if ((name.isNotEmpty() || excerpt.isNotEmpty()) && seen.add(key)) {
                items.add(
                    PmThreadItem(
                        uid = uid,
                        authorName = name.ifBlank { if (isAnnounce) "系统公告" else "站内消息" },
                        avatar = avatar,
                        excerpt = excerpt,
                        timeText = time,
                        isUnread = isUnread,
                        isAnnounce = isAnnounce,
                        pmid = pmid
                    )
                )
            }
        }
        return items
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
        val headerName = doc.selectFirst(".header h2")?.text()?.trim().orEmpty()
            .removePrefix("正在与")
            .removeSuffix("聊天中……")
            .removeSuffix("聊天中...")
            .removeSuffix("聊天中")
            .trim()
        val resolvedName = headerName.ifBlank { fallbackName.ifBlank { "用户 #$toUid" } }

        val form = doc.selectFirst("form#pmform, form[action*=\"ac=pm\"]")
        val rawAction = form?.attr("action")?.trim().orEmpty()
        val actionUrl = if (rawAction.isNotBlank()) AppConfig.resolveUrl(baseUrl, rawAction) else ""
        val formHash = form?.selectFirst("input[name=formhash]")?.attr("value").orEmpty()
            .ifBlank { extractFormHash(doc, html) }
        val noticeMessage = doc.selectFirst(".jump_c p, #messagetext p")?.text()?.trim().orEmpty()

        val messages = mutableListOf<PmMessageItem>()
        // Discuz X3.5 mobile PM bubbles: .msgbox .friend_msg / .self_msg
        val bubbleNodes = doc.select(".msgbox .friend_msg, .msgbox .self_msg")
        bubbleNodes.forEachIndexed { idx, el ->
            val isSelf = el.hasClass("self_msg")
            val rawAvt = el.selectFirst(".avat img, img")?.attr("src").orEmpty()
            val avatar = if (AppConfig.isDefaultNoAvatar(rawAvt)) "" else AppConfig.resolveUrl(baseUrl, rawAvt)
            val dialogEl = el.selectFirst(".dialog_t, .dialog_c") ?: el
            val bodyText = extractPmMultilineText(dialogEl)
            val timeText = el.selectFirst(".date")?.text()?.trim().orEmpty()
            if (bodyText.isNotBlank()) {
                messages.add(
                    PmMessageItem(
                        id = "spm_${page}_$idx",
                        authorUid = if (isSelf) currentUid else toUid,
                        authorName = if (isSelf) "我" else resolvedName,
                        authorAvatar = avatar,
                        message = bodyText,
                        timeText = timeText,
                        isSelf = isSelf
                    )
                )
            }
        }

        // Fallback if template uses ul#msglist > li or div.msgbox > div.cl
        if (messages.isEmpty()) {
            doc.select("ul#msglist > li, .msgbox > div.cl").forEachIndexed { idx, el ->
                val avaLink = el.selectFirst("a[href*=\"uid=\"]")
                val authorUid = avaLink?.attr("href")?.let { extractId(UID_REGEX, it) }.orEmpty()
                val isSelf = el.hasClass("self_msg") || el.hasClass("pmm") ||
                    (authorUid.isNotBlank() && authorUid == currentUid)
                val rawAvt = el.selectFirst("img")?.attr("src").orEmpty()
                val avatar = if (AppConfig.isDefaultNoAvatar(rawAvt)) "" else AppConfig.resolveUrl(baseUrl, rawAvt)
                val bodyText = extractPmMultilineText(el.selectFirst(".pmd, .dialog_t, .dialog_c") ?: el)
                val timeText = el.selectFirst(".date, .adate, .xg1")?.text()?.trim().orEmpty()
                if (bodyText.isNotBlank()) {
                    messages.add(
                        PmMessageItem(
                            id = "spm_fb_${page}_$idx",
                            authorUid = authorUid.ifBlank { if (isSelf) currentUid else toUid },
                            authorName = if (isSelf) "我" else resolvedName,
                            authorAvatar = avatar,
                            message = bodyText,
                            timeText = timeText,
                            isSelf = isSelf
                        )
                    )
                }
            }
        }

        val hasNext = doc.selectFirst(".pg a.nxt") != null
        val totalPages = parseTotalPages(doc, page, hasNext)
        return PmChatPage(
            toUid = toUid,
            toUsername = resolvedName,
            currentUid = currentUid,
            messages = messages,
            formHash = formHash,
            actionUrl = actionUrl,
            noticeMessage = noticeMessage,
            page = page,
            totalPages = totalPages,
            hasNext = hasNext
        )
    }

    fun parseFriendList(html: String, baseUrl: String): List<FriendUserItem> {
        val doc = Jsoup.parse(html, baseUrl)
        val result = mutableListOf<FriendUserItem>()
        val seen = mutableSetOf<String>()
        val candidates = doc.select(".imglist ul li, ul.buddy li, .friend_list li, .bodybox ul li, .threadlist ul li")
        for (li in candidates) {
            if (li.closest(".mobile-adv") != null || li.closest(".dhnv") != null || li.closest(".foot") != null) continue
            val link = li.selectFirst("a[href*=\"uid=\"]") ?: continue
            val uid = extractId(UID_REGEX, link.attr("href"))
            if (uid.isEmpty() || !seen.add(uid)) continue
            val rawAvatar = li.selectFirst("img")?.attr("src").orEmpty()
            val avatar = if (AppConfig.isDefaultNoAvatar(rawAvatar)) "" else AppConfig.resolveUrl(baseUrl, rawAvatar)
            val name = li.selectFirst("h4 a, .name, .mtit, strong")?.text()?.trim().orEmpty()
                .ifBlank { link.text().trim() }
            val subtitle = li.selectFirst(".mtime, .xg1, p, .mtxt")?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
            if (name.isNotBlank()) {
                result.add(
                    FriendUserItem(
                        uid = uid,
                        username = name,
                        avatar = avatar,
                        subtitle = subtitle.takeIf { it != name }.orEmpty()
                    )
                )
            }
        }
        return result
    }

    private fun extractPmMultilineText(el: Element): String {
        val clone = el.clone()
        clone.select("script, style, .date, .adate, .avat").remove()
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

    fun parseNewThreadMeta(html: String, fid: String): NewThreadFormMeta {
        val doc = Jsoup.parse(html)
        val jump = doc.selectFirst(".jump_c p")?.text()?.trim().orEmpty()
        val form = doc.getElementById("postform")
        if (form == null) {
            return NewThreadFormMeta(fid = fid, blockReason = jump.ifBlank { "当前用户组暂无在本版块发帖的权限" })
        }
        val fh = form.selectFirst("input[name=formhash]")?.attr("value").orEmpty()
        val postTime = form.selectFirst("input[name=posttime]")?.attr("value").orEmpty()
        val types = form.select("select[name=typeid] option").mapNotNull { opt ->
            val v = opt.attr("value").trim()
            val label = opt.text().trim()
            if (v.isNotBlank() && v != "0" && label.isNotBlank()) v to label else null
        }
        return NewThreadFormMeta(
            fid = fid,
            boardName = doc.selectFirst(".header h2")?.text()?.trim().orEmpty(),
            formHash = fh,
            postTime = postTime,
            typeOptions = types
        )
    }

    fun parseNativeLoginMeta(html: String, baseUrl: String): NativeLoginMeta {
        val doc = Jsoup.parse(html, baseUrl)
        val form = doc.getElementById("loginform")
        val action = form?.attr("action")?.takeIf { it.isNotBlank() }
            ?: "member.php?mod=logging&action=login&loginsubmit=yes&mobile=2"
        val fh = form?.selectFirst("input[name=formhash]")?.attr("value").orEmpty().ifBlank { extractFormHash(doc, html) }
        val loginHash = Regex("""loginhash=([A-Za-z0-9]+)""").find(action)?.groupValues?.getOrNull(1).orEmpty()
        val secMatch = Regex("""updateseccode\('([^']+)'""").find(html)
        val idHash = secMatch?.groupValues?.getOrNull(1).orEmpty()
        return NativeLoginMeta(
            formHash = fh,
            loginHash = loginHash,
            actionUrl = AppConfig.resolveUrl(baseUrl, action),
            seccodeIdHash = idHash
        )
    }
}
