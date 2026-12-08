package com.pharmjeed.barq.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pharmjeed.barq.content.Token
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

val DEFAULT_TOKEN_COLOR = Color(0xFFC88912)

/** Effective scale of a token (`size` 0.6–1.6, default 1). */
fun tokenScale(t: Token): Float = (t.size ?: 1.0).toFloat().coerceIn(0.6f, 1.6f)

/**
 * Draws a token (spec §1.5): the emoji (with a soft circle of `color` behind it when set), otherwise `shape`
 * filled with `color`; `label` centred on top. [side] is the box size; the token is scaled inside it by `size`.
 */
@Composable
fun TokenView(token: Token, side: Dp, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    val scale = tokenScale(token)
    val inner = side * (scale / 1.6f * 1.25f).coerceAtMost(1f)
    val density = LocalDensity.current
    Box(modifier = modifier.size(side).alpha(if (dimmed) 0.35f else 1f), contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.size(inner), contentAlignment = Alignment.Center) {
            val emoji = token.emoji
            if (!emoji.isNullOrEmpty()) {
                val bg = token.color
                if (bg != null) {
                    val c = parseHexColor(bg, DEFAULT_TOKEN_COLOR)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(color = c.copy(alpha = 0.55f), radius = this.size.minDimension / 2f)
                    }
                }
                Text(
                    text = emoji,
                    fontSize = with(density) { (inner * 0.62f).toSp() },
                    textAlign = TextAlign.Center,
                )
            } else {
                val fill = parseHexColor(token.color, DEFAULT_TOKEN_COLOR)
                val shape = token.shape ?: "circle"
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawTokenShape(shape, fill)
                }
            }
            val label = token.label
            if (!label.isNullOrEmpty()) {
                val bgColor = if (!token.emoji.isNullOrEmpty()) Color.White else parseHexColor(token.color, DEFAULT_TOKEN_COLOR)
                val fg = if (!token.emoji.isNullOrEmpty()) BarqColors.Ink else onColor(bgColor)
                Text(
                    text = label,
                    color = fg,
                    fontWeight = FontWeight.Bold,
                    fontSize = with(density) { (inner * (if (label.length > 1) 0.30f else 0.42f)).toSp() },
                    textAlign = TextAlign.Center,
                    modifier = if (!token.emoji.isNullOrEmpty()) Modifier.align(Alignment.BottomCenter) else Modifier,
                )
            }
        }
    }
}

/** Fills the shape named [shape] in the whole draw area, with a darker outline. */
fun DrawScope.drawTokenShape(shape: String, fill: Color) {
    val w = this.size.width
    val h = this.size.height
    val outline = shade(fill, 0.28f)
    val stroke = Stroke(width = min(w, h) * 0.05f)
    when (shape) {
        "square" -> {
            val inset = w * 0.08f
            val tl = Offset(inset, inset)
            val sz = Size(w - 2 * inset, h - 2 * inset)
            drawRoundRect(color = fill, topLeft = tl, size = sz, cornerRadius = CornerRadius(w * 0.12f, w * 0.12f))
            drawRoundRect(color = outline, topLeft = tl, size = sz, cornerRadius = CornerRadius(w * 0.12f, w * 0.12f), style = stroke)
        }
        "rect" -> {
            val tl = Offset(w * 0.03f, h * 0.22f)
            val sz = Size(w * 0.94f, h * 0.56f)
            drawRoundRect(color = fill, topLeft = tl, size = sz, cornerRadius = CornerRadius(w * 0.1f, w * 0.1f))
            drawRoundRect(color = outline, topLeft = tl, size = sz, cornerRadius = CornerRadius(w * 0.1f, w * 0.1f), style = stroke)
        }
        "triangle", "star", "heart", "diamond", "hexagon", "drop", "leaf" -> {
            val p = shapePath(shape, w, h)
            drawPath(path = p, color = fill)
            drawPath(path = p, color = outline, style = stroke)
        }
        else -> {
            val r = min(w, h) * 0.45f
            drawCircle(color = fill, radius = r)
            drawCircle(color = outline, radius = r, style = stroke)
        }
    }
}

fun shapePath(shape: String, w: Float, h: Float): Path {
    val p = Path()
    when (shape) {
        "triangle" -> {
            p.moveTo(w * 0.5f, h * 0.08f)
            p.lineTo(w * 0.95f, h * 0.9f)
            p.lineTo(w * 0.05f, h * 0.9f)
            p.close()
        }
        "diamond" -> {
            p.moveTo(w * 0.5f, h * 0.04f)
            p.lineTo(w * 0.92f, h * 0.5f)
            p.lineTo(w * 0.5f, h * 0.96f)
            p.lineTo(w * 0.08f, h * 0.5f)
            p.close()
        }
        "star" -> {
            val cx = w / 2f
            val cy = h * 0.53f
            val outer = min(w, h) * 0.48f
            val innerR = outer * 0.45f
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) outer else innerR
                val a = -PI / 2 + i * PI / 5
                val x = cx + (r * cos(a)).toFloat()
                val y = cy + (r * sin(a)).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
        }
        "hexagon" -> {
            val cx = w / 2f
            val cy = h / 2f
            val r = min(w, h) * 0.47f
            for (i in 0 until 6) {
                val a = -PI / 2 + i * PI / 3
                val x = cx + (r * cos(a)).toFloat()
                val y = cy + (r * sin(a)).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
        }
        "heart" -> {
            p.moveTo(w * 0.5f, h * 0.9f)
            p.cubicTo(w * 0.1f, h * 0.65f, w * 0.0f, h * 0.35f, w * 0.22f, h * 0.18f)
            p.cubicTo(w * 0.38f, h * 0.06f, w * 0.5f, h * 0.2f, w * 0.5f, h * 0.3f)
            p.cubicTo(w * 0.5f, h * 0.2f, w * 0.62f, h * 0.06f, w * 0.78f, h * 0.18f)
            p.cubicTo(w * 1.0f, h * 0.35f, w * 0.9f, h * 0.65f, w * 0.5f, h * 0.9f)
            p.close()
        }
        "drop" -> {
            p.moveTo(w * 0.5f, h * 0.05f)
            p.cubicTo(w * 0.5f, h * 0.05f, w * 0.15f, h * 0.5f, w * 0.15f, h * 0.65f)
            p.cubicTo(w * 0.15f, h * 0.85f, w * 0.32f, h * 0.95f, w * 0.5f, h * 0.95f)
            p.cubicTo(w * 0.68f, h * 0.95f, w * 0.85f, h * 0.85f, w * 0.85f, h * 0.65f)
            p.cubicTo(w * 0.85f, h * 0.5f, w * 0.5f, h * 0.05f, w * 0.5f, h * 0.05f)
            p.close()
        }
        "leaf" -> {
            p.moveTo(w * 0.1f, h * 0.9f)
            p.cubicTo(w * 0.1f, h * 0.35f, w * 0.45f, h * 0.1f, w * 0.92f, h * 0.08f)
            p.cubicTo(w * 0.9f, h * 0.55f, w * 0.65f, h * 0.9f, w * 0.1f, h * 0.9f)
            p.close()
        }
        else -> {
            p.addOval(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
        }
    }
    return p
}
