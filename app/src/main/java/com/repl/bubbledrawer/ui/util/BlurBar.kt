package com.repl.bubbledrawer.ui.util

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Glass host plumbing (Miuix 0.9.5-rc02).
 *
 * Two sampling layers, exactly like the migration guide:
 *  - a **page backdrop** recorded around the whole page, consumed by `GlassDialog`,
 *    `GlassBottomSheet`, `GlassDropdownPreference` and popups (`LocalPageBackdrop`);
 *  - a **content backdrop** recorded by each page's scroll container, consumed by
 *    `GlassTopAppBar` (`LocalTopAppBarBackdrop`).
 *
 * The glass components themselves must never be recorded into the layer they sample —
 * [PageHost] keeps the popup host outside the recorded box, and every page passes
 * `popupHost = {}` to its inner `Scaffold`.
 */

/** App-level blur switch (the 背景模糊效果 setting); also gates backdrop creation. */
val LocalBlurEnabled = staticCompositionLocalOf { true }

/** Backdrop sampled by the top bar / navigation bar of the current page. */
val LocalTopAppBarBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/** Backdrop sampled by dialogs, sheets and dropdowns of the current page. */
val LocalPageBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/** True once a [PageHost] exists above the caller; nested hosts become no-ops. */
val LocalPageHostPresent = staticCompositionLocalOf { false }

/** Alpha applied to top-bar titles (wide-screen rail collapse uses it). */
val LocalTopAppBarTitleAlpha = staticCompositionLocalOf<() -> Float> { { 1f } }

/** Start inset supplied by a wide-screen navigation rail. */
val LocalTopBarStartInset = staticCompositionLocalOf<() -> Dp> { { 0.dp } }

/** Extra top inset for pages whose top bar is overlapped by a collapsed rail capsule. */
val LocalTopBarExtraTopInset = staticCompositionLocalOf<() -> Dp> { { 0.dp } }

/**
 * Legacy progressive-blur constants. Miuix 0.9.5 `GlassTopAppBar` now owns the band
 * (its own `ProgressiveBlurRadius` / `BandOverhang`), so these are kept only because the
 * shader math in [TopBarBlurRamp] is still unit-tested as documentation of the old curve.
 */
object TopBarBlurConfig {
    const val BlurRadius: Float = 15f
    const val GradientCurve: Float = 10f
    const val SurfaceAlpha: Float = 0.3f
    val ScrollFadeDistance: Dp = 0.dp
}

/**
 * Creates a page backdrop. `backgroundColor` keeps the recording single-pass and opaque,
 * so transparent regions of the page never sample black.
 */
@Composable
fun rememberBlurBackdrop(enabled: Boolean = LocalBlurEnabled.current): LayerBackdrop? {
    if (!enabled || !isRuntimeShaderSupported()) return null
    val surfaceColor = MiuixTheme.colorScheme.surface
    return rememberLayerBackdrop(backgroundColor = surfaceColor)
}

/**
 * Root of every Compose page: a `Scaffold` whose popup host lives **outside** the recorded
 * page backdrop. Glass dialogs/sheets/dropdowns are hosted here, so they never sample the
 * layer they are drawn into.
 *
 * Nested calls are cheap no-ops: pages composed inside an existing host (the three pager
 * tabs inside MainActivity) simply render their content.
 */
@Composable
fun PageHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (LocalPageHostPresent.current) {
        Box(modifier = modifier) { content() }
        return
    }
    val pageBackdrop = rememberBlurBackdrop()
    CompositionLocalProvider(
        LocalPageBackdrop provides pageBackdrop,
        LocalPageHostPresent provides true,
    ) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (pageBackdrop != null) Modifier.layerBackdrop(pageBackdrop) else Modifier),
            ) {
                content()
            }
        }
    }
}

/**
 * Wraps a top bar so `GlassTopAppBar` / `GlassIconButton` inherit the page's content
 * backdrop through [LocalTopAppBarBackdrop]. `GlassTopAppBar` draws its own progressive
 * band; do not stack another blur layer here.
 */
@Composable
fun BlurredBar(
    backdrop: LayerBackdrop?,
    blurActive: Boolean = true,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalTopAppBarBackdrop provides backdrop.takeIf { blurActive && LocalBlurEnabled.current },
    ) {
        Box { content() }
    }
}

/**
 * Registers the draw output of this container as [backdrop]. Must be applied directly
 * after `.fillMaxSize()` and **before** any inset/padding modifier, so the sampled layer
 * keeps the full window bounds in landscape and while a rail animates.
 */
@Composable
fun Modifier.pageBackdrop(backdrop: LayerBackdrop?): Modifier =
    if (backdrop != null) this.layerBackdrop(backdrop) else this
