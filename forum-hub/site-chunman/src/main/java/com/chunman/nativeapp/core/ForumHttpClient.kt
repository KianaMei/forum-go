package com.chunman.nativeapp.core

import com.forumhub.core.IsolatedNetworkFactory
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.EOFException
import java.io.IOException
import java.net.ConnectException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

class HijackDetectedException(
    val url: String,
    val expectedKey: String,
    val actualKey: String?
) : IOException("防劫持校验失败 (check-key 不匹配)，可能触发 DNS 污染或运营商劫持")

class ForumHttpClient(
    private val settingsStore: SettingsStore,
    private val cookieStore: CookieStore,
    private val shieldCoordinator: ShieldChallengeCoordinator,
    private val userAgentProvider: () -> String = { AppConfig.effectiveUserAgent() },
    private val acceptLanguageProvider: () -> String = { "zh-CN,zh;q=0.9" }
) {
    private val resilientDns = ResilientDns()
    private val apiPool = ConnectionPool(16, 5, TimeUnit.MINUTES)
    private val mediaPool = ConnectionPool(16, 5, TimeUnit.MINUTES)

    /**
     * Client for forum HTML / JSON APIs with resilient DNS, transient GET retry + dual-line failover,
     * and anti-hijack check-key verification.
     */
    val apiClient: OkHttpClient = IsolatedNetworkFactory.applyIsolatedTls(
        OkHttpClient.Builder()
            .dispatcher(Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = 16
            })
            .connectionPool(apiPool)
            .dns(resilientDns)
            .cookieJar(cookieStore)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor(TransientRetryInterceptor())
            .addInterceptor(ForumRequestInterceptor(verifyCheckKey = true))
    ).build()

    /**
     * Client for images & update checks: high per-host concurrency + resilient DNS for smooth 120fps scrolling.
     */
    val mediaClient: OkHttpClient = IsolatedNetworkFactory.applyIsolatedTls(
        OkHttpClient.Builder()
            .dispatcher(Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = 16
            })
            .connectionPool(mediaPool)
            .dns(resilientDns)
            .cookieJar(cookieStore)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor(ForumRequestInterceptor(verifyCheckKey = false))
    ).build()

    fun evictStaleConnections() {
        runCatching { apiPool.evictAll() }
        runCatching { mediaPool.evictAll() }
    }

    /**
     * Handles cold-start / OriginOS background-unfreeze / VPN-switch transient DNS failures:
     * 1) Retries system DNS up to 3 times with short backoff.
     * 2) Prefers IPv4 over IPv6 to avoid broken IPv6 blackholes.
     * 3) Falls back to last-known-good real IP (never Clash Fake-IP 198.18.0.0/15) if system DNS still fails.
     */
    private class ResilientDns : Dns {
        private data class CachedEntry(val addresses: List<InetAddress>, val savedAtMs: Long)
        private val cache = ConcurrentHashMap<String, CachedEntry>()

        override fun lookup(hostname: String): List<InetAddress> {
            var lastError: UnknownHostException? = null
            val delays = longArrayOf(0L, 250L, 600L)
            for (delayMs in delays) {
                if (delayMs > 0L) {
                    try {
                        Thread.sleep(delayMs)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        break
                    }
                }
                try {
                    val resolved = Dns.SYSTEM.lookup(hostname)
                    if (resolved.isNotEmpty()) {
                        val sorted = resolved.sortedBy { if (it is Inet4Address) 0 else 1 }
                        if (sorted.none { isFakeIp(it) }) {
                            cache[hostname] = CachedEntry(sorted, System.currentTimeMillis())
                        }
                        return sorted
                    }
                } catch (e: UnknownHostException) {
                    lastError = e
                }
            }

            val cached = cache[hostname]
            if (cached != null && System.currentTimeMillis() - cached.savedAtMs <= CACHE_TTL_MS) {
                return cached.addresses
            }
            throw lastError ?: UnknownHostException("Unable to resolve host \"$hostname\"")
        }

        private fun isFakeIp(addr: InetAddress): Boolean {
            if (addr !is Inet4Address) return false
            val b = addr.address
            val first = b[0].toInt() and 0xFF
            val second = b[1].toInt() and 0xFF
            return first == 198 && (second == 18 || second == 19)
        }

        companion object {
            private const val CACHE_TTL_MS = 15L * 60L * 1000L
        }
    }

    /**
     * Retries idempotent GET requests transparently on cold-start / resume / VPN-toggle transient errors,
     * and fails over automatically between official forum lines when DNS/connection fails completely.
     */
    private inner class TransientRetryInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            if (!request.method.equals("GET", ignoreCase = true)) {
                return chain.proceed(request)
            }

            val backoffs = longArrayOf(350L, 900L)
            var lastEx: IOException? = null

            for (attempt in 0..backoffs.size) {
                try {
                    return chain.proceed(request)
                } catch (e: ShieldChallengeException) {
                    throw e
                } catch (e: HijackDetectedException) {
                    throw e
                } catch (e: IOException) {
                    lastEx = e
                    if (!isTransientNetworkError(e) || attempt >= backoffs.size) {
                        break
                    }
                    evictStaleConnections()
                    try {
                        Thread.sleep(backoffs[attempt])
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        throw e
                    }
                }
            }

            // Last-resort automatic failover to the alternate official line when user didn't pin a custom domain
            val failed = lastEx ?: IOException("网络请求失败")
            if (isTransientNetworkError(failed) && settingsStore.customBaseUrl.value.isBlank()) {
                val altLine = alternateOfficialLine(request.url.host)
                val altHttpUrl = altLine?.baseUrl?.toHttpUrlOrNull()
                if (altLine != null && altHttpUrl != null) {
                    val rewrittenUrl = request.url.newBuilder()
                        .scheme(altHttpUrl.scheme)
                        .host(altHttpUrl.host)
                        .port(altHttpUrl.port)
                        .build()
                    val altRequest = request.newBuilder()
                        .url(rewrittenUrl)
                        .header("Referer", altLine.baseUrl + "/")
                        .build()
                    try {
                        evictStaleConnections()
                        val altResp = chain.proceed(altRequest)
                        if (altResp.isSuccessful) {
                            settingsStore.setLine(altLine)
                            return altResp
                        }
                        altResp.close()
                    } catch (_: IOException) {
                        // Keep original failure
                    }
                }
            }

            throw failed
        }

        private fun isTransientNetworkError(e: IOException): Boolean {
            return e is UnknownHostException ||
                e is ConnectException ||
                e is SocketTimeoutException ||
                e is SocketException ||
                e is EOFException ||
                e is SSLException
        }

        private fun alternateOfficialLine(failedHost: String): ForumLine? {
            val intlHost = ForumLine.INTERNATIONAL.baseUrl.toHttpUrlOrNull()?.host
            val defHost = ForumLine.DEFAULT.baseUrl.toHttpUrlOrNull()?.host
            return when {
                failedHost.equals(intlHost, ignoreCase = true) -> ForumLine.DEFAULT
                failedHost.equals(defHost, ignoreCase = true) -> ForumLine.INTERNATIONAL
                else -> null
            }
        }
    }

    private inner class ForumRequestInterceptor(
        private val verifyCheckKey: Boolean
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val original = chain.request()
            val nowTime = System.currentTimeMillis().toString()
            val isForum = isTargetForumHost(original.url.host)

            val builder = original.newBuilder()
                .header("User-Agent", userAgentProvider())
                .header("Accept-Language", acceptLanguageProvider())

            if (isForum) {
                if (original.header("Referer") == null) {
                    builder.header("Referer", settingsStore.activeBaseUrl() + "/")
                }
                if (verifyCheckKey && original.method.equals("GET", ignoreCase = true)) {
                    builder.header("nowtime", nowTime)
                }
            }

            val response = chain.proceed(builder.build())

            if (verifyCheckKey && isForum) {
                val cfMitigated = response.header("cf-mitigated")
                val contentType = response.header("Content-Type")
                val actualKey = response.header("check-key") ?: response.header("Check-Key")
                val shouldInspectForShield = !cfMitigated.isNullOrBlank() ||
                    response.code in setOf(403, 429, 503, 520, 521, 522, 525, 526) ||
                    (actualKey == null && isMainDocumentRequest(original.url.encodedPath) && shouldVerifyContentType(contentType))

                if (shouldInspectForShield) {
                    val sample = runCatching { response.peekBody(65536L).string() }.getOrDefault("")
                    val shieldReason = ShieldDetector.detectShieldReason(
                        statusCode = response.code,
                        cfMitigated = cfMitigated,
                        contentType = contentType,
                        bodySample = sample
                    )
                    if (shieldReason != null) {
                        val challengeUrl = response.request.url.toString()
                        response.close()
                        shieldCoordinator.notifyChallenge(challengeUrl, shieldReason)
                        throw ShieldChallengeException(
                            challengeUrl = challengeUrl,
                            reason = shieldReason
                        )
                    }
                }
            }

            if (verifyCheckKey &&
                isForum &&
                settingsStore.securityCheckEnabled.value &&
                original.method.equals("GET", ignoreCase = true) &&
                response.isSuccessful &&
                shouldVerifyContentType(response.header("Content-Type"))
            ) {
                val actualKey = response.header("check-key") ?: response.header("Check-Key")
                val expectedKey = md5("$nowTime${AppConfig.SECURITY_KEY}")
                if (actualKey != null && !actualKey.equals(expectedKey, ignoreCase = true)) {
                    response.close()
                    throw HijackDetectedException(
                        url = original.url.toString(),
                        expectedKey = expectedKey,
                        actualKey = actualKey
                    )
                }
                if (actualKey == null && isMainDocumentRequest(original.url.encodedPath)) {
                    response.close()
                    throw HijackDetectedException(
                        url = original.url.toString(),
                        expectedKey = expectedKey,
                        actualKey = null
                    )
                }
            }

            return response
        }

        private fun isTargetForumHost(host: String): Boolean {
            if (AppConfig.isForumHost(host)) return true
            val activeHost = runCatching {
                android.net.Uri.parse(settingsStore.activeBaseUrl()).host
            }.getOrNull()
            return !activeHost.isNullOrBlank() && host.equals(activeHost, ignoreCase = true)
        }

        private fun shouldVerifyContentType(contentType: String?): Boolean {
            if (contentType == null) return false
            val lower = contentType.lowercase()
            return lower.contains("text/html") || lower.contains("application/json")
        }

        private fun isMainDocumentRequest(path: String): Boolean {
            return path.endsWith(".php") || path == "/" || path.startsWith("/app/vue")
        }
    }

    companion object {
        fun md5(input: String): String {
            val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
