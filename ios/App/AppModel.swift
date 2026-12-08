import Foundation
import Combine
import SwiftUI
import UIKit

// MARK: - Routes (ENGINE-SPEC §6, §9)

enum ParentTab: String, CaseIterable, Identifiable {
    case dashboard, settings, profiles, activities, privacy, about, help

    var id: String { rawValue }

    var title: String {
        switch self {
        case .dashboard: return "لوحة الطفل"
        case .settings: return "الإعدادات"
        case .profiles: return "الملفات"
        case .activities: return "أنشطة منزلية"
        case .privacy: return "الخصوصية"
        case .about: return "عن ألعاب برق"
        case .help: return "مساعدة"
        }
    }

    var symbol: String {
        switch self {
        case .dashboard: return "chart.bar.fill"
        case .settings: return "gearshape.fill"
        case .profiles: return "person.2.fill"
        case .activities: return "house.fill"
        case .privacy: return "lock.shield.fill"
        case .about: return "info.circle.fill"
        case .help: return "questionmark.circle.fill"
        }
    }
}

enum GateTarget: Equatable {
    case parent(ParentTab)
    case setupProfiles
    case extendSession
}

enum Route: Equatable {
    case splash
    case parentIntro
    case gate(GateTarget)
    case profiles
    case character
    case intro
    case map
    case journey(String)
    case game(String)
    case level(String)
    case success(String)
    case spark(String)
    case fragment(String)
    case board
    case finale
    case friends
    case goodbye
    case parent(ParentTab)

    /// Child screens count towards the daily session time.
    var isChildPlay: Bool {
        switch self {
        case .character, .intro, .map, .journey, .game, .level, .success, .spark, .fragment, .board, .finale, .friends:
            return true
        case .splash, .parentIntro, .gate, .profiles, .goodbye, .parent:
            return false
        }
    }

    /// A stable key for transitions.
    var key: String {
        switch self {
        case .splash: return "splash"
        case .parentIntro: return "parentIntro"
        case .gate: return "gate"
        case .profiles: return "profiles"
        case .character: return "character"
        case .intro: return "intro"
        case .map: return "map"
        case .journey(let id): return "journey.\(id)"
        case .game(let id): return "game.\(id)"
        case .level(let id): return "level.\(id)"
        case .success(let id): return "success.\(id)"
        case .spark(let id): return "spark.\(id)"
        case .fragment(let id): return "fragment.\(id)"
        case .board: return "board"
        case .finale: return "finale"
        case .friends: return "friends"
        case .goodbye: return "goodbye"
        case .parent(let t): return "parent.\(t.rawValue)"
        }
    }
}

enum Celebration: Equatable {
    case spark(String)      // game id
    case fragment(String)   // journey id
    case finale
}

struct LevelResult: Equatable {
    var levelId: String
    var predictionText: String?
    var grant: Grant
}

struct LaunchOptions: Equatable {
    var route: String?
    var arg: String?
    var demo: Bool = false

    init(arguments: [String]) {
        var i = 0
        while i < arguments.count {
            let a = arguments[i]
            if a == "-route", i + 1 < arguments.count {
                route = arguments[i + 1]
                i += 1
            } else if a == "-arg", i + 1 < arguments.count {
                arg = arguments[i + 1]
                i += 1
            } else if a == "-demo" {
                demo = true
            }
            i += 1
        }
    }
}

// MARK: - App model

@MainActor
final class AppModel: ObservableObject {
    @Published var route: Route = .splash
    @Published private(set) var data: AppData
    @Published var restoreNotice: LoadOutcome? = nil
    @Published var bubble: String? = nil
    @Published private(set) var pending: [Celebration] = []
    @Published var lastResult: LevelResult? = nil

    let content: BarqContent
    let catalog: ProgressCatalog
    let speech = Speech()
    let tones = Tones()
    let options: LaunchOptions

    private let store: StateStore
    private var persist = true
    private var clock = SessionClock()
    private var pendingSeconds: Double = 0
    private var returnRoute: Route = .map

