package com.pharmjeed.barq.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pharmjeed.barq.AppModel
import com.pharmjeed.barq.Screen
import com.pharmjeed.barq.audio.UiTone
import com.pharmjeed.barq.content.Level
import com.pharmjeed.barq.content.Step
import com.pharmjeed.barq.engine.Action
import com.pharmjeed.barq.engine.Engine
import com.pharmjeed.barq.engine.HintAdvisor
import com.pharmjeed.barq.engine.HintMove
import com.pharmjeed.barq.engine.InvalidAction
import com.pharmjeed.barq.engine.StepState
import com.pharmjeed.barq.progress.Grants
import com.pharmjeed.barq.ui.BarqColors
import com.pharmjeed.barq.ui.BarqGlow
import com.pharmjeed.barq.ui.BigButton
import com.pharmjeed.barq.ui.CardShape
import com.pharmjeed.barq.ui.CharacterImage
import com.pharmjeed.barq.ui.RoundButton
import com.pharmjeed.barq.ui.SoftButton
import com.pharmjeed.barq.ui.SpeechBubble
import com.pharmjeed.barq.ui.StepDots
import com.pharmjeed.barq.ui.TokenView
import com.pharmjeed.barq.ui.TopBar
import com.pharmjeed.barq.ui.parseHexColor
import com.pharmjeed.barq.ui.steps.LegendCard
import com.pharmjeed.barq.ui.steps.StepUi
import com.pharmjeed.barq.ui.steps.StepView
import com.pharmjeed.barq.ui.tint
import com.pharmjeed.barq.util.ar
import kotlinx.coroutines.delay

enum class LevelPhase { PLAY, SUCCESS, SPARK, FRAGMENT }

/** Plays one level: steps in order, hints, prediction comparison, completion (saved before any celebration). */
class LevelController(val level: Level, private val model: AppModel, showSuccess: Boolean) {
    var stepIndex by mutableStateOf(0)
        private set
    var state by mutableStateOf<StepState?>(null)
        private set
    var stepSolved by mutableStateOf(false)
        private set
    var hintPresses by mutableStateOf(0)
        private set
    var hintMove by mutableStateOf<HintMove?>(null)
        private set
    var bubble by mutableStateOf<String?>(null)
        private set
    var bubbleKey by mutableStateOf(0)
        private set
    var dimmed by mutableStateOf(setOf<String>())
        private set
    var phase by mutableStateOf(LevelPhase.PLAY)
    var paused by mutableStateOf(false)
    var grants: Grants = Grants.NONE
        private set
    var predictionText: String? = null
        private set
    var movesUsed: Int? = null
        private set
    var goNext = false

    val step: Step? get() = level.steps.getOrNull(stepIndex)

    init {
        if (level.steps.isNotEmpty()) {
            if (showSuccess) {
                // CI route «success»: the last step in its solved state (its solution replayed), then the panel
                val lastIdx = level.steps.size - 1
                stepIndex = lastIdx
                val s = level.steps[lastIdx]
                state = try {
                    Engine.replay(s).state
                } catch (e: Exception) {
                    safeInitial(s)
                }
                stepSolved = true
                phase = LevelPhase.SUCCESS
            } else {
                state = safeInitial(level.steps[0])
            }
        }
    }

    private fun safeInitial(s: Step): StepState? = try {
        Engine.initial(s)
    } catch (e: Exception) {
        null
    }

    private fun showBubble(text: String?) {
        if (text.isNullOrBlank()) return
        bubble = text
        bubbleKey += 1
    }

    fun clearBubble() {
        bubble = null
    }

    /** sequence with `run` and path are checked when the child runs them; the others on every change. */
    private fun autoCheck(s: Step): Boolean =
        !(s.type == Engine.TYPE_PATH || (s.type == Engine.TYPE_SEQUENCE && s.run != null))

    fun act(a: Action) {
        val s = step ?: return
        val cur = state ?: return
        if (stepSolved || phase != LevelPhase.PLAY) return
        val next = try {
            Engine.apply(s, cur, a)
        } catch (e: InvalidAction) {
            model.ui(UiTone.SOFT)
            return
        }
        state = next
        hintMove = null
        if (s.type == Engine.TYPE_CHOOSE) {
            val solvedNow = Engine.isSolved(s, next)
            if (a is Action.Pick) {
                val o = s.options.firstOrNull { it.id == a.option }
                if (!solvedNow && s.graded) {
                    dimmed = dimmed + a.option
                    val line = o?.reveal ?: "لنجرّب خيارًا آخر."
                    showBubble(line)
                    model.say(line, queue = true)
                } else {
                    val r = o?.reveal
                    if (r != null) {
                        showBubble(r)
                        model.say(r, queue = true)
                    }
                }
            } else if (a is Action.Submit && !solvedNow && s.graded) {
                val line = "ليس بعد. انظر مرة أخرى وغيّر اختيارك."
                showBubble(line)
                model.say(line)
            }
        }
        if (autoCheck(s)) check()
    }

