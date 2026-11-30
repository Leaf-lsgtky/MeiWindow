package com.repl.bubbledrawer.data

import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import com.repl.bubbledrawer.pin.Cell
import com.repl.bubbledrawer.pin.Sections
import com.repl.bubbledrawer.pinyin.AppSearch
import com.repl.bubbledrawer.pinyin.BubbleApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock

class LauncherActivityAvailabilityTest {
    /** Runtime-enabled aliases still carry the manifest's enabled=false in ActivityInfo. */
    private fun resolvedLauncher(
        manifestEnabled: Boolean = false,
        applicationEnabled: Boolean = true,
        applicationFlags: Int = ApplicationInfo.FLAG_INSTALLED,
    ): ActivityInfo = mock(ActivityInfo::class.java).apply {
        enabled = manifestEnabled
        applicationInfo = mock(ApplicationInfo::class.java).apply {
            enabled = applicationEnabled
            flags = applicationFlags
        }
    }

    @Test
    fun runtimeEnabledIconAliasKeepsAyugramInTheASectionAndSearch() {
        val ayugram = BubbleApp("com.ayugram.android", "AyuGram")
        val other = BubbleApp("com.other", "Other")
        val resolved = listOf(resolvedLauncher() to ayugram, resolvedLauncher(true) to other)
        val apps = resolved.filter { (activity, _) -> activity.isAvailableResolvedLauncher() }
            .map { (_, app) -> app }
        val cells = Sections.visible(
            Sections.build(apps, pins = emptyList(), recommend = false),
            pinnedExpanded = false,
            recommendExpanded = false,
        ).dropWhile { it !is Cell.Label }

        assertEquals(listOf("A", "O"), Sections.labelsOf(cells))
        val aGroup = cells.filterIsInstance<Cell.App>().filter { it.section == "A" }.map { it.app }
        assertEquals(listOf(ayugram), aGroup)
        assertEquals(listOf(ayugram), AppSearch.filter(apps, "ayu"))
    }

    @Test
    fun availableMainActivityIsRetained() {
        assertTrue(resolvedLauncher(manifestEnabled = true).isAvailableResolvedLauncher())
    }

    @Test
    fun disabledApplicationIsStillExcluded() {
        assertFalse(
            resolvedLauncher(manifestEnabled = true, applicationEnabled = false).isAvailableResolvedLauncher(),
        )
    }

    @Test
    fun uninstalledApplicationIsStillExcluded() {
        assertFalse(
            resolvedLauncher(manifestEnabled = true, applicationFlags = 0).isAvailableResolvedLauncher(),
        )
    }

    @Test
    fun suspendedApplicationIsStillExcluded() {
        assertFalse(
            resolvedLauncher(
                manifestEnabled = true,
                applicationFlags = ApplicationInfo.FLAG_INSTALLED or ApplicationInfo.FLAG_SUSPENDED,
            ).isAvailableResolvedLauncher(),
        )
    }

    @Test
    fun enabledAliasDoesNotBypassApplicationAvailability() {
        assertFalse(resolvedLauncher(applicationEnabled = false).isAvailableResolvedLauncher())
        assertFalse(resolvedLauncher(applicationFlags = 0).isAvailableResolvedLauncher())
        assertFalse(
            resolvedLauncher(applicationFlags = ApplicationInfo.FLAG_INSTALLED or ApplicationInfo.FLAG_SUSPENDED)
                .isAvailableResolvedLauncher(),
        )
    }
}
