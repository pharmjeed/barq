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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pharmjeed.barq.AppModel
import com.pharmjeed.barq.BuildConfig
import com.pharmjeed.barq.ParentSection
import com.pharmjeed.barq.Screen
import com.pharmjeed.barq.session.SessionClock
import com.pharmjeed.barq.store.Profile
import com.pharmjeed.barq.store.ProfileProgress
import com.pharmjeed.barq.ui.BarqColors
import com.pharmjeed.barq.ui.BarqFonts
import com.pharmjeed.barq.ui.CardShape
import com.pharmjeed.barq.ui.CharacterImage
import com.pharmjeed.barq.ui.parseHexColor
import com.pharmjeed.barq.util.ar
import com.pharmjeed.barq.util.arabicDigits

private val ParentBg = BarqColors.Surface

private fun sectionTitle(s: ParentSection): String = when (s) {
    ParentSection.DASHBOARD -> "المتابعة"
    ParentSection.SETTINGS -> "الإعدادات"
    ParentSection.PROFILES -> "الأطفال"
    ParentSection.ACTIVITIES -> "أنشطة في البيت"
    ParentSection.PRIVACY -> "الخصوصية"
    ParentSection.ABOUT -> "عن برق"
    ParentSection.HELP -> "مساعدة"
}

private fun sectionEmoji(s: ParentSection): String = when (s) {
    ParentSection.DASHBOARD -> "📊"
    ParentSection.SETTINGS -> "⚙️"
    ParentSection.PROFILES -> "👧"
    ParentSection.ACTIVITIES -> "🏠"
    ParentSection.PRIVACY -> "🔒"
    ParentSection.ABOUT -> "ℹ️"
    ParentSection.HELP -> "❓"
}

// Arabic counting phrases (never scores).
private fun activitiesPhrase(n: Int): String = when {
    n == 1 -> "نشاط واحد"
    n == 2 -> "نشاطين"
    n in 3..10 -> "${n.ar()} أنشطة"
    else -> "${n.ar()} نشاطًا"
}

private fun timesPhrase(n: Int): String = when {
    n == 1 -> "مرة واحدة"
    n == 2 -> "مرتين"
    n in 3..10 -> "${n.ar()} مرات"
    else -> "${n.ar()} مرة"
}

private fun minutesPhrase(n: Int): String = when {
    n == 1 -> "دقيقة واحدة"
    n == 2 -> "دقيقتان"
    n in 3..10 -> "${n.ar()} دقائق"
    else -> "${n.ar()} دقيقة"
}

