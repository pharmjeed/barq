import SwiftUI

// MARK: - §2.5 choose

struct ChooseView: View {
    @ObservedObject var play: LevelPlay
    let spec: ChooseSpec
    let graded: Bool
    @State var wrongShake: [String: Int] = [:]

    private var st: ChooseState {
        if case .choose(let s) = play.state { return s }
        return ChooseState(selected: [], last: nil, submitted: false)
    }

    private var listening: Bool { spec.options.contains { $0.sound != nil } }

    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width
            let h = geo.size.height
            let n = max(spec.options.count, 1)
            let promptH: CGFloat = hasPrompt ? min(88, h * 0.3) : 0
            let cardW = min(190, (w - CGFloat(n + 1) * 14) / CGFloat(n))
            // prompt spacing + «تم» row (spacing + a full 56 pt target) + a small margin
            let promptGap: CGFloat = hasPrompt ? 10 : 0
            let doneRow: CGFloat = spec.multi ? 10 + Theme.minTarget : 0
            let reserve: CGFloat = max(12, promptGap + doneRow + 4)
            let cardH = min(h - promptH - reserve, 210)
            VStack(spacing: 10) {
                if hasPrompt {
                    promptRow(height: promptH)
                }
                HStack(spacing: 14) {
                    ForEach(spec.options) { o in
                        optionCard(o, width: cardW, height: max(cardH, 90))
                    }
                }
                .frame(maxHeight: .infinity)
                if spec.multi {
                    BigButton(title: "تم", symbol: "checkmark", tint: st.selected.isEmpty ? Theme.neutral : Theme.success, height: Theme.minTarget) {
                        submit()
                    }
                    .disabled(st.selected.isEmpty || play.stepSolved)
                }
            }
            .frame(width: w, height: h)
        }
    }

    private var hasPrompt: Bool {
        guard let p = spec.prompt else { return false }
        return !p.tokens.isEmpty || p.sound != nil
    }

    private func promptRow(height: CGFloat) -> some View {
        HStack(spacing: 12) {
            if let sound = spec.prompt?.sound {
                Button {
                    play.model.playSound(sound)
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "ear.fill").font(.system(size: 22, weight: .bold))
                        Text("اسمع مرة أخرى").font(Theme.body(16))
                    }
                    .foregroundStyle(Color.white)
                    .padding(.horizontal, 16)
                    .frame(minHeight: Theme.minTarget)
                    .background(Capsule().fill(Theme.info))
                }
                .buttonStyle(SoftPressStyle())
            }
            ForEach(spec.prompt?.tokens ?? []) { t in
                TokenView(token: t, size: min(height - 10, 70))
                    .onTapGesture { if let s = t.say { play.model.say(s) } }
            }
        }
        .frame(height: height)
    }

    private func optionCard(_ o: ChooseOption, width: CGFloat, height: CGFloat) -> some View {
        let isSelected = st.selected.contains(o.id)
        let isDimmed = play.dimmed.contains(o.id)
        let solvedHere = play.stepSolved && isSelected
        let tokenSize = min(width * 0.62, height * (listening ? 0.42 : 0.55))
        return VStack(spacing: 6) {
            Button {
                tapCard(o)
            } label: {
                VStack(spacing: 4) {
                    if let t = o.token {
                        TokenView(token: t, size: tokenSize)
                    } else {
                        Text(o.say ?? o.id)
                            .font(Theme.title(22))
                            .foregroundStyle(Theme.ink)
                    }
                    if let say = o.say, o.token != nil {
                        Text(say)
                            .font(Theme.body(15))
                            .foregroundStyle(Theme.ink)
                            .lineLimit(2)
                            .minimumScaleFactor(0.6)
                            .multilineTextAlignment(.center)
                    }
                    if listening {
                        Image(systemName: "speaker.wave.2.fill")
                            .font(.system(size: 16))
                            .foregroundStyle(Theme.info)
                    }
                }
                .padding(8)
                .frame(width: width, height: listening ? height - 64 : height)
                .background(RoundedRectangle(cornerRadius: Theme.radius, style: .continuous)
                    .fill(isSelected ? Theme.accentLight : Color.white))
                .overlay(RoundedRectangle(cornerRadius: Theme.radius, style: .continuous)
                    .stroke(solvedHere ? Theme.success : (isSelected ? Theme.gold : Theme.accentLight),
                            lineWidth: solvedHere || isSelected ? 4 : 2))
            }
            .buttonStyle(SoftPressStyle())
            if listening {
                Button {
                    choose(o)
                } label: {
                    Image(systemName: isSelected ? "checkmark.circle.fill" : "checkmark.circle")
                        .font(.system(size: 30, weight: .bold))
                        .foregroundStyle(isSelected ? Theme.success : Theme.action)
                        .frame(width: 58, height: 58)
                        .background(Circle().fill(Color.white))
                        .overlay(Circle().stroke(Theme.action.opacity(0.4), lineWidth: 2))
                }
                .buttonStyle(SoftPressStyle())
                .accessibilityLabel(Text("اختر"))
            }
        }
        .opacity(isDimmed && !isSelected ? 0.35 : 1)
        .modifier(ShakeEffect(shakes: CGFloat(wrongShake[o.id] ?? 0)))
        .animation(.easeInOut(duration: 0.45), value: wrongShake[o.id] ?? 0)
        .pulse(false)
    }

    private func tapCard(_ o: ChooseOption) {
        guard !play.stepSolved else { return }
        if listening {
            // listening games: the card plays its sound; picking is the check mark underneath
            if let s = o.sound { play.model.playSound(s) } else { play.model.say(o.say ?? o.token?.say) }
            return
        }
        if let s = o.sound {
            play.model.playSound(s)
        } else {
            play.model.say(o.say ?? o.token?.say)
        }
        choose(o)
    }

    private func choose(_ o: ChooseOption) {
        guard !play.stepSolved else { return }
        if spec.multi {
            play.apply(.chooseToggle(o.id))
            play.model.play(.pick)
            return
        }
        play.apply(.choosePick(o.id))
        if play.stepSolved { return }
        if graded {
            wrongPick(o)
        }
    }

    private func submit() {
        guard !play.stepSolved else { return }
        play.apply(.chooseSubmit)
        if !play.stepSolved {
            play.model.play(.wobble)
            let line = "قارن مرة أخرى، ثم غيّر اختيارك."
            play.show(line)
            play.model.say(line)
        }
    }

    private func wrongPick(_ o: ChooseOption) {
        wrongShake[o.id, default: 0] += 1
        play.dimmed.insert(o.id)
        play.model.play(.wobble)
        let line = o.reveal ?? "انظر جيدًا، وجرّب اختيارًا آخر."
        play.show(line)
        play.model.say(line)
    }
}

