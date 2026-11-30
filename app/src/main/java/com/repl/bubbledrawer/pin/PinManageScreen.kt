package com.repl.bubbledrawer.pin

import android.content.res.Configuration
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.repl.bubbledrawer.R
import com.repl.bubbledrawer.pinyin.BubbleApp
import com.repl.bubbledrawer.shortcut.AggregatePayment
import com.repl.bubbledrawer.shortcut.ShortcutBridge
import com.repl.bubbledrawer.shortcut.ShortcutItem
import com.repl.bubbledrawer.shortcut.ShortcutRepository
import com.repl.bubbledrawer.ui.component.AppIcon
import com.repl.bubbledrawer.ui.component.AdaptiveTopAppBar
import com.repl.bubbledrawer.ui.component.TopBarIconButton
import com.repl.bubbledrawer.ui.theme.StatusColors
import com.repl.bubbledrawer.ui.util.BlurredBar
import com.repl.bubbledrawer.ui.util.LocalBlurEnabled
import com.repl.bubbledrawer.ui.util.LocalTopBarExtraTopInset
import com.repl.bubbledrawer.ui.util.PageBottomSpacer
import com.repl.bubbledrawer.ui.util.horizontalCutoutPadding
import com.repl.bubbledrawer.ui.util.pageBackdrop
import com.repl.bubbledrawer.ui.util.pageScroll
import com.repl.bubbledrawer.ui.util.rememberBlurBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassSearchBarTransition
import top.yukonga.miuix.kmp.glass.rememberGlassSearchBarAlpha
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.MultiSelect
import top.yukonga.miuix.kmp.icon.glass.Search
import top.yukonga.miuix.kmp.theme.MiuixTheme

enum class Chrome { ACTIVITY, PANEL }

private const val GRID_SPAN = 4

private sealed interface PinnedEntry {
    val key: PinnedKey

    data class App(val app: BubbleApp) : PinnedEntry {
        override val key: PinnedKey get() = PinnedKey.App(app.packageName, app.userId)
    }

    data class Function(val item: ShortcutItem) : PinnedEntry {
        override val key: PinnedKey get() = PinnedKey.Function(item.pinKey)
    }
}

private fun dragKeyOf(key: PinnedKey): String = when (key) {
    is PinnedKey.App -> "pin:${key.packageName}#${key.userId}"
    is PinnedKey.Function -> "fn:${key.pinKey}"
}

