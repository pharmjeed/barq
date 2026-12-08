package com.pharmjeed.barq.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pharmjeed.barq.AppModel
import com.pharmjeed.barq.GateTarget
import com.pharmjeed.barq.Screen
import com.pharmjeed.barq.audio.UiTone
import com.pharmjeed.barq.content.Game
import com.pharmjeed.barq.progress.GameState
import com.pharmjeed.barq.progress.JourneyState
import com.pharmjeed.barq.progress.LevelState
import com.pharmjeed.barq.progress.Progress
import com.pharmjeed.barq.ui.BackButton
import com.pharmjeed.barq.ui.BarqBoard
import com.pharmjeed.barq.ui.BarqColors
import com.pharmjeed.barq.ui.BarqFonts
import com.pharmjeed.barq.ui.BarqGlow
import com.pharmjeed.barq.ui.BigButton
import com.pharmjeed.barq.ui.CardShape
import com.pharmjeed.barq.ui.CharacterImage
import com.pharmjeed.barq.ui.RoundButton
import com.pharmjeed.barq.ui.SoftButton
import com.pharmjeed.barq.ui.SpeechBubble
import com.pharmjeed.barq.ui.TopBar
import com.pharmjeed.barq.ui.minDp
import com.pharmjeed.barq.ui.onColor
import com.pharmjeed.barq.ui.parseHexColor
import com.pharmjeed.barq.ui.ringSweep
import com.pharmjeed.barq.ui.steps.hintPulse
import com.pharmjeed.barq.ui.tint
import com.pharmjeed.barq.util.ar

// ----------------------------------------------------------------------------------------------- map
@Composable
fun MapScreen(model: AppModel) {
    val content = model.content ?: return
    val profile = model.activeProfile
    val reduce = model.settings.reduceMotion
    val data = boardData(model)
    val soundOn = model.settings.voiceOn || model.settings.soundsOn
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFDCEBFA), BarqColors.Surface))),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(64.dp).clip(CircleShape).clickable { model.push(Screen.BarqBoardS) }) {
                BarqBoard(colors = data.colors, lit = data.lit, side = 64.dp, reduceMotion = true)
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ألعاب برق",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = BarqFonts.Title,
                    color = BarqColors.Night,
                )
                if (profile != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CharacterImage(profile.character, Modifier.size(22.dp))
                        Text(text = profile.nickname, fontSize = 15.sp, color = BarqColors.Neutral, maxLines = 1)
                    }
                }
            }
            if (Progress.finaleAvailable(model.catalog, model.progress)) {
                RoundButton(emoji = "🌟", label = "النهاية", highlighted = !model.progress.finaleSeen) { model.push(Screen.Finale) }
            }
            RoundButton(emoji = "👫", label = "الأصدقاء") { model.push(Screen.Friends) }
            RoundButton(emoji = if (soundOn) "🔊" else "🔇", label = "الصوت") { model.toggleSound() }
            ParentGear { model.push(Screen.Gate(GateTarget.PARENT)) }
        }
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val vw = maxWidth
            val vh = maxHeight
            val order = content.journeyOrder
            val n = order.size.coerceAtLeast(1)
            val spacing = 132.dp
            val node = minDp(vh * 0.34f, 84.dp)
            val totalW: Dp = maxOf(vw, spacing * (n - 1) + 170.dp)
            fun cx(i: Int): Dp = totalW - 85.dp - spacing * i
            fun cy(i: Int): Dp = if (i % 2 == 0) vh * 0.36f else vh * 0.64f
            val scroll = rememberScrollState()
            val density = LocalDensity.current
            var scrolled by remember { mutableStateOf(false) }
            val currentIdx = order.indexOfLast { jid ->
                Progress.isJourneyAvailable(model.catalog, model.progress, jid, false)
            }.coerceAtLeast(0)
            LaunchedEffect(scroll.maxValue) {
                if (!scrolled && scroll.maxValue > 0) {
                    val target = with(density) { (cx(currentIdx) - vw / 2).toPx() }.toInt().coerceIn(0, scroll.maxValue)
                    scroll.scrollTo(target)
                    scrolled = true
                }
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(modifier = Modifier.fillMaxSize().horizontalScroll(scroll)) {
                    Box(modifier = Modifier.width(totalW).fillMaxHeight()) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (n > 1) {
                                val p = Path()
                                p.moveTo(cx(0).toPx(), cy(0).toPx())
                                for (i in 1 until n) {
                                    val x0 = cx(i - 1).toPx()
                                    val y0 = cy(i - 1).toPx()
                                    val x1 = cx(i).toPx()
                                    val y1 = cy(i).toPx()
                                    val mx = (x0 + x1) / 2f
                                    p.cubicTo(mx, y0, mx, y1, x1, y1)
                                }
                                drawPath(
                                    p,
                                    color = Color(0xFFD9C29A),
                                    style = Stroke(
                                        width = 10.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(26f, 18f), 0f),
                                    ),
                                )
                            }
                        }
                        for ((i, jid) in order.withIndex()) {
                            val w = node + 44.dp
                            // 6dp above the circle: room for the hint pulse (the node clips its ripple)
                            Box(modifier = Modifier.absoluteOffset(x = cx(i) - w / 2, y = cy(i) - node / 2 - 6.dp)) {
                                JourneyNode(model, jid, node, w, reduce)
                            }
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp, top = 2.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            BigButton(
                text = if (model.progress.completedLevels.isNotEmpty()) "أكمل رحلتك" else "ابدأ رحلتك",
                emoji = "▶️",
                color = BarqColors.Gold,
            ) { model.openContinue() }
        }
    }
}

