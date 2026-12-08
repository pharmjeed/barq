import SwiftUI

// MARK: - S08 World map

struct MapPath: Shape {
    var points: [CGPoint]

    func path(in rect: CGRect) -> Path {
        var p = Path()
        guard let first = points.first else { return p }
        p.move(to: first)
        for i in 1..<max(points.count, 1) {
            let a = points[i - 1]
            let b = points[i]
            let mid = CGPoint(x: (a.x + b.x) / 2, y: (a.y + b.y) / 2)
            p.addQuadCurve(to: mid, control: CGPoint(x: a.x, y: a.y))
            p.addQuadCurve(to: b, control: CGPoint(x: b.x, y: b.y))
        }
        return p
    }
}

struct WorldMapView: View {
    @EnvironmentObject var model: AppModel
    @State var shakeId: String? = nil
    @State var shakeCount = 0

    private let spacing: CGFloat = 132

    var body: some View {
        ZStack {
            SceneBackground(tint: Theme.gold)
            VStack(spacing: 4) {
                topBar
                mapPath
                bottomBar
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
        }
        .onAppear {
            if let name = model.activeProfile?.nickname, !name.isEmpty {
                model.say("أهلًا \(name)! اختر رحلة.")
            } else {
                model.say("اختر رحلة.")
            }
        }
    }

    private var topBar: some View {
        HStack(spacing: 12) {
            Button { model.go(.board) } label: {
                HStack(spacing: 6) {
                    BarqBoard(size: 62)
                    Text("\(arabicDigits(model.fragmentCount))/\(arabicDigits(14))")
                        .font(Theme.body(16))
                        .foregroundStyle(Theme.ink)
                }
            }
            .buttonStyle(SoftPressStyle())
            .accessibilityLabel(Text("لوحة برق"))
            IconButton(symbol: "person.3.fill", tint: Color(hex: "#7A4BA8"), accessibility: "الأصدقاء") {
                model.go(.friends)
            }
            if model.finaleAvailable {
                IconButton(symbol: "sparkles", tint: Theme.accent, accessibility: "الخاتمة") { model.go(.finale) }
            }
            Spacer()
            IconButton(symbol: (model.settings.voiceOn || model.settings.soundsOn) ? "speaker.wave.2.fill" : "speaker.slash.fill",
                       tint: Theme.info, accessibility: "الصوت") {
                model.toggleMute()
            }
            Image(systemName: "gearshape.fill")
                .font(.system(size: 22))
                .foregroundStyle(Theme.neutral.opacity(0.7))
                .frame(width: 48, height: 48)
                .contentShape(Rectangle())
                .onLongPressGesture(minimumDuration: 2) {
                    model.openParentArea()
                }
                .accessibilityLabel(Text("للكبار: اضغط مطولًا"))
        }
        .frame(height: 64)
    }

    private var bottomBar: some View {
        HStack {
            if let target = model.continueTarget(), model.content.level(target) != nil {
                BigButton(title: "تابع", symbol: "play.fill", tint: Theme.success) {
                    model.go(.level(target))
                }
            }
            Spacer()
            CharacterImage(id: model.playerCharacter, height: 60)
        }
        .frame(height: 64)
    }

    private var mapPath: some View {
        GeometryReader { geo in
            let ids = model.content.journeyOrder
            let total = CGFloat(ids.count) * spacing + 80
            let h = geo.size.height
            let points: [CGPoint] = ids.indices.map { i in
                let x = total - 40 - spacing * (CGFloat(i) + 0.5)
                let y = h * 0.5 + h * 0.24 * CGFloat(sin(Double(i) * 1.1))
                return CGPoint(x: x, y: y)
            }
            ScrollViewReader { proxy in
                ScrollView(.horizontal, showsIndicators: false) {
                    ZStack(alignment: .topLeading) {
                        // Invisible scroll anchors with real frames, laid out with the same x as the
                        // nodes (a node placed with .position fills the whole ZStack, so scrolling to
                        // it centred the middle of the map instead of the child's journey).
                        HStack(spacing: 0) {
                            ForEach(Array(ids.reversed()), id: \.self) { jid in
                                Color.clear
                                    .frame(width: spacing, height: 1)
                                    .id(jid)
                            }
                        }
                        .padding(.leading, 40)
                        MapPath(points: points)
                            .stroke(Theme.accent.opacity(0.45), style: StrokeStyle(lineWidth: 10, lineCap: .round, dash: [2, 18]))
                        ForEach(Array(ids.enumerated()), id: \.offset) { i, jid in
                            node(jid, number: i + 1)
                                .position(points[i])
                        }
                    }
                    .frame(width: total, height: h)
                }
                .onAppear {
                    let focus = currentJourney(ids)
                    DispatchQueue.main.async {
                        proxy.scrollTo(focus, anchor: .center)
                    }
                }
            }
        }
        .environment(\.layoutDirection, .leftToRight)
    }

    private func currentJourney(_ ids: [String]) -> String {
        if let lvl = model.continueTarget(), let g = model.catalog.gameOf(level: lvl) { return g.journeyId }
        return ids.first ?? "J01"
    }

    private func node(_ jid: String, number: Int) -> some View {
        let status = model.journeyStatus(jid)
        let journey = model.content.journey(jid)
        let color = model.journeyColor(jid)
        let locked = status == .locked
        return Button {
            tapNode(jid, status: status, exists: journey != nil)
        } label: {
            VStack(spacing: 2) {
                ZStack {
                    Circle()
                        .fill(locked ? Color.gray.opacity(0.35) : color)
                        .frame(width: 82, height: 82)
                        .overlay(Circle().stroke(Color.white, lineWidth: 4))
                        .shadow(color: status == .completed ? Theme.spark : Color.black.opacity(0.15),
                                radius: status == .completed ? 10 : 4)
                    Text(journey?.icon ?? "✨")
                        .font(.system(size: 36))
                        .opacity(locked ? 0.45 : 1)
                    badge(status)
                        .offset(x: 30, y: -30)
                }
                .pulse(status == .available && journey != nil, cornerRadius: 41)
                Text(journey?.title ?? arabicDigits(number))
                    .font(Theme.body(13))
                    .foregroundStyle(Theme.ink.opacity(locked ? 0.5 : 1))
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                    .frame(width: 118)
            }
            .modifier(ShakeEffect(shakes: shakeId == jid ? CGFloat(shakeCount) : 0))
            .animation(.easeInOut(duration: 0.4), value: shakeCount)
        }
        .buttonStyle(SoftPressStyle())
        .accessibilityLabel(Text(journey?.title ?? ""))
    }

    @ViewBuilder
    private func badge(_ status: JourneyStatus) -> some View {
        let symbol: String = {
            switch status {
            case .locked: return "lock.fill"
            case .available: return "sparkle"
            case .inProgress: return "circle.lefthalf.filled"
            case .completed: return "star.fill"
            }
        }()
        let tint: Color = {
            switch status {
            case .locked: return Theme.neutral
            case .available: return Theme.accent
            case .inProgress: return Theme.info
            case .completed: return Theme.gold
            }
        }()
        Image(systemName: symbol)
            .font(.system(size: 15, weight: .bold))
            .foregroundStyle(Color.white)
            .frame(width: 30, height: 30)
            .background(Circle().fill(tint))
            .overlay(Circle().stroke(Color.white, lineWidth: 2))
    }

    private func tapNode(_ jid: String, status: JourneyStatus, exists: Bool) {
        if status == .locked {
            shakeId = jid
            shakeCount += 1
            model.play(.wobble)
            model.say("هذه الرحلة ما زالت مغلقة. أكمل الرحلة التي قبلها لتفتحها.")
            return
        }
        guard exists else {
            shakeId = jid
            shakeCount += 1
            model.say("هذه الرحلة تُجهَّز الآن، وستصل قريبًا.")
            return
        }
        model.play(.tap)
        model.go(.journey(jid))
    }
}

// MARK: - S09–S11 Journey (story + five games)

struct JourneyView: View {
    @EnvironmentObject var model: AppModel
    let journeyId: String