    init(arguments: [String] = ProcessInfo.processInfo.arguments) {
        let opts = LaunchOptions(arguments: arguments)
        options = opts
        let loaded = ContentLoader.load()
        content = loaded
        let cat = ProgressCatalog(content: loaded)
        catalog = cat
        store = StateStore(directory: StateStore.defaultDirectory())
        // XCTest host launch: never touch the user's file
        let underTests = ProcessInfo.processInfo.environment["XCTestConfigurationFilePath"] != nil
        if opts.demo || underTests {
            persist = false
            var d = AppData()
            d.settings.parentIntroDone = true
            let profile = Profile(id: "demo-saif", nickname: "سيف", ageBand: "5-6", character: "saif")
            d.profiles = [profile]
            d.activeProfileId = profile.id
            d.progress[profile.id] = ProgressRules.demoProgress(catalog: cat)
            data = d
        } else {
            let result = store.load()
            data = result.data
            if result.outcome == .restoredFromBackup || result.outcome == .resetAfterCorruption {
                restoreNotice = result.outcome
            }
        }
        speech.enabled = data.settings.voiceOn
        tones.enabled = data.settings.soundsOn
        Tones.configureSession()
        if let name = opts.route {
            route = AppModel.route(named: name, arg: opts.arg)
        }
    }

    static func route(named name: String, arg: String?) -> Route {
        switch name {
        case "parentIntro": return .parentIntro
        case "gate": return .gate(.parent(.dashboard))
        case "profiles": return .profiles
        case "character": return .character
        case "intro": return .intro
        case "map": return .map
        case "journey": return .journey(arg ?? "J02")
        case "game": return .game(arg ?? "J02G01")
        case "level": return .level(arg ?? "J02G01L04")
        case "success": return .success(arg ?? "J02G01L03")
        case "spark": return .spark(arg ?? "J02G01")
        case "fragment": return .fragment(arg ?? "J01")
        case "board": return .board
        case "finale": return .finale
        case "friends": return .friends
        case "goodbye": return .goodbye
        case "parent": return .parent(.dashboard)
        case "settings": return .parent(.settings)
        case "privacy": return .parent(.privacy)
        case "activities": return .parent(.activities)
        case "about": return .parent(.about)
        case "help": return .parent(.help)
        default: return .map
        }
    }

    // MARK: derived

    var settings: AppSettings { data.settings }
    var activeProfile: Profile? { data.activeProfile }

    var progress: ProfileProgress {
        guard let id = data.activeProfileId else { return ProfileProgress() }
        return data.progress(for: id)
    }

    var reduceMotion: Bool { data.settings.reduceMotion || UIAccessibility.isReduceMotionEnabled }

    var playerCharacter: String {
        let c = activeProfile?.character ?? ""
        return c.isEmpty ? "saif" : c
    }

    func journeyStatus(_ id: String) -> JourneyStatus {
        ProgressRules.journeyStatus(id, catalog: catalog, progress: progress, exploreMode: data.settings.exploreMode)
    }

    func gameStatus(_ id: String) -> GameStatus {
        guard let g = catalog.game(id) else { return .new }
        return ProgressRules.gameStatus(g, progress: progress)
    }

    func levelStatus(_ levelId: String) -> LevelStatus {
        guard let g = catalog.gameOf(level: levelId) else { return .locked }
        return ProgressRules.levelStatus(levelId, in: g, progress: progress)
    }

    var fragmentCount: Int { progress.fragments.count }
    var finaleAvailable: Bool { ProgressRules.finaleAvailable(catalog: catalog, progress: progress) }

    func journeyColor(_ id: String) -> Color {
        Color(hex: content.journey(id)?.color ?? Theme.journeyFallbackColors[id] ?? "#A25A00")
    }

    /// Where the child should land after start-up.
    var homeRoute: Route {
        if !data.settings.parentIntroDone { return .parentIntro }
        guard let p = activeProfile else { return .profiles }
        if p.character.isEmpty { return .character }
        if !progress.introSeen { return .intro }
        return .map
    }

    // MARK: navigation

    func go(_ r: Route) {
        if case .gate = r {
            if case .gate = route {} else { returnRoute = route }
        }
        if case .parent = r {} else { speech.stop() }
        withAnimation(.easeInOut(duration: 0.25)) { route = r }
    }

    func finishSplash() {
        if route == .splash { go(homeRoute) }
    }

    func openParentArea(_ tab: ParentTab = .dashboard) {
        go(.gate(.parent(tab)))
    }

    func gatePassed(_ target: GateTarget) {
        switch target {
        case .parent(let tab): go(.parent(tab))
        case .setupProfiles: go(.profiles)
        case .extendSession: extendSession()
        }
    }

