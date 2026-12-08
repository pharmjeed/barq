import SwiftUI
import UIKit

// MARK: - Buttons

/// Round icon button (≥ 56 pt) used in top bars and play areas.
struct IconButton: View {
    let symbol: String
    var tint: Color = Theme.action
    /// Colour of the symbol on a filled button (navy on spark and gold buttons).
    var ink: Color = Color.white
    var size: CGFloat = Theme.minTarget
    var filled: Bool = true
    var accessibility: String = ""
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(.system(size: size * 0.42, weight: .bold))
                .foregroundStyle(filled ? ink : tint)
                .frame(width: size, height: size)
                .background(Circle().fill(filled ? tint : Color.white))
                .overlay(Circle().stroke(filled ? Color.white.opacity(0.9) : tint.opacity(0.6), lineWidth: filled ? 3 : 2))
                .shadow(color: Color.black.opacity(0.12), radius: 3, y: 2)
        }
        .buttonStyle(SoftPressStyle())
        .accessibilityLabel(Text(accessibility))
    }
}

/// Big capsule button with an icon and an optional short label.
struct BigButton: View {
    var title: String? = nil
    var symbol: String? = nil
    var tint: Color = Theme.action
    /// Colour of the label (navy on spark and gold buttons).
    var ink: Color = Color.white
    var height: CGFloat = Theme.minTarget + 4
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                if let symbol = symbol {
                    Image(systemName: symbol).font(.system(size: height * 0.38, weight: .bold))
                }
                if let title = title {
                    Text(title)
                        .bodyText(22)
                        .fontWeight(.semibold)
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                }
            }
            .foregroundStyle(ink)
            .padding(.horizontal, 22)
            .frame(minWidth: height * 1.6, minHeight: height)
            .background(Capsule().fill(tint))
            .overlay(Capsule().stroke(Color.white.opacity(0.9), lineWidth: 3))
            .shadow(color: Color.black.opacity(0.25), radius: 4, y: 3)
        }
        .buttonStyle(SoftPressStyle())
    }
}

struct SoftPressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.94 : 1)
            .animation(.spring(response: 0.25, dampingFraction: 0.6), value: configuration.isPressed)
    }
}

// MARK: - Characters

@MainActor
final class ImageCache {
    static let shared = ImageCache()
    private var images: [String: UIImage] = [:]

    func image(at url: URL?) -> UIImage? {
        guard let url = url else { return nil }
        let key = url.path
        if let img = images[key] { return img }
        guard let img = UIImage(contentsOfFile: url.path) else { return nil }
        images[key] = img
        return img
    }
}

/// Transparent character art from content/characters/<id>.png (falls back to a coloured disc).
struct CharacterImage: View {
    @EnvironmentObject var model: AppModel
    let id: String
    var height: CGFloat = 120

    var body: some View {
        Group {
            if let img = ImageCache.shared.image(at: model.content.characterImageURL(id)) {
                Image(uiImage: img)
                    .resizable()
                    .scaledToFit()
            } else {
                let c = model.content.character(id)
                ZStack {
                    Circle().fill(Color(hex: c?.color ?? "#F2B33D"))
                    Text(id == "barq" ? "✨" : String((c?.name ?? "؟").prefix(1)))
                        .titleText(height * 0.35)
                        .foregroundStyle(Color.white)
                }
                .padding(height * 0.08)
            }
        }
        .frame(height: height)
        .accessibilityLabel(Text(model.content.character(id)?.name ?? ""))
    }
}

/// Barq with a glow that grows with the fragments: dim 0–4 / medium 5–9 / strong 10–14.
struct BarqGlow: View {
    let fragments: Int
    var height: CGFloat = 120
    @State var breathe = false
    @EnvironmentObject var model: AppModel

    private var level: Int { fragments >= 10 ? 2 : (fragments >= 5 ? 1 : 0) }

    var body: some View {
        let strength: [Double] = [0.25, 0.55, 0.9]
        let radius: [CGFloat] = [0.18, 0.32, 0.5]
        ZStack {
            Circle()
                .fill(RadialGradient(colors: [Theme.spark.opacity(strength[level]), Theme.spark.opacity(0)],
                                     center: .center, startRadius: 2, endRadius: height * (0.45 + radius[level])))
                .frame(width: height * 1.5, height: height * 1.5)
                .scaleEffect(breathe ? 1.06 : 0.96)
            CharacterImage(id: "barq", height: height)
                .saturation(level == 0 ? 0.55 : 1)
                .shadow(color: Theme.spark.opacity(strength[level]), radius: height * radius[level] * 0.5)
        }
        .frame(width: height * 1.2, height: height * 1.1)
        .onAppear {
            guard !model.reduceMotion else { return }
            withAnimation(.easeInOut(duration: 1.8).repeatForever(autoreverses: true)) { breathe = true }
        }
    }
}

/// The 14 pieces around Barq, coloured by journey, lit when earned.
struct BarqBoard: View {
    @EnvironmentObject var model: AppModel
    var size: CGFloat = 220
    var highlight: String? = nil

