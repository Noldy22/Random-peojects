package com.nolx.launcher.data

/** Small helpers for editing the home layout. */
object BlockOps {
    /** Moves a block past its next visible neighbour (dir = -1 up, +1 down). */
    fun move(s: LauncherSettings, id: String, dir: Int): LauncherSettings {
        val list = s.homeBlocks.toMutableList()
        val i = list.indexOfFirst { it.id == id }
        if (i < 0) return s
        var j = i + dir
        while (j in list.indices && !list[j].enabled) j += dir
        if (j !in list.indices) return s
        val b = list.removeAt(i)
        list.add(j, b)
        return s.copy(homeBlocks = list)
    }

    fun moveTo(s: LauncherSettings, from: Int, to: Int): LauncherSettings {
        val list = s.homeBlocks.toMutableList()
        if (from !in list.indices || to !in list.indices) return s
        list.add(to, list.removeAt(from))
        return s.copy(homeBlocks = list)
    }

    fun remove(s: LauncherSettings, id: String) = s.copy(homeBlocks = s.homeBlocks.filterNot { it.id == id })

    fun replace(s: LauncherSettings, block: HomeBlock) =
        s.copy(homeBlocks = s.homeBlocks.map { if (it.id == block.id) block else it })

    fun add(s: LauncherSettings, block: HomeBlock): LauncherSettings {
        val list = s.homeBlocks.toMutableList()
        // Put new blocks above the dock if there is one, otherwise at the end.
        val dock = list.indexOfLast { it.type == BlockType.DOCK }
        if (dock >= 0) list.add(dock, block) else list.add(block)
        return s.copy(homeBlocks = list)
    }

    fun newBlock(type: BlockType): HomeBlock {
        val base = HomeBlock(type = type, style = BlockStyles.default(type))
        return when (type) {
            BlockType.SPACER -> base.copy(heightDp = 24)
            BlockType.FAVORITES -> base.copy(columns = 4)
            BlockType.DOCK -> base.copy(columns = 5)
            BlockType.QUICK_ACTIONS -> base.copy(actions = listOf("flashlight", "camera", "wifi", "lock"), align = Align.CENTER)
            BlockType.NOTE -> base.copy(text = "Stay hungry. Stay focused.")
            BlockType.WIDGET -> base.copy(heightDp = 180)
            else -> base
        }
    }

    fun addAppTo(s: LauncherSettings, blockId: String, appKey: String, current: List<String>): LauncherSettings {
        val b = s.homeBlocks.firstOrNull { it.id == blockId } ?: return s
        val base = b.apps.ifEmpty { current }
        if (appKey in base) return s
        return replace(s, b.copy(apps = base + appKey))
    }
}
