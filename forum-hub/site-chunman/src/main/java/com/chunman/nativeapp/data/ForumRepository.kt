package com.chunman.nativeapp.data

import android.util.Base64
import com.forumhub.core.HubAppInfo
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.pow
import kotlin.math.sqrt
import com.chunman.nativeapp.core.AppConfig
import com.chunman.nativeapp.core.ForumHttpClient
import com.chunman.nativeapp.core.SettingsStore
import com.chunman.nativeapp.core.ShieldDetector
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.IOException
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HomeFeedTab(val key: String, val label: String) {
    RECOMMEND("recommend", "推荐"),
    RANKING("ranking", "热榜"),
    LATEST("latest", "最新")
}

class ForumRepository(
    private val http: ForumHttpClient,
    private val settingsStore: SettingsStore
) {
    private val gson = Gson()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val cdataRegex = Regex("""<!\[CDATA\[([\s\S]*?)]]>""")
    private val ashowRegex = Regex("""<p\s+class="ashow[^"]*">([\s\S]*?)</p>""", RegexOption.IGNORE_CASE)
    private val favIdRegex = Regex("""收藏id为(\d+)""")

    private fun baseUrl(): String = settingsStore.activeBaseUrl()

    suspend fun fetchHomeFeed(
        tab: HomeFeedTab,
        page: Int = 1,
        pageSize: Int = 20,
        timeRange: String = "all"
    ): FeedPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = when (tab) {
            HomeFeedTab.RECOMMEND ->
                "$base${AppConfig.PATH_VUE_API}?action=recommend&page=$page&pageSize=$pageSize"

            HomeFeedTab.RANKING ->
                "$base${AppConfig.PATH_VUE_API}?action=ranking&page=$page&pageSize=$pageSize&sortType=hot&timeRange=$timeRange&postScope=all"

            HomeFeedTab.LATEST ->
                "$base${AppConfig.PATH_VUE_API}?action=ranking&page=$page&pageSize=$pageSize&sortType=latest&timeRange=$timeRange&postScope=all"
        }

        val body = executeGet(url)
        val type = object : TypeToken<VueApiResponse<List<VuePostDto>>>() {}.type
        val parsed: VueApiResponse<List<VuePostDto>> = gson.fromJson(body, type)
            ?: throw IOException("响应 JSON 解析失败")

        val posts = parsed.data.orEmpty()
            .filter { !it.isBlacklisted && it.id.isNotBlank() }
            .map { dto -> dto.toDomain(base) }

        FeedPage(
            items = posts,
            page = parsed.page.coerceAtLeast(page),
            totalPages = parsed.totalPages.coerceAtLeast(1),
            message = if (!parsed.success) parsed.message else null
        )
    }

    suspend fun submitRecommendFeedback(itemIds: List<String>) = withContext(Dispatchers.IO) {
        if (itemIds.isEmpty()) return@withContext
        val url = "${baseUrl()}${AppConfig.PATH_VUE_API}?action=feedback"
        val payload = gson.toJson(mapOf("item_ids" to itemIds))
        val request = Request.Builder()
            .url(url)
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        runCatching { http.apiClient.newCall(request).execute().close() }
    }

    suspend fun fetchPersonalList(typeKey: String, page: Int = 1, pageSize: Int = 20): FeedPage =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val url = "$base${AppConfig.PATH_VUE_API}?action=list&type=$typeKey&page=$page&pageSize=$pageSize"
            val body = executeGet(url)
            val type = object : TypeToken<VueApiResponse<List<VuePostDto>>>() {}.type
            val parsed: VueApiResponse<List<VuePostDto>> = gson.fromJson(body, type)
                ?: throw IOException("响应 JSON 解析失败")

            val posts = parsed.data.orEmpty()
                .filter { it.id.isNotBlank() }
                .map { it.toDomain(base) }

            val computedPages = if (parsed.total > 0) {
                ((parsed.total + pageSize - 1) / pageSize).coerceAtLeast(1)
            } else {
                parsed.totalPages.coerceAtLeast(1)
            }

            FeedPage(
                items = posts,
                page = page,
                totalPages = computedPages,
                message = if (!parsed.success) parsed.message else null
            )
        }

    suspend fun fetchForumList(): List<ForumCategory> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base${AppConfig.PATH_FORUMLIST}")
        DiscuzHtmlParser.parseForumList(html, base)
    }

    suspend fun fetchForumDisplay(fid: String, page: Int = 1): ThreadListPage =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val html = executeGet("$base/forum.php?mod=forumdisplay&fid=$fid&page=$page")
            DiscuzHtmlParser.parseForumDisplay(html, base, fid, page)
        }

    suspend fun fetchThreadDetail(tid: String, page: Int = 1): ThreadDetailPage =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            var html = executeGet("$base/forum.php?mod=viewthread&tid=$tid&page=$page&mobile=2")
            if (ShieldDetector.isDesktopTemplateHtml(html)) {
                html = executeGet("$base/forum.php?mod=viewthread&tid=$tid&page=$page&mobile=2&_=${System.currentTimeMillis()}")
            }
            DiscuzHtmlParser.parseThreadDetail(html, base, tid, page)
        }

    /**
     * Resolves a cross-page quoted comment directly via Discuz findpost redirect
     * and parses the exact destination page in a single HTTP round-trip.
     */
    suspend fun fetchThreadByFindPost(tid: String, targetPid: String): ThreadDetailPage =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val url = "$base/forum.php?mod=redirect&goto=findpost&pid=$targetPid&ptid=$tid&mobile=2"
            val request = Request.Builder().url(url).get().build()
            http.apiClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: ${response.message}")
                }
                val resolvedPage = response.request.url.queryParameter("page")?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                val html = response.body?.string().orEmpty()
                DiscuzHtmlParser.parseThreadDetail(html, base, tid, resolvedPage)
            }
        }

    suspend fun fetchThreadMeta(tid: String): ThreadMeta =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val html = executeGet("$base/forum.php?mod=viewthread&tid=$tid&page=1&mobile=2")
            DiscuzHtmlParser.parseThreadMeta(html, base, tid)
        }

    /**
     * Native purchase matching official pay_pansell(event):
     * POST plugin.php?id=jnpar_pansell:pay (multipart FormData: formhash, tid, pid, submit=true, ajaxpay=1)
     */
    suspend fun purchaseThread(info: PurchaseInfo): PurchaseResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val referer = "$base/forum.php?mod=viewthread&tid=${info.tid}"
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("formhash", info.formHash)
            .addFormDataPart("tid", info.tid)
            .addFormDataPart("pid", info.pid)
            .addFormDataPart("submit", "true")
            .addFormDataPart("ajaxpay", "1")
            .build()

        val request = Request.Builder()
            .url(info.actionUrl)
            .header("Referer", referer)
            .header("Origin", base)
            .header("X-Requested-With", "XMLHttpRequest")
            .post(body)
            .build()

        runCatching {
            http.apiClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty().trimStart('\uFEFF').trim()
                if (raw.startsWith("{")) {
                    val json = JSONObject(raw)
                    val ok = json.optInt("ok", 0) == 1 || json.optBoolean("ok", false)
                    val msg = Jsoup.parse(json.optString("msg", "")).text().trim()
                    return@withContext PurchaseResult(
                        success = ok,
                        message = if (ok) msg.ifBlank { "购买成功" } else msg.ifBlank { "购买失败" }
                    )
                }
                val ashow = ashowRegex.find(raw)?.groupValues?.getOrNull(1)
                if (ashow != null) {
                    val cleanMsg = Jsoup.parse(ashow).text().trim()
                    val ok = cleanMsg.contains("成功")
                    return@withContext PurchaseResult(ok, cleanMsg)
                }
                val plain = Jsoup.parse(raw).text().trim().take(120)
                PurchaseResult(
                    success = resp.isSuccessful && plain.contains("成功"),
                    message = plain.ifBlank { "服务器响应异常 (${resp.code})" }
                )
            }
        }.getOrElse { ex ->
            PurchaseResult(false, "购买请求失败: ${ex.message ?: "网络异常"}")
        }
    }

    /**
     * Native main-post like (.ainuozan):
     * GET forum.php?mod=misc&action=recommend&do=add&tid={tid}&hash={formhash}&inajax=1
     * Note: Discuz X backend enforces one-way recommend (subtract/del/cancel all return "您已评价过本主题").
     */
    suspend fun recommendThread(tid: String, formHash: String): ActionResult =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val url = "$base/forum.php?mod=misc&action=recommend&do=add&tid=$tid&hash=$formHash&inajax=1"
            runCatching {
                val raw = executeGet(url)
                val msg = extractAjaxMessage(raw)
                when {
                    raw.contains("+1") || msg.contains("评价成功") || msg.contains("成功") ->
                        ActionResult(true, "点赞成功 +1")

                    raw.contains("您已评价过") || msg.contains("您已评价过") ->
                        ActionResult(false, "已点赞（论坛服务端暂不支持取消点赞）")

                    raw.contains("不能评价自己") || msg.contains("不能评价自己") ->
                        ActionResult(false, "不能给自己点赞")

                    raw.contains("没有权限评价") || msg.contains("没有权限评价") ->
                        ActionResult(false, "请先加入该圈子/板块后再点赞")

                    else ->
                        ActionResult(false, msg.ifBlank { "暂不可点赞" })
                }
            }.getOrElse { ActionResult(false, it.message ?: "点赞失败") }
        }

    /**
     * Native comment like (listzan):
     * GET forum.php?mod=misc&action=postreview&do=support&tid={tid}&pid={pid}&hash={formhash}&inajax=1
     */
    suspend fun supportPost(tid: String, pid: String, formHash: String): ActionResult =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val url = "$base/forum.php?mod=misc&action=postreview&do=support&tid=$tid&pid=$pid&hash=$formHash&inajax=1"
            runCatching {
                val raw = executeGet(url)
                val msg = extractAjaxMessage(raw)
                when {
                    raw.contains("不能对自己的回帖") -> ActionResult(false, "不能给自己的评论点赞")
                    raw.contains("已经对此回帖投过票") -> ActionResult(false, "已点赞（服务端暂不支持取消）")
                    msg.contains("投票成功") || msg.contains("成功") || raw.contains("+1") -> ActionResult(true, "点赞成功")
                    else -> ActionResult(false, msg.ifBlank { "暂不可点赞" })
                }
            }.getOrElse { ActionResult(false, it.message ?: "点赞失败") }
        }

    /**
     * Native thread favorite / unfavorite toggle (.favbtn):
     * 1) POST home.php?mod=spacecp&ac=favorite&type=thread&id={tid}&handlekey=favbtn&inajax=1
     * 2) If already favorited with "收藏id为(\d+)" (or looked up from space favorites), POST op=delete&favid=...
     */
    suspend fun toggleFavoriteThread(tid: String, formHash: String, currentlyFavorited: Boolean = false): FavoriteResult =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val referer = "$base/forum.php?mod=viewthread&tid=$tid"
            val url = "$base/home.php?mod=spacecp&ac=favorite&type=thread&id=$tid&handlekey=favbtn&inajax=1"
            val form = FormBody.Builder()
                .add("favoritesubmit", "true")
                .add("formhash", formHash)
                .build()
            val req = Request.Builder()
                .url(url)
                .header("Referer", referer)
                .post(form)
                .build()

            runCatching {
                val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
                val msg = extractAjaxMessage(raw)
                when {
                    raw.contains("信息收藏成功") || msg.contains("收藏成功") ->
                        FavoriteResult(true, isFavorited = true, message = "收藏成功")

                    raw.contains("已收藏") || msg.contains("已收藏") || currentlyFavorited -> {
                        val favId = favIdRegex.find(raw)?.groupValues?.getOrNull(1)
                            ?: findFavoriteIdFromSpace(base, tid)
                        if (!favId.isNullOrBlank()) {
                            deleteFavoriteById(base, referer, favId, formHash)
                        } else {
                            FavoriteResult(false, isFavorited = true, message = "未获取到收藏ID，请稍后重试")
                        }
                    }

                    else ->
                        FavoriteResult(false, isFavorited = currentlyFavorited, message = msg.ifBlank { "收藏操作失败" })
                }
            }.getOrElse { FavoriteResult(false, isFavorited = currentlyFavorited, message = it.message ?: "收藏失败") }
        }

    private fun deleteFavoriteById(
        base: String,
        referer: String,
        favId: String,
        formHash: String
    ): FavoriteResult {
        val delUrl =
            "$base/home.php?mod=spacecp&ac=favorite&op=delete&favid=$favId&type=all&handlekey=favoriteform_$favId&inajax=1"
        val delForm = FormBody.Builder()
            .add("deletesubmit", "true")
            .add("formhash", formHash)
            .build()
        val delReq = Request.Builder()
            .url(delUrl)
            .header("Referer", referer)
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
            val html = executeGet("$base/home.php?mod=space&do=favorite&type=thread")
            val doc = Jsoup.parse(html, base)
            for (li in doc.select("li")) {
                if (li.selectFirst("a[href*=\"tid=$tid\"]") != null) {
                    val delHref = li.selectFirst("a[href*=\"favid=\"]")?.attr("href").orEmpty()
                    val m = Regex("""favid=(\d+)""").find(delHref)
                    if (m != null) return@runCatching m.groupValues[1]
                }
            }
            null
        }.getOrNull()
    }

    /**
     * Native reply / quote-reply to a thread or comment:
     * POST forum.php?mod=post&action=reply&fid={fid}&tid={tid}&extra=&replysubmit=yes&mobile=2&inajax=1
     */
    suspend fun submitReply(
        fid: String,
        tid: String,
        message: String,
        formHash: String,
        quotePid: String? = null,
        page: Int = 1
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val referer = "$base/forum.php?mod=viewthread&tid=$tid&page=$page"
        runCatching {
            val formBuilder = FormBody.Builder()
                .add("formhash", formHash)
                .add("replysubmit", "yes")
                .add("message", message)

            if (!quotePid.isNullOrBlank()) {
                val quoteHtml = executeGet("$base/forum.php?mod=post&action=reply&fid=$fid&tid=$tid&repquote=$quotePid&page=$page")
                val qDoc = Jsoup.parse(quoteHtml, base)
                qDoc.selectFirst("input[name=noticeauthor]")?.attr("value")?.let { formBuilder.add("noticeauthor", it) }
                qDoc.selectFirst("input[name=noticetrimstr]")?.attr("value")?.let { formBuilder.add("noticetrimstr", it) }
                qDoc.selectFirst("input[name=noticeauthormsg]")?.attr("value")?.let { formBuilder.add("noticeauthormsg", it) }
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
                    ActionResult(true, "评论发表成功")

                raw.contains("验证") || raw.contains("tncode") || raw.contains("seccode") ->
                    ActionResult(false, "站点要求滑块验证，请稍后重试或检查账号权限", requiresWebFallback = false)

                else ->
                    ActionResult(false, msg.ifBlank { "发表失败，请稍后重试" }, requiresWebFallback = false)
            }
        }.getOrElse { ActionResult(false, it.message ?: "发表评论失败", requiresWebFallback = false) }
    }

    /**
     * Native delete own comment (within site edit window):
     * POST forum.php?mod=post&action=edit&extra=&editsubmit=yes&mobile=2&inajax=1 (delete=1)
     */
    suspend fun deletePost(
        fid: String,
        tid: String,
        pid: String,
        formHash: String,
        page: Int = 1
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val referer = "$base/forum.php?mod=post&action=edit&fid=$fid&tid=$tid&pid=$pid&page=$page"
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
            .header("Referer", referer)
            .header("X-Requested-With", "XMLHttpRequest")
            .post(form)
            .build()
        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("帖子删除成功") || raw.contains("删除成功") || raw.contains("post_edit_delete_succeed")
            ActionResult(ok, if (ok) "评论已删除" else msg.ifBlank { "删除失败（可能已超过可编辑时限或无权限）" })
        }.getOrElse { ActionResult(false, it.message ?: "删除评论失败") }
    }

    /**
     * Native edit own comment (within site edit window):
     * POST forum.php?mod=post&action=edit&extra=&editsubmit=yes&mobile=2&inajax=1
     */
    suspend fun editPost(
        fid: String,
        tid: String,
        pid: String,
        newMessage: String,
        formHash: String,
        page: Int = 1
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val referer = "$base/forum.php?mod=post&action=edit&fid=$fid&tid=$tid&pid=$pid&page=$page"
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
            .header("Referer", referer)
            .header("X-Requested-With", "XMLHttpRequest")
            .post(form)
            .build()
        runCatching {
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("编辑成功") || raw.contains("post_edit_succeed") || raw.contains("修改成功")
            ActionResult(ok, if (ok) "评论已修改" else msg.ifBlank { "修改失败（可能已超过 24 小时编辑时限）" })
        }.getOrElse { ActionResult(false, it.message ?: "编辑评论失败") }
    }

    /**
     * Native report thread or comment (plugin.php?id=llx_mreport:report):
     * POST reportsubmit=true, tid, pid, formhash, message
     */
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
            .header("Referer", "$base/forum.php?mod=viewthread&tid=$tid")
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

    /**
     * Native follow / unfollow toggle matching guanzhutis():
     * Follow:   GET home.php?mod=spacecp&ac=follow&op=add&fuid={uid}&hash={formhash}&inajax=1
     * Unfollow: GET home.php?mod=spacecp&ac=follow&op=del&fuid={uid}&inajax=1
     */
    suspend fun toggleFollowAuthor(
        uid: String,
        formHash: String,
        currentlyFollowing: Boolean
    ): FollowToggleResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val referer = "$base/home.php?mod=space&uid=$uid&do=profile"

        fun executeAjaxFollow(url: String): String {
            val request = Request.Builder()
                .url(url)
                .header("Referer", referer)
                .header("X-Requested-With", "XMLHttpRequest")
                .get()
                .build()
            http.apiClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: ${response.message}")
                }
                return response.body?.string().orEmpty()
            }
        }

        fun parseFollowResponse(raw: String): FollowToggleResult {
            val msg = extractAjaxMessage(raw)
            val addedViaCallback = raw.contains("succeedhandle_followmod") &&
                (raw.contains("'type':'add'") || raw.contains("\"type\":\"add\""))
            val removedViaCallback = raw.contains("succeedhandle_followmod") &&
                (raw.contains("'type':'del'") || raw.contains("\"type\":\"del\""))
            return when {
                raw.contains("不能关注自己") || msg.contains("不能关注自己") ->
                    FollowToggleResult(false, currentlyFollowing, "不能关注自己")

                raw.contains("需要先登录") || raw.contains("请先登录") || raw.contains("to_login") ->
                    FollowToggleResult(false, currentlyFollowing, "登录状态已失效，请先登录")

                raw.contains("成功收听") || msg.contains("成功收听") ||
                    raw.contains("关注成功") || msg.contains("关注成功") ||
                    raw.contains("follow_add_succeed") || addedViaCallback ->
                    FollowToggleResult(true, isFollowing = true, message = "关注成功")

                raw.contains("取消成功") || msg.contains("取消成功") ||
                    raw.contains("取消关注成功") || msg.contains("取消关注成功") ||
                    raw.contains("follow_del_succeed") || removedViaCallback ->
                    FollowToggleResult(true, isFollowing = false, message = "已取消关注")

                raw.contains("已收听") || raw.contains("已经收听") ||
                    raw.contains("已经关注") || raw.contains("重复收听") ||
                    raw.contains("不能重复") ->
                    FollowToggleResult(true, isFollowing = true, message = "已关注该作者")

                currentlyFollowing && (
                    raw.contains("未收听") || raw.contains("还未收听") ||
                        raw.contains("没有收听") || raw.contains("未关注")
                    ) ->
                    FollowToggleResult(true, isFollowing = false, message = "已取消关注")

                else ->
                    FollowToggleResult(false, currentlyFollowing, msg.ifBlank { "操作失败" })
            }
        }

        fun isFormHashError(raw: String): Boolean {
            return raw.contains("验证串") ||
                raw.contains("来路不正确") ||
                raw.contains("submit_invalid") ||
                raw.contains("formhash", ignoreCase = true)
        }

        var effectiveHash = if (currentlyFollowing) {
            formHash
        } else {
            formHash.ifBlank { resolveFreshFormHash(uid) }
        }
        if (!currentlyFollowing && effectiveHash.isBlank()) {
            return@withContext FollowToggleResult(false, currentlyFollowing, "未获取到页面校验参数，请先确认已登录")
        }

        fun buildFollowUrl(hashValue: String): String = if (currentlyFollowing) {
            "$base/home.php?mod=spacecp&ac=follow&op=del&fuid=$uid&inajax=1"
        } else {
            "$base/home.php?mod=spacecp&ac=follow&op=add&fuid=$uid&hash=$hashValue&inajax=1"
        }

        runCatching {
            val firstRaw = executeAjaxFollow(buildFollowUrl(effectiveHash))
            val firstResult = parseFollowResponse(firstRaw)
            if (!firstResult.success && !currentlyFollowing && isFormHashError(firstRaw)) {
                val freshHash = resolveFreshFormHash(uid)
                if (freshHash.isNotBlank() && freshHash != effectiveHash) {
                    effectiveHash = freshHash
                    val retryRaw = executeAjaxFollow(buildFollowUrl(effectiveHash))
                    return@runCatching parseFollowResponse(retryRaw)
                }
            }
            firstResult
        }.getOrElse {
            FollowToggleResult(false, currentlyFollowing, it.message ?: "关注请求失败")
        }
    }

    private suspend fun resolveFreshFormHash(targetUid: String = ""): String {
        val fromTarget = if (targetUid.isNotBlank()) {
            runCatching { fetchUserProfile(targetUid)?.formHash }.getOrNull().orEmpty()
        } else ""
        if (fromTarget.isNotBlank()) return fromTarget
        return runCatching { fetchProfile()?.formHash }.getOrNull().orEmpty()
    }

    suspend fun fetchFollowUsers(
        uid: String,
        mode: String = "following",
        page: Int = 1
    ): FollowUsersPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = buildString {
            append("$base/home.php?mod=follow&do=$mode")
            if (uid.isNotBlank()) append("&uid=$uid")
            if (page > 1) append("&page=$page")
        }
        val html = executeGet(url)
        DiscuzHtmlParser.parseFollowUsers(html, base, mode, page)
    }

    suspend fun fetchFriendList(): FriendListPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base/home.php?mod=space&do=friend")
        DiscuzHtmlParser.parseFriendList(html, base)
    }

    suspend fun addFriend(
        uid: String,
        note: String = "",
        gid: String = "0",
        formHash: String = ""
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        runCatching {
            val preUrl = "$base/home.php?mod=spacecp&ac=friend&op=add&uid=$uid"
            val preHtml = executeGet(preUrl)
            val preDoc = Jsoup.parse(preHtml, base)
            val preForm = preDoc.selectFirst("form[action*=\"ac=friend\"], form#addform_$uid")
            if (preForm == null) {
                val msg = preDoc.selectFirst(".jump_c p, .alert_error, .ainuo_msg p, #messagetext p")?.text()?.trim()
                    ?: extractAjaxMessage(preHtml)
                val ok = msg.contains("已成为好友") || msg.contains("成功") || msg.contains("等待验证")
                return@withContext ActionResult(ok, msg.ifBlank { "暂不可添加该用户为好友" })
            }
            val fh = preForm.selectFirst("input[name=formhash]")?.attr("value").orEmpty()
                .ifBlank { formHash }
                .ifBlank { resolveFreshFormHash(uid) }
            val form = FormBody.Builder()
                .add("referer", "$base/home.php?mod=space&uid=$uid&do=profile")
                .add("addsubmit", "true")
                .add("addsubmit_btn", "true")
                .add("formhash", fh)
                .add("gid", gid.ifBlank { "0" })
                .apply { if (note.isNotBlank()) add("note", note.trim()) }
                .build()
            val req = Request.Builder()
                .url("$base/home.php?mod=spacecp&ac=friend&op=add&uid=$uid&inajax=1")
                .header("Referer", preUrl)
                .header("X-Requested-With", "XMLHttpRequest")
                .post(form)
                .build()
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("成功") || raw.contains("等待") || raw.contains("已发送") || raw.contains("成为好友")
            ActionResult(ok, if (ok) msg.ifBlank { "好友请求已发送" } else msg.ifBlank { "添加好友失败" })
        }.getOrElse { ActionResult(false, it.message ?: "添加好友请求失败") }
    }

    suspend fun removeFriend(uid: String, formHash: String = ""): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        runCatching {
            val fh = formHash.ifBlank { resolveFreshFormHash(uid) }
            val form = FormBody.Builder()
                .add("friendsubmit", "true")
                .add("formhash", fh)
                .build()
            val req = Request.Builder()
                .url("$base/home.php?mod=spacecp&ac=friend&op=ignore&uid=$uid&confirm=1&inajax=1")
                .header("Referer", "$base/home.php?mod=space&do=friend")
                .header("X-Requested-With", "XMLHttpRequest")
                .post(form)
                .build()
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty() }
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("成功") || raw.contains("已删除") || raw.contains("已解除")
            ActionResult(ok, if (ok) "已删除好友" else msg.ifBlank { "删除好友失败" })
        }.getOrElse { ActionResult(false, it.message ?: "删除好友失败") }
    }

    suspend fun fetchCircles(): List<CircleCategory> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base${AppConfig.PATH_CIRCLE}")
        DiscuzHtmlParser.parseCircles(html, base)
    }

    suspend fun fetchFollowFeed(page: Int = 1): FollowPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = if (page > 1) "$base${AppConfig.PATH_FOLLOW}&page=$page" else "$base${AppConfig.PATH_FOLLOW}"
        val html = executeGet(url)
        DiscuzHtmlParser.parseFollowFeed(html, base, page)
    }

    suspend fun fetchProfile(): UserProfile? = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base${AppConfig.PATH_PROFILE}")
        val primary = DiscuzHtmlParser.parseProfile(html, base) ?: return@withContext null
        if (primary.uid.isBlank()) return@withContext primary
        val detail = runCatching {
            val detailHtml = executeGet("$base/home.php?mod=space&uid=${primary.uid}&do=profile")
            DiscuzHtmlParser.parseProfile(detailHtml, base)
        }.getOrNull()
        DiscuzHtmlParser.mergeProfileDetails(primary, detail)
    }

    suspend fun fetchUserProfile(uid: String): UserProfile? = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base/home.php?mod=space&uid=$uid&do=profile")
        DiscuzHtmlParser.parseProfile(html, base)
    }

    suspend fun fetchUserThreads(
        uid: String,
        filter: String = "",
        page: Int = 1
    ): UserThreadsPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = buildString {
            append("$base/home.php?mod=space&do=thread&view=me&type=thread&from=space")
            if (uid.isNotBlank()) append("&uid=$uid")
            if (filter.isNotBlank()) append("&filter=$filter")
            if (page > 1) append("&page=$page")
        }
        val html = executeGet(url)
        DiscuzHtmlParser.parseUserThreads(html, base, filter, page)
    }

    suspend fun fetchUserReplies(
        uid: String,
        filter: String = "",
        page: Int = 1
    ): UserRepliesPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = buildString {
            append("$base/home.php?mod=space&do=thread&view=me&type=reply&from=space")
            if (uid.isNotBlank()) append("&uid=$uid")
            if (filter.isNotBlank()) append("&filter=$filter")
            if (page > 1) append("&page=$page")
        }
        val html = executeGet(url)
        DiscuzHtmlParser.parseUserReplies(html, base, filter, page)
    }

    suspend fun fetchFavorites(type: String = "all", page: Int = 1): FavoritePage =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val url = buildString {
                append("$base/home.php?mod=space&do=favorite&type=$type")
                if (page > 1) append("&page=$page")
            }
            val html = executeGet(url)
            DiscuzHtmlParser.parseFavorites(html, base, type, page)
        }

    suspend fun deleteFavorite(favId: String, formHash: String): FavoriteResult =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val referer = "$base/home.php?mod=space&do=favorite&type=all"
            runCatching {
                deleteFavoriteById(base, referer, favId, formHash)
            }.getOrElse {
                FavoriteResult(false, isFavorited = true, message = it.message ?: "取消收藏失败")
            }
        }

    suspend fun fetchSignInDetail(): SignInDetail = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base${AppConfig.PATH_SIGN}")
        DiscuzHtmlParser.parseSignInDetail(html, base)
    }

    suspend fun performDailySignIn(formHash: String): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = "$base/plugin.php?id=k_misign:sign&operation=qiandao&format=text&formhash=$formHash"
        runCatching {
            val raw = executeGet(url)
            val msg = extractAjaxMessage(raw)
            val ok = raw.contains("已签到") || raw.contains("签到成功") || raw.contains("恭喜") || msg.contains("成功")
            ActionResult(ok, msg.ifBlank { if (ok) "签到成功" else "签到请求已完成，请刷新状态" })
        }.getOrElse { ActionResult(false, it.message ?: "签到失败") }
    }

    suspend fun fetchNotices(view: String = "mypost"): List<NoticeItem> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base/home.php?mod=space&do=notice&view=$view")
        DiscuzHtmlParser.parseNotices(html, base)
    }

    /**
     * Read-only fetch of desktop profile #myprompt_menu to retrieve exact per-category unread counts
     * without triggering Discuz's read-clear side effect on any notice/PM endpoint.
     */
    suspend fun fetchMessageUnreadCounts(uid: String = ""): MessageUnreadCounts = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val uidPart = if (uid.isNotBlank()) "&uid=$uid" else ""
        val html = executeGet("$base/home.php?mod=space${uidPart}&do=profile&mobile=no")
        DiscuzHtmlParser.parseUnreadCounts(html)
    }

    suspend fun fetchPmList(filter: String = "privatepm"): List<PmItem> = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val html = executeGet("$base/home.php?mod=space&do=pm&filter=$filter")
        DiscuzHtmlParser.parsePmList(html, base, isAnnounce = filter == "announcepm")
    }

    suspend fun fetchPmChat(
        toUid: String,
        fallbackName: String = "",
        showAll: Boolean = false,
        page: Int = 1
    ): PmChatPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = buildString {
            append("$base/home.php?mod=space&do=pm&subop=view&touid=$toUid")
            if (showAll) append("&talk=all")
            if (page > 1) append("&page=$page")
        }
        val html = executeGet(url)
        DiscuzHtmlParser.parsePmChat(html, base, toUid, fallbackName, page)
    }

    suspend fun fetchTnCodeSpriteBytes(): ByteArray = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val url = "$base/captcha/tncode.php?t=${Math.random()}&nowebp=1"
        val req = Request.Builder()
            .url(url)
            .header("Referer", "$base/home.php?mod=space&do=pm")
            .get()
            .build()
        http.apiClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("获取滑块验证码失败 HTTP ${resp.code}")
            resp.body?.bytes() ?: throw IOException("滑块验证码图片为空")
        }
    }

    suspend fun verifyTnCode(
        markOffset: Double,
        trackPoints: List<TnTrackPoint>
    ): TnVerifyResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        runCatching {
            val payload = buildTnSecurePayload(trackPoints, markOffset)
            val body = payload.toRequestBody("application/x-www-form-urlencoded; charset=UTF-8".toMediaType())
            val req = Request.Builder()
                .url("$base/captcha/check.php")
                .header("Referer", "$base/home.php?mod=space&do=pm")
                .header("X-Requested-With", "XMLHttpRequest")
                .post(body)
                .build()
            val raw = http.apiClient.newCall(req).execute().use { it.body?.string().orEmpty().trim() }
            if (raw.contains("_ok")) {
                TnVerifyResult(success = true, token = raw, message = "验证成功")
            } else {
                val friendly = when (raw) {
                    "error_missing_params" -> "参数缺失(E001)"
                    "error_decrypt_failed" -> "数据解密失败(E002)"
                    "error_expired" -> "验证码已过期，请刷新重试(E003)"
                    "error_invalid_sign" -> "签名校验失败(E004)"
                    "error_track" -> "滑动轨迹异常，请自然拖动(E005)"
                    "error" -> "拼图位置不准确，请重试"
                    else -> if (raw.isNotBlank()) "验证失败($raw)" else "验证失败，请重试"
                }
                TnVerifyResult(success = false, message = friendly)
            }
        }.getOrElse { TnVerifyResult(false, message = it.message ?: "滑块校验请求失败") }
    }

    private fun buildTnSecurePayload(trackData: List<TnTrackPoint>, markOffset: Double): String {
        val hmacSecret = "GWDiugh398huiw0ioOYGd0934hew"
        val trackJson = JSONObject()
        if (trackData.size >= 2) {
            val totalTime = trackData.last().t.coerceAtLeast(80L)
            var totalDist = 0.0
            val speeds = mutableListOf<Double>()
            val directions = mutableListOf<Double>()
            for (i in 1 until trackData.size) {
                val dx = (trackData[i].x - trackData[i - 1].x).toDouble()
                val dy = (trackData[i].y - trackData[i - 1].y).toDouble()
                val dt = (trackData[i].t - trackData[i - 1].t).toDouble()
                if (dt > 0.0) {
                    val dist = sqrt(dx * dx + dy * dy)
                    totalDist += dist
                    speeds.add(dist / dt)
                    directions.add(atan2(dy, dx))
                }
            }
            val avgSpeed = if (speeds.isNotEmpty()) speeds.sum() / speeds.size else 0.0
            val maxSpeed = speeds.maxOrNull() ?: 0.0
            val minSpeed = speeds.minOrNull() ?: 0.0
            val speedVar = if (speeds.isNotEmpty()) {
                speeds.sumOf { (it - avgSpeed).pow(2) } / speeds.size
            } else 0.0
            var dirChanges = 0
            for (i in 1 until directions.size) {
                if (abs(directions[i] - directions[i - 1]) > Math.PI / 4.0) {
                    dirChanges++
                }
            }
            trackJson.put("valid", true)
            trackJson.put("points", trackData.size)
            trackJson.put("totalTime", totalTime)
            trackJson.put("totalDist", totalDist)
            trackJson.put("avgSpeed", avgSpeed)
            trackJson.put("maxSpeed", maxSpeed)
            trackJson.put("minSpeed", minSpeed)
            trackJson.put("speedVar", speedVar)
            trackJson.put("dirChanges", dirChanges)
            trackJson.put("finalX", (trackData.last().x - trackData.first().x).toDouble())
        } else {
            trackJson.put("valid", false)
        }

        val trackStr = trackJson.toString()
        val timestamp = System.currentTimeMillis()
        val normalizedOffset = String.format(Locale.US, "%.2f", markOffset)

        val xorBytes = ByteArray(trackStr.length) { i ->
            (trackStr[i].code xor hmacSecret[i % hmacSecret.length].code).toByte()
        }
        val encryptedTrack = Base64.encodeToString(xorBytes, Base64.NO_WRAP)

        val combined = trackStr + timestamp.toString() + normalizedOffset + hmacSecret
        var hash: Int = 0x811c9dc5.toInt()
        for (ch in combined) {
            hash = hash xor ch.code
            hash = hash + (hash shl 1) + (hash shl 4) + (hash shl 7) + (hash shl 8) + (hash shl 24)
        }
        val signature = hash.toUInt().toString(16)

        return "tn_r=$normalizedOffset&track=${URLEncoder.encode(encryptedTrack, "UTF-8")}&ts=$timestamp&sign=$signature"
    }

    suspend fun sendPm(
        toUid: String,
        toUsername: String = "",
        message: String,
        formHash: String = "",
        actionUrl: String = "",
        captchaToken: String = ""
    ): ActionResult = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val trimmedMsg = message.trim()
        if (trimmedMsg.isEmpty()) {
            return@withContext ActionResult(false, "不能发送空消息")
        }
        runCatching {
            val isByUid = toUid.isNotBlank()
            val fh = formHash.ifBlank {
                if (isByUid) {
                    runCatching { fetchPmChat(toUid, toUsername).formHash }.getOrNull().orEmpty()
                } else {
                    val composeHtml = executeGet("$base/home.php?mod=spacecp&ac=pm")
                    Jsoup.parse(composeHtml, base).selectFirst("input[name=formhash]")?.attr("value").orEmpty()
                }
            }.ifBlank { resolveFreshFormHash(toUid) }

            if (fh.isBlank()) {
                return@withContext ActionResult(false, "未获取到校验参数，请确认已登录后重试")
            }

            val postUrl = if (isByUid) {
                val baseAction = actionUrl.ifBlank { "$base/home.php?mod=spacecp&ac=pm&op=send&touid=$toUid" }
                val sep = if (baseAction.contains('?')) '&' else '?'
                if (baseAction.contains("inajax=1")) baseAction else "${baseAction}${sep}handlekey=pmform_$toUid&inajax=1"
            } else {
                "$base/home.php?mod=spacecp&ac=pm&op=send&touid=0&pmid=0&inajax=1"
            }

            val referer = if (isByUid) {
                "$base/home.php?mod=space&do=pm&subop=view&touid=$toUid"
            } else {
                "$base/home.php?mod=spacecp&ac=pm"
            }

            val formBuilder = FormBody.Builder()
                .add("pmsubmit", "true")
                .add("formhash", fh)
                .add("message", trimmedMsg)

            if (isByUid) {
                formBuilder.add("touid", toUid)
                formBuilder.add("messageappend", "")
            } else {
                formBuilder.add("referer", "$base/home.php?mod=space&do=pm")
                formBuilder.add("pmsubmit_btn", "true")
                formBuilder.add("username", toUsername.trim())
            }
            if (captchaToken.isNotBlank()) {
                formBuilder.add("clicaptcha-submit-info", captchaToken)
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
                    ActionResult(true, "发送成功")

                raw.contains("验证") || raw.contains("tncode") || raw.contains("clicaptcha") || raw.contains("请先完成") ->
                    ActionResult(false, msg.ifBlank { "请完成滑块安全验证后再发送" }, requiresCaptcha = true)

                raw.contains("不能发送空消息") ->
                    ActionResult(false, "不能发送空消息")

                raw.contains("太快") ->
                    ActionResult(false, "两次发送短消息太快，请稍候再发送")

                raw.contains("不能给自己发短消息") ->
                    ActionResult(false, "不能给自己发短消息")

                else ->
                    ActionResult(false, msg.ifBlank { "发送私信失败，请稍后重试" })
            }
        }.getOrElse { ActionResult(false, it.message ?: "发送私信失败") }
    }

    suspend fun fetchTagThreads(
        tagUrl: String,
        tagName: String,
        page: Int = 1,
        newestFirst: Boolean = true,
        knownServerTotalPages: Int = 0,
        explicitServerPage: Int = 0
    ): TagThreadsPage = withContext(Dispatchers.IO) {
        val base = baseUrl()
        val resolved = AppConfig.resolveUrl(base, tagUrl)
        val baseTagUrl = when {
            resolved.contains("type=thread") -> resolved
            resolved.contains("?") -> "$resolved&type=thread"
            else -> "$base/misc.php?mod=tag&name=${URLEncoder.encode(tagName, "UTF-8")}&type=thread"
        }.replace(Regex("""([?&])page=\d+"""), "$1").replace("?&", "?").replace("&&", "&").trimEnd('&', '?')

        suspend fun fetchRaw(serverPage: Int): TagThreadsPage {
            val url = if (serverPage > 1) "$baseTagUrl&page=$serverPage" else baseTagUrl
            val html = executeGet(url)
            return DiscuzHtmlParser.parseTagThreads(html, base, tagName, resolved.ifBlank { baseTagUrl }, serverPage)
        }

        if (!newestFirst) {
            val targetSp = if (explicitServerPage > 0) explicitServerPage else page.coerceAtLeast(1)
            val raw = fetchRaw(targetSp)
            return@withContext raw.copy(
                page = targetSp,
                serverPage = targetSp,
                newestFirst = false
            )
        }

        // Chunman's misc.php?mod=tag returns threads strictly ascending by tid (oldest on page 1, newest on last page).
        // Map logical newest-first page L (1..T) -> serverPage = T - L + 1 and reverse items within the page.
        val needProbeTotal = knownServerTotalPages <= 0 || page <= 1 || explicitServerPage > 0
        if (needProbeTotal) {
            val p1Raw = fetchRaw(1)
            val serverTotal = p1Raw.totalPages.coerceAtLeast(1)
            if (serverTotal <= 1) {
                return@withContext p1Raw.copy(
                    threads = p1Raw.threads.reversed(),
                    page = 1,
                    totalPages = 1,
                    hasNext = false,
                    serverPage = 1,
                    newestFirst = true
                )
            }
            if (explicitServerPage > 0) {
                val targetSp = explicitServerPage.coerceIn(1, serverTotal)
                val resolvedLogicalPage = (serverTotal - targetSp + 1).coerceIn(1, serverTotal)
                val targetRaw = if (targetSp == 1) p1Raw else fetchRaw(targetSp)
                return@withContext targetRaw.copy(
                    tagName = targetRaw.tagName.ifBlank { p1Raw.tagName },
                    threads = targetRaw.threads.reversed(),
                    page = resolvedLogicalPage,
                    totalPages = serverTotal,
                    hasNext = resolvedLogicalPage < serverTotal,
                    serverPage = targetSp,
                    newestFirst = true
                )
            }
            val safeLogical = page.coerceIn(1, serverTotal)
            var targetSp = (serverTotal - safeLogical + 1).coerceIn(1, serverTotal)
            var effectiveTotal = serverTotal
            var targetRaw = if (targetSp == 1) p1Raw else fetchRaw(targetSp)
            if (safeLogical == 1 && targetRaw.threads.isEmpty() && targetSp > 1) {
                targetSp -= 1
                effectiveTotal = targetSp
                targetRaw = if (targetSp == 1) p1Raw else fetchRaw(targetSp)
            }
            return@withContext targetRaw.copy(
                tagName = targetRaw.tagName.ifBlank { p1Raw.tagName },
                threads = targetRaw.threads.reversed(),
                page = safeLogical,
                totalPages = effectiveTotal,
                hasNext = safeLogical < effectiveTotal,
                serverPage = targetSp,
                newestFirst = true
            )
        }

        val serverTotal = knownServerTotalPages.coerceAtLeast(1)
        val safeLogical = page.coerceIn(1, serverTotal)
        val targetSp = (serverTotal - safeLogical + 1).coerceIn(1, serverTotal)
        val targetRaw = fetchRaw(targetSp)
        targetRaw.copy(
            threads = targetRaw.threads.reversed(),
            page = safeLogical,
            totalPages = serverTotal,
            hasNext = safeLogical < serverTotal,
            serverPage = targetSp,
            newestFirst = true
        )
    }

    suspend fun searchThreads(query: String, field: String = "subject", page: Int = 1): SearchPage =
        withContext(Dispatchers.IO) {
            val base = baseUrl()
            val encoded = URLEncoder.encode(query, "UTF-8")
            val fieldParam = if (field.isNotBlank()) "&f=$field" else ""
            val pageParam = if (page > 1) "&p=$page" else ""
            val html = executeGet("$base${AppConfig.PATH_SEARCH}?q=$encoded$fieldParam$pageParam")
            DiscuzHtmlParser.parseSearchResults(html, base, query, page)
        }

    suspend fun checkUpstreamUpdate(): UpdateInfo? = withContext(Dispatchers.IO) {
        for (domain in AppConfig.UPDATE_DOMAINS) {
            val url = "https://$domain/chunman/update.php?appid=com.chunman4.app&version=${HubAppInfo.versionName}"
            val req = Request.Builder().url(url).get().build()
            val info = runCatching {
                http.mediaClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string() ?: return@use null
                    gson.fromJson(body, UpdateInfo::class.java)
                }
            }.getOrNull()

            if (info != null && (info.status == 0 || info.status == 1)) {
                info.vpnDomain?.takeIf { it.isNotBlank() }?.let { settingsStore.saveVpnUrl(it) }
                return@withContext info
            }
        }
        null
    }

    private fun extractAjaxMessage(xmlOrHtml: String): String {
        val cdata = cdataRegex.find(xmlOrHtml)?.groupValues?.getOrNull(1) ?: xmlOrHtml
        return Jsoup.parse(cdata).text().trim().substringBefore("。").take(80)
    }

    private fun ensureMobileParam(url: String): String {
        val lower = url.lowercase()
        if (lower.contains("mobile=") || lower.contains("inajax=1") || lower.contains("format=text")) return url
        val isDiscuzPhp = lower.contains("/forum.php") ||
            lower.contains("/group.php") ||
            lower.contains("/home.php") ||
            lower.contains("/plugin.php") ||
            lower.contains("/misc.php")
        if (!isDiscuzPhp) return url
        val sep = if (url.contains('?')) '&' else '?'
        return "${url}${sep}mobile=2"
    }

    private fun executeGet(url: String): String {
        val normalizedUrl = ensureMobileParam(url)
        val request = Request.Builder().url(normalizedUrl).get().build()
        http.apiClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            return response.body?.string().orEmpty()
        }
    }

    private fun VuePostDto.toDomain(base: String): FeedPost {
        val cleanTags = tags.orEmpty()
            .map { it.substringBefore('\t').trim() }
            .filter { it.isNotEmpty() && !it.all(Char::isDigit) }
            .distinct()
            .take(5)

        val resolvedImages = images.orEmpty()
            .filter { it.isNotBlank() }
            .map { AppConfig.resolveUrl(base, it) }

        return FeedPost(
            tid = id,
            fid = fid,
            title = title.trim(),
            authorName = author?.name?.trim().orEmpty().ifEmpty { "匿名" },
            authorId = authorid,
            authorAvatar = AppConfig.resolveUrl(base, author?.avatar.orEmpty()),
            boardName = board.trim(),
            tags = cleanTags,
            images = resolvedImages,
            likes = stats?.likes ?: 0,
            comments = stats?.comments ?: 0,
            views = stats?.views ?: 0,
            timestamp = resolveTimestamp(timestamp, time, postTime)
        )
    }

    private fun resolveTimestamp(iso: String, epochSec: Long, postEpochSec: Long): String {
        if (iso.isNotBlank()) return formatIsoDate(iso)
        val ts = if (epochSec > 0L) epochSec else postEpochSec
        if (ts > 0L) {
            return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ts * 1000L))
        }
        return ""
    }

    private fun formatIsoDate(iso: String): String {
        if (iso.length >= 16 && iso.contains('T')) {
            return iso.substring(0, 16).replace('T', ' ')
        }
        return iso
    }
}
