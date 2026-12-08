package com.nolx.launcher.ui.home

import com.nolx.launcher.ui.components.NPanel
import androidx.compose.ui.graphics.Shadow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.drawText
import com.nolx.launcher.ui.components.frostColor
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.nolx.launcher.data.Align
import com.nolx.launcher.data.HomeBlock
import com.nolx.launcher.ui.components.NLabel
import com.nolx.launcher.ui.components.glowShadow
import com.nolx.launcher.ui.theme.Fonts
import com.nolx.launcher.ui.theme.LocalNolxTheme
import com.nolx.launcher.ui.theme.opaqueSurface
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

/** Current time in ms, updated every [periodMs] while the screen is visible. */
@Suppress("DEPRECATION")
@Composable
fun rememberNow(periodMs: Long): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(periodMs, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(periodMs - (now % periodMs) + 5)
            }
        }
    }
    return now
}

fun Align.textAlign() = when (this) {
    Align.START -> TextAlign.Start
    Align.CENTER -> TextAlign.Center
    Align.END -> TextAlign.End
}

fun Align.horizontal() = when (this) {
    Align.START -> Alignment.Start
    Align.CENTER -> Alignment.CenterHorizontally
    Align.END -> Alignment.End
}

private fun two(n: Int) = n.toString().padStart(2, '0')

private val numberWords = listOf(
    "twelve", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
)

private fun timeInWords(h24: Int, m: Int): String {
    val rounded = ((m + 2) / 5) * 5
    var h = h24 % 12
    val phrase = when (rounded) {
        0, 60 -> "o'clock"
        5 -> "five past"
        10 -> "ten past"
        15 -> "quarter past"
        20 -> "twenty past"
        25 -> "twenty-five past"
        30 -> "half past"
        35 -> "twenty-five to"
        40 -> "twenty to"
        45 -> "quarter to"
        50 -> "ten to"
        else -> "five to"
    }
    if (rounded > 30) h = (h + 1) % 12
    val hourWord = numberWords[h]
    return if (rounded == 0 || rounded == 60) "It's $hourWord\n$phrase" else "It's $phrase\n$hourWord"
}

