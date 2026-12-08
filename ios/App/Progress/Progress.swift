import Foundation

// MARK: - Persistent per-profile progress (ENGINE-SPEC §5 shape)

struct ProfileProgress: Codable, Equatable {
    var completedLevels: [String] = []
    var sparks: [String] = []
    var fragments: [String] = []
    var finaleSeen: Bool = false
    var introSeen: Bool = false
    var hints: [String: Int] = [:]
    var predictions: [String: String] = [:]
    var storiesSeen: [String] = []
    var playMinutes: [String: Double] = [:]
    var lastLevel: String? = nil

    init() {}

    enum CodingKeys: String, CodingKey {
        case completedLevels, sparks, fragments, finaleSeen, introSeen, hints, predictions, storiesSeen,
             playMinutes, lastLevel
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        completedLevels = (try? c.decodeIfPresent([String].self, forKey: .completedLevels)) ?? []
        sparks = (try? c.decodeIfPresent([String].self, forKey: .sparks)) ?? []
        fragments = (try? c.decodeIfPresent([String].self, forKey: .fragments)) ?? []
        finaleSeen = (try? c.decodeIfPresent(Bool.self, forKey: .finaleSeen)) ?? false
        introSeen = (try? c.decodeIfPresent(Bool.self, forKey: .introSeen)) ?? false
        hints = (try? c.decodeIfPresent([String: Int].self, forKey: .hints)) ?? [:]
        predictions = (try? c.decodeIfPresent([String: String].self, forKey: .predictions)) ?? [:]
        storiesSeen = (try? c.decodeIfPresent([String].self, forKey: .storiesSeen)) ?? []
        playMinutes = (try? c.decodeIfPresent([String: Double].self, forKey: .playMinutes)) ?? [:]
        lastLevel = (try? c.decodeIfPresent(String.self, forKey: .lastLevel)) ?? nil
    }
}

// MARK: - Catalog (structure only, so rules can be tested without content files)

struct CatalogGame: Equatable {
    var id: String
    var journeyId: String
    var levelIds: [String]
}

struct CatalogJourney: Equatable {
    var id: String
    var games: [CatalogGame]
}

struct ProgressCatalog: Equatable {
    var journeys: [CatalogJourney]

    init(journeys: [CatalogJourney]) {
        self.journeys = journeys
    }

    /// From the content: every journey id of index.json (missing files → no games, so never completable).
    init(content: BarqContent) {
        journeys = content.journeyOrder.map { jid in
            let games = content.journey(jid)?.games.map { g in
                CatalogGame(id: g.id, journeyId: jid, levelIds: g.levels.map { $0.id })
            } ?? []
            return CatalogJourney(id: jid, games: games)
        }
    }

    /// The full 14 × 5 × 5 structure using the content id pattern (tests, demo seeding).
    static func synthetic(journeys count: Int = 14) -> ProgressCatalog {
        let js = (1...count).map { n -> CatalogJourney in
            let jid = "J" + twoDigits(n)
            let games = (1...5).map { g -> CatalogGame in
                let gid = jid + "G" + twoDigits(g)
                return CatalogGame(id: gid, journeyId: jid, levelIds: (1...5).map { gid + "L" + twoDigits($0) })
            }
            return CatalogJourney(id: jid, games: games)
        }
        return ProgressCatalog(journeys: js)
    }

    func game(_ id: String) -> CatalogGame? {
        for j in journeys {
            if let g = j.games.first(where: { $0.id == id }) { return g }
        }
        return nil
    }

    func journey(_ id: String) -> CatalogJourney? { journeys.first { $0.id == id } }

    func gameOf(level: String) -> CatalogGame? {
        for j in journeys {
            if let g = j.games.first(where: { $0.levelIds.contains(level) }) { return g }
        }
        return nil
    }
}

// MARK: - States (§4)

enum JourneyStatus: Equatable { case locked, available, inProgress, completed }
enum GameStatus: Equatable { case new, inProgress, completed }
enum LevelStatus: Equatable { case locked, available, completed }

/// What a completed level granted (each at most once, ever).
struct Grant: Equatable {
    var newLevel: Bool = false
    var spark: String? = nil
    var fragment: String? = nil
    var finaleUnlocked: Bool = false

    var isEmpty: Bool { !newLevel && spark == nil && fragment == nil && !finaleUnlocked }
}

enum ProgressRules {
    static func sparkId(_ gameId: String) -> String { "spark.\(gameId)" }
    static func fragmentId(_ journeyId: String) -> String { "fragment.\(journeyId)" }

    /// Records a completed level and grants spark / fragment / finale exactly once.
    @discardableResult
    static func completeLevel(_ levelId: String, catalog: ProgressCatalog, progress p: inout ProfileProgress) -> Grant {
        var grant = Grant()
        let hadFinale = finaleAvailable(catalog: catalog, progress: p)
        if !p.completedLevels.contains(levelId) {
            p.completedLevels.append(levelId)
            grant.newLevel = true
        }
        p.lastLevel = levelId
        guard let game = catalog.gameOf(level: levelId) else { return grant }
        let done = Set(p.completedLevels)
        let spark = sparkId(game.id)
        if !game.levelIds.isEmpty && game.levelIds.allSatisfy({ done.contains($0) }) && !p.sparks.contains(spark) {
            p.sparks.append(spark)
            grant.spark = spark
        }
        if let journey = catalog.journey(game.journeyId) {
            let frag = fragmentId(journey.id)
            let sparks = Set(p.sparks)
            if !journey.games.isEmpty && journey.games.allSatisfy({ sparks.contains(sparkId($0.id)) })
                && !p.fragments.contains(frag) {
                p.fragments.append(frag)
                grant.fragment = frag
            }
        }
        if !hadFinale && finaleAvailable(catalog: catalog, progress: p) {
            grant.finaleUnlocked = true
        }
        return grant
    }

