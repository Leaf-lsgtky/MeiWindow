package com.repl.bubbledrawer.pin

import com.repl.bubbledrawer.pinyin.BubbleApp
import com.repl.bubbledrawer.shortcut.ShortcutItem
import com.repl.bubbledrawer.shortcut.ShortcutType
import org.junit.Assert.assertEquals
import org.junit.Test

class PinManageGridSectionsTest {
    private val first = BubbleApp("com.first", "Alpha")
    private val second = BubbleApp("com.second", "Beta")
    private val cells = listOf(
        Cell.Label(Sections.RECOMMEND_SECTION),
        Cell.App(first, Sections.RECOMMEND_SECTION),
        Cell.Expand(Sections.RECOMMEND_SECTION),
        Cell.Label("A"),
        Cell.App(first, "A"),
        Cell.Label("B"),
        Cell.App(second, "B"),
    )

    @Test
    fun appDestinationsIncludeScrollingHeadersAndRecommendationExpandRow() {
        assertEquals(0, PinManageGridSections.appIndex(cells, Sections.PIN_SECTION))
        assertEquals(2, PinManageGridSections.appIndex(cells, Sections.RECOMMEND_SECTION))
        assertEquals(5, PinManageGridSections.appIndex(cells, "A"))
        assertEquals(7, PinManageGridSections.appIndex(cells, "B"))
        assertEquals(-1, PinManageGridSections.appIndex(cells, "Z"))
    }

    @Test
    fun appHighlightUsesTheSamePositionsAsLetterDestinations() {
        assertEquals(Sections.PIN_SECTION, PinManageGridSections.appSection(cells, 0))
        assertEquals(Sections.PIN_SECTION, PinManageGridSections.appSection(cells, 1))
        assertEquals(Sections.RECOMMEND_SECTION, PinManageGridSections.appSection(cells, 4))
        assertEquals("A", PinManageGridSections.appSection(cells, 6))
        assertEquals("B", PinManageGridSections.appSection(cells, 9))
        assertEquals(Sections.PIN_SECTION, PinManageGridSections.appSection(emptyList(), 0))
    }

    @Test
    fun functionDestinationsCountHeadersPaymentAndAllEarlierGroups() {
        val groups = listOf(group("Alpha", 2), group("Another", 1), group("Charlie", 3))
        assertEquals(0, PinManageGridSections.functionIndex(groups, false, Sections.PIN_SECTION))
        assertEquals(3, PinManageGridSections.functionIndex(groups, false, "A"))
        assertEquals(8, PinManageGridSections.functionIndex(groups, false, "C"))
        assertEquals(9, PinManageGridSections.functionIndex(groups, true, "C"))
        assertEquals(-1, PinManageGridSections.functionIndex(groups, false, "Z"))
    }

    @Test
    fun functionHighlightRetainsTheLastSectionAtTheFooterAndHandlesLoading() {
        val groups = listOf(group("Alpha", 2), group("Charlie", 3), group("", 1))
        assertEquals(Sections.PIN_SECTION, PinManageGridSections.functionSection(groups, true, 3))
        assertEquals("A", PinManageGridSections.functionSection(groups, true, 4))
        assertEquals("C", PinManageGridSections.functionSection(groups, true, 7))
        assertEquals("#", PinManageGridSections.functionSection(groups, true, 13))
        assertEquals(Sections.PIN_SECTION, PinManageGridSections.functionSection(emptyList(), false, 0))
    }

    private fun group(name: String, count: Int) = AppFunctionGroup(
        appName = name,
        sortKey = name.lowercase(),
        items = List(count) { index ->
            ShortcutItem(
                id = "$name-$index",
                packageName = "com.example",
                label = "$name $index",
                type = ShortcutType.APP_SHORTCUT,
            )
        },
    )
}