@Composable
fun PinManageScreen(
    model: PinManageModel,
    chrome: Chrome,
    iconDp: Int,
    textSp: Int,
    onLaunch: (BubbleApp) -> Unit,
    onClose: (() -> Unit)?,
    onToggleManage: () -> Unit,
    manageLabel: String,
    topPadding: PaddingValues = PaddingValues(0.dp),
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop? = null,
    scrollBehavior: top.yukonga.miuix.kmp.basic.ScrollBehavior? = null,
    onLaunchShortcut: ((ShortcutItem) -> Unit)? = null,
) {
    val appsGridState = rememberLazyGridState()
    val fnsGridState = rememberLazyGridState()
    val searchBarAlpha = rememberGlassSearchBarAlpha(model.isSearching)
    val pageVisible by remember(model, searchBarAlpha) {
        computedStateOf { !model.isSearching || searchBarAlpha.value > 0f }
    }
    // 折叠后的 cell 列表（推荐 / 收藏各最多 Sections.VISIBLE_MAX 个）：网格、收藏区、字母条、
    // 拖拽落点**必须用同一份**，否则字母条按下标跳转、拖拽按下标换位都会落到别的地方去。
    val visibleCells = remember(model.cells, model.pinsExpanded, model.recommendExpanded) { model.visibleCells }
    val unpinnedSection = remember(visibleCells) {
        visibleCells.dropWhile { it !is Cell.Label }
    }
    val functionGroups = model.groupedFunctions
    val title = stringResource(R.string.slide_launch_app_settings_title)
    // Tabs sample only the plain page background; the top bar can safely sample the
    // whole grid, including its scrolling Glass tab item, without recording a cycle.
    val tabBackdrop = rememberBlurBackdrop()
    // Move the same tab composition between grids so its native indicator/drag
    // animation is preserved instead of being recreated at the new selection.
    val sharedTabs = remember(tabBackdrop) {
        movableContentOf<Int, (Int) -> Unit> { selectedTab, onSelect ->
            CapsuleTabRow(
                selectedTabIndex = selectedTab,
                onTabSelected = onSelect,
                backdrop = tabBackdrop,
            )
        }
    }
    val drag = remember(model) { PinDragState(model) }
    var sharedPinsHeightPx by remember { mutableIntStateOf(0) }
    var catalogWidthPx by remember { mutableIntStateOf(0) }
    val catalogTransition = updateTransition(model.selectedTab, label = "pin_catalog")
    val catalogPosition = catalogTransition.animateFloat(
        transitionSpec = { tween(300, easing = EaseInOut) },
        label = "catalog_position",
    ) { it.toFloat() }

    val coroutineScope = rememberCoroutineScope()
    var letterScrollJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(model.isSearching, model.selectedTab) {
        letterScrollJob?.cancel()
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val gridSpan = if (isLandscape) 6 else 4

    val density = LocalDensity.current
    val initialPanelBarHeightPx = WindowInsets.systemBars.getTop(density) + with(density) {
        (TopAppBarDefaults.CollapsedHeight + TopAppBarDefaults.LargeTitleBottomPadding)
            .roundToPx()
    }
    var panelBarHeightPx by remember(density, initialPanelBarHeightPx) {
        mutableIntStateOf(initialPanelBarHeightPx)
    }
    // The first list item starts below the measured bar and its progressive band.
    val topContentPadding = (if (chrome == Chrome.PANEL) {
        with(density) { panelBarHeightPx.toDp() }
    } else {
        topPadding.calculateTopPadding()
    }) + GlassTopAppBarDefaults.BandOverhang

    val activeGridState = if (model.selectedTab == 0) appsGridState else fnsGridState
    val isContentScrolled by remember(activeGridState) {
        computedStateOf { activeGridState.canScrollBackward }
    }
    val scrollToSection: (LazyGridState, Int) -> Unit = { grid, index ->
        letterScrollJob?.cancel()
        letterScrollJob = coroutineScope.launch { grid.animateScrollToItem(index) }
    }
    val switchTab: (Int) -> Unit = { targetPage ->
        letterScrollJob?.cancel()
        if (model.selectedTab != targetPage) {
            // The shared header must stay at the same vertical position through a tab
            // switch. Only align it while visible; never collapse it or scroll it away.
            if (activeGridState.firstVisibleItemIndex < 2) {
                val targetGrid = if (targetPage == 0) appsGridState else fnsGridState
                targetGrid.requestScrollToItem(
                    activeGridState.firstVisibleItemIndex,
                    activeGridState.firstVisibleItemScrollOffset,
                )
            }
            model.selectTab(targetPage)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .pageBackdrop(tabBackdrop)
                .background(MiuixTheme.colorScheme.surface),
        )
        // The normal scene fades independently of its sibling search overlay. Keep it
        // composed through the fade so the stock search transition is not cut short.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (chrome == Chrome.PANEL) searchBarAlpha.value else 1f
                }
                .then(if (model.isSearching) Modifier.clearAndSetSemantics { } else Modifier),
        ) {
            if (pageVisible) {
                catalogTransition.AnimatedContent(
                    // The grids stay stationary. Only catalog items below the shared
                    // favorites/tabs animate, retaining the outgoing items until done.
                    transitionSpec = {
                        EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
                    },
                    contentAlignment = Alignment.TopStart,
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .onSizeChanged { catalogWidthPx = it.width }
                        .pageScroll(scrollBehavior)
                        .pageBackdrop(backdrop),
                ) { page ->
                    val catalogOffset = { (page - catalogPosition.value) * catalogWidthPx }
                    val gridState = if (page == 0) appsGridState else fnsGridState
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridSpan),
                        state = gridState,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalCutoutPadding(),
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = topContentPadding,
                            bottom = 16.dp,
                        ),
                        overscrollEffect = null,
                        userScrollEnabled = page == model.selectedTab,
                    ) {
                        // These are normal full-span items: one vertical scroll owner for
                        // favorites, tabs, recommendations and the catalog, with no pinning.
                        item(key = "shared_pins", contentType = "shared_pins", span = { GridItemSpan(gridSpan) }) {
                            // Compose the shared header once, on the active grid. The
                            // outgoing grid only reserves its space during the slide.
                            if (page == model.selectedTab) {
                                Box(Modifier.onSizeChanged { sharedPinsHeightPx = it.height }) {
                                    SharedPinsSection(
                                        model = model,
                                        cells = visibleCells,
                                        drag = drag,
                                        gridSpan = gridSpan,
                                        headText = stringResource(
                                            if (page == 0) R.string.slide_launch_app_has_selected else R.string.pinned_functions_title,
                                        ),
                                        emptyText = stringResource(
                                            if (page == 0) R.string.settings_tips_click_to_add_app else R.string.pinned_functions_empty,
                                        ),
                                        iconDp = iconDp,
                                        textSp = textSp,
                                        onLaunch = onLaunch,
                                        onLaunchShortcut = onLaunchShortcut,
                                    )
                                }
                            } else {
                                Spacer(Modifier.height(with(density) { sharedPinsHeightPx.toDp() }))
                            }
                        }
                        item(key = "page_tabs", contentType = "page_tabs", span = { GridItemSpan(gridSpan) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (page == model.selectedTab) {
                                    sharedTabs(model.selectedTab, switchTab)
                                }
                            }
                        }
                        if (page == 0) {
                            itemsIndexed(
                                items = unpinnedSection,
                                key = { _, cell -> cellKey(cell) },
                                contentType = { _, cell ->
                                    when (cell) {
                                        is Cell.Label -> 2
                                        is Cell.App -> 4
                                        is Cell.Expand -> 5
                                        else -> 0
                                    }
                                },
                                span = { _, cell ->
                                    if (cell is Cell.App) GridItemSpan(1) else GridItemSpan(gridSpan)
                                },
                            ) { _, cell ->
                                val cellModifier = if (model.manageMode) Modifier.animateItem() else Modifier
                                SlidingCatalogItem(catalogOffset, cellModifier) {
                                    when (cell) {
                                        is Cell.Label -> LabelRow(cell.text)
                                        is Cell.Expand -> SectionExpandRow(
                                            onToggle = {
                                                if (cell.section == Sections.PIN_SECTION) {
                                                    model.togglePinsExpanded()
                                                } else {
                                                    model.toggleRecommendExpanded()
                                                }
                                            },
                                        )
                                        is Cell.App -> AppCell(
                                            app = cell.app,
                                            manageMode = model.manageMode,
                                            pinned = model.isPinned(cell.app),
                                            iconDp = iconDp,
                                            textSp = textSp,
                                            cloneBadge = model.cloneBadge,
                                            onTap = {
                                                if (model.manageMode) model.togglePin(cell.app)
                                                else onLaunch(cell.app)
                                            },
                                        )
                                        else -> {}
                                    }
                                }
                            }
                            if (unpinnedSection.isNotEmpty()) {
                                item(key = "bottom_apps", span = { GridItemSpan(gridSpan) }) { PageBottomSpacer() }
                            }
                        } else {
                            // 聚合支付：内建功能，独立于扫描出的分组之外（用户 2026-10-24：
                            // 「单独拎出来不要和快捷方式摆在一起，放在收藏和字母排序中间」）。
                            // 收藏行为与其他功能一致：管理模式下点击勾选/取消，浏览模式点击执行。
                            // 字母条定位和高亮需计入前面的收藏区、TabRow 和这个格位。
                            item(key = "aggregate_payment", span = { GridItemSpan(1) }) {
                                val aggregateContext = LocalContext.current
                                val aggregate = remember(aggregateContext) {
                                    AggregatePayment.entryIn(aggregateContext)
                                }
                                SlidingCatalogItem(catalogOffset) {
                                    ShortcutCell(
                                        item = aggregate,
                                        iconDp = iconDp,
                                        textSp = textSp,
                                        onTap = {
                                            if (model.manageMode) {
                                                model.toggleFunctionPin(aggregate)
                                            } else {
                                                onLaunchShortcut?.invoke(aggregate)
                                            }
                                        },
                                        showAppBadge = false,
                                        showBadge = model.manageMode,
                                        isPinned = model.isFunctionPinned(aggregate),
                                    )
                                }
                            }
                            // 功能页加载中：进度条 + 第 x 个 / 共 y 个。加载完才把空态显示出来，
                            // 否则会先闪一下「还没有读取到功能」再被列表顶掉。
                            if (model.functionLoading) {
                                item(key = "functions_loading", span = { GridItemSpan(gridSpan) }) {
                                    SlidingCatalogItem(catalogOffset) {
                                        FunctionLoadingRow(
                                            loaded = model.functionLoaded,
                                            total = model.functionTotal,
                                        )
                                    }
                                }
                            }
                            // 功能页原本没有任何空态：读不到快捷方式时整页是白的，连"在加载"都看不出来。
                            if (functionGroups.isEmpty() && !model.functionLoading) {
                                item(key = "functions_empty", span = { GridItemSpan(gridSpan) }) {
                                    SlidingCatalogItem(catalogOffset) {
                                        EmptyHintRow(stringResource(R.string.functions_catalog_empty))
                                    }
                                }
                            }
                            functionGroups.forEach { group ->
                                item(key = "group_header_${group.appName}", span = { GridItemSpan(gridSpan) }) {
                                    SlidingCatalogItem(catalogOffset) {
                                        LabelRow(group.appName)
                                    }
                                }
                                items(
                                    items = group.items,
                                    key = { "group_fn_${group.appName}_${it.pinKey}" },
                                    span = { GridItemSpan(1) },
                                ) { item ->
                                    val onTap: () -> Unit = {
                                        if (model.manageMode) {
                                            model.toggleFunctionPin(item)
                                        } else {
                                            onLaunchShortcut?.invoke(item)
                                        }
                                    }
                                    SlidingCatalogItem(catalogOffset) {
                                        ShortcutCell(
                                            item = item,
                                            iconDp = iconDp,
                                            textSp = textSp,
                                            onTap = onTap,
                                            showAppBadge = false,
                                            showBadge = model.manageMode,
                                            isPinned = model.isFunctionPinned(item),
                                        )
                                    }
                                }
                            }
                            if (functionGroups.isNotEmpty()) {
                                item(key = "bottom_fns", span = { GridItemSpan(gridSpan) }) { PageBottomSpacer() }
                            }
                        }
                    }
                }
            }

            // Panel chrome stays outside the grid backdrop and covers the top edge.
            if (chrome == Chrome.PANEL) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .onSizeChanged { panelBarHeightPx = it.height }
                        .zIndex(2f),
                ) {
                    BlurredBar(backdrop = backdrop) {
                        PanelBar(
                            title = title,
                            manageLabel = manageLabel,
                            onToggleManage = onToggleManage,
                            model = model,
                            scrollBehavior = scrollBehavior,
                            isContentScrolled = isContentScrolled,
                        )
                    }
                }
            }

            // 5. 右侧快速字母条浮层：在应用页显示应用字母，在功能页显示功能分组首字母，两端完全一致
            if (pageVisible) {
                if (model.selectedTab == 0) {
                    val visibleLetter by remember(unpinnedSection) {
                        computedStateOf {
                            PinManageGridSections.appSection(unpinnedSection, appsGridState.firstVisibleItemIndex)
                        }
                    }
                    GenericLetterBarOverlay(
                        letters = model.letters,
                        currentLetter = visibleLetter,
                        onLetterSelected = { letter ->
                            val section = if (letter == RECOMMEND_GLYPH) Sections.RECOMMEND_SECTION else letter
                            val index = PinManageGridSections.appIndex(unpinnedSection, section)
                            if (index >= 0) scrollToSection(appsGridState, index)
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(top = topContentPadding + 10.dp)
                            .zIndex(3f),
                    )
                } else if (model.groupedFunctions.isNotEmpty()) {
                    val functionLoading = model.functionLoading
                    val fnsVisibleLetter by remember(functionGroups, functionLoading) {
                        computedStateOf {
                            PinManageGridSections.functionSection(
                                functionGroups, functionLoading, fnsGridState.firstVisibleItemIndex,
                            )
                        }
                    }
                    GenericLetterBarOverlay(
                        letters = model.functionLetters,
                        currentLetter = fnsVisibleLetter,
                        onLetterSelected = { letter ->
                            val index = PinManageGridSections.functionIndex(functionGroups, functionLoading, letter)
                            if (index >= 0) scrollToSection(fnsGridState, index)
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(top = topContentPadding + 10.dp)
                            .zIndex(3f),
                    )
                }
            }
        }

        // Search owns its own Glass surface and progressive top band.  Keeping it as a
        // sibling of the recorded page prevents the search bar from sampling itself.
        // Activity hosts this overlay above its entire Scaffold instead.
        if (chrome == Chrome.PANEL) {
            PinManageSearchOverlay(
                model = model,
                iconDp = iconDp,
                textSp = textSp,
                onLaunch = onLaunch,
                onLaunchShortcut = onLaunchShortcut,
            )
        }
    }
}

