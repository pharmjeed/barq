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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pharmjeed.barq.audio.UiTone
import com.pharmjeed.barq.content.Slot
import com.pharmjeed.barq.content.Token
import com.pharmjeed.barq.engine.Action
import com.pharmjeed.barq.engine.Engine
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
import com.pharmjeed.barq.ui.parseHexColor
import com.pharmjeed.barq.ui.tint

/** Dashed rounded border (slots, mismatches). */
fun Modifier.dashedBorder(color: Color, width: Dp = 3.dp, radius: Dp = 14.dp): Modifier = this.drawWithContent {
    drawContent()
    val stroke = width.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2f, stroke / 2f),
        size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)),
    )
}

/**
 * §2.2 place: tokens into slots. `grid` draws rows × cols in screen geometry (column 0 at the left);
 * `bins` draws the slots as containers side by side, right to left. Drag, or tap a token then a slot.
 */
@Composable
fun PlaceView(ui: StepUi) {
    val step = ui.step
    val st = ui.state as? StepState.Place ?: return
    val dd = remember { DragDropState() }
    var selected by remember { mutableStateOf<String?>(null) }
    val toks = remember(step) { Engine.placeTokens(step) }
    val fixed = remember(step) { Engine.placeFixedIds(step) }
    val placed: Set<String> = st.slots.values.flatten().toSet()
    val trayTokens = step.tray.filter { it.id !in placed }
    val hint = ui.hint as? HintMove.Place

    fun moveTo(tokenId: String, slotId: String?) {
        if (tokenId in fixed || ui.solved) {
            ui.tone(UiTone.SOFT)
            return
        }
        ui.act(Action.PlaceToken(tokenId, slotId))
        ui.tone(UiTone.PLACE)
    }

    fun tapToken(id: String) {
        if (ui.solved) return
        if (id in fixed) {
            ui.say(toks[id]?.say)
            return
        }
        ui.say(toks[id]?.say)
        selected = if (selected == id) null else id
        ui.tone(UiTone.TAP)
    }

    fun tapSlot(slotId: String) {
        val sel = selected
        if (sel != null) {
            selected = null
            moveTo(sel, slotId)
        } else {
            val inSlot = st.slots[slotId].orEmpty().lastOrNull { it !in fixed }
            if (inSlot != null) tapToken(inSlot)
        }
    }

    fun tapTray() {
        val sel = selected
        if (sel != null && sel in placed) {
            selected = null
            moveTo(sel, null)
        }
    }

    dd.onDrop = { p, target ->
        selected = null
        if (target == "tray") {
            if (p.source != "tray") moveTo(p.key, null)
        } else if (target != null && target.startsWith("slot:")) {
            moveTo(p.key, target.removePrefix("slot:"))
        }
    }

    val isBins = step.layout == "bins"

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val board = step.board
        val rows = (board?.rows ?: 0).coerceAtLeast((step.slots.maxOfOrNull { it.r } ?: 0) + 1)
        val cols = (board?.cols ?: 0).coerceAtLeast((step.slots.maxOfOrNull { it.c } ?: 0) + 1)
        val cell: Dp = if (isBins) 0.dp else minDp(minDp((w * 0.58f) / cols, (h - 8.dp) / rows), 96.dp)
        val tokenSide: Dp = if (isBins) minDp(h * 0.2f, 64.dp) else minDp(cell * 0.82f, 72.dp)
        val traySide: Dp = if (isBins) minDp(h * 0.24f, 70.dp) else minDp(minDp(cell * 0.9f, 76.dp), (w * 0.38f) / 3.4f)

        @Composable
        fun TokenChip(t: Token, side: Dp, source: String, inSlot: String?) {
            val movable = t.id !in fixed && !ui.solved
            val mismatched = inSlot != null && Engine.isMismatched(step, inSlot, t.id)
            Box(
                modifier = Modifier
                    .padding(2.dp)
                    .hintPulse(hint?.tokenId == t.id, ui.reduceMotion)
                    .wobble(mismatched, ui.reduceMotion)
                    .selectedRing(selected == t.id)
                    .then(if (mismatched) Modifier.dashedBorder(BarqColors.Mismatch) else Modifier)
                    .dragSource(dd, DragPayload(key = t.id, token = t, source = source), enabled = movable)
                    .clickable { if (inSlot != null && selected != null && selected != t.id) tapSlot(inSlot) else tapToken(t.id) },
                contentAlignment = Alignment.Center,
            ) {
                TokenView(t, side)
                if (t.id in fixed) {
                    Text(text = "📌", fontSize = 12.sp, modifier = Modifier.align(Alignment.TopEnd))
                }
            }
        }

        @Composable
        fun TrayArea(modifier: Modifier, perRow: Int) {
            // the hint «take this one back»: a gold tray border (the tray is too big to pulse)
            val trayHinted = hint != null && hint.slotId == null && hint.tokenId in placed
            Box(
                modifier = modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.55f))
                    .border(
                        if (trayHinted) 4.dp else 2.dp,
                        when {
                            dd.hover == "tray" -> BarqColors.Action
                            trayHinted -> BarqColors.Gold
                            else -> BarqColors.Line
                        },
                        RoundedCornerShape(20.dp),
                    )
                    .dropTarget(dd, "tray")
                    .clickable { tapTray() }
                    .padding(6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    for (chunk in trayTokens.chunked(perRow.coerceAtLeast(1))) {
                        Row(horizontalArrangement = Arrangement.Center) {
                            for (t in chunk) TokenChip(t, traySide, "tray", null)
                        }
                    }
                }
            }
        }

        DragLayer(
            state = dd,
            ghostSide = traySide,
            modifier = Modifier.fillMaxSize(),
            ghost = { p -> p.token?.let { TokenView(it, traySide) } },
        ) {
            if (isBins) {
                Column(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        for (slot in step.slots) {
                            BinView(
                                slot = slot,
                                tokens = st.slots[slot.id].orEmpty().mapNotNull { toks[it] },
                                tokenSide = tokenSide,
                                hinted = hint?.slotId == slot.id,
                                hover = dd.hover == "slot:${slot.id}",
                                solved = ui.solved,
                                reduceMotion = ui.reduceMotion,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .dropTarget(dd, "slot:${slot.id}")
                                    .clickable { tapSlot(slot.id) },
                                chip = { t -> TokenChip(t, tokenSide, "slot", slot.id) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TrayArea(Modifier.fillMaxWidth().height(minDp(traySide * 1.25f + 16.dp, h * 0.42f)), perRow = 10)
                }
            } else {
                Row(modifier = Modifier.fillMaxSize().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    // the board keeps screen geometry: row 0 at the top, column 0 at the left
                    Box(modifier = Modifier.weight(0.6f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            GridBoard(
                                rows = rows,
                                cols = cols,
                                cell = cell,
                                ui = ui,
                                slotTokens = { slotId -> st.slots[slotId].orEmpty().mapNotNull { toks[it] } },
                                hintSlot = hint?.slotId,
                                hover = dd.hover,
                                dd = dd,
                                onSlotTap = { tapSlot(it) },
                                chip = { t, slotId, side -> TokenChip(t, side, "slot", slotId) },
                                tokenSide = tokenSide,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    TrayArea(Modifier.weight(0.4f).fillMaxHeight(), perRow = 3)
                }
            }
        }
    }
}

@Composable
private fun BinView(
    slot: Slot,
    tokens: List<Token>,
    tokenSide: Dp,
    hinted: Boolean,
    hover: Boolean,
    solved: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier,
    chip: @Composable (Token) -> Unit,
) {
    val base = parseHexColor(slot.color, BarqColors.AccentLight)
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .hintPulse(hinted, reduceMotion, shape)
            .clip(shape)
            .background(tint(base, 0.72f))
            .border(
                if (hover || solved) 4.dp else 2.dp,
                when {
                    solved -> BarqColors.Success
                    hover -> BarqColors.Action
                    else -> base
                },
                shape,
            )
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val label = slot.label
        if (!label.isNullOrBlank()) SmallLabel(label)
        val perRow = 4
        for (chunk in tokens.chunked(perRow)) {
            Row(horizontalArrangement = Arrangement.Center) {
                for (t in chunk) chip(t)
            }
        }
    }
}

@Composable
private fun GridBoard(
    rows: Int,
    cols: Int,
    cell: Dp,
    ui: StepUi,
    slotTokens: (String) -> List<Token>,
    hintSlot: String?,
    hover: String?,
    dd: DragDropState,
    onSlotTap: (String) -> Unit,
    chip: @Composable (Token, String, Dp) -> Unit,
    tokenSide: Dp,
) {
    val step = ui.step
    val board = step.board
    val axis = board?.axis ?: "none"
    Box(
        modifier = Modifier
            .size(cell * cols, cell * rows)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .border(if (ui.solved) 4.dp else 2.dp, if (ui.solved) BarqColors.Success else BarqColors.Line, RoundedCornerShape(14.dp))
            .drawWithContent {
                drawContent()
                val dash = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f)
                if (axis == "vertical") {
                    drawLine(BarqColors.Info, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), strokeWidth = 4.dp.toPx(), pathEffect = dash)
                } else if (axis == "horizontal") {
                    drawLine(BarqColors.Info, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 4.dp.toPx(), pathEffect = dash)
                }
            },
    ) {
        Column {
            for (r in 0 until rows) {
                Row {
                    for (c in 0 until cols) {
                        val deco = board?.cells?.firstOrNull { it.r == r && it.c == c }
                        val slot = step.slots.firstOrNull { it.r == r && it.c == c }
                        val bg = parseHexColor(deco?.color, Color(0xFFF7F1E3))
                        Box(
                            modifier = Modifier
                                .size(cell)
                                .padding(1.dp)
                                .background(bg, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            val decoToken = deco?.token
                            if (decoToken != null && slot == null) {
                                Box(modifier = Modifier.clickable { ui.say(decoToken.say) }) {
                                    TokenView(decoToken, cell * 0.86f)
                                }
                            }
                            if (slot != null) {
                                val inSlot = slotTokens(slot.id)
                                val slotColor = parseHexColor(slot.color, BarqColors.Ink)
                                Box(
                                    modifier = Modifier
                                        .size(cell - 4.dp)
                                        .hintPulse(hintSlot == slot.id, ui.reduceMotion, RoundedCornerShape(12.dp))
                                        .background(
                                            if (hover == "slot:${slot.id}") BarqColors.AccentLight else Color.White.copy(alpha = 0.6f),
                                            RoundedCornerShape(12.dp),
                                        )
                                        .dashedBorder(slotColor.copy(alpha = 0.7f), 2.dp, 12.dp)
                                        .dropTarget(dd, "slot:${slot.id}")
                                        .clickable { onSlotTap(slot.id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (decoToken != null && inSlot.isEmpty()) {
                                        Box(modifier = Modifier.size(cell * 0.6f).background(Color.Transparent)) {
                                            TokenView(decoToken, cell * 0.6f, dimmed = true)
                                        }
                                    }
                                    if (inSlot.size == 1) {
                                        chip(inSlot[0], slot.id, tokenSide)
                                    } else if (inSlot.size > 1) {
                                        val small = tokenSide / 2
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            for (chunk in inSlot.chunked(2)) {
                                                Row { for (t in chunk) chip(t, slot.id, small) }
                                            }
                                        }
                                    }
                                    val label = slot.label
                                    if (!label.isNullOrBlank() && inSlot.isEmpty() && decoToken == null) SmallLabel(label)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
