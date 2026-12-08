package com.pharmjeed.barq.ui.steps

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pharmjeed.barq.audio.UiTone
import com.pharmjeed.barq.content.Token
import com.pharmjeed.barq.engine.Action
import com.pharmjeed.barq.engine.HintMove
import com.pharmjeed.barq.engine.StepState
import com.pharmjeed.barq.ui.BarqColors
import com.pharmjeed.barq.ui.DragDropState
import com.pharmjeed.barq.ui.DragLayer
import com.pharmjeed.barq.ui.DragPayload
import com.pharmjeed.barq.ui.TokenView
import com.pharmjeed.barq.ui.dragSource
import com.pharmjeed.barq.ui.dropTarget
import com.pharmjeed.barq.ui.minDp
import com.pharmjeed.barq.util.ar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * §2.1 balance: two pans on a beam (screen geometry: «left» is the screen's left). The beam tilts toward the heavier
 * pan, clamp((left − right) × 4°, ±16°). Drag a stone between pans / basket, or tap a source then a target.
 */
@Composable
fun BalanceView(ui: StepUi) {
    val step = ui.step
    val st = ui.state as? StepState.Balance ?: return
    val dd = remember { DragDropState() }
    var selected by remember { mutableStateOf<String?>(null) }
    val showBasket = "add" in step.allow || "remove" in step.allow
    val stone: Token = step.item ?: Token(id = "stone", emoji = "🪨")
    val hint = ui.hint as? HintMove.Balance

    fun perform(from: String, to: String) {
        if (from == to) return
        val action = when {
            from == "basket" -> Action.BalanceOp("add", null, to)
            to == "basket" -> Action.BalanceOp("remove", from, null)
            else -> Action.BalanceOp("move", from, to)
        }
        ui.act(action)
    }

    fun countOf(place: String): Int = when (place) {
        "left" -> st.left
        "right" -> st.right
        else -> 1
    }

    fun tapOn(place: String) {
        if (ui.solved) return
        val sel = selected
        if (sel == null) {
            val canStart = if (place == "basket") "add" in step.allow else countOf(place) > 0
            if (canStart) {
                selected = place
                ui.tone(UiTone.TAP)
            } else {
                ui.tone(UiTone.SOFT)
            }
        } else {
            selected = null
            if (sel != place) perform(sel, place)
        }
    }
    dd.onDrop = { p, target -> if (target != null && !ui.solved) perform(p.source, target) }

    val targetAngle = ((st.left - st.right) * 4f).coerceIn(-16f, 16f)
    val angle by animateFloatAsState(
        targetValue = targetAngle,
        animationSpec = if (ui.reduceMotion) tween<Float>(durationMillis = 0) else spring<Float>(dampingRatio = 0.55f, stiffness = 120f),
        label = "beam",
    )
    val walk = remember { Animatable(0f) }
    LaunchedEffect(ui.solved) {
        if (ui.solved) {
            if (ui.reduceMotion) walk.snapTo(1f) else walk.animateTo(1f, tween(durationMillis = 1600, easing = LinearEasing))
        } else {
            walk.snapTo(0f)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val cx = w / 2
        val pivotY = h * 0.30f
        // the lower pan at the full 16° tilt still ends above the bottom: 0.30h + 0.07h + 0.38h + 0.85h·sin16° < h
        val beamHalf = minDp(minDp(w * 0.32f, 420.dp), h * 0.85f)
        val panW = minDp(w * 0.26f, 300.dp)
        val panH = minDp(h * 0.38f, 240.dp)
        // stones as big as the pan allows: rows of 4, room for 2 rows (3 once a pan holds more than 8; at most 12)
        val rowsNeeded = (maxOf(st.left, st.right, 8) + 3) / 4
        val stoneSide = minDp((panH - 30.dp) / rowsNeeded.toFloat(), panW / 4.3f)
        val stringLen = h * 0.07f
        val rad = angle * PI.toFloat() / 180f
        val dxEnd = beamHalf * cos(rad)
        val dyEnd = beamHalf * sin(rad)
        val leftEndX = cx - dxEnd
        val leftEndY = pivotY + dyEnd
        val rightEndX = cx + dxEnd
        val rightEndY = pivotY - dyEnd
        val basketW = minDp(w * 0.16f, 130.dp)
        val basketH = minDp(h * 0.22f, 80.dp)
        val basketX = cx - basketW / 2
        val basketY = h - basketH - 4.dp

        DragLayer(
            state = dd,
            ghostSide = stoneSide * 1.3f,
            modifier = Modifier.fillMaxSize(),
            ghost = { TokenView(stone, stoneSide * 1.3f) },
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // stand, beam, strings, hint arrow
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val px = cx.toPx()
                        val py = pivotY.toPx()
                        val standBottom = (h * 0.66f).toPx()
                        val wood = Color(0xFF9A6B3F)
                        val standPath = Path().apply {
                            moveTo(px, py)
                            lineTo(px + 26.dp.toPx(), standBottom)
                            lineTo(px - 26.dp.toPx(), standBottom)
                            close()
                        }
                        drawPath(standPath, color = wood)
                        val lx = leftEndX.toPx()
                        val ly = leftEndY.toPx()
                        val rx = rightEndX.toPx()
                        val ry = rightEndY.toPx()
                        drawLine(color = Color(0xFF7A4F2A), start = Offset(lx, ly), end = Offset(rx, ry), strokeWidth = 10.dp.toPx(), cap = StrokeCap.Round)
                        drawCircle(color = BarqColors.Gold, radius = 8.dp.toPx(), center = Offset(px, py))
                        val sl = stringLen.toPx()
                        val halfPan = panW.toPx() / 2f * 0.8f
                        drawLine(BarqColors.Neutral, Offset(lx, ly), Offset(lx - halfPan, ly + sl), strokeWidth = 2.dp.toPx())
                        drawLine(BarqColors.Neutral, Offset(lx, ly), Offset(lx + halfPan, ly + sl), strokeWidth = 2.dp.toPx())
                        drawLine(BarqColors.Neutral, Offset(rx, ry), Offset(rx - halfPan, ry + sl), strokeWidth = 2.dp.toPx())
                        drawLine(BarqColors.Neutral, Offset(rx, ry), Offset(rx + halfPan, ry + sl), strokeWidth = 2.dp.toPx())
                        if (hint != null) {
                            fun centerOf(place: String): Offset = when (place) {
                                "left" -> Offset(lx, ly + sl + panH.toPx() / 2f)
                                "right" -> Offset(rx, ry + sl + panH.toPx() / 2f)
                                else -> Offset(px, (basketY + basketH / 2).toPx())
                            }
                            val a = centerOf(hint.from)
                            val b = centerOf(hint.to)
                            val mid = Offset((a.x + b.x) / 2f, minOf(a.y, b.y) - 60.dp.toPx())
                            val arc = Path().apply {
                                moveTo(a.x, a.y)
                                cubicTo(mid.x, mid.y, mid.x, mid.y, b.x, b.y)
                            }
                            drawPath(
                                arc,
                                color = BarqColors.Gold,
                                style = Stroke(
                                    width = 6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f),
                                ),
                            )
                            drawCircle(color = BarqColors.Gold, radius = 9.dp.toPx(), center = b)
                        }
                    }
                    Pan(
                        count = st.left, stone = stone, stoneSide = stoneSide, panW = panW, panH = panH,
                        x = leftEndX - panW / 2, y = leftEndY + stringLen,
                        selected = selected == "left",
                        hinted = hint?.from == "left" || hint?.to == "left",
                        ui = ui, dd = dd, place = "left", onTap = { tapOn("left") },
                    )
                    Pan(
                        count = st.right, stone = stone, stoneSide = stoneSide, panW = panW, panH = panH,
                        x = rightEndX - panW / 2, y = rightEndY + stringLen,
                        selected = selected == "right",
                        hinted = hint?.from == "right" || hint?.to == "right",
                        ui = ui, dd = dd, place = "right", onTap = { tapOn("right") },
                    )
                    if (showBasket) {
                        Box(
                            modifier = Modifier
                                .absoluteOffset(x = basketX, y = basketY)
                                .size(basketW, basketH)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFFF3E2C0))
                                .border(
                                    if (selected == "basket") 3.dp else 2.dp,
                                    if (selected == "basket") BarqColors.Action else BarqColors.Line,
                                    RoundedCornerShape(20.dp),
                                )
                                .hintPulse(hint?.from == "basket" || hint?.to == "basket", ui.reduceMotion, RoundedCornerShape(20.dp))
                                .dropTarget(dd, "basket")
                                .dragSource(dd, DragPayload(key = "basket-stone", token = stone, source = "basket"), enabled = "add" in step.allow && !ui.solved)
                                .clickable { tapOn("basket") },
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "🧺", fontSize = 30.sp)
                                TokenView(stone, stoneSide)
                            }
                        }
                    }
                    // the creature crosses the level beam on success
                    val creature = step.creature
                    if (creature != null) {
                        val cSide = minDp(h * 0.14f, 46.dp)
                        val startX = leftEndX - cSide * 1.1f
                        val endX = rightEndX - cSide * 0.1f
                        val x = startX + (endX - startX) * walk.value
                        val y = if (ui.solved) pivotY - cSide - 4.dp else pivotY - cSide * 0.2f
                        Text(
                            text = creature,
                            fontSize = (cSide.value * 0.75f).sp,
                            modifier = Modifier.absoluteOffset(x = x, y = y),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Pan(
    count: Int,
    stone: Token,
    stoneSide: Dp,
    panW: Dp,
    panH: Dp,
    x: Dp,
    y: Dp,
    selected: Boolean,
    hinted: Boolean,
    ui: StepUi,
    dd: DragDropState,
    place: String,
    onTap: () -> Unit,
) {
    val canDrag = count > 0 && !ui.solved && ("move" in ui.step.allow || "remove" in ui.step.allow)
    val shape = RoundedCornerShape(bottomStart = 60.dp, bottomEnd = 60.dp, topStart = 12.dp, topEnd = 12.dp)
    Box(
        modifier = Modifier
            .absoluteOffset(x = x, y = y)
            .size(panW, panH)
            .hintPulse(hinted, ui.reduceMotion, shape)
            .dropTarget(dd, place)
            .dragSource(dd, DragPayload(key = "$place-stone", token = stone, source = place), enabled = canDrag)
            .clickable { onTap() },
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val perRow = 4
            val rows = (count + perRow - 1) / perRow
            for (r in rows - 1 downTo 0) {
                val inRow = if (r == rows - 1) count - r * perRow else perRow
                Row(horizontalArrangement = Arrangement.Center) {
                    for (i in 0 until inRow) TokenView(stone, stoneSide)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .size(width = panW, height = 26.dp)
                    .clip(shape)
                    .background(if (selected) BarqColors.AccentLight else Color(0xFFD9B26F))
                    .border(if (selected) 3.dp else 0.dp, if (selected) BarqColors.Action else Color.Transparent, shape),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = count.ar(), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BarqColors.Ink)
            }
        }
    }
}