/** Parent area (behind the gate): a side menu and one section. */
@Composable
fun ParentScreen(model: AppModel, section: ParentSection) {
    Row(modifier = Modifier.fillMaxSize().background(ParentBg)) {
        Column(
            modifier = Modifier
                .width(200.dp)
                .fillMaxHeight()
                .background(BarqColors.Night)
                .padding(8.dp),
        ) {
            Text(
                text = "منطقة الكبار",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = BarqFonts.Title,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            )
            // only the sections scroll: «عودة إلى اللعب» always stays visible at the bottom
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (s in ParentSection.values()) {
                    NavItem(text = sectionTitle(s), emoji = sectionEmoji(s), selected = s == section) {
                        if (s != section) model.replaceTop(Screen.Parent(s))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            NavItem(text = "عودة إلى اللعب", emoji = "🎈", selected = false, highlight = true) {
                model.leaveParentArea()
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxHeight().padding(horizontal = 18.dp, vertical = 10.dp)) {
            when (section) {
                ParentSection.DASHBOARD -> DashboardSection(model)
                ParentSection.SETTINGS -> SettingsSection(model)
                ParentSection.PROFILES -> ProfilesSection(model)
                ParentSection.ACTIVITIES -> ActivitiesSection(model)
                ParentSection.PRIVACY -> PrivacySection(model)
                ParentSection.ABOUT -> AboutSection(model)
                ParentSection.HELP -> HelpSection()
            }
        }
    }
}

@Composable
private fun NavItem(text: String, emoji: String, selected: Boolean, highlight: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(
                when {
                    selected -> BarqColors.AccentLight
                    highlight -> BarqColors.Success
                    else -> Color.Transparent
                },
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = emoji, fontSize = 20.sp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 17.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) BarqColors.Ink else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ----------------------------------------------------------------------------------------------- shared bits
@Composable
private fun Title(text: String) {
    Text(text = text, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = BarqFonts.Title, color = BarqColors.Night)
}

@Composable
private fun Para(text: String, color: Color = BarqColors.Ink, size: Int = 17) {
    Text(text = text, fontSize = size.sp, color = color, lineHeight = (size + 8).sp)
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(BarqColors.Card)
            .border(2.dp, BarqColors.Line, CardShape)
            .padding(14.dp),
    ) {
        content()
    }
}

@Composable
private fun Pill(text: String, selected: Boolean, color: Color = BarqColors.Violet, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 52.dp)
            .widthIn(min = 72.dp)
            .clip(CardShape)
            .background(if (selected) color.copy(alpha = 0.2f) else Color.White)
            .border(if (selected) 3.dp else 2.dp, if (selected) color else BarqColors.Line, CardShape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, fontSize = 17.sp, color = BarqColors.Ink, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun ActionButton(text: String, emoji: String, color: Color = BarqColors.Action, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .heightIn(min = 52.dp)
            .clip(CardShape)
            .background(if (enabled) color else BarqColors.Locked)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = emoji, fontSize = 18.sp)
        Spacer(Modifier.width(6.dp))
        Text(text = text, fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

/** On/off row; the switch is drawn by hand (no experimental APIs). */
@Composable
private fun ToggleRow(text: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(CardShape)
            .background(BarqColors.Card)
            .border(2.dp, BarqColors.Line, CardShape)
            .clickable { onChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = text, fontSize = 18.sp, color = BarqColors.Ink, fontWeight = FontWeight.Medium)
            if (detail != null) Text(text = detail, fontSize = 14.sp, color = BarqColors.Neutral)
        }
        Spacer(Modifier.width(10.dp))
        val track = if (checked) BarqColors.Success else BarqColors.Locked
        Box(
            modifier = Modifier
                .width(60.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(track)
                .padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(Color.White))
        }
    }
}

/** A confirmation sheet drawn over the section (irreversible actions). */
@Composable
private fun ConfirmOverlay(title: String, body: String, confirm: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .blockTouches(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .clip(CardShape)
                .background(BarqColors.Card)
                .border(3.dp, BarqColors.Danger, CardShape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = BarqColors.Danger)
            Para(body)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton(text = confirm, emoji = "🗑️", color = BarqColors.Danger) { onConfirm() }
                ActionButton(text = "تراجع", emoji = "↩️", color = BarqColors.Neutral) { onCancel() }
            }
        }
    }
}

// ----------------------------------------------------------------------------------------------- dashboard
@Composable
private fun DashboardSection(model: AppModel) {
    val content = model.content ?: return
    val profiles = model.state.profiles
    if (profiles.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Title("المتابعة")
            Para("لا يوجد أطفال بعد. أضيفوا طفلًا من قسم «الأطفال».")
        }
        return
    }
    var viewId by remember { mutableStateOf(model.state.activeProfileId ?: profiles.first().id) }
    val profile: Profile = profiles.firstOrNull { it.id == viewId } ?: profiles.first()
    val p: ProfileProgress = model.state.progressOf(profile.id)
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("المتابعة")
        if (profiles.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (pr in profiles) {
                    Pill(text = pr.nickname, selected = pr.id == profile.id) { viewId = pr.id }
                }
            }
        }
        val today = SessionClock.todayKey()
        val todayMinutes = maxOf((p.playSeconds[today] ?: 0) / 60, p.playMinutes[today] ?: 0)
        val totalGames = content.journeys.sumOf { it.games.size }
        val totalJourneys = content.journeyOrder.size
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("⏱️", "وقت اللعب اليوم", minutesPhrase(todayMinutes), Modifier.weight(1f))
            StatCard("✅", "مراحل مكتملة", p.completedLevels.size.ar(), Modifier.weight(1f))
            StatCard("⚡", "شرارات", "${p.sparks.size.ar()} من ${totalGames.ar()}", Modifier.weight(1f))
            StatCard("🧩", "قطع برق", "${p.fragments.size.ar()} من ${totalJourneys.ar()}", Modifier.weight(1f))
        }
        Text(text = "ما مارسه ${profile.nickname}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = BarqColors.Ink)
        var any = false
        for (jid in content.journeyOrder) {
            val jf = content.journeyById[jid] ?: continue
            val lines = ArrayList<String>()
            var journeyHints = 0
            for (g in jf.games) {
                var done = 0
                for (lv in g.levels) {
                    if (lv.id in p.completedLevels) done += 1
                    journeyHints += p.hints[lv.id] ?: 0
                }
                if (done > 0) lines.add("مارس ${g.skill.ifBlank { g.title }} في ${activitiesPhrase(done)}")
            }
            if (lines.isEmpty()) continue
            any = true
            val color = parseHexColor(jf.journey.color, BarqColors.Accent)
            Card {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(color))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${jf.journey.icon} ${jf.journey.title}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = BarqColors.Ink,
                        )
                    }
                    for (l in lines) Para("• $l", size = 16)
                    if (journeyHints > 0) {
                        Para("استعان بالتلميح ${timesPhrase(journeyHints)} في هذه الرحلة.", color = BarqColors.Neutral, size = 15)
                    }
                }
            }
        }
        if (!any) Para("لم يُكمل أي نشاط بعد. كل البدايات جميلة!")
        Para(
            "هذه الصفحة تصف ما مارسه الطفل فقط؛ لا درجات ولا قياس للذكاء. التلميح جزء طبيعي من التعلّم.",
            color = BarqColors.Neutral,
            size = 14,
        )
    }
}

