package com.pharmjeed.barq.ui.steps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.pharmjeed.barq.content.Token
import com.pharmjeed.barq.content.tokenPalette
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * §2.3 sequence: a strip whose index 0 is drawn at the RIGHT and fills leftwards. With `run`, the actor walks from
 * index 0 when «شغّل» is pressed and stops at the first index that breaks the order.
 */
@Composable
fun SequenceView(ui: StepUi) {
    val step = ui.step
    val st = ui.state as? StepState.Sequence ?: return
    val dd = remember { DragDropState() }
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<String?>(null) }
    var runIndex by remember { mutableStateOf<Int?>(null) }
    var breakAt by remember { mutableStateOf<Int?>(null) }
    var running by remember { mutableStateOf(false) }
    val toks = remember(step) { Engine.seqTokens(step) }
    val fixedIdx = remember(step) { Engine.seqFixedIndices(step) }
    val paletteMode = Engine.isPaletteMode(step)
    val source: List<Token> = if (paletteMode) step.tokenPalette() else step.tray.filter { it.id !in st.positions }
    val hint = ui.hint as? HintMove.Sequence
    val n = st.positions.size
    val run = step.run

    fun edited() {
        breakAt = null
        runIndex = null
    }

    fun place(tokenId: String, index: Int, fromIndex: Int?) {
        if (ui.solved || running) return
        if (index in fixedIdx) {
            ui.tone(UiTone.SOFT)
            return
        }
        edited()
        if (paletteMode && fromIndex != null && fromIndex != index) {
            ui.act(Action.SeqPlace(tokenId, index))
            ui.act(Action.SeqClear(fromIndex))
        } else {
            ui.act(Action.SeqPlace(tokenId, index))
        }
        ui.tone(UiTone.PLACE)
    }

    fun clear(index: Int) {
        if (ui.solved || running || index in fixedIdx) return
        edited()
        ui.act(Action.SeqClear(index))
        ui.tone(UiTone.TAP)
    }

    fun tapPosition(i: Int) {
        val sel = selected
        if (sel != null) {
            selected = null
            place(sel, i, null)
        } else if (st.positions[i] != null) {
            clear(i)
        }
    }

    dd.onDrop = { p, target ->
        selected = null
        val from = if (p.source.startsWith("pos:")) p.source.removePrefix("pos:").toIntOrNull() else null
        if (target != null && target.startsWith("pos:")) {
            val i = target.removePrefix("pos:").toIntOrNull()
            if (i != null) place(p.key, i, from)
        } else if (target == "tray" && from != null) {
            clear(from)
        }
    }

    fun runActor() {
        if (running || ui.solved) return
        running = true
        breakAt = null
        val snapshot = st
        scope.launch {
            val b = Engine.sequenceBreakIndex(step, snapshot)
            val last = b ?: (n - 1)
            if (ui.reduceMotion) {
                runIndex = last
            } else {
                for (i in 0..last) {
                    runIndex = i
                    ui.tone(UiTone.STEP)
                    delay(420)
                }
            }
            if (b == null) {
                ui.check()
            } else {
                breakAt = b
                ui.tone(UiTone.SOFT)
            }
            running = false
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val cell: Dp = minDp(minDp(w / (n + 1.6f), h * 0.30f), 96.dp)
        val tokenSide: Dp = cell * 0.8f
        val traySide: Dp = minDp(h * 0.22f, 72.dp)

        DragLayer(
            state = dd,
            ghostSide = traySide,
            modifier = Modifier.fillMaxSize(),
            ghost = { p -> p.token?.let { TokenView(it, traySide) } },
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                // strip (+ the actor lane above it). Index 0 at the right: explicit LTR layout, indices reversed.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (run != null) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                for (i in n - 1 downTo -1) {
                                    // same widths as the strip below (the start place is 0.6 cell wide)
                                    Box(modifier = Modifier.size(if (i == -1) cell * 0.6f else cell, cell * 0.62f), contentAlignment = Alignment.BottomCenter) {
                                        val here = (runIndex ?: -1) == i
                                        if (here) Text(text = run.actor ?: "🐛", fontSize = (cell.value * 0.45f).sp)
                                        if (breakAt == i && !running) Text(text = "❓", fontSize = (cell.value * 0.3f).sp, modifier = Modifier.align(Alignment.TopCenter))
                                    }
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            for (i in n - 1 downTo 0) {
                                val id = st.positions[i]
                                val t = if (id != null) toks[id] else null
                                val isFixed = i in fixedIdx
                                val isBreak = breakAt == i && !running
                                val shape = RoundedCornerShape(14.dp)
                                Box(
                                    modifier = Modifier
                                        .size(cell)
                                        .padding(3.dp)
                                        .hintPulse(hint?.index == i, ui.reduceMotion, shape)
                                        .clip(shape)
                                        .background(
                                            when {
                                                dd.hover == "pos:$i" -> BarqColors.AccentLight
                                                isFixed -> Color(0xFFEFE6D2)
                                                else -> Color.White
                                            },
                                        )
                                        .border(
                                            if (ui.solved) 3.dp else 2.dp,
                                            if (ui.solved) BarqColors.Success else BarqColors.Line,
                                            shape,
                                        )
                                        .then(if (isBreak) Modifier.dashedBorder(BarqColors.Mismatch) else Modifier)
                                        .dropTarget(dd, "pos:$i")
                                        .clickable { tapPosition(i) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (t != null) {
                                        Box(
                                            modifier = Modifier
                                                .wobble(isBreak, ui.reduceMotion)
                                                // the hinted token may sit at another place of the strip
                                                .hintPulse(!paletteMode && hint?.tokenId == t.id, ui.reduceMotion)
                                                .dragSource(
                                                    dd,
                                                    DragPayload(key = t.id, token = t, source = "pos:$i"),
                                                    enabled = !isFixed && !ui.solved && !running,
                                                ),
                                        ) {
                                            TokenView(t, tokenSide)
                                        }
                                    }
                                }
                            }
                            // the actor's start place, right of index 0
                            Box(modifier = Modifier.size(cell * 0.6f, cell), contentAlignment = Alignment.Center) {
                                if (run != null) Text(text = "🏁", fontSize = (cell.value * 0.3f).sp)
                            }
                        }
                    }
                }
                // tray / palette (RTL order)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.55f))
                        .border(2.dp, if (dd.hover == "tray") BarqColors.Action else BarqColors.Line, RoundedCornerShape(20.dp))
                        .dropTarget(dd, "tray")
                        .padding(6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        if (source.isEmpty()) Spacer(Modifier.height(traySide))
                        for (t in source) {
                            Box(
                                modifier = Modifier
                                    .padding(4.dp)
                                    .hintPulse(hint?.tokenId == t.id, ui.reduceMotion)
                                    .selectedRing(selected == t.id)
                                    .dragSource(dd, DragPayload(key = t.id, token = t, source = "tray"), enabled = !ui.solved && !running)
                                    .clickable {
                                        ui.say(t.say)
                                        selected = if (selected == t.id) null else t.id
                                        ui.tone(UiTone.TAP)
                                    },
                            ) {
                                TokenView(t, traySide)
                            }
                        }
                    }
                }
                if (run != null) {
                    BigButton(
                        text = run.label ?: "شغّل",
                        emoji = "▶️",
                        color = BarqColors.Success,
                        enabled = !running && !ui.solved,
                        modifier = Modifier.hintPulse(ui.hint is HintMove.Run, ui.reduceMotion, RoundedCornerShape(20.dp)),
                        onClick = { runActor() },
                    )
                }
            }
        }
    }
}
