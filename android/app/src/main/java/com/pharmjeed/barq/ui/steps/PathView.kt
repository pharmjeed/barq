package com.pharmjeed.barq.ui.steps

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pharmjeed.barq.audio.UiTone
import com.pharmjeed.barq.content.actorEmoji
import com.pharmjeed.barq.content.pathPalette
import com.pharmjeed.barq.engine.Action
import com.pharmjeed.barq.engine.Engine
import com.pharmjeed.barq.engine.HintMove
import com.pharmjeed.barq.engine.StepState
import com.pharmjeed.barq.ui.ArrowGlyph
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
 * §2.4 path: program a walker on a grid in screen geometry (row 0 top, column 0 left; commands are absolute arrows).
 * The program strip reads right to left like a sequence. «شغّل» animates the walk and leaves footprints;
 * «خطوة» runs one command at a time.
 */
@Composable
fun PathView(ui: StepUi) {
    val step = ui.step
    val st = ui.state as? StepState.Path ?: return
    val program = st.program
    val dd = remember { DragDropState() }
    val scope = rememberCoroutineScope()
    val start = Pair(step.start?.r ?: 0, step.start?.c ?: 0)
    var walker by remember { mutableStateOf(start) }
    var footprints by remember { mutableStateOf(setOf(start)) }
    var bumped by remember { mutableStateOf(false) }
    var activeIdx by remember { mutableStateOf<Int?>(null) }
    var stepPtr by remember { mutableStateOf(0) }
    var running by remember { mutableStateOf(false) }
    var selectedIdx by remember { mutableStateOf<Int?>(null) }
    val maxC = Engine.maxCommands(step)
    val palette = step.pathPalette()
    val hint = ui.hint as? HintMove.Path
    val actor = step.actorEmoji() ?: "🐞"

    fun resetWalk() {
        walker = start
        footprints = setOf(start)
        bumped = false
        stepPtr = 0
        activeIdx = null
    }

    LaunchedEffect(program) { resetWalk() }
    // «replace» / «remove» hints select the glowing command, so the glowing arrow (or ⌫) acts on that one
    LaunchedEffect(hint) {
        val hm = hint
        if (hm != null && hm.kind != "append" && hm.index < program.size) selectedIdx = hm.index
    }

    fun edit(a: Action) {
        if (running || ui.solved) return
        ui.act(a)
        ui.tone(UiTone.PLACE)
    }

    fun onArrow(cmd: String) {
        val sel = selectedIdx
        if (sel != null && sel < program.size) {
            selectedIdx = null
            edit(Action.PathReplaceAt(sel, cmd))
        } else if (program.size < maxC) {
            edit(Action.PathAppend(cmd))
        } else {
            ui.tone(UiTone.SOFT)
        }
    }

    fun erase() {
        val sel = selectedIdx
        selectedIdx = null
        if (sel != null && sel < program.size) {
            edit(Action.PathRemoveAt(sel))
        } else if (program.isNotEmpty()) {
            edit(Action.PathRemoveAt(program.size - 1))
        }
    }

    dd.onDrop = { p, target ->
        val cmd = p.cmd
        if (cmd != null && target != null && target.startsWith("prog:")) {
            val i = target.removePrefix("prog:").toIntOrNull() ?: program.size
            if (i < program.size) edit(Action.PathInsertAt(i, cmd)) else onArrow(cmd)
        }
    }

    fun runAll() {
        if (running || ui.solved) return
        selectedIdx = null
        running = true
        val prog = program
        scope.launch {
            resetWalk()
            val w = Engine.walk(step, prog)
            if (ui.reduceMotion) {
                val last = w.trail.lastOrNull()
                if (last != null) walker = last
                footprints = w.visited
            } else {
                delay(200)
                for ((k, cell) in w.trail.withIndex()) {
                    activeIdx = k
                    walker = cell
                    footprints = footprints + cell
                    ui.tone(UiTone.STEP)
                    delay(450)
                }
            }
            if (w.bump) {
                activeIdx = w.trail.size
                bumped = true
                ui.tone(UiTone.SOFT)
            } else {
                activeIdx = null
            }
            stepPtr = prog.size
            running = false
            ui.check()
        }
    }

    fun stepOnce() {
        if (running || ui.solved || program.isEmpty()) return
        selectedIdx = null
        if (stepPtr >= program.size || bumped) resetWalk()
        val k = stepPtr
        val w = Engine.walk(step, program.take(k + 1))
        activeIdx = k
        if (w.bump) {
            bumped = true
            stepPtr = program.size
            ui.tone(UiTone.SOFT)
            ui.check()
            return
        }
        val last = w.trail.lastOrNull()
        if (last != null) walker = last
        footprints = footprints + w.visited
        ui.tone(UiTone.STEP)
        stepPtr = k + 1
        if (stepPtr >= program.size) ui.check()
    }

    val animSpec = tween<Float>(durationMillis = if (ui.reduceMotion) 0 else 380)
    val wr by animateFloatAsState(targetValue = walker.first.toFloat(), animationSpec = animSpec, label = "walkerRow")
    val wc by animateFloatAsState(targetValue = walker.second.toFloat(), animationSpec = animSpec, label = "walkerCol")

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val rows = step.rows.coerceAtLeast(1)
        val cols = step.cols.coerceAtLeast(1)
        val cell: Dp = minDp(minDp((w * 0.46f) / cols, (h - 8.dp) / rows), 84.dp)
        val perRow = minOf(maxC, 6).coerceAtLeast(1)
        val progCell: Dp = minDp(minDp((w * 0.5f) / (perRow + 0.4f), 60.dp), h * 0.18f)
        val arrowSide: Dp = minDp(56.dp, h * 0.19f)

        DragLayer(
            state = dd,
            ghostSide = arrowSide,
            modifier = Modifier.fillMaxSize(),
            ghost = { p ->
                val c = p.cmd
                if (c != null) {
                    Box(
                        modifier = Modifier.size(arrowSide).clip(CircleShape).background(BarqColors.Action),
                        contentAlignment = Alignment.Center,
                    ) {
                        ArrowGlyph(c, Color.White, Modifier.size(arrowSide * 0.6f))
                    }
                }
            },
        ) {
            Row(modifier = Modifier.fillMaxSize().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                // ---- the grid (screen geometry)
                Box(modifier = Modifier.weight(0.5f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Box(
                            modifier = Modifier
                                .size(cell * cols, cell * rows)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFFEAF2E3))
                                .border(
                                    if (ui.solved) 4.dp else 2.dp,
                                    if (ui.solved) BarqColors.Success else BarqColors.Line,
                                    RoundedCornerShape(14.dp),
                                ),
                        ) {
                            Column {
                                for (r in 0 until rows) {
                                    Row {
                                        for (c in 0 until cols) {
                                            val isWall = Engine.isWall(step, r, c)
                                            val isCheck = step.checkpoints.any { it.r == r && it.c == c }
                                            val isTarget = step.target?.r == r && step.target?.c == c
                                            Box(
                                                modifier = Modifier
                                                    .size(cell)
                                                    .padding(1.dp)
                                                    .background(
                                                        if (isWall) Color(0xFF8C7B6B) else if ((r + c) % 2 == 0) Color(0xFFF7FBF2) else Color(0xFFEFF6E8),
                                                        RoundedCornerShape(6.dp),
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (isWall) Text(text = "🧱", fontSize = (cell.value * 0.42f).sp)
                                                if (Pair(r, c) in footprints && !isTarget && Pair(r, c) != start) {
                                                    Text(text = "👣", fontSize = (cell.value * 0.3f).sp, modifier = Modifier.alpha(0.55f))
                                                }
                                                if (isCheck) {
                                                    Text(
                                                        text = "⭐",
                                                        fontSize = (cell.value * 0.4f).sp,
                                                        modifier = Modifier.alpha(if (Pair(r, c) in footprints) 1f else 0.45f),
                                                    )
                                                }
                                                if (isTarget) {
                                                    val tt = step.targetToken
                                                    if (tt != null) TokenView(tt, cell * 0.85f) else Text(text = "🏁", fontSize = (cell.value * 0.45f).sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            // the walker
                            Box(
                                modifier = Modifier
                                    .absoluteOffset(x = cell * wc, y = cell * wr)
                                    .size(cell)
                                    .then(if (bumped) Modifier.dashedBorder(BarqColors.Mismatch, 3.dp, 12.dp) else Modifier)
                                    .wobble(bumped, ui.reduceMotion),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(text = actor, fontSize = (cell.value * 0.55f).sp)
                                if (ui.solved) Text(text = "✨", fontSize = (cell.value * 0.3f).sp, modifier = Modifier.align(Alignment.TopEnd))
                            }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                // ---- program, palette and buttons
                Column(
                    modifier = Modifier.weight(0.5f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .border(2.dp, BarqColors.Line, RoundedCornerShape(16.dp))
                                .padding(4.dp),
                            horizontalAlignment = Alignment.End,
                        ) {
                            for (chunk in (0 until maxC).toList().chunked(perRow)) {
                                Row {
                                    for (i in chunk.reversed()) {
                                        val cmd = program.getOrNull(i)
                                        val hinted = hint != null && hint.index == i
                                        val isActive = activeIdx == i
                                        val isSel = selectedIdx == i
                                        val shape = RoundedCornerShape(10.dp)
                                        Box(
                                            modifier = Modifier
                                                .size(progCell)
                                                // the whole cell is the touch target (not only inside the gap)
                                                .clickable {
                                                    if (cmd != null && !running && !ui.solved) {
                                                        selectedIdx = if (selectedIdx == i) null else i
                                                        ui.tone(UiTone.TAP)
                                                    }
                                                }
                                                .padding(2.dp)
                                                .hintPulse(hinted, ui.reduceMotion, shape)
                                                .clip(shape)
                                                .background(
                                                    when {
                                                        isActive -> BarqColors.AccentLight
                                                        dd.hover == "prog:$i" -> BarqColors.AccentLight
                                                        cmd != null -> Color(0xFFE3EEF3)
                                                        else -> Color(0xFFF6F3EC)
                                                    },
                                                )
                                                .border(
                                                    if (isSel) 3.dp else 1.dp,
                                                    if (isSel) BarqColors.Action else BarqColors.Line,
                                                    shape,
                                                )
                                                .then(if (isActive && bumped) Modifier.dashedBorder(BarqColors.Mismatch, 2.dp, 10.dp) else Modifier)
                                                .dropTarget(dd, "prog:$i"),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (cmd != null) ArrowGlyph(cmd, BarqColors.Action, Modifier.size(progCell * 0.55f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    // palette arrows (absolute directions; drawn, never mirrored)
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        for (cmd in palette) {
                            val hinted = hint != null && hint.cmd == cmd
                            Box(
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(arrowSide)
                                    .hintPulse(hinted, ui.reduceMotion, CircleShape)
                                    .clip(CircleShape)
                                    .background(BarqColors.Action)
                                    .dragSource(dd, DragPayload(key = "cmd-$cmd", cmd = cmd, source = "palette"), enabled = !running && !ui.solved)
                                    .clickable { onArrow(cmd) },
                                contentAlignment = Alignment.Center,
                            ) {
                                ArrowGlyph(cmd, Color.White, Modifier.size(arrowSide * 0.6f))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .padding(4.dp)
                                .size(arrowSide)
                                .hintPulse(hint != null && hint.kind == "remove", ui.reduceMotion, CircleShape)
                                .clip(CircleShape)
                                .background(BarqColors.Card)
                                .border(2.dp, BarqColors.Line, CircleShape)
                                .clickable { erase() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = "⌫", fontSize = (arrowSide.value * 0.42f).sp, color = BarqColors.Ink)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigButton(
                            text = "شغّل",
                            emoji = "▶️",
                            color = BarqColors.Success,
                            enabled = !running && !ui.solved && program.isNotEmpty(),
                            modifier = Modifier.hintPulse(ui.hint is HintMove.Run, ui.reduceMotion, RoundedCornerShape(20.dp)),
                        ) {
                            runAll()
                        }
                        if (step.stepButton) {
                            BigButton(text = "خطوة", emoji = "👣", color = BarqColors.Info, enabled = !running && !ui.solved && program.isNotEmpty()) {
                                stepOnce()
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}
