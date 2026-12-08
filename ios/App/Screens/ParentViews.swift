import SwiftUI

// MARK: - Parent area (S24–S30), reached only through the parent gate

struct ParentAreaView: View {
    @EnvironmentObject var model: AppModel
    @State var tab: ParentTab

    init(initialTab: ParentTab) {
        _tab = State(initialValue: initialTab)
    }

    var body: some View {
        HStack(spacing: 0) {
            sidebar
            Divider()
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(tab.title)
                        .titleText(26)
                        .foregroundStyle(Theme.night)
                    content
                }
                .padding(20)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .background(Theme.surface)
        }
        .lineSpacing(-6)
        .background(Theme.surface.ignoresSafeArea())
    }

    private var sidebar: some View {
        VStack(alignment: .leading, spacing: 4) {
            ForEach(ParentTab.allCases) { t in
                Button {
                    tab = t
                } label: {
                    HStack(spacing: 10) {
                        Image(systemName: t.symbol).frame(width: 24)
                        Text(t.title).font(Theme.parent(16))
                        Spacer(minLength: 0)
                    }
                    .foregroundStyle(tab == t ? Color.white : Theme.ink)
                    .padding(.horizontal, 12)
                    .frame(height: 40)
                    .background(RoundedRectangle(cornerRadius: 10).fill(tab == t ? Theme.action : Color.clear))
                }
                .buttonStyle(.plain)
            }
            Spacer(minLength: 8)
            Button {
                model.closeParentArea()
            } label: {
                HStack(spacing: 8) {
                    Image(systemName: "xmark.circle.fill")
                    Text("العودة إلى اللعب").font(Theme.parent(16))
                }
                .foregroundStyle(Color.white)
                .padding(.horizontal, 12)
                .frame(maxWidth: .infinity, minHeight: 44)
                .background(RoundedRectangle(cornerRadius: 12).fill(Theme.success))
            }
            .buttonStyle(.plain)
        }
        .padding(12)
        .frame(width: 210)
        .background(Theme.cream)
    }

    @ViewBuilder
    private var content: some View {
        switch tab {
        case .dashboard: ParentDashboard()
        case .settings: ParentSettings()
        case .profiles: ParentProfiles()
        case .activities: ParentActivities()
        case .privacy: ParentPrivacy()
        case .about: ParentAbout()
        case .help: ParentHelp()
        }
    }
}

/// Plain rounded section for parent screens.
struct ParentSection<Inner: View>: View {
    var title: String? = nil
    @ViewBuilder var content: () -> Inner

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if let title = title {
                Text(title)
                    .font(Theme.parent(18))
                    .fontWeight(.semibold)
                    .foregroundStyle(Theme.night)
            }
            content()
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 16).fill(Theme.cream))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Theme.line, lineWidth: 1.5))
    }
}

// MARK: S24/S25 dashboard

struct ParentDashboard: View {
    @EnvironmentObject var model: AppModel
    @State var profileId: String = ""

    var body: some View {
        let profiles = model.data.profiles
        let pid = profiles.contains(where: { $0.id == profileId }) ? profileId : (model.data.activeProfileId ?? profiles.first?.id ?? "")
        let p = model.data.progress(for: pid)
        VStack(alignment: .leading, spacing: 14) {
            if profiles.isEmpty {
                Text("لا يوجد ملف طفل بعد. أضف ملفًا من «الملفات».")
                    .font(Theme.parent())
                    .foregroundStyle(Theme.neutral)
            } else {
                if profiles.count > 1 {
                    Picker("الطفل", selection: Binding(get: { pid }, set: { profileId = $0 })) {
                        ForEach(profiles) { pr in Text(pr.nickname).tag(pr.id) }
                    }
                    .pickerStyle(.segmented)
                }
                HStack(spacing: 12) {
                    stat("دقائق اليوم", arabicDigits(Int(model.minutesToday(pid).rounded())), "clock.fill")
                    stat("مراحل مكتملة", arabicDigits(p.completedLevels.count), "checkmark.seal.fill")
                    stat("شرارات", arabicDigits(p.sparks.count), "sparkle")
                    stat("قطع برق", "\(arabicDigits(p.fragments.count)) / \(arabicDigits(14))", "star.fill")
                }
                ParentSection(title: "ما مارسه الطفل") {
                    let lines = practiceLines(p)
                    if lines.isEmpty {
                        Text("لا أنشطة مكتملة بعد.").font(Theme.parent()).foregroundStyle(Theme.neutral)
                    } else {
                        ForEach(lines, id: \.self) { line in
                            Text("• " + line)
                                .font(Theme.parent())
                                .foregroundStyle(Theme.ink)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                }
                ParentSection(title: "استعمال التلميح") {
                    let hintKeys = p.hints.keys.sorted()
                    if hintKeys.isEmpty {
                        Text("لم يُستعمل التلميح بعد.").font(Theme.parent()).foregroundStyle(Theme.neutral)
                    } else {
                        ForEach(hintKeys, id: \.self) { key in
                            Text("• \(levelName(key)): \(arabicDigits(p.hints[key] ?? 0)) مرة")
                                .font(Theme.parent())
                                .foregroundStyle(Theme.ink)
                        }
                    }
                    Text("التلميح جزء من التعلّم، وليس درجة أو تقييمًا.")
                        .font(Theme.parent(16))
                        .foregroundStyle(Theme.neutral)
                }
            }
        }
    }

    private func stat(_ title: String, _ value: String, _ symbol: String) -> some View {
        VStack(spacing: 4) {
            Image(systemName: symbol).foregroundStyle(Theme.violet)
            Text(value).titleText(22).foregroundStyle(Theme.night)
            Text(title)
                .font(Theme.parent(16))
                .foregroundStyle(Theme.neutral)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity)
        .padding(10)
        .background(RoundedRectangle(cornerRadius: 14).fill(Theme.cream))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Theme.line, lineWidth: 1.5))
    }

