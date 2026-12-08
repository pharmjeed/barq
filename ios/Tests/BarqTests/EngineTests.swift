import XCTest
@testable import Barq

/// Engine checks on inline fixtures (tools/step_examples.json style) and the decoder edge cases.
final class EngineTests: XCTestCase {

    private func step(_ text: String, file: StaticString = #filePath, line: UInt = #line) -> Step? {
        guard let data = text.data(using: .utf8), let json = try? JSON.parse(data) else {
            XCTFail("bad JSON fixture", file: file, line: line)
            return nil
        }
        let s = Step(json: json)
        XCTAssertNotNil(s, "step did not decode", file: file, line: line)
        return s
    }

    private func assertReplays(_ text: String, file: StaticString = #filePath, line: UInt = #line) {
        guard let s = step(text, file: file, line: line) else { return }
        do {
            let r = try Engine.replay(s)
            if s.graded { XCTAssertFalse(r.first, "solved at the start", file: file, line: line) }
            XCTAssertTrue(r.last, "solution does not solve", file: file, line: line)
        } catch {
            XCTFail("replay failed: \(error)", file: file, line: line)
        }
    }

    func testStepExamplesReplay() {
        assertReplays("""
        {"type": "balance", "say": "انقل", "left": 6, "right": 2, "item": {"id": "stone", "emoji": "🪨"},
         "allow": ["move"], "goal": {"equal": true}, "creature": "🐜", "hints": ["أ", "ب"],
         "solution": [{"op": "move", "from": "left", "to": "right"}, {"op": "move", "from": "left", "to": "right"}]}
        """)
        assertReplays("""
        {"type": "choose", "graded": false, "compareWith": "moves", "say": "توقع",
         "prompt": {"tokens": [{"id": "l", "emoji": "🪨", "label": "٧"}]},
         "options": [{"id": "1", "value": 1, "token": {"label": "١"}, "say": "نقلة"},
                     {"id": "2", "value": 2, "token": {"label": "٢"}, "say": "نقلتان"}],
         "answer": ["3"], "hints": ["أ", "ب"], "solution": [{"pick": "2"}]}
        """)
        assertReplays("""
        {"type": "place", "layout": "grid", "say": "اسحب",
         "board": {"rows": 2, "cols": 4, "axis": "none", "cells": [{"r": 0, "c": 0, "color": "#4C9FD8"}]},
         "slots": [{"id": "hole", "r": 0, "c": 2, "accepts": {"tags": ["blue"]}}],
         "tray": [{"id": "blue", "shape": "square", "color": "#4C9FD8", "tags": ["blue"]},
                  {"id": "yellow", "shape": "square", "color": "#F2C94C", "tags": ["yellow"], "distractor": true}],
         "goal": {"type": "allSlots"}, "hints": ["أ", "ب"], "solution": [{"token": "blue", "slot": "hole"}]}
        """)
        assertReplays("""
        {"type": "place", "layout": "bins", "say": "ضع",
         "slots": [{"id": "pay", "label": "الصينية", "capacity": 6, "accepts": {"any": true}}],
         "tray": [{"id": "c2", "label": "٢", "value": 2}, {"id": "c3", "label": "٣", "value": 3}, {"id": "c1", "label": "١", "value": 1}],
         "goal": {"type": "sum", "slot": "pay", "equals": 5}, "hints": ["أ", "ب"],
         "solution": [{"token": "c2", "slot": "pay"}, {"token": "c3", "slot": "pay"}]}
        """)
        assertReplays("""
        {"type": "sequence", "mode": "tray", "length": 3, "say": "رتب",
         "tray": [{"id": "d3", "shape": "rect", "value": 3}, {"id": "d1", "shape": "rect", "value": 1}, {"id": "d2", "shape": "rect", "value": 2}],
         "goal": {"ascending": "value"}, "run": {"label": "شغّل", "actor": "🐛"}, "hints": ["أ", "ب"],
         "solution": [{"token": "d1", "index": 0}, {"token": "d2", "index": 1}, {"token": "d3", "index": 2}]}
        """)
        assertReplays("""
        {"type": "path", "say": "أوصل", "rows": 3, "cols": 4, "start": {"r": 2, "c": 0}, "target": {"r": 2, "c": 3},
         "walls": [], "actor": "🚚", "targetToken": {"emoji": "📮"}, "palette": ["up", "down", "left", "right"],
         "maxCommands": 5, "stepButton": true, "hints": ["أ", "ب"],
         "solution": [{"append": "right"}, {"append": "right"}, {"append": "right"}]}
        """)
        assertReplays("""
        {"type": "choose", "say": "اسمع",
         "prompt": {"sound": {"beeps": [{"f": 880, "ms": 120, "v": 0.7}, {"rest": 120}]}},
         "options": [{"id": "bell", "token": {"emoji": "🔔"}, "sound": {"beeps": [{"f": 880, "ms": 120, "v": 0.7}]}},
                     {"id": "drum", "token": {"emoji": "🥁"}, "sound": {"beeps": [{"f": 110, "ms": 250, "v": 0.9}]}}],
         "answer": ["bell"], "hints": ["أ", "ب"], "solution": [{"pick": "bell"}]}
        """)
        assertReplays("""
        {"type": "tap", "layout": "row", "say": "المس",
         "legend": [{"left": {"emoji": "⭐"}, "right": {"shape": "circle", "color": "#F2C94C"}}],
         "items": [{"id": "lantern", "states": [{"emoji": "🏮"}, {"emoji": "🏮", "color": "#6FA84B"}, {"emoji": "🏮", "color": "#F2C94C"}], "start": 0}],
         "goal": {"states": {"lantern": 2}}, "hints": ["أ", "ب"], "solution": [{"tap": "lantern"}, {"tap": "lantern"}]}
        """)
        assertReplays("""
        {"type": "experiment", "say": "جرّب",
         "settings": [{"id": "low", "label": "منخفض", "token": {"shape": "triangle", "size": 0.7}, "outcome": 3},
                      {"id": "high", "label": "عالٍ", "token": {"shape": "triangle", "size": 1.3}, "outcome": 8}],
         "scale": {"kind": "line", "min": 0, "max": 10, "zone": {"from": 2, "to": 4, "label": "القريبة"}},
         "actor": {"emoji": "⚽"}, "goal": {"zone": true}, "hints": ["أ", "ب"],
         "solution": [{"run": "high"}, {"run": "low"}]}
        """)
    }

