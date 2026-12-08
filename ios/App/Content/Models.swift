import Foundation

// MARK: - Shared small models (ENGINE-SPEC §1.5 – §1.7)

struct Token: Identifiable, Equatable {
    var id: String
    var emoji: String?
    var shape: String?
    var color: String?
    var label: String?
    var value: Double?
    var tags: [String]
    var say: String?
    var size: Double
    var distractor: Bool

    init(json: JSON?, fallbackId: String = "") {
        let j = json ?? .object([:])
        id = j["id"]?.stringValue ?? fallbackId
        emoji = Token.nonEmpty(j["emoji"]?.stringValue)
        shape = Token.nonEmpty(j["shape"]?.stringValue)
        color = Token.nonEmpty(j["color"]?.stringValue)
        label = Token.nonEmpty(j["label"]?.stringValue)
        value = j["value"]?.doubleValue
        tags = j["tags"]?.stringArray ?? []
        say = Token.nonEmpty(j["say"]?.stringValue)
        let s = j["size"]?.doubleValue ?? 1.0
        size = min(1.6, max(0.6, s))
        distractor = j["distractor"]?.boolValue ?? false
    }

    init(id: String, emoji: String? = nil, shape: String? = nil, color: String? = nil, label: String? = nil,
         value: Double? = nil, tags: [String] = [], say: String? = nil, size: Double = 1.0, distractor: Bool = false) {
        self.id = id
        self.emoji = emoji
        self.shape = shape
        self.color = color
        self.label = label
        self.value = value
        self.tags = tags
        self.say = say
        self.size = size
        self.distractor = distractor
    }

    private static func nonEmpty(_ s: String?) -> String? {
        guard let s = s, !s.isEmpty else { return nil }
        return s
    }

    /// The best spoken/written name of the token.
    var spokenName: String? { say ?? label }
}

/// `accepts` matcher (§1.6). A missing matcher accepts everything; `{"ids": []}` accepts nothing.
struct Matcher: Equatable {
    var isEmpty: Bool
    var any: Bool
    var ids: [String]?
    var tags: [String]?
    var anyTags: [String]?
    var value: Double?

    init(json: JSON?) {
        let dict = json?.objectValue ?? [:]
        isEmpty = dict.isEmpty
        any = dict["any"]?.boolValue ?? false
        ids = dict["ids"].map { $0.stringArray }
        tags = dict["tags"].map { $0.stringArray }
        anyTags = dict["anyTags"].map { $0.stringArray }
        value = dict["value"]?.doubleValue
    }

    static let acceptAll = Matcher(json: nil)

    func matches(_ token: Token) -> Bool {
        if isEmpty || any { return true }
        if let ids = ids { return ids.contains(token.id) }
        if let tags = tags { return tags.allSatisfy { token.tags.contains($0) } }
        if let anyTags = anyTags { return anyTags.contains { token.tags.contains($0) } }
        if let value = value {
            guard let v = token.value else { return false }
            return abs(v - value) < 1e-9
        }
        return true
    }
}

struct Beep: Equatable {
    var frequency: Double
    var milliseconds: Double
    var volume: Double
    var isRest: Bool

    init(json: JSON) {
        if let rest = json["rest"]?.doubleValue {
            isRest = true
            milliseconds = rest
            frequency = 0
            volume = 0
        } else {
            isRest = false
            frequency = json["f"]?.doubleValue ?? 440
            milliseconds = json["ms"]?.doubleValue ?? 200
            volume = min(1, max(0, json["v"]?.doubleValue ?? 0.7))
        }
    }

    init(frequency: Double, milliseconds: Double, volume: Double, isRest: Bool = false) {
        self.frequency = frequency
        self.milliseconds = milliseconds
        self.volume = volume
        self.isRest = isRest
    }
}

struct Sound: Equatable {
    var say: String?
    var beeps: [Beep]

    init?(json: JSON?) {
        guard let j = json, j.objectValue != nil else { return nil }
        say = j["say"]?.stringValue
        beeps = (j["beeps"]?.arrayValue ?? []).map { Beep(json: $0) }
        if say == nil && beeps.isEmpty { return nil }
    }
}

