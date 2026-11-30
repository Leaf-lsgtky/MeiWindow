package com.repl.bubbledrawer.pin

/** Letter-index positions in the native grids, including their scrolling header items. */
internal object PinManageGridSections {
    // The shared_pins and page_tabs full-span items precede both catalogs.
    private const val HEADER_ITEM_COUNT = 2

    fun appIndex(cells: List<Cell>, section: String): Int {
        if (section == Sections.PIN_SECTION) return 0
        val index = cells.indexOfFirst { it is Cell.Label && it.text == section }
        return if (index < 0) -1 else HEADER_ITEM_COUNT + index
    }

    fun appSection(cells: List<Cell>, firstVisibleIndex: Int): String {
        val first = (firstVisibleIndex - HEADER_ITEM_COUNT).coerceAtMost(cells.lastIndex)
        for (index in first downTo 0) {
            val cell = cells[index]
            if (cell is Cell.Label) return cell.text
        }
        return Sections.PIN_SECTION
    }

    fun functionIndex(groups: List<AppFunctionGroup>, loading: Boolean, letter: String): Int {
        if (letter == Sections.PIN_SECTION) return 0
        var index = functionStart(loading)
        for (group in groups) {
            if (group.letter() == letter) return index
            index += 1 + group.items.size
        }
        return -1
    }

    fun functionSection(groups: List<AppFunctionGroup>, loading: Boolean, firstVisibleIndex: Int): String {
        var index = functionStart(loading)
        var section = Sections.PIN_SECTION
        for (group in groups) {
            if (firstVisibleIndex < index) break
            section = group.letter()
            index += 1 + group.items.size
        }
        return section
    }

    // Built-in aggregate payment follows the two header items; loading adds one row.
    private fun functionStart(loading: Boolean): Int = HEADER_ITEM_COUNT + 1 + if (loading) 1 else 0

    private fun AppFunctionGroup.letter(): String {
        val first = sortKey.firstOrNull()?.uppercaseChar() ?: '#'
        return if (first in 'A'..'Z') first.toString() else "#"
    }
}