    var body: some View {
        let journey = model.content.journey(journeyId)
        let tint = model.journeyColor(journeyId)
        ZStack {
            SceneBackground(tint: tint)
            if let journey = journey {
                VStack(spacing: 8) {
                    ChildTopBar(back: { model.go(.map) }, listen: { speakStory(journey) }) {
                        Text(journey.icon + " " + journey.title)
                            .font(Theme.title(24))
                            .foregroundStyle(Theme.ink)
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                    }
                    HStack(alignment: .center, spacing: 14) {
                        CharacterImage(id: journey.guides.first ?? "barq", height: 120)
                        Text(journey.story)
                            .font(Theme.body(17))
                            .foregroundStyle(Theme.ink)
                            .lineLimit(4)
                            .minimumScaleFactor(0.7)
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(RoundedRectangle(cornerRadius: Theme.radius).fill(Color.white.opacity(0.85)))
                    }
                    .frame(maxHeight: 130)
                    HStack(spacing: 10) {
                        ForEach(journey.games) { g in gameTile(g, tint: tint) }
                    }
                    .frame(maxHeight: .infinity)
                }
                .padding(12)
            } else {
                MissingContentView { model.go(.map) }
            }
        }
        .onAppear {
            guard let journey = journey else { return }
            if model.progress.storiesSeen.contains(journeyId) {
                model.say(journey.title)
            } else {
                speakStory(journey)
                model.markStorySeen(journeyId)
            }
        }
    }