struct StepScene: Equatable {
    var emoji: String?
    var caption: String?

    init?(json: JSON?) {
        guard let j = json, j.objectValue != nil else { return nil }
        emoji = j["emoji"]?.stringValue
        caption = j["caption"]?.stringValue
    }
}

struct LegendEntry: Equatable {
    var left: Token
    var right: Token
}

struct GridPoint: Hashable {
    var r: Int
    var c: Int

    init(r: Int, c: Int) {
        self.r = r
        self.c = c
    }

    init(json: JSON?) {
        r = json?["r"]?.intValue ?? 0
        c = json?["c"]?.intValue ?? 0
    }
}

// MARK: - Step type specs (§2)

enum StepType: String, CaseIterable {
    case balance, place, sequence, path, choose, tap, experiment
}

enum Pan: String, CaseIterable {
    case left, right

    var other: Pan { self == .left ? .right : .left }
}

struct BalanceSpec: Equatable {
    var left: Int
    var right: Int
    var item: Token
    var allow: [String]
    var goalEqual: Bool
    var goalLeft: Int?
    var goalRight: Int?
    var creature: String?

    init(json: JSON) {
        left = json["left"]?.intValue ?? 0
        right = json["right"]?.intValue ?? 0
        item = Token(json: json["item"], fallbackId: "item")
        if item.emoji == nil && item.shape == nil && item.color == nil && item.label == nil {
            item.emoji = "🪨"
        }
        allow = json["allow"]?.stringArray ?? []
        let goal = json["goal"]
        goalEqual = goal?["equal"]?.boolValue ?? false
        goalLeft = goal?["left"]?.intValue
        goalRight = goal?["right"]?.intValue
        if !goalEqual && (goalLeft == nil || goalRight == nil) && goal == nil { goalEqual = true }
        creature = json["creature"]?.stringValue
    }

    func allows(_ op: String) -> Bool { allow.contains(op) }
}

struct BoardCell: Equatable {
    var r: Int
    var c: Int
    var color: String?
    var token: Token?
}

struct PlaceBoard: Equatable {
    var rows: Int
    var cols: Int
    var axis: String
    var cells: [BoardCell]
}

struct PlaceSlot: Identifiable, Equatable {
    var id: String
    var r: Int
    var c: Int
    var accepts: Matcher
    var capacity: Int
    var label: String?
    var color: String?
    var required: Bool
    var fillTo: Int?
}

struct PlaceFixed: Equatable {
    var slot: String
    var token: Token
}

enum PlaceGoalType: String {
    case allSlots, allTokens, sum, count, unknown
}

struct PlaceGoal: Equatable {
    var type: PlaceGoalType
    var slot: String?
    var equals: Double?
}

struct PlaceSpec: Equatable {
    var layout: String
    var board: PlaceBoard
    var slots: [PlaceSlot]
    var fixed: [PlaceFixed]
    var tray: [Token]
    var goal: PlaceGoal

