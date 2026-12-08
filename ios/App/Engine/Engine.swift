import Foundation

// MARK: - States (ENGINE-SPEC §2; mirrors tools/engine.py)

struct BalanceState: Equatable {
    var left: Int
    var right: Int
    var moves: Int

    func count(_ pan: Pan) -> Int { pan == .left ? left : right }

    mutating func set(_ pan: Pan, _ value: Int) {
        if pan == .left { left = value } else { right = value }
    }
}

struct PlaceState: Equatable {
    /// slotId → token ids (fixed tokens included).
    var slots: [String: [String]]

    func tokens(in slot: String) -> [String] { slots[slot] ?? [] }

    func slotOf(_ token: String) -> String? {
        for (k, v) in slots where v.contains(token) { return k }
        return nil
    }

    var placed: Set<String> { Set(slots.values.flatMap { $0 }) }
}

struct SequenceState: Equatable {
    var positions: [String?]
}

struct PathState: Equatable {
    var program: [String]
}

struct ChooseState: Equatable {
    var selected: [String]
    var last: String?
    var submitted: Bool
}

struct TapState: Equatable {
    var states: [String: Int]

    func index(_ item: String) -> Int { states[item] ?? 0 }
}

struct ExperimentState: Equatable {
    var tried: [String]
    var last: Double?
    var lastId: String?
}

enum StepState: Equatable {
    case balance(BalanceState)
    case place(PlaceState)
    case sequence(SequenceState)
    case path(PathState)
    case choose(ChooseState)
    case tap(TapState)
    case experiment(ExperimentState)
}

// MARK: - Actions

enum StepAction: Equatable {
    case balanceAdd(to: Pan)
    case balanceRemove(from: Pan)
    case balanceMove(from: Pan, to: Pan)
    case place(token: String, slot: String?)
    case sequencePlace(token: String, index: Int)
    case sequenceClear(index: Int)
    case pathAppend(String)
    case pathRemoveAt(Int)
    case pathInsertAt(Int, String)
    case pathReplaceAt(Int, String)
    case choosePick(String)
    case chooseToggle(String)
    case chooseSubmit
    case tap(String)
    case run(String)

    /// Parses one `solution` entry of a step (same shapes as the spec / engine.py).
    static func parse(_ json: JSON, type: StepType) -> StepAction? {
        switch type {
        case .balance:
            guard let op = json["op"]?.stringValue else { return nil }
            switch op {
            case "add":
                guard let to = json["to"]?.stringValue.flatMap(Pan.init(rawValue:)) else { return nil }
                return .balanceAdd(to: to)
            case "remove":
                guard let from = json["from"]?.stringValue.flatMap(Pan.init(rawValue:)) else { return nil }
                return .balanceRemove(from: from)
            case "move":
                guard let from = json["from"]?.stringValue.flatMap(Pan.init(rawValue:)),
                      let to = json["to"]?.stringValue.flatMap(Pan.init(rawValue:)) else { return nil }
                return .balanceMove(from: from, to: to)
            default:
                return nil
            }
        case .place:
            guard let token = json["token"]?.stringValue else { return nil }
            let slotValue = json["slot"]
            if slotValue == nil || slotValue?.isNull == true { return .place(token: token, slot: nil) }
            return .place(token: token, slot: slotValue?.stringValue)
        case .sequence:
            guard let index = json["index"]?.intValue else { return nil }
            if json["clear"]?.boolValue == true { return .sequenceClear(index: index) }
            guard let token = json["token"]?.stringValue else { return nil }
            return .sequencePlace(token: token, index: index)
        case .path:
            if let cmd = json["append"]?.stringValue { return .pathAppend(cmd) }
            if let i = json["removeAt"]?.intValue { return .pathRemoveAt(i) }
            if let i = json["insertAt"]?.intValue, let cmd = json["cmd"]?.stringValue { return .pathInsertAt(i, cmd) }
            if let i = json["replaceAt"]?.intValue, let cmd = json["cmd"]?.stringValue { return .pathReplaceAt(i, cmd) }
            return nil
        case .choose:
            if let p = json["pick"]?.stringValue { return .choosePick(p) }
            if let t = json["toggle"]?.stringValue { return .chooseToggle(t) }
            if json["submit"]?.boolValue == true { return .chooseSubmit }
            return nil
        case .tap:
            guard let t = json["tap"]?.stringValue else { return nil }
            return .tap(t)
        case .experiment:
            guard let r = json["run"]?.stringValue else { return nil }
            return .run(r)
        }
    }
}

