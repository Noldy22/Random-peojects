package com.nolx.launcher

import com.nolx.launcher.data.AppSearch
import com.nolx.launcher.data.BlockOps
import com.nolx.launcher.data.BlockType
import com.nolx.launcher.data.Calc
import com.nolx.launcher.data.LauncherSettings
import com.nolx.launcher.data.Presets
import com.nolx.launcher.data.SettingsRepository
import com.nolx.launcher.data.sanitized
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
    fun phoneGridMigration() {
        val old = LauncherSettings(styleId = "island", iconShape = "squircle", homeBlocks = Presets.music())
        val enc = SettingsRepository.json.encodeToString(LauncherSettings.serializer(), old)
        // v1.6 files have no phoneGridMigrated key: they get the measured iPhone grid and shape.
        val legacy = SettingsRepository.decode(enc.replace("\"phoneGridMigrated\":true,", ""))!!
        assertTrue(enc.contains("\"phoneGridMigrated\":true,"))
        assertEquals("iphone", legacy.phoneGrid)
        assertEquals("ios", legacy.iconShape)
        // Once migrated, turning the grid off sticks.
        val off = legacy.copy(phoneGrid = "")
        val again = SettingsRepository.decode(SettingsRepository.json.encodeToString(LauncherSettings.serializer(), off))!!
        assertEquals("", again.phoneGrid)
    }

    @Test
    fun brightnessCurveRoundTrips() {
        val pc = com.nolx.launcher.system.PanelControls
        for (i in 0..20) {
            val lin = i / 20f
            assertEquals(lin, pc.sliderToLinear(pc.linearToSlider(lin)), 0.01f)
        }
        // Android's curve: half way on the slider is far below half brightness.
        assertTrue(pc.sliderToLinear(0.5f) < 0.15f)
        assertEquals(1f, pc.linearToSlider(1f), 0.01f)
    }

    @Test
    fun controlPanelMigration() {
        val old = LauncherSettings(styleId = "oneui", homeBlocks = Presets.music())
        val enc = SettingsRepository.json.encodeToString(LauncherSettings.serializer(), old)
        // v1.7 files have no controlPanel key: the Galaxy style gets its Quick panel.
        val legacy = SettingsRepository.decode(enc.replace("\"controlPanel\":\"\",", ""))!!
        assertTrue(enc.contains("\"controlPanel\":\"\","))
        assertEquals("oneui", legacy.overlays.controlPanel)
        // Turned off later, it stays off.
        val again = SettingsRepository.decode(SettingsRepository.json.encodeToString(LauncherSettings.serializer(), legacy.copy(overlays = legacy.overlays.copy(controlPanel = ""))))!!
        assertEquals("", again.overlays.controlPanel)
        // Unknown values are dropped.
        assertEquals("", LauncherSettings(overlays = com.nolx.launcher.data.OverlayConfig(controlPanel = "zzz")).sanitized().overlays.controlPanel)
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

    @Test
    fun todayBlocksEditByIdAndStayApart() {
        val s0 = LauncherSettings(homeBlocks = Presets.island(), todayBlocks = Presets.today())
        val note = BlockOps.newBlock(BlockType.NOTE)
        val s1 = BlockOps.add(s0, note, today = true)
        assertTrue(s1.todayBlocks.any { it.id == note.id })
        assertTrue(s1.homeBlocks.none { it.id == note.id })
        assertTrue(BlockOps.isToday(s1, note.id))
        val s2 = BlockOps.replace(s1, note.copy(text = "hi"))
        assertEquals("hi", BlockOps.find(s2, note.id)?.text)
        val s3 = BlockOps.remove(s2, note.id)
        assertNull(BlockOps.find(s3, note.id))
        // New main-page blocks go above the pinned footer when pages are on.
        val paged = s0.copy(pages = s0.pages.copy(enabled = true))
        val clock = BlockOps.newBlock(BlockType.CLOCK)
        val s4 = BlockOps.add(paged, clock)
        val firstPinned = s4.homeBlocks.indexOfFirst { it.pinned }
        assertTrue(s4.homeBlocks.indexOfFirst { it.id == clock.id } < firstPinned)
    }

    @Test
    fun oldSettingsGetPagesAndLockDefaults() {
        // A v1.3 backup has none of the new fields.
        val raw = """{"themeId":"island","wallpaperLock":false,"homeBlocks":[]}"""
        val s = SettingsRepository.decode(raw)
        assertNotNull(s)
        assertTrue(s!!.lockMatch)
        assertTrue(!s.pages.enabled)
        assertTrue(s.todayBlocks.isNotEmpty())
        val bad = SettingsRepository.decode("""{"pages":{"enabled":true,"columns":40,"rows":-3,"appPages":99}}""")!!
        assertEquals(6, bad.pages.columns)
        assertEquals(3, bad.pages.rows)
        assertEquals(8, bad.pages.appPages)
    }

    @Test
    fun stylesBringTheirOverlays() {
        val base = LauncherSettings()
        assertTrue(!base.overlays.any)
        val island = com.nolx.launcher.data.DesignStyles.byId("island")!!
        val s1 = com.nolx.launcher.data.DesignStyles.apply(base, island)
        assertTrue(s1.overlays.island)
        val s2 = com.nolx.launcher.data.DesignStyles.apply(s1.copy(overlays = s1.overlays.copy(panelRight = false)), com.nolx.launcher.data.DesignStyles.byId("oneui")!!)
        assertTrue(s2.overlays.edgePanel && !s2.overlays.island)
        assertTrue(!s2.overlays.panelRight) // personal choices stay
        val s3 = com.nolx.launcher.data.DesignStyles.apply(s2, island, everywhere = false)
        assertTrue(!s3.overlays.any)
        // Old backups have no overlays; silly values get clamped.
        assertTrue(!SettingsRepository.decode("""{"themeId":"neon"}""")!!.overlays.any)
        assertEquals(0.85f, SettingsRepository.decode("""{"overlays":{"panelY":7}}""")!!.overlays.panelY)
    }
}
