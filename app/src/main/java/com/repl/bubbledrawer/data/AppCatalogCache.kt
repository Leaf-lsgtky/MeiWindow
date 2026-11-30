package com.repl.bubbledrawer.data

import com.repl.bubbledrawer.pinyin.BubbleApp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** 应用目录的一致快照；卸载发生前启动的扫描不能把旧应用重新写回来。 */
internal class AppCatalogCache {
    data class Snapshot(
        val apps: ImmutableList<BubbleApp> = persistentListOf(),
        val availablePackages: Set<String> = emptySet(),
        val generation: Long = 0,
        val dirty: Boolean = true,
        val enumeratedWhileLocked: Boolean = false,
    )

    @Volatile
    var snapshot = Snapshot()
        private set

    fun needsRefresh(userUnlocked: Boolean): Boolean =
        snapshot.let { it.dirty || it.apps.isEmpty() || (it.enumeratedWhileLocked && userUnlocked) }

    @Synchronized
    fun invalidate(packages: Set<String> = emptySet(), userId: Int? = null) {
        val previous = snapshot
        snapshot = previous.copy(
            apps = previous.apps.filterNot {
                it.packageName in packages && (userId == null || it.userId == userId)
            }.toImmutableList(),
            availablePackages = if (userId == null || userId == 0) {
                previous.availablePackages - packages
            } else {
                previous.availablePackages
            },
            generation = previous.generation + 1,
            dirty = true,
        )
    }

    @Synchronized
    fun publish(
        generation: Long,
        apps: ImmutableList<BubbleApp>,
        availablePackages: Set<String>,
        enumeratedWhileLocked: Boolean,
    ): Boolean {
        if (generation != snapshot.generation) return false
        snapshot = Snapshot(apps, availablePackages, generation, false, enumeratedWhileLocked)
        return true
    }
}
