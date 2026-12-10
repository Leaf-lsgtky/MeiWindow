package com.repl.bubbledrawer.ui.theme

import android.content.Context
import android.content.res.Configuration
import android.provider.Settings

/**
 * Reads the real, current system appearance (light vs dark).
 *
 * On HyperOS/MIUI the system dark mode is NOT expressed through AOSP's
 * Configuration.uiMode: even the system Settings app itself reports `nrml` while it
 * visibly renders dark. The only authoritative switch there is
 * `Settings.System "dark_mode_enable"` (verified on device: toggling 深色模式 in
 * Settings → 显示与亮度 flips it 1/0 and the whole system repaints).
 *
 * Order of preference:
 *  1. HyperOS/MIUI: `dark_mode_enable` (1 = dark, 0 = light) — exact match to the UI.
 *  2. AOSP: `Settings.Secure ui_night_mode` (2 = dark, 1 = light, 0 = auto).
 *  3. AOSP auto: Configuration.uiMode night bit from the system resources.
 */
object SystemNightMode {

    fun isSystemNight(context: Context): Boolean {
        val cr = context.contentResolver

        // 1) HyperOS / MIUI dedicated switch.
        val miui = runCatching {
            Settings.System.getInt(cr, "dark_mode_enable")
        }.getOrNull()
        if (miui != null) return miui == 1

        // 2) AOSP explicit night mode.
        val aosp = runCatching {
            Settings.Secure.getInt(cr, "ui_night_mode")
        }.getOrNull()
        when (aosp) {
            2 -> return true
            1 -> return false
        }

        // 3) Auto: fall back to the global night bit.
        val sysConfig = android.content.res.Resources.getSystem().configuration
        return (sysConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }
}