@Composable
private fun JourneyNode(model: AppModel, jid: String, side: Dp, width: Dp, reduce: Boolean) {
    val content = model.content ?: return
    val journey = content.journey(jid)
    val st = if (journey == null) JourneyState.LOCKED else Progress.journeyState(model.catalog, model.progress, jid, model.settings.exploreMode)
    val color = if (st == JourneyState.LOCKED) BarqColors.Locked else parseHexColor(journey?.color, BarqColors.Accent)
    val current = st == JourneyState.AVAILABLE || st == JourneyState.IN_PROGRESS
    Column(
        modifier = Modifier
            .width(width)
            .clip(RoundedCornerShape(18.dp))
            .clickable {
                if (st == JourneyState.LOCKED) {
                    model.ui(UiTone.SOFT)
                    model.say("هذه الرحلة تُفتح بعد أن تُكمل الرحلة التي قبلها.")
                } else {
                    model.ui(UiTone.TAP)
                    model.push(Screen.JourneyS(jid))
                }
            }
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(side)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hintPulse(current && !reduce, reduce, CircleShape)
                    .clip(CircleShape)
                    .background(color)
                    .border(4.dp, if (current) BarqColors.Gold else Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = journey?.icon?.ifBlank { "❔" } ?: "❔",
                    fontSize = (side.value * 0.42f).sp,
                    modifier = Modifier.alpha(if (st == JourneyState.LOCKED) 0.5f else 1f),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(side * 0.4f)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, BarqColors.Line, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                when (st) {
                    JourneyState.LOCKED -> Text(text = "🔒", fontSize = (side.value * 0.18f).sp)
                    JourneyState.AVAILABLE -> Text(text = "✨", fontSize = (side.value * 0.18f).sp)
                    JourneyState.IN_PROGRESS -> HalfBadge(side * 0.28f)
                    JourneyState.COMPLETED -> Text(text = "⭐", fontSize = (side.value * 0.18f).sp)
                }
            }
        }
        Text(
            text = journey?.title ?: "",
            fontSize = 13.sp,
            fontFamily = BarqFonts.Title,
            color = BarqColors.Night,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HalfBadge(side: Dp) {
    Canvas(modifier = Modifier.size(side)) {
        drawCircle(color = BarqColors.Gold, style = Stroke(width = 3.dp.toPx()))
        drawArc(color = BarqColors.Gold, startAngle = 90f, sweepAngle = 180f, useCenter = true)
    }
}

/** The small gear of the map: a 2-second long press opens the parent gate (a ring fills while holding). */
@Composable
fun ParentGear(onUnlock: () -> Unit) {
    var holding by remember { mutableStateOf(false) }
    val unlock by rememberUpdatedState(onUnlock)
    val progress by animateFloatAsState(
        targetValue = if (holding) 1f else 0f,
        animationSpec = tween(durationMillis = if (holding) 2000 else 150, easing = LinearEasing),
        label = "gearHold",
    )
    Box(
        modifier = Modifier
            .size(56.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    holding = true
                    val released = withTimeoutOrNull(2000L) {
                        waitForUpOrCancellation()
                        true
                    }
                    holding = false
                    if (released == null) unlock()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(color = Color.White.copy(alpha = 0.7f))
            if (progress > 0f) {
                drawArc(
                    color = BarqColors.Accent,
                    startAngle = -90f,
                    sweepAngle = ringSweep(progress),
                    useCenter = false,
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
        Text(text = "⚙️", fontSize = 20.sp, modifier = Modifier.alpha(0.6f))
    }
}

// ----------------------------------------------------------------------------------------------- journey
@Composable
fun JourneyScreen(model: AppModel, journeyId: String) {
    val content = model.content ?: return
    val jf = content.journeyById[journeyId]
    if (jf == null) {
        MissingScreen(model, "هذه الرحلة غير متاحة بعد.")
        return
    }
    val j = jf.journey
    val accent = parseHexColor(j.color, BarqColors.Accent)
    val available = Progress.isJourneyAvailable(model.catalog, model.progress, journeyId, model.settings.exploreMode)
    val sparks = jf.games.count { Progress.sparkId(it.id) in model.progress.sparks }
    LaunchedEffect(journeyId) {
        if (journeyId !in model.progress.storiesSeen) {
            model.sayAuto(j.story)
            model.markStorySeen(journeyId)
        }
    }
    Column(modifier = Modifier.fillMaxSize().background(tint(accent, 0.84f))) {
        TopBar(title = j.title, emoji = j.icon, onBack = { model.pop() }) {
            Text(text = "⚡ ${sparks.ar()} / ${jf.games.size.ar()}", fontSize = 18.sp, color = BarqColors.Ink, fontWeight = FontWeight.Bold)
        }
        Row(modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 10.dp, vertical = 4.dp)) {
            Column(
                modifier = Modifier.weight(0.24f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                for (g in j.guides.take(2)) {
                    CharacterImage(g, Modifier.weight(1f).fillMaxWidth())
                }
                if (j.guides.isEmpty()) CharacterImage("barq", Modifier.weight(1f).fillMaxWidth())
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(0.76f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SpeechBubble(text = j.story, modifier = Modifier.weight(1f), fontSize = 16, maxLines = 4)
                    Spacer(Modifier.width(6.dp))
                    RoundButton(emoji = "🔊", label = "اسمع") { model.say(j.story) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (g in jf.games) {
                        GameTile(model, g, available, accent, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun GameTile(model: AppModel, g: Game, available: Boolean, accent: Color, modifier: Modifier) {
    val st = Progress.gameState(model.catalog, model.progress, g.id)
    val done = g.levels.count { it.id in model.progress.completedLevels }
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(if (available) BarqColors.Card else BarqColors.Locked.copy(alpha = 0.5f))
            .border(
                if (st == GameState.COMPLETED) 3.dp else 2.dp,
                if (st == GameState.COMPLETED) BarqColors.Gold else BarqColors.Line,
                CardShape,
            )
            .clickable {
                if (available) {
                    model.ui(UiTone.TAP)
                    model.push(Screen.GameS(g.id))
                } else {
                    model.ui(UiTone.SOFT)
                }
            }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = g.icon.ifBlank { "🎲" }, fontSize = 34.sp, modifier = Modifier.alpha(if (available) 1f else 0.5f))
        Text(
            text = g.title,
            fontSize = 14.sp,
            fontFamily = BarqFonts.Title,
            color = BarqColors.Night,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(text = if (st == GameState.COMPLETED) "⚡" else if (available) "◌" else "🔒", fontSize = 22.sp, color = BarqColors.Gold)
        Row {
            for (i in 0 until g.levels.size) {
                Box(
                    modifier = Modifier
                        .padding(1.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (i < done) accent else BarqColors.Locked),
                )
            }
        }
    }
}

// ----------------------------------------------------------------------------------------------- game
@Composable
fun GameScreen(model: AppModel, gameId: String) {
    val content = model.content ?: return
    val game = content.gameById[gameId]
    if (game == null) {
        MissingScreen(model, "هذه اللعبة غير متاحة بعد.")
        return
    }
    val journey = content.journeyOfGame(gameId)
    val accent = parseHexColor(journey?.color, BarqColors.Accent)
    val reduce = model.settings.reduceMotion
    LaunchedEffect(gameId) { model.sayAuto(game.title) }
    Column(modifier = Modifier.fillMaxSize().background(tint(accent, 0.84f))) {
        TopBar(title = game.title, emoji = game.icon, onBack = { model.pop() }) {
            RoundButton(emoji = "🔊", label = "اسمع") { model.say(game.title) }
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                for (lv in game.levels) {
                    val st = model.levelState(lv.id)
                    val bg = when (st) {
                        LevelState.LOCKED -> BarqColors.Locked
                        LevelState.AVAILABLE -> accent
                        LevelState.COMPLETED -> BarqColors.Gold
                    }
                    Column(
                        modifier = Modifier
                            .width(112.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                if (st == LevelState.LOCKED) {
                                    model.ui(UiTone.SOFT)
                                    model.say("أكمل المرحلة التي قبلها أولًا.")
                                } else {
                                    model.ui(UiTone.TAP)
                                    model.push(Screen.LevelS(lv.id))
                                }
                            }
                            // room for the hint pulse (up to 1.12×) inside the clipped card
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(modifier = Modifier.size(86.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .hintPulse(st == LevelState.AVAILABLE && !reduce, reduce, CircleShape)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .border(4.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(text = lv.number.ar(), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = onColor(bg))
                            }
                            val badge = when (st) {
                                LevelState.LOCKED -> "🔒"
                                LevelState.AVAILABLE -> ""
                                LevelState.COMPLETED -> "⭐"
                            }
                            if (badge.isNotEmpty()) {
                                Text(text = badge, fontSize = 20.sp, modifier = Modifier.align(Alignment.TopEnd))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = lv.title,
                            fontSize = 14.sp,
                            color = BarqColors.Ink,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------------------------- board
@Composable
fun BoardScreen(model: AppModel) {
    val data = boardData(model)
    val count = data.lit.count { it }
    Column(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(BarqColors.Night, Color(0xFF34507A))))) {
        Row(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            BackButton { model.pop() }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "لوحة برق",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = BarqFonts.Title,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            Text(text = "${count.ar()} / ${data.lit.size.ar()}", fontSize = 22.sp, color = BarqColors.Spark, fontWeight = FontWeight.Bold)
        }
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val side = minDp(maxHeight - 12.dp, minDp(maxWidth, 360.dp))
            BarqBoard(colors = data.colors, lit = data.lit, side = side, reduceMotion = model.settings.reduceMotion, icons = data.icons)
        }
    }
}

// ----------------------------------------------------------------------------------------------- friends
@Composable
fun FriendsScreen(model: AppModel) {
    val content = model.content ?: return
    var selected by remember { mutableStateOf<String?>(null) }
    val chars = content.index.characters
    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(title = "الأصدقاء", emoji = "👫", onBack = { model.pop() })
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 10.dp)) {
            val perRow = 5
            val rows = ((chars.size + perRow - 1) / perRow).coerceAtLeast(1)
            // per row: the card padding, the name line and the spacer; 76dp stay free for the two-line bubble
            val side = minDp((maxHeight - 76.dp) / rows - 40.dp, (maxWidth / perRow) - 16.dp).coerceAtLeast(40.dp)
            Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                for (chunk in chars.chunked(perRow)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (c in chunk) {
                            val isSel = selected == c.id
                            Column(
                                modifier = Modifier
                                    .clip(CardShape)
                                    .background(if (isSel) BarqColors.AccentLight else Color.White)
                                    .border(2.dp, if (isSel) parseHexColor(c.color) else BarqColors.Line, CardShape)
                                    .clickable {
                                        selected = c.id
                                        model.say("${c.name}. ${c.role}. ${c.about}")
                                    }
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                CharacterImage(c.id, Modifier.size(side))
                                Text(text = c.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BarqColors.Ink)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                val sel = chars.firstOrNull { it.id == selected }
                if (sel != null) {
                    SpeechBubble(text = "${sel.name}: ${sel.role}. ${sel.about}", fontSize = 15, maxLines = 2)
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------------------------- goodbye
@Composable
fun GoodbyeScreen(model: AppModel) {
    val reduce = model.settings.reduceMotion
    LaunchedEffect(Unit) {
        model.flush()
        model.sayAuto("انتهى وقت اللعب لليوم. حفظنا كل ما فعلته. أراك غدًا!")
    }
    val wave = if (reduce) {
        0f
    } else {
        val t = rememberInfiniteTransition(label = "wave")
        val a by t.animateFloat(
            initialValue = -10f,
            targetValue = 10f,
            animationSpec = infiniteRepeatable(animation = tween(700), repeatMode = RepeatMode.Reverse),
            label = "waveAngle",
        )
        a
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BarqColors.Night, Color(0xFF3B5A86)))),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(modifier = Modifier.graphicsLayer { rotationZ = wave }) {
                BarqGlow(fragments = model.progress.fragments.size, side = 170.dp, reduceMotion = reduce)
            }
            Text(text = "👋", fontSize = 40.sp)
            Text(
                text = "انتهى وقت اللعب لليوم",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = BarqFonts.Title,
                color = Color.White,
            )
            Text(text = "حفظنا كل ما فعلته. نلتقي غدًا!", fontSize = 20.sp, color = BarqColors.Cream)
        }
        SoftButton(
            text = "للكبار",
            emoji = "🔐",
            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
        ) {
            model.push(Screen.Gate(GateTarget.EXTEND))
        }
    }
}
