import SwiftUI

// MARK: - Palette and type (ENGINE-SPEC §8, docs/BRAND.md)

enum Theme {
    // Brand colours
    /// Paper: the surface of every light screen.
    static let surface = Color(hex: "#FAF8F2")
    /// Card surface (white in the brand guide; the name is kept from the first guide).
    static let cream = Color(hex: "#FFFFFF")
    /// Borders of cards and panels.
    static let line = Color(hex: "#DCDCD3")
    /// Interface text.
    static let ink = Color(hex: "#35455C")
    /// Navy: titles, dark gates and primary buttons.
    static let night = Color(hex: "#1F3350")
    /// The main action and the spark effect only.
    static let gold = Color(hex: "#F2B33D")
    /// Spark buttons (navy text on them).
    static let spark = Color(hex: "#FFC94D")
    /// Focus ring and gold-coloured text on light backgrounds.
    static let goldDeep = Color(hex: "#A25A00")
    /// Focus / secondary accent (teal in the brand guide; the name is kept from the first guide).
    static let violet = Color(hex: "#126663")

    // Functional colours
    static let success = Color(hex: "#24674D")
    static let info = Color(hex: "#415B8A")
    static let neutral = Color(hex: "#546174")
    static let mismatch = Color(hex: "#F2913D")
    /// Parent area only.
    static let danger = Color(hex: "#A63D42")

    // Older names kept as aliases of brand values.
    /// Gold-coloured marks on light backgrounds (= goldDeep).
    static let accent = Color(hex: "#A25A00")
    /// Selected / hovered fill: a light tint of spark.
    static let accentLight = Color(hex: "#FFC94D").opacity(0.4)
    /// Primary buttons (= navy).
    static let action = Color(hex: "#1F3350")

    static let radius: CGFloat = 20
    static let minTarget: CGFloat = 56

    /// Used when a journey file is not bundled yet (map nodes still get a colour).
    static let journeyFallbackColors: [String: String] = [
        "J01": "#EF6F5A", "J02": "#4C9FD8", "J03": "#6FA84B", "J04": "#1D8A86", "J05": "#A98FDD",
        "J06": "#C97E3F", "J07": "#E77BA4", "J08": "#F2913D", "J09": "#3FA7B5", "J10": "#8DBF5A",
        "J11": "#5C7CC9", "J12": "#E2728B", "J13": "#4FA37C", "J14": "#F2B33D"
    ]

    // Brand type (bundled in Resources/Fonts, registered in UIAppFonts). Sizes are fixed: the
    // landscape layouts have fixed-height bars.
    static let titleFontName = "BalooBhaijaan2-Bold"
    static let bodyFontName = "NotoSansArabic-Regular"

    /// Baloo Bhaijaan 2 Bold: world, game and screen titles and the wordmark.
    static func title(_ size: CGFloat = 28) -> Font { Font.custom(Theme.titleFontName, fixedSize: size) }
    /// Noto Sans Arabic: buttons, instructions and running text for the child.
    static func body(_ size: CGFloat = 20) -> Font { Font.custom(Theme.bodyFontName, fixedSize: size) }
    /// Noto Sans Arabic: parent text.
    static func parent(_ size: CGFloat = 17) -> Font { Font.custom(Theme.bodyFontName, fixedSize: size) }
}

extension View {
    /// Title font with its line box trimmed: Baloo's line is 1.71 em tall, which is too tall for
    /// the fixed-height bars and circles (the glyphs themselves are not clipped).
    func titleText(_ size: CGFloat) -> some View {
        self.font(Theme.title(size))
            .lineSpacing(-size * 0.3)
            .padding(.vertical, -size * 0.15)
    }

    /// Body font with its line box trimmed: Noto Sans Arabic's line is 2.11 em tall.
    func bodyText(_ size: CGFloat) -> some View {
        self.font(Theme.body(size))
            .lineSpacing(-size * 0.4)
            .padding(.vertical, -size * 0.25)
    }
}

