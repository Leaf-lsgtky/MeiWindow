package com.repl.bubbledrawer.pin

import com.repl.bubbledrawer.pinyin.BubbleApp
import com.repl.bubbledrawer.shortcut.ShortcutItem
import com.repl.bubbledrawer.shortcut.ShortcutType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PinManageModelAvailabilityTest {
    private val old = BubbleApp("com.removed", "Removed")
    private val current = BubbleApp("com.current", "Current")

    @Test
    fun olderReloadCannotRestoreAnUninstalledAppAfterTheNewerReload() = runBlocking {
        val oldLoad = CompletableDeferred<ImmutableList<BubbleApp>>()
        val latestLoad = CompletableDeferred<ImmutableList<BubbleApp>>()
        var calls = 0
        val model = PinManageModel(
            loadApps = { if (calls++ == 0) oldLoad.await() else latestLoad.await() },
            pinsOf = { emptyList() },
            onOrderChange = {},
            recommendConfig = { false to 0 },
            mainDispatcher = Dispatchers.Unconfined,
        )
        try {
            model.reload()
            model.reload()
            latestLoad.complete(persistentListOf(current))
            assertEquals(listOf(current), model.apps)
            oldLoad.complete(persistentListOf(old, current))
            assertEquals(listOf(current), model.apps)
        } finally {
            model.release()
        }
    }

    @Test
    fun staleFunctionDetailsDoNotKeepAnUninstalledHostInThePanel() {
        val removed = ShortcutItem("scan", old.packageName, "Removed scan", type = ShortcutType.APP_SHORTCUT)
        val available = removed.copy(packageName = current.packageName, label = "Current scan")
        val disabled = available.copy(id = "disabled", isEnabled = false)
        val details = listOf(removed, available, disabled)
        val savedKeys = details.map { it.pinKey }
        val model = PinManageModel(
            loadApps = { persistentListOf(current) },
            pinsOf = { emptyList() },
            onOrderChange = {},
            recommendConfig = { false to 0 },
            functionPinsOf = { savedKeys },
            pinnedFunctionItems = { details },
            isFunctionPackageAvailable = { it == current.packageName },
            mainDispatcher = Dispatchers.Unconfined,
        )
        try {
            model.refreshFunctionPins()
            assertEquals(listOf(available), model.allShortcuts)
            assertEquals(listOf(available), model.pinnedFunctions)
            assertEquals("刷新只过滤显示，不把暂时不可用的收藏写回清空", savedKeys, model.functionPins)
        } finally {
            model.release()
        }
    }
}
