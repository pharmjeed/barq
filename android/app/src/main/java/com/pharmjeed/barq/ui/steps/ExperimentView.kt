package com.pharmjeed.barq.ui.steps

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pharmjeed.barq.audio.UiTone
import com.pharmjeed.barq.content.Token
import com.pharmjeed.barq.content.actorToken
import com.pharmjeed.barq.engine.Action
import com.pharmjeed.barq.engine.Engine
import com.pharmjeed.barq.engine.HintMove
import com.pharmjeed.barq.engine.StepState
import com.pharmjeed.barq.ui.BarqColors
import com.pharmjeed.barq.ui.BigButton
import com.pharmjeed.barq.ui.DragDropState
import com.pharmjeed.barq.ui.DragLayer
import com.pharmjeed.barq.ui.DragPayload
import com.pharmjeed.barq.ui.TokenView
import com.pharmjeed.barq.ui.dragSource
import com.pharmjeed.barq.ui.dropTarget
import com.pharmjeed.barq.ui.minDp
import com.pharmjeed.barq.util.ar

/**
 * §2.7 experiment: choose a setting, «جرّب», the actor moves to the (fixed) outcome on the scale; every trial leaves
 * a marker labelled with its setting token. The scale runs from `min` at the RIGHT to `max` at the left (reading
 * order); `categories` sit along it by value and the ones inside the zone are highlighted with the zone label.
 */
