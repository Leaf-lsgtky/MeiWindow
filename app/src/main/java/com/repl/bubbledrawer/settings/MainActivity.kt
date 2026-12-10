package com.repl.bubbledrawer.settings

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animate
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repl.bubbledrawer.R
import com.repl.bubbledrawer.app.AppSettings
import com.repl.bubbledrawer.ui.component.PagerNavigationSpringSpec
import com.repl.bubbledrawer.ui.screen.features.FeaturesPageView
import com.repl.bubbledrawer.ui.screen.home.HomePageView
import com.repl.bubbledrawer.ui.screen.settings.SettingsPageView
import com.repl.bubbledrawer.ui.theme.BubbleDrawerTheme
import com.repl.bubbledrawer.ui.util.PageHost
import com.repl.bubbledrawer.ui.util.pageBackdrop
import com.repl.bubbledrawer.ui.util.rememberBlurBackdrop
import com.repl.bubbledrawer.xposed.SettingsStore
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.ControlCenter
import top.yukonga.miuix.kmp.icon.glass.HomeFill
import top.yukonga.miuix.kmp.icon.glass.SettingsFill
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Main entrance activity structured with 3 glass tabs:
 * 1. 首页 (Home) - 状态监控与核心全局开关
 * 2. 功能 (Features) - 各核心独立功能专页分类中心
 * 3. 设置 (Settings) - 主题、视觉效果、备份管理与关于页入口
 *
 * 关于 is NOT a tab: it is a secondary Activity opened from 设置, exactly like 外观与主题 and
 * 模块运行诊断. Its hero + light-effect layout does not belong in a horizontally-swiped pager,
 * and the bottom bar stays reserved for the three pages used every day.
 */
class MainActivity : ComponentActivity() {

    private var settingsEpoch by mutableIntStateOf(0)

    // Theme is lifted to the Activity so the 设置 page can switch it in place: changing
    // this state re-composes BubbleDrawerTheme immediately, with no Activity recreation.
    private var currentThemeMode by mutableStateOf(ColorSchemeMode.System)

    override fun onResume() {
        super.onResume()
        settingsEpoch++
        currentThemeMode = runCatching {
            ColorSchemeMode.valueOf(AppSettings.load(this).themeMode)
        }.getOrDefault(ColorSchemeMode.System)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        currentThemeMode = runCatching {
            ColorSchemeMode.valueOf(AppSettings.load(this).themeMode)
        }.getOrDefault(ColorSchemeMode.System)

        val actions = StoreSettingsActions(applicationContext)
        val stateFlow = SettingsStore.observe(applicationContext)

        setContent {
            val appSettings = remember(settingsEpoch) { AppSettings.load(this@MainActivity) }

            BubbleDrawerTheme(
                themeMode = currentThemeMode,
                blurEnabled = appSettings.isBlurEnabled,
            ) {
                val state by stateFlow.collectAsStateWithLifecycle(
                    initialValue = SettingsStore.currentState(applicationContext),
                )

                MainContent(
                    state = state,
                    actions = actions,
                    isFloatingNavbar = appSettings.isFloatingNavbar,
                    themeMode = currentThemeMode,
                    onThemeModeChange = { mode ->
                        currentThemeMode = mode
                        val current = AppSettings.load(this@MainActivity)
                        AppSettings.save(this@MainActivity, current.copy(themeMode = mode.name))
                        SettingsStore.setThemeMode(this@MainActivity, mode.name)
                    },
                )
            }
        }
    }
}