    /// Finale: all journeys of the catalog (14) have their fragment; never earlier.
    static func finaleAvailable(catalog: ProgressCatalog, progress p: ProfileProgress) -> Bool {
        guard !catalog.journeys.isEmpty else { return false }
        let frags = Set(p.fragments)
        return catalog.journeys.allSatisfy { frags.contains(fragmentId($0.id)) }
    }

    static func isJourneyAvailable(_ journeyId: String, catalog: ProgressCatalog, progress p: ProfileProgress,
                                   exploreMode: Bool) -> Bool {
        if exploreMode { return true }
        guard let idx = catalog.journeys.firstIndex(where: { $0.id == journeyId }) else { return false }
        if idx == 0 { return true }
        if p.fragments.contains(fragmentId(catalog.journeys[idx - 1].id)) { return true }
        if p.fragments.contains(fragmentId(journeyId)) { return true }
        // progress made earlier (e.g. while explore mode was on) keeps the journey open
        return hasProgress(in: catalog.journeys[idx], progress: p)
    }

    static func hasProgress(in journey: CatalogJourney, progress p: ProfileProgress) -> Bool {
        let done = Set(p.completedLevels)
        return journey.games.contains { g in g.levelIds.contains { done.contains($0) } }
    }

    static func journeyStatus(_ journeyId: String, catalog: ProgressCatalog, progress p: ProfileProgress,
                              exploreMode: Bool) -> JourneyStatus {
        if p.fragments.contains(fragmentId(journeyId)) { return .completed }
        guard let j = catalog.journey(journeyId) else { return .locked }
        if hasProgress(in: j, progress: p) { return .inProgress }
        return isJourneyAvailable(journeyId, catalog: catalog, progress: p, exploreMode: exploreMode) ? .available : .locked
    }

    static func gameStatus(_ game: CatalogGame, progress p: ProfileProgress) -> GameStatus {
        if p.sparks.contains(sparkId(game.id)) { return .completed }
        let done = Set(p.completedLevels)
        return game.levelIds.contains { done.contains($0) } ? .inProgress : .new
    }

    /// Level n+1 opens after level n; completed levels stay replayable.
    static func levelStatus(_ levelId: String, in game: CatalogGame, progress p: ProfileProgress) -> LevelStatus {
        let done = Set(p.completedLevels)
        if done.contains(levelId) { return .completed }
        guard let i = game.levelIds.firstIndex(of: levelId) else { return .locked }
        if i == 0 { return .available }
        return done.contains(game.levelIds[i - 1]) ? .available : .locked
    }

    /// The first level of a game that is not yet completed (or the last one when all are).
    static func resumeLevel(in game: CatalogGame, progress p: ProfileProgress) -> String? {
        let done = Set(p.completedLevels)
        return game.levelIds.first { !done.contains($0) } ?? game.levelIds.last
    }

    /// «تابع»: the level after the last one played, else the first open level of the furthest journey.
    static func continueLevel(catalog: ProgressCatalog, progress p: ProfileProgress, exploreMode: Bool) -> String? {
        if let last = p.lastLevel, let game = catalog.gameOf(level: last) {
            let done = Set(p.completedLevels)
            if !done.contains(last) { return last }
            if let next = game.levelIds.first(where: { !done.contains($0) }) { return next }
            if let j = catalog.journey(game.journeyId) {
                for g in j.games {
                    if let l = g.levelIds.first(where: { !done.contains($0) }) { return l }
                }
            }
        }
        for j in catalog.journeys where isJourneyAvailable(j.id, catalog: catalog, progress: p, exploreMode: exploreMode) {
            if p.fragments.contains(fragmentId(j.id)) { continue }
            for g in j.games {
                if let l = resumeLevel(in: g, progress: p), !p.completedLevels.contains(l) { return l }
            }
        }
        return nil
    }

    /// Demo seed (§9): J01 complete, J02G01 L01–L03 done.
    static func demoProgress(catalog: ProgressCatalog) -> ProfileProgress {
        var p = ProfileProgress()
        p.introSeen = true
        let synthetic = ProgressCatalog.synthetic()
        let j01 = catalog.journey("J01")?.games.isEmpty == false ? catalog.journey("J01") : synthetic.journey("J01")
        for g in j01?.games ?? [] {
            for l in g.levelIds { p.completedLevels.append(l) }
            p.sparks.append(sparkId(g.id))
        }
        p.fragments.append(fragmentId("J01"))
        for n in 1...3 {
            let lid = "J02G01L" + twoDigits(n)
            if !p.completedLevels.contains(lid) { p.completedLevels.append(lid) }
        }
        p.storiesSeen = ["J01", "J02"]
        p.lastLevel = "J02G01L03"
        p.hints = ["J01G01L03": 1, "J02G01L02": 2]
        return p
    }
}

/// Child-facing numbers use Arabic-Indic digits (٠١٢٣٤٥٦٧٨٩).
func arabicDigits(_ n: Int) -> String {
    arabicDigits(String(n))
}

func arabicDigits(_ s: String) -> String {
    let map: [Character: Character] = ["0": "٠", "1": "١", "2": "٢", "3": "٣", "4": "٤",
                                       "5": "٥", "6": "٦", "7": "٧", "8": "٨", "9": "٩"]
    return String(s.map { map[$0] ?? $0 })
}