/** Move the catalog as a page while leaving its normal scrolling header stationary. */
@Composable
private fun SlidingCatalogItem(
    offset: () -> Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.graphicsLayer { translationX = offset() },
    ) {
        content()
    }
}

@Composable
internal fun PinManageSearchOverlay(
    model: PinManageModel,
    iconDp: Int,
    textSp: Int,
    onLaunch: (BubbleApp) -> Unit,
    onLaunchShortcut: ((ShortcutItem) -> Unit)?,
) {
    // The normal page remains alive during the transition; each scene needs its own
    // scroll states so filtering results never moves the list underneath the overlay.
    val appsGridState = rememberLazyGridState()
    val fnsGridState = rememberLazyGridState()
    val searchGridState = if (model.selectedTab == 0) appsGridState else fnsGridState
    val drag = remember(model) { PinDragState(model) }
    val gridSpan = if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) 6 else 4
    val headText = stringResource(
        if (model.selectedTab == 1) R.string.pinned_functions_title else R.string.slide_launch_app_has_selected,
    )
    val emptyText = stringResource(
        if (model.selectedTab == 1) R.string.pinned_functions_empty else R.string.settings_tips_click_to_add_app,
    )
    val topInset = with(LocalDensity.current) {
        WindowInsets.statusBars.getTop(this).toDp()
    }

    LaunchedEffect(model.isSearching, model.searchQuery, model.selectedTab) {
        if (model.isSearching) searchGridState.scrollToItem(0)
    }

    GlassSearchOverlay(
        expanded = model.isSearching,
        onDismissRequest = model::cancelSearch,
        label = stringResource(R.string.search_hint),
        scrollOffset = { searchGridState.firstVisibleItemScrollOffset.toFloat() },
        scrollMaterialThreshold = GlassSearchOverlayDefaults.VerticalPadding + 6.dp,
        searchTopPadding = LocalTopBarExtraTopInset.current,
        blurEnabled = LocalBlurEnabled.current,
        horizontalInsetsModifier = Modifier.horizontalCutoutPadding(),
    ) { query ->
        // GlassSearchOverlay keeps query/focus state internally.  Mirror the query into the
        // existing model in an effect so the model remains the single filter owner without
        // writing snapshot state during composition.
        LaunchedEffect(query) {
            if (model.searchQuery != query) model.searchQuery = query
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(gridSpan),
            state = searchGridState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .horizontalCutoutPadding(),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = topInset + GlassSearchOverlayDefaults.BarHeight +
                    GlassSearchOverlayDefaults.VerticalPadding * 2 +
                    LocalTopBarExtraTopInset.current() + 16.dp,
                bottom = 16.dp,
            ),
            overscrollEffect = null,
        ) {
            if (model.selectedTab == 0) {
                itemsIndexed(
                    items = model.displayedCells,
                    key = { _, cell -> cellKey(cell) },
                    contentType = { _, cell ->
                        when (cell) {
                            is Cell.PinHead -> 0
                            is Cell.EmptyHint -> 1
                            is Cell.Label -> 2
                            is Cell.Pin -> 3
                            is Cell.App -> 4
                            is Cell.Expand -> 5
                        }
                    },
                    span = { _, cell ->
                        if (cell is Cell.Pin || cell is Cell.App) GridItemSpan(1) else GridItemSpan(gridSpan)
                    },
                ) { _, cell ->
                    val cellModifier = if (model.manageMode) Modifier.animateItem() else Modifier
                    when (cell) {
                        is Cell.PinHead -> HeadRow(headText)
                        is Cell.EmptyHint -> EmptyHintRow(emptyText)
                        is Cell.Label -> LabelRow(cell.text)
                        is Cell.Expand -> SectionExpandRow(
                            onToggle = {
                                if (cell.section == Sections.PIN_SECTION) {
                                    model.togglePinsExpanded()
                                } else {
                                    model.toggleRecommendExpanded()
                                }
                            },
                        )
                        is Cell.Pin -> PinCell(
                            app = cell.app,
                            model = model,
                            drag = drag,
                            manageMode = model.manageMode,
                            iconDp = iconDp,
                            textSp = textSp,
                            onTap = { if (model.manageMode) model.togglePin(cell.app) else onLaunch(cell.app) },
                            modifier = cellModifier,
                        )
                        is Cell.App -> AppCell(
                            app = cell.app,
                            manageMode = model.manageMode,
                            pinned = model.isPinned(cell.app),
                            iconDp = iconDp,
                            textSp = textSp,
                            cloneBadge = model.cloneBadge,
                            onTap = { if (model.manageMode) model.togglePin(cell.app) else onLaunch(cell.app) },
                            modifier = cellModifier,
                        )
                    }
                }
            } else {
                if (model.groupedFunctions.isEmpty()) {
                    item(key = "shortcut_search_empty", span = { GridItemSpan(gridSpan) }) {
                        LabelRow(stringResource(R.string.search_no_result))
                    }
                } else {
                    model.groupedFunctions.forEach { group ->
                        item(key = "search_fn_group_${group.appName}", span = { GridItemSpan(gridSpan) }) {
                            LabelRow(group.appName)
                        }
                        items(
                            items = group.items,
                            key = { "search_fn_${group.appName}_${it.pinKey}" },
                            span = { GridItemSpan(1) },
                        ) { item ->
                            ShortcutCell(
                                item = item,
                                iconDp = iconDp,
                                textSp = textSp,
                                onTap = {
                                    if (model.manageMode) {
                                        model.toggleFunctionPin(item)
                                    } else {
                                        onLaunchShortcut?.invoke(item)
                                    }
                                },
                                showAppBadge = false,
                                showBadge = model.manageMode,
                                isPinned = model.isFunctionPinned(item),
                            )
                        }
                    }
                }
            }
            item(key = "bottom_search", span = { GridItemSpan(gridSpan) }) { PageBottomSpacer() }
        }
    }
}