    var body: some View {
        let ids = model.content.journeyOrder
        let earned = Set(model.progress.fragments)
        ZStack {
            Circle()
                .fill(Color.white.opacity(0.12))
                .frame(width: size, height: size)
            ForEach(Array(ids.enumerated()), id: \.offset) { i, jid in
                let angle = Double(i) / Double(max(ids.count, 1)) * 2 * Double.pi - Double.pi / 2
                let lit = earned.contains(ProgressRules.fragmentId(jid))
                let r = size * 0.42
                RoundedRectangle(cornerRadius: size * 0.04, style: .continuous)
                    .fill(lit ? model.journeyColor(jid) : Color.white.opacity(0.22))
                    .overlay(RoundedRectangle(cornerRadius: size * 0.04, style: .continuous)
                        .stroke(lit ? Theme.spark : Color.white.opacity(0.4), lineWidth: lit ? 2.5 : 1))
                    .frame(width: size * 0.1, height: size * 0.16)
                    .shadow(color: lit ? Theme.spark.opacity(0.8) : .clear, radius: lit ? 6 : 0)
                    .rotationEffect(.radians(angle + Double.pi / 2))
                    .offset(x: r * CGFloat(cos(angle)), y: r * CGFloat(sin(angle)))
                    .scaleEffect(highlight == jid ? 1.25 : 1)
            }
            BarqGlow(fragments: earned.count, height: size * 0.42)
        }
        .frame(width: size, height: size)
        .environment(\.layoutDirection, .leftToRight)
    }
}

// MARK: - Level chrome

struct StepDots: View {
    let count: Int
    let current: Int

    var body: some View {
        HStack(spacing: 8) {
            ForEach(0..<max(count, 1), id: \.self) { i in
                Circle()
                    .fill(i < current ? Theme.leaf : (i == current ? Theme.spark : Color.white.opacity(0.45)))
                    .frame(width: i == current ? 16 : 12, height: i == current ? 16 : 12)
            }
        }
        .accessibilityHidden(true)
    }
}

/// Guide character + spoken instruction (text is a support; everything is spoken).
struct InstructionBubble: View {
    let character: String
    let text: String
    var compact: Bool = false

    var body: some View {
        HStack(spacing: 8) {
            CharacterImage(id: character, height: compact ? 44 : 58)
            Text(text)
                .bodyText(18)
                .foregroundStyle(Theme.ink)
                .multilineTextAlignment(.leading)
                .lineLimit(3)
                .minimumScaleFactor(compact ? 0.55 : 0.7)
                // In the compact (level top bar) form the text must stay inside the bar's height,
                // so it may not claim its ideal height; minimumScaleFactor then shrinks long lines.
                .fixedSize(horizontal: false, vertical: !compact)
                .padding(.horizontal, 12)
                .padding(.vertical, compact ? 4 : 8)
                .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Theme.cream))
                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(Theme.line, lineWidth: 2))
        }
    }
}

/// Small spoken-text bubble (hints, reveals, session notice).
struct HintBubble: View {
    let text: String
    var tint: Color = Theme.info

    var body: some View {
        HStack(spacing: 8) {
            Image(systemName: "lightbulb.fill").foregroundStyle(Theme.spark)
            Text(text)
                .bodyText(16)
                .foregroundStyle(Color.white)
                .lineLimit(2)
                .minimumScaleFactor(0.7)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 8)
        .background(Capsule().fill(tint))
        .shadow(color: Color.black.opacity(0.15), radius: 4, y: 2)
    }
}

/// Short spark burst (1–3 s celebrations, static when motion is reduced).
struct SparkBurst: View {
    var active: Bool
    var reduceMotion: Bool
    @State var expand = false

    var body: some View {
        ZStack {
            ForEach(0..<10, id: \.self) { i in
                let a = Double(i) / 10.0 * 2 * Double.pi
                let dist: CGFloat = expand ? 130 : 20
                Text("✨")
                    .font(.system(size: 26))
                    .offset(x: dist * CGFloat(cos(a)), y: dist * CGFloat(sin(a)))
                    .opacity(expand ? 0 : 1)
            }
        }
        .allowsHitTesting(false)
        .opacity(active ? 1 : 0)
        .onAppear { fire() }
        .onChange(of: active) { _, _ in fire() }
    }

    private func fire() {
        guard active, !reduceMotion else { return }
        expand = false
        withAnimation(.easeOut(duration: 1.4)) { expand = true }
    }
}

/// Back/home row used on child menu screens.
struct ChildTopBar<Trailing: View>: View {
    var back: (() -> Void)? = nil
    var listen: (() -> Void)? = nil
    /// On a navy screen the buttons are white discs, so they stay visible.
    var onDark: Bool = false
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        HStack(spacing: 12) {
            if let back = back {
                IconButton(symbol: "chevron.backward", tint: Theme.action, filled: !onDark, accessibility: "رجوع", action: back)
            }
            if let listen = listen {
                IconButton(symbol: "speaker.wave.2.fill", tint: Theme.info, filled: !onDark, accessibility: "اسمع", action: listen)
            }
            Spacer(minLength: 8)
            trailing()
        }
    }
}
