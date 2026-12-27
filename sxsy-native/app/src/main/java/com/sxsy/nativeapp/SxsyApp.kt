package com.sxsy.nativeapp

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.sxsy.nativeapp.core.AppConfig
import com.sxsy.nativeapp.core.CookieStore
import com.sxsy.nativeapp.core.HistoryStore
import com.sxsy.nativeapp.core.SettingsStore
import com.sxsy.nativeapp.core.ShieldChallengeCoordinator
import com.sxsy.nativeapp.core.SxsyHttpClient
import com.sxsy.nativeapp.core.TabStateSnapshotStore
import com.sxsy.nativeapp.data.SxsyRepository
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SxsyApp : Application(), ImageLoaderFactory {

    lateinit var settingsStore: SettingsStore
        private set
    lateinit var cookieStore: CookieStore
        private set
    lateinit var historyStore: HistoryStore
        private set
    lateinit var tabSnapshotStore: TabStateSnapshotStore
        private set
    lateinit var shieldCoordinator: ShieldChallengeCoordinator
        private set
    lateinit var httpClient: SxsyHttpClient
        private set
    lateinit var repository: SxsyRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        installCrashRecorder()
        AppConfig.initRuntimeUserAgent(this)
        settingsStore = SettingsStore(this)
        cookieStore = CookieStore(this, settingsStore)
        historyStore = HistoryStore(this)
        tabSnapshotStore = TabStateSnapshotStore(this)
        shieldCoordinator = ShieldChallengeCoordinator()
        httpClient = SxsyHttpClient(settingsStore, cookieStore, shieldCoordinator)
        repository = SxsyRepository(httpClient, settingsStore, cookieStore, shieldCoordinator)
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
            .okHttpClient(httpClient.mediaClient)
            .components {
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
                    .directory(cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }

    companion object {
        lateinit var instance: SxsyApp
            private set
    }
}
