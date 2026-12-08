import SwiftUI

/// §2.3 — order things in a strip; index 0 is drawn at the RIGHT and the strip fills leftwards.
struct SequenceView: View {
    @ObservedObject var play: LevelPlay
    let spec: SequenceSpec
    @StateObject var drag = DragModel()
    @State var selected: String? = nil      // "tok:<id>" | "pos:<i>"
    @State var actorIndex: Int = -1         // -1 = waiting at the right of index 0
    @State var stopIndex: Int? = nil
    @State var running = false
    @State var runTask: Task<Void, Never>? = nil
    @State var shake = 0

    private var st: SequenceState {
        if case .sequence(let s) = play.state { return s }
        return SequenceState(positions: [String?](repeating: nil, count: spec.length))
    }

    private var tokens: [String: Token] { spec.tokensById }

    var body: some View {
        PlayBoard(drag: drag) {
            GeometryReader { geo in
                let w = geo.size.width
                let h = geo.size.height
                let gap: CGFloat = 8
                let usable: CGFloat = w * 0.86 - CGFloat(spec.length - 1) * gap
                let fit: CGFloat = usable / CGFloat(spec.length + 1)
                let cell: CGFloat = max(40, min(88, fit, h * 0.34))
                let trayH = min(84, h * 0.3)
                VStack(spacing: 8) {
                    HStack(spacing: 14) {
                        if let run = spec.run {
                            runButton(run)
                        }
                        strip(cell: cell, gap: gap)
                    }
                    .frame(maxHeight: .infinity)
                    tray(height: trayH)
                        .frame(height: trayH)
                }
                .frame(width: w, height: h)
            }
        }
        .onChange(of: play.changeCount) { _, _ in
            if !running {
                stopIndex = nil
                actorIndex = -1
            }
        }
        .onDisappear { runTask?.cancel() }
    }

    // MARK: strip

    private func strip(cell: CGFloat, gap: CGFloat) -> some View {
        let n = spec.length
        let stripW = CGFloat(n) * cell + CGFloat(n - 1) * gap
        let totalW = stripW + (spec.run != nil ? cell * 0.9 : 0)
        let baseY = cell * 0.75 + cell / 2
        return ZStack(alignment: .topLeading) {
            HStack(spacing: gap) {
                ForEach(Array((0..<n).reversed()), id: \.self) { i in
                    position(i, size: cell)
                }
            }
            .position(x: stripW / 2, y: baseY)
            if let run = spec.run {
                Text(run.actor)
                    .font(.system(size: cell * 0.5))
                    .position(x: actorX(cell: cell, gap: gap, stripW: stripW), y: cell * 0.38)
                    .modifier(ShakeEffect(shakes: CGFloat(shake)))
                    .animation(.easeInOut(duration: 0.4), value: shake)
            }
        }
        .frame(width: totalW, height: cell * 1.75)
    }

    private func actorX(cell: CGFloat, gap: CGFloat, stripW: CGFloat) -> CGFloat {
        if actorIndex < 0 { return stripW + cell * 0.45 }
        return stripW - (CGFloat(actorIndex) + 0.5) * cell - CGFloat(actorIndex) * gap
    }

    private func position(_ i: Int, size: CGFloat) -> some View {
        let id = st.positions.indices.contains(i) ? st.positions[i] : nil
        let fixed = spec.fixedIndices.contains(i)
        let payload = "pos:\(i)"
        let hover = drag.hoverZone == payload
        return ZStack {
            SlotFrame(color: fixed ? Theme.accentLight : Color.white,
                      highlighted: hover || selected == payload || isHintedIndex(i),
                      mismatch: stopIndex == i,
                      dashed: id == nil, cornerRadius: 14)
            if let id = id {
                let token = tokens[id] ?? Token(id: id, shape: "circle")
                TokenView(token: token, size: size * 0.8)
                    .dragSource(payload, ghost: token, enabled: !fixed && !play.stepSolved && !running, drag: drag,
                                onTap: { tapPosition(i) }, onDrop: { zone in dropped(payload, zone: zone) })
            }
        }
        .frame(width: size, height: size)
        .contentShape(Rectangle())
        .onTapGesture { tapPosition(i) }
        .pulse(isHintedIndex(i), cornerRadius: 14)
        .dropZone(payload, drag)
    }

    private func runButton(_ run: SequenceRun) -> some View {
        Button { startRun() } label: {
            VStack(spacing: 2) {
                Image(systemName: "play.fill").font(.system(size: 24, weight: .bold))
                Text(run.label)
                    .bodyText(15)
                    .environment(\.layoutDirection, .rightToLeft)
            }
            .foregroundStyle(running ? Color.white : Theme.night)
            .frame(width: 76, height: 76)
            .background(Circle().fill(running ? Theme.neutral : Theme.spark))
        }
        .buttonStyle(SoftPressStyle())
        .disabled(running || play.stepSolved)
        .accessibilityLabel(Text(run.label))
    }

    // MARK: tray / palette

