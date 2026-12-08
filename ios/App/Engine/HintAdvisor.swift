import Foundation

// MARK: - Path BFS (same search as tools/engine.py path_shortest)

enum PathSolver {
    private struct Node: Hashable {
        var cell: GridPoint
        var mask: Int
    }

    private static func mask(of cell: GridPoint, _ checkpoints: [GridPoint]) -> Int {
        var m = 0
        for (i, p) in checkpoints.enumerated() where p == cell { m |= (1 << i) }
        return m
    }

    /// Shortest command list from the step's start (nil = unsolvable within maxCommands).
    static func shortest(_ s: PathSpec) -> [String]? {
        shortest(s, from: s.start, mask: mask(of: s.start, s.checkpoints), budget: s.maxCommands)
    }

    /// BFS over (cell, visited checkpoints) from any cell, with a command budget.
    static func shortest(_ s: PathSpec, from start: GridPoint, mask startMask: Int, budget: Int) -> [String]? {
        let walls = s.wallSet
        let cps = s.checkpoints
        let full = cps.isEmpty ? 0 : (1 << cps.count) - 1
        var queue: [(Node, [String])] = [(Node(cell: start, mask: startMask), [])]
        var seen: Set<Node> = [Node(cell: start, mask: startMask)]
        var head = 0
        while head < queue.count {
            let (node, prog) = queue[head]
            head += 1
            if node.cell == s.target && node.mask == full { return prog }
            if prog.count >= budget { continue }
            for cmd in s.palette {
                guard let d = PathSpec.delta(cmd) else { continue }
                let next = GridPoint(r: node.cell.r + d.dr, c: node.cell.c + d.dc)
                if !s.isInside(next) || walls.contains(next) { continue }
                let nm = node.mask | mask(of: next, cps)
                let nn = Node(cell: next, mask: nm)
                if !seen.contains(nn) {
                    seen.insert(nn)
                    queue.append((nn, prog + [cmd]))
                }
            }
        }
        return nil
    }

    /// The next useful edit of the child's program: keep the longest prefix that can still reach the goal,
    /// then the first command of a shortest continuation (index == program.count → append).
    /// cmd == nil → remove the command at index (the program is longer than the rest needs; replacing
    /// alone could never shorten it, so the hint would cycle).
    static func nextCommand(_ s: PathSpec, program: [String]) -> (index: Int, cmd: String?)? {
        var k = program.count
        while k >= 0 {
            let prefix = Array(program.prefix(k))
            let walk = Engine.pathWalk(s, prefix)
            if !walk.bumped {
                var m = 0
                for cell in walk.visited { m |= mask(of: cell, s.checkpoints) }
                let budget = s.maxCommands - k
                if budget >= 0, let rest = shortest(s, from: walk.end, mask: m, budget: budget) {
                    // too many commands after the prefix (including a prefix that already solves)
                    if k < program.count && k + rest.count < program.count { return (k, nil) }
                    if let first = rest.first { return (k, first) }
                    return nil
                }
            }
            k -= 1
        }
        if let sp = shortest(s), let first = sp.first { return (0, first) }
        return nil
    }
}

// MARK: - Hint «show one move» (ENGINE-SPEC §3)

enum HintMove: Equatable {
    /// from nil = basket, to nil = basket
    case balance(from: Pan?, to: Pan?)
    case place(token: String, slot: String?)
    case sequence(token: String, index: Int)
    case path(index: Int, cmd: String)
    /// Remove the program command at index.
    case pathRemove(index: Int)
    case dimOption(String)
    case tapItem(String)
    case setting(String)
}

enum HintAdvisor {
    static func move(for step: Step, state: StepState, dimmed: Set<String> = []) -> HintMove? {
        switch (step.kind, state) {
        case (.balance(let s), .balance(let st)): return balance(s, st)
        case (.place(let s), .place(let st)): return place(s, st, step: step)
        case (.sequence(let s), .sequence(let st)): return sequence(s, st, step: step)
        case (.path(let s), .path(let st)):
            guard let n = PathSolver.nextCommand(s, program: st.program) else { return nil }
            if let cmd = n.cmd { return .path(index: n.index, cmd: cmd) }
            return .pathRemove(index: n.index)
        case (.choose(let s), _):
            if !step.graded { return nil }
            let wrong = s.options.filter { !s.answer.contains($0.id) && !dimmed.contains($0.id) }
            if let w = wrong.first { return .dimOption(w.id) }
            return nil
        case (.tap(let s), .tap(let st)): return tap(s, st)
        case (.experiment(let s), .experiment(let st)): return experiment(s, st)
        default: return nil
        }
    }

