package com.sxsy.nativeapp.data

import com.sxsy.nativeapp.core.AppConfig
import com.sxsy.nativeapp.core.AuthRequiredException
import com.sxsy.nativeapp.core.CookieStore
import com.sxsy.nativeapp.core.SettingsStore
import com.sxsy.nativeapp.core.ShieldChallengeCoordinator
import com.sxsy.nativeapp.core.ShieldDetector
import com.sxsy.nativeapp.core.SxsyHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.concurrent.TimeUnit

class AttachmentPayRequiredException(
    message: String = "该附件需要购买后才能下载，正在刷新状态"
) : IOException(message)

enum class CollectionTab(val key: String, val label: String, val path: String) {
    RECOMMEND("recommend", "推荐专辑", AppConfig.PATH_COLLECTION),
    ALL("all", "淘专辑广场", AppConfig.PATH_COLLECTION_ALL),
    MY("my", "我的专辑", AppConfig.PATH_COLLECTION_MY)
}

enum class CollectionPlazaOrder(val key: String, val label: String) {
    LATEST("", "最新"),
    THREADS("threadnum", "主题最多"),
    FOLLOWS("follownum", "订阅最多"),
    COMMENTS("commentnum", "评论最多")
}

enum class FeedViewTab(val key: String, val label: String, val path: String) {
    ALL("all", "随便看看", AppConfig.PATH_FEED_ALL),
    FRIENDS("we", "好友动态", AppConfig.PATH_FEED_WE),
    MINE("me", "我的动态", AppConfig.PATH_FEED_ME)
}