@Composable
private fun StatCard(emoji: String, label: String, value: String, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(BarqColors.Card)
            .border(2.dp, BarqColors.Line, CardShape)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = emoji, fontSize = 24.sp)
        Text(text = value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = BarqColors.Ink, textAlign = TextAlign.Center)
        Text(text = label, fontSize = 14.sp, color = BarqColors.Neutral, textAlign = TextAlign.Center, maxLines = 1)
    }
}

// ----------------------------------------------------------------------------------------------- settings
@Composable
private fun SettingsSection(model: AppModel) {
    val s = model.settings
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("الإعدادات")
        Text(text = "وقت اللعب اليومي لكل طفل", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = BarqColors.Ink)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (m in SessionClock.LIMIT_CHOICES) {
                Pill(text = minutesPhrase(m), selected = s.sessionLimitMin == m) {
                    model.updateSettings { it.copy(sessionLimitMin = m) }
                }
            }
        }
        ToggleRow("الصوت المنطوق", "قراءة التعليمات تلقائيًا؛ تبقى النصوص ظاهرة دائمًا.", s.voiceOn) { v ->
            model.updateSettings { it.copy(voiceOn = v) }
            if (!v) model.speech.stop()
        }
        ToggleRow("أصوات الواجهة", "نغمات قصيرة هادئة عند اللمس والنجاح.", s.soundsOn) { v ->
            model.updateSettings { it.copy(soundsOn = v) }
        }
        ToggleRow("تقليل الحركة", "بلا اهتزاز ولا مشي متحرك؛ تظهر النتيجة مباشرة.", s.reduceMotion) { v ->
            model.updateSettings { it.copy(reduceMotion = v) }
        }
        ToggleRow("فتح كل الرحلات", "وضع الاستكشاف: كل الرحلات متاحة، ويُحتسب التقدم كالمعتاد.", s.exploreMode) { v ->
            model.updateSettings { it.copy(exploreMode = v) }
        }
        if (!model.speech.hasArabic) {
            Para(
                "لم نجد صوتًا عربيًا في محرك تحويل النص إلى كلام على هذا الجهاز؛ ستظهر النصوص دون قراءة. يمكن تثبيته من إعدادات الجهاز.",
                color = BarqColors.Neutral,
                size = 14,
            )
        }
    }
}

