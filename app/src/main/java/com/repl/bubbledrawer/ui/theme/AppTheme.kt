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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
    // "跟随系统" follows the *actual* system appearance. The value is re-read on every
    // composition (so it can never go stale) and [systemNightTick] forces a recomposition
    // whenever the system setting changes or the app comes back to the foreground.
    val context = LocalView.current.context
    val systemNightTick = rememberSystemNightTick(context)
    // Reading the tick subscribes this scope to it; the value itself is only a change signal.
    val systemNight = resolveSystemNight(context, systemNightTick)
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
 * Change signal for the system appearance: bumped whenever a relevant Settings value
 * changes, the configuration changes, or the host returns to the foreground.
 *
 * The value itself is *not* the appearance — callers re-read the real state on each
 * composition (see [resolveSystemNight]), so a wrong/partial setting can never stick.
 *
 * `dark_mode_enable` is watched purely as a trigger: on HyperOS it flips even when the
 * time schedule keeps the system light, which is exactly what we need to notice the user
 * touched the switch.
 */
@Composable
private fun rememberSystemNightTick(context: android.content.Context): Int {
    var tick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(context, lifecycleOwner) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                tick++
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
        // A time-based schedule flips the appearance without touching those keys, so also
        // refresh on every resume and on configuration changes.
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        val callbacks = object : android.content.ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
                tick++
            }

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = Unit
        }
        context.applicationContext.registerComponentCallbacks(callbacks)
        onDispose {
            runCatching { cr.unregisterContentObserver(observer) }
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            runCatching { context.applicationContext.unregisterComponentCallbacks(callbacks) }
        }
    }
    return tick
}

/**
 * Reads the current system appearance, subscribing to [tick] so the caller recomposes
 * when it changes. Always a fresh read — never a cached boolean.
 */
private fun resolveSystemNight(context: android.content.Context, tick: Int): Boolean {
    // Reference the tick so this read is tied to the change signal.
    @Suppress("UNUSED_EXPRESSION")
    tick
    return SystemNightMode.isSystemNight(context)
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
