import SwiftUI

/// §2.2 — put tokens into slots on a grid (screen geometry) or into bins (right-to-left).
struct PlaceView: View {
    @ObservedObject var play: LevelPlay
    let spec: PlaceSpec
    @StateObject var drag = DragModel()
    @State var selected: String? = nil
    @State var shake = 0

    private var st: PlaceState {
        if case .place(let s) = play.state { return s }
        return PlaceState(slots: [:])
    }

    private var tokens: [String: Token] { spec.tokensById }
    private var mismatched: Set<String> { Set(Engine.placeMismatches(spec, st)) }

    var body: some View {
        PlayBoard(drag: drag) {
            GeometryReader { geo in
                let trayH: CGFloat = min(84, geo.size.height * 0.3)
                let boardH = geo.size.height - trayH - 10
                VStack(spacing: 10) {
                    Group {
                        if spec.layout == "bins" {
                            bins(width: geo.size.width, height: boardH)
                        } else {
                            grid(width: geo.size.width, height: boardH)
                        }
                    }
                    .frame(width: geo.size.width, height: boardH)
                    tray(height: trayH)
                        .frame(width: geo.size.width, height: trayH)
                }
            }
        }
    }

    // MARK: grid layout

    private func grid(width: CGFloat, height: CGFloat) -> some View {
        let b = spec.board
        let cell = max(30, min(width * 0.9 / CGFloat(b.cols), height / CGFloat(b.rows), 92))
        let slotAt: [GridPoint: PlaceSlot] = Dictionary(spec.slots.map { (GridPoint(r: $0.r, c: $0.c), $0) },
                                                        uniquingKeysWith: { a, _ in a })
        let cellAt: [GridPoint: BoardCell] = Dictionary(b.cells.map { (GridPoint(r: $0.r, c: $0.c), $0) },
                                                        uniquingKeysWith: { a, _ in a })
        return ZStack {
            VStack(spacing: 0) {
                ForEach(0..<b.rows, id: \.self) { r in
                    HStack(spacing: 0) {
                        ForEach(0..<b.cols, id: \.self) { c in
                            let p = GridPoint(r: r, c: c)
                            if let slot = slotAt[p] {
                                slotView(slot, size: cell, cellColor: cellAt[p]?.color)
                            } else {
                                decorCell(cellAt[p], size: cell)
                            }
                        }
                    }
                }
            }
            .background(RoundedRectangle(cornerRadius: 10).fill(Color.white.opacity(0.6)))
            if b.axis == "vertical" {
                Rectangle()
                    .fill(Theme.ink.opacity(0.55))
                    .frame(width: 3, height: cell * CGFloat(b.rows) + 16)
                    .allowsHitTesting(false)
            } else if b.axis == "horizontal" {
                Rectangle()
                    .fill(Theme.ink.opacity(0.55))
                    .frame(width: cell * CGFloat(b.cols) + 16, height: 3)
                    .allowsHitTesting(false)
            }
        }
        .frame(width: width, height: height)
    }

    private func decorCell(_ cell: BoardCell?, size: CGFloat) -> some View {
        ZStack {
            Rectangle()
                .fill(cell?.color.map { Color(hex: $0) } ?? Color.white.opacity(0.5))
                .overlay(Rectangle().stroke(Theme.ink.opacity(0.12), lineWidth: 1))
            if let t = cell?.token {
                TokenView(token: t, size: size * 0.7)
            }
        }
        .frame(width: size, height: size)
    }

    // MARK: bins layout (right-to-left order of the array)

    private func bins(width: CGFloat, height: CGFloat) -> some View {
        let n = max(spec.slots.count, 1)
        let binW = min(230, (width - CGFloat(n - 1) * 12) / CGFloat(n))
        return HStack(spacing: 12) {
            ForEach(Array(spec.slots.reversed())) { slot in
                binView(slot, width: binW, height: height)
            }
        }
        .frame(width: width, height: height)
    }