    /// «مارس … في N أنشطة» per game (never scores).
    private func practiceLines(_ p: ProfileProgress) -> [String] {
        let done = Set(p.completedLevels)
        var lines: [String] = []
        for j in model.content.journeys {
            for g in j.games {
                let n = g.levels.filter { done.contains($0.id) }.count
                if n > 0 {
                    let skill = g.skill.isEmpty ? g.title : g.skill
                    lines.append("\(j.title): مارس \(skill) في \(arabicDigits(n)) \(n == 1 ? "نشاط" : "أنشطة")")
                }
            }
        }
        return lines
    }

    private func levelName(_ id: String) -> String {
        guard let l = model.content.level(id), let g = model.content.gameOf(level: id) else { return id }
        return "\(g.title) — \(l.title)"
    }
}

// MARK: S27 settings

struct ParentSettings: View {
    @EnvironmentObject var model: AppModel
    static let limits = [10, 15, 20, 30, 45]

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            ParentSection(title: "حد اللعب اليومي (دقائق)") {
                Picker("الحد", selection: Binding(get: { model.settings.sessionLimitMin },
                                                 set: { v in model.updateSettings { $0.sessionLimitMin = v } })) {
                    ForEach(ParentSettings.limits, id: \.self) { m in Text(arabicDigits(m)).tag(m) }
                }
                .pickerStyle(.segmented)
                Text("قبل نهاية الوقت بدقيقتين يسمع الطفل تنبيهًا لطيفًا، وعند الحد يُحفظ التقدم وتظهر شاشة الوداع. التمديد من هنا فقط. هذا الافتراض ليس توصية طبية.")
                    .font(Theme.parent(16))
                    .foregroundStyle(Theme.neutral)
                    .fixedSize(horizontal: false, vertical: true)
            }
            ParentSection {
                Toggle("الصوت المنطوق (التعليمات)", isOn: Binding(get: { model.settings.voiceOn },
                                                                   set: { v in model.updateSettings { $0.voiceOn = v } }))
                Toggle("أصوات الواجهة", isOn: Binding(get: { model.settings.soundsOn },
                                                      set: { v in model.updateSettings { $0.soundsOn = v } }))
                Toggle("تقليل الحركة", isOn: Binding(get: { model.settings.reduceMotion },
                                                     set: { v in model.updateSettings { $0.reduceMotion = v } }))
                Toggle("فتح كل الرحلات (وضع الاستكشاف)", isOn: Binding(get: { model.settings.exploreMode },
                                                                       set: { v in model.updateSettings { $0.exploreMode = v } }))
                Text("وضع الاستكشاف يفتح كل الرحلات، ويبقى التقدم محسوبًا كالمعتاد.")
                    .font(Theme.parent(16))
                    .foregroundStyle(Theme.neutral)
            }
            .tint(Theme.violet)
            if !model.speech.hasArabicVoice {
                ParentSection(title: "صوت عربي") {
                    Text("لا يوجد صوت عربي مثبت على هذا الجهاز، فستظهر التعليمات نصًا فقط. يمكن تنزيل صوت عربي من إعدادات الجهاز: تسهيلات الاستخدام ← المحتوى المنطوق ← الأصوات.")
                        .font(Theme.parent(16))
                        .foregroundStyle(Theme.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
        }
        .font(Theme.parent())
    }
}

// MARK: S04/S05 profiles (add / rename / switch / delete)

struct ParentProfiles: View {
    @EnvironmentObject var model: AppModel
    @State var names: [String: String] = [:]
    @State var newName = ""
    @State var newAge = "5-6"
    @State var pendingDelete: Profile? = nil

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            ForEach(model.data.profiles) { p in
                ParentSection {
                    HStack(spacing: 10) {
                        CharacterImage(id: p.character.isEmpty ? "barq" : p.character, height: 44)
                        TextField("الاسم المستعار", text: Binding(get: { names[p.id] ?? p.nickname },
                                                                 set: { names[p.id] = $0 }))
                            .textFieldStyle(.roundedBorder)
                            .onSubmit { model.renameProfile(p.id, to: names[p.id] ?? p.nickname) }
                        Button("حفظ الاسم") { model.renameProfile(p.id, to: names[p.id] ?? p.nickname) }
                            .buttonStyle(.bordered)
                        if p.id == model.data.activeProfileId {
                            Label("يلعب الآن", systemImage: "checkmark.circle.fill")
                                .foregroundStyle(Theme.success)
                                .font(Theme.parent(16))
                        } else {
                            Button("التبديل إليه") { model.selectProfile(p.id) }
                                .buttonStyle(.borderedProminent)
                                .tint(Theme.action)
                        }
                        Button(role: .destructive) {
                            pendingDelete = p
                        } label: {
                            Image(systemName: "trash")
                        }
                        .buttonStyle(.bordered)
                        .tint(Theme.danger)
                    }
                }
            }
            ParentSection(title: "إضافة طفل") {
                HStack(spacing: 10) {
                    TextField("اسم مستعار", text: $newName)
                        .textFieldStyle(.roundedBorder)
                    Picker("العمر", selection: $newAge) {
                        ForEach(ProfilesView.ageBands, id: \.self) { b in Text(arabicDigits(b)).tag(b) }
                    }
                    .pickerStyle(.segmented)
                    .frame(width: 200)
                    Button("إضافة") {
                        model.addProfile(nickname: newName, ageBand: newAge)
                        newName = ""
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(Theme.success)
                }
                Text("يختار الطفل شخصيته (سيف أو ليلى) عند أول لعب. كل ملف له تقدّمه الخاص.")
                    .font(Theme.parent(16))
                    .foregroundStyle(Theme.neutral)
            }
        }
        .font(Theme.parent())
        .alert("حذف ملف الطفل؟", isPresented: Binding(get: { pendingDelete != nil }, set: { if !$0 { pendingDelete = nil } })) {
            Button("حذف نهائي", role: .destructive) {
                if let p = pendingDelete { model.deleteProfile(p.id) }
                pendingDelete = nil
            }
            Button("إلغاء", role: .cancel) { pendingDelete = nil }
        } message: {
            Text("سيُحذف تقدّم «\(pendingDelete?.nickname ?? "")» وإعداداته من هذا الجهاز ولا يمكن التراجع. لن تتأثر ملفات الأطفال الآخرين.")
        }
    }
}