// ----------------------------------------------------------------------------------------------- profiles
@Composable
private fun ProfilesSection(model: AppModel) {
    val profiles = model.state.profiles
    var toDelete by remember { mutableStateOf<Profile?>(null) }
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Title("الأطفال")
            if (profiles.isEmpty()) Para("لا يوجد أطفال بعد.")
            for (pr in profiles) {
                val active = pr.id == model.state.activeProfileId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CardShape)
                        .background(BarqColors.Card)
                        .border(if (active) 3.dp else 2.dp, if (active) BarqColors.Gold else BarqColors.Line, CardShape)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CharacterImage(pr.character ?: "barq", Modifier.size(52.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = pr.nickname, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = BarqColors.Ink, maxLines = 1)
                        Text(
                            text = if (active) "يلعب الآن" else "العمر: ${arabicDigits(pr.ageBand)}",
                            fontSize = 14.sp,
                            color = BarqColors.Neutral,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!active) {
                            ActionButton(text = "اختيار", emoji = "▶️") { model.switchProfile(pr.id) }
                        }
                        ActionButton(text = "تعديل", emoji = "✏️", color = BarqColors.Info) {
                            model.push(Screen.ProfileEdit(pr.id))
                        }
                        ActionButton(text = "حذف", emoji = "🗑️", color = BarqColors.Danger) { toDelete = pr }
                    }
                }
            }
            Row {
                ActionButton(text = "إضافة طفل", emoji = "➕", color = BarqColors.Success) {
                    model.push(Screen.ProfileEdit(null))
                }
            }
        }
        val del = toDelete
        if (del != null) {
            ConfirmOverlay(
                title = "حذف «${del.nickname}»؟",
                body = "سيُحذف هذا الطفل وكل تقدّمه من هذا الجهاز نهائيًا. لا يمكن التراجع عن ذلك.",
                confirm = "احذف",
                onConfirm = {
                    model.deleteProfile(del.id)
                    toDelete = null
                },
                onCancel = { toDelete = null },
            )
        }
    }
}

// ----------------------------------------------------------------------------------------------- home activities
@Composable
private fun ActivitiesSection(model: AppModel) {
    val content = model.content ?: return
    val list = content.index.homeActivities
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("أنشطة في البيت")
        Para("أنشطة قصيرة اختيارية مع أحد الكبار، بأدوات آمنة من البيت. لا شاشات.", color = BarqColors.Neutral, size = 15)
        if (list.isEmpty()) Para("لا توجد أنشطة في هذه النسخة.")
        for (a in list) {
            Card {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = a.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = BarqColors.Ink, modifier = Modifier.weight(1f))
                        val icons = a.journeys.mapNotNull { content.journey(it)?.icon }.joinToString(" ")
                        if (icons.isNotBlank()) Text(text = icons, fontSize = 18.sp)
                    }
                    if (a.axis.isNotBlank()) Text(text = a.axis, fontSize = 14.sp, color = BarqColors.Info)
                    Para(a.steps, size = 16)
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------------------------- privacy
private enum class PendingDelete { CHILD, ALL }

@Composable
private fun PrivacySection(model: AppModel) {
    var pending by remember { mutableStateOf<PendingDelete?>(null) }
    val active = model.activeProfile
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Title("الخصوصية")
            Card {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = "ما الذي نحفظه؟", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BarqColors.Ink)
                    Para("• لكل طفل: اسم مستعار، والفئة العمرية، والشخصية المختارة.", size = 16)
                    Para("• المراحل المكتملة والشرارات وقطع برق.", size = 16)
                    Para("• عدد مرات طلب التلميح، والتوقعات المختارة في بعض المراحل.", size = 16)
                    Para("• دقائق اللعب في كل يوم، والإعدادات.", size = 16)
                }
            }
            Card {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = "أين؟", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BarqColors.Ink)
                    Para("في ملف واحد داخل التطبيق على هذا الجهاز فقط. التطبيق لا يتصل بالإنترنت، ولا إعلانات ولا تحليلات ولا مشاركة مع أي جهة.", size = 16)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (active != null) {
                    ActionButton(text = "حذف بيانات ${active.nickname}", emoji = "🧹", color = BarqColors.Danger) {
                        pending = PendingDelete.CHILD
                    }
                }
                ActionButton(text = "حذف كل البيانات", emoji = "🗑️", color = BarqColors.Danger) { pending = PendingDelete.ALL }
            }
        }
        val pd = pending
        if (pd != null) {
            val childName = active?.nickname ?: ""
            ConfirmOverlay(
                title = if (pd == PendingDelete.CHILD) "حذف بيانات «$childName»؟" else "حذف كل البيانات؟",
                body = if (pd == PendingDelete.CHILD) {
                    "سيُحذف هذا الطفل وكل تقدّمه من هذا الجهاز نهائيًا. لا يمكن التراجع عن ذلك."
                } else {
                    "سيُحذف كل الأطفال وكل التقدم والإعدادات من هذا الجهاز نهائيًا، ويبدأ التطبيق من جديد. لا يمكن التراجع عن ذلك."
                },
                confirm = "احذف",
                onConfirm = {
                    pending = null
                    val id = active?.id
                    if (pd == PendingDelete.ALL) {
                        model.deleteAllData()
                    } else if (id != null) {
                        model.deleteProfile(id)
                    }
                },
                onCancel = { pending = null },
            )
        }
    }
}

