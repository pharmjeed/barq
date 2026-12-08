import SwiftUI

/// §2.1 — two pans and identical items; drag or tap-tap stones between pans and the basket.
struct BalanceView: View {
    @ObservedObject var play: LevelPlay
    let spec: BalanceSpec
    @StateObject var drag = DragModel()
    @State var selected: String? = nil   // "left" | "right" | "basket"
    @State var creatureAcross = false

    private var st: BalanceState {
        if case .balance(let s) = play.state { return s }
        return BalanceState(left: spec.left, right: spec.right, moves: 0)
    }

    private var hasBasket: Bool { spec.allows("add") || spec.allows("remove") }

    var body: some View {
        PlayBoard(drag: drag) {
            GeometryReader { geo in
                let w = geo.size.width
                let h = geo.size.height
                // Sizes follow the board: big stones (four per row), and a beam short enough that the
                // lower pan stays on the board at the steepest tilt (16°) with room for the creature above.
                let panW: CGFloat = min(w * 0.26, 220)
                let stone: CGFloat = min(44, (panW - 8) / 4)
                let panH = panHeight(stone)
                let sin16 = CGFloat(sin(16.0 * Double.pi / 180.0))
                let top: CGFloat = spec.creature == nil ? 4 : 24
                let maxDrop: CGFloat = max(20, (h - top - 18 - panH - 4) / 2)
                let beamW: CGFloat = max(panW + 40, min(w * 0.72, 560, 2 * maxDrop / sin16))
                let drop = beamW / 2 * sin16
                let lowest: CGFloat = h - drop - 18 - panH - 4
                let pivot = CGPoint(x: w / 2, y: max(drop + top, min(h * 0.32, lowest)))
                let degrees = max(-16.0, min(16.0, Double(st.left - st.right) * 4.0))
                let theta = -degrees * Double.pi / 180.0
                let half = beamW / 2
                let leftEnd = CGPoint(x: pivot.x - half * CGFloat(cos(theta)), y: pivot.y - half * CGFloat(sin(theta)))
                let rightEnd = CGPoint(x: pivot.x + half * CGFloat(cos(theta)), y: pivot.y + half * CGFloat(sin(theta)))
                ZStack {
                    // stand
                    Path { p in
                        p.move(to: CGPoint(x: pivot.x, y: pivot.y))
                        p.addLine(to: CGPoint(x: pivot.x - 46, y: h * 0.86))
                        p.addLine(to: CGPoint(x: pivot.x + 46, y: h * 0.86))
                        p.closeSubpath()
                    }
                    .fill(Color(hex: "#8A6A4A"))
                    // beam (the strings are drawn with each pan so they move with it)
                    Capsule()
                        .fill(Color(hex: "#B07A45"))
                        .frame(width: beamW, height: 14)
                        .rotationEffect(.radians(theta))
                        .position(pivot)
                    Circle().fill(Theme.ink).frame(width: 14, height: 14).position(pivot)
                    if let creature = spec.creature {
                        Text(creature)
                            .font(.system(size: 30))
                            .position(x: creatureAcross ? rightEnd.x - 10 : leftEnd.x + 10,
                                      y: (creatureAcross ? rightEnd.y : leftEnd.y) - 24)
                    }
                    panView(.left, count: st.left, width: panW, stone: stone)
                        .position(x: leftEnd.x, y: leftEnd.y + 18 + panH / 2)
                    panView(.right, count: st.right, width: panW, stone: stone)
                        .position(x: rightEnd.x, y: rightEnd.y + 18 + panH / 2)
                    if hasBasket {
                        basketView(stone: stone)
                            .position(x: pivot.x, y: h - 34)
                    }
                }
                .animation(play.reduceMotion ? nil : .spring(response: 0.5, dampingFraction: 0.65), value: st.left - st.right)
            }
        }
        .onAppear { drag.ghostSize = 44 }
        .onChange(of: play.stepSolved) { _, solved in
            guard solved else { return }
            if play.reduceMotion {
                creatureAcross = true
            } else {
                withAnimation(.easeInOut(duration: 1.3)) { creatureAcross = true }
            }
        }
    }

    /// Stones (two rows) + 2 + dish 16 + 2 + count 22 + padding 8.
    private func panHeight(_ stone: CGFloat) -> CGFloat { stone * 2 + 50 }

    private func isHinted(_ id: String) -> Bool {
        guard case .balance(let from, let to)? = play.hintMove else { return false }
        let f = from?.rawValue ?? "basket"
        let t = to?.rawValue ?? "basket"
        return id == f || id == t
    }

