package com.repl.bubbledrawer.pin

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.OnBackInvokedDefaultInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import com.repl.bubbledrawer.ui.theme.BubbleDrawerTheme
import com.repl.bubbledrawer.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * View-tree owners for a [ComposeView] that lives in a window with NO Activity — the
 * SystemUI overlay panel. Compose needs a LifecycleOwner (recomposer cancellation), a
 * ViewModelStoreOwner, a SavedStateRegistryOwner (`rememberSaveable` inside miuix's
 * TopAppBar state), and a NavigationEventDispatcherOwner (Glass search's back handler).
 * Owners are tagged on the view and driven by [resume]/[destroy] from the host window cycle.
 */
class OverlayComposeOwners : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner,
    NavigationEventDispatcherOwner {

    private val registry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val navigationEventDispatcher = NavigationEventDispatcher()

    init {
        savedStateController.performRestore(null)
    }

    /** Window is up: composition runs, rememberSaveable can restore. */
    fun resume() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    /** Window is down: the recomposer is cancelled and the store is cleared. */
    fun destroy() {
        navigationEventDispatcher.dispose()
        registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }

    fun attachTo(view: View) {
        setViewTreeOwner(
            view,
            className = "androidx.lifecycle.ViewTreeLifecycleOwner",
            owner = this as LifecycleOwner,
        )
        setViewTreeOwner(
            view,
            className = "androidx.lifecycle.ViewTreeViewModelStoreOwner",
            owner = this as ViewModelStoreOwner,
        )
        setViewTreeOwner(
            view,
            className = "androidx.savedstate.ViewTreeSavedStateRegistryOwner",
            owner = this as SavedStateRegistryOwner,
        )
        setViewTreeOwner(
            view,
            className = "androidx.navigationevent.ViewTreeNavigationEventDispatcherOwner",
            owner = this as NavigationEventDispatcherOwner,
        )
    }


    /**
     * Reflective `ViewTreeXxx.set(view, owner)`.
     *
     * Why reflection: the three ViewTree setter classes are Java classes in
     * lifecycle-runtime / lifecycle-viewmodel / savedstate, but the Kotlin compile
     * classpath resolves them from an artifact variant where they are not visible
     * (AGP 9 built-in Kotlin + KMP metadata) — verified by a minimal import probe that
     * failed against the same classpath where javap finds the class in the aar. At
     * RUNTIME the real classes are present (they ship inside this APK), so reflection
     * is not a behavior change, only a link-time workaround. Same trick the module
     * already uses for @hide platform input classes (compileOnly(:hiddenapi)).
     */
    private fun setViewTreeOwner(view: View, className: String, owner: Any) {
        runCatching {
            val holder = Class.forName(className)
            val ownerType = holder.methods.firstOrNull { it.name == "set" }?.parameterTypes?.get(1)
                ?: throw NoSuchMethodException("$className.set")
            val setter = holder.getMethod("set", View::class.java, ownerType)
            setter.invoke(null, view, owner)
            // VERIFY the write landed by reading back through the same class's `get`. If
            // set/get disagree (two copies of this class in one process → different tag
            // ids), fail loudly HERE instead of inside ComposeView.attach later.
            val getter = holder.methods.firstOrNull { it.name == "get" }
            val readBack = getter?.invoke(null, view)
            android.util.Log.i(
                "BubbleDrawer",
                "VTREE $className ok readback=" + (readBack != null) +
                    " sameOwner=" + (readBack === owner),
            )
            if (readBack !== owner) {
                android.util.Log.w(
                    "BubbleDrawer",
                    "VTREE MISMATCH $className: set/get disagree — duplicate class copies " +
                        "with different tag ids in this process",
                )
            }
        }.onFailure {
            android.util.Log.w("BubbleDrawer", "ViewTree owner setup failed: $className", it)
        }
    }
}

/**
 * The 更多 panel content: the SAME [PinManageScreen] the Activity hosts, inside the
 * SystemUI overlay window (方案 B). The page records its own opaque content backdrop for
 * the Glass top bar, segmented tabs, and search overlay. It does not sample the underlying
 * app window, which keeps the floating panel's appearance independent of the app behind it.
 *
 * Font/display scaling note: the caller wraps the Context so the panel ignores the
 * system font scale; [BubbleDrawerTheme] still resolves the same palette.
 *
 * Theme note: the panel lives in SystemUI, but follows the theme picked in the app
 * (mirrored into the shared prefs) instead of being pinned to a white light palette.
 */
object PanelContentFactory {
    /**
     * Builds the panel content and its view-tree owners.
     *
     * @param windowRoot the view that will be added to WindowManager as the window root
     *   (the panel FrameLayout). Compose's `updateAutoCreatedComposeViewContext` looks up
     *   the owners on **`findViewTreeComposeViewRoot(this)`** — the window-root view, NOT
     *   the ComposeView itself — so the owners MUST be tagged on the root too. Setting
     *   them only on the ComposeView reads back fine (same tag id) and still crashes with
     *   "ViewTreeLifecycleOwner not found from FrameLayout" on first attach.
     */
    fun create(
        windowRoot: android.view.ViewGroup,
        context: Context,
        themeMode: ColorSchemeMode,
        model: PinManageModel,
        iconDp: Int,
        textSp: Int,
        onLaunch: (com.repl.bubbledrawer.pinyin.BubbleApp) -> Unit,
        onClose: () -> Unit,
        onFocusChange: ((Boolean) -> Unit)? = null,
        onLaunchShortcut: ((com.repl.bubbledrawer.shortcut.ShortcutItem) -> Unit)? = { item ->
            // 聚合支付不启动任何应用：把联系人条切到聚合支付模式（quickPayTrigger，见 ContactBarController）。
            // 其它快捷方式直接启动；面板本来就跑在 SystemUI 进程。
            if (com.repl.bubbledrawer.shortcut.AggregatePayment.isEntry(item)) {
                com.repl.bubbledrawer.contactbar.quickPayTrigger?.invoke()
            } else {
                com.repl.bubbledrawer.shortcut.ShortcutRepository.launchShortcut(context, item)
            }
            onClose()
        },
    ): ComposeView {
        val owners = OverlayComposeOwners()
        // Resume BEFORE the first composition: the recomposer reads the lifecycle state on
        // start, and a CREATED-only owner would postpone every effect to attach time.
        owners.resume()
        val view = ComposeView(context)
        // Tag BOTH ends of the lookup: the root (what compose queries at attach) and the
        // ComposeView (its own ensureCompositionCreated path).
        owners.attachTo(windowRoot)
        owners.attachTo(view)
        view.setContent {
            // The panel follows the app's theme selection (System / Light / Dark / Monet-*).
            // The window background is a View owned by FanHost, outside Compose, so it has
            // to be recoloured here too — otherwise a dark Compose page sits on white.
            BubbleDrawerTheme(
                themeMode = themeMode,
                blurEnabled = true,
            ) {
                val panelSurfaceArgb = MiuixTheme.colorScheme.surface.toArgb()
                SideEffect {
                    (windowRoot.background as? GradientDrawable)?.setColor(panelSurfaceArgb)
                }
                // LocalContext: the themed module-resources context, so R.string/R.color
                // inside the panel resolve to the MODULE's values.
                // LocalView: deliberately NOT overridden — compose provides its own
                // internal root view here, and AndroidView casts it to the node Owner;
                // supplying the outer ComposeView crashes inside viewinterop.
                CompositionLocalProvider(
                    LocalContext provides context,
                    LocalNavigationEventDispatcherOwner provides owners,
                ) {
                    DisposableEffect(windowRoot) {
                        // This overlay has no ComponentActivity to connect system back events.
                        // Bind the search handler to this window's dispatcher after attachment;
                        // FanHost's dispatchKeyEvent continues to handle legacy back keys.
                        var input: OnBackInvokedDefaultInput? = null
                        val listener = object : View.OnAttachStateChangeListener {
                            override fun onViewAttachedToWindow(view: View) {
                                val dispatcher = view.findOnBackInvokedDispatcher() ?: return
                                input = OnBackInvokedDefaultInput(dispatcher).also {
                                    owners.navigationEventDispatcher.addInput(it)
                                }
                            }

                            override fun onViewDetachedFromWindow(view: View) {
                                input?.let(owners.navigationEventDispatcher::removeInput)
                                input = null
                            }
                        }
                        windowRoot.addOnAttachStateChangeListener(listener)
                        if (windowRoot.isAttachedToWindow) {
                            listener.onViewAttachedToWindow(windowRoot)
                        }
                        onDispose {
                            windowRoot.removeOnAttachStateChangeListener(listener)
                            input?.let(owners.navigationEventDispatcher::removeInput)
                            owners.destroy()
                        }
                    }
                    androidx.compose.runtime.LaunchedEffect(model.isSearching) {
                        onFocusChange?.invoke(model.isSearching)
                    }
                    val backdrop = rememberBlurBackdrop()
                    val scrollBehavior = MiuixScrollBehavior()
                    PinManageScreen(
                        model = model,
                        chrome = Chrome.PANEL,
                        iconDp = iconDp,
                        textSp = textSp,
                        onLaunch = onLaunch,
                        onClose = onClose,
                        onToggleManage = model::toggleManageMode,
                        manageLabel = manageLabelOf(model),
                        backdrop = backdrop,
                        scrollBehavior = scrollBehavior,
                        onLaunchShortcut = onLaunchShortcut,
                    )
                }
            }
        }
        return view
    }

    @androidx.compose.runtime.Composable
    private fun manageLabelOf(model: PinManageModel): String =
        androidx.compose.ui.res.stringResource(
            if (model.manageMode) {
                com.repl.bubbledrawer.R.string.action_app_manager_complate
            } else {
                com.repl.bubbledrawer.R.string.action_app_manager
            },
        )
}
