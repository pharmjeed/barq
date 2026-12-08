package com.pharmjeed.barq.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope

// The world of the child screens, in the colours of the cover of «عباقرة بحجم أصغر» (spec §8):
// a violet night sky with sparkles, a glow in the journey colour and green hills.

private class Star(val x: Float, val y: Float, val r: Float, val alpha: Float, val gold: Boolean)

/** Fixed sparkles: the same places on every screen, no animation. */
private val STARS: List<Star> = run {
    var seed = 20261208L
    fun next(): Float {
        seed = seed * 6364136223846793005L + 1442695040888963407L
        return ((seed ushr 33) % 10000L).toFloat() / 10000f
    }
    List(54) { i ->
        val x = next()
        val y = next() * 0.72f
        val r = 1.2f + next() * (if (i % 6 == 0) 7f else 2.4f)
        Star(x, y, r, 0.4f + next() * 0.6f, i % 4 == 0)
    }
}

/** Draws the world behind a child screen; [glow] is the journey colour (spark yellow elsewhere). */
fun Modifier.worldBackground(glow: Color = BarqColors.Spark): Modifier = this.drawBehind { drawWorld(glow) }

private fun DrawScope.drawWorld(glow: Color) {
    val w = this.size.width
    val h = this.size.height
    drawRect(brush = Brush.verticalGradient(listOf(BarqColors.SkyTop, BarqColors.SkyMid, BarqColors.SkyLow)))
    val glowCenter = Offset(w / 2f, h)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glow.copy(alpha = 0.55f), glow.copy(alpha = 0f)),
            center = glowCenter,
            radius = h * 0.75f,
        ),
        radius = h * 0.75f,
        center = glowCenter,
    )
    val px = this.density
    for (s in STARS) {
        val cx = s.x * w
        val cy = s.y * h
        val r = s.r * px
        val c = (if (s.gold) BarqColors.Spark else Color.White).copy(alpha = s.alpha)
        if (s.r > 4f) {
            // four-point sparkle
            val k = r * 0.24f
            val p = Path()
            p.moveTo(cx, cy - r)
            p.lineTo(cx + k, cy - k)
            p.lineTo(cx + r, cy)
            p.lineTo(cx + k, cy + k)
            p.lineTo(cx, cy + r)
            p.lineTo(cx - k, cy + k)
            p.lineTo(cx - r, cy)
            p.lineTo(cx - k, cy - k)
            p.close()
            drawPath(path = p, color = c)
        } else {
            drawCircle(color = c, radius = r, center = Offset(cx, cy))
        }
    }
    drawHill(crest = 0.84f, lean = 0f, color = BarqColors.HillDeep)
    drawHill(crest = 0.90f, lean = 0.18f, color = BarqColors.Hill)
}

/** A rolling hill along the bottom edge; [crest] is the height of its line (0 top … 1 bottom). */
private fun DrawScope.drawHill(crest: Float, lean: Float, color: Color) {
    val w = this.size.width
    val h = this.size.height
    val p = Path()
    p.moveTo(0f, h)
    p.lineTo(0f, h * (crest + 0.05f))
    p.cubicTo(w * (0.25f + lean), h * (crest - 0.09f), w * (0.62f + lean), h * (crest + 0.12f), w, h * (crest + 0.03f))
    p.lineTo(w, h)
    p.close()
    drawPath(path = p, color = color)
}