/**
 * 混排应用与功能的收藏区，作为各页网格中的普通全宽条目随列表滚动。
 */
@Composable
private fun SharedPinsSection(
    model: PinManageModel,
    /** 折叠后的 cell 列表（与网格、字母条同一份，见 [PinManageScreen] 里的 `visibleCells`）。 */
    cells: List<Cell>,
    drag: PinDragState,
    gridSpan: Int,
    headText: String,
    emptyText: String,
    iconDp: Int,
    textSp: Int,
    onLaunch: (BubbleApp) -> Unit,
    onLaunchShortcut: ((ShortcutItem) -> Unit)?,
) {
    var sectionCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val pinnedApps = remember(cells) {
        cells.takeWhile { it !is Cell.Label }.filterIsInstance<Cell.Pin>()
    }
    // 收藏超过 Sections.VISIBLE_MAX 个时那一枚「展开更多」，垫在第 20 个下面（用户 2026-10-14）。
    val expandCell = remember(cells) {
        cells.takeWhile { it !is Cell.Label }.filterIsInstance<Cell.Expand>()
            .firstOrNull { it.section == Sections.PIN_SECTION }
    }
    val pinnedFns = model.pinnedFunctions
    // 应用与功能共用一张顺序表：先按布局键拼出混排条目，再按行铺格子。
    val orderedKeys = remember(pinnedApps, pinnedFns, model.pinnedOrder) {
        model.pinnedItemsInDisplayOrder(pinnedApps, pinnedFns)
    }
    val entries = remember(orderedKeys, pinnedApps, pinnedFns) {
        val appsByKey = pinnedApps.associateBy { PinnedKey.App(it.app.packageName, it.app.userId) }
        val functionsByKey = pinnedFns.associateBy { PinnedKey.Function(it.pinKey) }
        orderedKeys.mapNotNull { key ->
            when (key) {
                is PinnedKey.App -> appsByKey[key]?.let { PinnedEntry.App(it.app) }
                is PinnedKey.Function -> functionsByKey[key]?.let { PinnedEntry.Function(it) }
            }
        }
    }

    val density = LocalDensity.current
    // 拖拽中的那一格：数据给"最上层再画一遍"用（见下面的 OverlayAt）。
    val ghostKey = drag.draggingKey
    val ghostEntry = if (ghostKey == null) null else entries.firstOrNull { dragKeyOf(it.key) == ghostKey }
    val ghostSize = drag.draggingSize()

    // 外面这层 Box 只是给"拖拽图层"一个与收藏区重合的坐标原点（`centers` 也是这个坐标系），
    // 高度仍然由里面的 Column 决定（拖拽图层是零尺寸的，见 [OverlayAt]）。
    Box(modifier = Modifier.fillMaxWidth()) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { sectionCoordinates = it }
            // 长按拖动排序的手势挂在**整个收藏区**上，而不是每一格上。
            //
            // 挂在每一格上有个致命后果：换位之后"这一格"在组合里已经被别人占了（下面的格子按位置
            // 组合，没有 key），`pointerInput` 的键（应用标识）跟着变 → 手势协程被取消 →
            // `onDragCancel` → 拖拽在**第一次换位的那一瞬间**就被放下（用户 2026-10-16 的原话：
            // 「app 顺序一变就自己放下来了」）。收藏区这个节点从头到尾不动，手势就不会被打断；
            // 抓的是哪一格交给落点判定（[PinDragState.grabAt]）。
            .pointerInput(model.manageMode, drag) {
                if (!model.manageMode) return@pointerInput
                detectDragGesturesAfterLongPress(
                    onDragStart = { drag.onDragStart(it) },
                    onDrag = { change, amount ->
                        // 只有真抓住了某一格才吃手势：长按在标题行 / 功能格 / 展开行上时，
                        // 不要替列表吞掉滚动。
                        if (drag.isDragging) {
                            change.consume()
                            drag.onDrag(amount)
                        }
                    },
                    onDragEnd = { drag.onDragEnd() },
                    onDragCancel = { drag.onDragEnd() },
                )
            },
    ) {
        HeadRow(headText)

        if (pinnedApps.isEmpty() && pinnedFns.isEmpty()) {
            EmptyHintRow(emptyText)
        } else {
            val rows = entries.chunked(gridSpan)
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (i in 0 until gridSpan) {
                        val entry = row.getOrNull(i)
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (entry != null) {
                                when (entry) {
                                    is PinnedEntry.App -> {
                                        PinCell(
                                            app = entry.app,
                                            model = model,
                                            drag = drag,
                                            manageMode = model.manageMode,
                                            iconDp = iconDp,
                                            textSp = textSp,
                                            onTap = {
                                                if (model.manageMode) model.togglePin(entry.app)
                                                else onLaunch(entry.app)
                                            },
                                            sectionCoordinates = sectionCoordinates,
                                        )
                                    }
                                    is PinnedEntry.Function -> {
                                        val onTap: () -> Unit = {
                                            if (model.manageMode) {
                                                model.toggleFunctionPin(entry.item)
                                            } else {
                                                onLaunchShortcut?.invoke(entry.item)
                                            }
                                        }
                                        PinnedFunctionCell(
                                            item = entry.item,
                                            drag = drag,
                                            manageMode = model.manageMode,
                                            iconDp = iconDp,
                                            textSp = textSp,
                                            onTap = onTap,
                                            sectionCoordinates = sectionCoordinates,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 收藏超过一屏时的那一枚「展开更多」，垫在第 N 个（= 上面这些行）下面。
        if (expandCell != null) {
            SectionExpandRow(onToggle = model::togglePinsExpanded)
        }
    }

        // 拖拽中的那一格画在**最上层**：格子是按行嵌套的（`Row` 里的 `Box` 里才是 `PinCell`），
        // `zIndex` 只管同一层的兄弟，跨行根本管不到 —— 用户 2026-10-16：「手指拖动的图标图层在
        // 动画下面」。所以在这里再画一遍（网格里那一格是透明的占位），它必然盖住所有格子与让位动画。
        if (ghostEntry != null && ghostSize != null) {
            val widthDp = with(density) { ghostSize.width.toDp() }
            val heightDp = with(density) { ghostSize.height.toDp() }
            // 位置用 lambda 传：跟手位移是快照状态，在测量里读才不会每帧重组整个收藏区
            // （每帧只重放这一个节点，30 个格子的重组在拖动时是纯浪费）。
            OverlayAt(offset = { drag.draggingVisualOffset(ghostSize) }) {
                Box(
                    modifier = Modifier
                        .size(widthDp, heightDp)
                        .graphicsLayer {
                            scaleX = 1.12f
                            scaleY = 1.12f
                            alpha = 0.9f
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    when (ghostEntry) {
                        is PinnedEntry.App -> AppTile(
                            app = ghostEntry.app,
                            manageMode = model.manageMode,
                            pinned = true,
                            iconDp = iconDp,
                            textSp = textSp,
                            cloneBadge = model.cloneBadge,
                            onTap = {},
                        )
                        is PinnedEntry.Function -> ShortcutCell(
                            item = ghostEntry.item,
                            iconDp = iconDp,
                            textSp = textSp,
                            onTap = {},
                            showAppBadge = true,
                            showBadge = model.manageMode,
                            isPinned = true,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 零尺寸的绝对定位图层：把 [content] 画在父节点坐标系里的 `offset()` 处，自己不占布局。
 *
 * 用途是让"拖拽中的那一格"出现在收藏区最上层（见 [SharedPinsSection]）；零尺寸是为了不给收藏区
 * 加高度，避免拖拽图标撑大正常列表条目。
 * [offset] 传 lambda：跟手位移每帧都变，在测量里读它就只重放这一个节点，不必重组整个收藏区。
 */
@Composable
private fun OverlayAt(offset: () -> Offset, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content = content) { measurables, constraints ->
        val placeable = measurables.firstOrNull()?.measure(constraints)
        layout(0, 0) {
            val at = offset()
            placeable?.place(at.x.roundToInt(), at.y.roundToInt())
        }
    }
}

private fun cellKey(cell: Cell): String = when (cell) {
    is Cell.PinHead -> "head"
    is Cell.EmptyHint -> "empty"
    is Cell.Label -> "label:${cell.text}"
    is Cell.Pin -> "pin:${cell.app.packageName}#${cell.app.userId}"
    is Cell.App -> "app:${cell.app.packageName}#${cell.app.userId}@${cell.section}"
    is Cell.Expand -> "expand:${cell.section}"
}

/** 功能格在拖拽状态里的 key（不能和应用的 `pin:` 撞）。 */
private const val FUNCTION_DRAG_PREFIX = "fn:"

private fun functionDragKey(item: ShortcutItem): String = "$FUNCTION_DRAG_PREFIX${item.pinKey}"

/**
 * Compact panel chrome. The title and action pills share the same 44dp alignment box.
 */
@Composable
private fun PanelBar(
    title: String,
    manageLabel: String,
    onToggleManage: () -> Unit,
    model: PinManageModel,
    scrollBehavior: top.yukonga.miuix.kmp.basic.ScrollBehavior?,
    isContentScrolled: Boolean,
) {
    AdaptiveTopAppBar(
        title = "",
        contentModifier = Modifier.glassSearchBarTransition(model.isSearching, LocalBlurEnabled.current) { 1f },
        expandable = false,
        scrollBehavior = scrollBehavior,
        isContentScrolled = isContentScrolled,
        navigationIcon = {
            Box(
                // Glass navigation slots start at 12dp; the original panel title
                // started at 16dp. Restore only that 4dp, keeping the band in place.
                modifier = Modifier
                    .padding(start = 16.dp - GlassTopAppBarDefaults.HorizontalPadding)
                    .height(GlassTopAppBarDefaults.ButtonSize),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = title,
                    color = MiuixTheme.colorScheme.onSurface,
                    style = MiuixTheme.textStyles.title3.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        actions = {
            TopBarIconButton(
                onClick = model::startSearch,
                glassIcon = MiuixIcons.Glass.Search,
                contentDescription = stringResource(R.string.search),
            )
            GlassIconButton(onClick = onToggleManage) {
                Icon(
                    imageVector = MiuixIcons.Glass.MultiSelect,
                    contentDescription = manageLabel,
                    tint = if (model.manageMode) {
                        MiuixTheme.colorScheme.primary
                    } else {
                        MiuixTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.size(28.dp),
                )
            }
        },
    )
}

/** 收藏 header */
@Composable
private fun HeadRow(headText: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 6.dp),
    ) {
        Text(
            text = headText,
            modifier = Modifier
                .weight(1f)
                .padding(top = 18.dp, bottom = 8.dp),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            style = MiuixTheme.textStyles.body2,
        )
    }
}

/** 暂无已添加应用 */
/**
 * 功能页加载进度：Miuix 官方 [LinearProgressIndicator] + 「第 x 个 / 共 y 个」。
 *
 * total 是扫描前的估算值，可能出现 total 还没到、loaded 已经到的情况；调用方已经保证
 * `functionTotal >= functionLoaded`，这里再夹一次，进度条不会超过 100%。
 * total=0（还没估完）时传 null，走官方不确定态动画。
 */
@Composable
private fun FunctionLoadingRow(loaded: Int, total: Int) {
    val safeTotal = total.coerceAtLeast(loaded)
    val progress = if (safeTotal > 0) {
        (loaded.toFloat() / safeTotal).coerceIn(0f, 1f)
    } else {
        null
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.functions_loading),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.body2,
            )
            Text(
                text = stringResource(
                    R.string.functions_loading_progress,
                    loaded,
                    safeTotal,
                ),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.body2,
            )
        }
        Spacer(Modifier.height(8.dp))
        top.yukonga.miuix.kmp.basic.LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            progress = progress,
        )
    }
}

@Composable
private fun EmptyHintRow(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp),
    ) {
        Text(
            text = text,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 52.dp),
            color = StatusColors.selectedNodeContainer(),
            style = MiuixTheme.textStyles.body2,
        )
    }
}

/** A..Z / 推荐 section label */
@Composable
private fun LabelRow(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 6.dp, top = 18.dp, bottom = 8.dp),
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        style = MiuixTheme.textStyles.body2,
    )
}

/**
 * 「展开更多 ▾」。
 *
 * 用户 2026-10-14：某一区超过 [Sections.VISIBLE_MAX] 个时默认不显示多出来的部分，在第 20 个下面放
 * 一枚按钮，点了才放出来。2026-10-15 按用户给的样子改过（他 P 了一版）：
 *
 *  - **不用 miuix `TextButton`**：整块灰底圆角按钮太抢眼，压过了下面的应用列表；
 *  - 只有文字 + 一个小三角，**居中**、**低透明度**，像"这一区还没完"的提示而不是按钮；
 *  - 文案不带数量（原来那对"（还有 N 个）"括号是用户点名去掉的）；
 *  - **没有「收起」**：展开后这一行整个消失。
 *
 * 三角自己画（`Canvas` + Path）而不是用字形或图标：▼ 这个字符在不同字体下胖瘦不一，图标又要挑一个
 * 语义勉强合适的；一个 Path 就三行，形状完全可控。
 */
@Composable
private fun SectionExpandRow(onToggle: () -> Unit) {
    val tint = MiuixTheme.colorScheme.onSurfaceVariantSummary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle,
            )
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.panel_section_expand),
            color = tint,
            style = MiuixTheme.textStyles.body2,
            modifier = Modifier.alpha(ExpandRowAlpha),
        )
        Spacer(Modifier.width(6.dp))
        Canvas(
            modifier = Modifier
                .size(11.dp, 6.dp)
                .alpha(ExpandRowAlpha),
        ) {
            val path = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(path, tint)
        }
    }
}

