import SwiftUI

/// §2.4 — program a walker with absolute arrows on an unmirrored grid; «شغّل» walks, «خطوة» steps.
struct PathView: View {
    @ObservedObject var play: LevelPlay
    let spec: PathSpec
    @StateObject var drag = DragModel()
    @State var selectedIndex: Int? = nil
    @State var walker: GridPoint? = nil
    @State var footprints: [GridPoint] = []
    @State var cursor = 0
    @State var running = false
    @State var bumped = false
    @State var shake = 0
    @State var runTask: Task<Void, Never>? = nil

    private var program: [String] {
        if case .path(let s) = play.state { return s.program }
        return spec.program
    }

    static func symbol(_ cmd: String) -> String {
        switch cmd {
        case "up": return "arrow.up"
        case "down": return "arrow.down"
        case "left": return "arrow.left"
        default: return "arrow.right"
        }
    }

    static func emoji(_ cmd: String) -> String {
        switch cmd {
        case "up": return "⬆️"
        case "down": return "⬇️"
        case "left": return "⬅️"
        default: return "➡️"
        }
    }

    var body: some View {
        PlayBoard(drag: drag) {
            GeometryReader { geo in
                let w = geo.size.width
                let h = geo.size.height
                let cell = max(30, min(h / CGFloat(spec.rows), (w * 0.46) / CGFloat(spec.cols), 76))
                HStack(spacing: 16) {
                    board(cell: cell)
                    controls(width: max(200, w - cell * CGFloat(spec.cols) - 16), height: h)
                }
                .frame(width: w, height: h)
            }
        }
        .onAppear { drag.ghostSize = 46 }
        .onChange(of: play.changeCount) { _, _ in
            if !running { resetWalker() }
        }
        .onDisappear { runTask?.cancel() }
    }

    // MARK: board

    private func board(cell: CGFloat) -> some View {
        let walls = spec.wallSet
        let pos = walker ?? spec.start
        return ZStack(alignment: .topLeading) {
            VStack(spacing: 0) {
                ForEach(0..<spec.rows, id: \.self) { r in
                    HStack(spacing: 0) {
                        ForEach(0..<spec.cols, id: \.self) { c in
                            cellView(GridPoint(r: r, c: c), walls: walls, size: cell)
                        }
                    }
                }
            }
            .background(RoundedRectangle(cornerRadius: 8).fill(Color.white.opacity(0.7)))
            Text(spec.actor)
                .font(.system(size: cell * 0.62))
                .frame(width: cell, height: cell)
                .modifier(ShakeEffect(shakes: CGFloat(shake)))
                .offset(x: CGFloat(pos.c) * cell, y: CGFloat(pos.r) * cell)
                .animation(play.reduceMotion ? nil : .easeInOut(duration: 0.35), value: pos)
                .animation(.easeInOut(duration: 0.4), value: shake)
                .allowsHitTesting(false)
        }
        .frame(width: cell * CGFloat(spec.cols), height: cell * CGFloat(spec.rows))
    }

    private func cellView(_ p: GridPoint, walls: Set<GridPoint>, size: CGFloat) -> some View {
        let isWall = walls.contains(p)
        let isTarget = p == spec.target
        let isCheckpoint = spec.checkpoints.contains(p)
        let visited = footprints.contains(p)
        return ZStack {
            Rectangle()
                .fill(isWall ? Color(hex: "#8A6A4A") : ((p.r + p.c) % 2 == 0 ? Color(hex: "#EAF4DD") : Color(hex: "#DCEBCB")))
                .overlay(Rectangle().stroke(Theme.ink.opacity(0.1), lineWidth: 1))
            if isWall {
                Text("🧱").font(.system(size: size * 0.5))
            } else if isTarget {
                if let t = spec.targetToken {
                    TokenView(token: t, size: size * 0.75)
                } else {
                    Text("🏁").font(.system(size: size * 0.55))
                }
            } else if isCheckpoint {
                Text("⭐").font(.system(size: size * 0.5)).opacity(visited ? 0.45 : 1)
            } else if visited && p != spec.start {
                Text("👣").font(.system(size: size * 0.32)).opacity(0.55)
            }
        }
        .frame(width: size, height: size)
    }

    // MARK: controls