    func gateCancelled(_ target: GateTarget) {
        switch target {
        case .setupProfiles: go(.parentIntro)
        case .extendSession: go(.goodbye)
        case .parent:
            let back = returnRoute
            if case .gate = back { go(homeRoute) } else { go(back) }
        }
    }

    func closeParentArea() {
        go(homeRoute)
    }

    // MARK: celebrations & levels

    /// Saves the completed level BEFORE any celebration (§4), then shows the success screen.
    func completeLevel(_ levelId: String, prediction: (optionId: String, label: String)?, moves: Int?) {
        guard data.activeProfileId != nil else {
            lastResult = LevelResult(levelId: levelId, predictionText: nil, grant: Grant())
            go(.success(levelId))
            return
        }
        let (grant, text) = saveCompletedLevel(levelId, prediction: prediction, moves: moves)
        var queue: [Celebration] = []
        if let s = grant.spark { queue.append(.spark(String(s.dropFirst("spark.".count)))) }
        if let f = grant.fragment { queue.append(.fragment(String(f.dropFirst("fragment.".count)))) }
        if grant.finaleUnlocked { queue.append(.finale) }
        pending = queue
        lastResult = LevelResult(levelId: levelId, predictionText: text, grant: grant)
        go(.success(levelId))
    }

    /// Records a completed level (progress, spark, fragment, prediction) and saves it, without any navigation.
    /// Also used when the child leaves during the short pause after the last step, so nothing earned is lost.
    @discardableResult
    func saveCompletedLevel(_ levelId: String, prediction: (optionId: String, label: String)?,
                            moves: Int?) -> (grant: Grant, text: String?) {
        guard let pid = data.activeProfileId else { return (Grant(), nil) }
        flushPlayTime()
        var p = data.progress(for: pid)
        let grant = ProgressRules.completeLevel(levelId, catalog: catalog, progress: &p)
        var text: String? = nil
        if let pr = prediction {
            p.predictions[levelId] = pr.optionId
            if let m = moves {
                text = "توقعت: \(pr.label) — احتجت: \(arabicDigits(m)) نقلات"
            }
        }
        data.progress[pid] = p
        save()
        return (grant, text)
    }

    /// Next celebration, or the map when there is none left.
    func advanceCelebration() {
        if pending.isEmpty {
            go(.map)
            return
        }
        let c = pending.removeFirst()
        switch c {
        case .spark(let g): go(.spark(g))
        case .fragment(let j): go(.fragment(j))
        case .finale: go(.finale)
        }
    }

    func nextAfterSuccess(_ levelId: String) {
        if !pending.isEmpty {
            advanceCelebration()
            return
        }
        guard let game = catalog.gameOf(level: levelId) else { go(.map); return }
        if let i = game.levelIds.firstIndex(of: levelId), i + 1 < game.levelIds.count {
            let next = game.levelIds[i + 1]
            if content.level(next) != nil { go(.level(next)); return }
        }
        go(.game(game.id))
    }

    func backAfterSuccess(_ levelId: String) {
        if !pending.isEmpty {
            advanceCelebration()
            return
        }
        if let game = catalog.gameOf(level: levelId) { go(.game(game.id)) } else { go(.map) }
    }

    func continueTarget() -> String? {
        ProgressRules.continueLevel(catalog: catalog, progress: progress, exploreMode: data.settings.exploreMode)
    }

    func recordHint(_ levelId: String) {
        mutateProgress { $0.hints[levelId, default: 0] += 1 }
    }

    func markIntroSeen() { mutateProgress { $0.introSeen = true } }

    func markStorySeen(_ journeyId: String) {
        if progress.storiesSeen.contains(journeyId) { return }
        mutateProgress { $0.storiesSeen.append(journeyId) }
    }

    func markFinaleSeen() {
        if progress.finaleSeen { return }
        mutateProgress { $0.finaleSeen = true }
    }

    private func mutateProgress(_ change: (inout ProfileProgress) -> Void) {
        guard let pid = data.activeProfileId else { return }
        var p = data.progress(for: pid)
        change(&p)
        data.progress[pid] = p
        save()
    }

    // MARK: profiles & settings (parent area)

    @discardableResult
    func addProfile(nickname: String, ageBand: String) -> Profile {
        let name = nickname.trimmingCharacters(in: .whitespacesAndNewlines)
        let profile = Profile(nickname: name.isEmpty ? "طفل" : name, ageBand: ageBand)
        data.profiles.append(profile)
        data.progress[profile.id] = ProfileProgress()
        if data.activeProfileId == nil { data.activeProfileId = profile.id }
        save()
        return profile
    }