    fun check() {
        val s = step ?: return
        val cur = state ?: return
        if (stepSolved) return
        val explored = !s.graded && s.type == Engine.TYPE_EXPERIMENT &&
            ((cur as? StepState.Experiment)?.tried?.isNotEmpty() == true)
        if (!(Engine.isSolved(s, cur) || explored)) return
        stepSolved = true
        hintMove = null
        model.ui(UiTone.SUCCESS)
        if (s.type == Engine.TYPE_CHOOSE && !s.graded && s.compareWith == "moves") {
            val c = cur as? StepState.Choose
            val id = c?.last ?: c?.selected?.firstOrNull()
            val o = s.options.firstOrNull { it.id == id }
            if (o != null) {
                predictionText = o.token?.label ?: o.say ?: o.id
                model.recordPrediction(level.id, o.id)
            }
        } else if (predictionText != null && movesUsed == null) {
            when (cur) {
                is StepState.Balance -> movesUsed = cur.moves
                is StepState.Path -> movesUsed = cur.program.size
                else -> Unit
            }
        }
    }

    /** After the solved effect was visible: next step, or the level is completed and saved. */
    fun advance() {
        if (!stepSolved || phase != LevelPhase.PLAY) return
        if (stepIndex < level.steps.size - 1) {
            stepIndex += 1
            state = safeInitial(level.steps[stepIndex])
            stepSolved = false
            hintPresses = 0
            hintMove = null
            dimmed = emptySet()
            bubble = null
        } else {
            grants = model.completeLevel(level.id) // atomic save BEFORE the celebration
            phase = LevelPhase.SUCCESS
            model.sayAuto(level.success)
        }
    }

    /** A step whose type this build cannot show: let the child continue. */
    fun skipUnsupported() {
        stepSolved = true
        advance()
    }

    fun hint() {
        val s = step ?: return
        val cur = state ?: return
        if (stepSolved || phase != LevelPhase.PLAY) return
        hintPresses += 1
        model.recordHint(level.id)
        val text = HintAdvisor.textFor(s, hintPresses)
        if (text != null) {
            showBubble(text)
            model.say(text)
            return
        }
        // a right program / order that is only checked when run: the hint points at «شغّل»
        val m = HintAdvisor.move(s, cur, dimmed)
            ?: if (!autoCheck(s) && Engine.isSolved(s, cur)) HintMove.Run else null
        hintMove = m
        if (m is HintMove.Choose) dimmed = dimmed + m.dimOption
        val line = when {
            m is HintMove.Run -> "اضغط «شغّل» لترى ماذا يحدث."
            m != null -> "انظر إلى ما يلمع: هذه حركة تساعدك."
            else -> s.hints.lastOrNull() ?: "جرّب، ثم انظر ماذا يحدث."
        }
        showBubble(line)
        model.say(line)
    }

    fun restart() {
        stepIndex = 0
        state = level.steps.firstOrNull()?.let { safeInitial(it) }
        stepSolved = false
        hintPresses = 0
        hintMove = null
        dimmed = emptySet()
        bubble = null
        predictionText = null
        movesUsed = null
        paused = false
        phase = LevelPhase.PLAY
    }
}