@Composable
fun ClockBlock(block: HomeBlock) {
    val t = LocalNolxTheme.current
    val needsSeconds = block.showSeconds || block.style == "analog" || block.style == "hud" || block.style == "pair"
    val now = rememberNow(if (needsSeconds) 1000L else 60_000L)
    val cal = remember(now) { Calendar.getInstance().apply { timeInMillis = now } }
    val h24 = cal.get(Calendar.HOUR_OF_DAY)
    val m = cal.get(Calendar.MINUTE)
    val s = cal.get(Calendar.SECOND)
    val hDisplay = if (block.use24h) two(h24) else ((h24 + 11) % 12 + 1).toString()
    val ampm = if (block.use24h) "" else if (h24 < 12) "AM" else "PM"
    val sc = block.scale
    val align = block.align.textAlign()

    when (block.style) {
        "stacked" -> Column(horizontalAlignment = block.align.horizontal()) {
            Text(two(if (block.use24h) h24 else (h24 + 11) % 12 + 1), fontFamily = t.displayFont, fontWeight = FontWeight.Bold,
                fontSize = (96 * sc).sp, lineHeight = (90 * sc).sp, color = t.text, style = TextStyle(shadow = t.glowShadow(t.text)))
            Text(two(m), fontFamily = t.displayFont, fontWeight = FontWeight.Bold,
                fontSize = (96 * sc).sp, lineHeight = (90 * sc).sp, color = t.accent, style = TextStyle(shadow = t.glowShadow()))
        }
        "hud" -> Column(horizontalAlignment = block.align.horizontal()) {
            NLabel("SYS.TIME // LOCAL", color = t.accent.copy(alpha = 0.8f), size = (11 * sc).sp)
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$hDisplay:${two(m)}", fontFamily = t.displayFont, fontWeight = FontWeight.Bold,
                    fontSize = (72 * sc).sp, color = t.text, style = TextStyle(shadow = t.glowShadow()))
                Column(Modifier.padding(start = 8.dp, bottom = (14 * sc).dp)) {
                    if (ampm.isNotEmpty()) Text(ampm, fontFamily = t.displayFont, fontSize = (14 * sc).sp, color = t.accent2)
                    Text(two(s), fontFamily = t.displayFont, fontSize = (22 * sc).sp, color = t.accent,
                        style = TextStyle(shadow = t.glowShadow()))
                }
            }
            Box(Modifier.width((240 * sc).dp).height(3.dp).background(t.accent.copy(alpha = 0.15f))) {
                Box(Modifier.fillMaxWidth(s / 59f).height(3.dp).background(t.accent))
            }
        }
        "minimal" -> Text(
            "$hDisplay:${two(m)}" + if (block.showSeconds) ":${two(s)}" else "",
            fontFamily = t.displayFont, fontWeight = FontWeight.Normal, fontSize = (54 * sc).sp,
            color = t.text, textAlign = align, modifier = Modifier.fillMaxWidth(),
        )
        "words" -> Text(
            timeInWords(h24, m), fontFamily = t.displayFont, fontWeight = FontWeight.Bold,
            fontSize = (44 * sc).sp, lineHeight = (50 * sc).sp, color = t.text, textAlign = align,
            modifier = Modifier.fillMaxWidth(), style = TextStyle(shadow = t.glowShadow(t.accent, 18f)),
        )
        "widget" -> {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val loc = java.util.Locale.getDefault()
            val battery = remember(now / 60_000) {
                try {
                    (ctx.getSystemService(android.content.Context.BATTERY_SERVICE) as android.os.BatteryManager)
                        .getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
                } catch (_: Exception) { -1 }
            }
            NPanel(Modifier.fillMaxWidth(), enabled = block.panel, padding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(java.text.SimpleDateFormat("EEEE", loc).format(cal.time).uppercase(), color = t.accent2,
                            fontFamily = t.bodyFont, fontWeight = FontWeight.Bold, fontSize = (13 * sc).sp, letterSpacing = 0.5.sp)
                        Text(cal.get(Calendar.DAY_OF_MONTH).toString(), color = t.text, fontFamily = t.displayFont,
                            fontWeight = FontWeight.Normal, fontSize = (54 * sc).sp, lineHeight = (58 * sc).sp)
                        Text(java.text.SimpleDateFormat("MMMM yyyy", loc).format(cal.time), color = t.textDim,
                            fontFamily = t.bodyFont, fontSize = (13 * sc).sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("$hDisplay:${two(m)}", color = t.text, fontFamily = t.displayFont, fontWeight = FontWeight.Bold,
                                fontSize = (46 * sc).sp, style = TextStyle(shadow = t.glowShadow()))
                            if (ampm.isNotEmpty()) Text(" $ampm", color = t.textDim, fontFamily = t.bodyFont,
                                fontSize = (15 * sc).sp, modifier = Modifier.padding(bottom = (9 * sc).dp))
                        }
                        if (battery in 0..100) Text("Battery $battery%", color = t.textDim, fontFamily = t.bodyFont, fontSize = (13 * sc).sp)
                    }
                }
            }
        }
        "pair" -> {
            // iPhone home screen: a small Calendar widget and a small Clock widget side by side.
            val loc = java.util.Locale.getDefault()
            val alarm = rememberNextAlarm(now)
            val grid = com.nolx.launcher.ui.components.LocalPhoneGrid.current
            // iPhone: two small widgets, each 41% of the screen width, lined up with the icon grid.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = grid?.let { (it.widgetSide - it.edge).coerceAtLeast(0.dp) } ?: 0.dp)
                    // On iOS a widget takes exactly two rows of icons, its name included.
                    .then(if (grid != null) Modifier.height(grid.rowPitch * 2) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(grid?.widgetGap ?: 22.dp),
            ) {
                SmallWidget(Modifier.weight(1f), block.panel, if (grid != null) "Calendar" else null) {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        Text(java.text.SimpleDateFormat("EEEE", loc).format(cal.time).uppercase(), color = Color(0xFFFF453A),
                            fontFamily = t.bodyFont, fontWeight = FontWeight.SemiBold, fontSize = (12 * sc).sp, letterSpacing = 0.3.sp)
                        Text(cal.get(Calendar.DAY_OF_MONTH).toString(), color = t.text, fontFamily = t.bodyFont,
                            fontWeight = FontWeight.Normal, fontSize = (46 * sc).sp, lineHeight = (48 * sc).sp)
                        Spacer(Modifier.weight(1f))
                        Text(if (alarm != null) "Alarm" else "No events today", color = t.textDim, fontFamily = t.bodyFont,
                            fontSize = (12 * sc).sp, lineHeight = (14 * sc).sp)
                        if (alarm != null) Text(alarm, color = t.text, fontFamily = t.bodyFont, fontWeight = FontWeight.SemiBold, fontSize = (13 * sc).sp)
                    }
                }
                SmallWidget(Modifier.weight(1f), block.panel, if (grid != null) "Clock" else null) {
                    Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) { IosClockFace(h24, m, s) }
                }
            }
        }
        "oneui" -> {
            // Samsung One UI clock: big light digits, the date and the next alarm, centred.
            val loc = java.util.Locale.getDefault()
            val alarm = rememberNextAlarm(now)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = block.align.horizontal()) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$hDisplay:${two(m)}", color = t.text, fontFamily = t.displayFont, fontWeight = FontWeight.Light,
                        fontSize = (78 * sc).sp, lineHeight = (80 * sc).sp, style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.25f), Offset(0f, 2f), 8f)))
                    if (ampm.isNotEmpty()) Text(" ${ampm.lowercase()}", color = t.text, fontFamily = t.displayFont,
                        fontSize = (18 * sc).sp, modifier = Modifier.padding(bottom = (16 * sc).dp))
                }
                Text(java.text.SimpleDateFormat("EEE, d MMMM", loc).format(cal.time), color = t.text, fontFamily = t.bodyFont,
                    fontSize = (17 * sc).sp, textAlign = align, style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.25f), Offset(0f, 1f), 6f)))
                if (alarm != null) Text("⏰ $alarm", color = t.textDim, fontFamily = t.bodyFont, fontSize = (13 * sc).sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        "analog" -> Box(Modifier.fillMaxWidth(), contentAlignment = when (block.align) {
            Align.START -> Alignment.CenterStart; Align.CENTER -> Alignment.Center; Align.END -> Alignment.CenterEnd
        }) { AnalogClock(h24, m, s, (180 * sc).dp.value) }
        "segment" -> Column(horizontalAlignment = block.align.horizontal()) {
            Box {
                Text("88:88", fontFamily = Fonts.shareTech, fontSize = (84 * sc).sp, color = t.accent.copy(alpha = 0.08f))
                Text("${hDisplay.padStart(2, '0')}:${two(m)}", fontFamily = Fonts.shareTech, fontSize = (84 * sc).sp,
                    color = t.accent, style = TextStyle(shadow = t.glowShadow()))
            }
            if (ampm.isNotEmpty() || block.showSeconds) {
                NLabel(listOf(ampm, if (block.showSeconds) "${two(s)}s" else "").filter { it.isNotEmpty() }.joinToString("  "), color = t.accent2)
            }
        }
        else -> Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = when (block.align) {
            Align.START -> Arrangement.Start; Align.CENTER -> Arrangement.Center; Align.END -> Arrangement.End
        }, modifier = Modifier.fillMaxWidth()) {
            Text("$hDisplay:${two(m)}", fontFamily = t.displayFont, fontWeight = FontWeight.Bold, fontSize = (80 * sc).sp,
                color = t.text, style = TextStyle(shadow = t.glowShadow()))
            if (block.showSeconds || ampm.isNotEmpty()) {
                Column(Modifier.padding(start = 6.dp, bottom = (16 * sc).dp)) {
                    if (ampm.isNotEmpty()) Text(ampm, fontFamily = t.displayFont, fontSize = (16 * sc).sp, color = t.accent)
                    if (block.showSeconds) Text(two(s), fontFamily = t.displayFont, fontSize = (20 * sc).sp, color = t.accent)
                }
            }
        }
    }
}