    func selectProfile(_ id: String) {
        flushPlayTime()
        data.activeProfileId = id
        save()
    }

    func renameProfile(_ id: String, to name: String) {
        let n = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !n.isEmpty, let i = data.profiles.firstIndex(where: { $0.id == id }) else { return }
        data.profiles[i].nickname = n
        save()
    }

    func deleteProfile(_ id: String) {
        data.profiles.removeAll { $0.id == id }
        data.progress[id] = nil
        if data.activeProfileId == id { data.activeProfileId = data.profiles.first?.id }
        // the backup must not keep the deleted child either
        guard persist else { return }
        do {
            try store.saveReplacingBackup(data)
        } catch {
            // nothing is logged (no nicknames, no progress)
        }
    }

    func setCharacter(_ character: String) {
        guard let pid = data.activeProfileId, let i = data.profiles.firstIndex(where: { $0.id == pid }) else { return }
        data.profiles[i].character = character
        save()
    }

    func updateSettings(_ change: (inout AppSettings) -> Void) {
        var s = data.settings
        change(&s)
        data.settings = s
        speech.enabled = s.voiceOn
        tones.enabled = s.soundsOn
        if !s.voiceOn { speech.stop() }
        save()
    }

    func toggleMute() {
        let on = !(data.settings.voiceOn || data.settings.soundsOn)
        updateSettings { s in
            s.voiceOn = on
            s.soundsOn = on
        }
    }

    func finishParentIntro() {
        updateSettings { $0.parentIntroDone = true }
    }

    func deleteAllData() {
        speech.stop()
        if persist { store.deleteAll() }
        data = AppData()
        pending = []
        lastResult = nil
        go(.parentIntro)
    }

    func dismissRestoreNotice() { restoreNotice = nil }

    // MARK: persistence

    func save() {
        guard persist else { return }
        do {
            try store.save(data)
        } catch {
            // keep playing; the next save retries (nothing is logged: no nicknames, no progress)
        }
    }

    // MARK: session clock

    func tick(seconds: Double, active: Bool) {
        guard active, route.isChildPlay, let pid = data.activeProfileId else { return }
        pendingSeconds += seconds
        let day = SessionClock.dayKey()
        let used = (data.progress(for: pid).playMinutes[day] ?? 0) + pendingSeconds / 60.0
        if pendingSeconds >= 30 { flushPlayTime() }
        let event = clock.evaluate(profileId: pid, day: day, usedMinutes: used, baseMinutes: data.settings.sessionLimitMin)
        switch event {
        case .idle:
            break
        case .warning:
            let line = "بقي وقت قليل على نهاية اللعب اليوم."
            showBubble(line)
            speech.speak(line)
        case .limit:
            flushPlayTime()
            go(.goodbye)
        }
    }

    func flushPlayTime() {
        guard pendingSeconds > 0, let pid = data.activeProfileId else {
            pendingSeconds = 0
            return
        }
        let day = SessionClock.dayKey()
        var p = data.progress(for: pid)
        p.playMinutes[day, default: 0] += pendingSeconds / 60.0
        pendingSeconds = 0
        data.progress[pid] = p
        save()
    }

    func minutesToday(_ profileId: String) -> Double {
        let day = SessionClock.dayKey()
        var m = data.progress(for: profileId).playMinutes[day] ?? 0
        if profileId == data.activeProfileId { m += pendingSeconds / 60.0 }
        return m
    }

    func extendSession(minutes: Double = 10) {
        if let pid = data.activeProfileId {
            clock.extend(profileId: pid, day: SessionClock.dayKey(), minutes: minutes)
        }
        go(.map)
    }

    func showBubble(_ text: String) {
        bubble = text
        Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: 4_000_000_000)
            if self?.bubble == text { self?.bubble = nil }
        }
    }

    // MARK: audio helpers

    func say(_ text: String?, then completion: (() -> Void)? = nil) {
        speech.speak(text, then: completion)
    }

    func play(_ sound: UISound) { tones.play(sound) }

    func playSound(_ sound: Sound?) {
        guard let sound = sound else { return }
        if !sound.beeps.isEmpty {
            tones.playBeeps(sound.beeps)
        } else if let s = sound.say {
            speech.speak(s)
        }
    }
}
