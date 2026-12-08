import SwiftUI

// MARK: - S16 Level success (the effect stays visible, then «التالي» / «رجوع»)

struct LevelSuccessView: View {
    @EnvironmentObject var model: AppModel
    let levelId: String
    @State var burst = false

    var body: some View {
        let level = model.content.level(levelId)
        let game = model.content.gameOf(level: levelId)
        let journeyId = game?.journeyId ?? ""
        let result = model.lastResult?.levelId == levelId ? model.lastResult : nil
        let effect = level?.steps.last?.scene?.emoji ?? game?.icon ?? "✨"
        ZStack {
            SceneBackground(tint: model.journeyColor(journeyId))
            VStack(spacing: 12) {
                Spacer(minLength: 0)
                HStack(spacing: 24) {
                    CharacterImage(id: model.playerCharacter, height: 150)
                    VStack(spacing: 10) {
                        Text(effect).font(.system(size: 64))
                        Text(level?.success ?? "أحسنت!")
                            .titleText(24)
                            .foregroundStyle(Theme.night)
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                        if let text = result?.predictionText {
                            Text(text)
                                .bodyText(18)
                                .foregroundStyle(Theme.info)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 6)
                                .background(Capsule().fill(Theme.cream))
                        }
                    }
                    .frame(maxWidth: 460)
                    CharacterImage(id: model.content.journey(journeyId)?.guides.first ?? "barq", height: 120)
                }
                Spacer(minLength: 0)
                HStack(spacing: 20) {
                    BigButton(title: "التالي", symbol: "arrow.forward", tint: Theme.gold, ink: Theme.night) {
                        model.nextAfterSuccess(levelId)
                    }
                    BigButton(symbol: "square.grid.2x2.fill", tint: Theme.action) {
                        model.backAfterSuccess(levelId)
                    }
                    .accessibilityLabel(Text("رجوع"))
                }
            }
            .padding(16)
            SparkBurst(active: burst, reduceMotion: model.reduceMotion)
        }
        .contentShape(Rectangle())
        .onTapGesture { burst = false }
        .onAppear {
            burst = true
            model.play(.success)
            var line = level?.success ?? "أحسنت!"
            if let t = result?.predictionText { line += " " + t }
            model.say(line)
        }
    }
}

// MARK: - S17 Spark (once)

struct SparkView: View {
    @EnvironmentObject var model: AppModel
    let gameId: String
    @State var arrived = false

    var body: some View {
        let game = model.content.game(gameId)
        ZStack {
            Theme.night.ignoresSafeArea()
            VStack(spacing: 14) {
                HStack(spacing: 30) {
                    VStack(spacing: 6) {
                        Text(game?.icon ?? "🎲").font(.system(size: 56))
                        Text(game?.title ?? "")
                            .titleText(24)
                            .foregroundStyle(Theme.surface)
                    }
                    // the spark leaves the game (left) and lands on Barq (right, ~150 pt away)
                    Text("✨")
                        .font(.system(size: 64))
                        .scaleEffect(arrived ? 0.5 : 1)
                        .offset(x: arrived ? 150 : -20)
                        .opacity(arrived ? 0.3 : 1)
                        .zIndex(1)
                    BarqGlow(fragments: model.fragmentCount, height: 150)
                }
                .environment(\.layoutDirection, .leftToRight)
                Text("عادت شرارة إلى برق!")
                    .titleText(30)
                    .foregroundStyle(Theme.spark)
                BigButton(symbol: "arrow.forward", tint: Theme.spark, ink: Theme.night) { model.advanceCelebration() }
            }
            SparkBurst(active: true, reduceMotion: model.reduceMotion)
        }
        .contentShape(Rectangle())
        .onTapGesture { model.advanceCelebration() }
        .onAppear {
            model.play(.spark)
            model.say("عادت شرارة إلى برق!")
            if model.reduceMotion {
                arrived = true
            } else {
                withAnimation(.easeInOut(duration: 1.4)) { arrived = true }
            }
        }
    }
}

// MARK: - S18 Fragment (once, Barq glows brighter)

struct FragmentView: View {
    @EnvironmentObject var model: AppModel
    let journeyId: String

    var body: some View {
        let journey = model.content.journey(journeyId)
        ZStack {
            Theme.night.ignoresSafeArea()
            HStack(spacing: 30) {
                BarqBoard(size: 250, highlight: journeyId)
                VStack(spacing: 14) {
                    Text(journey?.icon ?? "✨").font(.system(size: 54))
                    Text("أضاءت قطعة جديدة! برق يلمع أكثر.")
                        .titleText(26)
                        .foregroundStyle(Theme.spark)
                        .multilineTextAlignment(.center)
                    Text("\(arabicDigits(model.fragmentCount)) / \(arabicDigits(14))")
                        .titleText(24)
                        .foregroundStyle(Theme.surface)
                    BigButton(symbol: "arrow.forward", tint: Theme.spark, ink: Theme.night) { model.advanceCelebration() }
                }
                .frame(maxWidth: 380)
            }
            SparkBurst(active: true, reduceMotion: model.reduceMotion)
        }
        .onAppear {
            model.play(.fragment)
            model.say("أضاءت قطعة جديدة! برق يلمع أكثر.")
        }
    }
}

// MARK: - S19 Barq board