    private func binView(_ slot: PlaceSlot, width: CGFloat, height: CGFloat) -> some View {
        let ids = st.tokens(in: slot.id)
        let tokenSize = min(56, max(34, width / 3.4))
        let perRow = max(1, Int((width - 12) / (tokenSize + 4)))
        let rows = ids.isEmpty ? 0 : (ids.count + perRow - 1) / perRow
        let hover = drag.hoverZone == "slot.\(slot.id)"
        return VStack(spacing: 4) {
            if let label = slot.label {
                Text(label)
                    .font(Theme.body(15))
                    .foregroundStyle(Theme.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                    .environment(\.layoutDirection, .rightToLeft)
            }
            VStack(spacing: 4) {
                ForEach(0..<rows, id: \.self) { r in
                    HStack(spacing: 4) {
                        ForEach(Array(ids.dropFirst(r * perRow).prefix(perRow)), id: \.self) { tid in
                            placedToken(tid, size: tokenSize)
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            Text(arabicDigits(ids.count))
                .font(.system(size: 15, weight: .heavy, design: .rounded))
                .foregroundStyle(Theme.ink)
                .frame(minWidth: 26, minHeight: 22)
                .background(Capsule().fill(Color.white.opacity(0.9)))
        }
        .padding(8)
        .frame(width: width, height: height)
        .background(SlotFrame(color: slot.color.map { Color(hex: $0) } ?? Color.white,
                              highlighted: hover || isHintedSlot(slot.id),
                              mismatch: ids.contains { mismatched.contains($0) },
                              dashed: false, cornerRadius: 18))
        .contentShape(Rectangle())
        .onTapGesture { tapSlot(slot.id) }
        .pulse(isHintedSlot(slot.id), cornerRadius: 18)
        .dropZone("slot.\(slot.id)", drag)
    }

    // MARK: slots, tokens, tray

    private func slotView(_ slot: PlaceSlot, size: CGFloat, cellColor: String?) -> some View {
        let ids = st.tokens(in: slot.id)
        let hover = drag.hoverZone == "slot.\(slot.id)"
        let inner = ids.count <= 1 ? size * 0.78 : size * 0.78 / CGFloat(min(ids.count, 3)) + 4
        return ZStack {
            Rectangle()
                .fill(cellColor.map { Color(hex: $0).opacity(0.25) } ?? Color.white.opacity(0.5))
            SlotFrame(color: slot.color.map { Color(hex: $0) } ?? Color.white,
                      highlighted: hover || isHintedSlot(slot.id),
                      mismatch: ids.contains { mismatched.contains($0) },
                      dashed: ids.isEmpty, cornerRadius: 10)
                .padding(3)
            HStack(spacing: 0) {
                ForEach(ids, id: \.self) { tid in placedToken(tid, size: inner) }
            }
            if ids.isEmpty, let label = slot.label {
                Text(label)
                    .font(.system(size: size * 0.22, weight: .bold, design: .rounded))
                    .foregroundStyle(Theme.ink.opacity(0.6))
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                    .allowsHitTesting(false)
            }
        }
        .frame(width: size, height: size)
        .contentShape(Rectangle())
        .onTapGesture { tapSlot(slot.id) }
        .pulse(isHintedSlot(slot.id), cornerRadius: 10)
        .dropZone("slot.\(slot.id)", drag)
    }

    private func placedToken(_ tid: String, size: CGFloat) -> some View {
        let token = tokens[tid] ?? Token(id: tid, shape: "circle")
        let fixed = spec.fixedIds.contains(tid)
        let bad = mismatched.contains(tid)
        return TokenView(token: token, size: size)
            .overlay(Circle().stroke(selected == tid ? Theme.gold : Color.clear, lineWidth: 4))
            .modifier(ShakeEffect(shakes: bad ? CGFloat(shake) : 0))
            .animation(.easeInOut(duration: 0.45), value: shake)
            .pulse(isHintedToken(tid), cornerRadius: size / 2)
            .dragSource(tid, ghost: token, enabled: !fixed && !play.stepSolved, drag: drag,
                        onTap: { tapToken(tid) }, onDrop: { zone in dropped(tid, zone: zone) })
    }

    private func tray(height: CGFloat) -> some View {
        let placed = st.placed
        let free = spec.tray.filter { !placed.contains($0.id) }
        let size = min(height - 16, 64)
        let hover = drag.hoverZone == "tray"
        return HStack(spacing: 10) {
            ForEach(Array(free.reversed())) { t in
                TokenView(token: t, size: size)
                    .overlay(Circle().stroke(selected == t.id ? Theme.gold : Color.clear, lineWidth: 4))
                    .scaleEffect(selected == t.id ? 1.1 : 1)
                    .pulse(isHintedToken(t.id), cornerRadius: size / 2)
                    .dragSource(t.id, ghost: t, enabled: !play.stepSolved, drag: drag,
                                onTap: { tapToken(t.id) }, onDrop: { zone in dropped(t.id, zone: zone) })
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(RoundedRectangle(cornerRadius: Theme.radius).fill(hover ? Theme.accentLight : Color.white.opacity(0.7)))
        .overlay(RoundedRectangle(cornerRadius: Theme.radius).stroke(Theme.accentLight, lineWidth: 2))
        .contentShape(Rectangle())
        .onTapGesture { tapTray() }
        .pulse(isTrayHinted, cornerRadius: Theme.radius)
        .dropZone("tray", drag)
    }

    // MARK: hints

    private func isHintedToken(_ tid: String) -> Bool {
        if case .place(let t, _)? = play.hintMove { return t == tid }
        return false
    }

    private func isHintedSlot(_ sid: String) -> Bool {
        if case .place(_, let s)? = play.hintMove { return s == sid }
        return false
    }

    private var isTrayHinted: Bool {
        if case .place(_, let s)? = play.hintMove { return s == nil }
        return false
    }

    // MARK: actions

    private func speak(_ tid: String) {
        if let say = tokens[tid]?.say { play.model.say(say) }
    }

    private func tapToken(_ tid: String) {
        guard !play.stepSolved else { return }
        if let sel = selected, sel != tid, let slot = st.slotOf(tid) {
            move(sel, to: slot)
            return
        }
        if selected == tid {
            selected = nil
            return
        }
        if spec.fixedIds.contains(tid) {
            speak(tid)
            return
        }
        selected = tid
        play.model.play(.pick)
        speak(tid)
    }

    private func tapSlot(_ sid: String) {
        guard !play.stepSolved else { return }
        if let sel = selected {
            move(sel, to: sid)
        } else if let label = spec.slot(sid)?.label {
            play.model.say(label)
        }
    }

    private func tapTray() {
        guard let sel = selected, st.slotOf(sel) != nil else { return }
        move(sel, to: nil)
    }

    private func dropped(_ tid: String, zone: String?) {
        guard let zone = zone else { return }
        if zone == "tray" {
            if st.slotOf(tid) != nil { move(tid, to: nil) }
        } else if zone.hasPrefix("slot.") {
            let sid = String(zone.dropFirst(5))
            if st.slotOf(tid) != sid { move(tid, to: sid) }
        }
    }

    private func move(_ tid: String, to slot: String?) {
        selected = nil
        if play.apply(.place(token: tid, slot: slot)) {
            if Engine.placeMismatches(spec, st).contains(tid) {
                shake += 1
                play.model.play(.wobble)
            } else {
                play.model.play(.place)
            }
        }
    }
}