/** Square card like an iOS small widget (frosted, 22dp corners). */
@Composable
private fun SmallWidget(modifier: Modifier, panel: Boolean, name: String? = null, content: @Composable () -> Unit) {
    val t = LocalNolxTheme.current
    val grid = com.nolx.launcher.ui.components.LocalPhoneGrid.current
    val shape = if (grid != null) com.nolx.launcher.ui.components.ContinuousShape(grid.widgetRadius) else RoundedCornerShape(24.dp)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(shape)
                .then(if (panel) Modifier.background(frostColor(t)).border(0.5.dp, Color.White.copy(alpha = if (t.isLight) 0.5f else 0.14f), shape) else Modifier),
        ) { content() }
        if (name != null) {
            // The widget's name underneath, like an app name.
            Spacer(Modifier.height(grid?.labelGap?.plus(3.dp) ?: 8.dp))
            Text(
                name, color = t.text, fontFamily = t.bodyFont, fontSize = grid?.label ?: 12.sp, maxLines = 1,
                style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = if (t.isLight) 0f else 0.6f), androidx.compose.ui.geometry.Offset(0f, 1f), 4f)),
            )
        }
    }
}

/** The next alarm today or tomorrow, as "7:00 AM", or null. */
@Composable
private fun rememberNextAlarm(now: Long): String? {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return remember(now / 60_000) {
        try {
            val am = ctx.getSystemService(android.app.AlarmManager::class.java)
            val next = am?.nextAlarmClock?.triggerTime ?: return@remember null
            if (next - now > 24 * 3600_000L) null
            else java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(next))
        } catch (_: Exception) {
            null
        }
    }
}