    private func panView(_ pan: Pan, count: Int, width: CGFloat, stone: CGFloat) -> some View {
        let id = pan.rawValue
        let hover = drag.hoverZone == "pan.\(id)"
        return VStack(spacing: 2) {
            stones(count, size: stone)
                .frame(width: width, height: stone * 2, alignment: .bottom)
                .background(alignment: .top) {
                    // V strings from the beam end (18 + 4 pt above this column) to the rim of the dish.
                    Path { p in
                        let rimY = stone * 2 + 2
                        p.move(to: CGPoint(x: 6, y: rimY))
                        p.addLine(to: CGPoint(x: width / 2, y: -22))
                        p.addLine(to: CGPoint(x: width - 6, y: rimY))
                    }
                    .stroke(Theme.ink.opacity(0.5), lineWidth: 2)
                }
            Capsule()
                .fill(Color(hex: "#D9A066"))
                .frame(width: width, height: 16)
                .overlay(Capsule().stroke(Color(hex: "#8A6A4A"), lineWidth: 2))
            Text(arabicDigits(count))
                .font(.system(size: 16, weight: .heavy, design: .rounded))
                .foregroundStyle(Theme.ink)
                .frame(minWidth: 26, minHeight: 22)
                .background(Capsule().fill(Color.white.opacity(0.9)))
        }
        .padding(4)
        .background(RoundedRectangle(cornerRadius: 16).fill(selected == id || hover ? Theme.accentLight.opacity(0.7) : Color.clear))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(selected == id ? Theme.gold : Color.clear, lineWidth: 3))
        .pulse(isHinted(id), cornerRadius: 16)
        .dropZone("pan.\(id)", drag)
        .dragSource(id, ghost: spec.item, enabled: !play.stepSolved, canDrag: count > 0, drag: drag,
                    onTap: { tapSource(id) }, onDrop: { zone in dropped(from: id, zone: zone) })
        .accessibilityLabel(Text(pan == .left ? "الكفة اليسرى" : "الكفة اليمنى"))
    }

    /// Four big stones per row (two rows); a fuller pan (up to the engine's 12) uses six smaller ones per row.
    private func stones(_ count: Int, size: CGFloat) -> some View {
        let perRow = count > 8 ? 6 : 4
        let s = count > 8 ? size * 4 / 6 : size
        let rows = count == 0 ? 0 : (count + perRow - 1) / perRow
        return VStack(spacing: 0) {
            ForEach(0..<rows, id: \.self) { r in
                let inRow = r == rows - 1 ? count - perRow * (rows - 1) : perRow
                HStack(spacing: 0) {
                    ForEach(0..<max(inRow, 0), id: \.self) { _ in
                        TokenView(token: spec.item, size: s)
                    }
                }
            }
        }
    }

    private func basketView(stone: CGFloat) -> some View {
        let hover = drag.hoverZone == "basket"
        return ZStack {
            Text("🧺").font(.system(size: 46))
            if spec.allows("add") {
                TokenView(token: spec.item, size: 26).offset(x: 18, y: -16)
            }
        }
        .frame(width: 84, height: 64)
        .background(RoundedRectangle(cornerRadius: 16).fill(selected == "basket" || hover ? Theme.accentLight : Color.white.opacity(0.6)))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(selected == "basket" ? Theme.gold : Theme.accentLight, lineWidth: 3))
        .pulse(isHinted("basket"), cornerRadius: 16)
        .dropZone("basket", drag)
        .dragSource("basket", ghost: spec.item, enabled: !play.stepSolved, canDrag: spec.allows("add"), drag: drag,
                    onTap: { tapSource("basket") }, onDrop: { zone in dropped(from: "basket", zone: zone) })
        .accessibilityLabel(Text("السلة"))
    }

    // MARK: actions

    private func tapSource(_ id: String) {
        guard !play.stepSolved else { return }
        if let sel = selected {
            if sel == id {
                selected = nil
                return
            }
            perform(from: sel, to: id)
            selected = nil
            return
        }
        if id == "basket" {
            if spec.allows("add") { selected = id; play.model.play(.pick) } else { play.model.play(.wobble) }
        } else {
            let pan = Pan(rawValue: id) ?? .left
            if st.count(pan) > 0 { selected = id; play.model.play(.pick) } else { play.model.play(.wobble) }
        }
    }

    private func dropped(from id: String, zone: String?) {
        guard let zone = zone else { return }
        let target = zone.hasPrefix("pan.") ? String(zone.dropFirst(4)) : zone
        if target == id { return }
        perform(from: id, to: target)
        selected = nil
    }

    private func perform(from: String, to: String) {
        var action: StepAction? = nil
        if from == "basket", let p = Pan(rawValue: to) {
            action = .balanceAdd(to: p)
        } else if let f = Pan(rawValue: from) {
            if to == "basket" {
                action = .balanceRemove(from: f)
            } else if let t = Pan(rawValue: to) {
                action = .balanceMove(from: f, to: t)
            }
        }
        guard let a = action else { return }
        if play.apply(a) { play.model.play(.place) }
    }
}
