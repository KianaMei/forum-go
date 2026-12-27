package com.chunman.nativeapp

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.chunman.nativeapp.core.AppConfig
import com.chunman.nativeapp.core.CookieStore
import com.chunman.nativeapp.core.ForumHttpClient
import com.chunman.nativeapp.core.HistoryStore
import com.chunman.nativeapp.core.SettingsStore
import com.chunman.nativeapp.core.ShieldChallengeCoordinator
import com.chunman.nativeapp.core.TabStateSnapshotStore
import com.chunman.nativeapp.data.ForumRepository

class ChunmanApp : Application(), ImageLoaderFactory {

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
    lateinit var httpClient: ForumHttpClient
        private set
    lateinit var repository: ForumRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        AppConfig.initRuntimeUserAgent(this)
        settingsStore = SettingsStore(this)
        cookieStore = CookieStore(this, settingsStore)
        historyStore = HistoryStore(this)
        tabSnapshotStore = TabStateSnapshotStore(this)
        if (cookieStore.purgedPoisonedTemplateCookieOnStart) {
            tabSnapshotStore.clearSnapshot()
        }
        shieldCoordinator = ShieldChallengeCoordinator()
        httpClient = ForumHttpClient(settingsStore, cookieStore, shieldCoordinator)
        repository = ForumRepository(httpClient, settingsStore)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(httpClient.mediaClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(200L * 1024 * 1024)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }

    companion object {
        lateinit var instance: ChunmanApp
            private set
    }
}
