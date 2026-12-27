package com.forumhub.nativeapp

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.forumhub.core.SiteModule
import com.sxsy.nativeapp.SxsySiteModule

object HubShortcuts {
    const val ACTION_OPEN_SITE = "com.forumhub.nativeapp.ACTION_OPEN_SITE"
    const val ACTION_OPEN_HUB_SEARCH = "com.forumhub.nativeapp.ACTION_OPEN_HUB_SEARCH"
    const val EXTRA_SITE_ID = "extra_site_id"

    private fun shortcutIconResFor(site: SiteModule): Int {
        return when (site.siteId) {
            SxsySiteModule.SITE_ID -> R.drawable.ic_shortcut_sxsy
            else -> site.logoResId
        }
    }

    fun buildSiteIntent(context: Context, siteId: String): Intent {
        return Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_SITE
            putExtra(EXTRA_SITE_ID, siteId)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
    }

    fun buildHubSearchIntent(context: Context): Intent {
        return Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_HUB_SEARCH
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
    }

    private val STATIC_SHORTCUT_SITE_IDS = setOf("sxsy", "chunman")

    fun refreshDynamicShortcuts(context: Context) {
        runCatching {
            // Static shortcuts in res/xml/shortcuts.xml already cover sxsy, chunman, and hub_search.
            // Dynamically publish only newly added future site modules so launcher long-press has zero duplicates.
            val dynamicSites = SiteRegistry.modules.filter { it.siteId !in STATIC_SHORTCUT_SITE_IDS }
            val list = dynamicSites.mapIndexed { idx, site ->
                ShortcutInfoCompat.Builder(context, "dyn_site_${site.siteId}")
                    .setShortLabel(site.displayName)
                    .setLongLabel("直达${site.displayName}")
                    .setIcon(IconCompat.createWithResource(context, shortcutIconResFor(site)))
                    .setIntent(buildSiteIntent(context, site.siteId))
                    .setRank(idx)
                    .build()
            }
            ShortcutManagerCompat.setDynamicShortcuts(context, list)
        }
    }

    fun pinSiteShortcut(context: Context, site: SiteModule) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            Toast.makeText(context, "当前桌面不支持创建固定快捷方式", Toast.LENGTH_SHORT).show()
            return
        }
        val info = ShortcutInfoCompat.Builder(context, "pin_site_${site.siteId}")
            .setShortLabel(site.displayName)
            .setLongLabel("直达${site.displayName}")
            .setIcon(IconCompat.createWithResource(context, shortcutIconResFor(site)))
            .setIntent(buildSiteIntent(context, site.siteId))
            .build()
        val ok = runCatching {
            ShortcutManagerCompat.requestPinShortcut(context, info, null)
        }.getOrDefault(false)
        Toast.makeText(
            context,
            if (ok) "已向桌面发送「${site.displayName}」快捷方式请求" else "创建桌面快捷方式失败",
            Toast.LENGTH_SHORT
        ).show()
    }
}
