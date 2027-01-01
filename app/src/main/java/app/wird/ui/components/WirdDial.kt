package app.wird.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.wird.ui.theme.DarkColors

/**
 * ما ترسمه شمسة اليوم: الإطار للختمة (30 جزءًا)، والبتلات للبقرة (48 صفحة)،
 * والأقواس لجلسات الاستغفار السبع، والحالية منها بالبرتقالي.
 */
data class DialData(
    val juzDone: Int,
    val juzPartial: Float,
    val baqaraPages: Int,
    val slots: List<Float>,
    val current: Int,
)

private val DIAL_DISC = Color(0xFF10211B)
private val DIAL_DIM = Color(0xFF2B433A)
private val DIAL_GOLD = Color(0xFFE2B865)
private val DIAL_LIGHT = Color(0xFFF6DE9C)
private val PETAL_DIAL = lancet(128f, 151f, 1.6f, 5.2f)

/** شمسة يومك، على قرص ليلي ثابت في المظهرين، فالذهب يضيء عليه في النهار والليل. */
@Composable
fun WirdDial(data: DialData, modifier: Modifier = Modifier, center: @Composable BoxScope.() -> Unit) {
    val pal = androidx.compose.runtime.remember { shamsaPalette(DarkColors) }
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Spacer(
            Modifier
                .fillMaxSize()
                .clearAndSetSemantics {}
                .still()
                .drawBehind {
                    val s = size.minDimension / 2f / 172f
                    translate(size.width / 2f, size.height / 2f) {
                        scale(s, s, pivot = Offset.Zero) { drawDial(data, pal) }
                    }
                },
        )
        center()
    }
}

private fun DrawScope.arc(color: Color, r: Float, from: Float, sweep: Float, width: Float, cap: StrokeCap = StrokeCap.Butt) {
    if (sweep <= 0f) return
    drawArc(color, from, sweep, false, Offset(-r, -r), Size(r * 2, r * 2), style = Stroke(width, cap = cap))
}

private fun DrawScope.drawDial(d: DialData, pal: ShamsaPalette) {
    drawCircle(DIAL_GOLD.copy(alpha = 0.10f), 172f, Offset.Zero)
    drawCircle(DIAL_DISC, 168f, Offset.Zero)
    drawCircle(DIAL_GOLD, 168f, Offset.Zero, style = Stroke(1.4f))
    // ١. الختمة: ثلاثون جزءًا
    for (i in 0 until 30) {
        val from = -90f + i * 12f + 1.2f
        arc(if (i < d.juzDone) (if (i % 2 == 0) DIAL_LIGHT else DIAL_GOLD) else DIAL_DIM, 160f, from, 9.6f, 9f)
        if (i == d.juzDone) arc(DIAL_GOLD, 160f, from, 9.6f * d.juzPartial.coerceIn(0f, 1f), 9f)
    }
    // ٢. البقرة: ثمان وأربعون بتلة
    for (i in 0 until 48) {
        rotate(i * 7.5f + 3.75f, pivot = Offset.Zero) {
            if (i < d.baqaraPages) {
                drawPath(PETAL_DIAL, DIAL_LIGHT)
                drawCircle(pal.vermilion, 1.6f, Offset(0f, -137f))
            } else {
                drawPath(PETAL_DIAL, DIAL_GOLD.copy(alpha = 0.35f), style = Stroke(0.9f))
            }
        }
    }
    // ٣. الاستغفار: قوس لكل جلسة
    val span = 360f / d.slots.size.coerceAtLeast(1)
    d.slots.forEachIndexed { i, f ->
        val from = -90f + i * span + 2f
        val sweep = span - 4f
        val now = i == d.current
        arc(if (now) pal.vermilion.copy(alpha = 0.35f) else DIAL_DIM, 119f, from, sweep, 6f)
        arc(if (now) pal.vermilion else DIAL_GOLD, 119f, from, sweep * f.coerceIn(0f, 1f), 6f)
    }
    // ٤. الشمسة نفسها، وصحن الورق في قلبها
    scale(1.1f, 1.1f, pivot = Offset.Zero) { drawShamsa(pal, ornate = true, plate = true, plateRadius = 66f) }
}
