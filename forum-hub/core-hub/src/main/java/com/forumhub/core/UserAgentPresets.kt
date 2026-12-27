package com.forumhub.core

import android.content.Context
import android.webkit.WebSettings

data class UserAgentPreset(
    val id: String,
    val label: String,
    val userAgent: String
)

/**
 * Curated realistic Android Mobile Chrome User-Agent presets so multi-account identities
 * on the same site maintain distinct, internally consistent browser fingerprints.
 */
object UserAgentPresets {
    const val PRESET_SYSTEM_DEFAULT = "本机默认 WebView"
    const val PRESET_CUSTOM = "自定义 UA"

    val presets: List<UserAgentPreset> = listOf(
        UserAgentPreset(
            id = "pixel_9_pro",
            label = "Pixel 9 Pro · Chrome 134",
            userAgent = "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.6998.135 Mobile Safari/537.36"
        ),
        UserAgentPreset(
            id = "s25_ultra",
            label = "Galaxy S25 Ultra · Chrome 133",
            userAgent = "Mozilla/5.0 (Linux; Android 15; SM-S938B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.6943.137 Mobile Safari/537.36"
        ),
        UserAgentPreset(
            id = "xiaomi_15",
            label = "Xiaomi 15 · Chrome 132",
            userAgent = "Mozilla/5.0 (Linux; Android 15; 24129PN74C) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/132.0.6834.163 Mobile Safari/537.36"
        ),
        UserAgentPreset(
            id = "oneplus_13",
            label = "OnePlus 13 · Chrome 131",
            userAgent = "Mozilla/5.0 (Linux; Android 15; PJZ110) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.200 Mobile Safari/537.36"
        ),
        UserAgentPreset(
            id = "oppo_find_x8",
            label = "Find X8 Pro · Chrome 130",
            userAgent = "Mozilla/5.0 (Linux; Android 15; PKC110) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.6723.107 Mobile Safari/537.36"
        ),
        UserAgentPreset(
            id = "vivo_x200",
            label = "vivo X200 Pro · Chrome 129",
            userAgent = "Mozilla/5.0 (Linux; Android 15; V2405A) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/129.0.6668.100 Mobile Safari/537.36"
        ),
        UserAgentPreset(
            id = "pixel_8",
            label = "Pixel 8 · Chrome 128",
            userAgent = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.6613.146 Mobile Safari/537.36"
        ),
        UserAgentPreset(
            id = "s24_plus",
            label = "Galaxy S24+ · Chrome 127",
            userAgent = "Mozilla/5.0 (Linux; Android 14; SM-S9260) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/127.0.6533.103 Mobile Safari/537.36"
        )
    )

    private const val FALLBACK_UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    @Volatile
    private var cachedDeviceUa: String = ""

    fun systemWebViewUserAgent(context: Context): String {
        val current = cachedDeviceUa
        if (current.isNotBlank()) return current
        val resolved = runCatching { WebSettings.getDefaultUserAgent(context) }
            .getOrNull()
            ?.trim()
            .orEmpty()
            .ifBlank { FALLBACK_UA }
        cachedDeviceUa = resolved
        return resolved
    }

    /**
     * Picks a realistic preset not currently used by sibling accounts on the same site.
     */
    fun pickDistinctPreset(usedUserAgents: Collection<String>): UserAgentPreset {
        val used = usedUserAgents.map { it.trim() }.toHashSet()
        val unused = presets.filter { it.userAgent !in used }
        return if (unused.isNotEmpty()) {
            unused.random()
        } else {
            presets.random()
        }
    }

    fun shortLabelFor(userAgent: String, storedPresetName: String = ""): String {
        if (storedPresetName.isNotBlank()) return storedPresetName
        val preset = presets.firstOrNull { it.userAgent == userAgent }
        if (preset != null) return preset.label
        val chromeVer = Regex("""Chrome/(\d+)""").find(userAgent)?.groupValues?.getOrNull(1)
        val androidVer = Regex("""Android\s+([\d.]+)""").find(userAgent)?.groupValues?.getOrNull(1)
        return when {
            chromeVer != null && androidVer != null -> "Android $androidVer · Chrome $chromeVer"
            chromeVer != null -> "Chrome $chromeVer"
            else -> PRESET_CUSTOM
        }
    }
}