    init(json: JSON) {
        layout = json["layout"]?.stringValue ?? "grid"
        let b = json["board"]
        let cells: [BoardCell] = (b?["cells"]?.arrayValue ?? []).map { cj in
            BoardCell(r: cj["r"]?.intValue ?? 0, c: cj["c"]?.intValue ?? 0,
                      color: cj["color"]?.stringValue,
                      token: cj["token"].map { Token(json: $0, fallbackId: "cell") })
        }
        board = PlaceBoard(rows: max(1, b?["rows"]?.intValue ?? 1), cols: max(1, b?["cols"]?.intValue ?? 1),
                           axis: b?["axis"]?.stringValue ?? "none", cells: cells)
        slots = (json["slots"]?.arrayValue ?? []).enumerated().map { i, sj in
            PlaceSlot(id: sj["id"]?.stringValue ?? "slot\(i)",
                      r: sj["r"]?.intValue ?? 0,
                      c: sj["c"]?.intValue ?? 0,
                      accepts: Matcher(json: sj["accepts"]),
                      capacity: max(1, sj["capacity"]?.intValue ?? 1),
                      label: sj["label"]?.stringValue,
                      color: sj["color"]?.stringValue,
                      required: sj["required"]?.boolValue ?? true,
                      fillTo: (sj["fillTo"]?.isNull ?? true) ? nil : sj["fillTo"]?.intValue)
        }
        fixed = (json["fixed"]?.arrayValue ?? []).enumerated().map { i, fj in
            PlaceFixed(slot: fj["slot"]?.stringValue ?? "", token: Token(json: fj["token"], fallbackId: "fixed\(i)"))
        }
        tray = (json["tray"]?.arrayValue ?? []).enumerated().map { i, tj in Token(json: tj, fallbackId: "t\(i)") }
        let g = json["goal"]
        let typeName = g?["type"]?.stringValue ?? "allSlots"
        goal = PlaceGoal(type: PlaceGoalType(rawValue: typeName) ?? .unknown,
                         slot: g?["slot"]?.stringValue,
                         equals: g?["equals"]?.doubleValue)
    }

    var fixedIds: Set<String> { Set(fixed.map { $0.token.id }) }
    var trayIds: Set<String> { Set(tray.map { $0.id }) }

    /// tray + fixed tokens by id (fixed win, like the reference engine).
    var tokensById: [String: Token] {
        var d: [String: Token] = [:]
        for t in tray { d[t.id] = t }
        for f in fixed { d[f.token.id] = f.token }
        return d
    }

    func slot(_ id: String) -> PlaceSlot? { slots.first { $0.id == id } }
}

enum SequenceGoal: Equatable {
    case orders([[String]])
    case ascending(String)
    case descending(String)
    case unknown
}

struct SequenceRun: Equatable {
    var label: String
    var actor: String
}

struct SequenceSpec: Equatable {
    var length: Int
    var mode: String
    var tray: [Token]
    var palette: [Token]
    var fixed: [(index: Int, token: Token)]
    var goal: SequenceGoal
    var run: SequenceRun?

    static func == (a: SequenceSpec, b: SequenceSpec) -> Bool {
        guard a.length == b.length, a.mode == b.mode, a.tray == b.tray, a.palette == b.palette else { return false }
        guard a.goal == b.goal, a.run == b.run else { return false }
        let ai: [Int] = a.fixed.map { $0.index }
        let bi: [Int] = b.fixed.map { $0.index }
        let at: [Token] = a.fixed.map { $0.token }
        let bt: [Token] = b.fixed.map { $0.token }
        return ai == bi && at == bt
    }

    init(json: JSON) {
        length = max(1, json["length"]?.intValue ?? 1)
        mode = json["mode"]?.stringValue ?? "tray"
        tray = (json["tray"]?.arrayValue ?? []).enumerated().map { i, tj in Token(json: tj, fallbackId: "t\(i)") }
        palette = (json["palette"]?.arrayValue ?? []).enumerated().compactMap { i, tj in
            tj.objectValue == nil ? nil : Token(json: tj, fallbackId: "p\(i)")
        }
        fixed = (json["fixed"]?.arrayValue ?? []).enumerated().map { i, fj in
            (index: fj["index"]?.intValue ?? 0, token: Token(json: fj["token"], fallbackId: "f\(i)"))
        }
        let g = json["goal"]
        if let orders = g?["orders"]?.arrayValue {
            goal = .orders(orders.map { $0.stringArray })
        } else if let key = g?["ascending"]?.stringValue {
            goal = .ascending(key)
        } else if let key = g?["descending"]?.stringValue {
            goal = .descending(key)
        } else {
            goal = .unknown
        }
        if let r = json["run"], r.objectValue != nil {
            run = SequenceRun(label: r["label"]?.stringValue ?? "شغّل", actor: r["actor"]?.stringValue ?? "🐛")
        } else {
            run = nil
        }
    }

    var isPalette: Bool { mode == "palette" }
    var fixedIndices: Set<Int> { Set(fixed.map { $0.index }) }

