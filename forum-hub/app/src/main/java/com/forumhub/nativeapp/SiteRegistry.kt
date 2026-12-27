package com.forumhub.nativeapp

import com.chunman.nativeapp.ChunmanSiteModule
import com.forumhub.core.SiteModule
import com.sxsy.nativeapp.SxsySiteModule

/**
 * Single registry for all plugged-in site modules.
 * Adding a new site only requires creating a :site-xxx module implementing SiteModule
 * and adding it to this list.
 */
object SiteRegistry {
    val modules: List<SiteModule> = listOf(
        SxsySiteModule,
        ChunmanSiteModule
    )

    val defaultSite: SiteModule
        get() = modules.first()

    fun findById(siteId: String?): SiteModule? {
        if (siteId.isNullOrBlank()) return null
        return modules.firstOrNull { it.siteId.equals(siteId, ignoreCase = true) }
    }
}
