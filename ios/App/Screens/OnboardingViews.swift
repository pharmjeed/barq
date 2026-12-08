import SwiftUI

// MARK: - S01 Splash

struct SplashView: View {
    @EnvironmentObject var model: AppModel

    var body: some View {
        ZStack {
            Theme.night.ignoresSafeArea()
            VStack(spacing: 8) {
                BarqGlow(fragments: 14, height: 150)
                HStack(spacing: 10) {
                    BarqSymbol()
                        .fill(Theme.spark, style: FillStyle(eoFill: true))
                        .frame(width: 46, height: 46)
                    Text("ألعاب برق")
                        .titleText(44)
                        .foregroundStyle(Color.white)
                }
                Text("عباقرة بحجم أصغر")
                    .bodyText(20)
                    .foregroundStyle(Theme.surface)
            }
            .accessibilityElement(children: .combine)
        }
        .task {
            try? await Task.sleep(nanoseconds: 1_300_000_000)
            model.finishSplash()
        }
    }
}

// MARK: - S02 Parent intro

struct ParentIntroView: View {
    @EnvironmentObject var model: AppModel

    var body: some View {
        ZStack {
            SceneBackground(tint: Theme.info)
            HStack(spacing: 24) {
                VStack(spacing: 6) {
                    BarqGlow(fragments: 6, height: 110)
                    Text("ألعاب برق")
                        .titleText(28)
                        .foregroundStyle(Theme.night)
                    Text("عباقرة بحجم أصغر")
                        .font(Theme.parent(16))
                        .foregroundStyle(Theme.ink)
                    Text("جرّب فكرتك مع برق")
                        .font(Theme.parent(16))
                        .foregroundStyle(Theme.violet)
                }
                VStack(alignment: .leading, spacing: 8) {
                    Text("أهلًا بكم في ألعاب برق")
                        .titleText(22)
                        .foregroundStyle(Theme.night)
                    ScrollView {
                        VStack(alignment: .leading, spacing: 6) {
                            bullet("مغامرة عربية لطفل في الخامسة: يلاحظ ويتوقع ويجرب في أربعة عشر عالمًا.")
                            bullet("كل تعليمة مسموعة، فلا يحتاج الطفل إلى القراءة.")
                            bullet("لا إعلانات ولا مشتريات ولا روابط خارجية ولا حساب ولا اتصال بالإنترنت.")
                            bullet("يُحفظ التقدم على هذا الجهاز فقط: اسم مستعار وفئة عمر وتقدم اللعب.")
                            bullet("الإعدادات والملفات خلف بوابة الكبار. اضغط الترس في الخريطة ثانيتين لفتحها.")
                            bullet("المستويات الحالية مقترحات أولية بانتظار اعتماد المؤلفة.")
                        }
                    }
                    .scrollIndicators(.visible)
                    .scrollIndicatorsFlash(onAppear: true)
                    .frame(maxHeight: .infinity)
                    HStack {
                        Spacer()
                        BigButton(title: "متابعة", symbol: "arrow.forward", tint: Theme.action) {
                            model.finishParentIntro()
                            model.go(.gate(.setupProfiles))
                        }
                    }
                }
                .frame(maxWidth: 560)
            }
            .padding(24)
        }
    }

    private func bullet(_ text: String) -> some View {
        HStack(alignment: .top, spacing: 8) {
            Image(systemName: "checkmark.circle.fill").foregroundStyle(Theme.success)
            Text(text)
                .font(Theme.parent(15))
                .lineSpacing(-10)
                .padding(.vertical, -4)
                .foregroundStyle(Theme.ink)
                .fixedSize(horizontal: false, vertical: true)
        }
    }
}

// MARK: - S03 Parent gate

struct ParentGateView: View {
    @EnvironmentObject var model: AppModel
    let target: GateTarget
    @State var a = Int.random(in: 11...49)
    @State var b = Int.random(in: 11...49)
    @State var typed = ""
    @State var shake = 0

