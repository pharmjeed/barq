package com.pharmjeed.barq.ui.steps

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pharmjeed.barq.audio.UiTone
import com.pharmjeed.barq.content.Sound
import com.pharmjeed.barq.content.Step
import com.pharmjeed.barq.content.Token
import com.pharmjeed.barq.engine.Action
import com.pharmjeed.barq.engine.HintMove
import com.pharmjeed.barq.engine.StepState
import com.pharmjeed.barq.ui.ArrowGlyph
import com.pharmjeed.barq.ui.BarqColors
import com.pharmjeed.barq.ui.TokenView

/** Everything a step view needs; the LevelController owns the state and applies the actions. */
class StepUi(
    val step: Step,
    val state: StepState,
    val solved: Boolean,
    val hint: HintMove?,
    val reduceMotion: Boolean,
    val accent: Color,
    val dimmed: Set<String>,
    val act: (Action) -> Unit,
    val check: () -> Unit,
    val say: (String?) -> Unit,
    val sound: (Sound?) -> Unit,
    val tone: (UiTone) -> Unit,
)

/** The step view of [ui.step]'s type. */
@Composable
fun StepView(ui: StepUi) {
    when (ui.state) {
        is StepState.Balance -> BalanceView(ui)
        is StepState.Place -> PlaceView(ui)
        is StepState.Sequence -> SequenceView(ui)
        is StepState.Path -> PathView(ui)
        is StepState.Choose -> ChooseView(ui)
        is StepState.Tap -> TapView(ui)
        is StepState.Experiment -> ExperimentView(ui)
    }
}

/** Hint highlight: a gold border that gently pulses (no pulse with reduce motion). */
fun Modifier.hintPulse(active: Boolean, reduceMotion: Boolean, shape: Shape = RoundedCornerShape(16.dp)): Modifier =
    if (!active) {
        this
    } else {
        this.then(
            composed {
                val t = rememberInfiniteTransition(label = "hint")
                val anim = t.animateFloat(
                    initialValue = 1f,
                    targetValue = 1.12f,
                    animationSpec = infiniteRepeatable(animation = tween(520), repeatMode = RepeatMode.Reverse),
                    label = "hintScale",
                )
                Modifier
                    .graphicsLayer {
                        val v = if (reduceMotion) 1f else anim.value
                        scaleX = v
                        scaleY = v
                    }
                    .border(3.dp, BarqColors.Gold, shape)
            },
        )
    }

/** «the child sees the effect»: a small wobble (no wobble with reduce motion). */
fun Modifier.wobble(active: Boolean, reduceMotion: Boolean): Modifier =
    if (!active || reduceMotion) {
        this
    } else {
        this.then(
            composed {
                val t = rememberInfiniteTransition(label = "wobble")
                val anim = t.animateFloat(
                    initialValue = -6f,
                    targetValue = 6f,
                    animationSpec = infiniteRepeatable(animation = tween(260), repeatMode = RepeatMode.Reverse),
                    label = "wobbleAngle",
                )
                Modifier.graphicsLayer { rotationZ = anim.value }
            },
        )
    }

/** Selection ring for tap-tap. */
fun Modifier.selectedRing(selected: Boolean, color: Color = BarqColors.Action, shape: Shape = RoundedCornerShape(16.dp)): Modifier =
    if (selected) this.border(3.dp, color, shape) else this

/** The legend card (e.g. symbol → colour key). */
@Composable
fun LegendCard(pairs: List<Pair<Token?, Token?>>, side: Dp) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = "🔑", fontSize = 18.sp)
        for ((l, r) in pairs) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (l != null) TokenView(l, side)
                Spacer(Modifier.width(2.dp))
                ArrowGlyph(dir = "left", color = BarqColors.Neutral, modifier = Modifier.width(18.dp).height(16.dp))
                Spacer(Modifier.width(2.dp))
                if (r != null) TokenView(r, side)
            }
        }
    }
}

/** A small text under a token or on a card. */
@Composable
fun SmallLabel(text: String, modifier: Modifier = Modifier, color: Color = BarqColors.Ink) {
    Text(
        text = text,
        fontSize = 13.sp,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 2,
        modifier = modifier.padding(horizontal = 2.dp),
    )
}
