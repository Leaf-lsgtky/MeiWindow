package com.repl.bubbledrawer.ui.theme

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
 * AND the SystemUI overlay panel. The panel uses an explicit light mode and white
 * [lightSurfaceColor], while retaining this shared theme and blur infrastructure.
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
    val controller = remember(themeMode, lightSurfaceColor) {
        ThemeController(
            colorSchemeMode = themeMode,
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
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
