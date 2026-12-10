package com.repl.bubbledrawer.app

import android.app.UiModeManager
import android.content.Context
import top.yukonga.miuix.kmp.theme.ColorSchemeMode

/**
 * DEPRECATED — do not call.
 *
 * Changing the app-level night mode via UiModeManager flips Configuration.uiMode, which
 * recreates every Activity (none of them declare configChanges="uiMode"). Selecting a
 * theme in 外观与主题 therefore flashed the whole screen on every change. Miuix resolves
 * Light / Dark / Monet straight from the ColorSchemeMode passed to [BubbleDrawerTheme],
 * so the theme is now driven purely by Compose state and no uiMode change is needed.
 * The SystemUI panel gets the same choice through SettingsStore.setThemeMode.
 */
object AppNightMode {

    /**
     * AOSP's MODE_NIGHT_FOLLOW_SYSTEM (-1) is no longer exposed in the current SDK
     * stubs, but setApplicationNightMode still accepts it. MODE_NIGHT_AUTO (0) is
     * the time/sensor-driven mode and must not be used for "follow the system".
     */
    private const val MODE_NIGHT_FOLLOW_SYSTEM = -1

    private fun nightModeFor(themeMode: String): Int = when (themeMode) {
        ColorSchemeMode.Light.name, ColorSchemeMode.MonetLight.name -> UiModeManager.MODE_NIGHT_NO
        ColorSchemeMode.Dark.name, ColorSchemeMode.MonetDark.name -> UiModeManager.MODE_NIGHT_YES
        else -> MODE_NIGHT_FOLLOW_SYSTEM
    }

    fun apply(context: Context, themeMode: String) {
        runCatching {
            context.getSystemService(UiModeManager::class.java)
                ?.setApplicationNightMode(nightModeFor(themeMode))
        }
    }
}
