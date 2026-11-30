package com.repl.bubbledrawer.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.repl.bubbledrawer.R
import com.repl.bubbledrawer.data.AppRepository
import com.repl.bubbledrawer.pinyin.AppSearch
import com.repl.bubbledrawer.pinyin.BubbleApp
import com.repl.bubbledrawer.ui.component.AppIcon
import com.repl.bubbledrawer.ui.component.CardItem
import com.repl.bubbledrawer.ui.component.TopBarIconButton
import com.repl.bubbledrawer.ui.component.groupedCardItems
import com.repl.bubbledrawer.ui.util.LeadSpacer
import com.repl.bubbledrawer.ui.util.LocalBlurEnabled
import com.repl.bubbledrawer.ui.util.LocalTopBarExtraTopInset
import com.repl.bubbledrawer.ui.util.PageBottomSpacer
import com.repl.bubbledrawer.ui.util.PageScaffold
import com.repl.bubbledrawer.ui.util.horizontalCutoutPadding
import com.repl.bubbledrawer.xposed.SettingsUiState
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.Search

/**
 * 「手势黑名单」页：勾上的应用在前台时，角落手势**什么都不做**。
 *
 * 用户 2026-10-18：「在启用角落手势下面加一个手势黑名单和横屏时需滑动两次才打开的开关」。
 * 场景很实在：看视频、玩游戏时手指贴边，角落手势会误触发把扇形弹出来。
 *
 * 判定在 `CornerInputMonitor.openFan` 里（进扇形前查一次前台包名），这页只负责写值；
 * 名单的编解码是纯函数 `encodeFanBlacklist` / `decodeFanBlacklist`（有单测）。
 * 页面结构照搬「轻量打开」的选应用页，保持一致的手感（搜索、图标、开关行）。
 *
 * 搜索走 miuix 0.9.5 的 [GlassSearchOverlay]：查询、焦点、返回键都由它自己持有，
 * 结果列表在它内部记录并采样，因此不进入页面 backdrop。
 */
@Composable
fun GestureBlacklistScreen(
    state: SettingsUiState,
    actions: SettingsActions,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val snap = state.snapshot
    val selected = remember(snap.fanBlacklist) { snap.fanBlacklist }
    var searching by remember { mutableStateOf(false) }
    val apps by produceState(initialValue = emptyList<BubbleApp>()) {
        value = runCatching { AppRepository(context).all().toList() }
            .getOrDefault(emptyList())
    }

    PageScaffold(
        title = stringResource(R.string.gesture_blacklist),
        onBack = onBack,
        actions = {
            TopBarIconButton(
                onClick = { searching = true },
                glassIcon = MiuixIcons.Glass.Search,
                contentDescription = stringResource(R.string.search),
            )
        },
    ) {
        item(key = "count") {
            SmallTitle(text = stringResource(R.string.gesture_blacklist_count_selected, selected.size))
        }
        if (apps.isEmpty()) {
            item(key = "empty") { HintRow(stringResource(R.string.light_open_apps_loading)) }
        }
        groupedCardItems(
            keyPrefix = "blacklist",
            items = apps.map { app ->
                // 同一个包可能既有主应用又有分身（userId 不同），键要带上 userId 才不撞键。
                CardItem("${app.packageName}#${app.userId}") {
                    SwitchRow(
                        title = app.label,
                        summary = app.packageName,
                        checked = app.packageName in selected,
                        leading = {
                            AppIcon(
                                app = app,
                                size = 36.dp,
                                cloneBadge = snap.cloneBadge,
                            )
                        },
                        onCheckedChange = { on ->
                            actions.setFanBlacklist(
                                if (on) selected + app.packageName else selected - app.packageName,
                            )
                        },
                    )
                }
            },
        )
        item(key = "bottom-spacer") { PageBottomSpacer() }
    }

    val listState = rememberLazyListState()
    val topInset = with(LocalDensity.current) {
        WindowInsets.statusBars.getTop(this).toDp()
    }
    GlassSearchOverlay(
        expanded = searching,
        onDismissRequest = { searching = false },
        label = stringResource(R.string.search_hint),
        scrollOffset = { listState.firstVisibleItemScrollOffset.toFloat() },
        scrollMaterialThreshold = GlassSearchOverlayDefaults.VerticalPadding + 6.dp,
        searchTopPadding = LocalTopBarExtraTopInset.current,
        blurEnabled = LocalBlurEnabled.current,
        horizontalInsetsModifier = Modifier.horizontalCutoutPadding(),
    ) { query ->
        val shown = remember(apps, query) { AppSearch.filter(apps, query) }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .horizontalCutoutPadding(),
            contentPadding = PaddingValues(
                top = topInset + GlassSearchOverlayDefaults.BarHeight +
                    GlassSearchOverlayDefaults.VerticalPadding * 2 + 16.dp,
            ),
            overscrollEffect = null,
        ) {
            item(key = "search-count") {
                SmallTitle(text = stringResource(R.string.light_open_apps_found, shown.size))
            }
            if (shown.isEmpty()) {
                item(key = "no-result") { HintRow(stringResource(R.string.search_no_result)) }
            }
            groupedCardItems(
                keyPrefix = "blacklist-search",
                items = shown.map { app ->
                    CardItem("${app.packageName}#${app.userId}") {
                        SwitchRow(
                            title = app.label,
                            summary = app.packageName,
                            checked = app.packageName in selected,
                            leading = {
                                AppIcon(
                                    app = app,
                                    size = 36.dp,
                                    cloneBadge = snap.cloneBadge,
                                )
                            },
                            onCheckedChange = { on ->
                                actions.setFanBlacklist(
                                    if (on) selected + app.packageName else selected - app.packageName,
                                )
                            },
                        )
                    }
                },
            )
            item(key = "search-bottom") { PageBottomSpacer() }
        }
    }
}
