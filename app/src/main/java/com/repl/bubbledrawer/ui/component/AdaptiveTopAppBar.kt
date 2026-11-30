package com.repl.bubbledrawer.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.repl.bubbledrawer.R
import com.repl.bubbledrawer.ui.util.LocalBlurEnabled
import com.repl.bubbledrawer.ui.util.LocalTopAppBarBackdrop
import com.repl.bubbledrawer.ui.util.LocalTopAppBarTitleAlpha
import com.repl.bubbledrawer.ui.util.rememberIsWideScreen
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.ChevronBackward
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * The single top-bar entry point for every page (Miuix 0.9.5-rc02).
 *
 * - Phone: collapsible large title; wide screen: pinned compact title.
 * - `GlassTopAppBar` replaces the old `TopAppBar` + hand-rolled `progressiveTextureBlur`
 *   stack — its progressive band, button pills and title blur are built in. The backdrop
 *   comes from [LocalTopAppBarBackdrop], which `BlurredBar` fills from the page's
 *   scroll-container recording.
 * - Back / action buttons must be `GlassIconButton` (`BackNavigationIcon` /
 *   `TopBarIconButton`), never the ordinary `IconButton`.
 */
@Composable
fun AdaptiveTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    expandable: Boolean = !rememberIsWideScreen(),
    scrollBehavior: ScrollBehavior? = null,
    isContentScrolled: Boolean? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
) {
    val backdrop = LocalTopAppBarBackdrop.current
    val blurEnabled = LocalBlurEnabled.current
    val resolvedBackdrop = backdrop.takeIf { blurEnabled }
    val surfaceColor = MiuixTheme.colorScheme.surface
    val bandBrush = remember(surfaceColor) { GlassTopAppBarDefaults.bandBrush(surfaceColor) }
    val titleAlpha = LocalTopAppBarTitleAlpha.current
    val resolvedContentScrolled by remember(scrollBehavior, isContentScrolled) {
        computedStateOf {
            val overscrolled = scrollBehavior?.state?.let { it.overscrollOffset < -1f } ?: false
            (isContentScrolled ?: (scrollBehavior?.state?.let { it.contentOffset < -1f } ?: false)) || overscrolled
        }
    }
    val actionsRow: @Composable RowScope.() -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
    }

    if (isContentScrolled != null) {
        GlassTopAppBar(
            title = title,
            isContentScrolled = resolvedContentScrolled,
            modifier = modifier,
            contentModifier = contentModifier,
            expandable = expandable,
            progressiveBlur = resolvedBackdrop != null,
            backdrop = resolvedBackdrop,
            scrollBehavior = scrollBehavior,
            bandBrush = bandBrush,
            titleAlpha = titleAlpha,
            navigationIcon = navigationIcon,
            actions = actionsRow,
            bottomContent = bottomContent,
        )
    } else {
        GlassTopAppBar(
            title = title,
            modifier = modifier,
            contentModifier = contentModifier,
            expandable = expandable,
            progressiveBlur = resolvedBackdrop != null,
            backdrop = resolvedBackdrop,
            scrollBehavior = scrollBehavior,
            bandBrush = bandBrush,
            titleAlpha = titleAlpha,
            navigationIcon = navigationIcon,
            actions = actionsRow,
            bottomContent = bottomContent,
        )
    }
}

/** Standard glass back button (`GlassIconButton` + `MiuixIcons.Glass.ChevronBackward`). */
@Composable
fun BackNavigationIcon(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutDirection = LocalLayoutDirection.current
    GlassIconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = MiuixIcons.Glass.ChevronBackward,
            contentDescription = stringResource(R.string.back),
            tint = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier
                .size(28.dp)
                .graphicsLayer {
                    if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                },
        )
    }
}

/** Standard top-bar action button: `GlassIconButton` with a 28.dp Glass icon. */
@Composable
fun TopBarIconButton(
    onClick: () -> Unit,
    glassIcon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    GlassIconButton(
        onClick = { if (enabled) onClick() },
        modifier = modifier,
    ) {
        Icon(
            imageVector = glassIcon,
            contentDescription = contentDescription,
            tint = if (enabled) {
                MiuixTheme.colorScheme.onSurface
            } else {
                MiuixTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            },
            modifier = Modifier.size(28.dp),
        )
    }
}