/** iOS Clock widget face: dark dial, white numerals, orange second hand. */
@Composable
private fun IosClockFace(h: Int, m: Int, s: Int) {
    val t = LocalNolxTheme.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val dial = if (t.isLight) Color.White else Color(0xFF1C1C1E)
    val ink = if (t.isLight) Color.Black else Color.White
    val orange = Color(0xFFFF9F0A)
    Canvas(Modifier.fillMaxSize().aspectRatio(1f)) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(dial, r, c)
        for (i in 0 until 60) {
            val a = Math.toRadians(i * 6.0 - 90)
            val major = i % 5 == 0
            if (major) continue
            drawLine(ink.copy(alpha = 0.35f),
                Offset(c.x + r * 0.9f * cos(a).toFloat(), c.y + r * 0.9f * sin(a).toFloat()),
                Offset(c.x + r * 0.95f * cos(a).toFloat(), c.y + r * 0.95f * sin(a).toFloat()),
                strokeWidth = 0.8.dp.toPx())
        }
        val style = TextStyle(color = ink, fontSize = (r * 0.2f / density).sp, fontFamily = t.bodyFont, fontWeight = FontWeight.SemiBold)
        for (n in 1..12) {
            val a = Math.toRadians(n * 30.0 - 90)
            val layout = measurer.measure(n.toString(), style)
            val p = Offset(c.x + r * 0.76f * cos(a).toFloat(), c.y + r * 0.76f * sin(a).toFloat())
            drawText(layout, topLeft = Offset(p.x - layout.size.width / 2f, p.y - layout.size.height / 2f))
        }
        fun hand(angleDeg: Double, len: Float, w: Float, color: Color, back: Float = 0f) {
            val a = Math.toRadians(angleDeg - 90)
            val from = Offset(c.x - back * cos(a).toFloat(), c.y - back * sin(a).toFloat())
            drawLine(color, from, Offset(c.x + len * cos(a).toFloat(), c.y + len * sin(a).toFloat()), strokeWidth = w, cap = StrokeCap.Round)
        }
        hand((h % 12) * 30.0 + m * 0.5, r * 0.5f, r * 0.075f, ink)
        hand(m * 6.0 + s * 0.1, r * 0.78f, r * 0.055f, ink)
        drawCircle(ink, r * 0.07f, c)
        hand(s * 6.0, r * 0.86f, r * 0.022f, orange, back = r * 0.16f)
        drawCircle(orange, r * 0.045f, c)
        drawCircle(dial, r * 0.018f, c)
    }
}

@Composable
private fun AnalogClock(h: Int, m: Int, s: Int, sizeDp: Float) {
    val t = LocalNolxTheme.current
    Canvas(Modifier.size(sizeDp.dp)) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(t.opaqueSurface().copy(alpha = 0.55f), r, c)
        drawCircle(t.accent.copy(alpha = 0.6f), r, c, style = Stroke(1.5.dp.toPx()))
        for (i in 0 until 60) {
            val a = Math.toRadians(i * 6.0 - 90)
            val major = i % 5 == 0
            val inner = r * if (major) 0.82f else 0.9f
            drawLine(
                if (major) t.text else t.textDim.copy(alpha = 0.5f),
                Offset(c.x + inner * cos(a).toFloat(), c.y + inner * sin(a).toFloat()),
                Offset(c.x + r * 0.95f * cos(a).toFloat(), c.y + r * 0.95f * sin(a).toFloat()),
                strokeWidth = if (major) 2.5.dp.toPx() else 1.dp.toPx(), cap = StrokeCap.Round,
            )
        }
        fun hand(angleDeg: Double, len: Float, w: Float, color: Color) {
            val a = Math.toRadians(angleDeg - 90)
            drawLine(color, c, Offset(c.x + len * cos(a).toFloat(), c.y + len * sin(a).toFloat()), strokeWidth = w, cap = StrokeCap.Round)
        }
        hand((h % 12) * 30.0 + m * 0.5, r * 0.5f, 5.dp.toPx(), t.text)
        hand(m * 6.0 + s * 0.1, r * 0.72f, 3.5.dp.toPx(), t.text)
        hand(s * 6.0, r * 0.8f, 1.5.dp.toPx(), t.accent)
        drawCircle(t.accent, 4.dp.toPx(), c)
    }
}

