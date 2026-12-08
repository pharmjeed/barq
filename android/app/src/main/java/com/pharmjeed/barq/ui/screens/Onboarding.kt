package com.pharmjeed.barq.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pharmjeed.barq.AppModel
import com.pharmjeed.barq.GateTarget
import com.pharmjeed.barq.RestoreKind
import com.pharmjeed.barq.Screen
import com.pharmjeed.barq.audio.UiTone
import com.pharmjeed.barq.content.CharacterInfo
import com.pharmjeed.barq.content.StoryLine
import com.pharmjeed.barq.progress.Progress
import com.pharmjeed.barq.ui.BarqColors
import com.pharmjeed.barq.ui.BarqFonts
import com.pharmjeed.barq.ui.BarqGlow
import com.pharmjeed.barq.ui.BigButton
import com.pharmjeed.barq.ui.CardShape
import com.pharmjeed.barq.ui.CharacterImage
import com.pharmjeed.barq.ui.RoundButton
import com.pharmjeed.barq.ui.SoftButton
import com.pharmjeed.barq.ui.SpeechBubble
import com.pharmjeed.barq.ui.StepDots
import com.pharmjeed.barq.ui.TopBar
import com.pharmjeed.barq.ui.minDp
import com.pharmjeed.barq.ui.parseHexColor
import com.pharmjeed.barq.util.arabicDigits
import kotlin.random.Random

private val NightGradient = listOf(BarqColors.Night, Color(0xFF3B5A86))

// ----------------------------------------------------------------------------------------------- splash
@Composable
fun SplashScreen(model: AppModel) {
    Box(
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(NightGradient)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BarqGlow(fragments = 14, side = 190.dp, reduceMotion = model.settings.reduceMotion)
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(com.pharmjeed.barq.R.drawable.ic_barq_symbol),
                    contentDescription = null,
                    modifier = Modifier.size(52.dp),
                )
                Text(
                    text = "ألعاب برق",
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = BarqFonts.Title,
                    color = Color.White,
                )
            }
            if (model.bootFailed) {
                Text(
                    text = "تعذّر تحميل محتوى اللعبة. أعيدوا تثبيت التطبيق.",
                    fontSize = 18.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
            } else {
                Text(text = "عباقرة بحجم أصغر", fontSize = 22.sp, color = BarqColors.Cream)
            }
        }
    }
}