enum EngineError: Error, Equatable {
    case invalid(String)
}

// MARK: - Engine

enum Engine {
    static let balanceMaxPerPan = 12

    static func initialState(_ step: Step) -> StepState {
        switch step.kind {
        case .balance(let s):
            return .balance(BalanceState(left: s.left, right: s.right, moves: 0))
        case .place(let s):
            var slots: [String: [String]] = [:]
            for sl in s.slots { slots[sl.id] = [] }
            for f in s.fixed { slots[f.slot, default: []].append(f.token.id) }
            return .place(PlaceState(slots: slots))
        case .sequence(let s):
            var pos = [String?](repeating: nil, count: s.length)
            for f in s.fixed where f.index >= 0 && f.index < s.length { pos[f.index] = f.token.id }
            return .sequence(SequenceState(positions: pos))
        case .path(let s):
            return .path(PathState(program: s.program))
        case .choose:
            return .choose(ChooseState(selected: [], last: nil, submitted: false))
        case .tap(let s):
            var d: [String: Int] = [:]
            for it in s.items { d[it.id] = it.start }
            return .tap(TapState(states: d))
        case .experiment:
            return .experiment(ExperimentState(tried: [], last: nil, lastId: nil))
        }
    }

    static func apply(_ step: Step, _ state: StepState, _ action: StepAction) throws -> StepState {
        switch (step.kind, state) {
        case (.balance(let s), .balance(let st)):
            return .balance(try applyBalance(s, st, action))
        case (.place(let s), .place(let st)):
            return .place(try applyPlace(s, st, action))
        case (.sequence(let s), .sequence(let st)):
            return .sequence(try applySequence(s, st, action))
        case (.path(let s), .path(let st)):
            return .path(try applyPath(s, st, action))
        case (.choose(let s), .choose(let st)):
            return .choose(try applyChoose(s, st, action))
        case (.tap(let s), .tap(let st)):
            return .tap(try applyTap(s, st, action))
        case (.experiment(let s), .experiment(let st)):
            return .experiment(try applyExperiment(s, st, action))
        default:
            throw EngineError.invalid("state does not match the step type")
        }
    }

    static func isSolved(_ step: Step, _ state: StepState) -> Bool {
        switch (step.kind, state) {
        case (.balance(let s), .balance(let st)): return balanceSolved(s, st)
        case (.place(let s), .place(let st)): return placeSolved(s, st)
        case (.sequence(let s), .sequence(let st)): return sequenceSolved(s, st)
        case (.path(let s), .path(let st)): return pathSolved(s, st.program)
        case (.choose(let s), .choose(let st)): return chooseSolved(s, st, graded: step.graded)
        case (.tap(let s), .tap(let st)): return tapSolved(s, st)
        case (.experiment(let s), .experiment(let st)): return experimentSolved(s, st)
        default: return false
        }
    }

    /// Replays `solution` (tests): returns (solved at start, solved at the end).
    static func replay(_ step: Step) throws -> (first: Bool, last: Bool, state: StepState) {
        var st = initialState(step)
        let first = isSolved(step, st)
        for (i, raw) in step.solution.enumerated() {
            guard let action = StepAction.parse(raw, type: step.type) else {
                throw EngineError.invalid("cannot parse solution action #\(i)")
            }
            st = try apply(step, st, action)
        }
        return (first, isSolved(step, st), st)
    }

    // MARK: balance