    var tokensById: [String: Token] {
        var d: [String: Token] = [:]
        for t in tray { d[t.id] = t }
        for t in palette { d[t.id] = t }
        for f in fixed { d[f.token.id] = f.token }
        return d
    }
}

struct PathSpec: Equatable {
    var rows: Int
    var cols: Int
    var start: GridPoint
    var target: GridPoint
    var walls: [GridPoint]
    var checkpoints: [GridPoint]
    var actor: String
    var targetToken: Token?
    var palette: [String]
    var maxCommands: Int
    var program: [String]
    var stepButton: Bool

    static let allCommands = ["up", "down", "left", "right"]

    init(json: JSON) {
        rows = max(1, json["rows"]?.intValue ?? 1)
        cols = max(1, json["cols"]?.intValue ?? 1)
        start = GridPoint(json: json["start"])
        target = GridPoint(json: json["target"])
        walls = (json["walls"]?.arrayValue ?? []).map { GridPoint(json: $0) }
        checkpoints = (json["checkpoints"]?.arrayValue ?? []).map { GridPoint(json: $0) }
        actor = json["actor"]?.stringValue ?? "🚶"
        targetToken = json["targetToken"].map { Token(json: $0, fallbackId: "target") }
        if let p = json["palette"]?.stringArray, json["palette"] != nil {
            palette = p.filter { PathSpec.allCommands.contains($0) }
        } else {
            palette = PathSpec.allCommands
        }
        maxCommands = json["maxCommands"]?.intValue ?? 12
        program = json["program"]?.stringArray ?? []
        stepButton = json["stepButton"]?.boolValue ?? false
    }

    static func delta(_ cmd: String) -> (dr: Int, dc: Int)? {
        switch cmd {
        case "up": return (-1, 0)
        case "down": return (1, 0)
        case "left": return (0, -1)
        case "right": return (0, 1)
        default: return nil
        }
    }

    func isInside(_ p: GridPoint) -> Bool { p.r >= 0 && p.r < rows && p.c >= 0 && p.c < cols }
    var wallSet: Set<GridPoint> { Set(walls) }
}

struct ChooseOption: Identifiable, Equatable {
    var id: String
    var token: Token?
    var say: String?
    var sound: Sound?
    var reveal: String?
    var value: Double?

    /// Short visible/spoken name (used in the prediction comparison).
    var displayName: String { say ?? token?.label ?? token?.say ?? token?.emoji ?? id }
}

struct ChoosePrompt: Equatable {
    var say: String?
    var sound: Sound?
    var tokens: [Token]
}

struct ChooseSpec: Equatable {
    var prompt: ChoosePrompt?
    var options: [ChooseOption]
    var answer: [String]
    var multi: Bool
    var compareWith: String?

    init(json: JSON) {
        if let p = json["prompt"], p.objectValue != nil {
            prompt = ChoosePrompt(say: p["say"]?.stringValue,
                                  sound: Sound(json: p["sound"]),
                                  tokens: (p["tokens"]?.arrayValue ?? []).enumerated().map { i, tj in
                                      Token(json: tj, fallbackId: "pt\(i)")
                                  })
        } else {
            prompt = nil
        }
        options = (json["options"]?.arrayValue ?? []).enumerated().map { i, oj in
            ChooseOption(id: oj["id"]?.stringValue ?? "o\(i)",
                         token: oj["token"].map { Token(json: $0, fallbackId: "o\(i)") },
                         say: oj["say"]?.stringValue,
                         sound: Sound(json: oj["sound"]),
                         reveal: oj["reveal"]?.stringValue,
                         value: oj["value"]?.doubleValue)
        }
        answer = json["answer"]?.stringArray ?? []
        multi = json["multi"]?.boolValue ?? false
        compareWith = json["compareWith"]?.stringValue
    }

    var hasListening: Bool { options.contains { $0.sound != nil } || prompt?.sound?.beeps.isEmpty == false }
}

