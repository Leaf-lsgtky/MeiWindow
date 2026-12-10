package com.repl.bubbledrawer.ui.theme

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.provider.Settings

/**
 * Reads the *actual* current system appearance (light vs dark).
 *
 * Verified on a HyperOS device with 定时深色 enabled (19:00–07:00):
 * `Settings.System "dark_mode_enable"` is only the master switch — it stays 1 during the
 * day while the schedule keeps the system light. Using it to decide the appearance makes
 * "跟随系统" correct in the evening and wrong during the day (i.e. flaky over time).
 *
 * The global Configuration does track the real appearance in both cases
 * (`dumpsys uimode` mCurUiMode agrees), so it is the primary source.
 * AOSP's explicit `ui_night_mode` (1 = light, 2 = dark) still wins when set, which covers
 * ROMs that force one mode.
 */
object SystemNightMode {

    /** AOSP's explicit night mode: 1 = light, 2 = dark, 0/absent = auto. */
    fun explicitNightMode(context: Context): Int? = runCatching {
        Settings.Secure.getInt(context.contentResolver, "ui_night_mode")
    }.getOrNull()

    fun isSystemNight(context: Context): Boolean {
        val globalNight = (Resources.getSystem().configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        return when (explicitNightMode(context)) {
            2 -> true
            1 -> false
            else -> globalNight
        }
    }
}
