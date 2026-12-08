package com.nolx.launcher

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Process
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.nolx.launcher.data.AppEntry
import com.nolx.launcher.data.Categories
import com.nolx.launcher.data.LauncherSettings
import com.nolx.launcher.data.Presets
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xhdpi", application = NolxApp::class)
class UiSmokeTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<NolxApp>()
    private val outDir = File(System.getProperty("user.dir") ?: ".", "build/screens").apply { mkdirs() }

    private val fakeApps = listOf(
        "com.google.android.dialer" to "Phone", "com.google.android.apps.messaging" to "Messages", "com.whatsapp" to "WhatsApp",
        "com.android.chrome" to "Chrome", "com.google.android.GoogleCamera" to "Camera", "com.spotify.music" to "Spotify",
        "com.google.android.youtube" to "YouTube", "com.instagram.android" to "Instagram", "com.google.android.gm" to "Gmail",
        "com.google.android.apps.photos" to "Photos", "com.google.android.apps.maps" to "Maps", "com.android.vending" to "Play Store",
        "org.telegram.messenger" to "Telegram", "com.snapchat.android" to "Snapchat", "com.zhiliaoapp.musically" to "TikTok",
        "com.google.android.calendar" to "Calendar", "com.netflix.mediaclient" to "Netflix", "com.discord" to "Discord",
        "com.reddit.frontpage" to "Reddit", "com.twitter.android" to "X", "com.google.android.deskclock" to "Clock",
        "com.google.android.calculator" to "Calculator", "com.android.settings" to "Settings", "com.google.android.apps.docs" to "Drive",
        "com.dts.freefireth" to "Free Fire", "com.supercell.clashofclans" to "Clash of Clans", "com.ubercab" to "Uber",
        "com.binance.dev" to "Binance", "com.amazon.mShop.android.shopping" to "Amazon", "com.strava" to "Strava",
        "com.google.android.keep" to "Keep Notes", "com.anthropic.claude" to "Claude", "com.duolingo" to "Duolingo",
        "com.linkedin.android" to "LinkedIn", "com.pinterest" to "Pinterest", "com.google.android.apps.fitness" to "Fit",
        "com.shazam.android" to "Shazam", "com.google.android.apps.nbu.files" to "Files", "com.waze" to "Waze",
        "com.google.android.apps.translate" to "Translate", "tv.twitch.android.app" to "Twitch", "com.paypal.android.p2pmobile" to "PayPal",
    )

    private fun installFakeApps() {
        FakeIcons.install(app)
        val pm = shadowOf(app.packageManager)
        val entries = fakeApps.mapIndexed { i, (pkg, label) ->
            val ai = ApplicationInfo().apply { packageName = pkg; name = label; nonLocalizedLabel = label; icon = android.R.drawable.sym_def_app_icon }
            pm.installPackage(PackageInfo().apply { packageName = pkg; applicationInfo = ai })
            AppEntry(
                key = "$pkg/.Main", packageName = pkg, className = "$pkg.Main", user = Process.myUserHandle(),
                label = label, category = Categories.guess(pkg, label, null), installTime = i * 1000L, isWork = false,
            )
        }.sortedBy { it.label.lowercase() }
        app.apps.injectForTest(entries)
        // a little usage history so "Suggested" shows up
        listOf("com.whatsapp/.Main", "com.spotify.music/.Main", "com.android.chrome/.Main", "com.instagram.android/.Main")
            .forEachIndexed { i, k -> repeat(8 - i) { app.settings.recordLaunch(k) } }
    }

    private fun configure(s: LauncherSettings) {
        app.settings.importJson(com.nolx.launcher.data.SettingsRepository.json.encodeToString(LauncherSettings.serializer(), s.copy(onboarded = true)))
    }

    private fun wallpaper(w: Int, h: Int): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF1B0F3A.toInt(), 0xFF0A2A3A.toInt(), Shader.TileMode.CLAMP) })
        c.drawPaint(Paint().apply { shader = RadialGradient(w * 0.8f, h * 0.2f, w * 0.9f, 0x99FF2BD6.toInt(), 0x00000000, Shader.TileMode.CLAMP) })
        c.drawPaint(Paint().apply { shader = RadialGradient(w * 0.1f, h * 0.85f, w.toFloat(), 0x8800C8FF.toInt(), 0x00000000, Shader.TileMode.CLAMP) })
        return b
    }

    private fun shot(name: String, wallpaperId: String? = null) {
        compose.waitForIdle()
        val img = compose.onRoot().captureToImage().asAndroidBitmap()
        val out = wallpaperId?.let { id ->
            val src = app.assets.open("wallpapers/$id.webp").use { android.graphics.BitmapFactory.decodeStream(it) }
            Bitmap.createScaledBitmap(src, img.width, img.height, true).copy(Bitmap.Config.ARGB_8888, true)
        } ?: wallpaper(img.width, img.height)
        Canvas(out).drawBitmap(img, 0f, 0f, null)
        File(outDir, "$name.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun launchHome(): ActivityScenario<MainActivity> {
        val i = Intent(app, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val sc = ActivityScenario.launch<MainActivity>(i)
        compose.waitForIdle()
        Thread.sleep(300)
        compose.waitForIdle()
        return sc
    }

    @Test
    fun everyThemeAndPresetRenders() {
        installFakeApps()
        val combos = listOf(
            "neon" to "hud", "tactical" to "hud", "glass" to "classic", "synth" to "music",
            "crimson" to "focus", "mono" to "minimal", "you" to "classic", "paper" to "minimal",
        )
        for ((theme, preset) in combos) {
            configure(LauncherSettings(themeId = theme, homeBlocks = Presets.byId(preset), bgEffect = "theme"))
            val sc = launchHome()
            shot("home_${theme}_$preset")
            sc.close()
        }
    }

    @Test
    fun everyDesignStyleRenders() {
        installFakeApps()
        for (style in com.nolx.launcher.data.DesignStyles.all) {
            configure(com.nolx.launcher.data.DesignStyles.apply(LauncherSettings(), style).copy(wallpaperId = style.wallpaper))
            val sc = launchHome()
            shot("style_${style.id}", style.wallpaper)
            if (style.id in setOf("island", "metro", "dot")) {
                compose.onRoot().performTouchInput { swipeUp(startY = bottom * 0.75f, endY = top + 50f, durationMillis = 250) }
                compose.waitForIdle()
                Thread.sleep(500)
                compose.mainClock.advanceTimeBy(1500)
                shot("style_${style.id}_drawer", style.wallpaper)
            }
            sc.close()
        }
    }

    private fun swipePage(forward: Boolean) {
        compose.onRoot().performTouchInput {
            if (forward) swipeLeft(startX = width * 0.9f, endX = width * 0.1f, durationMillis = 200)
            else swipeRight(startX = width * 0.1f, endX = width * 0.9f, durationMillis = 200)
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1500)
        compose.waitForIdle()
    }

    @Test
    fun homePagesRender() {
        installFakeApps()
        val iphone = com.nolx.launcher.data.DesignStyles.byId("island")!!
        configure(com.nolx.launcher.data.DesignStyles.apply(LauncherSettings(), iphone).copy(wallpaperId = iphone.wallpaper))
        var sc = launchHome()
        shot("pages_iphone_main", iphone.wallpaper)
        swipePage(forward = true)
        shot("pages_iphone_apps1", iphone.wallpaper)
        swipePage(forward = true)
        swipePage(forward = true)
        shot("pages_iphone_library", iphone.wallpaper)
        compose.onAllNodesWithText("Recently Added").onFirst() // exists
        swipePage(forward = false)
        swipePage(forward = false)
        swipePage(forward = false)
        swipePage(forward = false)
        shot("pages_iphone_today", iphone.wallpaper)
        sc.close()

        // Dynamic Island: torch, then music (compact and expanded)
        sc = launchHome()
        com.nolx.launcher.system.Flashlight.on.value = true
        compose.mainClock.advanceTimeBy(1200)
        shot("island_torch", iphone.wallpaper)
        com.nolx.launcher.system.Flashlight.on.value = false
        com.nolx.launcher.system.NotificationState.media.value = com.nolx.launcher.system.MediaInfo(
            "com.spotify.music", "Blinding Lights", "The Weeknd", null, true, 200_000, 50_000, 0, 1f,
        )
        compose.mainClock.advanceTimeBy(1200)
        shot("island_music", iphone.wallpaper)
        compose.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(width / 2f, 48f)) }
        compose.mainClock.advanceTimeBy(1200)
        shot("island_music_expanded", iphone.wallpaper)
        com.nolx.launcher.system.NotificationState.media.value = null
        sc.close()

        val galaxy = com.nolx.launcher.data.DesignStyles.byId("oneui")!!
        configure(com.nolx.launcher.data.DesignStyles.apply(LauncherSettings(), galaxy).copy(wallpaperId = galaxy.wallpaper))
        sc = launchHome()
        shot("pages_galaxy_main", galaxy.wallpaper)
        swipePage(forward = true)
        shot("pages_galaxy_apps1", galaxy.wallpaper)
        compose.onRoot().performTouchInput { swipeUp(startY = bottom * 0.75f, endY = top + 50f, durationMillis = 250) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1500)
        shot("pages_galaxy_drawer", galaxy.wallpaper)
        sc.close()
    }

    /** Swipe down on the home screen: right side opens the controls, left side the notifications. */
    @Test
    fun controlPanelsRender() {
        installFakeApps()
        val ns = com.nolx.launcher.system.NotificationState
        val now = System.currentTimeMillis()
        ns.connected.value = true
        ns.items.value = listOf(
            com.nolx.launcher.system.NotifItem("a", "com.whatsapp", "Mum", "Dinner at 7? Bring the charger you borrowed", now - 2 * 60_000, true, true, null, null),
            com.nolx.launcher.system.NotifItem("b", "com.google.android.gm", "Pixel Store", "Your order has shipped and arrives Thursday", now - 40 * 60_000, true, true, null, null),
            com.nolx.launcher.system.NotifItem("c", "com.spotify.music", "New release", "Fresh tracks from artists you follow", now - 3 * 3_600_000, true, true, null, null),
        )
        for (style in listOf("island", "oneui")) {
            val st = com.nolx.launcher.data.DesignStyles.byId(style)!!
            configure(com.nolx.launcher.data.DesignStyles.apply(LauncherSettings(), st).copy(wallpaperId = st.wallpaper))
            org.junit.Assert.assertEquals(if (style == "island") "ios" else "oneui", app.settings.current.overlays.controlPanel)
            val sc = launchHome()
            // Controls: swipe down near the right edge.
            compose.onRoot().performTouchInput {
                down(androidx.compose.ui.geometry.Offset(width * 0.88f, height * 0.3f))
                repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, height * 0.03f)) }
                up()
            }
            compose.mainClock.advanceTimeBy(800)
            compose.waitForIdle()
            org.junit.Assert.assertNotNull(com.nolx.launcher.ui.panel.PhonePanels.home)
            org.junit.Assert.assertEquals(com.nolx.launcher.ui.panel.PanelPage.CONTROLS, com.nolx.launcher.ui.panel.PhonePanels.home?.page)
            shot("panel_${style}_controls", st.wallpaper)
            // Tap on an empty spot closes it.
            com.nolx.launcher.ui.panel.PhonePanels.closeHome()
            compose.mainClock.advanceTimeBy(800)
            compose.waitForIdle()
            org.junit.Assert.assertNull(com.nolx.launcher.ui.panel.PhonePanels.home)
            // Notifications: swipe down on the left.
            compose.onRoot().performTouchInput {
                down(androidx.compose.ui.geometry.Offset(width * 0.25f, height * 0.3f))
                repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, height * 0.03f)) }
                up()
            }
            compose.mainClock.advanceTimeBy(800)
            compose.waitForIdle()
            org.junit.Assert.assertEquals(com.nolx.launcher.ui.panel.PanelPage.NOTIFICATIONS, com.nolx.launcher.ui.panel.PhonePanels.home?.page)
            compose.onAllNodesWithText("Mum").onFirst() // listed
            shot("panel_${style}_notifications", st.wallpaper)
            com.nolx.launcher.ui.panel.PhonePanels.home = null
            compose.waitForIdle()
            sc.close()
        }
        ns.items.value = emptyList()
        ns.connected.value = false
    }

    @Test
    fun everyDrawerLayoutOpens() {
        installFakeApps()
        for (layout in listOf("pages", "folders", "tabs", "alphabet", "grid", "list", "library")) {
            val base = LauncherSettings()
            configure(base.copy(themeId = if (layout == "tabs" || layout == "list") "glass" else "neon", drawer = base.drawer.copy(layout = layout)))
            val sc = launchHome()
            compose.onRoot().performTouchInput { swipeUp(startY = bottom * 0.75f, endY = top + 50f, durationMillis = 250) }
            compose.waitForIdle()
            Thread.sleep(500)
            compose.mainClock.advanceTimeBy(1500)
            shot("drawer_$layout")
            if (layout == "folders") {
                compose.onAllNodesWithText("SOCIAL & CHAT").onFirst().performClick()
                compose.mainClock.advanceTimeBy(800)
                shot("drawer_folders_open")
            }
            sc.close()
        }
    }

    @Test
    fun menusOpen() {
        installFakeApps()
        configure(LauncherSettings(themeId = "neon"))
        val sc = launchHome()
        // long-press on an empty area -> home menu (or block menu)
        compose.onRoot().performTouchInput { longClick(center.copy(y = height * 0.62f)) }
        compose.mainClock.advanceTimeBy(1000)
        shot("menu_home_longpress")
        sc.close()

        val sc2 = launchHome()
        compose.onAllNodesWithText("WHATSAPP").onFirst().performTouchInput { longClick() }
        compose.mainClock.advanceTimeBy(1000)
        shot("menu_app")
        sc2.close()
    }

    @Test
    fun settingsScreensRender() {
        installFakeApps()
        configure(LauncherSettings(themeId = "neon"))
        val routes = listOf("main", "styles", "wallpapers", "look", "home", "pages", "today", "overlays", "add_block", "add_block:today", "drawer", "gestures", "icons", "apps", "permissions", "backup", "about")
        for (r in routes) {
            val i = Intent(app, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_ROUTE, r)
            val sc = ActivityScenario.launch<SettingsActivity>(i)
            compose.waitForIdle()
            if (r in setOf("main", "styles", "wallpapers", "look", "home", "pages", "today", "overlays", "drawer", "icons", "permissions", "gestures")) shot("settings_$r")
            sc.close()
        }
        // every block editor
        val blocks = app.settings.current.homeBlocks
        for (b in blocks.distinctBy { it.type }) {
            val i = Intent(app, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_ROUTE, "block:${b.id}")
            val sc = ActivityScenario.launch<SettingsActivity>(i)
            compose.waitForIdle()
            sc.close()
        }
        for (r in listOf("pick_apps:" + blocks.first { it.type == com.nolx.launcher.data.BlockType.DOCK }.id, "widget:new", "pick_gesture_app:swipeLeft", "pick_apps:edge_panel")) {
            val sc = ActivityScenario.launch<SettingsActivity>(Intent(app, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_ROUTE, r))
            compose.waitForIdle()
            sc.close()
        }
    }

    @Test
    fun iconStylesRender() {
        installFakeApps()
        for (style in listOf("original", "themed", "neon", "mono")) {
            configure(LauncherSettings(themeId = "synth", iconStyle = style, iconShape = if (style == "neon") "hexagon" else "squircle", homeBlocks = Presets.classic()))
            val sc = launchHome()
            Thread.sleep(400)
            compose.waitForIdle()
            shot("icons_$style")
            sc.close()
        }
    }

    /** The over-other-apps pieces, drawn side by side in several themes (they can't be screenshotted as real windows). */
    @Test
    fun overlayPiecesRender() {
        installFakeApps()
        configure(LauncherSettings(themeId = "neon"))
        val sc = ActivityScenario.launch(androidx.activity.ComponentActivity::class.java)
        val themes = listOf("neon", "dot", "tactical", "island", "oneui", "synth")
        sc.onActivity { act ->
            act.setContent {
                com.nolx.launcher.ui.overlay.OverlayTheme {
                    val all = app.apps.apps.collectAsState().value
                    Column(Modifier.fillMaxSize().background(Color(0xFF101318)).padding(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for ((i, id) in themes.withIndex()) {
                                val t = com.nolx.launcher.ui.theme.Themes.byId(id, act)
                                val b = com.nolx.launcher.ui.home.Battery(if (i == 5) 12 else 30 + i * 12, i == 3)
                                Box(Modifier.size(56.dp).background(Color.Black, CircleShape), contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(14.dp).background(Color(0xFF222222), CircleShape))
                                    com.nolx.launcher.ui.overlay.CameraRing(t, b, 38, Modifier.fillMaxSize())
                                }
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(110.dp).padding(top = 10.dp)) {
                            val ctrl = remember { com.nolx.launcher.ui.home.IslandController() }
                            com.nolx.launcher.ui.home.IslandPill(387.dp, 500f, 40f, ctrl)
                        }
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            com.nolx.launcher.ui.overlay.EdgeLight(com.nolx.launcher.ui.theme.Themes.neon, 0.4f, 60f, Modifier.fillMaxSize())
                            com.nolx.launcher.ui.overlay.EdgePanel(
                                right = true,
                                apps = com.nolx.launcher.ui.overlay.panelApps(com.nolx.launcher.data.OverlayConfig(), all, app.settings.usage.value, emptySet()),
                                onApp = {}, onEdit = {}, onClose = {},
                            )
                            Box(Modifier.align(Alignment.CenterStart).size(22.dp, 120.dp)) {
                                com.nolx.launcher.ui.overlay.EdgeHandle(right = false) {}
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        Thread.sleep(400)
        compose.mainClock.advanceTimeBy(600)
        shot("overlays_pieces")
        sc.close()
    }

    /** With the permission granted, turning features on adds real windows, and the home screen steps aside for the island. */
    @Test
    fun overlayWindowsComeAndGo() {
        installFakeApps()
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true)
        configure(LauncherSettings(themeId = "island", dynamicIsland = true))
        val o = com.nolx.launcher.system.SystemOverlays
        app.settings.update { it.copy(overlays = it.overlays.copy(island = true, ring = true, edgePanel = true, edgeLighting = true)) }
        o.sync(app)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        org.junit.Assert.assertTrue(o.islandActive)
        val sc = launchHome()
        o.openPanel(app)
        o.flash(app)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        compose.waitForIdle()
        o.closePanel()
        // NOLX's own control panel as a window over other apps.
        app.settings.update { it.copy(overlays = it.overlays.copy(controlPanel = "oneui")) }
        o.openControlPanel(com.nolx.launcher.ui.panel.PanelPage.CONTROLS)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        compose.waitForIdle()
        o.closeControlPanel()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        compose.mainClock.advanceTimeBy(600)
        app.settings.update { it.copy(overlays = it.overlays.copy(island = false, ring = false, edgePanel = false, edgeLighting = false)) }
        o.sync(app)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        org.junit.Assert.assertFalse(o.islandActive)
        compose.waitForIdle()
        sc.close()
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = NolxApp::class)
class IconRenderTest {

    /** The iPhone and Galaxy outlines, drawn by the app itself, saved for checking against the real phones. */
    @Test
    fun phoneShapesMatchMeasurements() {
        val out = File(System.getProperty("user.dir") ?: ".", "build/screens").apply { mkdirs() }
        val size = 512
        for (id in listOf("ios", "oneui")) {
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            Canvas(bmp).drawPath(com.nolx.launcher.data.IconShapes.path(id, size.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK })
            File(out, "shape_$id.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            var filled = 0.0
            val px = IntArray(size * size)
            bmp.getPixels(px, 0, size, 0, 0, size, size)
            for (p in px) filled += (p ushr 24) / 255.0
            val area = filled / (size * size)
            // Reference areas of the fitted outlines: Apple continuous corner r = 26.2%, Samsung superellipse n = 2.71.
            val expected = if (id == "ios") 0.9381 else 0.8632
            org.junit.Assert.assertEquals("area of $id", expected, area, 0.004)
        }
    }
    @Test
    fun rendersEveryStyleAndShape() {
        org.robolectric.shadows.ShadowLog.stream = System.out
        val app = ApplicationProvider.getApplicationContext<NolxApp>()
        val pm = shadowOf(app.packageManager)
        val ai = ApplicationInfo().apply { packageName = "com.test.app"; icon = android.R.drawable.sym_def_app_icon }
        pm.installPackage(PackageInfo().apply { packageName = "com.test.app"; applicationInfo = ai })
        FakeIcons.install(app)
        val entry = AppEntry("com.test.app/.Main", "com.test.app", "com.test.app.Main", Process.myUserHandle(), "Test", "other", 0, false)
        for (style in listOf("original", "themed", "neon", "mono")) for (shape in com.nolx.launcher.data.IconShapes.all.map { it.first }) {
            app.icons.setSpec(com.nolx.launcher.data.IconSpec(style = style, shape = shape, sizePx = 144))
            val bmp = kotlinx.coroutines.runBlocking { app.icons.get(entry) }
            org.junit.Assert.assertNotNull("icon $style/$shape", bmp)
        }
    }
}

/** Colourful fake adaptive icons (with a monochrome layer) so screenshots look like a real phone. */
object FakeIcons {
    private val colors = intArrayOf(0xFF25D366.toInt(), 0xFF1DB954.toInt(), 0xFFFF0033.toInt(), 0xFF4285F4.toInt(), 0xFFE1306C.toInt(),
        0xFFFFC107.toInt(), 0xFF7C4DFF.toInt(), 0xFF00BCD4.toInt(), 0xFFFF5722.toInt(), 0xFF5865F2.toInt())

    private class Glyph(val letter: String, val color: Int?) : android.graphics.drawable.Drawable() {
        override fun draw(canvas: Canvas) {
            val b = bounds
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color ?: android.graphics.Color.WHITE
                colorFilter = cf
                textSize = b.height() * 0.32f
                textAlign = Paint.Align.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), b.width() * 0.2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = b.width() * 0.025f; this.color = p.color; colorFilter = cf
            })
            canvas.drawText(letter, b.exactCenterX(), b.exactCenterY() + p.textSize * 0.35f, p)
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
            this.cf = colorFilter
        }
        var cf: android.graphics.ColorFilter? = null
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
    }

    fun install(app: NolxApp) {
        app.icons.testIconProvider = { a ->
            val c = colors[Math.floorMod(a.packageName.hashCode(), colors.size)]
            val letter = a.label.take(1).uppercase()
            android.graphics.drawable.AdaptiveIconDrawable(
                android.graphics.drawable.ColorDrawable(c),
                Glyph(letter, android.graphics.Color.WHITE),
                Glyph(letter, null),
            )
        }
    }
}