    func testEmptyIdsMatcherRejectsAndMissingAcceptsAll() {
        let t = Token(id: "a", shape: "circle", tags: ["blue"])
        XCTAssertFalse(Matcher(json: .object(["ids": .array([])])).matches(t))
        XCTAssertTrue(Matcher(json: nil).matches(t))
        XCTAssertTrue(Matcher(json: .object([:])).matches(t))
        XCTAssertTrue(Matcher(json: .object(["any": .bool(true)])).matches(t))
        XCTAssertTrue(Matcher(json: .object(["tags": .array([.string("blue")])])).matches(t))
        XCTAssertFalse(Matcher(json: .object(["anyTags": .array([.string("red")])])).matches(t))
        XCTAssertFalse(Matcher(json: .object(["value": .number(3)])).matches(t))
    }

    func testPlaceMismatchBlocksGoalAndSwap() {
        guard let s = step("""
        {"type": "place", "layout": "bins", "say": "افرز", "graded": true,
         "slots": [{"id": "a", "accepts": {"tags": ["x"]}}, {"id": "b", "accepts": {"ids": []}, "required": false}],
         "tray": [{"id": "t1", "tags": ["x"]}, {"id": "t2", "tags": ["y"]}],
         "goal": {"type": "allSlots"}, "hints": ["أ", "ب"], "solution": [{"token": "t1", "slot": "a"}]}
        """) else { return }
        var st = Engine.initialState(s)
        st = try! Engine.apply(s, st, .place(token: "t2", slot: "a"))
        XCTAssertFalse(Engine.isSolved(s, st), "a mismatch never meets the goal")
        st = try! Engine.apply(s, st, .place(token: "t1", slot: "a"))   // capacity 1: t2 goes back to the tray
        guard case .place(let ps) = st else { return XCTFail() }
        XCTAssertEqual(ps.tokens(in: "a"), ["t1"])
        XCTAssertTrue(Engine.isSolved(s, st))
        st = try! Engine.apply(s, st, .place(token: "t2", slot: "b"))   // ids: [] rejects everything
        XCTAssertFalse(Engine.isSolved(s, st))
    }

