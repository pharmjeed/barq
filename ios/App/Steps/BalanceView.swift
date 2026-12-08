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
                let beamW = min(w * 0.72, 560)
                let panW = min(beamW * 0.36, 210)
                let pivot = CGPoint(x: w / 2, y: h * 0.32)
                let degrees = max(-16.0, min(16.0, Double(st.left - st.right) * 4.0))
                let theta = -degrees * Double.pi / 180.0
                let half = beamW / 2
                let leftEnd = CGPoint(x: pivot.x - half * CGFloat(cos(theta)), y: pivot.y - half * CGFloat(sin(theta)))
                let rightEnd = CGPoint(x: pivot.x + half * CGFloat(cos(theta)), y: pivot.y + half * CGFloat(sin(theta)))
                let stone = min(30, panW / 6.4)
                ZStack {
                    // stand
                    Path { p in
                        p.move(to: CGPoint(x: pivot.x, y: pivot.y))
                        p.addLine(to: CGPoint(x: pivot.x - 46, y: h * 0.86))
                        p.addLine(to: CGPoint(x: pivot.x + 46, y: h * 0.86))
                        p.closeSubpath()
                    }
                    .fill(Color(hex: "#8A6A4A"))
                    // strings
                    Path { p in
                        p.move(to: leftEnd)
                        p.addLine(to: CGPoint(x: leftEnd.x, y: leftEnd.y + 18))
                        p.move(to: rightEnd)
                        p.addLine(to: CGPoint(x: rightEnd.x, y: rightEnd.y + 18))
                    }
                    .stroke(Theme.ink.opacity(0.5), lineWidth: 2)
                    // beam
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
                        .position(x: leftEnd.x, y: leftEnd.y + 18 + panHeight(stone) / 2)
                    panView(.right, count: st.right, width: panW, stone: stone)
                        .position(x: rightEnd.x, y: rightEnd.y + 18 + panHeight(stone) / 2)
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

    private func panHeight(_ stone: CGFloat) -> CGFloat { stone * 2 + 44 }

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
        .dragSource(id, ghost: spec.item, enabled: count > 0 && !play.stepSolved, drag: drag,
                    onTap: { tapSource(id) }, onDrop: { zone in dropped(from: id, zone: zone) })
        .accessibilityLabel(Text(pan == .left ? "الكفة اليسرى" : "الكفة اليمنى"))
    }

    private func stones(_ count: Int, size: CGFloat) -> some View {
        let rows = count == 0 ? 0 : (count + 5) / 6
        return VStack(spacing: 0) {
            ForEach(0..<rows, id: \.self) { r in
                let inRow = r == rows - 1 ? count - 6 * (rows - 1) : 6
                HStack(spacing: 0) {
                    ForEach(0..<max(inRow, 0), id: \.self) { _ in
                        TokenView(token: spec.item, size: size)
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
        .dragSource("basket", ghost: spec.item, enabled: spec.allows("add") && !play.stepSolved, drag: drag,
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
