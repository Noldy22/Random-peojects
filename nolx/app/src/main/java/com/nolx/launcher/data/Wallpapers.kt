package com.nolx.launcher.data

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.nolx.launcher.nolx
import java.util.concurrent.Executors

/** Wallpapers bundled in assets/wallpapers (drawn by tools/make_wallpapers.py). */
object Wallpapers {
    data class Wp(val id: String, val name: String, val themeId: String)

    val all = listOf(
        Wp("neon_grid", "Neon Grid", "neon"), Wp("neon_rings", "Neon Halo", "neon"),
        Wp("island_flow", "Flow", "island"), Wp("island_dusk", "Dusk", "island"), Wp("island_ocean", "Deep Ocean", "island"),
        Wp("oneui_bloom", "Bloom", "oneui"), Wp("oneui_wave", "Waves", "oneui"),
        Wp("you_sage", "Sage", "you"), Wp("you_coral", "Coral", "you"),
        Wp("dot_grid", "Dot Grid", "dot"), Wp("dot_sun", "Red Dot", "dot"),
        Wp("metro_cobalt", "Cobalt", "metro"), Wp("metro_blocks", "Blocks", "metro"),
        Wp("tactical_radar", "Radar", "tactical"), Wp("tactical_topo", "Topo", "tactical"),
        Wp("glass_aurora", "Aurora", "glass"), Wp("glass_pastel", "Pastel", "glass"),
        Wp("synth_sun", "Sunset Grid", "synth"), Wp("synth_wave", "Vapor", "synth"),
        Wp("crimson_silk", "Red Silk", "crimson"), Wp("crimson_carbon", "Carbon", "crimson"),
        Wp("mono_black", "Pure Black", "mono"), Wp("mono_lines", "Contours", "mono"),
        Wp("paper_sand", "Sand", "paper"), Wp("paper_circle", "Circle", "paper"),
    )

    fun byId(id: String?) = all.firstOrNull { it.id == id }
    fun forTheme(themeId: String) = all.filter { it.themeId == themeId }
    fun defaultFor(themeId: String) = forTheme(themeId).firstOrNull()

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun thumb(context: Context, id: String): Bitmap? = try {
        context.assets.open("wallpapers/thumbs/$id.webp").use { BitmapFactory.decodeStream(it) }
    } catch (_: Exception) {
        null
    }

    /**
     * Sets a bundled wallpaper on the home screen and/or the lock screen, off the main thread.
     * The Pixel lock screen clock and its colours follow the lock wallpaper.
     */
    fun apply(context: Context, id: String, lockToo: Boolean, quiet: Boolean = false, home: Boolean = true) {
        val app = context.applicationContext
        val wp = byId(id) ?: return
        if (!home && !lockToo) return
        worker.execute {
            val ok = try {
                val wm = WallpaperManager.getInstance(app)
                if (!wm.isWallpaperSupported || !wm.isSetWallpaperAllowed) false else {
                    val bmp = app.assets.open("wallpapers/${wp.id}.webp").use { BitmapFactory.decodeStream(it) }
                    var flags = 0
                    if (home) flags = flags or WallpaperManager.FLAG_SYSTEM
                    if (lockToo) flags = flags or WallpaperManager.FLAG_LOCK
                    wm.setBitmap(bmp, null, true, flags)
                    bmp.recycle()
                    true
                }
            } catch (e: Throwable) {
                Log.w("NolxWallpaper", "Couldn't set wallpaper ${wp.id}", e)
                false
            }
            main.post {
                if (ok) app.nolx.settings.update {
                    it.copy(
                        wallpaperId = if (home) wp.id else it.wallpaperId,
                        lockWallpaperId = if (lockToo) wp.id else if (home) null else it.lockWallpaperId,
                    )
                }
                if (!quiet || !ok) {
                    val where = when {
                        home && lockToo -> "Home and lock screen"
                        lockToo -> "Lock screen"
                        else -> "Wallpaper"
                    }
                    Toast.makeText(app, if (ok) "$where: ${wp.name}" else "Android didn't allow changing the wallpaper", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    /** Whether NOLX should also set the lock screen. */
    fun lockWanted(s: LauncherSettings) = s.lockMatch || s.wallpaperLock

    /** Called when the theme changes: switches to that theme's wallpaper if the user wants matching wallpapers. */
    fun matchTheme(context: Context, themeId: String) {
        val s = context.nolx.settings.settings.value
        if (!s.wallpaperAuto) return
        val wp = defaultFor(themeId) ?: return
        val homeOk = byId(s.wallpaperId)?.themeId == themeId
        if (homeOk) {
            // Home already matches; bring the lock screen in line if it's behind.
            if (lockWanted(s) && s.lockWallpaperId != s.wallpaperId) apply(context, s.wallpaperId!!, lockToo = true, quiet = true, home = false)
            return
        }
        apply(context, wp.id, lockWanted(s))
    }

    /**
     * On start: if the home screen has a NOLX wallpaper but the lock screen was never matched
     * (older versions left it alone), copy it to the lock screen once.
     */
    fun syncLock(context: Context) {
        val s = context.nolx.settings.settings.value
        val id = s.wallpaperId ?: return
        if (!lockWanted(s) || s.lockWallpaperId == id) return
        apply(context, id, lockToo = true, quiet = true, home = false)
    }
}
