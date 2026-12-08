import SwiftUI
import Combine

@main
struct BarqApp: App {
    @StateObject var model = AppModel()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(model)
                .environment(\.layoutDirection, .rightToLeft)
                .environment(\.locale, Locale(identifier: "ar"))
                .preferredColorScheme(.light)
                .statusBarHidden(true)
                .persistentSystemOverlays(.hidden)
        }
    }
}

struct RootView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.scenePhase) var scenePhase
    static let ticker = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    var body: some View {
        ZStack {
            screen
                .id(model.route.key)
                .transition(.opacity)
            if let text = model.bubble {
                VStack {
                    HintBubble(text: text, tint: Theme.night)
                        .padding(.top, 8)
                    Spacer()
                }
                .transition(.move(edge: .top).combined(with: .opacity))
                .allowsHitTesting(false)
            }
            if let notice = model.restoreNotice {
                RestoreNoticeView(outcome: notice) { model.dismissRestoreNotice() }
            }
        }
        .onReceive(RootView.ticker) { _ in
            model.tick(seconds: 1, active: scenePhase == .active)
        }
        .onChange(of: scenePhase) { _, phase in
            if phase != .active {
                model.flushPlayTime()
                model.speech.stop()
            }
        }
    }

    @ViewBuilder
    private var screen: some View {
        switch model.route {
        case .splash: SplashView()
        case .parentIntro: ParentIntroView()
        case .gate(let target): ParentGateView(target: target)
        case .profiles: ProfilesView()
        case .character: CharacterChoiceView()
        case .intro: StoryView(mode: .intro)
        case .map: WorldMapView()
        case .journey(let id): JourneyView(journeyId: id)
        case .game(let id): GameView(gameId: id)
        case .level(let id): LevelScreen(levelId: id)
        case .success(let id): LevelSuccessView(levelId: id)
        case .spark(let id): SparkView(gameId: id)
        case .fragment(let id): FragmentView(journeyId: id)
        case .board: BoardView()
        case .finale: StoryView(mode: .finale)
        case .friends: FriendsView()
        case .goodbye: GoodbyeView()
        case .parent(let tab): ParentAreaView(initialTab: tab)
        }
    }
}

/// S31 — shown to the parent when the saved file had to be restored or reset.
struct RestoreNoticeView: View {
    let outcome: LoadOutcome
    let dismiss: () -> Void

    var body: some View {
        ZStack {
            Color.black.opacity(0.35).ignoresSafeArea()
            Card(fill: Theme.surface, stroke: Theme.info, padding: 22) {
                VStack(spacing: 14) {
                    Image(systemName: "externaldrive.badge.exclamationmark")
                        .font(.system(size: 34))
                        .foregroundStyle(Theme.info)
                    Text("للوالدين")
                        .titleText(22)
                        .foregroundStyle(Theme.night)
                    Text(outcome == .restoredFromBackup
                         ? "تعذّرت قراءة ملف الحفظ، فاستعدنا آخر نسخة سليمة محفوظة على هذا الجهاز. قد تكون آخر خطوة لعب غير محفوظة."
                         : "تعذّرت قراءة ملف الحفظ ونسخته الاحتياطية، فبدأنا من جديد. احتفظنا بالملف التالف على الجهاز ولم نحذفه.")
                        .font(Theme.parent(17))
                        .lineSpacing(-6)
                        .foregroundStyle(Theme.ink)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                    BigButton(title: "حسنًا", symbol: "checkmark", tint: Theme.action, action: dismiss)
                }
                .frame(maxWidth: 460)
            }
        }
    }
}