// ----------------------------------------------------------------------------------------------- about
@Composable
private fun AboutSection(model: AppModel) {
    val content = model.content ?: return
    val levels = content.levelById.size
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("عن برق")
        Para("برق مغامرة معرفة للأطفال من خمس سنوات: أربع عشرة رحلة، في كل رحلة خمس ألعاب، يلاحظ فيها الطفل ويتوقع ويجرّب ويصلح.")
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = "تنبيه: محتوى تجريبي", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BarqColors.Danger)
                Para("محتوى هذه النسخة مسودة: المراحل مقترحات بانتظار موافقة المؤلف، وقد تتغيّر قبل الإصدار النهائي.", size = 16)
            }
        }
        Para("الرحلات في هذه النسخة: ${content.journeys.size.ar()} من ${content.journeyOrder.size.ar()} — المراحل: ${levels.ar()}", size = 16)
        Para("نسخة التطبيق: ${arabicDigits(BuildConfig.VERSION_NAME)} (${BuildConfig.VERSION_CODE.ar()})", color = BarqColors.Neutral, size = 15)
        if (content.index.version.isNotBlank()) {
            Para("نسخة المحتوى: ${arabicDigits(content.index.version)}", color = BarqColors.Neutral, size = 15)
        }
    }
}

// ----------------------------------------------------------------------------------------------- help
@Composable
private fun HelpSection() {
    val items = listOf(
        "⚙️" to "للدخول إلى منطقة الكبار: اضغطوا مطولًا ثانيتين على الترس الصغير أعلى الخريطة، ثم أجيبوا عن سؤال الجمع.",
        "💡" to "زر «تلميح» مساعدة متدرجة: تلميحان منطوقان، ثم يعرض حركة واحدة صحيحة. لا عقوبة على استعماله.",
        "🔊" to "زر «اسمع» يعيد قراءة التعليمات. يمكن كتم الصوت من الخريطة أو من الإعدادات.",
        "⏱️" to "قبل نهاية وقت اللعب بدقيقتين يسمع الطفل تنبيهًا لطيفًا، وعند انتهائه يُحفظ التقدم وتظهر شاشة الوداع. يستطيع أحد الكبار إضافة عشر دقائق.",
        "🗺️" to "تُفتح الرحلة التالية عندما تضيء قطعة الرحلة السابقة. وضع الاستكشاف في الإعدادات يفتح كل الرحلات.",
        "🗣️" to "إن لم يُسمع الصوت: ثبّتوا صوتًا عربيًا من إعدادات تحويل النص إلى كلام في الجهاز.",
    )
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title("مساعدة")
        for ((emoji, text) in items) {
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = emoji, fontSize = 22.sp)
                    Spacer(Modifier.width(10.dp))
                    Para(text, size = 16)
                }
            }
        }
    }
}