@Composable
fun DateBlock(block: HomeBlock) {
    val t = LocalNolxTheme.current
    val now = rememberNow(60_000L)
    val cal = remember(now) { Calendar.getInstance().apply { timeInMillis = now } }
    val loc = java.util.Locale.getDefault()
    val sc = block.scale
    if (block.style == "glance") {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val alarm = remember(now / 60_000) {
            try {
                (ctx.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager).nextAlarmClock?.triggerTime
            } catch (_: Exception) { null }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = block.align.horizontal()) {
            Text(java.text.SimpleDateFormat("EEE, d MMM", loc).format(cal.time), color = t.text, fontFamily = t.bodyFont,
                fontSize = (28 * sc).sp, style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = if (t.isLight) 0f else 0.35f), Offset(0f, 1f), 6f)))
            if (alarm != null && alarm - now in 0..(24 * 3600_000L)) {
                Text(
                    "⏰ " + java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, loc).format(java.util.Date(alarm)),
                    color = t.textDim, fontFamily = t.bodyFont, fontSize = (15 * sc).sp,
                )
            }
        }
        return
    }
    val text = when (block.style) {
        "short" -> java.text.SimpleDateFormat("EEE dd MMM", loc).format(cal.time).uppercase()
        "hud" -> "[ " + java.text.SimpleDateFormat("yyyy.MM.dd", loc).format(cal.time) + " ]  " +
            java.text.SimpleDateFormat("EEE", loc).format(cal.time).uppercase() + " · WK" + two(cal.get(Calendar.WEEK_OF_YEAR))
        "numeric" -> java.text.SimpleDateFormat("dd / MM / yyyy", loc).format(cal.time)
        else -> java.text.SimpleDateFormat("EEEE, d MMMM", loc).format(cal.time)
    }
    Text(
        text,
        modifier = Modifier.fillMaxWidth(),
        textAlign = block.align.textAlign(),
        fontFamily = if (block.style == "hud") t.displayFont else t.bodyFont,
        fontSize = ((if (block.style == "full") 20 else 16) * sc).sp,
        color = if (block.style == "hud") t.accent else t.textDim,
        letterSpacing = if (block.style == "short" || block.style == "hud") 2.sp else 0.sp,
    )
}

@Composable
fun GreetingBlock(block: HomeBlock) {
    val t = LocalNolxTheme.current
    val now = rememberNow(if (block.style == "terminal") 1000L else 60_000L)
    val h = remember(now) { Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY) }
    val part = when (h) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Late night"
    }
    val name = block.text.trim()
    val sc = block.scale
    when (block.style) {
        "terminal" -> {
            val cursor = if ((now / 1000) % 2 == 0L) "_" else " "
            Text(
                "> " + (part.lowercase().replace(" ", "_")) + (if (name.isNotEmpty()) ", ${name.lowercase()}" else "") + cursor,
                fontFamily = Fonts.shareTech, fontSize = (18 * sc).sp, color = t.accent, modifier = Modifier.fillMaxWidth(),
                textAlign = block.align.textAlign(), style = TextStyle(shadow = t.glowShadow()),
            )
        }
        "big" -> Text(
            part + if (name.isNotEmpty()) ",\n$name" else "",
            fontFamily = t.displayFont, fontWeight = FontWeight.Bold, fontSize = (34 * sc).sp, lineHeight = (40 * sc).sp,
            color = t.text, modifier = Modifier.fillMaxWidth(), textAlign = block.align.textAlign(),
        )
        else -> Text(
            part + if (name.isNotEmpty()) ", $name" else "",
            fontFamily = t.bodyFont, fontSize = (20 * sc).sp, color = t.textDim,
            modifier = Modifier.fillMaxWidth(), textAlign = block.align.textAlign(),
        )
    }
    Spacer(Modifier.height(2.dp))
}