    private func controls(width: CGFloat, height: CGFloat) -> some View {
        let chip = min(50, max(36, (width - 5 * 6) / 6))
        return VStack(spacing: 8) {
            programStrip(chip: chip)
            HStack(spacing: 10) {
                ForEach(spec.palette, id: \.self) { cmd in paletteButton(cmd, size: min(60, chip + 10)) }
                if let i = selectedIndex, i < program.count {
                    IconButton(symbol: "trash.fill", tint: Theme.neutral, size: min(56, chip + 6), accessibility: "احذف") {
                        selectedIndex = nil
                        if play.apply(.pathRemoveAt(i)) { play.model.play(.tap) }
                    }
                    .pulse(hintRemoveIndex == i, cornerRadius: min(56, chip + 6) / 2)
                }
            }
            .frame(maxWidth: .infinity)
            .background(RoundedRectangle(cornerRadius: 16).fill(drag.hoverZone == "palette" ? Theme.accentLight : Color.clear))
            .dropZone("palette", drag)
            HStack(spacing: 14) {
                if spec.stepButton {
                    BigButton(title: "خطوة", symbol: "forward.frame.fill", tint: Theme.info, height: Theme.minTarget) { stepOnce() }
                        .disabled(running || play.stepSolved)
                        .environment(\.layoutDirection, .rightToLeft)
                }
                BigButton(title: "شغّل", symbol: "play.fill", tint: Theme.spark, ink: Theme.night, height: Theme.minTarget) { runAll() }
                    .disabled(running || play.stepSolved)
                    .environment(\.layoutDirection, .rightToLeft)
            }
        }
        .frame(width: width, height: height)
    }