    static func applyBalance(_ s: BalanceSpec, _ st0: BalanceState, _ a: StepAction) throws -> BalanceState {
        var st = st0
        switch a {
        case .balanceAdd(let to):
            guard s.allows("add") else { throw EngineError.invalid("add not allowed") }
            st.set(to, st.count(to) + 1)
        case .balanceRemove(let from):
            guard s.allows("remove") else { throw EngineError.invalid("remove not allowed") }
            guard st.count(from) > 0 else { throw EngineError.invalid("remove from empty pan") }
            st.set(from, st.count(from) - 1)
        case .balanceMove(let from, let to):
            guard s.allows("move") else { throw EngineError.invalid("move not allowed") }
            guard from != to, st.count(from) > 0 else { throw EngineError.invalid("bad move") }
            st.set(from, st.count(from) - 1)
            st.set(to, st.count(to) + 1)
        default:
            throw EngineError.invalid("not a balance action")
        }
        if st.left > balanceMaxPerPan || st.right > balanceMaxPerPan {
            throw EngineError.invalid("more than 12 in a pan")
        }
        st.moves += 1
        return st
    }

    static func balanceSolved(_ s: BalanceSpec, _ st: BalanceState) -> Bool {
        if s.goalEqual { return st.left == st.right }
        guard let gl = s.goalLeft, let gr = s.goalRight else { return false }
        return st.left == gl && st.right == gr
    }

    // MARK: place

    static func applyPlace(_ s: PlaceSpec, _ st0: PlaceState, _ a: StepAction) throws -> PlaceState {
        guard case .place(let tid, let target) = a else { throw EngineError.invalid("not a place action") }
        var slots = st0.slots
        let fixed = s.fixedIds
        if fixed.contains(tid) { throw EngineError.invalid("fixed token moved") }
        if !s.trayIds.contains(tid) { throw EngineError.invalid("unknown token \(tid)") }
        for k in Array(slots.keys) {
            slots[k] = (slots[k] ?? []).filter { $0 != tid }
        }
        if let target = target {
            guard let slot = s.slot(target) else { throw EngineError.invalid("unknown slot \(target)") }
            var content = slots[target] ?? []
            if content.count >= slot.capacity {
                let movable = content.filter { !fixed.contains($0) }
                guard let last = movable.last else { throw EngineError.invalid("slot full of fixed tokens") }
                if let idx = content.firstIndex(of: last) { content.remove(at: idx) }
            }
            content.append(tid)
            slots[target] = content
        }
        return PlaceState(slots: slots)
    }

    /// Token ids sitting in a slot whose `accepts` rejects them.
    static func placeMismatches(_ s: PlaceSpec, _ st: PlaceState) -> [String] {
        let toks = s.tokensById
        var bad: [String] = []
        for sl in s.slots {
            for tid in st.tokens(in: sl.id) {
                guard let tok = toks[tid] else { continue }
                if !sl.accepts.matches(tok) { bad.append(tid) }
            }
        }
        return bad
    }

    static func placeSolved(_ s: PlaceSpec, _ st: PlaceState) -> Bool {
        if !placeMismatches(s, st).isEmpty { return false }
        let toks = s.tokensById
        switch s.goal.type {
        case .allSlots:
            for sl in s.slots where sl.required {
                let n = st.tokens(in: sl.id).count
                if n < 1 { return false }
                if let f = sl.fillTo, n != f { return false }
            }
            return true
        case .allTokens:
            let placed = st.placed
            return s.tray.filter { !$0.distractor }.allSatisfy { placed.contains($0.id) }
        case .sum:
            guard let slot = s.goal.slot, let eq = s.goal.equals else { return false }
            let total = st.tokens(in: slot).reduce(0.0) { $0 + (toks[$1]?.value ?? 0) }
            return abs(total - eq) < 1e-9
        case .count:
            guard let slot = s.goal.slot, let eq = s.goal.equals else { return false }
            return abs(Double(st.tokens(in: slot).count) - eq) < 1e-9
        case .unknown:
            return false
        }
    }

    // MARK: sequence

