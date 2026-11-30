package com.repl.bubbledrawer.pin

import com.repl.bubbledrawer.data.PinnedRef
import com.repl.bubbledrawer.pinyin.BubbleApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionsAvailabilityTest {
    private val first = BubbleApp("com.first", "First")
    private val removed = BubbleApp("com.removed", "Removed")
    private val last = BubbleApp("com.last", "Last")
    private fun ref(app: BubbleApp) = PinnedRef(app.packageName, app.userId)

    @Test
    fun allUninstalledPinsShowTheEmptyState() {
        val cells = Sections.build(listOf(first), listOf(ref(removed)), recommend = false)
        assertEquals(listOf(Cell.PinHead, Cell.EmptyHint), cells.take(2))
        assertTrue(cells.filterIsInstance<Cell.Pin>().isEmpty())
    }

    @Test
    fun invalidAndDuplicatePinsDoNotLeaveSlotsOrDuplicateGridKeys() {
        val cells = Sections.build(
            all = listOf(first, last),
            pins = listOf(ref(first), ref(removed), ref(first), ref(last)),
            recommend = false,
        )
        assertEquals(listOf(first, last), cells.filterIsInstance<Cell.Pin>().map { it.app })
        assertFalse(Cell.EmptyHint in cells)
    }

    @Test
    fun staleRecommendationsUseTheLatestCatalogAndCannotResurrectRemovedApps() {
        val renamed = last.copy(label = "New name")
        val cells = Sections.build(
            all = listOf(first, renamed),
            pins = listOf(ref(first)),
            recommend = true,
            recommendedApps = listOf(removed, last, last, first),
        )
        val recommendations = cells.filterIsInstance<Cell.App>().filter { it.section == Sections.RECOMMEND_SECTION }
        assertEquals(listOf(renamed), recommendations.map { it.app })
    }
}