    /// Program strip, right-to-left like sequence (index 0 at the right), wrapping by six.
    private func programStrip(chip: CGFloat) -> some View {
        let maxN = max(spec.maxCommands, 1)
        let perRow = 6
        let rows = (maxN + perRow - 1) / perRow
        let hover = drag.hoverZone == "program"
        return VStack(spacing: 6) {
            ForEach(0..<rows, id: \.self) { r in
                HStack(spacing: 6) {
                    ForEach(Array((r * perRow..<min(maxN, (r + 1) * perRow)).reversed()), id: \.self) { i in
                        programChip(i, size: chip)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .trailing)
            }
        }
        .padding(8)
        .background(RoundedRectangle(cornerRadius: 16).fill(hover ? Theme.accentLight : Color.white.opacity(0.75)))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Theme.line, lineWidth: 2))
        .pulse(hintIndex == program.count && play.hintMove != nil, cornerRadius: 16)
        .dropZone("program", drag)
    }

    private var hintIndex: Int? {
        if case .path(let i, _)? = play.hintMove { return i }
        return nil
    }

    private var hintCmd: String? {
        if case .path(_, let c)? = play.hintMove { return c }
        return nil
    }

    /// Hint «remove this command» (the program is longer than any solution can be).
    private var hintRemoveIndex: Int? {
        if case .pathRemove(let i)? = play.hintMove { return i }
        return nil
    }

    private func programChip(_ i: Int, size: CGFloat) -> some View {
        let filled = i < program.count
        let cmd = filled ? program[i] : nil
        let isCursor = running == false && cursor > 0 && i == cursor - 1
        let payload = "chip:\(i)"
        return ZStack {
            RoundedRectangle(cornerRadius: 10, style: .continuous)
                .fill(filled ? (bumped && i == cursor - 1 ? Theme.mismatch.opacity(0.35) : Color.white) : Color.gray.opacity(0.12))
                .overlay(RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .stroke(selectedIndex == i ? Theme.goldDeep : (isCursor ? Theme.info : Theme.ink.opacity(0.25)),
                            style: StrokeStyle(lineWidth: selectedIndex == i || isCursor ? 3 : 1.5, dash: filled ? [] : [5, 4])))
            if let cmd = cmd {
                Image(systemName: PathView.symbol(cmd))
                    .font(.system(size: size * 0.5, weight: .heavy))
                    .foregroundStyle(Theme.action)
            }
        }
        .frame(width: size, height: size)
        .pulse(filled && (hintIndex == i || hintRemoveIndex == i), cornerRadius: 10)
        // One stable zone id per place: DropZone registers its id once, so an id that changed with
        // `filled` stayed stale. Whether the place is filled is decided when the drop happens.
        .dropZone(payload, drag)
        .dragSource(payload, ghost: Token(id: payload, emoji: PathView.emoji(cmd ?? "right")),
                    enabled: filled && !running && !play.stepSolved, drag: drag,
                    onTap: { tapChip(i) }, onDrop: { zone in droppedChip(i, zone: zone) })
    }

    private func paletteButton(_ cmd: String, size: CGFloat) -> some View {
        let payload = "cmd:\(cmd)"
        return Image(systemName: PathView.symbol(cmd))
            .font(.system(size: size * 0.45, weight: .heavy))
            .foregroundStyle(Color.white)
            .frame(width: size, height: size)
            .background(Circle().fill(Theme.action))
            .shadow(color: Color.black.opacity(0.15), radius: 3, y: 2)
            .pulse(hintCmd == cmd, cornerRadius: size / 2)
            .dragSource(payload, ghost: Token(id: payload, emoji: PathView.emoji(cmd)),
                        enabled: !running && !play.stepSolved, drag: drag,
                        onTap: { tapPalette(cmd) }, onDrop: { zone in droppedPalette(cmd, zone: zone) })
            .accessibilityLabel(Text(cmd))
    }

    // MARK: editing

    private func tapChip(_ i: Int) {
        guard !running, !play.stepSolved, i < program.count else { return }
        selectedIndex = selectedIndex == i ? nil : i
        play.model.play(.pick)
    }

    private func tapPalette(_ cmd: String) {
        guard !running, !play.stepSolved else { return }
        if let i = selectedIndex, i < program.count {
            if play.apply(.pathReplaceAt(i, cmd)) { play.model.play(.place) }
            selectedIndex = nil
        } else if program.count < spec.maxCommands {
            if play.apply(.pathAppend(cmd)) { play.model.play(.place) }
        } else {
            play.model.play(.wobble)
        }
    }

    private func droppedPalette(_ cmd: String, zone: String?) {
        guard let zone = zone else { return }
        if zone.hasPrefix("chip:"), let i = Int(zone.dropFirst(5)), i < program.count {
            if play.apply(.pathReplaceAt(i, cmd)) { play.model.play(.place) }
        } else if zone == "program" || zone.hasPrefix("chip:") {
            // an empty place (or the strip): the command is added at the end
            if play.apply(.pathAppend(cmd)) { play.model.play(.place) }
        }
        selectedIndex = nil
    }

    private func droppedChip(_ i: Int, zone: String?) {
        guard let zone = zone, i < program.count else { return }
        if zone == "palette" {
            if play.apply(.pathRemoveAt(i)) { play.model.play(.tap) }
        } else if zone.hasPrefix("chip:"), let j = Int(zone.dropFirst(5)), j < program.count {
            if j != i {
                let cmd = program[i]
                if play.apply(.pathRemoveAt(i)) {
                    play.apply(.pathInsertAt(j, cmd))
                    play.model.play(.place)
                }
            }
        } else if zone == "program" || zone.hasPrefix("chip:") {
            // dropped on an empty place: the command moves to the end of the program
            let cmd = program[i]
            if i != program.count - 1, play.apply(.pathRemoveAt(i)) {
                play.apply(.pathInsertAt(program.count, cmd))
                play.model.play(.place)
            }
        }
        selectedIndex = nil
    }

    // MARK: running

    private func resetWalker() {
        walker = nil
        footprints = []
        cursor = 0
        bumped = false
    }

    private func move(_ cmd: String, from p: GridPoint) -> GridPoint? {
        guard let d = PathSpec.delta(cmd) else { return nil }
        let n = GridPoint(r: p.r + d.dr, c: p.c + d.dc)
        if !spec.isInside(n) || spec.wallSet.contains(n) { return nil }
        return n
    }

    private func stepOnce() {
        guard !running, !play.stepSolved else { return }
        selectedIndex = nil
        if cursor >= program.count || bumped { resetWalker() }
        guard cursor < program.count else { return }
        let p = walker ?? spec.start
        if footprints.isEmpty { footprints = [p] }
        if let n = move(program[cursor], from: p) {
            walker = n
            footprints.append(n)
            cursor += 1
            play.model.play(.step)
            if cursor == program.count { finishWalk() }
        } else {
            cursor += 1
            bump()
        }
    }

    private func runAll() {
        guard !running, !play.stepSolved else { return }
        selectedIndex = nil
        resetWalker()
        running = true
        play.model.play(.run)
        let prog = program
        let reduce = play.reduceMotion
        runTask?.cancel()
        runTask = Task { @MainActor in
            var p = spec.start
            footprints = [p]
            for cmd in prog {
                if !reduce {
                    try? await Task.sleep(nanoseconds: 450_000_000)
                    if Task.isCancelled { return }
                }
                cursor += 1
                guard let n = move(cmd, from: p) else {
                    running = false
                    bump()
                    return
                }
                p = n
                walker = n
                footprints.append(n)
                if !reduce { play.model.play(.step) }
            }
            running = false
            finishWalk()
        }
    }

    private func bump() {
        bumped = true
        shake += 1
        play.model.play(.wobble)
    }

    private func finishWalk() {
        if play.checkRun() { return }
        // stopped somewhere else: show it gently, the child fixes the program
        shake += 1
        play.model.play(.wobble)
    }
}