    private func tray(height: CGFloat) -> some View {
        let placed = Set(st.positions.compactMap { $0 })
        let items: [Token] = spec.isPalette ? spec.palette : spec.tray.filter { !placed.contains($0.id) }
        let size = min(height - 16, 62)
        let hover = drag.hoverZone == "tray"
        return HStack(spacing: 10) {
            ForEach(Array(items.reversed())) { t in
                let payload = "tok:\(t.id)"
                TokenView(token: t, size: size)
                    .overlay(Circle().stroke(selected == payload ? Theme.goldDeep : Color.clear, lineWidth: 4))
                    .scaleEffect(selected == payload ? 1.1 : 1)
                    .pulse(isHintedToken(t.id), cornerRadius: size / 2)
                    .dragSource(payload, ghost: t, enabled: !play.stepSolved && !running, drag: drag,
                                onTap: { tapTrayToken(t.id) }, onDrop: { zone in dropped(payload, zone: zone) })
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(RoundedRectangle(cornerRadius: Theme.radius).fill(hover ? Theme.accentLight : Color.white.opacity(0.7)))
        .overlay(RoundedRectangle(cornerRadius: Theme.radius).stroke(Theme.line, lineWidth: 2))
        .contentShape(Rectangle())
        .onTapGesture { tapTray() }
        .dropZone("tray", drag)
    }

    // MARK: hints

    private func isHintedIndex(_ i: Int) -> Bool {
        if case .sequence(_, let idx)? = play.hintMove { return idx == i }
        return false
    }

    private func isHintedToken(_ id: String) -> Bool {
        if case .sequence(let t, _)? = play.hintMove { return t == id }
        return false
    }

    // MARK: actions

    private func tapTrayToken(_ id: String) {
        guard !play.stepSolved, !running else { return }
        let payload = "tok:\(id)"
        selected = selected == payload ? nil : payload
        if selected != nil {
            play.model.play(.pick)
            if let say = tokens[id]?.say { play.model.say(say) }
        }
    }

    private func tapPosition(_ i: Int) {
        guard !play.stepSolved, !running else { return }
        let payload = "pos:\(i)"
        if let sel = selected {
            if sel == payload { selected = nil; return }
            perform(sel, to: payload)
            selected = nil
            return
        }
        let filled = st.positions.indices.contains(i) && st.positions[i] != nil
        if filled && !spec.fixedIndices.contains(i) {
            selected = payload
            play.model.play(.pick)
            if let id = st.positions[i], let say = tokens[id]?.say { play.model.say(say) }
        }
    }

    private func tapTray() {
        guard let sel = selected, sel.hasPrefix("pos:") else { return }
        perform(sel, to: "tray")
        selected = nil
    }

    private func dropped(_ payload: String, zone: String?) {
        guard let zone = zone, zone != payload else { return }
        perform(payload, to: zone)
        selected = nil
    }

    private func perform(_ source: String, to target: String) {
        if source.hasPrefix("tok:") {
            let id = String(source.dropFirst(4))
            guard target.hasPrefix("pos:"), let i = Int(target.dropFirst(4)) else { return }
            if play.apply(.sequencePlace(token: id, index: i)) { play.model.play(.place) }
        } else if source.hasPrefix("pos:"), let from = Int(source.dropFirst(4)) {
            guard st.positions.indices.contains(from), let id = st.positions[from] else { return }
            if target == "tray" {
                if play.apply(.sequenceClear(index: from)) { play.model.play(.tap) }
            } else if target.hasPrefix("pos:"), let to = Int(target.dropFirst(4)), to != from {
                if spec.isPalette {
                    if play.apply(.sequencePlace(token: id, index: to)) {
                        play.apply(.sequenceClear(index: from))
                        play.model.play(.place)
                    }
                } else {
                    let occupant = st.positions.indices.contains(to) ? st.positions[to] : nil
                    if play.apply(.sequencePlace(token: id, index: to)) {
                        // swap: the old occupant takes the freed place
                        if let o = occupant, o != id, st.positions[from] == nil {
                            play.apply(.sequencePlace(token: o, index: from))
                        }
                        play.model.play(.place)
                    }
                }
            }
        }
    }

    // MARK: run (the actor walks from index 0 and stops where the order breaks)

    private func startRun() {
        guard !running, !play.stepSolved else { return }
        running = true
        stopIndex = nil
        selected = nil
        play.model.play(.run)
        let breakAt = Engine.sequenceBreakIndex(spec, st)
        let last = breakAt ?? (spec.length - 1)
        let reduce = play.reduceMotion
        runTask?.cancel()
        runTask = Task { @MainActor in
            if reduce {
                actorIndex = last
            } else {
                for i in 0...max(last, 0) {
                    withAnimation(.easeInOut(duration: 0.35)) { actorIndex = i }
                    play.model.play(.step)
                    try? await Task.sleep(nanoseconds: 420_000_000)
                    if Task.isCancelled { return }
                }
            }
            running = false
            if breakAt == nil, play.checkRun() {
                return
            }
            stopIndex = breakAt ?? last
            shake += 1
            play.model.play(.wobble)
        }
    }
}