/** 展开提示的透明度：比正文浅一档，不跟应用列表抢注意力（用户 P 的那版就是这个观感）。 */
private const val ExpandRowAlpha = 0.55f

/** 长按落点判定的余量：格子之间本来没有缝，给一点容差让边缘也能抓住。 */
private const val SLOT_SLOP_PX = 12f

/** 让位动画时长：短到不拖沓，长到看得清"谁给谁让了位"（用户 2026-10-16 要的就是这个）。 */
private const val SLOT_ANIM_MS = 180

/**
 * ★ pinned cell: same tile as [AppCell] plus the long-press drag handle.
 */
@Composable
private fun PinCell(
    app: BubbleApp,
    model: PinManageModel,
    drag: PinDragState,
    manageMode: Boolean,
    iconDp: Int,
    textSp: Int,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    sectionCoordinates: LayoutCoordinates? = null,
) {
    val key = "pin:${app.packageName}#${app.userId}"
    val isDragging = drag.draggingKey == key
    var centerInParent by remember { mutableStateOf(Offset.Zero) }

    // 让位动画（用户 2026-10-16：「app 顺序一变就自己放下来了，也没有移动让位的动画」）。
    //
    // 起始位移必须在**组合期**取，不能在 effect 里取：effect 要等这一帧组合完才跑，那时新槽位
    // 已经按"位移 0"画过一帧了 —— 用户看到的就是"在终点闪一下，再重新放一遍让位动画"。
    // `shiftOf` 是纯读（换位发生时就写好了），所以放在 `remember` 里算没有副作用。
    val slot = drag.slotOf(key)
    val startShift = remember(key, slot, isDragging) {
        if (isDragging) null else drag.shiftOf(key)
    }
    val progress = remember(key, slot, isDragging) { Animatable(if (startShift == null) 1f else 0f) }
    LaunchedEffect(key, slot, isDragging) {
        if (startShift != null) progress.animateTo(1f, animationSpec = tween(SLOT_ANIM_MS))
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                // 拖拽期间也照登记：换位之后每一格都被摆到新槽位上，落点表跟着走才是对的
                // （拖拽本身的参照系是按下那一刻的快照，见 [PinDragState.initialSlots]）。
                val rootPos = if (sectionCoordinates != null && sectionCoordinates.isAttached && coords.isAttached) {
                    sectionCoordinates.localPositionOf(coords, Offset.Zero)
                } else {
                    coords.positionInParent()
                }
                centerInParent = rootPos + Offset(coords.size.width / 2f, coords.size.height / 2f)
                drag.register(key, centerInParent, Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
            }
            .graphicsLayer {
                // 拖拽中的那一格**不在这里画**：它由收藏区最上层的拖拽图层负责（见 SharedPinsSection
                // 的 ghost）。格子是按行嵌套的，zIndex 跨不了行 —— 用户 2026-10-16：
                // 「手指拖动的图标图层在动画下面」。这里留一个透明的占位，免得整行重排。
                val remaining = 1f - progress.value
                translationX = if (isDragging) 0f else (startShift?.x ?: 0f) * remaining
                translationY = if (isDragging) 0f else (startShift?.y ?: 0f) * remaining
                alpha = if (isDragging) 0f else 1f
            },
        contentAlignment = Alignment.Center,
    ) {
        AppTile(
            app = app,
            manageMode = manageMode,
            pinned = true,
            iconDp = iconDp,
            textSp = textSp,
            cloneBadge = model.cloneBadge,
            onTap = onTap,
        )
    }
}

