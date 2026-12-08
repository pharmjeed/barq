package com.pharmjeed.barq.ui.steps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pharmjeed.barq.audio.UiTone
import com.pharmjeed.barq.content.TapItem
import com.pharmjeed.barq.engine.Action
import com.pharmjeed.barq.engine.HintMove
import com.pharmjeed.barq.engine.StepState
import com.pharmjeed.barq.ui.BarqColors
import com.pharmjeed.barq.ui.TokenView
import com.pharmjeed.barq.ui.minDp

/**
 * §2.6 tap: tap items to change their state. `row` lays the items right to left (reading order);
 * `grid` keeps screen geometry (r, c; column 0 at the left).
 */
@Composable
fun TapView(ui: StepUi) {
    val step = ui.step
    val st = ui.state as? StepState.Tap ?: return
    val hint = ui.hint as? HintMove.Tap

    fun tap(item: TapItem) {
        if (ui.solved) return
        if (item.locked || item.states.size < 2) {
            ui.say(item.states.getOrNull(st.states[item.id] ?: item.start)?.say)
            ui.tone(UiTone.SOFT)
            return
        }
        val next = ((st.states[item.id] ?: item.start) + 1) % item.states.size
        ui.act(Action.TapOn(item.id))
        ui.tone(UiTone.TAP)
        ui.say(item.states.getOrNull(next)?.say)
    }

    @Composable
    fun ItemView(item: TapItem, side: Dp) {
        val idx = st.states[item.id] ?: item.start
        val token = item.states.getOrNull(idx)
        val shape = RoundedCornerShape(18.dp)
        Box(
            modifier = Modifier
                .padding(4.dp)
                .size(side)
                .hintPulse(hint?.itemId == item.id, ui.reduceMotion, shape)
                .clip(shape)
                .background(if (item.locked) Color(0xFFF1EBDD) else Color.White)
                .border(
                    if (ui.solved && !item.locked) 4.dp else 2.dp,
                    if (ui.solved && !item.locked) BarqColors.Success else BarqColors.Line,
                    shape,
                )
                .clickable { tap(item) },
            contentAlignment = Alignment.Center,
        ) {
            if (token != null) TokenView(token, side * 0.86f)
            if (item.locked) Text(text = "🔒", fontSize = 12.sp, modifier = Modifier.align(Alignment.TopEnd).padding(3.dp))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val w = maxWidth
        val h = maxHeight
        if (step.layout == "grid") {
            val rows = (step.items.maxOfOrNull { it.r } ?: 0) + 1
            val cols = maxOf(step.cols, (step.items.maxOfOrNull { it.c } ?: 0) + 1)
            val side: Dp = minDp(minDp((w - 16.dp) / cols, (h - 16.dp) / rows), 110.dp)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column {
                    for (r in 0 until rows) {
                        Row {
                            for (c in 0 until cols) {
                                val item = step.items.firstOrNull { it.r == r && it.c == c }
                                if (item != null) {
                                    ItemView(item, side - 8.dp)
                                } else {
                                    Box(modifier = Modifier.padding(4.dp).size(side - 8.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val count = step.items.size.coerceAtLeast(1)
            val perRow = if (step.cols > 0) step.cols else count
            val rowsN = (count + perRow - 1) / perRow
            val side: Dp = minDp(minDp((w - 16.dp) / perRow, (h - 16.dp) / rowsN), 130.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                for (chunk in step.items.chunked(perRow)) {
                    Row(horizontalArrangement = Arrangement.Center) {
                        for (item in chunk) ItemView(item, side - 8.dp)
                    }
                }
            }
        }
    }
}
