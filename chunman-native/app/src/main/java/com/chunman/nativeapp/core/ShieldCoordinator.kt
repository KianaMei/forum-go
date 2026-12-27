package com.chunman.nativeapp.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

class ShieldChallengeException(
    val challengeUrl: String,
    val reason: String = "安全验证",
    message: String = "触发站点安全盾（$reason），需要通过验证通道放行"
) : IOException(message)

data class ShieldPromptEvent(
    val id: Long,
    val url: String,
    val reason: String
)

object ShieldDetector {

    private val discuzNormalMarkers = listOf(
        "discuz_uid",
        "ainuo_vtitle",
        "ainuoloadmore",
        "class=\"bbs_bm\"",
        "class=\"postlist",
        "id=\"nv_forum\"",
        "\"success\":true",
        "\"success\":false"
    )

    private val cloudflareStrongMarkers = listOf(
        "cdn-cgi/challenge-platform",
        "challenges.cloudflare.com",
        "cf-browser-verification",
        "cf-challenge-running",
        "_cf_chl_opt",
        "__cf_chl_tk",
        "cf-turnstile",
        "attention required! | cloudflare",
        "checking if the site connection is secure",
        "verify you are human",
        "enable javascript and cookies to continue",
        "正在验证您是否是真人"
    )

    private val wafStrongMarkers = listOf(
        "safeline",
        "sl-challenge",
        "chaitin",
        "雷池",
        "btwaf",
        "bt_waf",
        "宝塔防火墙",
        "acw_sc__v2",
        "jsl_clearance",
        "__jsluid",
        "ddos-guard",
        "captcha-bypass"
    )

    fun detectShieldReason(
        statusCode: Int,
        cfMitigated: String?,
        contentType: String?,
        bodySample: String
    ): String? {
        if (!cfMitigated.isNullOrBlank()) {
            return "Cloudflare 验证 ($cfMitigated)"
        }
        val lower = bodySample.lowercase()
        val looksNormalDiscuz = discuzNormalMarkers.any { lower.contains(it) }

        if (!looksNormalDiscuz) {
            if (cloudflareStrongMarkers.any { lower.contains(it) }) {
                return "Cloudflare 人机验证"
            }
            if ((lower.contains("<title>just a moment") || lower.contains("just a moment...")) &&
                (statusCode == 403 || statusCode == 503 || lower.contains("cloudflare") || lower.contains("ray id"))
            ) {
                return "Cloudflare 人机验证"
            }
            if (lower.contains("请稍候") && (lower.contains("cloudflare") || lower.contains("cdn-cgi"))) {
                return "Cloudflare 人机验证"
            }
            if (wafStrongMarkers.any { lower.contains(it) }) {
                return "站点防火墙 / WAF 验证"
            }
            val isHtml = contentType.isNullOrBlank() ||
                contentType.contains("text/html", ignoreCase = true) ||
                contentType.contains("text/plain", ignoreCase = true) ||
                lower.trimStart().startsWith("<!doctype html") ||
                lower.trimStart().startsWith("<html")
            if (isHtml && statusCode in setOf(403, 429, 503)) {
                val hasVerifyCue = lower.contains("人机验证") ||
                    lower.contains("安全验证") ||
                    lower.contains("正在安全检测") ||
                    lower.contains("访问验证") ||
                    lower.contains("防火墙") ||
                    lower.contains("cloudflare") ||
                    lower.contains("challenge") ||
                    lower.contains("captcha") ||
                    lower.contains("blocked") ||
                    lower.contains("access denied")
                if (hasVerifyCue) {
                    return "站点安全拦截 (HTTP $statusCode)"
                }
            }
        }
        return null
    }

    fun isChallengePageSnapshot(title: String, htmlSample: String): Boolean {
        val combined = "$title\n$htmlSample".lowercase()
        if (discuzNormalMarkers.any { combined.contains(it) }) return false
        return title.contains("Just a moment", ignoreCase = true) ||
            title.contains("Attention Required", ignoreCase = true) ||
            title.contains("请稍候", ignoreCase = true) ||
            title.contains("安全验证", ignoreCase = true) ||
            cloudflareStrongMarkers.any { combined.contains(it) } ||
            wafStrongMarkers.any { combined.contains(it) }
    }

    fun isDesktopTemplateHtml(html: String): Boolean {
        if (html.isBlank()) return false
        val hasMobileMarkers = html.contains("ainuo_vtitle") ||
            html.contains("ainuoloadmore") ||
            html.contains("div class=\"plc\" id=\"pid")
        if (hasMobileMarkers) return false
        return html.contains("template/chunman/deancss") ||
            html.contains("style_8_common.css") ||
            html.contains("id=\"nv_forum\"")
    }
}

class ShieldChallengeCoordinator {

    private val seq = AtomicLong(0L)
    private val _pendingPrompt = MutableStateFlow<ShieldPromptEvent?>(null)
    val pendingPrompt: StateFlow<ShieldPromptEvent?> = _pendingPrompt.asStateFlow()

    private val _verifiedTick = MutableStateFlow(0)
    val verifiedTick: StateFlow<Int> = _verifiedTick.asStateFlow()

    @Volatile
    var isVerifyScreenOpen: Boolean = false

    @Volatile
    private var lastDismissedAtMs: Long = 0L

    fun notifyChallenge(url: String, reason: String) {
        if (isVerifyScreenOpen) return
        val now = System.currentTimeMillis()
        if (now - lastDismissedAtMs < DISMISS_COOLDOWN_MS) return
        if (_pendingPrompt.value != null) return
        _pendingPrompt.value = ShieldPromptEvent(
            id = seq.incrementAndGet(),
            url = url,
            reason = reason
        )
    }

    fun consumePrompt(id: Long) {
        if (_pendingPrompt.value?.id == id) {
            _pendingPrompt.value = null
        }
    }

    fun markScreenOpened() {
        isVerifyScreenOpen = true
        _pendingPrompt.value = null
    }

    fun markScreenClosed(verified: Boolean) {
        isVerifyScreenOpen = false
        _pendingPrompt.value = null
        if (verified) {
            lastDismissedAtMs = 0L
            _verifiedTick.value += 1
        } else {
            lastDismissedAtMs = System.currentTimeMillis()
        }
    }

    companion object {
        private const val DISMISS_COOLDOWN_MS = 6_000L
    }
}