/**
 * ★ pinned function cell: same tile as [ShortcutCell] plus the long-press drag transform.
 *
 * 功能收藏和应用收藏现在共用一张混排顺序表；拖拽的注册/让位动画与 [PinCell] 共用同一个
 * [PinDragState]，key 加 `fn:` 前缀，避免和应用的 `pin:` 撞车。
 */
@Composable
private fun PinnedFunctionCell(
    item: ShortcutItem,
    drag: PinDragState,
    manageMode: Boolean,
    iconDp: Int,
    textSp: Int,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    sectionCoordinates: LayoutCoordinates? = null,
) {
    val key = functionDragKey(item)
    val isDragging = drag.draggingKey == key
    var centerInParent by remember { mutableStateOf(Offset.Zero) }
    val slot = drag.slotOf(key)
    val startShift = remember(key, slot, isDragging) {
        if (isDragging) null else drag.shiftOf(key)
    }
    val progress = remember(key, slot, isDragging) { Animatable(if (startShift == null) 1f else 0f) }
    LaunchedEffect(key, slot, isDragging) {
        if (startShift != null) progress.animateTo(1f, animationSpec = tween(SLOT_ANIM_MS))
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                val rootPos = if (sectionCoordinates != null && sectionCoordinates.isAttached && coords.isAttached) {
                    sectionCoordinates.localPositionOf(coords, Offset.Zero)
                } else {
                    coords.positionInParent()
                }
                centerInParent = rootPos + Offset(coords.size.width / 2f, coords.size.height / 2f)
                drag.register(key, centerInParent, Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
            }
            .graphicsLayer {
                val remaining = 1f - progress.value
                translationX = if (isDragging) 0f else (startShift?.x ?: 0f) * remaining
                translationY = if (isDragging) 0f else (startShift?.y ?: 0f) * remaining
                alpha = if (isDragging) 0f else 1f
            },
        contentAlignment = Alignment.Center,
    ) {
        ShortcutCell(
            item = item,
            iconDp = iconDp,
            textSp = textSp,
            onTap = onTap,
            showAppBadge = true,
            showBadge = manageMode,
            isPinned = true,
        )
    }
}

/** Regular (unpinned) cell */
@Composable
private fun AppCell(
    app: BubbleApp,
    manageMode: Boolean,
    pinned: Boolean = false,
    iconDp: Int,
    textSp: Int,
    cloneBadge: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AppTile(
            app = app,
            manageMode = manageMode,
            pinned = pinned,
            iconDp = iconDp,
            textSp = textSp,
            cloneBadge = cloneBadge,
            onTap = onTap,
        )
    }
}

@Composable
private fun AppTile(
    app: BubbleApp,
    manageMode: Boolean,
    pinned: Boolean,
    iconDp: Int,
    textSp: Int,
    cloneBadge: Boolean,
    onTap: () -> Unit,
) {
    val iconSize = (if (iconDp > 0) iconDp else 50).dp
    val titleSp = if (textSp > 0) textSp else 12
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap,
            )
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            AppIcon(app = app, size = iconSize, cloneBadge = cloneBadge)
            if (manageMode) {
                Image(
                    painter = painterResource(
                        if (pinned) R.drawable.app_launcher_item_remove_icon
                        else R.drawable.app_launcher_item_add_icon,
                    ),
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-3).dp)
                        .size(24.dp),
                )
            }
        }
        Text(
            text = app.label,
            modifier = Modifier.padding(top = 10.dp),
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = titleSp.sp,
            maxLines = 1,
        )
    }
}