    static func applySequence(_ s: SequenceSpec, _ st0: SequenceState, _ a: StepAction) throws -> SequenceState {
        var pos = st0.positions
        let fixed = s.fixedIndices
        switch a {
        case .sequenceClear(let i):
            guard i >= 0, i < pos.count, !fixed.contains(i) else { throw EngineError.invalid("bad index \(i)") }
            pos[i] = nil
            return SequenceState(positions: pos)
        case .sequencePlace(let tid, let i):
            guard i >= 0, i < pos.count, !fixed.contains(i) else { throw EngineError.invalid("bad index \(i)") }
            if s.isPalette {
                guard s.palette.contains(where: { $0.id == tid }) else {
                    throw EngineError.invalid("unknown palette token \(tid)")
                }
            } else {
                guard s.tray.contains(where: { $0.id == tid }) else {
                    throw EngineError.invalid("unknown tray token \(tid)")
                }
                for j in pos.indices where pos[j] == tid && !fixed.contains(j) { pos[j] = nil }
            }
            pos[i] = tid
            return SequenceState(positions: pos)
        default:
            throw EngineError.invalid("not a sequence action")
        }
    }

    static func sequenceSolved(_ s: SequenceSpec, _ st: SequenceState) -> Bool {
        if st.positions.contains(where: { $0 == nil }) { return false }
        let ids = st.positions.compactMap { $0 }
        switch s.goal {
        case .orders(let orders):
            return orders.contains { $0 == ids }
        case .ascending, .descending:
            let toks = s.tokensById
            var vals: [Double] = []
            for id in ids {
                guard let v = toks[id]?.value else { return false }
                vals.append(v)
            }
            if vals.count < 2 { return true }
            var ascending = true
            if case .descending = s.goal { ascending = false }
            for i in 0..<(vals.count - 1) {
                if ascending && !(vals[i] < vals[i + 1]) { return false }
                if !ascending && !(vals[i] > vals[i + 1]) { return false }
            }
            return true
        case .unknown:
            return false
        }
    }

    /// The first index that breaks the order (used by the «run» actor). nil = the whole strip is right.
    static func sequenceBreakIndex(_ s: SequenceSpec, _ st: SequenceState) -> Int? {
        let pos = st.positions
        switch s.goal {
        case .orders(let orders):
            var best = 0
            for o in orders {
                var k = 0
                while k < pos.count && k < o.count && pos[k] == o[k] { k += 1 }
                best = max(best, k)
            }
            return best >= pos.count ? nil : best
        case .ascending, .descending:
            let toks = s.tokensById
            var ascending = true
            if case .descending = s.goal { ascending = false }
            var prev: Double? = nil
            for i in pos.indices {
                guard let id = pos[i], let v = toks[id]?.value else { return i }
                if let p = prev {
                    if ascending && !(p < v) { return i }
                    if !ascending && !(p > v) { return i }
                }
                prev = v
            }
            return nil
        case .unknown:
            return 0
        }
    }

    // MARK: path

    static func applyPath(_ s: PathSpec, _ st0: PathState, _ a: StepAction) throws -> PathState {
        var p = st0.program
        switch a {
        case .pathAppend(let cmd):
            guard s.palette.contains(cmd) else { throw EngineError.invalid("command not in palette") }
            p.append(cmd)
        case .pathRemoveAt(let i):
            guard i >= 0, i < p.count else { throw EngineError.invalid("bad removeAt") }
            p.remove(at: i)
        case .pathInsertAt(let i, let cmd):
            guard PathSpec.delta(cmd) != nil else { throw EngineError.invalid("bad command") }
            let at = max(0, min(p.count, i))
            p.insert(cmd, at: at)
        case .pathReplaceAt(let i, let cmd):
            guard i >= 0, i < p.count, PathSpec.delta(cmd) != nil else { throw EngineError.invalid("bad replaceAt") }
            p[i] = cmd
        default:
            throw EngineError.invalid("not a path action")
        }
        if p.count > s.maxCommands { throw EngineError.invalid("program too long") }
        return PathState(program: p)
    }

