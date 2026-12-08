package com.pharmjeed.barq.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pharmjeed.barq.AppModel
import com.pharmjeed.barq.audio.UiTone
import com.pharmjeed.barq.progress.Progress
import com.pharmjeed.barq.ui.BarqBoard
import com.pharmjeed.barq.ui.BarqColors
import com.pharmjeed.barq.ui.BarqFonts
import com.pharmjeed.barq.ui.parseHexColor
import kotlinx.coroutines.delay

/** Consumes taps so nothing below an overlay reacts. */
fun Modifier.blockTouches(): Modifier = this.pointerInput(Unit) { detectTapGestures(onTap = { }) }

/** Board colours / lit pieces / icons in journey order. */
class BoardData(val colors: List<Color>, val lit: List<Boolean>, val icons: List<String>)

fun boardData(model: AppModel, extraLit: String? = null): BoardData {
    val c = model.content
    val order = c?.journeyOrder ?: emptyList()
    val fr = model.progress.fragments
    return BoardData(
        colors = order.map { parseHexColor(c?.journey(it)?.color, BarqColors.Neutral) },
        lit = order.map { Progress.fragmentId(it) in fr || it == extraLit },
        icons = order.map { c?.journey(it)?.icon?.ifBlank { "•" } ?: "•" },
    )
}

/** Short, skippable celebration (1–3 s). */
@Composable
private fun CelebrationFrame(reduceMotion: Boolean, millis: Long, autoClose: Boolean, onDone: () -> Unit, content: @Composable (Float) -> Unit) {
    var finished by remember { mutableStateOf(false) }
    val done by rememberUpdatedState(onDone)
    fun finish() {
        if (!finished) {
            finished = true
            done()
        }
    }
    val pop = remember { Animatable(if (reduceMotion) 1f else 0.6f) }
    LaunchedEffect(Unit) {
        if (!reduceMotion) pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    LaunchedEffect(Unit) {
        if (autoClose) {
            delay(millis)
            finish()
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BarqColors.Night.copy(alpha = 0.82f))
            .clickable { finish() },
        contentAlignment = Alignment.Center,
    ) {
        content(pop.value)
    }
}

@Composable
fun SparkOverlay(model: AppModel, gameId: String, onDone: () -> Unit) {
    val game = model.content?.gameById?.get(gameId)
    LaunchedEffect(Unit) {
        model.ui(UiTone.SPARK)
        model.sayAuto("شرارة جديدة! عادت إلى برق شرارة من نوره.")
    }
    CelebrationFrame(model.settings.reduceMotion, 2800L, !model.demo, onDone) { s ->
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(text = "⚡", fontSize = 96.sp, modifier = Modifier.scale(s))
            Spacer(Modifier.height(8.dp))
            Text(
                text = "شرارة جديدة!",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = BarqFonts.Title,
                color = BarqColors.Spark,
            )
            if (game != null) {
                Text(text = "${game.icon} ${game.title}", fontSize = 22.sp, color = Color.White)
            }
            Spacer(Modifier.height(10.dp))
            Text(text = "👆", fontSize = 22.sp, color = Color.White)
        }
    }
}

@Composable
fun FragmentOverlay(model: AppModel, journeyId: String, onDone: () -> Unit) {
    val journey = model.content?.journey(journeyId)
    val data = boardData(model, extraLit = journeyId)
    LaunchedEffect(Unit) {
        model.ui(UiTone.SPARK)
        model.sayAuto("أضاءت قطعة جديدة من برق! صار نوره أقوى.")
    }
    CelebrationFrame(model.settings.reduceMotion, 3200L, !model.demo, onDone) { s ->
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            BarqBoard(
                colors = data.colors,
                lit = data.lit,
                side = 210.dp,
                reduceMotion = model.settings.reduceMotion,
                icons = data.icons,
                modifier = Modifier.scale(s),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "أضاءت قطعة من برق!",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = BarqFonts.Title,
                color = BarqColors.Spark,
            )
            if (journey != null) Text(text = "${journey.icon} ${journey.title}", fontSize = 20.sp, color = Color.White)
        }
    }
}

/** CI route «spark»: the overlay on its own; it closes back to the map. */
@Composable
fun SparkScreen(model: AppModel, gameId: String) {
    Box(modifier = Modifier.fillMaxSize().background(BarqColors.Surface)) {
        SparkOverlay(model, gameId) { model.pop() }
    }
}

/** CI route «fragment». */
@Composable
fun FragmentScreen(model: AppModel, journeyId: String) {
    Box(modifier = Modifier.fillMaxSize().background(BarqColors.Surface)) {
        FragmentOverlay(model, journeyId) { model.pop() }
    }
}
