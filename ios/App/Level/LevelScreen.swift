import SwiftUI

// MARK: - S13–S15 Level

struct LevelScreen: View {
    @EnvironmentObject var model: AppModel
    let levelId: String

    var body: some View {
        if let level = model.content.level(levelId), !level.steps.isEmpty {
            LevelPlayView(level: level, model: model)
        } else {
            ZStack {
                SceneBackground(tint: Theme.gold)
                MissingContentView { model.go(.map) }
            }
        }
    }
}

struct LevelPlayView: View {
    @StateObject var play: LevelPlay
    @EnvironmentObject var model: AppModel
    @State var solvedFlash = false

    init(level: Level, model: AppModel) {
        _play = StateObject(wrappedValue: LevelPlay(level: level, model: model))
    }

    private var journeyId: String { model.content.gameOf(level: play.level.id)?.journeyId ?? "" }

    private var guide: String {
        model.content.journey(journeyId)?.guides.first ?? "barq"
    }

    var body: some View {
        ZStack {
            SceneBackground(tint: model.journeyColor(journeyId))
            VStack(spacing: 6) {
                topBar
                // The play board: a light stage inside the world, so the pieces keep their contrast.
                VStack(spacing: 4) {
                    if let step = play.step, step.scene != nil || !step.legend.isEmpty {
                        sceneRow(step)
                    }
                    stepArea
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .padding(.horizontal, 6)
                }
                .padding(.horizontal, 6)
                .padding(.vertical, 4)
                .background(RoundedRectangle(cornerRadius: 24, style: .continuous)
                    .fill(LinearGradient(colors: [model.journeyColor(journeyId).opacity(0.04), model.journeyColor(journeyId).opacity(0.2)],
                                         startPoint: .top, endPoint: .bottom)))
                .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Theme.surface))
                .background(RoundedRectangle(cornerRadius: 24, style: .continuous)
                    .fill(Color.black.opacity(0.25)).offset(y: 4))
                .overlay(RoundedRectangle(cornerRadius: 24, style: .continuous).stroke(Color.white, lineWidth: 4))
            }
            .padding(.horizontal, 10)
            .padding(.top, 4)
            .padding(.bottom, 8)
            if let text = play.message {
                VStack {
                    Spacer()
                    HintBubble(text: text)
                        .padding(.bottom, 6)
                        .onTapGesture { play.message = nil }
                }
                .transition(.opacity)
            }
            SparkBurst(active: solvedFlash, reduceMotion: play.reduceMotion)
            if play.paused {
                pauseSheet
            }
        }
        .animation(.easeInOut(duration: 0.25), value: play.message)
        .onAppear { play.start() }
        .onDisappear { play.stop() }
        .onChange(of: play.stepSolved) { _, solved in
            solvedFlash = solved
        }
    }

    // MARK: top bar: pause (home), «أعد سماع السؤال», instruction, step dots, «تلميح»

    private var topBar: some View {
        HStack(spacing: 10) {
            IconButton(symbol: "pause.fill", tint: Theme.action, accessibility: "توقف") {
                play.model.speech.stop()
                play.paused = true
            }
            IconButton(symbol: "speaker.wave.2.fill", tint: Theme.info, accessibility: "أعد سماع السؤال") {
                play.speakInstruction()
            }
            InstructionBubble(character: guide, text: play.step?.say ?? "", compact: true)
                .frame(maxWidth: .infinity, alignment: .leading)
            StepDots(count: play.stepCount, current: play.stepIndex)
            IconButton(symbol: "lightbulb.fill", tint: Theme.spark, ink: Theme.night, accessibility: "تلميح") {
                play.hint()
            }
            .disabled(play.stepSolved)
        }
        .frame(height: 62)
    }

    private func sceneRow(_ step: Step) -> some View {
        HStack(spacing: 12) {
            if let scene = step.scene {
                HStack(spacing: 6) {
                    if let e = scene.emoji { Text(e).font(.system(size: 22)) }
                    if let c = scene.caption {
                        Text(c)
                            .bodyText(14)
                            .foregroundStyle(Theme.ink.opacity(0.8))
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                    }
                }
            }
            Spacer(minLength: 4)
            if !step.legend.isEmpty {
                HStack(spacing: 10) {
                    ForEach(Array(step.legend.enumerated()), id: \.offset) { _, entry in
                        HStack(spacing: 4) {
                            TokenView(token: entry.left, size: 26)
                            Image(systemName: "arrow.left.and.right")
                                .font(.system(size: 11, weight: .bold))
                                .foregroundStyle(Theme.neutral)
                            TokenView(token: entry.right, size: 26)
                        }
                        .environment(\.layoutDirection, .leftToRight)
                    }
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 3)
                .background(Capsule().fill(Theme.cream.opacity(0.9)))
                .overlay(Capsule().stroke(Theme.line, lineWidth: 2))
            }
        }
        .frame(height: 34)
    }

    @ViewBuilder
    private var stepArea: some View {
        if let step = play.step {
            Group {
                switch step.kind {
                case .balance(let s): BalanceView(play: play, spec: s)
                case .place(let s): PlaceView(play: play, spec: s)
                case .sequence(let s): SequenceView(play: play, spec: s)
                case .path(let s): PathView(play: play, spec: s)
                case .choose(let s): ChooseView(play: play, spec: s, graded: step.graded)
                case .tap(let s): TapView(play: play, spec: s)
                case .experiment(let s): ExperimentView(play: play, spec: s)
                }
            }
            .id("step.\(play.stepIndex).\(play.level.id)")
            .transition(.opacity)
        }
    }

    // MARK: pause sheet: continue / restart level / exit

    private var pauseSheet: some View {
        ZStack {
            Color.black.opacity(0.35)
                .ignoresSafeArea()
                .onTapGesture { play.paused = false }
            HStack(spacing: 28) {
                pauseButton("play.fill", "تابع", Theme.success) { play.paused = false }
                pauseButton("arrow.counterclockwise", "أعد المحاولة", Theme.info) { play.restart() }
                pauseButton("house.fill", "خروج", Theme.action) { play.exitToGame() }
            }
            .padding(28)
            .background(RoundedRectangle(cornerRadius: 28).fill(Theme.surface))
        }
    }

    private func pauseButton(_ symbol: String, _ title: String, _ tint: Color, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 8) {
                Image(systemName: symbol)
                    .font(.system(size: 34, weight: .bold))
                    .foregroundStyle(Color.white)
                    .frame(width: 84, height: 84)
                    .background(Circle().fill(tint))
                Text(title)
                    .bodyText(16)
                    .foregroundStyle(Theme.ink)
            }
        }
        .buttonStyle(SoftPressStyle())
    }
}