    // balance: arrow from the heavier pan to the lighter (or basket↔pan per allow)
    static func balance(_ s: BalanceSpec, _ st: BalanceState) -> HintMove? {
        if s.goalEqual {
            if st.left == st.right { return nil }
            let heavy: Pan = st.left > st.right ? .left : .right
            let light = heavy.other
            let diff = abs(st.left - st.right)
            if s.allows("move") && diff >= 2 { return .balance(from: heavy, to: light) }
            if s.allows("add") && st.count(light) < Engine.balanceMaxPerPan { return .balance(from: nil, to: light) }
            if s.allows("remove") { return .balance(from: heavy, to: nil) }
            if s.allows("move") { return .balance(from: heavy, to: light) }
            return nil
        }
        guard let gl = s.goalLeft, let gr = s.goalRight else { return nil }
        let needL = gl - st.left
        let needR = gr - st.right
        if needL == 0 && needR == 0 { return nil }
        if s.allows("move") {
            if needL < 0 && needR > 0 { return .balance(from: .left, to: .right) }
            if needR < 0 && needL > 0 { return .balance(from: .right, to: .left) }
        }
        if s.allows("add") {
            if needL > 0 { return .balance(from: nil, to: .left) }
            if needR > 0 { return .balance(from: nil, to: .right) }
        }
        if s.allows("remove") {
            if needL < 0 { return .balance(from: .left, to: nil) }
            if needR < 0 { return .balance(from: .right, to: nil) }
        }
        if s.allows("move") {
            if needL < 0 { return .balance(from: .left, to: .right) }
            if needR < 0 { return .balance(from: .right, to: .left) }
        }
        return nil
    }

    // place: one movable token and a slot that accepts it (prefer an unfilled required slot)
    static func place(_ s: PlaceSpec, _ st: PlaceState, step: Step) -> HintMove? {
        let toks = s.tokensById
        let fixed = s.fixedIds
        // 1. a mismatched token goes to a slot that accepts it (or back to the tray)
        if let bad = Engine.placeMismatches(s, st).first(where: { !fixed.contains($0) }), let tok = toks[bad] {
            if let slot = s.slots.first(where: { $0.accepts.matches(tok) && st.tokens(in: $0.id).count < $0.capacity }) {
                return .place(token: bad, slot: slot.id)
            }
            return .place(token: bad, slot: nil)
        }
        let placed = st.placed
        let free = s.tray.filter { !placed.contains($0.id) }
        let freeUseful = free.filter { !$0.distractor } + free.filter { $0.distractor }
        switch s.goal.type {
        case .allSlots:
            for sl in s.slots where sl.required {
                let n = st.tokens(in: sl.id).count
                let want = sl.fillTo ?? 1
                if n < want {
                    if let t = freeUseful.first(where: { sl.accepts.matches($0) }) { return .place(token: t.id, slot: sl.id) }
                }
                if n > want, let extra = st.tokens(in: sl.id).last(where: { !fixed.contains($0) }) {
                    return .place(token: extra, slot: nil)
                }
            }
        case .allTokens:
            for t in free where !t.distractor {
                if let sl = s.slots.first(where: { $0.accepts.matches(t) && st.tokens(in: $0.id).count < $0.capacity }) {
                    return .place(token: t.id, slot: sl.id)
                }
            }
            // no slot with room: proposing a full slot only swapped tokens in a cycle; the solution decides
        case .count:
            if let slotId = s.goal.slot, let eq = s.goal.equals, let sl = s.slot(slotId) {
                let n = st.tokens(in: slotId).count
                if Double(n) < eq, let t = freeUseful.first(where: { sl.accepts.matches($0) }) {
                    return .place(token: t.id, slot: slotId)
                }
                if Double(n) > eq, let extra = st.tokens(in: slotId).last(where: { !fixed.contains($0) }) {
                    return .place(token: extra, slot: nil)
                }
            }
        case .sum:
            if let slotId = s.goal.slot, let eq = s.goal.equals, let sl = s.slot(slotId),
               let move = sumHint(s, st, slot: sl, equals: eq, toks: toks) {
                return move
            }
        case .unknown:
            break
        }
        return fromSolution(step: step, state: .place(st))
    }

