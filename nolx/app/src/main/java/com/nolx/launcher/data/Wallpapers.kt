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

    /** Sets a bundled wallpaper as the home (and optionally lock) screen wallpaper, off the main thread. */
    fun apply(context: Context, id: String, lockToo: Boolean, quiet: Boolean = false) {
        val app = context.applicationContext
        val wp = byId(id) ?: return
        worker.execute {
            val ok = try {
                val wm = WallpaperManager.getInstance(app)
                if (!wm.isWallpaperSupported || !wm.isSetWallpaperAllowed) false else {
                    val bmp = app.assets.open("wallpapers/${wp.id}.webp").use { BitmapFactory.decodeStream(it) }
                    var flags = WallpaperManager.FLAG_SYSTEM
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
                if (ok) app.nolx.settings.update { it.copy(wallpaperId = wp.id) }
                if (!quiet || !ok) {
                    Toast.makeText(app, if (ok) "Wallpaper set: ${wp.name}" else "Android didn't allow changing the wallpaper", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    /** Called when the theme changes: switches to that theme's wallpaper if the user wants matching wallpapers. */
    fun matchTheme(context: Context, themeId: String) {
        val s = context.nolx.settings.settings.value
        if (!s.wallpaperAuto) return
        if (byId(s.wallpaperId)?.themeId == themeId) return
        val wp = defaultFor(themeId) ?: return
        apply(context, wp.id, s.wallpaperLock)
    }
}
