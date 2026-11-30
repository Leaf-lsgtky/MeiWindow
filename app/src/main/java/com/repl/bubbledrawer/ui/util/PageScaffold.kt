package com.repl.bubbledrawer.ui.util

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.repl.bubbledrawer.ui.component.AdaptiveTopAppBar
import com.repl.bubbledrawer.ui.component.BackNavigationIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold

/**
 * Standard glass page frame for Miuix 0.9.5-rc02:
 * - [PageHost] keeps the popup host outside the recorded page backdrop;
 * - `GlassTopAppBar` (via [AdaptiveTopAppBar]) with a content-sampled progressive band;
 * - LazyColumn carries `scrollEndHaptic + overScrollVertical + nestedScroll`;
 * - `contentPadding` sets top only (plus the wide-screen side inset); pages close with
 *   [PageBottomSpacer];
 * - secondary pages get horizontal cutout padding; the 3 pager tabs pass their bottom bar
 *   height through [extraBottomPadding].
 */
@Composable
fun PageScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    extraBottomPadding: Dp = 0.dp,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberBlurBackdrop()

    PageHost(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            floatingActionButton = floatingActionButton,
            // Dialogs render in PageHost's popup slot, never inside the recorded page layer.
            popupHost = {},
            topBar = {
                BlurredBar(backdrop = backdrop) {
                    AdaptiveTopAppBar(
                        title = title,
                        scrollBehavior = scrollBehavior,
                        navigationIcon = {
                            if (onBack != null) {
                                BackNavigationIcon(onClick = onBack)
                            }
                        },
                        actions = actions,
                    )
                }
            },
            contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Horizontal),
        ) { innerPadding ->
            val direction = LocalLayoutDirection.current
            val side = contentSidePadding()
            val contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(direction) + side,
                top = innerPadding.calculateTopPadding() + 8.dp,
                end = innerPadding.calculateEndPadding(direction) + side,
                bottom = if (extraBottomPadding > 0.dp) innerPadding.calculateBottomPadding() + extraBottomPadding else 0.dp,
            )

            LazyColumn(
                overscrollEffect = null,
                modifier = Modifier
                    .fillMaxSize()
                    .pageBackdrop(backdrop)
                    .horizontalCutoutPadding()
                    .pageScroll(scrollBehavior),
                contentPadding = contentPadding,
                content = content,
            )
        }
    }
}
