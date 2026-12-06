package com.nolx.launcher

import com.nolx.launcher.data.AppSearch
import com.nolx.launcher.data.BlockOps
import com.nolx.launcher.data.BlockType
import com.nolx.launcher.data.Calc
import com.nolx.launcher.data.LauncherSettings
import com.nolx.launcher.data.Presets
import com.nolx.launcher.data.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test
    fun calculator() {
        assertEquals("99", Calc.tryEval("12*8+3"))
        assertEquals("2.5", Calc.tryEval("5/2"))
        assertEquals("1024", Calc.tryEval("2^10"))
        assertEquals("-4", Calc.tryEval("-(2+2)"))
        assertNull(Calc.tryEval("whatsapp"))
        assertNull(Calc.tryEval("12"))
        assertNull(Calc.tryEval("1/0"))
        assertNull(Calc.tryEval("(1+2"))
    }

    @Test
    fun search() {
        val apps = listOf("YouTube", "YouTube Music", "WhatsApp", "Chrome", "Google Maps", "Spotify")
        assertEquals("YouTube", AppSearch.filter(apps, "you") { it }.first())
        assertEquals("YouTube Music", AppSearch.filter(apps, "ytm") { it }.first())
        assertEquals("Google Maps", AppSearch.filter(apps, "maps") { it }.first())
        assertEquals("WhatsApp", AppSearch.filter(apps, "wa") { it }.first())
        assertTrue(AppSearch.filter(apps, "zzz") { it }.isEmpty())
    }

    @Test
    fun brokenSettingsFallBackSafely() {
        assertNull(SettingsRepository.decode("not json at all"))
        val weird = """{"themeId":"neon","iconSize":9999,"wallpaperDim":7,"homeBlocks":[{"type":"ALIEN","columns":99}],"drawer":{"columns":1,"layout":"pages"},"futureField":true}"""
        val s = SettingsRepository.decode(weird)
        assertNotNull(s)
        s!!
        assertEquals(80, s.iconSize)
        assertEquals(1f, s.wallpaperDim)
        assertEquals(3, s.drawer.columns)
        assertEquals(BlockType.SPACER, s.homeBlocks.first().type)
        assertEquals(7, s.homeBlocks.first().columns)
    }

    @Test
    fun roundTrip() {
        val s = LauncherSettings(themeId = "tactical", accent = 0xFFFF2BD6, homeBlocks = Presets.music())
        val json = SettingsRepository.json.encodeToString(LauncherSettings.serializer(), s)
        assertEquals(s, SettingsRepository.decode(json))
    }

    @Test
    fun blockOps() {
        var s = LauncherSettings(homeBlocks = Presets.hud())
        val clock = s.homeBlocks.first { it.type == BlockType.CLOCK }
        val before = s.homeBlocks.indexOf(clock)
        s = BlockOps.move(s, clock.id, 1)
        assertEquals(before + 1, s.homeBlocks.indexOfFirst { it.id == clock.id })
        s = BlockOps.add(s, BlockOps.newBlock(BlockType.NOTE))
        // new blocks go above the dock
        assertEquals(BlockType.DOCK, s.homeBlocks.last().type)
        s = BlockOps.remove(s, clock.id)
        assertTrue(s.homeBlocks.none { it.id == clock.id })
        for ((id, _) in Presets.names) assertTrue(Presets.byId(id).isNotEmpty())
    }
}