@Composable
fun LevelScreen(model: AppModel, levelId: String, showSuccess: Boolean) {
    val content = model.content ?: return
    val level = content.levelById[levelId]
    if (level == null || level.steps.isEmpty()) {
        MissingScreen(model, "هذا المستوى غير متاح بعد.")
        return
    }
    val game = content.gameOfLevel(levelId)
    val journey = content.journeyOfLevel(levelId)
    val accent = parseHexColor(journey?.color, BarqColors.Accent)
    val ctl = remember(levelId, showSuccess) { LevelController(level, model, showSuccess) }
    val reduce = model.settings.reduceMotion
    val step = ctl.step
    val guide = journey?.guides?.firstOrNull() ?: "barq"

    // speak the instruction (and play the prompt sound) when a step appears
    LaunchedEffect(ctl.stepIndex) {
        if (ctl.phase != LevelPhase.PLAY) {
            model.sayAuto(level.success)
            return@LaunchedEffect
        }
        val s = level.steps[ctl.stepIndex]
        model.sayAuto(s.say)
        val p = s.prompt
        if (p != null) {
            model.sayAuto(p.say, queue = true)
            val snd = p.sound
            if (snd != null) {
                delay(if (model.settings.voiceOn) (s.say.length * 70L).coerceIn(600L, 6000L) else 300L)
                model.playSound(snd, queue = true) // never cuts the end of the spoken instruction
            }
        }
    }
    // keep the solved effect visible, then move on
    LaunchedEffect(ctl.stepSolved, ctl.stepIndex) {
        if (ctl.stepSolved && ctl.phase == LevelPhase.PLAY) {
            delay(if (reduce) 900L else 1700L)
            ctl.advance()
        }
    }
    LaunchedEffect(ctl.bubbleKey) {
        if (ctl.bubble != null) {
            delay(8000L)
            ctl.clearBubble()
        }
    }

    fun leaveAfterCelebrations() {
        val g = ctl.grants
        val gameId = game?.id
        when {
            g.finaleUnlocked -> model.resetTo(Screen.WorldMap, Screen.Finale)
            g.fragment != null -> model.resetTo(Screen.WorldMap)
            g.spark != null && journey != null -> model.resetTo(*model.journeyStack(journey.id).toTypedArray())
            ctl.goNext -> {
                val nextId = model.nextLevelId(level.id)
                if (nextId != null) {
                    model.replaceTop(Screen.LevelS(nextId))
                } else if (gameId != null) {
                    model.popTo(model.gameStack(gameId)) { it is Screen.GameS }
                } else {
                    model.pop()
                }
            }
            gameId != null -> model.popTo(model.gameStack(gameId)) { it is Screen.GameS }
            else -> model.pop()
        }
    }

    fun afterSpark() {
        if (ctl.grants.fragment != null) {
            ctl.phase = LevelPhase.FRAGMENT
        } else {
            leaveAfterCelebrations()
        }
    }

    fun afterSuccess(next: Boolean) {
        ctl.goNext = next
        if (ctl.grants.spark != null) {
            ctl.phase = LevelPhase.SPARK
        } else {
            leaveAfterCelebrations()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ---- top bar: home (pause), guide + instruction, «اسمع», «تلميح», step dots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 76.dp)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundButton(emoji = "🏠", label = "توقّف") { ctl.paused = true }
                Spacer(Modifier.width(6.dp))
                CharacterImage(guide, Modifier.size(56.dp))
                Spacer(Modifier.width(6.dp))
                SpeechBubble(text = step?.say ?: "", modifier = Modifier.weight(1f), fontSize = 17, maxLines = 2)
                Spacer(Modifier.width(6.dp))
                RoundButton(emoji = "🔊", label = "اسمع", description = "أعد سماع السؤال") {
                    val s = ctl.step
                    if (s != null) {
                        model.say(s.say)
                        val p = s.prompt
                        if (p != null) model.say(p.say, queue = true)
                    }
                }
                RoundButton(emoji = "💡", label = "تلميح", highlighted = ctl.hintMove != null) { ctl.hint() }
                StepDots(count = level.steps.size, current = ctl.stepIndex, color = accent)
            }
            // ---- play area (+ scene / legend column)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                    // the play board: a light stage inside the world, so the pieces keep their contrast
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(listOf(tint(accent, 0.97f), tint(accent, 0.80f))),
                        androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                    )
                    .border(4.dp, Color.White, androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                    .padding(8.dp),
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val st = ctl.state
                    if (step != null && st != null) {
                        key(ctl.stepIndex) {
                            StepView(
                                StepUi(
                                    step = step,
                                    state = st,
                                    solved = ctl.stepSolved,
                                    hint = ctl.hintMove,
                                    reduceMotion = reduce,
                                    accent = accent,
                                    dimmed = ctl.dimmed,
                                    act = { ctl.act(it) },
                                    check = { ctl.check() },
                                    say = { model.say(it) },
                                    sound = { model.playSound(it) },
                                    tone = { model.ui(it) },
                                ),
                            )
                        }
                    } else {
                        Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "🧩", fontSize = 48.sp)
                            BigButton(text = "تابع", emoji = "▶️") { ctl.skipUnsupported() }
                        }
                    }
                    val b = ctl.bubble
                    if (b != null && ctl.phase == LevelPhase.PLAY) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 2.dp)
                                .widthIn(max = 520.dp)
                                .clickable { ctl.clearBubble() },
                        ) {
                            SpeechBubble(text = "💡 $b", fontSize = 17, maxLines = 3)
                        }
                    }
                    if (ctl.stepSolved && ctl.phase == LevelPhase.PLAY) {
                        Text(text = "✨", fontSize = 44.sp, modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
                    }
                }
                val scene = step?.scene
                val legend = step?.legend.orEmpty()
                if (scene != null || legend.isNotEmpty()) {
                    Spacer(Modifier.width(6.dp))
                    Column(
                        modifier = Modifier
                            .width(118.dp)
                            .fillMaxHeight()
                            .background(Color.White.copy(alpha = 0.55f), CardShape)
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (scene != null) {
                            val e = scene.emoji
                            if (!e.isNullOrBlank()) Text(text = e, fontSize = 34.sp)
                            val cap = scene.caption
                            if (!cap.isNullOrBlank()) {
                                Text(text = cap, fontSize = 13.sp, color = BarqColors.Ink, textAlign = TextAlign.Center, maxLines = 3)
                            }
                        }
                        if (legend.isNotEmpty()) {
                            LegendCard(pairs = legend.map { Pair(it.left, it.right) }, side = 34.dp)
                        }
                    }
                }
            }
        }

        // ---- overlays
        if (ctl.phase == LevelPhase.SUCCESS) {
            SuccessPanel(
                model = model,
                level = level,
                prediction = ctl.predictionText,
                moves = ctl.movesUsed,
                onNext = { afterSuccess(true) },
                onBack = { afterSuccess(false) },
            )
        }
        if (ctl.phase == LevelPhase.SPARK) {
            val gid = game?.id ?: ""
            SparkOverlay(model, gid) { afterSpark() }
        }
        if (ctl.phase == LevelPhase.FRAGMENT) {
            FragmentOverlay(model, journey?.id ?: "") { leaveAfterCelebrations() }
        }
        if (ctl.paused && ctl.phase == LevelPhase.PLAY) {
            PauseSheet(
                onContinue = { ctl.paused = false },
                onRestart = { ctl.restart() },
                onExit = {
                    ctl.paused = false
                    val gid = game?.id
                    if (gid != null) model.popTo(model.gameStack(gid)) { it is Screen.GameS } else model.pop()
                },
            )
        }
    }
}

