import SwiftUI

/// §2.7 — choose a setting, «جرّب», the actor travels to the outcome; every trial leaves a marker.
struct ExperimentView: View {
    @ObservedObject var play: LevelPlay
    let spec: ExperimentSpec
    @State var selected: String? = nil
    @State var actorValue: Double? = nil

    private var st: ExperimentState {
        if case .experiment(let s) = play.state { return s }
        return ExperimentState(tried: [], last: nil, lastId: nil)
    }

    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width
            let h = geo.size.height
            let scaleH = max(110, h * 0.52)
            VStack(spacing: 8) {
                scaleView(width: w, height: scaleH)
                    .frame(width: w, height: scaleH)
                    .environment(\.layoutDirection, .leftToRight)
                HStack(spacing: 12) {
                    ForEach(spec.settings) { s in settingCard(s, height: max(64, h - scaleH - 16)) }
                    BigButton(title: "جرّب", symbol: "play.fill", tint: selected == nil ? Theme.neutral : Theme.spark,
                              ink: selected == nil ? Color.white : Theme.night, height: 58) {
                        runSelected()
                    }
                    .disabled(selected == nil || play.stepSolved)
                }
                .frame(maxHeight: .infinity)
            }
        }
    }

    // MARK: scale

    private func x(_ value: Double, width: CGFloat) -> CGFloat {
        let pad: CGFloat = 44
        let lo = spec.scale.min
        let hi = spec.scale.max
        let t = (value - lo) / max(hi - lo, 0.0001)
        return pad + CGFloat(max(0, min(1, t))) * (width - 2 * pad)
    }

    private func scaleView(width: CGFloat, height: CGFloat) -> some View {
        let lineY = height * 0.62
        let markers = markerList()
        let actorX = x(actorValue ?? spec.scale.min, width: width)
        let current = actorValue ?? spec.scale.min
        let actorStack = CGFloat(markers.filter { abs($0.value - current) < 0.001 }.count)
        let actorY = lineY - 34 - actorStack * 20
        return ZStack(alignment: .topLeading) {
            RoundedRectangle(cornerRadius: Theme.radius)
                .fill(Color.white.opacity(0.65))
                .frame(width: width, height: height)
            if let z = spec.scale.zone {
                let x0 = x(z.from, width: width)
                let x1 = x(z.to, width: width)
                let zw = max(x1 - x0, 26)
                // with a label the zone starts lower (0.21 h), so its dashed edge does not cross the label at y 14
                let zh = height * (z.label == nil ? 0.82 : 0.7)
                RoundedRectangle(cornerRadius: 10)
                    .fill(Theme.success.opacity(0.18))
                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Theme.success.opacity(0.6),
                                                                       style: StrokeStyle(lineWidth: 2, dash: [6, 4])))
                    .frame(width: zw, height: zh)
                    .position(x: (x0 + x1) / 2, y: height * 0.91 - zh / 2)
                if let label = z.label {
                    Text(label)
                        .bodyText(13)
                        .foregroundStyle(Theme.success)
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                        .frame(width: max(zw, 90))
                        .position(x: (x0 + x1) / 2, y: 14)
                }
            }
            if spec.scale.kind == "categories" && !spec.scale.categories.isEmpty {
                let boxW = min(110, width / CGFloat(spec.scale.categories.count + 1))
                ForEach(Array(spec.scale.categories.enumerated()), id: \.offset) { _, cat in
                    let inZone = spec.scale.zone?.contains(cat.value) ?? false
                    VStack(spacing: 2) {
                        if let t = cat.token { TokenView(token: t, size: min(44, boxW * 0.5)) }
                        if let l = cat.label {
                            Text(l)
                                .bodyText(13)
                                .foregroundStyle(Theme.ink)
                                .lineLimit(1)
                                .minimumScaleFactor(0.6)
                        }
                    }
                    .frame(width: boxW, height: height * 0.42)
                    .background(RoundedRectangle(cornerRadius: 12)
                        .fill(inZone ? Theme.success.opacity(0.22) : Color.white.opacity(0.9)))
                    .overlay(RoundedRectangle(cornerRadius: 12)
                        .stroke(inZone ? Theme.success : Theme.line, lineWidth: inZone ? 3 : 2))
                    .position(x: x(cat.value, width: width), y: lineY + height * 0.12)
                }
            } else {
                Capsule()
                    .fill(Color(hex: "#B07A45"))
                    .frame(width: width - 60, height: 8)
                    .position(x: width / 2, y: lineY)
                ForEach(tickValues(), id: \.self) { v in
                    Text(arabicDigits(Int(v.rounded())))
                        .titleText(13)
                        .foregroundStyle(Theme.neutral)
                        .position(x: x(v, width: width), y: lineY + 16)
                }
            }
            ForEach(Array(markers.enumerated()), id: \.offset) { _, m in
                TokenView(token: m.token, size: 24)
                    .position(x: x(m.value, width: width), y: lineY - 22 - CGFloat(m.stack) * 20)
            }
            TokenView(token: spec.actor, size: 44)
                .position(x: actorX, y: actorY)
                .allowsHitTesting(false)
        }
    }

    private func tickValues() -> [Double] {
        let lo = spec.scale.min
        let hi = spec.scale.max
        let span = hi - lo
        guard span > 0 else { return [lo] }
        let step = span <= 10 ? 1.0 : (span / 10.0).rounded(.up)
        var v = lo
        var out: [Double] = []
        while v <= hi + 0.0001 && out.count < 30 {
            out.append(v)
            v += step
        }
        return out
    }

    private struct Marker {
        var value: Double
        var token: Token
        var stack: Int
    }

    /// One small marker per trial (kept visible), stacked when outcomes repeat.
    private func markerList() -> [Marker] {
        var counts: [Double: Int] = [:]
        var out: [Marker] = []
        for id in st.tried {
            guard let s = spec.settings.first(where: { $0.id == id }) else { continue }
            let n = counts[s.outcome, default: 0]
            counts[s.outcome] = n + 1
            var t = s.token
            t.size = 1
            out.append(Marker(value: s.outcome, token: t, stack: n))
        }
        return out
    }

    // MARK: settings

    private func isHinted(_ id: String) -> Bool {
        if case .setting(let s)? = play.hintMove { return s == id }
        return false
    }

    private func settingCard(_ s: ExperimentSetting, height: CGFloat) -> some View {
        let isSel = selected == s.id
        let tried = st.tried.contains(s.id)
        return Button {
            selected = s.id
            play.model.play(.pick)
            play.model.say(s.token.say ?? s.label)
        } label: {
            VStack(spacing: 2) {
                TokenView(token: s.token, size: min(48, height * 0.55))
                if let l = s.label {
                    Text(l)
                        .bodyText(14)
                        .foregroundStyle(Theme.ink)
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                }
            }
            .padding(6)
            .frame(minWidth: 86, minHeight: min(height, 110))
            .background(RoundedRectangle(cornerRadius: 16).fill(isSel ? Theme.accentLight : Color.white))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(isSel ? Theme.goldDeep : (tried ? Theme.info.opacity(0.5) : Theme.line),
                                                               lineWidth: isSel ? 4 : 2))
        }
        .buttonStyle(SoftPressStyle())
        .pulse(isHinted(s.id), cornerRadius: 16)
    }

    private func runSelected() {
        guard let id = selected, !play.stepSolved, let s = spec.settings.first(where: { $0.id == id }) else { return }
        play.model.play(.run)
        play.apply(.run(id))
        if play.reduceMotion {
            actorValue = s.outcome
        } else {
            withAnimation(.easeOut(duration: 0.9)) { actorValue = s.outcome }
        }
    }
}
