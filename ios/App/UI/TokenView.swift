import SwiftUI

/// The ten token shapes of ENGINE-SPEC §1.5.
struct TokenShape: Shape {
    var name: String

    func path(in rect: CGRect) -> Path {
        func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
            CGPoint(x: rect.minX + x * rect.width, y: rect.minY + y * rect.height)
        }
        let w = rect.width
        let h = rect.height
        var p = Path()
        switch name {
        case "square":
            p.addRoundedRect(in: rect.insetBy(dx: w * 0.06, dy: h * 0.06),
                             cornerSize: CGSize(width: w * 0.14, height: h * 0.14))
        case "rect":
            let r = CGRect(x: rect.minX + w * 0.02, y: rect.midY - h * 0.3, width: w * 0.96, height: h * 0.6)
            p.addRoundedRect(in: r, cornerSize: CGSize(width: w * 0.1, height: w * 0.1))
        case "triangle":
            p.move(to: pt(0.5, 0.06))
            p.addLine(to: pt(0.96, 0.9))
            p.addLine(to: pt(0.04, 0.9))
            p.closeSubpath()
        case "diamond":
            p.move(to: pt(0.5, 0.02))
            p.addLine(to: pt(0.92, 0.5))
            p.addLine(to: pt(0.5, 0.98))
            p.addLine(to: pt(0.08, 0.5))
            p.closeSubpath()
        case "hexagon":
            let c = CGPoint(x: rect.midX, y: rect.midY)
            let r = min(w, h) * 0.48
            for i in 0..<6 {
                let a = Double(i) * Double.pi / 3.0
                let q = CGPoint(x: c.x + r * CGFloat(cos(a)), y: c.y + r * CGFloat(sin(a)))
                if i == 0 { p.move(to: q) } else { p.addLine(to: q) }
            }
            p.closeSubpath()
        case "star":
            let c = CGPoint(x: rect.midX, y: rect.midY + h * 0.04)
            let outer = min(w, h) * 0.5
            let inner = outer * 0.45
            for i in 0..<10 {
                let a = -Double.pi / 2 + Double(i) * Double.pi / 5.0
                let r = i % 2 == 0 ? outer : inner
                let q = CGPoint(x: c.x + r * CGFloat(cos(a)), y: c.y + r * CGFloat(sin(a)))
                if i == 0 { p.move(to: q) } else { p.addLine(to: q) }
            }
            p.closeSubpath()
        case "heart":
            p.move(to: pt(0.5, 0.92))
            p.addCurve(to: pt(0.04, 0.36), control1: pt(0.2, 0.72), control2: pt(0.02, 0.56))
            p.addCurve(to: pt(0.5, 0.24), control1: pt(0.07, 0.04), control2: pt(0.42, 0.04))
            p.addCurve(to: pt(0.96, 0.36), control1: pt(0.58, 0.04), control2: pt(0.93, 0.04))
            p.addCurve(to: pt(0.5, 0.92), control1: pt(0.98, 0.56), control2: pt(0.8, 0.72))
            p.closeSubpath()
        case "drop":
            p.move(to: pt(0.5, 0.03))
            p.addCurve(to: pt(0.86, 0.64), control1: pt(0.6, 0.22), control2: pt(0.86, 0.42))
            p.addCurve(to: pt(0.5, 0.97), control1: pt(0.86, 0.84), control2: pt(0.7, 0.97))
            p.addCurve(to: pt(0.14, 0.64), control1: pt(0.3, 0.97), control2: pt(0.14, 0.84))
            p.addCurve(to: pt(0.5, 0.03), control1: pt(0.14, 0.42), control2: pt(0.4, 0.22))
            p.closeSubpath()
        case "leaf":
            p.move(to: pt(0.08, 0.92))
            p.addCurve(to: pt(0.92, 0.08), control1: pt(0.02, 0.36), control2: pt(0.44, 0.04))
            p.addCurve(to: pt(0.08, 0.92), control1: pt(0.96, 0.56), control2: pt(0.62, 0.98))
            p.closeSubpath()
        default: // circle
            p.addEllipse(in: rect.insetBy(dx: w * 0.03, dy: h * 0.03))
        }
        return p
    }
}

