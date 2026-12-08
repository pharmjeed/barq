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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pharmjeed.barq.audio.UiTone
import com.pharmjeed.barq.content.Option
import com.pharmjeed.barq.content.Token
import com.pharmjeed.barq.engine.Action
import com.pharmjeed.barq.engine.StepState
import com.pharmjeed.barq.ui.BarqColors
import com.pharmjeed.barq.ui.BigButton
import com.pharmjeed.barq.ui.DragDropState
import com.pharmjeed.barq.ui.DragLayer
import com.pharmjeed.barq.ui.DragPayload
import com.pharmjeed.barq.ui.RoundButton
import com.pharmjeed.barq.ui.SpeechBubble
import com.pharmjeed.barq.ui.TokenView
import com.pharmjeed.barq.ui.dragSource
import com.pharmjeed.barq.ui.dropTarget
import com.pharmjeed.barq.ui.minDp

/**
 * §2.5 choose: pick an answer. Listening steps (a prompt sound or option sounds): tapping a card plays it and the
 * check mark under it picks it. Otherwise tapping a card speaks and picks it. Multi: toggle then «تحقق».
 * An option can also be dragged onto the answer area.
 */
@Composable
fun ChooseView(ui: StepUi) {
    val step = ui.step
    val st = ui.state as? StepState.Choose ?: return
    val dd = remember { DragDropState() }
    val prompt = step.prompt
    val listening = prompt?.sound != null || step.options.any { it.sound != null }

    fun hear(o: Option) {
        val snd = o.sound
        if (snd != null) ui.sound(snd) else ui.say(o.say ?: o.token?.say)
    }

    fun choose(o: Option) {
        if (ui.solved) return
        if (step.multi) ui.act(Action.Toggle(o.id)) else ui.act(Action.Pick(o.id))
        ui.tone(UiTone.TAP)
    }

    dd.onDrop = { p, target ->
        if (target == "answer") {
            val o = step.options.firstOrNull { it.id == p.key }
            if (o != null) choose(o)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val h = maxHeight
        val w = maxWidth
        val count = step.options.size.coerceAtLeast(1)
        // what the column needs besides the options: the prompt row, the ✓ buttons (listening), «تحقّق» (multi)
        val reserved = 96.dp + (if (listening) 62.dp else 0.dp) + (if (step.multi) 62.dp else 0.dp)
        val optionSide: Dp = minDp(
            minDp(minDp(h * 0.36f, h - 12.dp - reserved), (w - 40.dp) / (count + 0.6f)),
            120.dp,
        ).coerceAtLeast(56.dp)
        DragLayer(
            state = dd,
            ghostSide = optionSide * 0.8f,
            modifier = Modifier.fillMaxSize(),
            ghost = { p -> p.token?.let { TokenView(it, optionSide * 0.8f) } },
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                // prompt: tokens, its sentence, «أعد سماع السؤال»; it is also the drop area for an answer
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (dd.hover == "answer") BarqColors.Spark else Color.White.copy(alpha = 0.5f))
                        .dropTarget(dd, "answer")
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (prompt != null) {
                        for (t in prompt.tokens) {
                            Box(modifier = Modifier.padding(3.dp).clickable { ui.say(t.say) }) {
                                TokenView(t, minDp(h * 0.2f, 64.dp))
                            }
                        }
                        val ps = prompt.say
                        if (!ps.isNullOrBlank()) {
                            Spacer(Modifier.width(8.dp))
                            SpeechBubble(text = ps, modifier = Modifier.widthIn(max = 360.dp), fontSize = 17, maxLines = 3)
                        }
                        if (prompt.sound != null || !ps.isNullOrBlank()) {
                            Spacer(Modifier.width(8.dp))
                            RoundButton(emoji = "👂", label = "أعد سماع السؤال", side = 48.dp, labelColor = BarqColors.Ink) {
                                if (prompt.sound != null) ui.sound(prompt.sound) else ui.say(ps)
                            }
                        }
                    }
                    if (prompt == null || (prompt.tokens.isEmpty() && prompt.say.isNullOrBlank() && prompt.sound == null)) {
                        Text(text = "❔", fontSize = 30.sp)
                    }
                }
                // options (right to left)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    for (o in step.options) {
                        val isSelected = o.id in st.selected
                        val isDimmed = o.id in ui.dimmed
                        val isRight = ui.solved && isSelected
                        val shape = RoundedCornerShape(20.dp)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(optionSide)
                                    .alpha(if (isDimmed && !isSelected) 0.4f else 1f)
                                    .clip(shape)
                                    .background(if (isSelected) BarqColors.AccentLight else Color.White)
                                    .border(
                                        if (isSelected || isRight) 4.dp else 2.dp,
                                        when {
                                            isRight -> BarqColors.Success
                                            isSelected -> BarqColors.Action
                                            else -> BarqColors.Line
                                        },
                                        shape,
                                    )
                                    .dragSource(dd, DragPayload(key = o.id, token = o.token ?: Token(id = o.id, label = o.say?.take(3)), source = "options"), enabled = !ui.solved)
                                    .clickable {
                                        hear(o)
                                        if (!listening) choose(o)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                val t = o.token
                                if (t != null) {
                                    TokenView(t, optionSide * 0.8f)
                                } else {
                                    Text(text = o.say ?: o.id, fontSize = 18.sp, color = BarqColors.Ink)
                                }
                            }
                            if (listening) {
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) BarqColors.Success else BarqColors.Card)
                                        .border(2.dp, if (isSelected) BarqColors.Success else BarqColors.Line, CircleShape)
                                        .clickable { choose(o) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(text = "✓", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = if (isSelected) Color.White else BarqColors.Success)
                                }
                            }
                        }
                    }
                }
                if (step.multi) {
                    BigButton(
                        text = "تحقّق",
                        emoji = "✅",
                        color = BarqColors.Gold,
                        enabled = !ui.solved && st.selected.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(0.3f),
                    ) {
                        ui.act(Action.Submit)
                    }
                }
            }
        }
    }
}