    var body: some View {
        ZStack {
            SceneBackground(tint: Theme.info)
            HStack(spacing: 28) {
                VStack(spacing: 14) {
                    Image(systemName: "lock.fill")
                        .font(.system(size: 34))
                        .foregroundStyle(Theme.info)
                    Text("للكبار: اكتب ناتج \(arabicDigits(a)) + \(arabicDigits(b))")
                        .titleText(24)
                        .foregroundStyle(Theme.night)
                        .multilineTextAlignment(.center)
                    Text(typed.isEmpty ? "—" : arabicDigits(typed))
                        .titleText(34)
                        .foregroundStyle(Theme.night)
                        .frame(minWidth: 140, minHeight: 56)
                        .background(RoundedRectangle(cornerRadius: 14).fill(Theme.cream))
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Theme.info, lineWidth: 2))
                        .wobble(shake)
                    Button("إلغاء") { model.gateCancelled(target) }
                        .bodyText(18)
                        .foregroundStyle(Theme.neutral)
                        .frame(minWidth: 120, minHeight: 48)
                }
                .frame(maxWidth: 340)
                keypad
            }
            .padding(20)
        }
    }

    private var keypad: some View {
        let rows: [[Int]] = [[1, 2, 3], [4, 5, 6], [7, 8, 9]]
        return VStack(spacing: 8) {
            ForEach(0..<3, id: \.self) { r in
                HStack(spacing: 8) {
                    ForEach(rows[r], id: \.self) { n in key(arabicDigits(n)) { append(n) } }
                }
            }
            HStack(spacing: 8) {
                key("⌫", tint: Theme.neutral) { if !typed.isEmpty { typed.removeLast() } }
                key(arabicDigits(0)) { append(0) }
                key("✓", tint: Theme.success) { check() }
            }
        }
        .environment(\.layoutDirection, .leftToRight)
    }

    private func key(_ label: String, tint: Color = Theme.action, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(label)
                .titleText(26)
                .foregroundStyle(Color.white)
                .frame(width: 64, height: 52)
                .background(RoundedRectangle(cornerRadius: 14).fill(tint))
        }
        .buttonStyle(SoftPressStyle())
    }

    private func append(_ n: Int) {
        if typed.count < 3 { typed.append(String(n)) }
    }

    private func check() {
        if Int(typed) == a + b {
            model.gatePassed(target)
        } else {
            // a wrong answer picks a new question
            shake += 1
            typed = ""
            a = Int.random(in: 11...49)
            b = Int.random(in: 11...49)
        }
    }
}

// MARK: - S04/S05 Profiles

struct ProfilesView: View {
    @EnvironmentObject var model: AppModel
    @State var nickname = ""
    @State var ageBand = "5-6"
    @State var adding = false

    static let ageBands = ["4-5", "5-6", "6-7"]