    struct WalkResult: Equatable {
        var end: GridPoint
        var visited: [GridPoint]
        var bumped: Bool
    }

    /// Simulates a program; `visited` lists every cell in walking order (start included).
    static func pathWalk(_ s: PathSpec, _ program: [String]) -> WalkResult {
        var cur = s.start
        var visited = [cur]
        let walls = s.wallSet
        for cmd in program {
            guard let d = PathSpec.delta(cmd) else { return WalkResult(end: cur, visited: visited, bumped: true) }
            let next = GridPoint(r: cur.r + d.dr, c: cur.c + d.dc)
            if !s.isInside(next) || walls.contains(next) {
                return WalkResult(end: cur, visited: visited, bumped: true)
            }
            cur = next
            visited.append(cur)
        }
        return WalkResult(end: cur, visited: visited, bumped: false)
    }

    static func pathSolved(_ s: PathSpec, _ program: [String]) -> Bool {
        let w = pathWalk(s, program)
        if w.bumped || w.end != s.target { return false }
        let seen = Set(w.visited)
        return s.checkpoints.allSatisfy { seen.contains($0) }
    }

    // MARK: choose

    static func applyChoose(_ s: ChooseSpec, _ st0: ChooseState, _ a: StepAction) throws -> ChooseState {
        var st = st0
        let ids = Set(s.options.map { $0.id })
        switch a {
        case .choosePick(let id):
            guard ids.contains(id) else { throw EngineError.invalid("unknown option") }
            st.last = id
            st.selected = [id]
            st.submitted = true
        case .chooseToggle(let id):
            guard ids.contains(id) else { throw EngineError.invalid("unknown option") }
            if let i = st.selected.firstIndex(of: id) {
                st.selected.remove(at: i)
            } else {
                st.selected.append(id)
            }
            st.submitted = false
        case .chooseSubmit:
            st.submitted = true
        default:
            throw EngineError.invalid("not a choose action")
        }
        return st
    }

    static func chooseSolved(_ s: ChooseSpec, _ st: ChooseState, graded: Bool) -> Bool {
        if !st.submitted { return false }
        if !graded { return !st.selected.isEmpty }
        if s.multi { return Set(st.selected) == Set(s.answer) }
        guard let last = st.last else { return false }
        return s.answer.contains(last)
    }

    // MARK: tap

    static func applyTap(_ s: TapSpec, _ st0: TapState, _ a: StepAction) throws -> TapState {
        guard case .tap(let id) = a else { throw EngineError.invalid("not a tap action") }
        guard let item = s.items.first(where: { $0.id == id }) else { throw EngineError.invalid("unknown item") }
        var st = st0
        if !item.locked {
            st.states[id] = (st.index(id) + 1) % max(1, item.states.count)
        }
        return st
    }

    static func tapSolved(_ s: TapSpec, _ st: TapState) -> Bool {
        switch s.goal {
        case .states(let targets):
            return targets.allSatisfy { k, v in st.states[k] == v }
        case .countState(let state, let equals):
            return st.states.values.filter { $0 == state }.count == equals
        case .unknown:
            return false
        }
    }

    // MARK: experiment

    static func applyExperiment(_ s: ExperimentSpec, _ st0: ExperimentState, _ a: StepAction) throws -> ExperimentState {
        guard case .run(let id) = a else { throw EngineError.invalid("not an experiment action") }
        guard let setting = s.settings.first(where: { $0.id == id }) else { throw EngineError.invalid("unknown setting") }
        return ExperimentState(tried: st0.tried + [id], last: setting.outcome, lastId: id)
    }

    static func experimentSolved(_ s: ExperimentSpec, _ st: ExperimentState) -> Bool {
        switch s.goal {
        case .tryAll:
            let tried = Set(st.tried)
            return s.settings.allSatisfy { tried.contains($0.id) }
        case .setting(let id):
            return st.lastId == id
        case .zone:
            guard let z = s.scale.zone, let last = st.last else { return false }
            return z.contains(last)
        case .unknown:
            return false
        }
    }
}
