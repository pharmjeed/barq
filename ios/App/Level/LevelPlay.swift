import Foundation
import Combine
import SwiftUI

/// Play state of one level: current step, engine state, hints, step completion.
@MainActor
final class LevelPlay: ObservableObject {
    let level: Level
    let model: AppModel

    @Published private(set) var stepIndex = 0
    @Published private(set) var state: StepState
    @Published private(set) var stepSolved = false
    @Published private(set) var hintPresses = 0
    @Published var hintMove: HintMove? = nil
    @Published var message: String? = nil
    @Published var dimmed: Set<String> = []
    /// Increments on every applied action / rejected action (animation triggers).
    @Published private(set) var changeCount = 0
    @Published private(set) var rejectCount = 0
    @Published var paused = false

    private var prediction: (optionId: String, label: String)? = nil
    private var compareMoves: Int? = nil
    private var advanceTask: Task<Void, Never>? = nil
    private var messageTask: Task<Void, Never>? = nil
    private var finished = false

    init(level: Level, model: AppModel) {
        self.level = level
        self.model = model
        if let first = level.steps.first {
            state = Engine.initialState(first)
        } else {
            state = .choose(ChooseState(selected: [], last: nil, submitted: false))
        }
    }

    var step: Step? { level.steps.indices.contains(stepIndex) ? level.steps[stepIndex] : nil }
    var stepCount: Int { level.steps.count }
    var reduceMotion: Bool { model.reduceMotion }

    /// Steps checked by an explicit «run» (path, sequence with run) are not solved on every change.
    var needsRun: Bool {
        guard let step = step else { return false }
        switch step.kind {
        case .path: return true
        case .sequence(let s): return s.run != nil
        default: return false
        }
    }

    // MARK: lifecycle

    func start() {
        model.lastResult = nil
        speakInstruction()
    }

    func speakInstruction() {
        guard let step = step else { return }
        if case .choose(let c) = step.kind, let sound = c.prompt?.sound {
            let extra = c.prompt?.say
            model.say(step.say) { [weak self] in
                guard let self = self else { return }
                if let extra = extra, extra != step.say {
                    self.model.say(extra) { [weak self] in self?.model.playSound(sound) }
                } else {
                    self.model.playSound(sound)
                }
            }
        } else if case .choose(let c) = step.kind, let extra = c.prompt?.say, extra != step.say {
            model.say(step.say + " " + extra)
        } else {
            model.say(step.say)
        }
    }

    func stop() {
        advanceTask?.cancel()
        messageTask?.cancel()
        model.speech.stop()
        saveCompletionIfPending()
    }

    /// The last step is solved but the delayed advance has not run (the child left, restarted, or the
    /// session limit was reached during the short pause): save the completion now (§4), without navigating.
    private func saveCompletionIfPending() {
        guard !finished, stepSolved, stepIndex == level.steps.count - 1 else { return }
        finished = true
        model.saveCompletedLevel(level.id, prediction: prediction, moves: compareMoves)
    }

    // MARK: actions

    @discardableResult
    func apply(_ action: StepAction) -> Bool {
        guard let step = step, !stepSolved, !paused else { return false }
        do {
            let next = try Engine.apply(step, state, action)
            state = next
            changeCount += 1
            hintMove = nil
            if !needsRun && Engine.isSolved(step, state) {
                solveStep()
            }
            return true
        } catch {
            rejectCount += 1
            model.play(.wobble)
            return false
        }
    }

    /// Run button of path / sequence steps: returns true when solved.
    @discardableResult
    func checkRun() -> Bool {
        guard let step = step, !stepSolved else { return false }
        if Engine.isSolved(step, state) {
            solveStep()
            return true
        }
        return false
    }

    var isCurrentlySolved: Bool {
        guard let step = step else { return false }
        return Engine.isSolved(step, state)
    }

    func solveStep() {
        guard let step = step, !stepSolved else { return }
        stepSolved = true
        hintMove = nil
        switch (step.kind, state) {
        case (.choose(let c), .choose(let st)) where !step.graded:
            if let id = st.last ?? st.selected.first {
                let label = c.options.first(where: { $0.id == id })?.displayName ?? id
                prediction = (optionId: id, label: label)
            }
        case (.balance, .balance(let st)):
            if prediction != nil && compareMoves == nil { compareMoves = st.moves }
        case (.path, .path(let st)):
            if prediction != nil && compareMoves == nil { compareMoves = st.program.count }
        default:
            break
        }
        model.play(step.graded ? UISound.success : UISound.pick)
        let delay: UInt64 = reduceMotion ? 900_000_000 : 1_700_000_000
        advanceTask?.cancel()
        advanceTask = Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: delay)
            guard !Task.isCancelled else { return }
            self?.advance()
        }
    }

    private func advance() {
        guard !finished else { return }
        if stepIndex + 1 < level.steps.count {
            stepIndex += 1
            resetStepState()
            speakInstruction()
        } else {
            finished = true
            model.completeLevel(level.id, prediction: prediction, moves: compareMoves)
        }
    }

    private func resetStepState() {
        if let s = step { state = Engine.initialState(s) }
        stepSolved = false
        hintPresses = 0
        hintMove = nil
        dimmed = []
        message = nil
        changeCount += 1
    }

    func restart() {
        advanceTask?.cancel()
        saveCompletionIfPending()
        finished = false
        prediction = nil
        compareMoves = nil
        stepIndex = 0
        resetStepState()
        paused = false
        speakInstruction()
    }

    // MARK: hints (§3)

    func hint() {
        guard let step = step, !stepSolved else { return }
        hintPresses += 1
        model.recordHint(level.id)
        model.play(.hint)
        if hintPresses <= step.hints.count {
            let text = step.hints[hintPresses - 1]
            show(text)
            model.say(text)
            return
        }
        let move = HintAdvisor.move(for: step, state: state, dimmed: dimmed)
        if case .dimOption(let id)? = move {
            dimmed.insert(id)
        }
        hintMove = move
        let text = move == nil ? "جرّب، ثم انظر ماذا تغيّر." : "انظر إلى ما يلمع."
        show(text)
        model.say(text)
    }

    /// Shows a short line (hint, reveal) for a few seconds.
    func show(_ text: String) {
        message = text
        messageTask?.cancel()
        messageTask = Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: 5_000_000_000)
            guard !Task.isCancelled else { return }
            if self?.message == text { self?.message = nil }
        }
    }

    func exitToGame() {
        stop()
        if let g = model.content.gameOf(level: level.id) {
            model.go(.game(g.id))
        } else {
            model.go(.map)
        }
    }
}
