import SwiftUI

// MARK: - Palette (ENGINE-SPEC §8)

enum Theme {
    static let surface = Color(hex: "#FFF8E7")
    static let ink = Color(hex: "#243047")
    static let accent = Color(hex: "#C88912")
    static let accentLight = Color(hex: "#FFE5A2")
    static let action = Color(hex: "#276B85")
    static let success = Color(hex: "#27764A")
    static let info = Color(hex: "#415B8A")
    static let neutral = Color(hex: "#696E78")
    static let danger = Color(hex: "#A63D42")
    static let gold = Color(hex: "#F2B33D")
    static let spark = Color(hex: "#FFC94D")
    static let night = Color(hex: "#1F3350")
    static let mismatch = Color(hex: "#E8892B")

    static let radius: CGFloat = 20
    static let minTarget: CGFloat = 56

    /// Used when a journey file is not bundled yet (map nodes still get a colour).
    static let journeyFallbackColors: [String: String] = [
        "J01": "#4C9FD8", "J02": "#4C9FD8", "J03": "#6FA84B", "J04": "#F2913D", "J05": "#A98FDD",
        "J06": "#E2484F", "J07": "#A98FDD", "J08": "#F2913D", "J09": "#6FA84B", "J10": "#7A4BA8",
        "J11": "#2F6B8F", "J12": "#E2484F", "J13": "#C88912", "J14": "#F2B33D"
    ]

    // Child type sizes (system Arabic font, rounded where available)
    static func title(_ size: CGFloat = 28) -> Font { .system(size: size, weight: .bold, design: .rounded) }
    static func body(_ size: CGFloat = 20) -> Font { .system(size: size, weight: .semibold, design: .rounded) }
    static func parent(_ size: CGFloat = 17) -> Font { .system(size: size, weight: .regular) }
}

extension Color {
    /// "#RRGGBB" or "#RRGGBBAA" (invalid strings give the accent colour).
    init(hex: String) {
        var s = hex.trimmingCharacters(in: .whitespacesAndNewlines)
        if s.hasPrefix("#") { s.removeFirst() }
        guard let value = UInt64(s, radix: 16), s.count == 6 || s.count == 8 else {
            self.init(.sRGB, red: 200.0 / 255.0, green: 137.0 / 255.0, blue: 18.0 / 255.0, opacity: 1)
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
    var fill: Color = .white
    var stroke: Color = Theme.accentLight
    var padding: CGFloat = 12
    @ViewBuilder var content: () -> Inner

    var body: some View {
        content()
            .padding(padding)
            .background(RoundedRectangle(cornerRadius: Theme.radius, style: .continuous).fill(fill))
            .overlay(RoundedRectangle(cornerRadius: Theme.radius, style: .continuous).stroke(stroke, lineWidth: 2))
    }
}