// ----------------------------------------------------------------------------------------------- parent intro
@Composable
fun ParentIntroScreen(model: AppModel) {
    val points = listOf(
        "🧒" to "برق مغامرة تعلّم للأطفال من خمس سنوات: يلاحظ الطفل ويتوقع ويجرّب ويصلح.",
        "📱" to "كل شيء يُحفظ على هذا الجهاز فقط. لا إنترنت ولا إعلانات ولا جمع بيانات.",
        "⏱️" to "وقت اللعب اليومي محدود (عشرون دقيقة افتراضيًا) ويمكن تغييره من منطقة الكبار.",
        "⚙️" to "منطقة الكبار: اضغطوا مطولًا ثانيتين على الترس الصغير في الخريطة، ثم أجيبوا عن سؤال جمع.",
        "📝" to "المحتوى الحالي مسودة: المراحل مقترحات بانتظار موافقة المؤلف.",
    )
    Row(modifier = Modifier.fillMaxSize().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = Modifier.weight(0.3f).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BarqGlow(fragments = 5, side = 150.dp, reduceMotion = model.settings.reduceMotion)
            Text(
                text = "ألعاب برق",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = BarqFonts.Title,
                color = BarqColors.Night,
            )
            Text(text = "عباقرة بحجم أصغر", fontSize = 16.sp, color = BarqColors.Violet, textAlign = TextAlign.Center)
            Text(
                text = "جرّب فكرتك مع برق",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = BarqColors.GoldDeep,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(0.7f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "أهلًا بكم، هذه الصفحة للكبار",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = BarqFonts.Title,
                color = BarqColors.Night,
            )
            for ((emoji, text) in points) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = emoji, fontSize = 24.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(text = text, fontSize = 17.sp, color = BarqColors.Ink, lineHeight = 24.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            BigButton(text = "ابدؤوا الإعداد", emoji = "🔐") { model.push(Screen.Gate(GateTarget.FIRST_RUN)) }
        }
    }
}

// ----------------------------------------------------------------------------------------------- parent gate
private fun gateQuestion(fixed: Boolean): Pair<Int, Int> =
    if (fixed) Pair(27, 14) else Pair(Random.nextInt(10, 60), Random.nextInt(10, 40))

/** «للكبار: اكتب ناتج ٢٧ + ١٤» — random two-digit addends, an on-screen pad; a wrong answer picks a new question. */
@Composable
fun GateScreen(model: AppModel, target: GateTarget) {
    var question by remember { mutableStateOf(gateQuestion(model.demo)) }
    var entry by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    fun submit() {
        val v = entry.toIntOrNull()
        if (v != null && v == question.first + question.second) {
            model.onGatePassed(target)
        } else {
            model.ui(UiTone.SOFT)
            wrong = true
            entry = ""
            question = gateQuestion(false)
        }
    }

    fun press(key: String) {
        when (key) {
            "del" -> entry = entry.dropLast(1)
            "ok" -> submit()
            else -> {
                if (entry.length < 3) entry += key
                wrong = false
            }
        }
    }

    Row(modifier = Modifier.fillMaxSize().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = "🔐", fontSize = 40.sp)
            Text(
                text = "للكبار: اكتب ناتج ${arabicDigits(question.first.toString())} + ${arabicDigits(question.second.toString())}",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = BarqColors.Night,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .width(200.dp)
                    .height(72.dp)
                    .clip(CardShape)
                    .background(Color.White)
                    .border(3.dp, if (wrong) BarqColors.Danger else BarqColors.Line, CardShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (entry.isEmpty()) "؟" else arabicDigits(entry),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (entry.isEmpty()) BarqColors.Neutral else BarqColors.Ink,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (wrong) "ليست هذه الإجابة. إليكم سؤالًا جديدًا." else " ",
                fontSize = 16.sp,
                color = BarqColors.Danger,
            )
            Spacer(Modifier.height(8.dp))
            SoftButton(text = "إلغاء", emoji = "↩️") { model.pop() }
        }
        Spacer(Modifier.width(16.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("del", "0", "ok"),
                )
                for (r in rows) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (k in r) {
                            val label = when (k) {
                                "del" -> "⌫"
                                "ok" -> "✓"
                                else -> arabicDigits(k)
                            }
                            val bg = when (k) {
                                "ok" -> BarqColors.Success
                                "del" -> BarqColors.Card
                                else -> Color.White
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = 76.dp, height = 60.dp)
                                    .clip(CardShape)
                                    .background(bg)
                                    .border(2.dp, BarqColors.Line, CardShape)
                                    .clickable { press(k) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (k == "ok") Color.White else BarqColors.Ink,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------------------------- profiles
@Composable
fun ProfilesScreen(model: AppModel) {
    val profiles = model.state.profiles
    LaunchedEffect(Unit) {
        if (profiles.isNotEmpty()) model.sayAuto("من سيلعب الآن؟")
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (profiles.isEmpty()) "لنُضِف أول طفل" else "من يلعب الآن؟",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = BarqFonts.Title,
                color = BarqColors.Night,
                modifier = Modifier.weight(1f),
            )
            ParentGear { model.push(Screen.Gate(GateTarget.PARENT)) }
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (p in profiles) {
                    val active = p.id == model.state.activeProfileId
                    Column(
                        modifier = Modifier
                            .width(170.dp)
                            .clip(CardShape)
                            .background(BarqColors.Card)
                            .border(if (active) 4.dp else 2.dp, if (active) BarqColors.Gold else BarqColors.Line, CardShape)
                            .clickable {
                                model.ui(UiTone.TAP)
                                model.say(p.nickname)
                                model.afterProfileChosen(p.id)
                            }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CharacterImage(p.character ?: "barq", Modifier.size(130.dp))
                        Text(
                            text = p.nickname,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = BarqColors.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .width(170.dp)
                        .clip(CardShape)
                        .background(BarqColors.AccentLight)
                        .border(2.dp, BarqColors.Accent, CardShape)
                        .clickable {
                            model.ui(UiTone.TAP)
                            if (profiles.isEmpty()) {
                                model.push(Screen.ProfileEdit(null))
                            } else {
                                model.push(Screen.Gate(GateTarget.ADD_PROFILE))
                            }
                        }
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(modifier = Modifier.size(130.dp), contentAlignment = Alignment.Center) {
                        Text(text = "➕", fontSize = 56.sp)
                    }
                    Text(text = "طفل جديد", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = BarqColors.Ink)
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------------------------- profile edit
private val AGE_BANDS = listOf("4-5", "5-6", "6-7")

private fun ageLabel(band: String): String {
    val parts = band.split("-")
    if (parts.size != 2) return arabicDigits(band)
    return "${arabicDigits(parts[0])}–${arabicDigits(parts[1])} سنوات"
}

/** Create a child (profileId == null) or rename one. Reached by a parent (first run, gate, or the parent area). */
@Composable
fun ProfileEditScreen(model: AppModel, profileId: String?) {
    val existing = model.state.profiles.firstOrNull { it.id == profileId }
    var name by remember { mutableStateOf(existing?.nickname ?: "") }
    var age by remember { mutableStateOf(existing?.ageBand ?: "5-6") }
    val fromParent = model.stack.any { it is Screen.Parent }
    val focus = LocalFocusManager.current

    fun save() {
        focus.clearFocus()
        if (name.isBlank()) return
        if (existing != null) {
            model.renameProfile(existing.id, name, age)
            model.pop()
        } else {
            val previous = model.state.activeProfileId
            val p = model.createProfile(name, age)
            if (fromParent) {
                if (previous != null) model.switchProfile(previous)
                model.pop()
            } else {
                model.afterProfileChosen(p.id)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(
            title = if (existing == null) "طفل جديد" else "تعديل بيانات الطفل",
            emoji = "🧒",
            onBack = {
                focus.clearFocus()
                model.pop()
            },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "الاسم المستعار (يكفي اسم قصير، لا حاجة إلى الاسم الكامل)", fontSize = 17.sp, color = BarqColors.Ink)
            BasicTextField(
                value = name,
                onValueChange = { name = it.take(20) },
                singleLine = true,
                textStyle = TextStyle(fontSize = 24.sp, color = BarqColors.Ink, fontFamily = BarqFonts.Body),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(Color.White)
                    .border(2.dp, BarqColors.Line, CardShape)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                decorationBox = { inner ->
                    Box {
                        if (name.isEmpty()) {
                            Text(text = "مثال: سيف", fontSize = 24.sp, color = BarqColors.Neutral.copy(alpha = 0.6f))
                        }
                        inner()
                    }
                },
            )
            Text(text = "العمر", fontSize = 17.sp, color = BarqColors.Ink)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (b in AGE_BANDS) {
                    val sel = b == age
                    Box(
                        modifier = Modifier
                            .height(56.dp)
                            .clip(CardShape)
                            .background(if (sel) BarqColors.AccentLight else Color.White)
                            .border(if (sel) 3.dp else 2.dp, if (sel) BarqColors.Accent else BarqColors.Line, CardShape)
                            .clickable { age = b }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(text = ageLabel(b), fontSize = 18.sp, color = BarqColors.Ink)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton(text = "حفظ", emoji = "✅", enabled = name.isNotBlank()) { save() }
                SoftButton(text = "إلغاء") {
                    focus.clearFocus()
                    model.pop()
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------------------------- character choice
@Composable
fun CharacterScreen(model: AppModel, profileId: String) {
    val content = model.content ?: return
    val profile = model.state.profiles.firstOrNull { it.id == profileId }
    var selected by remember { mutableStateOf(profile?.character) }
    val options: List<CharacterInfo> = listOf(
        content.character("saif") ?: CharacterInfo(id = "saif", name = "سيف", color = "#4C9FD8"),
        content.character("layla") ?: CharacterInfo(id = "layla", name = "ليلى", color = "#E77BA4"),
    )
    LaunchedEffect(Unit) { model.sayAuto("اختر صديقك في المغامرة: سيف أو ليلى.") }

    fun confirm() {
        val c = selected ?: return
        if (profile != null) model.setCharacter(profile.id, c)
        model.ui(UiTone.SUCCESS)
        if (model.state.progressOf(profileId).introSeen) {
            model.resetTo(Screen.WorldMap)
        } else {
            model.resetTo(Screen.Intro)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "مع من تريد أن تلعب؟",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = BarqFonts.Title,
                color = BarqColors.Night,
                modifier = Modifier.weight(1f),
            )
            RoundButton(emoji = "🔊", label = "اسمع") { model.say("اختر صديقك في المغامرة: سيف أو ليلى.") }
        }
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val side: Dp = minDp(maxHeight - 60.dp, maxWidth / 2 - 60.dp).coerceAtLeast(80.dp)
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (c in options) {
                    val sel = selected == c.id
                    val color = parseHexColor(c.color, BarqColors.Accent)
                    Column(
                        modifier = Modifier
                            .clip(CardShape)
                            .background(if (sel) color.copy(alpha = 0.18f) else BarqColors.Card)
                            .border(if (sel) 5.dp else 2.dp, if (sel) color else BarqColors.Line, CardShape)
                            .clickable {
                                selected = c.id
                                model.ui(UiTone.TAP)
                                model.say(c.name)
                            }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CharacterImage(c.id, Modifier.size(side))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = c.name, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = BarqColors.Ink)
                            if (sel) {
                                Spacer(Modifier.width(6.dp))
                                Text(text = "✔️", fontSize = 22.sp)
                            }
                        }
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            BigButton(text = "هيا!", emoji = "▶️", color = BarqColors.Gold, enabled = selected != null) { confirm() }
        }
    }
}

// ----------------------------------------------------------------------------------------------- intro / finale
private val FALLBACK_INTRO = listOf(
    StoryLine("مرحبًا! أنا برق، شرارة المعرفة.", "barq"),
    StoryLine("هيا نلاحظ ونتوقع ونجرب معًا، ونعيد النور خطوة خطوة.", "barq"),
)

private val FALLBACK_FINALE = listOf(
    StoryLine("أضاءت القطع كلها! عاد نوري كاملًا.", "barq"),
    StoryLine("تستطيع أن تعود إلى أي لعبة متى شئت.", "barq"),
)

/** Intro story (skippable) or the finale (after the 14 fragments). One line at a time, spoken. */
@Composable
fun StoryScreen(model: AppModel, finale: Boolean) {
    val content = model.content ?: return
    if (finale && !model.demo && !Progress.finaleAvailable(model.catalog, model.progress)) {
        MissingScreen(model, "تظهر النهاية بعد أن تضيء كل قطع برق.")
        return
    }
    val source = if (finale) content.index.finale else content.index.intro
    val lines: List<StoryLine> = source?.lines.orEmpty().filter { it.text.isNotBlank() }
        .ifEmpty { if (finale) FALLBACK_FINALE else FALLBACK_INTRO }
    var index by remember { mutableStateOf(0) }
    val i = index.coerceIn(0, lines.lastIndex)
    val line = lines[i]
    val reduce = model.settings.reduceMotion
    LaunchedEffect(i) { model.sayAuto(line.text) }

    fun finish() {
        model.speech.stop()
        if (finale) model.markFinaleSeen() else model.markIntroSeen()
        model.resetTo(Screen.WorldMap)
    }

    fun next() {
        model.ui(UiTone.TAP)
        if (i < lines.lastIndex) index = i + 1 else finish()
    }

    Column(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(NightGradient)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (finale) "النهاية" else "الحكاية",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = BarqFonts.Title,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            SoftButton(text = "تخطَّ", emoji = "⏭️") { finish() }
        }
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoxWithConstraints(modifier = Modifier.weight(0.4f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                val side = minDp(maxHeight, maxWidth)
                if (line.character == "barq") {
                    BarqGlow(fragments = if (finale) 14 else model.progress.fragments.size, side = side, reduceMotion = reduce)
                } else {
                    CharacterImage(line.character, Modifier.size(side))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(0.6f)) {
                SpeechBubble(text = line.text, fontSize = 24, maxLines = 5)
                Spacer(Modifier.height(10.dp))
                RoundButton(emoji = "🔊", label = "اسمع") { model.say(line.text) }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f)) {
                StepDots(count = lines.size, current = i, color = BarqColors.Spark)
            }
            BigButton(
                text = if (i < lines.lastIndex) "التالي" else "إلى الخريطة",
                emoji = if (i < lines.lastIndex) "⬅️" else "🗺️",
                color = BarqColors.Gold,
            ) { next() }
        }
    }
}

// ----------------------------------------------------------------------------------------------- restore notice
/** S31: shown to the parent when the save file was restored from its backup, or could not be read at all. */
@Composable
fun RestoreNoticeScreen(model: AppModel) {
    val kind = model.restoreKind ?: RestoreKind.RESTORED_FROM_BACKUP
    val texts: Pair<String, String> = when (kind) {
        RestoreKind.RESTORED_FROM_BACKUP -> Pair(
            "استعدنا التقدّم من النسخة الاحتياطية",
            "تعذّرت قراءة ملف الحفظ، فاستعدنا آخر نسخة احتياطية سليمة. قد تُفقد آخر خطوة لُعبت قبل الإغلاق.",
        )
        RestoreKind.STARTED_FRESH -> Pair(
            "بدأنا من جديد",
            "تعذّرت قراءة ملف الحفظ ونسخته الاحتياطية، فبدأنا بتقدّم جديد. لم نحذف الملف التالف، بل احتفظنا به جانبًا.",
        )
    }
    val title = texts.first
    val body = texts.second
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .clip(CardShape)
                .background(BarqColors.Card)
                .border(2.dp, BarqColors.Line, CardShape)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(modifier = Modifier.size(64.dp).clip(CircleShape).background(BarqColors.Spark), contentAlignment = Alignment.Center) {
                Text(text = "🛟", fontSize = 34.sp)
            }
            Text(text = "للكبار", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BarqColors.Violet)
            Text(
                text = title,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = BarqFonts.Title,
                color = BarqColors.Night,
                textAlign = TextAlign.Center,
            )
            Text(text = body, fontSize = 18.sp, color = BarqColors.Ink, textAlign = TextAlign.Center, lineHeight = 26.sp)
            BigButton(text = "حسنًا", emoji = "👍") { model.dismissRestoreNotice() }
        }
    }
}
