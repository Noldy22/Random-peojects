package com.nolx.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

data class IconSpec(
    val style: String = "original",
    val shape: String = "squircle",
    val sizePx: Int = 144,
    val accent: Int = Color.CYAN,
    val surface: Int = Color.BLACK,
    val pack: String? = null,
)

object IconShapes {
    val all = listOf(
        "system" to "System",
        "ios" to "iPhone",
        "oneui" to "Galaxy",
        "squircle" to "Squircle",
        "circle" to "Circle",
        "rounded" to "Rounded square",
        "square" to "Square",
        "hexagon" to "Hexagon",
        "teardrop" to "Teardrop",
    )

    fun path(shape: String, size: Float, adaptive: AdaptiveIconDrawable? = null): Path {
        val p = Path()
        val r = RectF(0f, 0f, size, size)
        when (shape) {
            "circle" -> p.addOval(r, Path.Direction.CW)
            "ios" -> PhoneShapes.continuous(p, 0f, 0f, size, size, size * PhoneShapes.IOS26_RADIUS)
            "oneui" -> PhoneShapes.superellipse(p, size, PhoneShapes.ONEUI_EXPONENT)
            "rounded" -> p.addRoundRect(r, size * 0.24f, size * 0.24f, Path.Direction.CW)
            "square" -> p.addRoundRect(r, size * 0.06f, size * 0.06f, Path.Direction.CW)
            "teardrop" -> {
                val big = size * 0.5f
                val small = size * 0.12f
                p.addRoundRect(r, floatArrayOf(big, big, big, big, small, small, big, big), Path.Direction.CW)
            }
            "hexagon" -> {
                val c = size / 2f
                for (i in 0 until 6) {
                    val a = Math.toRadians((60.0 * i) - 90.0)
                    val x = c + c * cos(a).toFloat()
                    val y = c + c * sin(a).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
            }
            "system" -> {
                if (adaptive != null) {
                    adaptive.setBounds(0, 0, size.toInt(), size.toInt())
                    p.addPath(adaptive.iconMask)
                } else {
                    p.addOval(r, Path.Direction.CW)
                }
            }
            else -> { // squircle (superellipse, n = 4)
                val c = size / 2f
                val n = 4.0
                val steps = 72
                for (i in 0..steps) {
                    val t = 2 * Math.PI * i / steps
                    val ct = cos(t)
                    val st = sin(t)
                    val x = c + c * (abs(ct).pow(2.0 / n) * sign(ct)).toFloat()
                    val y = c + c * (abs(st).pow(2.0 / n) * sign(st)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
            }
        }
        return p
    }
}

object IconStyles {
    val all = listOf(
        "original" to "Original colours",
        "themed" to "Themed (tinted to accent)",
        "neon" to "Neon outline",
        "mono" to "Monochrome",
        "glass" to "Liquid glass (iPhone)",
        "clear" to "Clear glass (iPhone)",
    )
}

class IconRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    val packs = IconPackManager(context)

    private val maxKb = (Runtime.getRuntime().maxMemory() / 1024 / 6).toInt().coerceAtLeast(8 * 1024)
    private val cache = object : LruCache<String, ImageBitmap>(maxKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = (value.width * value.height * 4 / 1024).coerceAtLeast(1)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val io = Dispatchers.Default.limitedParallelism(3)
    private val scope = CoroutineScope(SupervisorJob() + io)

    private val _spec = MutableStateFlow(IconSpec())
    val spec: StateFlow<IconSpec> = _spec.asStateFlow()

    /** Bumped whenever cached icons become invalid, so the UI reloads them. */
    private val _generation = MutableStateFlow(0)
    val generation: StateFlow<Int> = _generation.asStateFlow()

    fun setSpec(spec: IconSpec) {
        if (spec == _spec.value) return
        _spec.value = spec
        cache.evictAll()
        _generation.value++
    }

    fun invalidate(packageName: String?) {
        if (packageName == null) {
            cache.evictAll()
        } else {
            cache.snapshot().keys.filter { it.startsWith("$packageName/") }.forEach { cache.remove(it) }
        }
        _generation.value++
    }

    private fun key(app: AppEntry, s: IconSpec) = "${app.key}|${s.hashCode()}"

    fun peek(app: AppEntry): ImageBitmap? = cache.get(key(app, _spec.value))

    suspend fun get(app: AppEntry): ImageBitmap? {
        val s = _spec.value
        val k = key(app, s)
        cache.get(k)?.let { return it }
        return withContext(io) {
            cache.get(k) ?: try {
                render(app, s)?.asImageBitmap()?.also { cache.put(k, it) }
            } catch (e: Throwable) {
                android.util.Log.w("NolxIcons", "Icon failed for ${app.key}", e)
                null
            }
        }
    }

    fun prewarm(apps: List<AppEntry>) {
        scope.launch {
            for (a in apps) {
                try { get(a) } catch (_: Throwable) { }
            }
        }
    }

    // ---------------------------------------------------------------- rendering

    /** Lets automated tests supply icons (there are no real installed apps there). */
    var testIconProvider: ((AppEntry) -> Drawable?)? = null

    private fun rawIcon(app: AppEntry, s: IconSpec): Pair<Drawable?, Boolean> {
        testIconProvider?.let { p -> p(app)?.let { return it to false } }
        s.pack?.let { pack ->
            packs.iconFor(pack, app.packageName, app.className)?.let { return it to true }
        }
        val density = context.resources.displayMetrics.densityDpi
        val d = try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.component)
            launcherApps?.resolveActivity(intent, app.user)?.getIcon(density)
        } catch (_: Exception) {
            null
        } ?: try {
            context.packageManager.getApplicationIcon(app.packageName)
        } catch (_: Exception) {
            null
        } ?: try {
            context.packageManager.defaultActivityIcon
        } catch (_: Exception) {
            null
        }
        return d to false
    }

    private fun render(app: AppEntry, s: IconSpec): Bitmap? {
        val (drawable, fromPack) = rawIcon(app, s)
        drawable ?: return null
        val size = s.sizePx.coerceIn(48, 256)
        var bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val inset = size * 0.04f
        val inner = size - inset * 2
        canvas.translate(inset, inset)

        if (fromPack) {
            drawPlain(canvas, drawable, inner)
        } else {
            when (s.style) {
                "themed" -> drawThemed(canvas, drawable, inner, s, grayscale = false)
                "mono" -> drawThemed(canvas, drawable, inner, s, grayscale = true)
                "neon" -> drawNeon(canvas, drawable, inner, s)
                "glass" -> { drawOriginal(canvas, drawable, inner, s); drawGlassRim(canvas, drawable, inner, s, sheen = true) }
                "clear" -> drawClear(canvas, drawable, inner, s)
                else -> drawOriginal(canvas, drawable, inner, s)
            }
        }

        if (app.isWork) {
            try {
                val badged = context.packageManager.getUserBadgedIcon(BitmapDrawable(context.resources, bmp), app.user)
                val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                badged.setBounds(0, 0, size, size)
                badged.draw(Canvas(out))
                bmp = out
            } catch (_: Exception) {
            }
        }
        return bmp
    }

    private fun drawPlain(canvas: Canvas, d: Drawable, size: Float) {
        d.setBounds(0, 0, size.toInt(), size.toInt())
        d.draw(canvas)
    }

    /** Draws an adaptive icon's layers clipped to our own shape. */
    private fun drawAdaptiveLayers(canvas: Canvas, a: AdaptiveIconDrawable, size: Float, path: Path) {
        val save = canvas.save()
        canvas.clipPath(path)
        val extra = (size * 0.25f).toInt()
        val s = size.toInt()
        a.background?.let { it.setBounds(-extra, -extra, s + extra, s + extra); it.draw(canvas) }
        a.foreground?.let { it.setBounds(-extra, -extra, s + extra, s + extra); it.draw(canvas) }
        canvas.restoreToCount(save)
    }

    private fun drawOriginal(canvas: Canvas, d: Drawable, size: Float, s: IconSpec) {
        if (d is AdaptiveIconDrawable) {
            if (s.shape == "system") {
                drawPlain(canvas, d, size)
            } else {
                drawAdaptiveLayers(canvas, d, size, IconShapes.path(s.shape, size, d))
            }
        } else {
            // Legacy icon: place it on a white shape so every icon matches.
            val path = IconShapes.path(s.shape, size)
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            val pad = size * 0.16f
            val save = canvas.save()
            canvas.clipPath(path)
            d.setBounds(pad.toInt(), pad.toInt(), (size - pad).toInt(), (size - pad).toInt())
            d.draw(canvas)
            canvas.restoreToCount(save)
        }
    }

    private fun monochromeOf(d: Drawable): Drawable? =
        if (Build.VERSION.SDK_INT >= 33 && d is AdaptiveIconDrawable) d.monochrome else null

    private fun drawGlyph(canvas: Canvas, d: Drawable, size: Float, color: Int, scale: Float = 1f) {
        val mono = monochromeOf(d)
        val s = size.toInt()
        if (mono != null) {
            val extra = (size * 0.25f * scale).toInt()
            val m = mono.mutate()
            m.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
            m.setBounds(-extra, -extra, s + extra, s + extra)
            m.draw(canvas)
        } else {
            // No monochrome layer: tint a greyscale copy of the icon to the accent.
            val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            if (d is AdaptiveIconDrawable) {
                drawAdaptiveLayers(c, d, size, IconShapes.path("circle", size))
            } else {
                d.setBounds(0, 0, s, s); d.draw(c)
            }
            val cm = ColorMatrix().apply { setSaturation(0f) }
            val r = Color.red(color) / 255f
            val g = Color.green(color) / 255f
            val b = Color.blue(color) / 255f
            cm.postConcat(ColorMatrix(floatArrayOf(
                r * 1.15f, 0f, 0f, 0f, 0f,
                0f, g * 1.15f, 0f, 0f, 0f,
                0f, 0f, b * 1.15f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) }
            val pad = size * 0.2f
            val m = Matrix().apply {
                val sc = (size - pad * 2) / size
                postScale(sc, sc); postTranslate(pad, pad)
            }
            canvas.drawBitmap(bmp, m, paint)
        }
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        val it = 1 - t
        return Color.argb(
            255,
            (Color.red(a) * it + Color.red(b) * t).toInt(),
            (Color.green(a) * it + Color.green(b) * t).toInt(),
            (Color.blue(a) * it + Color.blue(b) * t).toInt(),
        )
    }

    private fun drawThemed(canvas: Canvas, d: Drawable, size: Float, s: IconSpec, grayscale: Boolean) {
        val path = IconShapes.path(s.shape, size, d as? AdaptiveIconDrawable)
        val fg = if (grayscale) Color.WHITE else s.accent
        val lum = (Color.red(s.surface) * 0.3 + Color.green(s.surface) * 0.59 + Color.blue(s.surface) * 0.11)
        val bg = if (grayscale) {
            if (lum > 160) Color.rgb(30, 30, 30) else Color.rgb(28, 28, 28)
        } else {
            blend(Color.rgb(10, 10, 14), s.accent, 0.16f)
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
        val save = canvas.save()
        canvas.clipPath(path)
        drawGlyph(canvas, d, size, fg)
        canvas.restoreToCount(save)
        // hairline edge so icons read well on any wallpaper
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = size * 0.015f
            color = Color.argb(60, Color.red(fg), Color.green(fg), Color.blue(fg))
        })
    }

    /** iOS 26 Liquid Glass: a soft top sheen and a bright rim that fades towards the bottom. */
    private fun drawGlassRim(canvas: Canvas, d: Drawable, size: Float, s: IconSpec, sheen: Boolean) {
        val shape = if (s.shape == "system") "squircle" else s.shape
        val path = IconShapes.path(shape, size, d as? AdaptiveIconDrawable)
        if (sheen) {
            val save = canvas.save()
            canvas.clipPath(path)
            canvas.drawRect(0f, 0f, size, size, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.LinearGradient(0f, 0f, 0f, size * 0.62f,
                    Color.argb(85, 255, 255, 255), Color.argb(0, 255, 255, 255), android.graphics.Shader.TileMode.CLAMP)
            })
            canvas.drawRect(0f, size * 0.7f, size, size, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.LinearGradient(0f, size * 0.7f, 0f, size,
                    Color.argb(0, 0, 0, 0), Color.argb(40, 0, 0, 0), android.graphics.Shader.TileMode.CLAMP)
            })
            canvas.restoreToCount(save)
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = size * 0.028f
            shader = android.graphics.LinearGradient(0f, 0f, size * 0.4f, size,
                Color.argb(210, 255, 255, 255), Color.argb(40, 255, 255, 255), android.graphics.Shader.TileMode.CLAMP)
        })
    }

    /** iOS 26 "Clear" icons: frosted see-through tile with a white glyph. */
    private fun drawClear(canvas: Canvas, d: Drawable, size: Float, s: IconSpec) {
        val shape = if (s.shape == "system") "squircle" else s.shape
        val path = IconShapes.path(shape, size, d as? AdaptiveIconDrawable)
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(0f, 0f, 0f, size,
                Color.argb(95, 255, 255, 255), Color.argb(45, 255, 255, 255), android.graphics.Shader.TileMode.CLAMP)
        })
        val save = canvas.save()
        canvas.clipPath(path)
        drawGlyph(canvas, d, size, Color.WHITE)
        canvas.restoreToCount(save)
        drawGlassRim(canvas, d, size, s, sheen = false)
    }

    private fun drawNeon(canvas: Canvas, d: Drawable, size: Float, s: IconSpec) {
        val pad = size * 0.08f
        val inner = size - pad * 2
        canvas.save()
        canvas.translate(pad, pad)
        val path = IconShapes.path(s.shape, inner, d as? AdaptiveIconDrawable)
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 0, 0, 0)
        })
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = inner * 0.05f
            color = s.accent
            maskFilter = BlurMaskFilter(inner * 0.08f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(path, glow)
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = inner * 0.03f; color = s.accent
        })
        val save = canvas.save()
        canvas.clipPath(path)
        drawGlyph(canvas, d, inner, s.accent)
        canvas.restoreToCount(save)
        canvas.restore()
    }
}
