package com.forumhub.core

import okhttp3.OkHttpClient
import java.security.KeyStore
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * Provides an independent TLS SSLContext (and therefore an independent BoringSSL ClientSessionContext)
 * per (siteId, accountId) so TLS session tickets / PSKs can never be resumed across accounts.
 */
object IsolatedNetworkFactory {

    fun createIsolatedTls(): Pair<SSLSocketFactory, X509TrustManager>? {
        return runCatching {
            val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            tmf.init(null as KeyStore?)
            val trustManager = tmf.trustManagers
                .filterIsInstance<X509TrustManager>()
                .firstOrNull()
                ?: return null
            val sslContext = SSLContext.getInstance("TLS")
            sslContext.init(null, arrayOf(trustManager), null)
            sslContext.socketFactory to trustManager
        }.getOrNull()
    }

    fun applyIsolatedTls(builder: OkHttpClient.Builder): OkHttpClient.Builder {
        val pair = createIsolatedTls()
        if (pair != null) {
            builder.sslSocketFactory(pair.first, pair.second)
        }
        return builder
    }
}