@Composable
private fun SuccessPanel(
    model: AppModel,
    level: Level,
    prediction: String?,
    moves: Int?,
    onNext: () -> Unit,
    onBack: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.10f))
            .blockTouches(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            modifier = Modifier
                .padding(10.dp)
                .widthIn(max = 700.dp)
                .background(BarqColors.Card, CardShape)
                .border(3.dp, BarqColors.Success, CardShape)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarqGlow(fragments = model.progress.fragments.size, side = 92.dp, reduceMotion = model.settings.reduceMotion)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = level.success, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = BarqColors.Ink, maxLines = 3)
                if (prediction != null && moves != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "توقعت: $prediction — احتجت: ${moves.ar()} نقلات",
                        fontSize = 17.sp,
                        color = BarqColors.Info,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton(text = "التالي", emoji = "▶️", color = BarqColors.Gold, onClick = onNext)
                SoftButton(text = "رجوع", onClick = onBack)
            }
        }
    }
}

@Composable
private fun PauseSheet(onContinue: () -> Unit, onRestart: () -> Unit, onExit: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BarqColors.Night.copy(alpha = 0.55f))
            .blockTouches(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .background(BarqColors.Card, CardShape)
                .border(2.dp, BarqColors.Line, CardShape)
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = "⏸", fontSize = 34.sp)
            BigButton(text = "متابعة", emoji = "▶️", color = BarqColors.Gold, onClick = onContinue)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton(text = "أعد المحاولة", emoji = "🔄", onClick = onRestart)
                SoftButton(text = "خروج", emoji = "🚪", onClick = onExit)
            }
        }
    }
}

/** Shown when a level or journey is missing from the bundled content. */
@Composable
fun MissingScreen(model: AppModel, message: String) {
    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(title = "", onBack = { model.pop() }, light = true)
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            TokenView(com.pharmjeed.barq.content.Token(id = "x", emoji = "🧩"), 80.dp)
            Text(text = message, fontSize = 20.sp, color = Color.White)
        }
    }
}