private class PinDragState(
    private val model: PinManageModel,
) {

    var draggingKey: String? by mutableStateOf(null)
        private set

    /** 当前拖着的那个格子；应用/功能共用一套槽位，不再分两条链。 */
    private var draggingItem: PinnedKey? = null

    val isDragging: Boolean get() = draggingKey != null

    var translationX by mutableStateOf(0f)
        private set

    var translationY by mutableStateOf(0f)
        private set

    /** key → 格子中心；[sizes] 是同一格的尺寸（长按落点判定用）。都是渲染时登记的。 */
    private val centers = HashMap<String, Offset>()
    private val sizes = HashMap<String, Size>()
    private var initialSlots = emptyList<Offset>()
    /** 当前混排顺序（只含"看得见的格子"）。 */
    private var currentItems = emptyList<PinnedKey>()
    private var currentSlot = 0
    private var initialCenter = Offset.Zero
    private var totalDrag = Offset.Zero

    /**
     * key → 待播的让位位移（旧槽位中心 − 新槽位中心）。换位那一刻由 [onDrag] 算好，格子在
     * **组合期**取走（[shiftOf]）—— 在 effect 里算会先在新位置画一帧，就是"在终点闪一下"。
     */
    private val pendingShifts = HashMap<String, Offset>()

    fun register(key: String, center: Offset, size: Size) {
        centers[key] = center
        sizes[key] = size
    }

    /** 长按落点抓的是哪一格：取最近的、且落在它自己那格范围里的中心点；没命中就 null。 */
    private fun grabAt(position: Offset): String? {
        var best: String? = null
        var bestDist = Float.MAX_VALUE
        for ((key, center) in centers) {
            val size = sizes[key] ?: continue
            val dx = position.x - center.x
            val dy = position.y - center.y
            if (dx < -(size.width / 2f + SLOT_SLOP_PX) || dx > size.width / 2f + SLOT_SLOP_PX) continue
            if (dy < -(size.height / 2f + SLOT_SLOP_PX) || dy > size.height / 2f + SLOT_SLOP_PX) continue
            val dist = dx * dx + dy * dy
            if (dist < bestDist) {
                bestDist = dist
                best = key
            }
        }
        return best
    }

    /** 这一格现在在哪个槽位（不在拖拽中返回 -1）—— 让位动画的"换了位置没有"就用它判断。 */
    fun slotOf(key: String): Int {
        if (draggingKey == null) return -1
        // 拖拽期间 currentItems 就是屏幕上这一份顺序；不用每格、每帧再向 model 重建一次。
        val local = currentItems.indexOfFirst { dragKeyOf(it) == key }
        if (local >= 0) return local
        return model.visiblePinnedKeys().indexOfFirst { dragKeyOf(it) == key }
    }

    /** 这一格的让位位移（旧 − 新）；没挪过 = null。纯读，组合期调用。 */
    fun shiftOf(key: String): Offset? = pendingShifts[key]

    /** 拖拽中那一格的**当前视觉中心**（槽位中心 + 跟手位移，收藏区坐标）；没在拖 = null。 */
    fun draggingVisualCenter(): Offset? {
        if (draggingKey == null) return null
        val slotCenter = initialSlots.getOrNull(currentSlot) ?: initialCenter
        return slotCenter + Offset(translationX, translationY)
    }

    /** 拖拽中那一格的尺寸（渲染时登记的）；没在拖 = null。 */
    fun draggingSize(): Size? = draggingKey?.let { sizes[it] }

    /** 拖拽中那一格的左上角（收藏区坐标，已含跟手位移）—— 在测量里读，别在组合期读。 */
    fun draggingVisualOffset(size: Size): Offset {
        val center = draggingVisualCenter() ?: return Offset.Zero
        return Offset(center.x - size.width / 2f, center.y - size.height / 2f)
    }

    fun onDragStart(position: Offset) {
        val items = model.visiblePinnedKeys()
        val keys = items.map(::dragKeyOf)
        // 落点表只留"现在真的画着"的格子：取消收藏、折叠到 20 个之外的格子不会自己注销，
        // 留着就是抓得住的幽灵格子（先清再抓，免得抓到一个已经不在的）。
        val alive = keys.toHashSet()
        centers.keys.retainAll(alive)
        sizes.keys.retainAll(alive)
        val key = grabAt(position) ?: return
        val myPos = keys.indexOfFirst { it == key }
        if (myPos < 0) return
        draggingKey = key
        draggingItem = items[myPos]
        currentItems = items
        initialSlots = keys.mapNotNull { centers[it] }
        if (initialSlots.size == keys.size) {
            currentSlot = myPos
            initialCenter = initialSlots[myPos]
        } else {
            currentSlot = 0
            initialCenter = centers[key] ?: Offset.Zero
        }
        pendingShifts.clear()
        totalDrag = Offset.Zero
        translationX = 0f
        translationY = 0f
        // 「长按只放大、怎么拖都不动」这类反馈唯一能事后核对的东西：`slots` 必须等于 `items`
        // （`slots=0` 就是落点表是空的 —— 拖拽只能在原地放大，一个格子都换不了）。用户 2026-10-16。
        val line = "PIN_DRAG_START key=$key items=${keys.size} " +
            "slots=${initialSlots.size} centers=${centers.size} myPos=$myPos"
        if (initialSlots.size == keys.size) {
            android.util.Log.i("BubbleDrawer", line)
        } else {
            android.util.Log.w("BubbleDrawer", "$line SLOTS_MISMATCH")
        }
    }

    fun onDrag(amount: Offset) {
        if (draggingKey == null || initialSlots.isEmpty()) return
        totalDrag += amount
        val fingerPos = initialCenter + totalDrag

        val hysteresisSq = 400f
        var bestSlot = currentSlot
        var bestDistSq = (fingerPos - initialSlots[currentSlot]).getDistanceSquared() - hysteresisSq

        for (i in initialSlots.indices) {
            if (i == currentSlot) continue
            val distSq = (fingerPos - initialSlots[i]).getDistanceSquared()
            if (distSq < bestDistSq) {
                bestDistSq = distSq
                bestSlot = i
            }
        }

        if (bestSlot != currentSlot && bestSlot in currentItems.indices) {
            val from = currentItems[currentSlot]
            val target = currentItems[bestSlot]
            val before = currentItems.map(::dragKeyOf)
            model.movePinnedItem(from, target)
            val reordered = currentItems.toMutableList().apply {
                add(bestSlot, removeAt(currentSlot))
            }
            val after = reordered.map(::dragKeyOf)
            for ((index, movedKey) in after.withIndex()) {
                val previous = before.indexOf(movedKey)
                if (previous < 0 || previous == index) continue
                val fromCenter = initialSlots.getOrNull(previous) ?: continue
                val toCenter = initialSlots.getOrNull(index) ?: continue
                pendingShifts[movedKey] = fromCenter - toCenter
            }
            currentItems = reordered
            currentSlot = bestSlot
        }

        val currentSlotCenter = initialSlots.getOrNull(currentSlot) ?: initialCenter
        translationX = fingerPos.x - currentSlotCenter.x
        translationY = fingerPos.y - currentSlotCenter.y
    }

    fun onDragEnd() {
        val key = draggingKey ?: return
        val item = draggingItem
        draggingKey = null
        draggingItem = null
        translationX = 0f
        translationY = 0f
        initialSlots = emptyList()
        currentItems = emptyList()
        pendingShifts.clear()
        model.persistPinnedOrder()
        android.util.Log.i(
            "BubbleDrawer",
            "PIN_DRAG_END key=$key index=${item?.let { model.pinnedOrder.indexOf(it) } ?: -1}",
        )
    }
}

/**
 * 通用字母快速索引条浮层，支持应用页与功能页复用。
 */
