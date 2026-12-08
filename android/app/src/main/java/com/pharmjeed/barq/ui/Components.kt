package com.pharmjeed.barq.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

val CardShape = RoundedCornerShape(20.dp)

// ----------------------------------------------------------------------------------------------- images
/** Character art from the bundled content (`content/characters/<id>.png`), decoded once. */
object ImageCache {
    private val cache = HashMap<String, ImageBitmap>()
    private val missing = HashSet<String>()

    fun load(context: Context, path: String): ImageBitmap? {
        synchronized(this) {
            cache[path]?.let { return it }
            if (path in missing) return null
        }
        val bmp = try {
            context.assets.open(path).use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
        } catch (e: Exception) {
            null
        }
        synchronized(this) {
            if (bmp != null) cache[path] = bmp else missing.add(path)
        }
        return bmp
    }
}

@Composable
fun CharacterImage(id: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bmp = remember(id) { if (id == null) null else ImageCache.load(context, "content/characters/$id.png") }
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
    } else {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(text = "✨", fontSize = 28.sp)
        }
    }
}

// ----------------------------------------------------------------------------------------------- buttons
/** The main call-to-action: big rounded button with an optional emoji. */
@Composable
fun BigButton(
    text: String,
    modifier: Modifier = Modifier,
    emoji: String? = null,
    color: Color = BarqColors.Action,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val fg = onColor(color)
    Row(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(CardShape)
            .background(if (enabled) color else BarqColors.Locked)
            .border(3.dp, Color.White.copy(alpha = 0.9f), CardShape)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 22.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (emoji != null) {
            Text(text = emoji, fontSize = 24.sp)
            Spacer(Modifier.width(10.dp))
        }
        Text(text = text, color = fg, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/** A secondary, lighter button. */
@Composable
fun SoftButton(text: String, modifier: Modifier = Modifier, emoji: String? = null, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(CardShape)
            .background(BarqColors.Card)
            .border(2.dp, BarqColors.Line, CardShape)
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (emoji != null) {
            Text(text = emoji, fontSize = 22.sp)
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, color = BarqColors.Ink, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * Round icon button (emoji) with an optional short label under it; ≥ 56dp target.
 * [description] is the full phrase read by accessibility services when the visible label must stay short.
 */
@Composable
fun RoundButton(
    emoji: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    side: Dp = 52.dp,
    bg: Color = BarqColors.Card,
    highlighted: Boolean = false,
    description: String? = null,
    /** White on the world background; pass the ink colour inside a light panel. */
    labelColor: Color = Color.White,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .semantics { if (description != null) contentDescription = description }
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(side)
                .clip(CircleShape)
                .background(if (highlighted) BarqColors.Spark else bg)
                .border(2.dp, if (highlighted) BarqColors.GoldDeep else BarqColors.Line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = emoji, fontSize = (side.value * 0.45f).sp)
        }
        if (label != null) {
            // explicit line height: the button stays 2 + side + 14 + 2 dp tall in every bar
            Text(text = label, fontSize = 12.sp, lineHeight = 14.sp, color = labelColor, maxLines = 1, softWrap = false)
        }
    }
}

/** A back button for RTL screens (the arrow points right = back). */
@Composable
fun BackButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(BarqColors.Card)
            .border(2.dp, BarqColors.Line, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        ArrowGlyph(dir = "right", color = BarqColors.Ink, modifier = Modifier.size(26.dp))
    }
}

/** Screen header: back button, optional emoji, title. */
@Composable
fun TopBar(
    title: String,
    emoji: String? = null,
    onBack: (() -> Unit)?,
    /** True on the world background of the child screens: white title. */
    light: Boolean = false,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            BackButton(onBack)
            Spacer(Modifier.width(12.dp))
        }
        if (emoji != null) {
            Text(text = emoji, fontSize = 30.sp)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = title,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = BarqFonts.Title,
            color = if (light) Color.White else BarqColors.Night,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

/** Dots showing the steps of a level (current one bigger). */
@Composable
fun StepDots(count: Int, current: Int, color: Color, modifier: Modifier = Modifier) {
    if (count <= 1) return
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until count) {
            val done = i < current
            val now = i == current
            Box(
                modifier = Modifier
                    .padding(3.dp)
                    .size(if (now) 16.dp else 12.dp)
                    .clip(CircleShape)
                    .background(if (now) BarqColors.Spark else if (done) color else Color.White.copy(alpha = 0.45f))
                    .border(1.5.dp, Color.White, CircleShape),
            )
        }
    }
}

/** A rounded cream card. */
@Composable
fun BarqCard(modifier: Modifier = Modifier, borderColor: Color = BarqColors.Line, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .clip(CardShape)
            .background(BarqColors.Card)
            .border(2.dp, borderColor, CardShape)
            .padding(12.dp),
    ) {
        content()
    }
}

