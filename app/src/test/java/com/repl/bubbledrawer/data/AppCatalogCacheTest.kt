package com.repl.bubbledrawer.data

import com.repl.bubbledrawer.bubble.FanLayout
import com.repl.bubbledrawer.bubble.FanPagination
import com.repl.bubbledrawer.pinyin.BubbleApp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCatalogCacheTest {
    private val first = BubbleApp("com.first", "First")
    private val removed = BubbleApp("com.removed", "Removed")
    private val last = BubbleApp("com.last", "Last")
    private val clone = removed.copy(userId = 999)

    private fun loadedCache() = AppCatalogCache().apply {
        publish(
            generation = 0,
            apps = persistentListOf(first, removed, clone, last),
            availablePackages = setOf(first.packageName, removed.packageName, last.packageName),
            enumeratedWhileLocked = false,
        )
    }

    @Test
    fun uninstallCompactsTilesBeforeSingleAndDoubleLayerPagination() {
        val cache = loadedCache()
        cache.invalidate(setOf(removed.packageName))
        assertEquals(listOf(first, last), cache.snapshot.apps)
        assertFalse(removed.packageName in cache.snapshot.availablePackages)
        assertTrue(cache.needsRefresh(userUnlocked = true))
        for (layers in listOf(FanLayout.LAYERS_SINGLE, FanLayout.LAYERS_DOUBLE)) {
            val pages = FanPagination.pages(
                pinned = cache.snapshot.apps.map { it.packageName },
                recommended = listOf("rec.1", "rec.2", "rec.3"),
                capacity = FanLayout.tilesPerPage(5, layers),
                autoFillRecommend = true,
                more = { "More" },
            )
            assertEquals(listOf("com.first", "com.last", "rec.1", "rec.2", "rec.3", "More"), pages.single())
        }
    }

    @Test
    fun removingOnlyTheClonePreservesTheMainAppAndItsFunctions() {
        val cache = loadedCache()
        cache.invalidate(setOf(removed.packageName), userId = 999)
        assertEquals(listOf(first, removed, last), cache.snapshot.apps)
        assertTrue(removed.packageName in cache.snapshot.availablePackages)
    }

    @Test
    fun removingMainAppDoesNotRemoveItsClone() {
        val cache = loadedCache()
        cache.invalidate(setOf(removed.packageName), userId = 0)
        assertEquals(listOf(first, clone, last), cache.snapshot.apps)
        assertFalse(removed.packageName in cache.snapshot.availablePackages)
    }

    @Test
    fun scanStartedBeforeUninstallCannotPublishRemovedAppsAgain() {
        val cache = loadedCache()
        val beforeUninstall = cache.snapshot
        cache.invalidate(setOf(removed.packageName), userId = 0)
        assertFalse(cache.publish(beforeUninstall.generation, beforeUninstall.apps, beforeUninstall.availablePackages, false))
        assertFalse(removed in cache.snapshot.apps)
        val latest = cache.snapshot
        assertTrue(cache.publish(latest.generation, latest.apps, latest.availablePackages, false))
        assertFalse(cache.needsRefresh(userUnlocked = true))
    }

    @Test
    fun unlockRefreshesAProvisionalCatalog() {
        val cache = AppCatalogCache()
        assertTrue(cache.needsRefresh(userUnlocked = false))
        cache.publish(0, persistentListOf(first), setOf(first.packageName), enumeratedWhileLocked = true)
        assertFalse(cache.needsRefresh(userUnlocked = false))
        assertTrue(cache.needsRefresh(userUnlocked = true))
    }

    @Test
    fun installingOrUpdatingMakesTheCatalogDirtyWithoutDeletingOtherApps() {
        val cache = loadedCache()
        cache.invalidate(setOf("com.new"), userId = 0)
        assertEquals(listOf(first, removed, clone, last), cache.snapshot.apps)
        assertTrue(cache.needsRefresh(userUnlocked = true))
    }

    @Test
    fun emptyEnumerationStillGetsARetryInsteadOfBeingCachedForever() {
        val cache = AppCatalogCache()
        cache.publish(0, persistentListOf(), emptySet(), enumeratedWhileLocked = false)
        assertTrue(cache.needsRefresh(userUnlocked = true))
    }
}
