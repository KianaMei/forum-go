package com.forumhub.nativeapp

import android.app.Application
import android.net.Uri
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.key.Keyer
import coil.memory.MemoryCache
import coil.request.Options
import com.forumhub.core.AccountVault
import com.forumhub.core.HubAppInfo
import com.forumhub.core.HubMediaRouter
import okhttp3.HttpUrl
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HubApplication : Application(), ImageLoaderFactory {

    lateinit var accountVault: AccountVault
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        HubAppInfo.versionName = BuildConfig.VERSION_NAME
        HubAppInfo.versionCode = BuildConfig.VERSION_CODE
        HubAppInfo.applicationId = BuildConfig.APPLICATION_ID
        HubAppInfo.buildType = BuildConfig.BUILD_TYPE

        installCrashRecorder()

        accountVault = AccountVault(this)
        SiteRegistry.modules.forEach { module ->
            module.initSite(this, accountVault)
        }
        HubMediaRouter.registerModules(SiteRegistry.modules) {
            accountVault.getActiveSiteId(SiteRegistry.defaultSite.siteId)
        }
        HubShortcuts.refreshDynamicShortcuts(this)
    }

    private fun installCrashRecorder() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val report = "[$ts] Thread=${thread.name} v=${BuildConfig.VERSION_NAME} (${BuildConfig.BUILD_TYPE})\n$sw"
                File(filesDir, "last_crash.txt").writeText(report)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .callFactory(HubMediaRouter.callFactory())
            .components {
                add(AccountScopedUrlKeyer())
                add(AccountScopedUriKeyer())
                add(AccountScopedHttpUrlKeyer())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .bitmapFactoryMaxParallelism(4)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.28)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_hub_image_cache"))
                    .maxSizeBytes(320L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }

    /**
     * Scopes Coil memory & disk cache keys by active (siteId, accountId) so authenticated
     * avatars / paid attachment previews never leak between accounts on the same site.
     */
    private class AccountScopedUrlKeyer : Keyer<String> {
        override fun key(data: String, options: Options): String? {
            if (!data.startsWith("http://", ignoreCase = true) &&
                !data.startsWith("https://", ignoreCase = true)
            ) {
                return null
            }
            return "${HubMediaRouter.cacheScopeForUrl(data)}|$data"
        }
    }

    private class AccountScopedUriKeyer : Keyer<Uri> {
        override fun key(data: Uri, options: Options): String? {
            val scheme = data.scheme.orEmpty()
            if (!scheme.equals("http", ignoreCase = true) && !scheme.equals("https", ignoreCase = true)) {
                return null
            }
            val raw = data.toString()
            return "${HubMediaRouter.cacheScopeForUrl(raw)}|$raw"
        }
    }

    private class AccountScopedHttpUrlKeyer : Keyer<HttpUrl> {
        override fun key(data: HttpUrl, options: Options): String {
            val raw = data.toString()
            return "${HubMediaRouter.cacheScopeForUrl(raw)}|$raw"
        }
    }

    companion object {
        lateinit var instance: HubApplication
            private set
    }
}