struct TapItem: Identifiable, Equatable {
    var id: String
    var states: [Token]
    var start: Int
    var r: Int
    var c: Int
    var locked: Bool
}

enum TapGoal: Equatable {
    case states([String: Int])
    case countState(state: Int, equals: Int)
    case unknown
}

struct TapSpec: Equatable {
    var layout: String
    var cols: Int
    var rows: Int
    var items: [TapItem]
    var goal: TapGoal

    init(json: JSON) {
        layout = json["layout"]?.stringValue ?? "row"
        items = (json["items"]?.arrayValue ?? []).enumerated().map { i, ij in
            let itemId = ij["id"]?.stringValue ?? "i\(i)"
            var states = (ij["states"]?.arrayValue ?? []).enumerated().map { k, sj in
                Token(json: sj, fallbackId: "\(itemId).\(k)")
            }
            if states.isEmpty { states = [Token(id: "\(itemId).0", shape: "circle")] }
            return TapItem(id: itemId, states: states,
                           start: ij["start"]?.intValue ?? 0,
                           r: ij["r"]?.intValue ?? 0,
                           c: ij["c"]?.intValue ?? i,
                           locked: ij["locked"]?.boolValue ?? false)
        }
        let maxC = items.map { $0.c }.max() ?? 0
        let maxR = items.map { $0.r }.max() ?? 0
        cols = max(1, json["cols"]?.intValue ?? (maxC + 1))
        rows = max(1, json["rows"]?.intValue ?? (maxR + 1))
        let g = json["goal"]
        if let st = g?["states"]?.objectValue {
            var d: [String: Int] = [:]
            for (k, v) in st { d[k] = v.intValue ?? 0 }
            goal = .states(d)
        } else if let cs = g?["countState"] {
            goal = .countState(state: cs["state"]?.intValue ?? 0, equals: cs["equals"]?.intValue ?? 0)
        } else {
            goal = .unknown
        }
    }
}

struct ExperimentSetting: Identifiable, Equatable {
    var id: String
    var token: Token
    var label: String?
    var outcome: Double
}

struct ExperimentZone: Equatable {
    var from: Double
    var to: Double
    var label: String?

    func contains(_ x: Double) -> Bool { x >= from - 1e-9 && x <= to + 1e-9 }
}

struct ExperimentCategory: Equatable {
    var value: Double
    var label: String?
    var token: Token?
}

struct ExperimentScale: Equatable {
    var kind: String
    var min: Double
    var max: Double
    var zone: ExperimentZone?
    var categories: [ExperimentCategory]
}

enum ExperimentGoal: Equatable {
    case zone
    case tryAll
    case setting(String)
    case unknown
}

struct ExperimentSpec: Equatable {
    var settings: [ExperimentSetting]
    var scale: ExperimentScale
    var actor: Token
    var goal: ExperimentGoal

    init(json: JSON) {
        settings = (json["settings"]?.arrayValue ?? []).enumerated().map { i, sj in
            let sid = sj["id"]?.stringValue ?? "s\(i)"
            return ExperimentSetting(id: sid, token: Token(json: sj["token"], fallbackId: sid),
                                     label: sj["label"]?.stringValue,
                                     outcome: sj["outcome"]?.doubleValue ?? 0)
        }
        let sc = json["scale"]
        let categories: [ExperimentCategory] = (sc?["categories"]?.arrayValue ?? []).enumerated().map { i, cj in
            ExperimentCategory(value: cj["value"]?.doubleValue ?? Double(i),
                               label: cj["label"]?.stringValue,
                               token: cj["token"].map { Token(json: $0, fallbackId: "cat\(i)") })
        }
        var zone: ExperimentZone? = nil
        if let z = sc?["zone"], z.objectValue != nil {
            zone = ExperimentZone(from: z["from"]?.doubleValue ?? 0, to: z["to"]?.doubleValue ?? 0,
                                  label: z["label"]?.stringValue)
        }
        let outcomes = settings.map { $0.outcome } + categories.map { $0.value }
        let lo = sc?["min"]?.doubleValue ?? (outcomes.min() ?? 0)
        var hi = sc?["max"]?.doubleValue ?? (outcomes.max() ?? 10)
        if hi <= lo { hi = lo + 1 }
        scale = ExperimentScale(kind: sc?["kind"]?.stringValue ?? (categories.isEmpty ? "line" : "categories"),
                                min: lo, max: hi, zone: zone, categories: categories)
        actor = Token(json: json["actor"], fallbackId: "actor")
        if actor.emoji == nil && actor.shape == nil && actor.color == nil && actor.label == nil {
            actor.emoji = "⚽"
        }
        let g = json["goal"]
        if g?["tryAll"]?.boolValue == true {
            goal = .tryAll
        } else if let s = g?["setting"]?.stringValue {
            goal = .setting(s)
        } else if g?["zone"]?.boolValue == true {
            goal = .zone
        } else {
            goal = .unknown
        }
    }
}