@Composable
fun ExperimentView(ui: StepUi) {
    val step = ui.step
    val st = ui.state as? StepState.Experiment ?: return
    val dd = remember { DragDropState() }
    var selected by remember { mutableStateOf<String?>(null) }
    val hint = ui.hint as? HintMove.Experiment
    val scale = step.scale
    val min = scale?.min ?: 0.0
    val max = (scale?.max ?: 10.0).let { if (it <= min) min + 1.0 else it }
    val zone = scale?.zone
    val actor: Token = step.actorToken() ?: Token(id = "actor", emoji = "⚽")
    val anim = remember { Animatable(min.toFloat()) }

    LaunchedEffect(st.tried.size) {
        val last = st.last
        if (last != null) {
            if (ui.reduceMotion) {
                anim.snapTo(last.toFloat())
            } else {
                anim.snapTo(min.toFloat())
                anim.animateTo(last.toFloat(), tween(durationMillis = 900, easing = FastOutSlowInEasing))
            }
        }
    }

    fun runSetting(id: String) {
        if (ui.solved) return
        ui.act(Action.Run(id))
        ui.tone(UiTone.STEP)
    }

    dd.onDrop = { p, target -> if (target == "scale") runSetting(p.key) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val count = step.settings.size.coerceAtLeast(1)
        val cardSide: Dp = minDp(minDp(h * 0.28f, (w * 0.62f) / count), 96.dp)
        val markerSide: Dp = minDp(h * 0.09f, 30.dp)
        val actorSide: Dp = minDp(h * 0.16f, 54.dp)

        DragLayer(
            state = dd,
            ghostSide = cardSide * 0.7f,
            modifier = Modifier.fillMaxSize(),
            ghost = { p -> p.token?.let { TokenView(it, cardSide * 0.7f) } },
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // ---- the scale (explicit geometry)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (dd.hover == "scale") Color(0xFFFFF3D6) else Color.White.copy(alpha = 0.6f))
                        .border(
                            if (ui.solved) 4.dp else 2.dp,
                            if (ui.solved) BarqColors.Success else BarqColors.Line,
                            RoundedCornerShape(20.dp),
                        )
                        .dropTarget(dd, "scale"),
                ) {
                    val sw = maxWidth
                    val sh = maxHeight
                    val margin = 44.dp
                    val lineW = sw - margin * 2
                    val lineY = sh * 0.52f
                    fun xOf(v: Double): Dp {
                        val f = ((v - min) / (max - min)).toFloat().coerceIn(0f, 1f)
                        return sw - margin - lineW * f
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val y = lineY.toPx()
                                if (zone != null) {
                                    val x1 = xOf(zone.to).toPx()
                                    val x2 = xOf(zone.from).toPx()
                                    drawRect(
                                        color = BarqColors.Spark.copy(alpha = if (ui.solved) 0.75f else 0.4f),
                                        topLeft = Offset(minOf(x1, x2) - 6.dp.toPx(), y - 26.dp.toPx()),
                                        size = androidx.compose.ui.geometry.Size(kotlin.math.abs(x2 - x1) + 12.dp.toPx(), 52.dp.toPx()),
                                    )
                                }
                                drawLine(
                                    color = BarqColors.Ink.copy(alpha = 0.7f),
                                    start = Offset(margin.toPx(), y),
                                    end = Offset((sw - margin).toPx(), y),
                                    strokeWidth = 5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                                val range = max - min
                                if (scale?.kind != "categories" && range <= 20.0) {
                                    var v = kotlin.math.ceil(min)
                                    while (v <= max) {
                                        val x = xOf(v).toPx()
                                        drawLine(BarqColors.Neutral, Offset(x, y - 8.dp.toPx()), Offset(x, y + 8.dp.toPx()), strokeWidth = 2.dp.toPx())
                                        v += 1.0
                                    }
                                }
                            }
                            if (zone != null && !zone.label.isNullOrBlank()) {
                                val zx = xOf((zone.from + zone.to) / 2.0)
                                Text(
                                    text = zone.label,
                                    fontSize = 13.sp,
                                    color = BarqColors.Ink,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .absoluteOffset(x = zx - 60.dp, y = lineY - 50.dp)
                                        .width(120.dp),
                                )
                            }
                            if (scale != null && scale.kind == "categories") {
                                for (cat in scale.categories) {
                                    val cx = xOf(cat.value)
                                    val inZone = zone != null && cat.value >= zone.from && cat.value <= zone.to
                                    Column(
                                        modifier = Modifier
                                            .absoluteOffset(x = cx - 50.dp, y = lineY + 10.dp)
                                            .width(100.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        val ct = cat.token
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (inZone) BarqColors.AccentLight else Color.Transparent)
                                                .border(if (inZone) 2.dp else 0.dp, if (inZone) BarqColors.Gold else Color.Transparent, RoundedCornerShape(12.dp))
                                                .padding(2.dp),
                                        ) {
                                            if (ct != null) TokenView(ct, minDp(sh * 0.2f, 44.dp)) else Text(text = cat.value.ar(), fontSize = 16.sp)
                                        }
                                        val cl = cat.label
                                        if (!cl.isNullOrBlank()) SmallLabel(cl)
                                    }
                                }
                            } else {
                                Text(text = min.ar(), fontSize = 14.sp, color = BarqColors.Neutral, modifier = Modifier.absoluteOffset(x = sw - margin - 6.dp, y = lineY + 12.dp))
                                Text(text = max.ar(), fontSize = 14.sp, color = BarqColors.Neutral, modifier = Modifier.absoluteOffset(x = margin - 6.dp, y = lineY + 12.dp))
                            }
                            // markers of every trial (the record stays visible)
                            val stackCount = HashMap<Double, Int>()
                            for (id in st.tried) {
                                val s = Engine.setting(step, id) ?: continue
                                val k = stackCount[s.outcome] ?: 0
                                stackCount[s.outcome] = k + 1
                                val mt = s.token ?: Token(id = s.id, label = s.label?.take(3))
                                Box(
                                    modifier = Modifier
                                        .absoluteOffset(x = xOf(s.outcome) - markerSide / 2, y = lineY - markerSide - 4.dp - (markerSide * 0.8f) * k)
                                        .size(markerSide)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .border(1.dp, BarqColors.Line, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TokenView(mt, markerSide * 0.9f)
                                }
                            }
                            // the actor
                            if (st.last != null) {
                                Box(
                                    modifier = Modifier.absoluteOffset(
                                        x = xOf(anim.value.toDouble()) - actorSide / 2,
                                        y = lineY - actorSide - markerSide * 0.4f,
                                    ),
                                ) {
                                    TokenView(actor, actorSide)
                                }
                            } else {
                                Box(modifier = Modifier.absoluteOffset(x = xOf(min) - actorSide / 2, y = lineY - actorSide - 4.dp)) {
                                    TokenView(actor, actorSide, dimmed = true)
                                }
                            }
                        }
                    }
                }
                // ---- settings (right to left) + «جرّب»
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (s in step.settings) {
                        val isSel = selected == s.id
                        val shape = RoundedCornerShape(18.dp)
                        Column(
                            modifier = Modifier
                                .hintPulse(hint?.settingId == s.id, ui.reduceMotion, shape)
                                .clip(shape)
                                .background(if (isSel) BarqColors.AccentLight else Color.White)
                                .border(if (isSel) 3.dp else 2.dp, if (isSel) BarqColors.Action else BarqColors.Line, shape)
                                .dragSource(dd, DragPayload(key = s.id, token = s.token, source = "settings"), enabled = !ui.solved)
                                .clickable {
                                    selected = s.id
                                    ui.say(s.token?.say ?: s.label)
                                    ui.tone(UiTone.TAP)
                                }
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val t = s.token
                            if (t != null) TokenView(t, cardSide * 0.7f)
                            val lbl = s.label
                            if (!lbl.isNullOrBlank()) SmallLabel(lbl, modifier = Modifier.width(cardSide))
                        }
                    }
                    BigButton(
                        text = "جرّب",
                        emoji = "🧪",
                        color = BarqColors.Success,
                        enabled = selected != null && !ui.solved,
                    ) {
                        val sel = selected
                        if (sel != null) runSetting(sel)
                    }
                }
            }
        }
    }
}
