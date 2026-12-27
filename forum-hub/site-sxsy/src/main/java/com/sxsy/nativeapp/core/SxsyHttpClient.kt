package com.sxsy.nativeapp.core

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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

class AuthRequiredException(
    message: String = "尚香书苑需要登录后访问，请先完成登录或导入有效 Cookie"
) : IOException(message)

class CloudflareChallengeException(
    val challengeUrl: String,
    message: String = "触发 Cloudflare 人机验证，需要通过内置验证通道完成一次放行"
) : IOException(message)

class SxsyHttpClient(
    private val settingsStore: SettingsStore,
    private val cookieStore: CookieStore,
    private val shieldCoordinator: ShieldChallengeCoordinator,
    private val userAgentProvider: () -> String = { AppConfig.effectiveUserAgent() },
    private val acceptLanguageProvider: () -> String = { "zh-CN,zh;q=0.9" }
) {
    private val resilientDns = ResilientDns()
    private val apiPool = ConnectionPool(16, 5, TimeUnit.MINUTES)
    private val mediaPool = ConnectionPool(16, 5, TimeUnit.MINUTES)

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
            .addInterceptor(SxsyRequestInterceptor(inspectShield = true))
    ).build()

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
            .addInterceptor(SxsyRequestInterceptor(inspectShield = false))
    ).build()

    fun evictStaleConnections() {
        runCatching { apiPool.evictAll() }
        runCatching { mediaPool.evictAll() }
    }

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
                } catch (e: CloudflareChallengeException) {
                    throw e
                } catch (e: AuthRequiredException) {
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

            // Automatic failover between sxsy33.com and sxsy31.com when custom domain is blank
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
                        // Preserve original error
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

        private fun alternateOfficialLine(failedHost: String): SxsyLine? {
            val primaryHost = SxsyLine.PRIMARY.baseUrl.toHttpUrlOrNull()?.host
            val backupHost = SxsyLine.BACKUP.baseUrl.toHttpUrlOrNull()?.host
            return when {
                failedHost.equals(primaryHost, ignoreCase = true) -> SxsyLine.BACKUP
                failedHost.equals(backupHost, ignoreCase = true) -> SxsyLine.PRIMARY
                else -> null
            }
        }
    }

    private inner class SxsyRequestInterceptor(
        private val inspectShield: Boolean
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val original = chain.request()
            val isForum = isTargetForumHost(original.url.host)
            val builder = original.newBuilder()
                .header("User-Agent", userAgentProvider())
                .header("Accept-Language", acceptLanguageProvider())

            if (isForum && original.header("Referer") == null) {
                builder.header("Referer", settingsStore.activeBaseUrl() + "/")
            }

            val response = chain.proceed(builder.build())

            if (inspectShield && isForum) {
                val cfMitigated = response.header("cf-mitigated")
                val contentType = response.header("Content-Type")
                val isHtml = contentType.isNullOrBlank() ||
                    contentType.contains("text/html", ignoreCase = true) ||
                    contentType.contains("application/xhtml", ignoreCase = true)
                val shouldInspect = !cfMitigated.isNullOrBlank() ||
                    response.code in setOf(403, 429, 503, 520, 521, 522, 525, 526) ||
                    (isHtml && response.code == 200 && (response.body?.contentLength() ?: 0L) in 1L..24_000L)

                if (shouldInspect) {
                    val sample = runCatching { response.peekBody(65536L).string() }.getOrDefault("")
                    val reason = ShieldDetector.detectShieldReason(
                        statusCode = response.code,
                        cfMitigated = cfMitigated,
                        contentType = contentType,
                        bodySample = sample
                    )
                    if (reason != null) {
                        val challengeUrl = response.request.url.toString()
                        response.close()
                        shieldCoordinator.notifyChallenge(challengeUrl, reason)
                        throw CloudflareChallengeException(
                            challengeUrl = challengeUrl,
                            message = "触发安全验证（$reason），需要通过验证通道完成一次放行"
                        )
                    }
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
    }
}