enum StepKind: Equatable {
    case balance(BalanceSpec)
    case place(PlaceSpec)
    case sequence(SequenceSpec)
    case path(PathSpec)
    case choose(ChooseSpec)
    case tap(TapSpec)
    case experiment(ExperimentSpec)
}

// MARK: - Step, Level, Game, Journey

struct Step: Equatable {
    var type: StepType
    var say: String
    var graded: Bool
    var scene: StepScene?
    var legend: [LegendEntry]
    var hints: [String]
    var solution: [JSON]
    var kind: StepKind

    init?(json: JSON) {
        guard let typeName = json["type"]?.stringValue, let t = StepType(rawValue: typeName) else { return nil }
        type = t
        say = json["say"]?.stringValue ?? ""
        graded = json["graded"]?.boolValue ?? true
        scene = StepScene(json: json["scene"])
        legend = (json["legend"]?.arrayValue ?? []).map { lj in
            LegendEntry(left: Token(json: lj["left"], fallbackId: "legendL"),
                        right: Token(json: lj["right"], fallbackId: "legendR"))
        }
        hints = json["hints"]?.stringArray ?? []
        solution = json["solution"]?.arrayValue ?? []
        switch t {
        case .balance: kind = .balance(BalanceSpec(json: json))
        case .place: kind = .place(PlaceSpec(json: json))
        case .sequence: kind = .sequence(SequenceSpec(json: json))
        case .path: kind = .path(PathSpec(json: json))
        case .choose: kind = .choose(ChooseSpec(json: json))
        case .tap: kind = .tap(TapSpec(json: json))
        case .experiment: kind = .experiment(ExperimentSpec(json: json))
        }
    }
}

struct Level: Identifiable, Equatable {
    var id: String
    var number: Int
    var title: String
    var source: String
    var steps: [Step]
    var success: String
    var adaptation: String?
    var fixtureStatus: String
    /// Number of step objects in the file whose type could not be decoded (tests check it is 0).
    var unknownSteps: Int

    init(json: JSON, fallbackNumber: Int, gameId: String) {
        number = json["number"]?.intValue ?? fallbackNumber
        id = json["id"]?.stringValue ?? gameId + "L" + twoDigits(fallbackNumber)
        title = json["title"]?.stringValue ?? ""
        source = json["source"]?.stringValue ?? ""
        let raw = json["steps"]?.arrayValue ?? []
        steps = raw.compactMap { Step(json: $0) }
        unknownSteps = raw.count - steps.count
        success = json["success"]?.stringValue ?? ""
        adaptation = json["adaptation"]?.stringValue
        fixtureStatus = json["fixtureStatus"]?.stringValue ?? "draft"
    }
}

struct Game: Identifiable, Equatable {
    var id: String
    var journeyId: String
    var number: Int
    var title: String
    var skill: String
    var icon: String
    var summary: String
    var origin: String
    var ideaStatus: String
    var levels: [Level]