struct BoardView: View {
    @EnvironmentObject var model: AppModel

    var body: some View {
        ZStack {
            Theme.night.ignoresSafeArea()
            VStack(spacing: 8) {
                ChildTopBar(back: { model.go(.map) }, listen: { speak() }, onDark: true) {
                    EmptyView()
                }
                .environment(\.colorScheme, .dark)
                HStack(spacing: 30) {
                    BarqBoard(size: 250)
                    VStack(spacing: 12) {
                        Text("\(arabicDigits(model.fragmentCount)) / \(arabicDigits(14))")
                            .titleText(34)
                            .foregroundStyle(Theme.spark)
                        let ids = model.content.journeyOrder
                        LazyVGrid(columns: Array(repeating: GridItem(.fixed(44), spacing: 6), count: 7), spacing: 6) {
                            ForEach(ids, id: \.self) { jid in
                                let lit = model.progress.fragments.contains(ProgressRules.fragmentId(jid))
                                Text(model.content.journey(jid)?.icon ?? "✨")
                                    .font(.system(size: 24))
                                    .frame(width: 44, height: 44)
                                    .background(Circle().fill(lit ? model.journeyColor(jid) : Color.white.opacity(0.12)))
                                    .opacity(lit ? 1 : 0.45)
                            }
                        }
                        if model.finaleAvailable {
                            BigButton(title: "الخاتمة", symbol: "sparkles", tint: Theme.spark, ink: Theme.night) { model.go(.finale) }
                        }
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(14)
        }
        .onAppear { speak() }
    }

    private func speak() {
        model.say("أضأت \(arabicDigits(model.fragmentCount)) قطع من أربع عشرة.")
    }
}

// MARK: - S21 Friends

struct FriendsView: View {
    @EnvironmentObject var model: AppModel
    @State var selected: String? = nil

    var body: some View {
        ZStack {
            SceneBackground(tint: Color(hex: "#A98FDD"))
            VStack(spacing: 8) {
                ChildTopBar(back: { model.go(.map) }, listen: nil) {
                    Text("الأصدقاء")
                        .titleText(24)
                        .foregroundStyle(Theme.night)
                }
                HStack(alignment: .top, spacing: 14) {
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 5), spacing: 8) {
                        ForEach(model.content.index.characters) { c in
                            Button {
                                selected = c.id
                                model.play(.tap)
                                model.say(c.name + ". " + c.role)
                            } label: {
                                VStack(spacing: 2) {
                                    CharacterImage(id: c.id, height: 70)
                                    Text(c.name)
                                        .bodyText(15)
                                        .foregroundStyle(Theme.ink)
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 6)
                                .background(RoundedRectangle(cornerRadius: 16).fill(Color.white.opacity(selected == c.id ? 1 : 0.7)))
                                .overlay(RoundedRectangle(cornerRadius: 16).stroke(selected == c.id ? Color(hex: c.color) : Color.clear, lineWidth: 3))
                            }
                            .buttonStyle(SoftPressStyle())
                        }
                    }
                    if let id = selected, let c = model.content.character(id) {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(c.name).titleText(24).foregroundStyle(Color(hex: c.color))
                            Text(c.role).bodyText(17).foregroundStyle(Theme.ink)
                            Text(c.about)
                                .bodyText(15)
                                .foregroundStyle(Theme.ink.opacity(0.85))
                                .fixedSize(horizontal: false, vertical: true)
                            IconButton(symbol: "speaker.wave.2.fill", tint: Theme.info, accessibility: "اسمع") {
                                model.say(c.name + ". " + c.role + ". " + c.about)
                            }
                        }
                        .padding(12)
                        .frame(width: 240)
                        .background(RoundedRectangle(cornerRadius: Theme.radius).fill(Theme.cream))
                        .overlay(RoundedRectangle(cornerRadius: Theme.radius).stroke(Theme.line, lineWidth: 2))
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(12)
        }
        .onAppear { model.say("هؤلاء أصدقاء برق. المس صديقًا لتسمع عنه.") }
    }
}

// MARK: - S23 Goodbye (session limit)

struct GoodbyeView: View {
    @EnvironmentObject var model: AppModel
    @State var wave = false

    var body: some View {
        ZStack {
            Theme.night.ignoresSafeArea()
            VStack(spacing: 16) {
                HStack(spacing: 20) {
                    BarqGlow(fragments: model.fragmentCount, height: 150)
                    Text("👋")
                        .font(.system(size: 60))
                        .rotationEffect(.degrees(wave ? 18 : -12), anchor: .bottom)
                }
                Text("انتهى وقت اللعب اليوم. حفظنا كل ما فعلت. إلى اللقاء!")
                    .titleText(26)
                    .foregroundStyle(Theme.surface)
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: 560)
                Button {
                    model.go(.gate(.extendSession))
                } label: {
                    Text("للكبار")
                        .font(Theme.parent(16))
                        .foregroundStyle(Theme.surface.opacity(0.75))
                        .frame(minWidth: 90, minHeight: 44)
                }
            }
        }
        .onAppear {
            model.say("انتهى وقت اللعب اليوم. حفظنا كل ما فعلت. إلى اللقاء!")
            guard !model.reduceMotion else { return }
            withAnimation(.easeInOut(duration: 0.6).repeatCount(6, autoreverses: true)) { wave = true }
        }
    }
}