@Composable
private fun GenericLetterBarOverlay(
    letters: List<String>,
    currentLetter: String,
    onLetterSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (letters.isEmpty()) return
    val density = LocalDensity.current
    val barLetters = remember(letters) { letters.map { barGlyph(it) } }

    val normalColor = MiuixTheme.colorScheme.onSurfaceVariantSummary.toArgb()
    val currentTextColor = MiuixTheme.colorScheme.onPrimary.toArgb()
    val selectedBgColor = normalColor

    AndroidView(
        modifier = modifier,
        factory = { context -> LetterIndexBar(context) },
        update = { bar ->
            // The first composition often has no apps or measured header yet.
            // Always replace the callback so it sees the current groups and geometry.
            bar.onLetterSelected = onLetterSelected
            val w = with(density) { 28.dp.roundToPx() }
            bar.minimumWidth = w
            bar.letters = barLetters
            bar.currentLetter = barGlyph(currentLetter)
            bar.centerVertically = true
            bar.allowSampledDisplay = true
            bar.refreshColors(
                normal = normalColor,
                currentText = currentTextColor,
                selectedBg = selectedBgColor,
            )
        },
    )
}

private const val PINNED_GLYPH = "★"
private const val RECOMMEND_GLYPH = "♥"

private fun barGlyph(section: String): String = when (section) {
    "★" -> PINNED_GLYPH
    "推荐" -> RECOMMEND_GLYPH
    else -> section
}

/**
 * 随列表滚动的居中胶囊 TabRow，左右各留出空白。
 *
 * blur 可用时直接用 miuix 的 [GlassSegmentedTabRow]（自带材质、指示器、拖动）；
 * 面板 / 关闭模糊时退回同尺寸的纯色胶囊，交互与布局完全一致。
 */
@Composable
fun CapsuleTabRow(
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop? = null,
    modifier: Modifier = Modifier,
) {
    val tabs = listOf(
        stringResource(R.string.slide_launcher_tab_all_app),
        stringResource(R.string.slide_launcher_tab_all_shortcut),
    )
    if (backdrop != null) {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            GlassSegmentedTabRow(
                tabs = tabs,
                selectedIndex = selectedTabIndex,
                onSelect = onTabSelected,
                backdrop = backdrop,
                modifier = Modifier.fillMaxWidth(0.6f),
                height = 40.dp,
            )
        }
        return
    }
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f))
                .border(
                    width = 0.5.dp,
                    color = MiuixTheme.colorScheme.outline.copy(alpha = 0.2f),
                    shape = CircleShape,
                )
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, title ->
                val selected = selectedTabIndex == index
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (selected) MiuixTheme.colorScheme.primary else Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onTabSelected(index) },
                        )
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        color = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * 快捷方式/功能单元格：图标、单行文字、点击启动或点击勾选/取消。
 */
@Composable
private fun ShortcutCell(
    item: ShortcutItem,
    iconDp: Int,
    textSp: Int,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    showAppBadge: Boolean = false,
    showBadge: Boolean = false,
    isPinned: Boolean = false,
) {
    val iconSize = (if (iconDp > 0) iconDp else 50).dp
    val titleSp = if (textSp > 0) textSp else 12
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap,
            )
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            ShortcutIcon(
                item = item,
                size = iconSize,
                showAppBadge = showAppBadge,
            )
            if (showBadge) {
                Image(
                    painter = painterResource(
                        if (isPinned) R.drawable.app_launcher_item_remove_icon
                        else R.drawable.app_launcher_item_add_icon,
                    ),
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-3).dp)
                        .size(24.dp),
                )
            }
        }
        Text(
            text = item.label,
            modifier = Modifier.padding(top = 10.dp),
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = titleSp.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ShortcutIcon(
    item: ShortcutItem,
    size: Dp,
    showAppBadge: Boolean = false,
) {
    val context = LocalContext.current
    val iconRevision = com.repl.bubbledrawer.data.AppIconCache.revision
    var fallbackBmp by remember(item.packageName, item.id, iconRevision) { mutableStateOf<android.graphics.Bitmap?>(null) }

    val rawBmp = item.iconBitmap
    val rawDrawable = item.iconDrawable

    // 如果未拿到快捷方式自带图标，异步尝试从宿主应用加载应用图标作为兜底，彻底杜绝只显示首字。
    // 必须离开主线程：面板跑在 SystemUI 里，这里一次 getApplicationIcon 就是一次跨进程调用，
    // 每个缺图标的格子都来一发会把系统界面卡住（图标本身另有按包名缓存，见 applicationIcon）。
    if (rawBmp == null && rawDrawable == null && fallbackBmp == null && item.packageName.isNotEmpty()) {
        LaunchedEffect(item.packageName, iconRevision) {
            val loaded = withContext(Dispatchers.IO) {
                ShortcutRepository.applicationIcon(context, item.packageName)
            }
            if (loaded != null) {
                fallbackBmp = loaded
            }
        }
    }

    // remember 不能挂在 elvis 右边：那样它的调用位置会随 item 数据变化（这一帧走了 rawBmp、
    // 下一帧（图标缺失的上报）走 remember），同一 key 的组合槽位序列就变了。
    val drawableBmp = if (rawDrawable != null) {
        remember(rawDrawable) { ShortcutRepository.drawableToBitmap(rawDrawable, ShortcutBridge.ICON_MAX_PX) }
    } else null
    val activeBmp = rawBmp ?: fallbackBmp ?: drawableBmp

    Box(modifier = Modifier.size(size)) {
        if (activeBmp != null) {
            val isTransparent = remember(activeBmp) {
                ShortcutRepository.isTransparentBitmap(activeBmp)
            }
            if (isTransparent) {
                val isLight = remember(activeBmp) {
                    ShortcutRepository.isLightForeground(activeBmp)
                }
                // 透明底的 shortcut：经过视觉归一化（Foreground Normalization），
                // 剔除无效边缘空白，将前景图案尺寸与重心严格归一化居中，并提供高品质圆形底座。
                // 归一化结果按 pinKey 缓存（[ShortcutRepository.normalizedForeground]）：
                // 组合里逐像素重算 + 每次滚回来都新建一张位图是白花的。
                val normalizedBmp = remember(activeBmp) {
                    ShortcutRepository.normalizedForeground(item, activeBmp)
                }
                val plateBg = if (isLight) {
                    MiuixTheme.colorScheme.surfaceVariant
                } else {
                    Color.White
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(plateBg)
                        .border(0.5.dp, Color.Black.copy(alpha = 0.08f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = normalizedBmp.asImageBitmap(),
                        contentDescription = item.label,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                }
            } else {
                // 实底图标：直接充满圆形显示，不加多余 padding
                Image(
                    bitmap = activeBmp.asImageBitmap(),
                    contentDescription = item.label,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            }
        } else {
            // 极限兜底：首字占位（仅在应用完全无法访问时）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = item.label.take(1),
                    color = MiuixTheme.colorScheme.onSurface,
                    fontSize = (size.value * 0.45f).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // 需求 6：添加的功能在左下角显示所属应用图标（参考 Flyme 原生样式）
        if (showAppBadge) {
            val badgeSize = (size.value * 0.42f).dp
            var appBmp by remember(item.packageName, iconRevision, item.appIconBitmap) {
                mutableStateOf(item.appIconBitmap)
            }
            if (appBmp == null && item.packageName.isNotEmpty()) {
                LaunchedEffect(item.packageName, iconRevision) {
                    val loaded = withContext(Dispatchers.IO) {
                        ShortcutRepository.applicationIcon(context, item.packageName, 96)
                    }
                    if (loaded != null) {
                        appBmp = loaded
                    }
                }
            }

            val currentAppBmp = appBmp
            if (currentAppBmp != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (-2).dp, y = 2.dp)
                        .size(badgeSize)
                        .background(MiuixTheme.colorScheme.surface, CircleShape)
                        .padding(1.5.dp)
                        .clip(CircleShape),
                ) {
                    Image(
                        bitmap = currentAppBmp.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }
    }
}