/** The guide character with its spoken instruction (speech bubble). */
@Composable
fun SpeechBubble(text: String, modifier: Modifier = Modifier, fontSize: Int = 18, maxLines: Int = 3) {
    Box(
        modifier = modifier
            .clip(CardShape)
            .background(Color.White)
            .border(2.dp, BarqColors.Line, CardShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            fontSize = fontSize.sp,
            color = BarqColors.Ink,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            lineHeight = (fontSize + 6).sp,
        )
    }
}

// ----------------------------------------------------------------------------------------------- arrows
/** A thick arrow drawn in screen geometry (never mirrored): dir ∈ up | down | left | right. */
@Composable
fun ArrowGlyph(dir: String, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = this.size.width
        val h = this.size.height
        // arrow pointing right in a unit box, then rotated by mapping coordinates
        val pts = listOf(
            Pair(0.12f, 0.40f), Pair(0.55f, 0.40f), Pair(0.55f, 0.18f), Pair(0.92f, 0.50f),
            Pair(0.55f, 0.82f), Pair(0.55f, 0.60f), Pair(0.12f, 0.60f),
        )
        fun map(x: Float, y: Float): Offset = when (dir) {
            "left" -> Offset((1f - x) * w, y * h)
            "up" -> Offset(y * w, (1f - x) * h)
            "down" -> Offset((1f - y) * w, x * h)
            else -> Offset(x * w, y * h)
        }
        val path = Path()
        pts.forEachIndexed { i, p ->
            val o = map(p.first, p.second)
            if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
        }
        path.close()
        drawPath(path = path, color = color)
    }
}

// ----------------------------------------------------------------------------------------------- Barq
/** Barq with a glow: dim (0–4 fragments), medium (5–9), strong (10–14). */
@Composable
fun BarqGlow(fragments: Int, side: Dp, reduceMotion: Boolean, modifier: Modifier = Modifier) {
    val strength = when {
        fragments >= 10 -> 0.95f
        fragments >= 5 -> 0.65f
        else -> 0.35f
    }
    val pulse = if (reduceMotion) {
        1f
    } else {
        val t = rememberInfiniteTransition(label = "glow")
        val v = t.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(animation = tween(1800), repeatMode = RepeatMode.Reverse),
            label = "glowPulse",
        )
        v.value
    }
    Box(modifier = modifier.size(side), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().scale(pulse)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BarqColors.Spark.copy(alpha = strength), BarqColors.Spark.copy(alpha = 0f)),
                    center = this.center,
                    radius = this.size.minDimension / 2f,
                ),
                radius = this.size.minDimension / 2f,
            )
        }
        CharacterImage("barq", modifier = Modifier.fillMaxSize(0.7f))
    }
}

/**
 * The Barq board: 14 pieces in journey colours in a ring around Barq; earned pieces are lit.
 * [colors] and [icons] follow the journey order; [lit] has one flag per piece.
 */
@Composable
fun BarqBoard(
    colors: List<Color>,
    lit: List<Boolean>,
    side: Dp,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    icons: List<String> = emptyList(),
) {
    val n = colors.size.coerceAtLeast(1)
    val litCount = lit.count { it }
    Box(modifier = modifier.size(side), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = this.size.minDimension * 0.11f
            val inset = stroke / 2f + 2f
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - 2 * inset, this.size.height - 2 * inset)
            val sweep = 360f / n
            for (i in 0 until n) {
                val on = lit.getOrElse(i) { false }
                val c = colors.getOrElse(i) { BarqColors.Neutral }
                drawArc(
                    color = if (on) c else BarqColors.Locked.copy(alpha = 0.55f),
                    startAngle = -90f + i * sweep + 2f,
                    sweepAngle = sweep - 4f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt),
                )
            }
        }
        if (icons.isNotEmpty()) {
            val radius = side.value / 2f * 0.70f
            for (i in icons.indices) {
                val a = (-90.0 + (i + 0.5) * 360.0 / n) * PI / 180.0
                val dx = (radius * cos(a)).toFloat()
                val dy = (radius * sin(a)).toFloat()
                Text(
                    text = icons[i],
                    fontSize = (side.value * 0.05f).coerceAtLeast(10f).sp,
                    modifier = Modifier
                        .absoluteOffsetDp(dx, dy)
                        .alpha(if (lit.getOrElse(i) { false }) 1f else 0.45f),
                )
            }
        }
        BarqGlow(fragments = litCount, side = side * 0.62f, reduceMotion = reduceMotion)
    }
}

/** Absolute (never mirrored) offset in dp. */
fun Modifier.absoluteOffsetDp(x: Float, y: Float): Modifier = this.absoluteOffset(x = x.dp, y = y.dp)

/** Minimum of two Dp values. */
fun minDp(a: Dp, b: Dp): Dp = if (a < b) a else b

/** Arc helper for the ring progress used by the parent-gear long press. */
fun ringSweep(progress: Float): Float = 360f * min(1f, progress.coerceAtLeast(0f))