// MARK: - §2.6 tap

struct TapView: View {
    @ObservedObject var play: LevelPlay
    let spec: TapSpec
    @State var lockShake: [String: Int] = [:]

    private var st: TapState {
        if case .tap(let s) = play.state { return s }
        return TapState(states: [:])
    }

    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width
            let h = geo.size.height
            if spec.layout == "grid" {
                let cell = max(44, min(110, w * 0.9 / CGFloat(spec.cols), h / CGFloat(spec.rows)))
                VStack(spacing: 0) {
                    ForEach(0..<spec.rows, id: \.self) { r in
                        HStack(spacing: 0) {
                            ForEach(0..<spec.cols, id: \.self) { c in
                                if let item = spec.items.first(where: { $0.r == r && $0.c == c }) {
                                    itemView(item, size: cell)
                                } else {
                                    Color.clear.frame(width: cell, height: cell)
                                }
                            }
                        }
                    }
                }
                .frame(width: w, height: h)
                .environment(\.layoutDirection, .leftToRight)
            } else {
                let n = max(spec.items.count, 1)
                let cell = max(44, min(130, (w - CGFloat(n + 1) * 10) / CGFloat(n), h * 0.8))
                HStack(spacing: 10) {
                    ForEach(spec.items) { item in itemView(item, size: cell) }
                }
                .frame(width: w, height: h)
            }
        }
    }

    private func isHinted(_ id: String) -> Bool {
        if case .tapItem(let i)? = play.hintMove { return i == id }
        return false
    }

    private func itemView(_ item: TapItem, size: CGFloat) -> some View {
        let idx = st.index(item.id)
        let token = item.states.indices.contains(idx) ? item.states[idx] : item.states[0]
        return Button {
            tap(item)
        } label: {
            ZStack(alignment: .topTrailing) {
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .fill(Color.white.opacity(0.8))
                    .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(Theme.accentLight, lineWidth: 2))
                    .padding(4)
                TokenView(token: token, size: size * 0.72)
                    .frame(width: size, height: size)
                    .id("\(item.id).\(idx)")
                    .transition(.scale.combined(with: .opacity))
                if item.locked {
                    Image(systemName: "lock.fill")
                        .font(.system(size: 13))
                        .foregroundStyle(Theme.neutral)
                        .padding(8)
                }
            }
            .frame(width: size, height: size)
        }
        .buttonStyle(SoftPressStyle())
        .modifier(ShakeEffect(shakes: CGFloat(lockShake[item.id] ?? 0)))
        .animation(.easeInOut(duration: 0.4), value: lockShake[item.id] ?? 0)
        .pulse(isHinted(item.id), cornerRadius: 18)
    }

    private func tap(_ item: TapItem) {
        guard !play.stepSolved else { return }
        if item.locked {
            lockShake[item.id, default: 0] += 1
            play.model.play(.wobble)
            return
        }
        withAnimation(play.reduceMotion ? nil : .spring(response: 0.3, dampingFraction: 0.6)) {
            _ = play.apply(.tap(item.id))
        }
        play.model.play(.tap)
        let idx = st.index(item.id)
        if item.states.indices.contains(idx), let say = item.states[idx].say {
            play.model.say(say)
        }
    }
}