/// Draws a Token: emoji (with a soft colour disc when `color` is set) or a filled shape, plus its label.
struct TokenView: View {
    let token: Token
    var size: CGFloat = 56
    var dimmed: Bool = false

    private var side: CGFloat { size * CGFloat(token.size) }

    var body: some View {
        ZStack {
            if let emoji = token.emoji {
                if let c = token.color {
                    Circle()
                        .fill(Color(hex: c).opacity(0.85))
                        .overlay(Circle().stroke(Color.black.opacity(0.08), lineWidth: 1.5))
                        .frame(width: side, height: side)
                }
                Text(emoji)
                    .font(.system(size: side * 0.6))
                    .minimumScaleFactor(0.5)
                if let label = token.label {
                    Text(label)
                        .font(.system(size: max(11, side * 0.24), weight: .heavy, design: .rounded))
                        .foregroundStyle(Theme.ink)
                        .padding(.horizontal, 5)
                        .background(Capsule().fill(Color.white.opacity(0.92)))
                        .offset(y: side * 0.38)
                }
            } else {
                let shapeName = token.shape ?? "circle"
                let fill = token.color ?? "#C88912"
                TokenShape(name: shapeName)
                    .fill(Color(hex: fill))
                    .overlay(TokenShape(name: shapeName).stroke(Color.black.opacity(0.18), lineWidth: 1.5))
                    .frame(width: side, height: side)
                if let label = token.label {
                    Text(label)
                        .font(.system(size: max(12, side * 0.36), weight: .heavy, design: .rounded))
                        .foregroundStyle(hexLuminance(fill) > 0.6 ? Theme.ink : Color.white)
                        .minimumScaleFactor(0.5)
                        .lineLimit(1)
                        .frame(width: side * 0.8)
                }
            }
        }
        .frame(width: side, height: side)
        .opacity(dimmed ? 0.35 : 1)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(token.say ?? token.label ?? token.emoji ?? ""))
    }
}

/// A shake used for gentle «that does not fit» feedback.
struct ShakeEffect: GeometryEffect {
    var amount: CGFloat = 7
    var shakes: CGFloat

    var animatableData: CGFloat {
        get { shakes }
        set { shakes = newValue }
    }

    func effectValue(size: CGSize) -> ProjectionTransform {
        ProjectionTransform(CGAffineTransform(translationX: amount * sin(shakes * .pi * 3), y: 0))
    }
}

extension View {
    /// Shakes every time `trigger` changes.
    func wobble(_ trigger: Int) -> some View {
        modifier(ShakeEffect(shakes: CGFloat(trigger)))
            .animation(.easeInOut(duration: 0.45), value: trigger)
    }

    /// Hint highlight: a pulsing golden ring.
    func pulse(_ active: Bool, cornerRadius: CGFloat = 18) -> some View {
        modifier(PulseModifier(active: active, cornerRadius: cornerRadius))
    }
}

struct PulseModifier: ViewModifier {
    var active: Bool
    var cornerRadius: CGFloat
    @State var phase = false
    @Environment(\.accessibilityReduceMotion) private var systemReduceMotion

    func body(content: Content) -> some View {
        content
            .overlay(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .stroke(Theme.spark, lineWidth: active ? 5 : 0)
                    .shadow(color: Theme.gold.opacity(active ? 0.9 : 0), radius: 8)
                    .scaleEffect(active && phase && !systemReduceMotion ? 1.1 : 1.0)
                    .opacity(active ? (phase ? 0.55 : 1) : 0)
                    .allowsHitTesting(false)
            )
            .onAppear { start() }
            .onChange(of: active) { _, _ in start() }
    }

    private func start() {
        guard active, !phase else { return }
        withAnimation(.easeInOut(duration: 0.6).repeatForever(autoreverses: true)) {
            phase = true
        }
    }
}
