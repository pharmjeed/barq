import SwiftUI

// MARK: - Palette and type (ENGINE-SPEC §8, docs/BRAND.md)

enum Theme {
    // Brand colours
    /// Paper: the surface of every light screen.
    static let surface = Color(hex: "#FBF8F1")
    /// Cream: cards and warm panels.
    static let cream = Color(hex: "#FFF6E5")
    /// Borders of cards and panels.
    static let line = Color(hex: "#D5D4CB")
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
    /// Small overlines and parent-area accents.
    static let violet = Color(hex: "#5B239A")

    // Functional colours
    static let success = Color(hex: "#27764A")
    static let info = Color(hex: "#415B8A")
    static let neutral = Color(hex: "#696E78")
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