    func testUngradedChooseKeepsPromptAndAnswer() {
        guard let s = step("""
        {"type": "choose", "graded": false, "say": "توقع", "prompt": {"say": "ماذا تظن؟", "tokens": []},
         "options": [{"id": "a", "say": "أ", "value": 1}, {"id": "b", "say": "ب"}], "answer": ["a"],
         "adaptation": "x", "_note": "y", "hints": ["أ", "ب"], "solution": [{"pick": "b"}]}
        """) else { return }
        XCTAssertFalse(s.graded)
        guard case .choose(let c) = s.kind else { return XCTFail() }
        XCTAssertEqual(c.answer, ["a"])
        XCTAssertEqual(c.prompt?.say, "ماذا تظن؟")
        XCTAssertEqual(c.options.first?.value, 1)
        let st = try! Engine.apply(s, Engine.initialState(s), .choosePick("b"))
        XCTAssertTrue(Engine.isSolved(s, st), "any pick completes an ungraded step")
    }

    func testBalanceRules() {
        guard let s = step("""
        {"type": "balance", "say": "أضف", "left": 3, "right": 0, "item": {"emoji": "🪨"}, "allow": ["add"],
         "goal": {"equal": true}, "hints": ["أ", "ب"], "solution": [{"op": "add", "to": "right"}]}
        """) else { return }
        let st0 = Engine.initialState(s)
        XCTAssertThrowsError(try Engine.apply(s, st0, .balanceMove(from: .left, to: .right)), "move not allowed")
        XCTAssertThrowsError(try Engine.apply(s, st0, .balanceRemove(from: .left)), "remove not allowed")
        var st = st0
        for _ in 0..<3 { st = try! Engine.apply(s, st, .balanceAdd(to: .right)) }
        XCTAssertTrue(Engine.isSolved(s, st))
        if case .balance(let b) = st { XCTAssertEqual(b.moves, 3) } else { XCTFail() }
        XCTAssertEqual(HintAdvisor.move(for: s, state: st0), .balance(from: nil, to: .right))
    }

    func testPathBumpCheckpointsAndHint() {
        guard let s = step("""
        {"type": "path", "say": "امش", "rows": 3, "cols": 3, "start": {"r": 2, "c": 0}, "target": {"r": 0, "c": 2},
         "walls": [{"r": 1, "c": 1}], "checkpoints": [{"r": 2, "c": 2}], "maxCommands": 6, "hints": ["أ", "ب"],
         "solution": [{"append": "right"}, {"append": "right"}, {"append": "up"}, {"append": "up"}]}
        """), case .path(let p) = s.kind else { return XCTFail() }
        XCTAssertFalse(Engine.pathSolved(p, ["up", "up", "right", "right"]), "misses the checkpoint")
        XCTAssertFalse(Engine.pathSolved(p, ["up", "right"]), "bumps into the wall")
        XCTAssertTrue(Engine.pathSolved(p, ["right", "right", "up", "up"]))
        XCTAssertEqual(PathSolver.shortest(p)?.count, 4)
        let hint = HintAdvisor.move(for: s, state: .path(PathState(program: ["right", "up"])))
        XCTAssertEqual(hint, .path(index: 1, cmd: "right"))
        // the first four commands already solve: the extra one must be removed (replacing it cycled forever)
        let extra = HintAdvisor.move(for: s, state: .path(PathState(program: ["right", "right", "up", "up", "up"])))
        XCTAssertEqual(extra, .pathRemove(index: 4))
    }

    func testSumHintFromAnEmptySlot() {
        guard let s = step("""
        {"type": "place", "layout": "bins", "say": "ضع",
         "slots": [{"id": "pay", "label": "الصينية", "capacity": 6, "accepts": {"any": true}}],
         "tray": [{"id": "c1", "label": "١", "value": 1}, {"id": "c2", "label": "١", "value": 1},
                  {"id": "c3", "label": "١", "value": 1}, {"id": "c4", "label": "١", "value": 1}],
         "goal": {"type": "sum", "slot": "pay", "equals": 3}, "hints": ["أ", "ب"],
         "solution": [{"token": "c1", "slot": "pay"}, {"token": "c2", "slot": "pay"}, {"token": "c3", "slot": "pay"}]}
        """) else { return }
        // every subset that reaches the sum scores below zero on an empty slot; it must still give a move
        XCTAssertEqual(HintAdvisor.move(for: s, state: Engine.initialState(s)), .place(token: "c1", slot: "pay"))
    }