class SxsyRepository(
    private val http: SxsyHttpClient,
    private val settingsStore: SettingsStore,
    private val cookieStore: CookieStore,
    private val shieldCoordinator: ShieldChallengeCoordinator
) {
    private val cdataRegex = Regex("""<!\[CDATA\[([\s\S]*?)]]>""")
    private val favIdRegex = Regex("""favid=(\d+)""")
    private val searchIdRegex = Regex("""searchid=(\d+)""")
    private val uploadHashRegex = Regex("""hash\s*:\s*["']([a-fA-F0-9]{16,64})["']""")
    private val uploadUidRegex = Regex("""uid\s*:\s*["'](\d+)["']""")
    private val maxSizeRegex = Regex("""maxfilesize\s*:\s*["'](\d+)["']""")

    @Volatile private var cachedSmileys: List<SmileyCategory>? = null
    @Volatile private var cachedUploadCreds: UploadCredentials? = null

    private val noRedirectClient by lazy {
        http.apiClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    private val downloadClient by lazy {
        http.apiClient.newBuilder()
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    private val contentDispositionUtf8Regex = Regex("""filename\*\s*=\s*(?:UTF-8|utf-8)''([^;\r\n]+)""")
    private val contentDispositionBasicRegex = Regex("""filename\s*=\s*(?:"([^"]+)"|([^;\r\n]+))""", RegexOption.IGNORE_CASE)

    private fun baseUrl(): String = settingsStore.activeBaseUrl()

    suspend fun fetchHomePage(): HomePageData = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base${AppConfig.PATH_HOME}")
        SxsyHtmlParser.parseHomePage(html, base, settingsStore.filterAdBoards.value)
    }

    suspend fun fetchForumList(): List<ForumCategory> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base${AppConfig.PATH_FORUMLIST}")
        SxsyHtmlParser.parseForumList(html, base, settingsStore.filterAdBoards.value)
    }

    suspend fun fetchForumDisplay(
        fid: String,
        page: Int = 1,
        filterUrl: String = ""
    ): ThreadListPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = if (filterUrl.isNotBlank()) {
            appendOrReplaceQuery(filterUrl, "page", page.toString())
        } else {
            "$base/forum.php?mod=forumdisplay&fid=$fid&page=$page&mobile=2"
        }
        val html = executeGet(url)
        SxsyHtmlParser.parseForumDisplay(html, base, fid, page)
    }

    suspend fun fetchThreadDetail(
        tid: String,
        page: Int = 1,
        orderDesc: Boolean = false,
        onlyOpUid: String = "",
        bypassCache: Boolean = false
    ): ThreadDetailPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val extraOrder = if (orderDesc) "&ordertype=1" else ""
        val extraAuthor = if (onlyOpUid.isNotBlank()) "&authorid=$onlyOpUid" else ""
        val extraBust = if (bypassCache) "&_=${System.currentTimeMillis()}" else ""
        val html = executeGet(
            url = "$base/forum.php?mod=viewthread&tid=$tid&page=$page$extraOrder$extraAuthor&mobile=2$extraBust",
            bypassCache = bypassCache
        )
        SxsyHtmlParser.parseThreadDetail(html, base, tid, page, orderDesc = orderDesc, onlyOpUid = onlyOpUid)
    }

    suspend fun fetchThreadByFindPost(tid: String, targetPid: String): ThreadDetailPage =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val url = "$base/forum.php?mod=redirect&goto=findpost&pid=$targetPid&ptid=$tid&mobile=2"
            val request = Request.Builder().url(url).get().build()
            http.apiClient.newCall(request).execute().use { response ->
                val finalUrl = response.request.url.toString()
                val html = response.body?.string().orEmpty()
                checkCloudflare(response.code, response.header("cf-mitigated"), finalUrl, html)
                checkAuthResponse(finalUrl, html)
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: ${response.message}")
                }
                val resolvedPage = response.request.url.queryParameter("page")?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                SxsyHtmlParser.parseThreadDetail(html, base, tid, resolvedPage)
            }
        }

    suspend fun fetchCollections(
        tab: CollectionTab,
        page: Int = 1,
        plazaOrder: CollectionPlazaOrder = CollectionPlazaOrder.LATEST
    ): CollectionListPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val orderParam = if (tab == CollectionTab.ALL && plazaOrder.key.isNotBlank()) {
            "&order=${plazaOrder.key}"
        } else ""
        val pageParam = if (page > 1) "&page=$page" else ""
        val url = "$base${tab.path}$orderParam$pageParam"
        val html = executeGet(url)
        SxsyHtmlParser.parseCollections(html, base, page)
    }

    suspend fun fetchCollectionDetail(ctid: String, page: Int = 1): CollectionDetailPage =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val html = executeGet("$base/forum.php?mod=collection&action=view&ctid=$ctid&page=$page&mobile=2")
            SxsyHtmlParser.parseCollectionDetail(html, base, ctid, page)
        }

    /**
     * Native subscribe / unsubscribe (收藏/取消收藏淘专辑):
     * GET forum.php?mod=collection&action=follow&op=follow|unfo&ctid={ctid}&formhash={formhash}&mobile=2&inajax=1
     */
    suspend fun toggleCollectionFollow(
        ctid: String,
        formHash: String,
        currentlySubscribed: Boolean,
        customUrl: String = ""
    ): FavoriteResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val op = if (currentlySubscribed) "unfo" else "follow"
        val targetUrl = if (customUrl.isNotBlank() && customUrl.contains("action=follow")) {
            appendOrReplaceQuery(customUrl, "inajax", "1")
        } else {
            "$base/forum.php?mod=collection&action=follow&op=$op&ctid=$ctid&formhash=$formHash&mobile=2&inajax=1"
        }
        val req = Request.Builder()
            .url(targetUrl)
            .header("Referer", "$base/forum.php?mod=collection&action=view&ctid=$ctid&mobile=2")
            .header("X-Requested-With", "XMLHttpRequest")
            .get()
            .build()

        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            when {
                raw.contains("取消订阅") && (raw.contains("成功") || raw.contains("已取消")) ->
                    FavoriteResult(true, isFavorited = false, message = "已取消订阅该淘专辑")

                raw.contains("订阅成功") || raw.contains("follow_succeed") || msg.contains("订阅成功") ->
                    FavoriteResult(true, isFavorited = true, message = "已订阅该淘专辑，可在「我的专辑」查看")

                raw.contains("取消成功") || raw.contains("unfo_succeed") ->
                    FavoriteResult(true, isFavorited = false, message = "已取消订阅")

                raw.contains("已订阅") ->
                    FavoriteResult(true, isFavorited = true, message = "您已订阅该淘专辑")

                raw.contains("没有权限") || raw.contains("不能订阅自己") ->
                    FavoriteResult(false, isFavorited = currentlySubscribed, message = msg.ifBlank { "暂不可订阅" })

                else -> {
                    // Discuz X3.5 follow returns compact JS callback when ajax succeeds; re-check if no error
                    val targetState = !currentlySubscribed
                    if (msg.isBlank() || msg.contains("成功")) {
                        FavoriteResult(
                            true,
                            isFavorited = targetState,
                            message = if (targetState) "已订阅该淘专辑" else "已取消订阅"
                        )
                    } else {
                        FavoriteResult(false, isFavorited = currentlySubscribed, message = msg)
                    }
                }
            }
        }.getOrElse {
            FavoriteResult(false, isFavorited = currentlySubscribed, message = it.message ?: "订阅操作失败")
        }
    }

    suspend fun fetchCollectionComments(ctid: String): List<CollectionComment> =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val html = executeGet("$base/forum.php?mod=collection&action=view&op=comment&ctid=$ctid&mobile=2")
            SxsyHtmlParser.parseCollectionComments(html, base)
        }

    suspend fun submitCollectionComment(
        ctid: String,
        message: String,
        rateScore: Int,
        formHash: String
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = "$base/forum.php?mod=collection&action=comment&ctid=$ctid&mobile=2&inajax=1"
        val form = FormBody.Builder()
            .add("formhash", formHash)
            .add("message", message)
            .add("ratescore", rateScore.coerceIn(0, 5).toString())
            .add("submit", "true")
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Referer", "$base/forum.php?mod=collection&action=view&op=comment&ctid=$ctid&mobile=2")
            .header("X-Requested-With", "XMLHttpRequest")
            .post(form)
            .build()
        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("成功") || raw.contains("comment_succeed")
            ActionResult(ok, if (ok) "评价发表成功" else msg.ifBlank { "评价提交失败" })
        }.getOrElse { ActionResult(false, it.message ?: "评价失败") }
    }

    suspend fun fetchHotTags(): List<TagSummary> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base/misc.php?mod=tag&mobile=2")
        SxsyHtmlParser.parseHotTags(html)
    }

    suspend fun fetchTagThreads(
        tagId: String = "",
        tagName1: String = "",
        tagName2: String = "",
        page: Int = 1,
        newestFirst: Boolean = true,
        knownServerTotalPages: Int = 0,
        knownServerIsAscending: Boolean? = null,
        explicitServerPage: Int = 0
    ): TagDetailPage = withContext(Dispatchers.IO) {
        val base = baseUrl()

        suspend fun fetchRaw(serverPage: Int): TagDetailPage {
            val url = buildString {
                append("$base/misc.php?mod=tag&type=thread")
                if (tagId.isNotBlank() && tagName1.isBlank()) {
                    append("&id=$tagId")
                } else if (tagName1.isNotBlank()) {
                    append("&tagname1=${URLEncoder.encode(tagName1, "UTF-8")}")
                }
                if (tagName2.isNotBlank()) {
                    append("&tagname2=${URLEncoder.encode(tagName2, "UTF-8")}")
                }
                if (serverPage > 1) append("&page=$serverPage")
                append("&mobile=2")
            }
            val html = executeGet(url)
            return SxsyHtmlParser.parseTagDetail(html, base, tagId, tagName1, tagName2, serverPage)
        }

        fun detectAscending(threads: List<ThreadSummary>): Boolean {
            val numericTids = threads.mapNotNull { it.tid.toLongOrNull() }
            return numericTids.size >= 2 && numericTids.first() < numericTids.last()
        }

        val needProbe = knownServerTotalPages <= 0 || knownServerIsAscending == null || page <= 1 || explicitServerPage > 0
        if (needProbe) {
            val p1Raw = fetchRaw(1)
            val serverTotal = p1Raw.totalPages.coerceAtLeast(1)
            val serverAsc = knownServerIsAscending ?: detectAscending(p1Raw.threads)
            val needReverse = serverAsc == newestFirst
            if (serverTotal <= 1) {
                return@withContext p1Raw.copy(
                    threads = if (needReverse) p1Raw.threads.reversed() else p1Raw.threads,
                    page = 1,
                    totalPages = 1,
                    hasNext = false,
                    serverPage = 1,
                    newestFirst = newestFirst,
                    serverIsAscending = serverAsc
                )
            }
            if (explicitServerPage > 0) {
                val targetSp = explicitServerPage.coerceIn(1, serverTotal)
                val resolvedLogical = if (needReverse) {
                    (serverTotal - targetSp + 1).coerceIn(1, serverTotal)
                } else {
                    targetSp
                }
                val targetRaw = if (targetSp == 1) p1Raw else fetchRaw(targetSp)
                return@withContext targetRaw.copy(
                    tagName = targetRaw.tagName.ifBlank { p1Raw.tagName },
                    totalCountText = targetRaw.totalCountText.ifBlank { p1Raw.totalCountText },
                    threads = if (needReverse) targetRaw.threads.reversed() else targetRaw.threads,
                    page = resolvedLogical,
                    totalPages = serverTotal,
                    hasNext = resolvedLogical < serverTotal,
                    serverPage = targetSp,
                    newestFirst = newestFirst,
                    serverIsAscending = serverAsc
                )
            }
            val safeLogical = page.coerceIn(1, serverTotal)
            var targetSp = if (needReverse) {
                (serverTotal - safeLogical + 1).coerceIn(1, serverTotal)
            } else {
                safeLogical
            }
            var effectiveTotal = serverTotal
            var targetRaw = if (targetSp == 1) p1Raw else fetchRaw(targetSp)
            if (needReverse && safeLogical == 1 && targetRaw.threads.isEmpty() && targetSp > 1) {
                targetSp -= 1
                effectiveTotal = targetSp
                targetRaw = if (targetSp == 1) p1Raw else fetchRaw(targetSp)
            }
            return@withContext targetRaw.copy(
                tagName = targetRaw.tagName.ifBlank { p1Raw.tagName },
                totalCountText = targetRaw.totalCountText.ifBlank { p1Raw.totalCountText },
                threads = if (needReverse) targetRaw.threads.reversed() else targetRaw.threads,
                page = safeLogical,
                totalPages = effectiveTotal,
                hasNext = safeLogical < effectiveTotal,
                serverPage = targetSp,
                newestFirst = newestFirst,
                serverIsAscending = serverAsc
            )
        }

        val serverTotal = knownServerTotalPages.coerceAtLeast(1)
        val serverAsc = knownServerIsAscending ?: false
        val needReverse = serverAsc == newestFirst
        val safeLogical = page.coerceIn(1, serverTotal)
        val targetSp = if (needReverse) {
            (serverTotal - safeLogical + 1).coerceIn(1, serverTotal)
        } else {
            safeLogical
        }
        val targetRaw = fetchRaw(targetSp)
        targetRaw.copy(
            threads = if (needReverse) targetRaw.threads.reversed() else targetRaw.threads,
            page = safeLogical,
            totalPages = serverTotal,
            hasNext = safeLogical < serverTotal,
            serverPage = targetSp,
            newestFirst = newestFirst,
            serverIsAscending = serverAsc
        )
    }

    suspend fun fetchFeedHome(tab: FeedViewTab): List<FeedEventItem> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base${tab.path}")
        SxsyHtmlParser.parseFeedHome(html, base)
    }

    suspend fun fetchProfile(): UserProfile? = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base${AppConfig.PATH_PROFILE}")
        val mobileProfile = SxsyHtmlParser.parseProfile(html, base) ?: return@withContext null
        if (mobileProfile.uid.isBlank()) return@withContext mobileProfile
        val desktopInfo = runCatching {
            val pcHtml = executeGet("$base/home.php?mod=space&uid=${mobileProfile.uid}&do=profile&mobile=no")
            SxsyHtmlParser.parseUserProfileInfo(pcHtml, base)
        }.getOrNull()
        SxsyHtmlParser.mergeProfileWithInfo(mobileProfile, desktopInfo)
    }

    suspend fun fetchUserFavoritesPage(page: Int = 1): PagedThreadsResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = if (page > 1) "$base${AppConfig.PATH_FAVORITES}&page=$page" else "$base${AppConfig.PATH_FAVORITES}"
        val html = executeGet(url)
        SxsyHtmlParser.parsePagedThreads(html, base, page)
    }

    suspend fun fetchUserFavorites(page: Int = 1): List<ThreadSummary> =
        fetchUserFavoritesPage(page).items

    suspend fun fetchUserFavoriteForums(): List<FavoriteBoardItem> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base/home.php?mod=space&do=favorite&view=me&type=forum&mobile=2")
        SxsyHtmlParser.parseFavoriteForums(html, base)
    }

    suspend fun fetchUserThreadsPage(uid: String = "", page: Int = 1): PagedThreadsResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = buildString {
            append("$base/home.php?mod=space&do=thread&view=me&type=thread")
            if (uid.isNotBlank()) append("&uid=$uid")
            if (page > 1) append("&page=$page")
            append("&mobile=2")
        }
        val html = executeGet(url)
        SxsyHtmlParser.parsePagedThreads(html, base, page)
    }

    suspend fun fetchUserThreads(page: Int = 1): List<ThreadSummary> =
        fetchUserThreadsPage(page = page).items

    suspend fun fetchUserRepliesPage(uid: String = "", page: Int = 1): UserRepliesPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = buildString {
            append("$base/home.php?mod=space&do=thread&view=me&type=reply")
            if (uid.isNotBlank()) append("&uid=$uid")
            if (page > 1) append("&page=$page")
            append("&mobile=2")
        }
        val html = executeGet(url)
        SxsyHtmlParser.parseUserReplies(html, base, page)
    }

    suspend fun favoriteForum(fid: String, formHash: String): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = "$base/home.php?mod=spacecp&ac=favorite&type=forum&id=$fid&formhash=$formHash&mobile=2&inajax=1"
        val form = FormBody.Builder()
            .add("favoritesubmit", "true")
            .add("formhash", formHash)
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Referer", "$base/forum.php?mod=forumdisplay&fid=$fid&mobile=2")
            .header("X-Requested-With", "XMLHttpRequest")
            .post(form)
            .build()
        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            when {
                raw.contains("信息收藏成功") || msg.contains("收藏成功") ->
                    ActionResult(true, "已收藏该版块，可在「我的 -> 收藏 -> 版块」查看")
                raw.contains("已收藏") || msg.contains("已收藏") ->
                    ActionResult(true, "您已收藏过该版块")
                else -> ActionResult(false, msg.ifBlank { "收藏版块失败" })
            }
        }.getOrElse { ActionResult(false, it.message ?: "收藏失败") }
    }

    suspend fun performDailySignIn(formHash: String): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        runCatching {
            val effectiveHash = formHash.ifBlank {
                val signinHtml = executeGet("$base${AppConfig.PATH_SIGNIN}")
                if (signinHtml.contains("\"captcha\":1")) {
                    return@withContext ActionResult(false, "请输入图形验证码完成签到", requiresWebFallback = true)
                }
                Regex(""""formhash"\s*:\s*"([a-fA-F0-9]{6,16})"""").find(signinHtml)?.groupValues?.getOrNull(1)
                    ?: SxsyHtmlParser.extractFormHash(Jsoup.parse(signinHtml, base), signinHtml)
            }
            if (effectiveHash.isBlank()) {
                return@withContext ActionResult(false, "正在进入原生签到页面", requiresWebFallback = true)
            }

            val form = FormBody.Builder()
                .add("op", "signin")
                .add("formhash", effectiveHash)
                .build()
            val req = Request.Builder()
                .url("$base${AppConfig.PATH_SIGNIN_AJAX}")
                .header("Referer", "$base${AppConfig.PATH_SIGNIN}")
                .header("X-Requested-With", "XMLHttpRequest")
                .post(form)
                .build()

            http.apiClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty().trimStart('\uFEFF').trim()
                if (raw.startsWith("{")) {
                    val json = JSONObject(raw)
                    val code = json.optInt("code", -1)
                    val msg = json.optString("msg").ifBlank { json.optString("message") }
                    val credit = json.optJSONObject("data")?.optString("credit").orEmpty()
                    return@withContext when (code) {
                        0 -> ActionResult(true, if (credit.isNotBlank()) "签到成功！获得 $credit 金钱" else msg.ifBlank { "签到成功" })
                        2 -> ActionResult(true, msg.ifBlank { "今天已经签到过了" })
                        11 -> ActionResult(false, msg.ifBlank { "请输入图形验证码完成签到" }, requiresWebFallback = true)
                        else -> ActionResult(false, msg.ifBlank { "签到需要验证码，正在进入签到页" }, requiresWebFallback = true)
                    }
                }
                val clean = extractAjaxMessage(raw)
                val ok = clean.contains("签到成功") || clean.contains("已签到")
                ActionResult(ok, clean.ifBlank { "请前往签到页面" }, requiresWebFallback = !ok)
            }
        }.getOrElse {
            ActionResult(false, it.message ?: "签到请求失败", requiresWebFallback = true)
        }
    }

    suspend fun searchThreads(
        query: String,
        page: Int = 1,
        searchId: String = "",
        orderBy: String = "dateline"
    ): SearchPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        if (searchId.isNotBlank()) {
            val url = "$base/search.php?mod=forum&searchid=$searchId&orderby=$orderBy&ascdesc=desc&searchsubmit=yes&mobile=2&page=$page"
            val html = executeGet(url)
            return@withContext SxsyHtmlParser.parseSearchResults(html, base, query, page, orderBy, searchId)
        }

        val searchFormHtml = executeGet("$base${AppConfig.PATH_SEARCH}")
        val formHash = SxsyHtmlParser.extractFormHash(Jsoup.parse(searchFormHtml, base), searchFormHtml)
        val form = FormBody.Builder()
            .add("formhash", formHash)
            .add("srchtxt", query)
            .add("searchsubmit", "yes")
            .build()
        val req = Request.Builder()
            .url("$base${AppConfig.PATH_SEARCH}")
            .header("Referer", "$base${AppConfig.PATH_SEARCH}")
            .post(form)
            .build()

        http.apiClient.newCall(req).execute().use { resp ->
            val finalUrl = resp.request.url.toString()
            val html = resp.body?.string().orEmpty()
            checkAuthResponse(finalUrl, html)
            if (!resp.isSuccessful) {
                throw IOException("HTTP ${resp.code}: ${resp.message}")
            }
            val resolvedId = searchIdRegex.find(finalUrl)?.groupValues?.getOrNull(1).orEmpty()
            if (resolvedId.isNotBlank() && orderBy != "dateline") {
                val sortedHtml = executeGet(
                    "$base/search.php?mod=forum&searchid=$resolvedId&orderby=$orderBy&ascdesc=desc&searchsubmit=yes&mobile=2&page=1"
                )
                return@withContext SxsyHtmlParser.parseSearchResults(sortedHtml, base, query, 1, orderBy, resolvedId)
            }
            SxsyHtmlParser.parseSearchResults(html, base, query, 1, orderBy, resolvedId)
        }
    }

    suspend fun supportPost(
        tid: String,
        pid: String,
        formHash: String,
        support: Boolean = true
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val doAction = if (support) "support" else "against"
        val url = "$base/forum.php?mod=misc&action=postreview&do=$doAction&tid=$tid&pid=$pid&hash=$formHash&mobile=2&inajax=1"
        runCatching {
            val raw = executeGet(url)
            val msg = extractAjaxMessage(raw)
            when {
                raw.contains("不能对自己的回帖") -> ActionResult(false, "不能对自己的回帖投票")
                raw.contains("已经对此回帖投过票") -> ActionResult(false, "已经投过票了")
                raw.contains("没有权限") -> ActionResult(false, msg.ifBlank { "当前用户组暂无投票权限" })
                msg.contains("投票成功") || msg.contains("成功") || raw.contains("+1") ->
                    ActionResult(true, if (support) "支持成功" else "反对成功")
                else -> ActionResult(false, msg.ifBlank { "暂不可操作" })
            }
        }.getOrElse { ActionResult(false, it.message ?: "请求失败") }
    }

    suspend fun toggleFavoriteThread(
        tid: String,
        formHash: String,
        currentlyFavorited: Boolean = false
    ): FavoriteResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val referer = "$base/forum.php?mod=viewthread&tid=$tid&mobile=2"
        val url = "$base/home.php?mod=spacecp&ac=favorite&type=thread&id=$tid&mobile=2&inajax=1"
        val form = FormBody.Builder()
            .add("favoritesubmit", "true")
            .add("formhash", formHash)
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Referer", referer)
            .header("X-Requested-With", "XMLHttpRequest")
            .post(form)
            .build()

        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            when {
                raw.contains("信息收藏成功") || msg.contains("收藏成功") ->
                    FavoriteResult(true, isFavorited = true, message = "收藏成功")

                raw.contains("已收藏") || msg.contains("已收藏") || currentlyFavorited -> {
                    val favId = findFavoriteIdFromSpace(base, tid)
                    if (!favId.isNullOrBlank()) {
                        deleteFavoriteById(base, referer, favId, formHash)
                    } else {
                        FavoriteResult(false, isFavorited = true, message = "已收藏该主题")
                    }
                }

                else -> FavoriteResult(false, isFavorited = currentlyFavorited, message = msg.ifBlank { "收藏失败" })
            }
        }.getOrElse { FavoriteResult(false, isFavorited = currentlyFavorited, message = it.message ?: "收藏失败") }
    }

    private fun deleteFavoriteById(
        base: String,
        referer: String,
        favId: String,
        formHash: String
    ): FavoriteResult {
        val delUrl = "$base/home.php?mod=spacecp&ac=favorite&op=delete&favid=$favId&type=all&mobile=2&inajax=1"
        val delForm = FormBody.Builder()
            .add("deletesubmit", "true")
            .add("formhash", formHash)
            .build()
        val delReq = Request.Builder()
            .url(delUrl)
            .header("Referer", referer)
            .header("X-Requested-With", "XMLHttpRequest")
            .post(delForm)
            .build()
        val delRaw = http.apiClient.newCall(delReq).execute().use { it.body?.string().orEmpty() }
        return if (delRaw.contains("收藏删除成功") || delRaw.contains("删除成功")) {
            FavoriteResult(true, isFavorited = false, message = "已取消收藏")
        } else {
            FavoriteResult(false, isFavorited = true, message = extractAjaxMessage(delRaw).ifBlank { "取消收藏失败" })
        }
    }

    private fun findFavoriteIdFromSpace(base: String, tid: String): String? {
        return runCatching {
            val html = executeGet("$base${AppConfig.PATH_FAVORITES}")
            val doc = Jsoup.parse(html, base)
            for (li in doc.select("li")) {
                if (li.selectFirst("a[href*=\"tid=$tid\"]") != null) {
                    val delHref = li.selectFirst("a[href*=\"favid=\"]")?.attr("href").orEmpty()
                    val m = favIdRegex.find(delHref)
                    if (m != null) return@runCatching m.groupValues[1]
                }
            }
            null
        }.getOrNull()
    }

    suspend fun submitReply(
        fid: String,
        tid: String,
        message: String,
        formHash: String,
        quotePid: String? = null,
        page: Int = 1,
        attachedAids: List<String> = emptyList()
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val referer = "$base/forum.php?mod=viewthread&tid=$tid&page=$page&mobile=2"
        runCatching {
            val finalMessage = buildString {
                append(message.trim())
                attachedAids.forEach { aid ->
                    val tag = "[attachimg]$aid[/attachimg]"
                    if (!message.contains(tag) && !message.contains("[attach]$aid[/attach]")) {
                        if (isNotEmpty()) append("\n")
                        append(tag)
                    }
                }
            }
            val formBuilder = FormBody.Builder()
                .add("formhash", formHash)
                .add("replysubmit", "yes")
                .add("message", finalMessage)
            attachedAids.forEach { aid ->
                formBuilder.add("attachnew[$aid][description]", "")
            }

            if (!quotePid.isNullOrBlank()) {
                val quoteHtml = executeGet("$base/forum.php?mod=post&action=reply&fid=$fid&tid=$tid&repquote=$quotePid&page=$page&mobile=2")
                if (quoteHtml.contains("没有在本版块回复的权限")) {
                    return@withContext ActionResult(false, "当前用户组暂无在本版块回复的权限", requiresWebFallback = false)
                }
                val qDoc = Jsoup.parse(quoteHtml, base)
                qDoc.selectFirst("input[name=noticeauthor]")?.attr("value")?.let { formBuilder.add("noticeauthor", it) }
                qDoc.selectFirst("input[name=noticetrimstr]")?.attr("value")?.let { formBuilder.add("noticetrimstr", it) }
                qDoc.selectFirst("input[name=noticeauthormsg]")?.attr("value")?.let { formBuilder.add("noticeauthormsg", it) }
                qDoc.selectFirst("input[name=posttime]")?.attr("value")?.let { formBuilder.add("posttime", it) }
                formBuilder.add("reppid", quotePid)
            }

            val postUrl = "$base/forum.php?mod=post&action=reply&fid=$fid&tid=$tid&extra=&replysubmit=yes&mobile=2&inajax=1"
            val req = Request.Builder()
                .url(postUrl)
                .header("Referer", referer)
                .header("X-Requested-With", "XMLHttpRequest")
                .post(formBuilder.build())
                .build()

            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            when {
                raw.contains("回复发布成功") || raw.contains("replysucceed") || msg.contains("回复发布成功") || msg.contains("发表成功") ->
                    ActionResult(true, "回复发表成功")

                raw.contains("没有在本版块回复的权限") || raw.contains("没有权限") ->
                    ActionResult(false, msg.ifBlank { "当前用户组暂无回复权限" }, requiresWebFallback = false)

                raw.contains("验证") || raw.contains("seccode") ->
                    ActionResult(false, "站点触发回复验证码，请稍后重试或检查账号权限", requiresWebFallback = false)

                else ->
                    ActionResult(false, msg.ifBlank { "回复发表失败，请稍后重试" }, requiresWebFallback = false)
            }
        }.getOrElse { ActionResult(false, it.message ?: "回复失败", requiresWebFallback = false) }
    }

    suspend fun fetchSmileys(): List<SmileyCategory> = withContext(Dispatchers.IO) {
        cachedSmileys?.let { return@withContext it }
        val base = baseUrl()
        val parsed = runCatching {
            val req = Request.Builder().url("$base/data/cache/common_smilies_var.js").get().build()
            val js = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            parseSmiliesJs(js, base)
        }.getOrDefault(emptyList())
        val finalList = parsed.ifEmpty { defaultFallbackSmileys(base) }
        cachedSmileys = finalList
        finalList
    }

    private fun parseSmiliesJs(js: String, base: String): List<SmileyCategory> {
        if (js.isBlank()) return emptyList()
        val typeRegex = Regex("""smilies_type\['_(\d+)'\]\s*=\s*\['([^']+)',\s*'([^']+)'\]""")
        val typeMap = linkedMapOf<String, Pair<String, String>>()
        for (m in typeRegex.findAll(js)) {
            typeMap[m.groupValues[1]] = m.groupValues[2] to m.groupValues[3]
        }
        val groupRegex = Regex("""smilies_array\[(\d+)\]\[\d+\]\s*=\s*\[(.*?)];""", RegexOption.DOT_MATCHES_ALL)
        val entryRegex = Regex("""\['(\d+)',\s*'((?:\\'|[^'])+)',\s*'([^']+)'""")
        val itemsByType = linkedMapOf<String, MutableList<SmileyItem>>()
        for (gm in groupRegex.findAll(js)) {
            val tid = gm.groupValues[1]
            val dir = typeMap[tid]?.second ?: continue
            val list = itemsByType.getOrPut(tid) { mutableListOf() }
            for (em in entryRegex.findAll(gm.groupValues[2])) {
                val id = em.groupValues[1]
                val code = em.groupValues[2].replace("\\'", "'")
                val file = em.groupValues[3]
                list.add(
                    SmileyItem(
                        id = id,
                        code = code,
                        imageUrl = "$base/static/image/smiley/$dir/$file"
                    )
                )
            }
        }
        return typeMap.entries.mapNotNull { (tid, pair) ->
            val items = itemsByType[tid].orEmpty()
            if (items.isNotEmpty()) SmileyCategory(tid, pair.first, pair.second, items) else null
        }
    }

    private fun defaultFallbackSmileys(base: String): List<SmileyCategory> {
        val defaultPairs = listOf(
            ":)" to "smile.gif", ":(" to "sad.gif", ":D" to "biggrin.gif", ":'(" to "cry.gif",
            ":@" to "huffy.gif", ":o" to "shocked.gif", ":P" to "tongue.gif", ":$" to "shy.gif",
            ";P" to "titter.gif", ":L" to "sweat.gif", ":Q" to "mad.gif", ":lol" to "lol.gif",
            ":loveliness:" to "loveliness.gif", ":funk:" to "funk.gif", ":curse:" to "curse.gif",
            ":dizzy:" to "dizzy.gif", ":shutup:" to "shutup.gif", ":sleepy:" to "sleepy.gif",
            ":hug:" to "hug.gif", ":victory:" to "victory.gif", ":time:" to "time.gif",
            ":kiss:" to "kiss.gif", ":handshake" to "handshake.gif", ":call:" to "call.gif"
        )
        val cat1 = SmileyCategory(
            "1", "默认", "default",
            defaultPairs.mapIndexed { i, (c, f) -> SmileyItem("${i + 1}", c, "$base/static/image/smiley/default/$f") }
        )
        val cat2 = SmileyCategory(
            "2", "酷猴", "coolmonkey",
            (1..16).map { i ->
                val f = String.format("%02d.gif", i)
                SmileyItem("${24 + i}", "{:2_${24 + i}:}", "$base/static/image/smiley/coolmonkey/$f")
            }
        )
        val cat3 = SmileyCategory(
            "3", "呆呆男", "grapeman",
            (1..24).map { i ->
                val f = String.format("%02d.gif", i)
                SmileyItem("${40 + i}", "{:3_${40 + i}:}", "$base/static/image/smiley/grapeman/$f")
            }
        )
        return listOf(cat1, cat2, cat3)
    }

    suspend fun fetchUploadCredentials(fid: String, tid: String = ""): UploadCredentials? =
        withContext(Dispatchers.IO) {
            cachedUploadCreds?.let { return@withContext it }
            val base = baseUrl()
            val candidateUrls = buildList {
                if (fid.isNotBlank() && tid.isNotBlank()) {
                    add("$base/forum.php?mod=post&action=reply&fid=$fid&tid=$tid&mobile=2")
                }
                if (fid.isNotBlank()) {
                    add("$base/forum.php?mod=post&action=newthread&fid=$fid&mobile=2")
                }
                if (fid != "2") {
                    add("$base/forum.php?mod=post&action=newthread&fid=2&mobile=2")
                }
            }
            for (u in candidateUrls) {
                val html = runCatching { executeGet(u) }.getOrNull().orEmpty()
                val hash = uploadHashRegex.find(html)?.groupValues?.getOrNull(1).orEmpty()
                val uid = uploadUidRegex.find(html)?.groupValues?.getOrNull(1).orEmpty()
                if (hash.isNotBlank() && uid.isNotBlank()) {
                    val maxKb = maxSizeRegex.find(html)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 20480
                    val creds = UploadCredentials(uid = uid, hash = hash, maxFileSizeKb = maxKb)
                    cachedUploadCreds = creds
                    return@withContext creds
                }
            }
            null
        }

    suspend fun uploadPostImage(
        fid: String,
        tid: String,
        filename: String,
        mimeType: String,
        bytes: ByteArray
    ): UploadedImageResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val creds = fetchUploadCredentials(fid, tid)
            ?: return@withContext UploadedImageResult(false, message = "无法获取上传凭证，请确认当前用户组拥有传图权限")
        val fidPart = if (fid.isNotBlank()) "&fid=$fid" else ""
        val url = "$base/misc.php?mod=swfupload&operation=upload&type=image$fidPart&inajax=yes&infloat=yes&simple=2"
        val safeFilename = filename.ifBlank { "upload_${System.currentTimeMillis()}.jpg" }
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("uid", creds.uid)
            .addFormDataPart("hash", creds.hash)
            .addFormDataPart("Filedata", safeFilename, bytes.toRequestBody(mimeType.toMediaTypeOrNull()))
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Referer", "$base/forum.php?mod=post&action=reply&fid=$fid&tid=$tid&mobile=2")
            .header("X-Requested-With", "XMLHttpRequest")
            .post(body)
            .build()
        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty().trim() }
            val parts = raw.split('|')
            if (parts.size >= 4 && parts[0] == "DISCUZUPLOAD" && parts[2] == "0") {
                val aid = parts[3].trim()
                UploadedImageResult(
                    success = true,
                    aid = aid,
                    previewUrl = "$base/forum.php?mod=image&aid=$aid&preview=1&size=300x300",
                    message = "上传成功"
                )
            } else {
                val code = parts.getOrNull(2).orEmpty()
                val errText = when (code) {
                    "1", "4" -> "不支持此类图片扩展名"
                    "2", "3", "5", "11" -> "图片体积超过站点限制"
                    "6" -> "今日附件上传次数已达上限"
                    "7" -> "请选择有效的图片文件 (jpg/png/gif)"
                    "12" -> "文件名包含敏感词，请重命名后上传"
                    "13" -> "图片分辨率过高"
                    else -> extractAjaxMessage(raw).ifBlank { "图片上传失败 (code=$code)" }
                }
                UploadedImageResult(false, message = errText)
            }
        }.getOrElse { UploadedImageResult(false, message = it.message ?: "网络异常，上传失败") }
    }

    suspend fun deletePendingAttachment(aid: String, tid: String, formHash: String) =
        withContext(Dispatchers.IO) {
            if (aid.isBlank()) return@withContext
            val base = baseUrl()
            runCatching {
                val url = "$base/forum.php?mod=ajax&action=deleteattach&inajax=yes&aids[]=$aid&tid=$tid&pid=&formhash=$formHash"
                val req = Request.Builder().url(url).header("X-Requested-With", "XMLHttpRequest").get().build()
                http.apiClient.newCall(req).execute().close()
            }
        }

    suspend fun editPost(
        fid: String,
        tid: String,
        pid: String,
        newMessage: String,
        formHash: String,
        page: Int = 1
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = "$base/forum.php?mod=post&action=edit&extra=&editsubmit=yes&mobile=2&inajax=1"
        val form = FormBody.Builder()
            .add("formhash", formHash)
            .add("fid", fid)
            .add("tid", tid)
            .add("pid", pid)
            .add("page", page.toString())
            .add("editsubmit", "true")
            .add("message", newMessage)
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Referer", "$base/forum.php?mod=post&action=edit&fid=$fid&tid=$tid&pid=$pid&page=$page&mobile=2")
            .header("X-Requested-With", "XMLHttpRequest")
            .post(form)
            .build()
        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("编辑成功") || raw.contains("post_edit_succeed") || raw.contains("修改成功")
            ActionResult(ok, if (ok) "评论已修改" else msg.ifBlank { "修改失败或无编辑权限" })
        }.getOrElse { ActionResult(false, it.message ?: "编辑失败") }
    }

    suspend fun deletePost(
        fid: String,
        tid: String,
        pid: String,
        formHash: String,
        page: Int = 1
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = "$base/forum.php?mod=post&action=edit&extra=&editsubmit=yes&mobile=2&inajax=1"
        val form = FormBody.Builder()
            .add("formhash", formHash)
            .add("fid", fid)
            .add("tid", tid)
            .add("pid", pid)
            .add("page", page.toString())
            .add("editsubmit", "true")
            .add("delete", "1")
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Referer", "$base/forum.php?mod=post&action=edit&fid=$fid&tid=$tid&pid=$pid&page=$page&mobile=2")
            .header("X-Requested-With", "XMLHttpRequest")
            .post(form)
            .build()
        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("帖子删除成功") || raw.contains("删除成功") || raw.contains("post_edit_delete_succeed")
            ActionResult(ok, if (ok) "评论已删除" else msg.ifBlank { "删除失败或无删除权限" })
        }.getOrElse { ActionResult(false, it.message ?: "删除失败") }
    }

    suspend fun reportPost(
        tid: String,
        pid: String,
        reason: String,
        formHash: String
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = "$base/plugin.php?id=llx_mreport:report&inajax=1"
        val form = FormBody.Builder()
            .add("reportsubmit", "true")
            .add("tid", if (pid.isBlank()) tid else "0")
            .add("pid", pid.ifBlank { "0" })
            .add("formhash", formHash)
            .add("message", reason)
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Referer", "$base/forum.php?mod=viewthread&tid=$tid&mobile=2")
            .header("X-Requested-With", "XMLHttpRequest")
            .post(form)
            .build()
        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("成功") || raw.contains("感谢") || raw.contains("已提交")
            ActionResult(ok, if (ok) msg.ifBlank { "举报已提交" } else msg.ifBlank { "举报提交完成" })
        }.getOrElse { ActionResult(false, it.message ?: "举报失败") }
    }

    suspend fun fetchAttachPayPreview(att: ThreadAttachment, tid: String): AttachPayPreviewResult =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val threadReferer = "$base/forum.php?mod=viewthread&tid=$tid&mobile=2"
            val candidates = buildList {
                if (att.buyUrl.isNotBlank()) add(att.buyUrl)
                if (att.aid.isNotBlank()) {
                    add("$base/forum.php?mod=misc&action=attachpay&aid=${att.aid}&tid=$tid&mobile=2")
                    add("$base/forum.php?mod=misc&action=attachpay&aid=${att.aid}&tid=$tid")
                }
            }.distinct()

            if (candidates.isEmpty()) {
                return@withContext AttachPayPreviewResult.Failed("未获取到附件 ID 或购买链接，请刷新帖子后重试")
            }

            var lastError = ""
            for ((idx, url) in candidates.withIndex()) {
                val req = Request.Builder()
                    .url(url)
                    .header("Referer", threadReferer)
                    .header("Cache-Control", "no-cache")
                    .header("Pragma", "no-cache")
                    .get()
                    .build()

                val outcome = http.apiClient.newCall(req).execute().use { resp ->
                    val finalUrl = resp.request.url.toString()
                    val ct = resp.header("Content-Type").orEmpty().lowercase()
                    val cd = resp.header("Content-Disposition").orEmpty().lowercase()
                    val isDirectDownload = cd.contains("attachment") ||
                        finalUrl.contains("mod=attachment", ignoreCase = true) ||
                        finalUrl.contains("attachment.php", ignoreCase = true) ||
                        (ct.isNotBlank() && !ct.contains("html") && !ct.contains("xml") && !ct.contains("json") && !ct.contains("text/plain"))
                    if (resp.isSuccessful && isDirectDownload) {
                        return@use AttachPayPreviewResult.AlreadyUnlocked(
                            downloadUrl = finalUrl,
                            message = "该附件已解锁，正在准备下载..."
                        )
                    }
                    val html = resp.body?.string().orEmpty()
                    checkCloudflare(resp.code, resp.header("cf-mitigated"), finalUrl, html)
                    checkAuthResponse(finalUrl, html)
                    if (!resp.isSuccessful) {
                        return@use AttachPayPreviewResult.Failed("获取购买信息失败 (HTTP ${resp.code})")
                    }
                    SxsyHtmlParser.parseAttachPayPreviewResult(html, base, att.aid, tid, finalUrl)
                }

                when (outcome) {
                    is AttachPayPreviewResult.Ready,
                    is AttachPayPreviewResult.AlreadyUnlocked -> return@withContext outcome
                    is AttachPayPreviewResult.Failed -> {
                        lastError = outcome.message
                        val shouldTryFallback = idx < candidates.lastIndex && (
                            url.contains("mobile=2") ||
                                outcome.message.contains("模板") ||
                                outcome.message.contains("template", ignoreCase = true) ||
                                outcome.message.contains("未能获取")
                            )
                        if (!shouldTryFallback) return@withContext outcome
                    }
                }
            }
            AttachPayPreviewResult.Failed(lastError.ifBlank { "未能获取附件购买信息，请刷新帖子后重试" })
        }

    suspend fun purchaseAttachment(
        preview: AttachPayPreview,
        tid: String,
        fallbackFormHash: String = "",
        buyAll: Boolean = false
    ): AttachPurchaseResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val effectiveHash = preview.formHash.ifBlank { fallbackFormHash }
        if (effectiveHash.isBlank()) {
            return@withContext AttachPurchaseResult(false, "缺少表单校验值 (formhash)，请刷新帖子后重试")
        }
        val threadReferer = "$base/forum.php?mod=viewthread&tid=$tid&mobile=2"
        val postReferer = preview.refererUrl.ifBlank { threadReferer }
        val targetUrl = preview.actionUrl.ifBlank {
            "$base/forum.php?mod=misc&action=attachpay&tid=$tid"
        }

        val formBuilder = FormBody.Builder()
        val overriddenKeys = setOf("formhash", "referer", "aid", "paysubmit", "buyall")
        preview.hiddenFields.forEach { (k, v) ->
            if (k.lowercase() !in overriddenKeys) {
                formBuilder.add(k, v)
            }
        }
        formBuilder
            .add("formhash", effectiveHash)
            .add("referer", postReferer)
            .add("aid", preview.aid)
            .add("paysubmit", preview.hiddenFields["paysubmit"]?.ifBlank { "true" } ?: "true")
        if (buyAll) {
            formBuilder.add("buyall", preview.buyAllValue.ifBlank { "yes" })
        }

        val reqBuilder = Request.Builder()
            .url(targetUrl)
            .header("Referer", if (preview.aid.isNotBlank()) "$base/forum.php?mod=misc&action=attachpay&aid=${preview.aid}&tid=$tid&mobile=2" else threadReferer)
            .header("Origin", base)
            .header("Cache-Control", "no-cache")
            .post(formBuilder.build())
        if (targetUrl.contains("inajax=1", ignoreCase = true)) {
            reqBuilder.header("X-Requested-With", "XMLHttpRequest")
        }

        val (statusCode, isRedirect, locationHeader, cfMitigated, contentType, contentDisposition, finalUrl, rawBody) =
            noRedirectClient.newCall(reqBuilder.build()).execute().use { resp ->
                val ct = resp.header("Content-Type").orEmpty().lowercase()
                val cd = resp.header("Content-Disposition").orEmpty().lowercase()
                val isFileResp = cd.contains("attachment") ||
                    (ct.isNotBlank() && !ct.contains("html") && !ct.contains("xml") && !ct.contains("json") && !ct.contains("text/plain"))
                val bodyStr = if (!resp.isRedirect && !isFileResp) resp.body?.string().orEmpty() else ""
                PurchaseHttpSnapshot(
                    code = resp.code,
                    isRedirect = resp.isRedirect,
                    location = resp.header("Location").orEmpty(),
                    cfMitigated = resp.header("cf-mitigated"),
                    contentType = ct,
                    contentDisposition = cd,
                    finalUrl = resp.request.url.toString(),
                    body = bodyStr
                )
            }

        if (isRedirect && locationHeader.isNotBlank()) {
            val resolvedLoc = AppConfig.resolveUrl(base, locationHeader)
            return@withContext when {
                resolvedLoc.contains("mod=logging", ignoreCase = true) -> {
                    cookieStore.markSessionExpired()
                    throw AuthRequiredException()
                }
                resolvedLoc.contains("mod=attachment", ignoreCase = true) ||
                    resolvedLoc.contains("attachment.php", ignoreCase = true) ||
                    resolvedLoc.contains("autodl=1", ignoreCase = true) ->
                    AttachPurchaseResult(
                        success = true,
                        message = "附件购买成功",
                        directDownloadUrl = resolvedLoc
                    )
                resolvedLoc.contains("mod=viewthread", ignoreCase = true) ||
                    resolvedLoc.contains("goto=findpost", ignoreCase = true) ->
                    AttachPurchaseResult(
                        success = true,
                        message = "附件购买成功"
                    )
                else -> {
                    val followHtml = executeGet(resolvedLoc, bypassCache = true)
                    evaluateAttachPurchaseBody(followHtml, base)
                }
            }
        }

        val isFileResponse = contentDisposition.contains("attachment") ||
            (contentType.isNotBlank() && !contentType.contains("html") && !contentType.contains("xml") &&
                !contentType.contains("json") && !contentType.contains("text/plain"))
        if (statusCode in 200..299 && isFileResponse) {
            return@withContext AttachPurchaseResult(
                success = true,
                message = "附件购买成功",
                directDownloadUrl = finalUrl
            )
        }

        checkCloudflare(statusCode, cfMitigated, finalUrl, rawBody)
        checkAuthResponse(finalUrl, rawBody)
        if (statusCode !in 200..299) {
            return@withContext AttachPurchaseResult(false, "购买请求失败 (HTTP $statusCode)")
        }
        evaluateAttachPurchaseBody(rawBody, base)
    }

    private data class PurchaseHttpSnapshot(
        val code: Int,
        val isRedirect: Boolean,
        val location: String,
        val cfMitigated: String?,
        val contentType: String,
        val contentDisposition: String,
        val finalUrl: String,
        val body: String
    )

    private fun evaluateAttachPurchaseBody(raw: String, base: String): AttachPurchaseResult {
        val effective = cdataRegex.find(raw)?.groupValues?.getOrNull(1) ?: raw
        val doc = Jsoup.parse(effective, base)
        val directDl = SxsyHtmlParser.extractAttachmentRedirectUrl(effective, base)
        val msg = SxsyHtmlParser.extractNoticeMessage(doc).ifBlank { extractAjaxMessage(raw) }

        val alreadyBought = raw.contains("已购买") ||
            raw.contains("已经购买") ||
            raw.contains("无需购买") ||
            raw.contains("无需重复")
        val hasError = raw.contains("抱歉") ||
            raw.contains("失败") ||
            raw.contains("不足") ||
            raw.contains("没有权限") ||
            raw.contains("无法购买") ||
            raw.contains("来路不正确") ||
            raw.contains("验证串") ||
            raw.contains("errorhandle", ignoreCase = true) ||
            raw.contains("alert_error", ignoreCase = true) ||
            raw.contains("不存在")
        val hasSuccess = raw.contains("购买成功") ||
            raw.contains("attachment_buy") ||
            raw.contains("attachment_mobile_buy") ||
            raw.contains("attachment_buyall") ||
            raw.contains("succeedhandle", ignoreCase = true) ||
            raw.contains("alert_right", ignoreCase = true) ||
            raw.contains("现在将开始下载")

        return when {
            alreadyBought -> AttachPurchaseResult(
                success = true,
                message = msg.ifBlank { "该附件已购买" },
                alreadyPurchased = true,
                directDownloadUrl = directDl
            )
            (hasSuccess || directDl.isNotBlank()) && !hasError -> AttachPurchaseResult(
                success = true,
                message = msg.ifBlank { "附件购买成功" },
                directDownloadUrl = directDl
            )
            hasError -> AttachPurchaseResult(
                success = false,
                message = msg.ifBlank { "购买未完成，请检查金钱余额或权限" }
            )
            else -> AttachPurchaseResult(
                success = false,
                message = msg.ifBlank { "正在核对购买结果..." },
                needsVerify = true
            )
        }
    }

    suspend fun purchaseThread(tid: String, formHash: String): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val referer = "$base/forum.php?mod=viewthread&tid=$tid&mobile=2"
        val url = "$base/forum.php?mod=misc&action=pay&paysubmit=yes&infloat=yes&mobile=2&inajax=1"
        val form = FormBody.Builder()
            .add("formhash", formHash)
            .add("referer", referer)
            .add("tid", tid)
            .add("paysubmit", "true")
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Referer", referer)
            .header("X-Requested-With", "XMLHttpRequest")
            .post(form)
            .build()
        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("购买成功") || raw.contains("succeed") || raw.contains("主题购买成功")
            ActionResult(ok, if (ok) msg.ifBlank { "主题购买成功" } else msg.ifBlank { "主题购买失败，请检查金钱余额" })
        }.getOrElse { ActionResult(false, it.message ?: "购买请求失败") }
    }

    private fun executeGet(url: String, bypassCache: Boolean = false): String {
        val request = Request.Builder()
            .url(url)
            .apply {
                if (bypassCache) {
                    header("Cache-Control", "no-cache")
                    header("Pragma", "no-cache")
                }
            }
            .get()
            .build()
        http.apiClient.newCall(request).execute().use { response ->
            val finalUrl = response.request.url.toString()
            val html = response.body?.string().orEmpty()
            checkCloudflare(response.code, response.header("cf-mitigated"), finalUrl, html)
            checkAuthResponse(finalUrl, html)
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            return html
        }
    }

    private fun checkCloudflare(code: Int, cfMitigated: String?, url: String, html: String) {
        val reason = ShieldDetector.detectShieldReason(
            statusCode = code,
            cfMitigated = cfMitigated,
            contentType = "text/html",
            bodySample = html.take(65536)
        )
        if (reason != null) {
            shieldCoordinator.notifyChallenge(url, reason)
            throw com.sxsy.nativeapp.core.CloudflareChallengeException(
                challengeUrl = url,
                message = "触发安全验证（$reason），需要通过验证通道完成一次放行"
            )
        }
    }

    suspend fun fetchUserSpace(uid: String, fallbackName: String = "", page: Int = 1): UserSpacePage =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val threadsHtml = executeGet("$base/home.php?mod=space&uid=$uid&do=thread&view=me&type=thread&page=$page&mobile=2")
            val basePage = SxsyHtmlParser.parseUserSpaceThreads(threadsHtml, base, uid, fallbackName, page)
            if (page == 1) {
                val info = runCatching {
                    val profileUrl = if (basePage.isSelf) {
                        "$base/home.php?mod=space&uid=$uid&do=profile&mobile=no"
                    } else {
                        "$base/home.php?mod=space&uid=$uid&do=profile&mobile=2"
                    }
                    val pHtml = executeGet(profileUrl)
                    SxsyHtmlParser.parseUserProfileInfo(pHtml, base)
                }.getOrNull()
                if (info != null) {
                    return@withContext basePage.copy(
                        username = info.username.ifBlank { basePage.username },
                        avatar = info.avatar.ifBlank { basePage.avatar },
                        profileHint = info.hint,
                        userGroup = info.userGroup,
                        upgradeTip = info.upgradeTip,
                        threadCount = info.threadCount,
                        replyCount = info.replyCount,
                        friendCount = info.friendCount,
                        regDate = info.regDate,
                        lastVisit = info.lastVisit,
                        onlineStatus = info.onlineStatus,
                        isFriend = info.isFriend,
                        formHash = info.formHash.ifBlank { basePage.formHash },
                        credits = info.credits
                    )
                }
            }
            basePage
        }

    suspend fun fetchUserSpaceReplies(uid: String, page: Int = 1): UserRepliesPage =
        fetchUserRepliesPage(uid = uid, page = page)

    suspend fun fetchCollectionFollowers(ctid: String): List<CollectionFollower> =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val html = executeGet("$base/forum.php?mod=collection&action=view&op=followers&ctid=$ctid&mobile=2")
            SxsyHtmlParser.parseCollectionFollowers(html, base)
        }

    suspend fun fetchAddToCollectionMeta(tid: String): AddToCollectionMeta =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val html = executeGet("$base/forum.php?mod=collection&action=edit&op=addthread&tid=$tid&mobile=2")
            SxsyHtmlParser.parseAddToCollectionMeta(html)
        }

    suspend fun addThreadToCollection(
        tid: String,
        ctid: String,
        reason: String,
        formHash: String
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = "$base/forum.php?mod=collection&action=edit&op=addthread&mobile=2&inajax=1"
        val form = FormBody.Builder()
            .add("formhash", formHash)
            .add("ctid", ctid)
            .add("tids[]", tid)
            .add("reason", reason)
            .add("addthread", "1")
            .add("submitcollection", "1")
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Referer", "$base/forum.php?mod=viewthread&tid=$tid&mobile=2")
            .header("X-Requested-With", "XMLHttpRequest")
            .post(form)
            .build()
        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("成功") || raw.contains("succeed")
            ActionResult(ok, if (ok) msg.ifBlank { "已成功加入淘专辑" } else msg.ifBlank { "加入淘专辑失败" })
        }.getOrElse { ActionResult(false, it.message ?: "请求失败") }
    }

    suspend fun createCollection(
        title: String,
        desc: String,
        tags: String
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        runCatching {
            val formHtml = executeGet("$base/forum.php?mod=collection&action=edit&mobile=2")
            val fh = SxsyHtmlParser.extractFormHash(Jsoup.parse(formHtml, base), formHtml)
            val form = FormBody.Builder()
                .add("submitcollection", "1")
                .add("op", "")
                .add("ctid", "0")
                .add("formhash", fh)
                .add("collectionsubmit", "submit")
                .add("title", title)
                .add("desc", desc)
                .add("keyword", tags)
                .build()
            val req = Request.Builder()
                .url("$base/forum.php?mod=collection&action=edit&mobile=2&inajax=1")
                .header("Referer", "$base/forum.php?mod=collection&action=edit&mobile=2")
                .header("X-Requested-With", "XMLHttpRequest")
                .post(form)
                .build()
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("成功") || raw.contains("succeed") || raw.contains("ctid=")
            ActionResult(ok, if (ok) "淘专辑创建成功" else msg.ifBlank { "创建淘专辑失败" })
        }.getOrElse { ActionResult(false, it.message ?: "创建失败") }
    }

    suspend fun fetchSignInDetail(): SignInDetailPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base${AppConfig.PATH_SIGNIN}")
        SxsyHtmlParser.parseSignInDetail(html, base)
    }

    suspend fun performDailySignInWithCaptcha(formHash: String, captchaCode: String = ""): ActionResult =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            runCatching {
                val form = FormBody.Builder()
                    .add("op", "signin")
                    .add("formhash", formHash)
                    .apply { if (captchaCode.isNotBlank()) add("seccode", captchaCode) }
                    .build()
                val req = Request.Builder()
                    .url("$base${AppConfig.PATH_SIGNIN_AJAX}")
                    .header("Referer", "$base${AppConfig.PATH_SIGNIN}")
                    .header("X-Requested-With", "XMLHttpRequest")
                    .post(form)
                    .build()
                http.apiClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty().trimStart('\uFEFF').trim()
                    if (raw.startsWith("{")) {
                        val json = JSONObject(raw)
                        val code = json.optInt("code", -1)
                        val msg = json.optString("msg").ifBlank { json.optString("message") }
                        val credit = json.optJSONObject("data")?.optString("credit").orEmpty()
                        return@withContext when (code) {
                            0 -> ActionResult(true, if (credit.isNotBlank()) "签到成功！获得 $credit 金钱" else msg.ifBlank { "签到成功" })
                            2 -> ActionResult(true, msg.ifBlank { "今天已经签到过了" })
                            11 -> ActionResult(false, msg.ifBlank { "图形验证码错误，请点击图片刷新后重试" })
                            else -> ActionResult(false, msg.ifBlank { "签到失败 (code=$code)" })
                        }
                    }
                    val clean = extractAjaxMessage(raw)
                    ActionResult(clean.contains("成功") || clean.contains("已签到"), clean.ifBlank { "签到请求完成" })
                }
            }.getOrElse { ActionResult(false, it.message ?: "签到请求失败") }
        }

    suspend fun fetchTasks(item: String = "new"): List<ForumTaskItem> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base/home.php?mod=task&item=$item&mobile=2")
        SxsyHtmlParser.parseTasks(html, base)
    }

    suspend fun executeTaskAction(actionUrl: String): ActionResult = withContext(Dispatchers.IO) {
        runCatching {
            val html = executeGet(actionUrl)
            val msg = Jsoup.parse(html).selectFirst(".jump_c p, .jump_c")?.text()?.trim().orEmpty()
            val ok = msg.contains("成功") || msg.contains("申请") || msg.contains("领取")
            ActionResult(ok, msg.ifBlank { "任务操作已完成" })
        }.getOrElse { ActionResult(false, it.message ?: "任务操作失败") }
    }

    suspend fun fetchCreditLogs(incomeFilter: String = ""): List<CreditLogItem> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val param = if (incomeFilter.isNotBlank()) "&income=$incomeFilter" else ""
        val html = executeGet("$base/home.php?mod=spacecp&ac=credit&op=log$param&mobile=2")
        SxsyHtmlParser.parseCreditLogs(html)
    }

    suspend fun fetchAnnouncements(): List<AnnouncementDetailItem> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base/forum.php?mod=announcement&mobile=2")
        SxsyHtmlParser.parseAnnouncements(html)
    }

    suspend fun fetchNotices(): List<NoticeItem> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base${AppConfig.PATH_NOTICE}")
        SxsyHtmlParser.parseNotices(html)
    }

    /**
     * Read-only desktop header check for exact unread PM/notice counts without clearing unread flags.
     */
    suspend fun fetchMessageUnreadCounts(uid: String = ""): MessageUnreadCounts = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val uidPart = if (uid.isNotBlank()) "&uid=$uid" else ""
        val html = executeGet("$base/home.php?mod=space${uidPart}&do=profile&mobile=no")
        SxsyHtmlParser.parseUnreadCounts(html)
    }

    suspend fun fetchPmList(filter: String = "privatepm"): List<PmThreadItem> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = if (filter == "announcepm") {
            "$base/home.php?mod=space&do=pm&filter=announcepm&mobile=2"
        } else {
            "$base${AppConfig.PATH_PM}"
        }
        val html = executeGet(url)
        SxsyHtmlParser.parsePmList(html, base, isAnnounce = filter == "announcepm")
    }

    suspend fun fetchPmChat(
        toUid: String,
        fallbackName: String = "",
        page: Int = 1
    ): PmChatPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val pagePart = if (page > 1) "&page=$page" else ""
        val html = executeGet("$base/home.php?mod=space&do=pm&subop=view&touid=$toUid$pagePart&mobile=2")
        SxsyHtmlParser.parsePmChat(html, base, toUid, fallbackName, page)
    }

    suspend fun sendPm(
        toUid: String,
        toUsername: String = "",
        message: String,
        formHash: String = "",
        actionUrl: String = ""
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val trimmed = message.trim()
        if (trimmed.isEmpty()) {
            return@withContext ActionResult(false, "不能发送空消息")
        }
        runCatching {
            val isByUid = toUid.isNotBlank()
            var resolvedFh = formHash
            var resolvedAction = actionUrl

            if (!isByUid) {
                val preHtml = executeGet("$base/home.php?mod=spacecp&ac=pm&mobile=2")
                val preDoc = Jsoup.parse(preHtml, base)
                val preForm = preDoc.selectFirst("form#pmform, form[action*=\"ac=pm\"]")
                if (preForm == null) {
                    val jumpMsg = preDoc.selectFirst(".jump_c p, #messagetext p")?.text()?.trim().orEmpty()
                    return@withContext ActionResult(false, jumpMsg.ifBlank { "当前用户组暂不可发送短消息" })
                }
                resolvedFh = preForm.selectFirst("input[name=formhash]")?.attr("value").orEmpty()
                    .ifBlank { SxsyHtmlParser.extractFormHash(preDoc, preHtml) }
                val rawAct = preForm.attr("action").trim()
                if (rawAct.isNotBlank()) resolvedAction = AppConfig.resolveUrl(base, rawAct)
            } else if (resolvedFh.isBlank() || resolvedAction.isBlank()) {
                val chat = runCatching { fetchPmChat(toUid, toUsername) }.getOrNull()
                if (chat != null) {
                    if (resolvedFh.isBlank()) resolvedFh = chat.formHash
                    if (resolvedAction.isBlank()) resolvedAction = chat.actionUrl
                }
            }

            if (resolvedFh.isBlank()) {
                return@withContext ActionResult(false, "未获取到校验参数，请稍后重试")
            }

            val basePostUrl = resolvedAction.ifBlank {
                if (isByUid) {
                    "$base/home.php?mod=spacecp&ac=pm&op=send&pmid=0&daterange=0&pmsubmit=yes&mobile=2"
                } else {
                    "$base/home.php?mod=spacecp&ac=pm&op=send&touid=0&pmid=0&pmsubmit=yes&mobile=2"
                }
            }
            val postUrl = appendOrReplaceQuery(appendOrReplaceQuery(basePostUrl, "mobile", "2"), "inajax", "1")
            val referer = if (isByUid) {
                "$base/home.php?mod=space&do=pm&subop=view&touid=$toUid&mobile=2"
            } else {
                "$base/home.php?mod=spacecp&ac=pm&mobile=2"
            }

            val formBuilder = FormBody.Builder()
                .add("formhash", resolvedFh)
                .add("pmsubmit", "true")
                .add("message", trimmed)

            if (isByUid) {
                formBuilder.add("touid", toUid)
            } else {
                formBuilder.add("username", toUsername.trim())
            }

            val req = Request.Builder()
                .url(postUrl)
                .header("Referer", referer)
                .header("X-Requested-With", "XMLHttpRequest")
                .post(formBuilder.build())
                .build()
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            when {
                raw.contains("操作成功") || raw.contains("发送成功") || raw.contains("pm_send_succeed") ->
                    ActionResult(true, "私信发送成功")

                raw.contains("没有权限") || raw.contains("抱歉") ->
                    ActionResult(false, msg.ifBlank { "当前用户组暂无发送私信权限" })

                raw.contains("太快") ->
                    ActionResult(false, "两次发送短消息太快，请稍候再发送")

                raw.contains("不能给自己发短消息") ->
                    ActionResult(false, "不能给自己发短消息")

                else ->
                    ActionResult(false, msg.ifBlank { "私信发送失败，请稍后重试" })
            }
        }.getOrElse {
            if (it is com.sxsy.nativeapp.core.CloudflareChallengeException) throw it
            ActionResult(false, it.message ?: "私信发送失败")
        }
    }

    suspend fun fetchFriends(view: String = ""): List<FriendUserItem> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val viewParam = if (view.isNotBlank()) "&view=$view" else ""
        val html = executeGet("$base/home.php?mod=space&do=friend$viewParam&mobile=2")
        SxsyHtmlParser.parseFriendList(html, base)
    }

    suspend fun addFriend(
        uid: String,
        note: String = "",
        gid: String = "0",
        formHash: String = ""
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        runCatching {
            val preUrl = "$base/home.php?mod=spacecp&ac=friend&op=add&uid=$uid&mobile=2"
            val preHtml = executeGet(preUrl)
            val preDoc = Jsoup.parse(preHtml, base)
            val preForm = preDoc.selectFirst("form[action*=\"ac=friend\"], form#addform_$uid")
            if (preForm == null) {
                val msg = preDoc.selectFirst(".jump_c p, #messagetext p")?.text()?.trim().orEmpty()
                val ok = msg.contains("已成为好友") || msg.contains("已发送") || msg.contains("成功")
                return@withContext ActionResult(ok, msg.ifBlank { "暂不可添加该用户为好友" })
            }
            val fh = preForm.selectFirst("input[name=formhash]")?.attr("value").orEmpty()
                .ifBlank { formHash }
                .ifBlank { SxsyHtmlParser.extractFormHash(preDoc, preHtml) }
            val form = FormBody.Builder()
                .add("referer", "$base/home.php?mod=space&uid=$uid&mobile=2")
                .add("addsubmit", "true")
                .add("addsubmit_btn", "true")
                .add("formhash", fh)
                .add("gid", gid.ifBlank { "0" })
                .apply { if (note.isNotBlank()) add("note", note.trim().take(10)) }
                .build()
            val req = Request.Builder()
                .url("$base/home.php?mod=spacecp&ac=friend&op=add&uid=$uid&mobile=2&inajax=1")
                .header("Referer", preUrl)
                .header("X-Requested-With", "XMLHttpRequest")
                .post(form)
                .build()
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("成功") || raw.contains("等待") || raw.contains("已发送") || raw.contains("成为好友")
            ActionResult(ok, if (ok) msg.ifBlank { "好友请求已发送" } else msg.ifBlank { "添加好友失败" })
        }.getOrElse {
            if (it is com.sxsy.nativeapp.core.CloudflareChallengeException) throw it
            ActionResult(false, it.message ?: "添加好友失败")
        }
    }

    suspend fun removeFriend(uid: String, formHash: String = ""): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        runCatching {
            val fh = formHash.ifBlank {
                val preHtml = executeGet("$base/home.php?mod=space&do=friend&mobile=2")
                SxsyHtmlParser.extractFormHash(Jsoup.parse(preHtml, base), preHtml)
            }
            val form = FormBody.Builder()
                .add("friendsubmit", "true")
                .add("formhash", fh)
                .build()
            val req = Request.Builder()
                .url("$base/home.php?mod=spacecp&ac=friend&op=ignore&uid=$uid&confirm=1&mobile=2&inajax=1")
                .header("Referer", "$base/home.php?mod=space&do=friend&mobile=2")
                .header("X-Requested-With", "XMLHttpRequest")
                .post(form)
                .build()
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("成功") || raw.contains("删除") || raw.contains("解除")
            ActionResult(ok, if (ok) "已解除好友关系" else msg.ifBlank { "解除好友失败" })
        }.getOrElse {
            if (it is com.sxsy.nativeapp.core.CloudflareChallengeException) throw it
            ActionResult(false, it.message ?: "解除好友失败")
        }
    }

    suspend fun fetchNewThreadMeta(fid: String): NewThreadFormMeta = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base/forum.php?mod=post&action=newthread&fid=$fid&mobile=2")
        SxsyHtmlParser.parseNewThreadMeta(html, fid)
    }

    suspend fun submitNewThread(
        fid: String,
        subject: String,
        message: String,
        tags: String,
        typeId: String,
        formHash: String,
        postTime: String,
        attachedAids: List<String> = emptyList()
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = "$base/forum.php?mod=post&action=newthread&fid=$fid&extra=&topicsubmit=yes&mobile=2&inajax=1"
        val finalMessage = buildString {
            append(message.trim())
            attachedAids.forEach { aid ->
                val tag = "[attachimg]$aid[/attachimg]"
                if (!message.contains(tag) && !message.contains("[attach]$aid[/attach]")) {
                    if (isNotEmpty()) append("\n")
                    append(tag)
                }
            }
        }
        val form = FormBody.Builder()
            .add("formhash", formHash)
            .add("posttime", postTime)
            .add("topicsubmit", "yes")
            .add("subject", subject)
            .add("message", finalMessage)
            .apply {
                if (typeId.isNotBlank()) add("typeid", typeId)
                if (tags.isNotBlank()) add("tags", tags)
                attachedAids.forEach { aid -> add("attachnew[$aid][description]", "") }
            }
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Referer", "$base/forum.php?mod=post&action=newthread&fid=$fid&mobile=2")
            .header("X-Requested-With", "XMLHttpRequest")
            .post(form)
            .build()
        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("发布成功") || raw.contains("newthread_succeed") || raw.contains("tid=")
            ActionResult(ok, if (ok) "新主题发布成功" else msg.ifBlank { "发帖失败，请检查标题/标签/用户组权限" })
        }.getOrElse { ActionResult(false, it.message ?: "发帖请求失败") }
    }

    suspend fun fetchNativeLoginMeta(): NativeLoginMeta = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val loginReq = Request.Builder().url("$base${AppConfig.PATH_LOGIN}").get().build()
        val loginHtml = http.apiClient.newCall(loginReq).execute().use { resp ->
            val html = resp.body?.string().orEmpty()
            checkCloudflare(resp.code, resp.header("cf-mitigated"), resp.request.url.toString(), html)
            html
        }
        val meta = SxsyHtmlParser.parseNativeLoginMeta(loginHtml, base)
        if (meta.seccodeIdHash.isNotBlank()) {
            val imgUrl = fetchSeccodeImageUrl(base, meta.seccodeIdHash)
            meta.copy(seccodeImageUrl = imgUrl)
        } else {
            meta
        }
    }

    suspend fun refreshLoginSeccode(idHash: String): String = withContext(Dispatchers.IO) {
        fetchSeccodeImageUrl(baseUrl(), idHash)
    }

    private fun fetchSeccodeImageUrl(base: String, idHash: String): String {
        val updateUrl = "$base/misc.php?mod=seccode&action=update&mobile=2&idhash=$idHash&${Math.random()}&modid=member::logging"
        val req = Request.Builder()
            .url(updateUrl)
            .header("Referer", "$base${AppConfig.PATH_LOGIN}")
            .get()
            .build()
        return runCatching {
            val js = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val m = Regex("""src="(misc\.php\?mod=seccode[^"]+)"""").find(js)
                ?: Regex("""(misc\.php\?mod=seccode&update=\d+&idhash=[A-Za-z0-9_]+)""").find(js)
            val rel = m?.groupValues?.getOrNull(1).orEmpty().replace("&amp;", "&")
            if (rel.isNotBlank()) AppConfig.resolveUrl(base, rel) else ""
        }.getOrDefault("")
    }

    suspend fun submitNativeLogin(
        meta: NativeLoginMeta,
        loginField: String,
        username: String,
        password: String,
        seccode: String,
        questionId: String = "0",
        answer: String = ""
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val form = FormBody.Builder()
            .add("formhash", meta.formHash)
            .add("referer", "$base/index.php")
            .add("fastloginfield", loginField)
            .add("username", username)
            .add("password", password)
            .add("cookietime", "2592000")
            .add("questionid", questionId)
            .add("answer", answer)
            .add("submit", "true")
            .apply {
                if (meta.seccodeIdHash.isNotBlank()) {
                    add("seccodehash", meta.seccodeIdHash)
                    add("seccodemodid", "member::logging")
                    add("seccodeverify", seccode)
                }
            }
            .build()
        val req = Request.Builder()
            .url(meta.actionUrl)
            .header("Referer", "$base${AppConfig.PATH_LOGIN}")
            .post(form)
            .build()
        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { resp ->
                val html = resp.body?.string().orEmpty()
                checkCloudflare(resp.code, resp.header("cf-mitigated"), resp.request.url.toString(), html)
                html
            }
            if (cookieStore.isLoggedIn.value) {
                ActionResult(true, "登录成功")
            } else {
                val errMsg = Jsoup.parse(raw).selectFirst(".jump_c p, .alert_error, .jump_c")?.text()?.trim().orEmpty()
                ActionResult(false, errMsg.ifBlank { "登录失败，请核对账号、密码与验证码" })
            }
        }.getOrElse {
            if (it is com.sxsy.nativeapp.core.CloudflareChallengeException) throw it
            ActionResult(false, it.message ?: "登录请求失败")
        }
    }

    suspend fun downloadAttachment(
        url: String,
        fallbackName: String,
        tid: String = "",
        saveBinary: suspend (filename: String, mimeType: String, body: ResponseBody) -> Boolean
    ): AttachmentDownloadOutcome = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val referer = if (tid.isNotBlank()) "$base/forum.php?mod=viewthread&tid=$tid&mobile=2" else "$base/"
        var currentUrl = AppConfig.resolveUrl(base, url)

        repeat(3) { hop ->
            val req = Request.Builder()
                .url(currentUrl)
                .header("Referer", referer)
                .header("Cache-Control", "no-cache")
                .get()
                .build()

            downloadClient.newCall(req).execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                val rawCt = resp.header("Content-Type").orEmpty()
                val ctLower = rawCt.lowercase()
                val cd = resp.header("Content-Disposition").orEmpty()
                val isAttachmentDisp = cd.contains("attachment", ignoreCase = true)
                val looksHtmlOrXml = !isAttachmentDisp && (
                    ctLower.contains("text/html") ||
                        ctLower.contains("application/xhtml+xml") ||
                        ctLower.contains("text/xml") ||
                        ctLower.contains("application/xml")
                    )

                if (!resp.isSuccessful) {
                    val errBody = if (resp.code == 403 || resp.code == 503 || ctLower.contains("html")) {
                        runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                    } else ""
                    checkCloudflare(resp.code, resp.header("cf-mitigated"), finalUrl, errBody)
                    checkAuthResponse(finalUrl, errBody)
                    throw IOException("下载失败 HTTP ${resp.code}")
                }

                if (looksHtmlOrXml) {
                    val html = resp.body?.string().orEmpty()
                    checkCloudflare(resp.code, resp.header("cf-mitigated"), finalUrl, html)
                    checkAuthResponse(finalUrl, html)
                    if (hop < 2) {
                        val nextUrl = SxsyHtmlParser.extractAttachmentRedirectUrl(html, base)
                        if (nextUrl.isNotBlank() && nextUrl != currentUrl) {
                            currentUrl = nextUrl
                            return@use
                        }
                    }
                    handleHtmlAttachmentError(html, base, finalUrl)
                }

                val body = resp.body ?: throw IOException("附件内容为空")
                val resolvedName = extractFilenameFromDisposition(cd)
                    .ifBlank { fallbackName.ifBlank { "attachment.bin" } }
                val isText = resolvedName.endsWith(".txt", ignoreCase = true) ||
                    ctLower.contains("text/plain")
                val normalizedMime = when {
                    resolvedName.endsWith(".txt", ignoreCase = true) -> "text/plain"
                    rawCt.substringBefore(';').trim().isNotBlank() -> rawCt.substringBefore(';').trim()
                    else -> "application/octet-stream"
                }

                val contentLength = body.contentLength()
                if (isText && contentLength <= MAX_INLINE_TEXT_BYTES) {
                    val bytes = body.bytes()
                    if (bytes.isEmpty()) throw IOException("附件内容为空")
                    if (looksLikeDiscuzErrorHtmlBytes(bytes)) {
                        val html = String(bytes, Charsets.UTF_8)
                        checkCloudflare(resp.code, resp.header("cf-mitigated"), finalUrl, html)
                        checkAuthResponse(finalUrl, html)
                        if (hop < 2) {
                            val nextUrl = SxsyHtmlParser.extractAttachmentRedirectUrl(html, base)
                            if (nextUrl.isNotBlank() && nextUrl != currentUrl) {
                                currentUrl = nextUrl
                                return@use
                            }
                        }
                        handleHtmlAttachmentError(html, base, finalUrl)
                    }
                    val decodedText = decodeTextAttachment(bytes)
                    return@withContext AttachmentDownloadOutcome.TextContent(
                        DownloadedAttachment(
                            filename = resolvedName,
                            mimeType = normalizedMime,
                            bytes = bytes,
                            textContent = decodedText
                        )
                    )
                }

                val saved = saveBinary(resolvedName, normalizedMime, body)
                if (!saved) {
                    throw IOException("保存附件到 Downloads/Sxsy 失败")
                }
                return@withContext AttachmentDownloadOutcome.SavedFile(
                    filename = resolvedName,
                    mimeType = normalizedMime,
                    displayPath = "Downloads/Sxsy/$resolvedName"
                )
            }
        }
        throw IOException("附件跳转次数过多，下载失败")
    }

    private fun handleHtmlAttachmentError(html: String, base: String, finalUrl: String): Nothing {
        val doc = Jsoup.parse(html, base)
        val msg = SxsyHtmlParser.extractNoticeMessage(doc)
        val needsPay = finalUrl.contains("action=attachpay", ignoreCase = true) ||
            html.contains("action=attachpay", ignoreCase = true) ||
            msg.contains("需要购买") ||
            msg.contains("未购买") ||
            msg.contains("请先购买") ||
            msg.contains("付费附件")
        if (needsPay) {
            throw AttachmentPayRequiredException(msg.ifBlank { "该附件需要购买后才能下载，正在刷新状态" })
        }
        throw IOException(msg.ifBlank { "服务端返回了网页而非附件文件，请检查登录态或权限" })
    }

    private fun looksLikeDiscuzErrorHtmlBytes(bytes: ByteArray): Boolean {
        val sample = String(bytes, 0, minOf(bytes.size, 4096), Charsets.ISO_8859_1).trimStart()
        val lower = sample.lowercase()
        val isHtmlHeader = lower.startsWith("<!doctype html") ||
            lower.startsWith("<html") ||
            lower.startsWith("<?xml")
        if (!isHtmlHeader) return false
        return lower.contains("discuz_uid") ||
            lower.contains("jump_c") ||
            lower.contains("just a moment") ||
            lower.contains("loginform") ||
            lower.contains("attachpay") ||
            lower.contains("<root><![cdata[")
    }

    private fun extractFilenameFromDisposition(disposition: String): String {
        if (disposition.isBlank()) return ""
        contentDispositionUtf8Regex.find(disposition)?.groupValues?.getOrNull(1)?.let { encoded ->
            val decoded = runCatching { URLDecoder.decode(encoded.trim(), "UTF-8") }.getOrDefault(encoded.trim())
            if (decoded.isNotBlank()) return decoded
        }
        val m = contentDispositionBasicRegex.find(disposition) ?: return ""
        val raw = (m.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
            ?: m.groupValues.getOrNull(2).orEmpty()).trim().trim('"')
        if (raw.isBlank()) return ""
        return if (raw.contains('%')) {
            runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
        } else {
            raw
        }
    }

    private fun decodeTextAttachment(bytes: ByteArray): String {
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        val strictUtf8 = runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        }.getOrNull()
        if (strictUtf8 != null) return strictUtf8
        return runCatching { String(bytes, Charset.forName("GB18030")) }
            .getOrDefault(String(bytes, Charsets.UTF_8))
    }

    companion object {
        private const val MAX_INLINE_TEXT_BYTES = 15L * 1024L * 1024L
    }

    private fun checkAuthResponse(finalUrl: String, html: String) {
        if (finalUrl.contains("mod=logging") || SxsyHtmlParser.isLoginWallHtml(html)) {
            cookieStore.markSessionExpired()
            throw AuthRequiredException()
        }
    }

    private fun extractAjaxMessage(xmlOrHtml: String): String {
        val cdata = cdataRegex.find(xmlOrHtml)?.groupValues?.getOrNull(1) ?: xmlOrHtml
        return Jsoup.parse(cdata).text().trim().substringBefore("。").take(90)
    }

    private fun appendOrReplaceQuery(url: String, key: String, value: String): String {
        val regex = Regex("""([?&])$key=[^&]*""")
        return if (regex.containsMatchIn(url)) {
            url.replace(regex, "$1$key=$value")
        } else {
            val sep = if (url.contains('?')) '&' else '?'
            "$url$sep$key=$value"
        }
    }
}