    private func speakStory(_ j: Journey) {
        model.say(j.title + ". " + j.story)
    }

    private func gameTile(_ g: Game, tint: Color) -> some View {
        let status = model.gameStatus(g.id)
        return Button {
            model.play(.tap)
            model.go(.game(g.id))
        } label: {
            VStack(spacing: 6) {
                Text(g.icon).font(.system(size: 40))
                Text(g.title)
                    .font(Theme.body(14))
                    .foregroundStyle(Theme.ink)
                    .lineLimit(2)
                    .multilineTextAlignment(.center)
                    .minimumScaleFactor(0.7)
                Image(systemName: status == .completed ? "sparkle" : (status == .inProgress ? "circle.lefthalf.filled" : "circle"))
                    .font(.system(size: 20, weight: .bold))
                    .foregroundStyle(status == .completed ? Theme.gold : (status == .inProgress ? Theme.info : Color.gray.opacity(0.5)))
            }
            .padding(8)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(RoundedRectangle(cornerRadius: Theme.radius, style: .continuous).fill(Color.white))
            .overlay(RoundedRectangle(cornerRadius: Theme.radius, style: .continuous)
                .stroke(status == .completed ? Theme.spark : tint.opacity(0.5), lineWidth: status == .completed ? 4 : 2))
            .shadow(color: status == .completed ? Theme.spark.opacity(0.6) : .clear, radius: 6)
        }
        .buttonStyle(SoftPressStyle())
        .accessibilityLabel(Text(g.title))
    }
}

// MARK: - S12 Game (five level dots)

struct GameView: View {
    @EnvironmentObject var model: AppModel
    let gameId: String
    @State var shake = 0
    @State var shakeId = ""

    var body: some View {
        let game = model.content.game(gameId)
        let tint = model.journeyColor(game?.journeyId ?? "")
        ZStack {
            SceneBackground(tint: tint)
            if let game = game {
                VStack(spacing: 10) {
                    ChildTopBar(back: { model.go(.journey(game.journeyId)) }, listen: { model.say(game.title) }) {
                        if model.gameStatus(game.id) == .completed {
                            Image(systemName: "sparkle")
                                .font(.system(size: 30, weight: .bold))
                                .foregroundStyle(Theme.gold)
                        }
                    }
                    HStack(spacing: 12) {
                        Text(game.icon).font(.system(size: 54))
                        Text(game.title)
                            .font(Theme.title(28))
                            .foregroundStyle(Theme.ink)
                    }
                    Spacer(minLength: 0)
                    HStack(spacing: 18) {
                        ForEach(game.levels) { level in levelDot(level, tint: tint) }
                    }
                    Spacer(minLength: 0)
                }
                .padding(12)
            } else {
                MissingContentView { model.go(.map) }
            }
        }
        .onAppear { if let g = game { model.say(g.title) } }
    }

    private func levelDot(_ level: Level, tint: Color) -> some View {
        let status = model.levelStatus(level.id)
        return Button {
            if status == .locked {
                shakeId = level.id
                shake += 1
                model.play(.wobble)
                model.say("أكمل المرحلة التي قبلها أولًا.")
            } else {
                model.play(.tap)
                model.go(.level(level.id))
            }
        } label: {
            ZStack {
                Circle()
                    .fill(status == .locked ? Color.gray.opacity(0.3) : (status == .completed ? Theme.success : tint))
                    .frame(width: 92, height: 92)
                    .overlay(Circle().stroke(Color.white, lineWidth: 4))
                    .shadow(color: Color.black.opacity(0.12), radius: 4, y: 2)
                if status == .locked {
                    Image(systemName: "lock.fill").font(.system(size: 28)).foregroundStyle(Color.white)
                } else {
                    Text(arabicDigits(level.number))
                        .font(.system(size: 38, weight: .heavy, design: .rounded))
                        .foregroundStyle(Color.white)
                }
                if status == .completed {
                    Image(systemName: "star.fill")
                        .font(.system(size: 18))
                        .foregroundStyle(Theme.spark)
                        .offset(x: 32, y: -32)
                }
            }
            .pulse(status == .available, cornerRadius: 46)
            .modifier(ShakeEffect(shakes: shakeId == level.id ? CGFloat(shake) : 0))
            .animation(.easeInOut(duration: 0.4), value: shake)
        }
        .buttonStyle(SoftPressStyle())
        .accessibilityLabel(Text(level.title))
    }
}

/// Shown when a route names content that is not bundled yet.
struct MissingContentView: View {
    let back: () -> Void

    var body: some View {
        VStack(spacing: 14) {
            Text("🧩").font(.system(size: 60))
            Text("هذا الجزء يُجهَّز الآن.")
                .font(Theme.title(24))
                .foregroundStyle(Theme.ink)
            BigButton(symbol: "house.fill", tint: Theme.action, action: back)
        }
    }
}