    var body: some View {
        ZStack {
            SceneBackground(tint: Theme.gold)
            VStack(spacing: 14) {
                Text(model.data.profiles.isEmpty ? "أنشئ ملف طفلك الأول" : "من يلعب الآن؟")
                    .titleText(26)
                    .foregroundStyle(Theme.night)
                if model.data.profiles.isEmpty || adding {
                    addForm
                } else {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 16) {
                            ForEach(model.data.profiles) { p in profileCard(p) }
                            Button { adding = true } label: {
                                VStack(spacing: 8) {
                                    Image(systemName: "plus.circle.fill").font(.system(size: 44))
                                    Text("طفل جديد").bodyText(17)
                                }
                                .foregroundStyle(Theme.action)
                                .frame(width: 150, height: 170)
                                .background(RoundedRectangle(cornerRadius: Theme.radius).fill(Color.white.opacity(0.7)))
                                .overlay(RoundedRectangle(cornerRadius: Theme.radius)
                                    .stroke(Theme.action.opacity(0.5), style: StrokeStyle(lineWidth: 2, dash: [6, 5])))
                            }
                            .buttonStyle(SoftPressStyle())
                        }
                        .padding(.horizontal, 24)
                    }
                }
            }
            .padding(20)
        }
    }

    private func profileCard(_ p: Profile) -> some View {
        Button {
            model.selectProfile(p.id)
            model.go(model.homeRoute)
        } label: {
            VStack(spacing: 6) {
                CharacterImage(id: p.character.isEmpty ? "barq" : p.character, height: 100)
                Text(p.nickname)
                    .bodyText(20)
                    .foregroundStyle(Theme.ink)
                    .lineLimit(1)
            }
            .frame(width: 150, height: 170)
            .background(RoundedRectangle(cornerRadius: Theme.radius).fill(Theme.cream))
            .overlay(RoundedRectangle(cornerRadius: Theme.radius)
                .stroke(p.id == model.data.activeProfileId ? Theme.goldDeep : Theme.line, lineWidth: 3))
        }
        .buttonStyle(SoftPressStyle())
    }

    private var addForm: some View {
        Card(fill: Theme.cream, stroke: Theme.line, padding: 18) {
            VStack(alignment: .leading, spacing: 12) {
                Text("اسم مستعار (لا تكتب الاسم الكامل)")
                    .font(Theme.parent(16))
                    .foregroundStyle(Theme.neutral)
                TextField("مثلًا: سيف", text: $nickname)
                    .font(Theme.body(20))
                    .textFieldStyle(.roundedBorder)
                    .submitLabel(.done)
                Text("فئة العمر")
                    .font(Theme.parent(16))
                    .foregroundStyle(Theme.neutral)
                Picker("فئة العمر", selection: $ageBand) {
                    ForEach(ProfilesView.ageBands, id: \.self) { band in
                        Text(arabicDigits(band)).tag(band)
                    }
                }
                .pickerStyle(.segmented)
                HStack {
                    if !model.data.profiles.isEmpty {
                        Button("إلغاء") { adding = false }
                            .bodyText(18)
                            .foregroundStyle(Theme.neutral)
                    }
                    Spacer()
                    BigButton(title: "حفظ", symbol: "checkmark", tint: Theme.success) {
                        let p = model.addProfile(nickname: nickname, ageBand: ageBand)
                        model.selectProfile(p.id)
                        nickname = ""
                        adding = false
                        model.go(model.homeRoute)
                    }
                }
            }
            .frame(width: 420)
        }
    }
}

// MARK: - S06 Character choice

struct CharacterChoiceView: View {
    @EnvironmentObject var model: AppModel
    @State var chosen: String? = nil

    var body: some View {
        ZStack {
            SceneBackground(tint: Theme.gold)
            VStack(spacing: 10) {
                HStack(spacing: 40) {
                    ForEach(model.content.index.playable, id: \.self) { cid in
                        Button {
                            chosen = cid
                            model.play(.pick)
                            model.say(model.content.character(cid)?.name ?? cid)
                        } label: {
                            VStack(spacing: 6) {
                                CharacterImage(id: cid, height: 170)
                                Text(model.content.character(cid)?.name ?? cid)
                                    .titleText(26)
                                    .foregroundStyle(Theme.night)
                            }
                            .padding(12)
                            .background(RoundedRectangle(cornerRadius: 28).fill(Color.white.opacity(chosen == cid ? 0.95 : 0.6)))
                            .overlay(RoundedRectangle(cornerRadius: 28)
                                .stroke(chosen == cid ? Theme.goldDeep : Color.clear, lineWidth: 5))
                            .scaleEffect(chosen == cid ? 1.04 : 1)
                        }
                        .buttonStyle(SoftPressStyle())
                    }
                }
                if let c = chosen {
                    BigButton(symbol: "checkmark", tint: Theme.success) {
                        model.setCharacter(c)
                        model.go(model.homeRoute)
                    }
                    .transition(.scale)
                } else {
                    Color.clear.frame(height: Theme.minTarget + 4)
                }
            }
            .padding(16)
            .animation(.spring(response: 0.35, dampingFraction: 0.7), value: chosen)
        }
        // The listen button floats in the top corner so the column fits a landscape iPhone (375 pt).
        .overlay(alignment: .topLeading) {
            IconButton(symbol: "speaker.wave.2.fill", tint: Theme.info, accessibility: "أعد سماع السؤال") { speakPrompt() }
                .padding(16)
        }
        .onAppear { speakPrompt() }
    }

