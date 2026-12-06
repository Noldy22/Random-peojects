package com.nolx.launcher.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nolx.launcher.ui.theme.NolxTheme
import kotlin.random.Random

object Effects {
    val all = listOf(
        "none" to "None",
        "scanlines" to "Scanlines",
        "grid" to "Synth grid",
        "aurora" to "Aurora glow",
        "particles" to "Floating particles",
        "rain" to "Digital rain",
    )
}

@Composable
fun BackgroundEffect(id: String, t: NolxTheme) {
    when (id) {
        "scanlines" -> Canvas(Modifier.fillMaxSize()) {
            val step = 3.dp.toPx()
            var y = 0f
            val c = Color.Black.copy(alpha = 0.22f)
            while (y < size.height) {
                drawLine(c, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
            drawRect(Brush.verticalGradient(listOf(t.accent.copy(alpha = 0.06f), Color.Transparent, t.accent2.copy(alpha = 0.06f))))
        }
        "grid" -> {
            val tr = rememberInfiniteTransition(label = "grid")
            val shift by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "shift")
            Canvas(Modifier.fillMaxSize()) {
                val horizon = size.height * 0.62f
                drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, t.accent2.copy(alpha = 0.10f), t.accent.copy(alpha = 0.16f)), startY = horizon * 0.6f, endY = size.height),
                )
                val lineC = t.accent.copy(alpha = 0.35f)
                val cx = size.width / 2
                for (i in -12..12) {
                    val xb = cx + i * size.width / 6f
                    drawLine(lineC, Offset(cx + i * 6.dp.toPx(), horizon), Offset(xb, size.height), strokeWidth = 1.2f)
                }
                for (k in 0 until 14) {
                    val f = ((k + shift) / 14f)
                    val y = horizon + (size.height - horizon) * f * f
                    drawLine(lineC.copy(alpha = 0.35f * f + 0.05f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.2f)
                }
            }
        }
        "aurora" -> {
            val tr = rememberInfiniteTransition(label = "aurora")
            val p by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "p")
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    Brush.radialGradient(listOf(t.accent.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(size.width * (0.2f + 0.5f * p), size.height * 0.25f), radius = size.width * 0.9f),
                    radius = size.width * 0.9f, center = Offset(size.width * (0.2f + 0.5f * p), size.height * 0.25f),
                )
                drawCircle(
                    Brush.radialGradient(listOf(t.accent2.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * (0.8f - 0.5f * p), size.height * 0.8f), radius = size.width),
                    radius = size.width, center = Offset(size.width * (0.8f - 0.5f * p), size.height * 0.8f),
                )
            }
        }
        "particles" -> {
            val pts = remember { List(46) { floatArrayOf(Random.nextFloat(), Random.nextFloat(), Random.nextFloat() * 0.6f + 0.4f, Random.nextFloat()) } }
            val tr = rememberInfiniteTransition(label = "particles")
            val time by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(30000, easing = LinearEasing)), label = "t")
            Canvas(Modifier.fillMaxSize()) {
                for (p in pts) {
                    val y = ((p[1] - time * p[2]) % 1f + 1f) % 1f
                    val x = p[0] + 0.02f * kotlin.math.sin((time * 6.28f * 3 + p[3] * 6.28f))
                    val c = if (p[3] > 0.5f) t.accent else t.accent2
                    drawCircle(c.copy(alpha = 0.18f), radius = (2 + p[2] * 4).dp.toPx(), center = Offset(x * size.width, y * size.height))
                    drawCircle(c.copy(alpha = 0.7f), radius = (0.8f + p[2]).dp.toPx(), center = Offset(x * size.width, y * size.height))
                }
            }
        }
        "rain" -> {
            val cols = remember { List(26) { floatArrayOf(Random.nextFloat(), Random.nextFloat() * 0.7f + 0.3f, Random.nextFloat()) } }
            val tr = rememberInfiniteTransition(label = "rain")
            val time by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "t")
            Canvas(Modifier.fillMaxSize()) {
                val colW = size.width / cols.size
                cols.forEachIndexed { i, c ->
                    val head = ((c[2] + time * c[1] * 2f) % 1.3f) * size.height
                    val len = size.height * 0.25f
                    drawLine(
                        Brush.verticalGradient(listOf(Color.Transparent, t.accent.copy(alpha = 0.35f)), startY = head - len, endY = head),
                        Offset(i * colW + colW / 2, head - len), Offset(i * colW + colW / 2, head), strokeWidth = 2.dp.toPx(),
                    )
                    drawCircle(t.accent.copy(alpha = 0.8f), 1.6.dp.toPx(), Offset(i * colW + colW / 2, head))
                }
            }
        }
    }
}
