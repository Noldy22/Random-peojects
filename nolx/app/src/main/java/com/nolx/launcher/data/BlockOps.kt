package com.nolx.launcher.data

/**
 * Small helpers for editing the home layout. Blocks live either on the main home page
 * ([LauncherSettings.homeBlocks]) or on the Today page ([LauncherSettings.todayBlocks]);
 * operations by id work on whichever list holds the block.
 */
object BlockOps {
    fun find(s: LauncherSettings, id: String): HomeBlock? =
        s.homeBlocks.firstOrNull { it.id == id } ?: s.todayBlocks.firstOrNull { it.id == id }

    fun isToday(s: LauncherSettings, id: String) = s.homeBlocks.none { it.id == id } && s.todayBlocks.any { it.id == id }

    private fun list(s: LauncherSettings, today: Boolean) = if (today) s.todayBlocks else s.homeBlocks
    private fun with(s: LauncherSettings, today: Boolean, l: List<HomeBlock>) =
        if (today) s.copy(todayBlocks = l) else s.copy(homeBlocks = l)

    private fun edit(s: LauncherSettings, id: String, f: (MutableList<HomeBlock>) -> Unit): LauncherSettings {
        val today = isToday(s, id)
        val l = list(s, today).toMutableList()
        f(l)
        return with(s, today, l)
    }

    /** Moves a block past its next visible neighbour (dir = -1 up, +1 down). */
    fun move(s: LauncherSettings, id: String, dir: Int): LauncherSettings = edit(s, id) { list ->
        val i = list.indexOfFirst { it.id == id }
        if (i < 0) return@edit
        var j = i + dir
        while (j in list.indices && !list[j].enabled) j += dir
        if (j !in list.indices) return@edit
        val b = list.removeAt(i)
        list.add(j, b)
    }

    fun moveTo(s: LauncherSettings, from: Int, to: Int, today: Boolean = false): LauncherSettings {
        val l = list(s, today).toMutableList()
        if (from !in l.indices || to !in l.indices) return s
        l.add(to, l.removeAt(from))
        return with(s, today, l)
    }

    fun remove(s: LauncherSettings, id: String) =
        s.copy(homeBlocks = s.homeBlocks.filterNot { it.id == id }, todayBlocks = s.todayBlocks.filterNot { it.id == id })

    fun replace(s: LauncherSettings, block: HomeBlock) = s.copy(
        homeBlocks = s.homeBlocks.map { if (it.id == block.id) block else it },
        todayBlocks = s.todayBlocks.map { if (it.id == block.id) block else it },
    )

    fun add(s: LauncherSettings, block: HomeBlock, today: Boolean = false): LauncherSettings {
        val l = list(s, today).toMutableList()
        if (today) {
            // Above the final flexible spacer, if any.
            val flex = l.indexOfLast { it.type == BlockType.SPACER && it.heightDp == 0 }
            if (flex >= 0) l.add(flex, block) else l.add(block)
        } else {
            // Put new blocks above the pinned footer / dock if there is one, otherwise at the end.
            val pinned = if (s.pages.enabled) l.indexOfFirst { it.pinned } else -1
            val dock = l.indexOfLast { it.type == BlockType.DOCK }
            val at = when {
                pinned >= 0 -> pinned
                dock >= 0 -> dock
                else -> -1
            }
            if (at >= 0) l.add(at, block) else l.add(block)
        }
        return with(s, today, l)
    }

    fun newBlock(type: BlockType): HomeBlock {
        val base = HomeBlock(type = type, style = BlockStyles.default(type))
        return when (type) {
            BlockType.SPACER -> base.copy(heightDp = 24)
            BlockType.FAVORITES -> base.copy(columns = 4)
            BlockType.DOCK -> base.copy(columns = 5)
            BlockType.QUICK_ACTIONS -> base.copy(actions = listOf("flashlight", "camera", "wifi", if (Edition.full) "lock" else "alarm"), align = Align.CENTER)
            BlockType.NOTE -> base.copy(text = "Stay hungry. Stay focused.")
            BlockType.WIDGET -> base.copy(heightDp = 180)
            else -> base
        }
    }

    fun addAppTo(s: LauncherSettings, blockId: String, appKey: String, current: List<String>): LauncherSettings {
        val b = find(s, blockId) ?: return s
        val base = b.apps.ifEmpty { current }
        if (appKey in base) return s
        return replace(s, b.copy(apps = base + appKey))
    }
}