// MARK: S26 home activities

struct ParentActivities: View {
    @EnvironmentObject var model: AppModel

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("أنشطة قصيرة وآمنة تنقل ما مارسه الطفل إلى البيت. مقترحات تُراجع؛ الإشراف دائمًا من بالغ.")
                .font(Theme.parent(16))
                .foregroundStyle(Theme.neutral)
                .fixedSize(horizontal: false, vertical: true)
            ForEach(Array(model.content.index.homeActivities.enumerated()), id: \.offset) { _, a in
                ParentSection(title: a.title) {
                    Text(a.axis + " — " + a.journeys.map { model.content.journey($0)?.title ?? $0 }.joined(separator: "، "))
                        .font(Theme.parent(16))
                        .foregroundStyle(Theme.info)
                    Text(a.steps)
                        .font(Theme.parent())
                        .foregroundStyle(Theme.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
        }
    }
}

// MARK: S29 privacy

struct ParentPrivacy: View {
    @EnvironmentObject var model: AppModel
    @State var confirmChild = false
    @State var confirmAll = false

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            ParentSection(title: "ما الذي نحفظه؟") {
                ForEach([
                    "اسم مستعار وفئة عمر تقريبية وشخصية اللعب لكل طفل.",
                    "المراحل المكتملة والشرارات والقطع وعدد مرات التلميح والتوقعات.",
                    "دقائق اللعب في كل يوم، لتطبيق حد الجلسة.",
                    "الإعدادات: حد الوقت والصوت وتقليل الحركة ووضع الاستكشاف."
                ], id: \.self) { line in
                    Text("• " + line).font(Theme.parent()).foregroundStyle(Theme.ink)
                }
                Text("كل شيء محفوظ في ملف واحد على هذا الجهاز فقط. لا حساب، ولا اتصال بالإنترنت، ولا إعلانات، ولا تحليلات، ولا كاميرا ولا ميكروفون.")
                    .font(Theme.parent(16))
                    .foregroundStyle(Theme.neutral)
                    .fixedSize(horizontal: false, vertical: true)
            }
            ParentSection(title: "الحذف") {
                HStack(spacing: 12) {
                    Button(role: .destructive) { confirmChild = true } label: {
                        Label("حذف بيانات هذا الطفل", systemImage: "person.crop.circle.badge.xmark")
                    }
                    .buttonStyle(.bordered)
                    .tint(Theme.danger)
                    .disabled(model.activeProfile == nil)
                    Button(role: .destructive) { confirmAll = true } label: {
                        Label("حذف كل البيانات", systemImage: "trash.fill")
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(Theme.danger)
                }
            }
        }
        .alert("حذف بيانات هذا الطفل؟", isPresented: $confirmChild) {
            Button("حذف نهائي", role: .destructive) {
                if let p = model.activeProfile { model.deleteProfile(p.id) }
            }
            Button("إلغاء", role: .cancel) {}
        } message: {
            Text("سيُحذف ملف «\(model.activeProfile?.nickname ?? "")» وتقدّمه ولا يمكن التراجع.")
        }
        .alert("حذف كل البيانات؟", isPresented: $confirmAll) {
            Button("حذف نهائي", role: .destructive) { model.deleteAllData() }
            Button("إلغاء", role: .cancel) {}
        } message: {
            Text("ستُحذف كل الملفات والتقدم والإعدادات من هذا الجهاز ولا يمكن التراجع.")
        }
    }
}