    func testSequenceTrayMovesAndBreakIndex() {
        guard let s = step("""
        {"type": "sequence", "mode": "tray", "length": 3, "say": "رتب",
         "fixed": [{"index": 0, "token": {"id": "sun", "emoji": "☀️", "value": 0}}],
         "tray": [{"id": "a", "value": 1}, {"id": "b", "value": 5}],
         "goal": {"ascending": "value"}, "hints": ["أ", "ب"],
         "solution": [{"token": "a", "index": 1}, {"token": "b", "index": 2}]}
        """), case .sequence(let q) = s.kind else { return XCTFail() }
        var st = Engine.initialState(s)
        XCTAssertThrowsError(try Engine.apply(s, st, .sequencePlace(token: "a", index: 0)), "fixed index")
        st = try! Engine.apply(s, st, .sequencePlace(token: "b", index: 1))
        st = try! Engine.apply(s, st, .sequencePlace(token: "b", index: 2))   // moves, index 1 empties
        guard case .sequence(let ss) = st else { return XCTFail() }
        XCTAssertEqual(ss.positions, ["sun", nil, "b"])
        XCTAssertEqual(Engine.sequenceBreakIndex(q, ss), 1)
        st = try! Engine.apply(s, st, .sequencePlace(token: "a", index: 1))
        XCTAssertTrue(Engine.isSolved(s, st))
    }

    func testTapCountStateAndLocked() {
        guard let s = step("""
        {"type": "tap", "layout": "grid", "cols": 2, "say": "أضئ",
         "items": [{"id": "x", "states": [{"emoji": "⚫"}, {"emoji": "🟡"}], "r": 0, "c": 0},
                   {"id": "y", "states": [{"emoji": "⚫"}, {"emoji": "🟡"}], "r": 0, "c": 1, "locked": true}],
         "goal": {"countState": {"state": 1, "equals": 1}}, "hints": ["أ", "ب"], "solution": [{"tap": "x"}]}
        """) else { return }
        var st = Engine.initialState(s)
        st = try! Engine.apply(s, st, .tap("y"))
        XCTAssertFalse(Engine.isSolved(s, st), "locked items ignore taps")
        st = try! Engine.apply(s, st, .tap("x"))
        XCTAssertTrue(Engine.isSolved(s, st))
    }

    func testExperimentCategoriesWithZoneAndTryAll() {
        guard let s = step("""
        {"type": "experiment", "say": "جرّب",
         "settings": [{"id": "a", "token": {"emoji": "🟦"}, "outcome": 0}, {"id": "b", "token": {"emoji": "🟨"}, "outcome": 2}],
         "scale": {"kind": "categories", "min": 0, "max": 2, "zone": {"from": 2, "to": 2, "label": "ينمو"},
                   "categories": [{"value": 0, "label": "لا"}, {"value": 2, "label": "نعم"}]},
         "goal": {"zone": true}, "hints": ["أ", "ب"], "solution": [{"run": "b"}]}
        """), case .experiment(let e) = s.kind else { return XCTFail() }
        XCTAssertEqual(e.scale.categories.count, 2)
        XCTAssertNotNil(e.scale.zone)
        var st = try! Engine.apply(s, Engine.initialState(s), .run("a"))
        XCTAssertFalse(Engine.isSolved(s, st))
        st = try! Engine.apply(s, st, .run("b"))
        XCTAssertTrue(Engine.isSolved(s, st))
        XCTAssertEqual(HintAdvisor.move(for: s, state: Engine.initialState(s)), .setting("b"))
    }

    func testArabicDigits() {
        XCTAssertEqual(arabicDigits(2026), "٢٠٢٦")
        XCTAssertEqual(arabicDigits("5-6"), "٥-٦")
    }
}