/// Brand symbol: the bolt with the play triangle as a hole (docs/brand/assets/Barq-Symbol.svg).
/// Fill it with `FillStyle(eoFill: true)`.
struct BarqSymbol: Shape {
    func path(in rect: CGRect) -> Path {
        let k: CGFloat = min(rect.width, rect.height) / 64
        let ox: CGFloat = rect.midX - 32 * k
        let oy: CGFloat = rect.midY - 32 * k
        func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: ox + x * k, y: oy + y * k) }
        var path = Path()
        path.move(to: p(40.5, 3.4))
        path.addCurve(to: p(44.0, 5.7), control1: p(42.3, 1.5), control2: p(44.8, 3.2))
        path.addLine(to: p(38.7, 21.3))
        path.addLine(to: p(53.8, 21.3))
        path.addCurve(to: p(56.4, 27.6), control1: p(57.8, 21.3), control2: p(59.2, 24.5))
        path.addLine(to: p(23.1, 60.9))
        path.addCurve(to: p(19.3, 58.8), control1: p(21.1, 62.9), control2: p(18.5, 61.3))
        path.addLine(to: p(25.1, 41.9))
        path.addLine(to: p(10.3, 41.9))
        path.addCurve(to: p(7.9, 35.5), control1: p(6.7, 41.9), control2: p(5.0, 38.5))
        path.closeSubpath()
        path.move(to: p(27.1, 26.4))
        path.addQuadCurve(to: p(28.2, 25.9), control: p(27.1, 25.3))
        path.addLine(to: p(37.1, 30.9))
        path.addQuadCurve(to: p(37.1, 32.5), control: p(38.4, 31.7))
        path.addLine(to: p(28.2, 37.5))
        path.addQuadCurve(to: p(27.1, 36.8), control: p(27.1, 38.2))
        path.closeSubpath()
        return path
    }
}

extension Color {
    /// "#RRGGBB" or "#RRGGBBAA" (invalid strings give the deep gold).
    init(hex: String) {
        var s = hex.trimmingCharacters(in: .whitespacesAndNewlines)
        if s.hasPrefix("#") { s.removeFirst() }
        guard let value = UInt64(s, radix: 16), s.count == 6 || s.count == 8 else {
            self.init(.sRGB, red: 162.0 / 255.0, green: 90.0 / 255.0, blue: 0.0 / 255.0, opacity: 1)
            return
        }
        let r, g, b, a: Double
        if s.count == 8 {
            r = Double((value >> 24) & 0xFF) / 255.0
            g = Double((value >> 16) & 0xFF) / 255.0
            b = Double((value >> 8) & 0xFF) / 255.0
            a = Double(value & 0xFF) / 255.0
        } else {
            r = Double((value >> 16) & 0xFF) / 255.0
            g = Double((value >> 8) & 0xFF) / 255.0
            b = Double(value & 0xFF) / 255.0
            a = 1
        }
        self.init(.sRGB, red: r, green: g, blue: b, opacity: a)
    }
}

/// Perceived brightness of a hex colour (0 dark … 1 light), used to pick label ink.
func hexLuminance(_ hex: String) -> Double {
    var s = hex.trimmingCharacters(in: .whitespacesAndNewlines)
    if s.hasPrefix("#") { s.removeFirst() }
    guard var value = UInt64(s, radix: 16), s.count >= 6 else { return 0.8 }
    if s.count == 8 { value >>= 8 }
    let r = Double((value >> 16) & 0xFF) / 255.0
    let g = Double((value >> 8) & 0xFF) / 255.0
    let b = Double(value & 0xFF) / 255.0
    return 0.299 * r + 0.587 * g + 0.114 * b
}

/// Soft storybook background tinted with a journey colour.
struct SceneBackground: View {
    var tint: Color = Theme.gold

    // The decorative circles live in overlays so they never take part in layout: a 420 pt circle
    // inside a ZStack made every screen at least 420 pt tall and clipped top and bottom on iPhone.
    var body: some View {
        Theme.surface
            .overlay(LinearGradient(colors: [tint.opacity(0.22), tint.opacity(0.06), Theme.surface.opacity(0)],
                                    startPoint: .top, endPoint: .bottom))
            .overlay {
                ZStack {
                    Circle()
                        .fill(tint.opacity(0.10))
                        .frame(width: 420, height: 420)
                        .offset(x: -260, y: 160)
                        .blur(radius: 8)
                    Circle()
                        .fill(Theme.spark.opacity(0.12))
                        .frame(width: 300, height: 300)
                        .offset(x: 300, y: -150)
                        .blur(radius: 8)
                }
            }
            .clipped()
            .ignoresSafeArea()
    }
}

/// Rounded storybook card.
struct Card<Inner: View>: View {
    var fill: Color = Theme.cream
    var stroke: Color = Theme.line
    var padding: CGFloat = 12
    @ViewBuilder var content: () -> Inner

    var body: some View {
        content()
            .padding(padding)
            .background(RoundedRectangle(cornerRadius: Theme.radius, style: .continuous).fill(fill))
            .overlay(RoundedRectangle(cornerRadius: Theme.radius, style: .continuous).stroke(stroke, lineWidth: 2))
    }
}
