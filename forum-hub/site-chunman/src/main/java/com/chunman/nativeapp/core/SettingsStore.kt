package com.chunman.nativeapp.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsStore(
    context: Context,
    prefsName: String = "chunman_settings"
) {
    private val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    private val _selectedLine = MutableStateFlow(
        ForumLine.fromKey(prefs.getString(KEY_LINE, ForumLine.INTERNATIONAL.key))
    )
    val selectedLine: StateFlow<ForumLine> = _selectedLine.asStateFlow()

    private val _customBaseUrl = MutableStateFlow(
        prefs.getString(KEY_CUSTOM_DOMAIN, "")?.trim().orEmpty()
    )
    val customBaseUrl: StateFlow<String> = _customBaseUrl.asStateFlow()

    private val _themeMode = MutableStateFlow(
        AppThemeMode.fromKey(prefs.getString(KEY_THEME, AppThemeMode.SYSTEM.key))
    )
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _readerFontScale = MutableStateFlow(
        prefs.getFloat(KEY_FONT_SCALE, 1.0f).coerceIn(0.75f, 1.5f)
    )
    val readerFontScale: StateFlow<Float> = _readerFontScale.asStateFlow()

    private val _securityCheckEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_SECURITY_CHECK, true)
    )
    val securityCheckEnabled: StateFlow<Boolean> = _securityCheckEnabled.asStateFlow()

    private val _vpnUrl = MutableStateFlow(
        prefs.getString(KEY_VPN_URL, AppConfig.DEFAULT_VPN_URL).orEmpty()
            .ifBlank { AppConfig.DEFAULT_VPN_URL }
    )
    val vpnUrl: StateFlow<String> = _vpnUrl.asStateFlow()

    fun activeBaseUrl(): String {
        val custom = _customBaseUrl.value.trim().trimEnd('/')
        if (custom.startsWith("http://") || custom.startsWith("https://")) {
            return custom
        }
        return _selectedLine.value.baseUrl
    }

    fun setLine(line: ForumLine) {
        _selectedLine.value = line
        prefs.edit().putString(KEY_LINE, line.key).apply()
    }

    fun setCustomBaseUrl(url: String) {
        val cleaned = url.trim().trimEnd('/')
        _customBaseUrl.value = cleaned
        prefs.edit().putString(KEY_CUSTOM_DOMAIN, cleaned).apply()
    }

    fun setThemeMode(mode: AppThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_THEME, mode.key).apply()
    }

    fun setReaderFontScale(scale: Float) {
        val clamped = scale.coerceIn(0.75f, 1.5f)
        _readerFontScale.value = clamped
        prefs.edit().putFloat(KEY_FONT_SCALE, clamped).apply()
    }

    fun setSecurityCheckEnabled(enabled: Boolean) {
        _securityCheckEnabled.value = enabled
        prefs.edit().putBoolean(KEY_SECURITY_CHECK, enabled).apply()
    }

    fun saveVpnUrl(url: String) {
        val trimmed = url.trim()
        if (trimmed.isNotEmpty()) {
            _vpnUrl.value = trimmed
            prefs.edit().putString(KEY_VPN_URL, trimmed).apply()
        }
    }

    companion object {
        private const val KEY_LINE = "selected_line"
        private const val KEY_CUSTOM_DOMAIN = "custom_domain"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_FONT_SCALE = "reader_font_scale"
        private const val KEY_SECURITY_CHECK = "security_check_enabled"
        private const val KEY_VPN_URL = "vpn_url"
    }
}