    private func speakPrompt() {
        model.say("اختر صديقك في الرحلة: سيف أم ليلى؟ المس الصورة لتسمع الاسم.")
    }
}

// MARK: - S07 Intro story / S20 Finale

struct StoryView: View {
    enum Mode { case intro, finale }

    @EnvironmentObject var model: AppModel
    let mode: Mode
    @State var index = 0

    private var lines: [StoryLine] {
        let l = mode == .intro ? model.content.index.intro : model.content.index.finale
        if !l.isEmpty { return l }
        return [StoryLine(text: mode == .intro ? "مرحبًا! أنا برق، شرارة المعرفة." : "عاد نوري كاملًا!", character: "barq")]
    }

    var body: some View {
        ZStack {
            if mode == .finale {
                Theme.night.ignoresSafeArea()
            } else {
                SceneBackground(tint: Theme.gold)
            }
            VStack(spacing: 12) {
                HStack {
                    IconButton(symbol: "speaker.wave.2.fill", tint: Theme.info, filled: mode != .finale,
                               accessibility: "اسمع") { speak() }
                    Spacer()
                    Button { finish() } label: {
                        HStack(spacing: 6) {
                            Text("تخطَّ").bodyText(18)
                            Image(systemName: "forward.end.fill")
                        }
                        .foregroundStyle(mode == .finale ? Theme.surface : Theme.action)
                        .frame(minWidth: 90, minHeight: Theme.minTarget)
                    }
                }
                Spacer(minLength: 0)
                HStack(spacing: 20) {
                    if mode == .finale {
                        BarqBoard(size: 200)
                    } else {
                        BarqGlow(fragments: 0, height: 170)
                    }
                    let line = lines[min(index, lines.count - 1)]
                    VStack(alignment: .leading, spacing: 12) {
                        if line.character != "barq" {
                            CharacterImage(id: line.character, height: 70)
                        }
                        Text(line.text)
                            .bodyText(22)
                            .foregroundStyle(mode == .finale ? Theme.surface : Theme.ink)
                            .fixedSize(horizontal: false, vertical: true)
                            .id(index)
                            .transition(.opacity)
                        StepDots(count: lines.count, current: index)
                    }
                    .frame(maxWidth: 440, alignment: .leading)
                }
                Spacer(minLength: 0)
                HStack {
                    Spacer()
                    if mode == .finale {
                        BigButton(symbol: index + 1 < lines.count ? "arrow.forward" : "checkmark",
                                  tint: Theme.spark, ink: Theme.night) { next() }
                    } else {
                        BigButton(symbol: index + 1 < lines.count ? "arrow.forward" : "checkmark",
                                  tint: index + 1 < lines.count ? Theme.action : Theme.success) { next() }
                    }
                }
            }
            .padding(16)
        }
        .onAppear {
            if mode == .finale {
                model.markFinaleSeen()
                model.play(.fragment)
            }
            speak()
        }
    }

    private func speak() {
        let line = lines[min(index, lines.count - 1)]
        model.say(line.text)
    }

    private func next() {
        if index + 1 < lines.count {
            withAnimation(.easeInOut(duration: 0.3)) { index += 1 }
            speak()
        } else {
            finish()
        }
    }

    private func finish() {
        if mode == .intro { model.markIntroSeen() }
        model.go(.map)
    }
}