    private static func sumHint(_ s: PlaceSpec, _ st: PlaceState, slot: PlaceSlot, equals: Double,
                                toks: [String: Token]) -> HintMove? {
        let fixed = s.fixedIds
        let inSlot = st.tokens(in: slot.id)
        let fixedSum = inSlot.filter { fixed.contains($0) }.reduce(0.0) { $0 + (toks[$1]?.value ?? 0) }
        let fixedCount = inSlot.filter { fixed.contains($0) }.count
        let candidates = s.tray.filter { slot.accepts.matches($0) }
        guard candidates.count <= 12 else { return nil }
        var best: Set<String>? = nil
        // overlap is negative whenever a token is still missing, so start below every possible value
        var bestOverlap = Int.min
        let current = Set(inSlot)
        let n = candidates.count
        for m in 0..<(1 << n) {
            var total = fixedSum
            var chosen: Set<String> = []
            for i in 0..<n where (m >> i) & 1 == 1 {
                total += candidates[i].value ?? 0
                chosen.insert(candidates[i].id)
            }
            if abs(total - equals) > 1e-9 || chosen.count + fixedCount > slot.capacity { continue }
            let overlap = chosen.intersection(current).count - chosen.subtracting(current).count
            if overlap > bestOverlap {
                bestOverlap = overlap
                best = chosen
            }
        }
        guard let target = best else { return nil }
        if let extra = inSlot.first(where: { !fixed.contains($0) && !target.contains($0) }) {
            return .place(token: extra, slot: nil)
        }
        if let missing = candidates.first(where: { target.contains($0.id) && !current.contains($0.id) }) {
            return .place(token: missing.id, slot: slot.id)
        }
        return nil
    }

    // sequence: the token that belongs at the first wrong/empty index (first `orders` entry)
    static func sequence(_ s: SequenceSpec, _ st: SequenceState, step: Step) -> HintMove? {
        var target: [String?] = []
        if case .orders(let orders) = s.goal, let first = orders.first {
            target = first.map { Optional($0) }
        } else if let r = try? Engine.replay(step), case .sequence(let fin) = r.state, r.last {
            target = fin.positions
        } else {
            var pool = s.isPalette ? s.palette : s.tray
            pool = pool.filter { $0.value != nil }
            pool.sort { ($0.value ?? 0) < ($1.value ?? 0) }
            if case .descending = s.goal { pool.reverse() }
            target = pool.map { Optional($0.id) }
        }
        let fixed = s.fixedIndices
        for i in st.positions.indices where !fixed.contains(i) {
            guard i < target.count, let want = target[i] else { continue }
            if st.positions[i] != want { return .sequence(token: want, index: i) }
        }
        return nil
    }

    // tap: one item that is not at its target state
    static func tap(_ s: TapSpec, _ st: TapState) -> HintMove? {
        switch s.goal {
        case .states(let targets):
            for it in s.items where !it.locked {
                if let want = targets[it.id], st.index(it.id) != want { return .tapItem(it.id) }
            }
            return nil
        case .countState(let state, let equals):
            let at = s.items.filter { st.index($0.id) == state }
            if at.count < equals {
                if let it = s.items.first(where: { !$0.locked && st.index($0.id) != state }) { return .tapItem(it.id) }
            } else if at.count > equals {
                if let it = at.first(where: { !$0.locked }) { return .tapItem(it.id) }
            }
            return nil
        case .unknown:
            return nil
        }
    }

    // experiment: a setting whose outcome is inside the zone (or an untried one for tryAll)
    static func experiment(_ s: ExperimentSpec, _ st: ExperimentState) -> HintMove? {
        switch s.goal {
        case .zone:
            guard let z = s.scale.zone else { return nil }
            if let pick = s.settings.first(where: { z.contains($0.outcome) }) { return .setting(pick.id) }
            return nil
        case .tryAll:
            let tried = Set(st.tried)
            if let pick = s.settings.first(where: { !tried.contains($0.id) }) { return .setting(pick.id) }
            return nil
        case .setting(let id):
            return .setting(id)
        case .unknown:
            return nil
        }
    }

    /// Fallback: the first token whose place differs from the solution's final state.
    static func fromSolution(step: Step, state: StepState) -> HintMove? {
        guard case .place(let s) = step.kind, case .place(let st) = state,
              let r = try? Engine.replay(step), case .place(let fin) = r.state else { return nil }
        let fixed = s.fixedIds
        for t in s.tray where !fixed.contains(t.id) {
            let want = fin.slotOf(t.id)
            let have = st.slotOf(t.id)
            if want != have { return .place(token: t.id, slot: want) }
        }
        return nil
    }
}
