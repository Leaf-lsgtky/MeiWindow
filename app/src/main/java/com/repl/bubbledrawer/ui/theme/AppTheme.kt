package com.repl.bubbledrawer.ui.theme

import android.app.Activity
import android.database.ContentObserver
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.repl.bubbledrawer.ui.util.LocalBlurEnabled
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * Single theme entry point for every Compose surface in this module — both Activities
 * AND the SystemUI overlay panel. Each host passes its resolved [themeMode]; the panel
 * follows the app's theme choice instead of being pinned to a light palette.
 *
 * [blurEnabled] is the app's 背景模糊效果 switch. It gates every backdrop (and therefore
 * every glass surface's sampling) through [LocalBlurEnabled].
 */
@Composable
fun BubbleDrawerTheme(
    themeMode: ColorSchemeMode = ColorSchemeMode.System,
    blurEnabled: Boolean = true,
    lightSurfaceColor: Color? = null,
    content: @Composable () -> Unit,
) {
    // "跟随系统" must follow the *system-wide* appearance. On HyperOS the system dark mode
    // never touches Configuration.uiMode (even Settings reports nrml while rendering dark),
    // so we read the HyperOS/MIUI switch via SystemNightMode and keep it fresh with a
    // ContentObserver: picking 深色/浅色 in system Settings then updates the app live,
    // without waiting for a restart.
    val context = LocalView.current.context
    val systemNight = rememberSystemNight(context)
    val effectiveMode = resolveSystemMode(themeMode, systemNight)
    val controller = remember(effectiveMode, lightSurfaceColor) {
        ThemeController(
            colorSchemeMode = effectiveMode,
            lightColors = if (lightSurfaceColor == null) {
                lightColorScheme()
            } else {
                lightColorScheme(surface = lightSurfaceColor)
            },
            darkColors = darkColorScheme(),
        )
    }

    MiuixTheme(controller = controller) {
        CompositionLocalProvider(LocalBlurEnabled provides blurEnabled) {
            BarAppearance()
            content()
        }
    }
}

/** Resolve the two "跟随系统" modes from the authoritative system appearance. */
private fun resolveSystemMode(themeMode: ColorSchemeMode, systemNight: Boolean): ColorSchemeMode {
    return when (themeMode) {
        ColorSchemeMode.System -> if (systemNight) ColorSchemeMode.Dark else ColorSchemeMode.Light
        ColorSchemeMode.MonetSystem -> if (systemNight) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight
        else -> themeMode
    }
}

/**
 * Observes the system dark-mode switch and re-emits whenever it changes, so a theme
 * switch in system Settings repaints every Compose surface immediately.
 *
 * Both Settings URIs are watched: the HyperOS/MIUI key and the AOSP one, whichever the
 * ROM actually uses.
 */
@Composable
private fun rememberSystemNight(context: android.content.Context): Boolean {
    var night by remember { mutableStateOf(SystemNightMode.isSystemNight(context)) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                night = SystemNightMode.isSystemNight(context)
            }
        }
        val cr = context.contentResolver
        runCatching {
            cr.registerContentObserver(
                Settings.System.getUriFor("dark_mode_enable"), false, observer)
        }
        runCatching {
            cr.registerContentObserver(
                Settings.Secure.getUriFor("ui_night_mode"), false, observer)
        }
        onDispose {
            runCatching { cr.unregisterContentObserver(observer) }
        }
    }
    return night
}

/**
 * True when the **resolved** Miuix scheme is dark.
 *
 * Never use `isSystemInDarkTheme()` for a visual decision in this app: the user can force
 * Light / Dark / Monet-* from 外观与主题, and then the system flag disagrees with what is on
 * screen — the status card used to go red-on-dark while the page was light.
 */
@Composable
fun isInDarkTheme(): Boolean = MiuixTheme.colorScheme.background.luminance() < 0.5f

/**
 * Both Activities go edge-to-edge, so they draw under the bars and the bar icon tint has
 * to follow the scheme miuix actually resolved.
 */
@Composable
private fun BarAppearance() {
    val view = LocalView.current
    val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val background = MiuixTheme.colorScheme.background
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        window.setBackgroundDrawable(ColorDrawable(background.toArgb()))
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