    init(json: JSON, fallbackNumber: Int, journeyId jid: String) {
        number = json["number"]?.intValue ?? fallbackNumber
        id = json["id"]?.stringValue ?? jid + "G" + twoDigits(fallbackNumber)
        journeyId = json["journeyId"]?.stringValue ?? jid
        title = json["title"]?.stringValue ?? ""
        skill = json["skill"]?.stringValue ?? ""
        icon = json["icon"]?.stringValue ?? "🎲"
        summary = json["summary"]?.stringValue ?? ""
        origin = json["origin"]?.stringValue ?? "source"
        ideaStatus = json["ideaStatus"]?.stringValue ?? ""
        let gid = id
        levels = (json["levels"]?.arrayValue ?? []).enumerated().map { i, lj in
            Level(json: lj, fallbackNumber: i + 1, gameId: gid)
        }
    }
}

struct Journey: Identifiable, Equatable {
    var id: String
    var number: Int
    var title: String
    var guides: [String]
    var color: String
    var icon: String
    var story: String
    var skillSummary: String
    var origin: String
    var games: [Game]

    init(json: JSON, fallbackId: String) {
        let j = json["journey"] ?? .object([:])
        id = j["id"]?.stringValue ?? fallbackId
        number = j["number"]?.intValue ?? (Int(fallbackId.dropFirst()) ?? 0)
        title = j["title"]?.stringValue ?? ""
        guides = j["guides"]?.stringArray ?? []
        color = j["color"]?.stringValue ?? "#C88912"
        icon = j["icon"]?.stringValue ?? "✨"
        story = j["story"]?.stringValue ?? ""
        skillSummary = j["skillSummary"]?.stringValue ?? ""
        origin = j["origin"]?.stringValue ?? "source"
        let jid = id
        games = (json["games"]?.arrayValue ?? []).enumerated().map { i, gj in
            Game(json: gj, fallbackNumber: i + 1, journeyId: jid)
        }
    }
}

// MARK: - index.json

struct CharacterInfo: Identifiable, Equatable {
    var id: String
    var name: String
    var role: String
    var about: String
    var image: String
    var color: String
}

struct StoryLine: Equatable {
    var text: String
    var character: String
}

struct HomeActivity: Equatable {
    var axis: String
    var journeys: [String]
    var title: String
    var steps: String
}

struct ContentIndex: Equatable {
    var version: String
    var journeys: [String]
    var characters: [CharacterInfo]
    var playable: [String]
    var intro: [StoryLine]
    var finale: [StoryLine]
    var homeActivities: [HomeActivity]

    init(json: JSON) {
        version = json["version"]?.stringValue ?? ""
        journeys = json["journeys"]?.stringArray ?? []
        characters = (json["characters"]?.arrayValue ?? []).map { cj in
            let cid = cj["id"]?.stringValue ?? ""
            return CharacterInfo(id: cid,
                                 name: cj["name"]?.stringValue ?? cid,
                                 role: cj["role"]?.stringValue ?? "",
                                 about: cj["about"]?.stringValue ?? "",
                                 image: cj["image"]?.stringValue ?? "characters/\(cid).png",
                                 color: cj["color"]?.stringValue ?? "#F2B33D")
        }
        playable = json["playable"]?.stringArray ?? ["saif", "layla"]
        func lines(_ j: JSON?) -> [StoryLine] {
            (j?["lines"]?.arrayValue ?? []).map { lj in
                StoryLine(text: lj["text"]?.stringValue ?? "", character: lj["character"]?.stringValue ?? "barq")
            }
        }
        intro = lines(json["intro"])
        finale = lines(json["finale"])
        homeActivities = (json["homeActivities"]?.arrayValue ?? []).map { aj in
            HomeActivity(axis: aj["axis"]?.stringValue ?? "",
                         journeys: aj["journeys"]?.stringArray ?? [],
                         title: aj["title"]?.stringValue ?? "",
                         steps: aj["steps"]?.stringValue ?? "")
        }
    }

    init() {
        self.init(json: .object([:]))
    }
}

/// "4" → "04" (content ids use two-digit numbers).
func twoDigits(_ n: Int) -> String {
    n < 10 && n >= 0 ? "0\(n)" : "\(n)"
}