@Composable
private fun MainContent(
    state: com.repl.bubbledrawer.xposed.SettingsUiState,
    actions: SettingsActions,
    isFloatingNavbar: Boolean,
    themeMode: ColorSchemeMode,
    onThemeModeChange: (ColorSchemeMode) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    var selectedIndex by remember { mutableIntStateOf(0) }
    var isNavigating by remember { mutableStateOf(false) }
    var navJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val scope = rememberCoroutineScope()

    val items = listOf(
        stringResource(R.string.tab_home),
        stringResource(R.string.tab_features),
        stringResource(R.string.tab_settings),
    )
    val icons: List<ImageVector> = listOf(
        MiuixIcons.Glass.HomeFill,
        MiuixIcons.Glass.ControlCenter,
        MiuixIcons.Glass.SettingsFill,
    )

    LaunchedEffect(pagerState.currentPage) {
        if (!isNavigating && selectedIndex != pagerState.currentPage) {
            selectedIndex = pagerState.currentPage
        }
    }

    // Recorded around the pager only: the navigation bar floats above it and samples it,
    // but must not be part of the recording itself.
    val navBackdrop = rememberBlurBackdrop()

    fun goToPage(index: Int) {
        if (index == selectedIndex) return
        navJob?.cancel()
        selectedIndex = index
        isNavigating = true
        navJob = scope.launch {
            val myJob = coroutineContext.job
            try {
                pagerState.scroll(MutatePriority.UserInput) {
                    val layoutInfo = pagerState.layoutInfo
                    val pageSize = layoutInfo.pageSize + layoutInfo.pageSpacing
                    val currentDistanceInPages =
                        index - pagerState.currentPage - pagerState.currentPageOffsetFraction
                    val scrollPixels = currentDistanceInPages * pageSize
                    var previousValue = 0f
                    animate(
                        initialValue = 0f,
                        targetValue = scrollPixels,
                        animationSpec = PagerNavigationSpringSpec,
                    ) { currentValue, _ ->
                        previousValue += scrollBy(currentValue - previousValue)
                    }
                }
                if (pagerState.currentPage != index) {
                    pagerState.scrollToPage(index)
                }
            } finally {
                if (navJob == myJob) {
                    isNavigating = false
                    if (pagerState.currentPage != index) {
                        selectedIndex = pagerState.currentPage
                    }
                }
            }
        }
    }

    // Back goes to first tab before leaving app
    BackHandler(enabled = selectedIndex != 0) {
        goToPage(0)
    }

    PageHost(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MiuixTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            popupHost = {},
            bottomBar = {
                BottomBar(
                    isFloating = isFloatingNavbar,
                    items = items,
                    icons = icons,
                    selectedIndex = selectedIndex,
                    backdrop = navBackdrop,
                    onItemSelected = { goToPage(it) },
                )
            },
        ) { globalPadding ->
            val navBarHeight = globalPadding.calculateBottomPadding()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (navBackdrop != null) Modifier.pageBackdrop(navBackdrop) else Modifier),
            ) {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    overscrollEffect = null,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    when (page) {
                        0 -> HomePageView(
                            state = state,
                            actions = actions,
                            extraBottomPadding = navBarHeight,
                        )
                        1 -> FeaturesPageView(
                            extraBottomPadding = navBarHeight,
                        )
                        2 -> SettingsPageView(
                            extraBottomPadding = navBarHeight,
                            themeMode = themeMode,
                            onThemeModeChange = onThemeModeChange,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomBar(
    isFloating: Boolean,
    items: List<String>,
    icons: List<ImageVector>,
    selectedIndex: Int,
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop?,
    onItemSelected: (Int) -> Unit,
) {
    val glassItems = remember(items, icons) {
        items.mapIndexed { index, label ->
            GlassNavigationItem(
                icon = icons[index],
                label = label,
                contentDescription = label,
            )
        }
    }
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Same sizing rule as InstallerX-Revived's floating bottom bar: each destination
        // keeps a 76.dp minimum slot, and the capsule itself only spans that content instead
        // of stretching across the whole window. The cap leaves breathing room on narrow screens.
        val horizontalMargin = if (isFloating) 24.dp else 12.dp
        val desiredWidth = 76.dp * items.size + GlassNavigationBarDefaults.ContentPaddingHorizontal * 2
        val barWidth = desiredWidth.coerceAtMost((maxWidth - horizontalMargin * 2).coerceAtLeast(96.dp))
        GlassNavigationBar(
            items = glassItems,
            selectedIndex = selectedIndex,
            onSelect = onItemSelected,
            backdrop = backdrop,
            modifier = Modifier.width(barWidth),
        )
    }
}