// MARK: about / help

struct ParentAbout: View {
    @EnvironmentObject var model: AppModel

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            ParentSection(title: "ألعاب برق") {
                Text("عباقرة بحجم أصغر — جرّب فكرتك مع برق")
                    .font(Theme.parent(16))
                    .foregroundStyle(Theme.violet)
                Text("مغامرة تعليمية عربية لطفل في الخامسة: ملاحظة وتوقّع وتجريب في أربعة عشر عالمًا، خمس ألعاب في كل عالم.")
                    .font(Theme.parent())
                    .foregroundStyle(Theme.ink)
                    .fixedSize(horizontal: false, vertical: true)
                let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.0"
                Text("الإصدار \(version) — المحتوى \(model.content.index.version)")
                    .font(Theme.parent(16))
                    .foregroundStyle(Theme.neutral)
            }
            ParentSection(title: "تنبيه عن المحتوى") {
                Text("المستويات الحالية مسودات مقترحة من فريق البناء، وهي بانتظار مراجعة المؤلفة واعتمادها. قد تتغير قبل النشر.")
                    .font(Theme.parent())
                    .foregroundStyle(Theme.ink)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }
}

struct ParentHelp: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            qa("كيف أفتح منطقة الكبار؟", "في الخريطة، اضغط على الترس الصغير مدة ثانيتين، ثم أجب عن سؤال الجمع.")
            qa("الطفل لا يسمع التعليمات.", "تأكد أن «الصوت المنطوق» مفعّل في الإعدادات، وأن صوت الجهاز مرتفع، وأن صوتًا عربيًا مثبت على الجهاز.")
            qa("انتهى وقت اللعب ويريد الطفل المتابعة.", "في شاشة الوداع اضغط «للكبار» ثم أجب عن السؤال لتمديد عشر دقائق لهذا اليوم، أو غيّر الحد من الإعدادات.")
            qa("هل يمكن إعادة لعب المراحل؟", "نعم، المراحل المكتملة تبقى مفتوحة، ولا تُمنح الشرارات أو القطع مرة ثانية.")
            qa("طفلان على جهاز واحد؟", "أنشئ ملفًا لكل طفل من «الملفات». لكل ملف تقدّمه المستقل.")
        }
    }

    private func qa(_ q: String, _ a: String) -> some View {
        ParentSection(title: q) {
            Text(a)
                .font(Theme.parent())
                .foregroundStyle(Theme.ink)
                .fixedSize(horizontal: false, vertical: true)
        }
    }
}
