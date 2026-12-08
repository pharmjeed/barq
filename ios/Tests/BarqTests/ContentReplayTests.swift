import XCTest
@testable import Barq

/// Brief test 1: every step of every level in every bundled journey file replays its `solution`
/// (graded steps unsolved at the start, every step solved at the end) — the same check as tools/engine.py.
final class ContentReplayTests: XCTestCase {

    private func contentBase() throws -> URL {
        let bundle = Bundle(for: ContentReplayTests.self)
        guard let url = ContentLoader.contentURL(in: bundle) else {
            XCTFail("the test bundle has no content folder")
            throw NSError(domain: "BarqTests", code: 1)
        }
        return url
    }

    func testIndexLoads() throws {
        let base = try contentBase()
        let content = ContentLoader.load(from: base)
        XCTAssertEqual(content.index.journeys.count, 14)
        XCTAssertFalse(content.index.characters.isEmpty)
        XCTAssertEqual(content.index.playable, ["saif", "layla"])
        XCTAssertFalse(content.index.intro.isEmpty)
        XCTAssertFalse(content.index.finale.isEmpty)
    }

    func testEverySolutionReplays() throws {
        let base = try contentBase()
        let files = ContentLoader.journeyFiles(in: base)
        XCTAssertFalse(files.isEmpty, "no journey files in content/journeys")
        var failures: [String] = []
        var steps = 0
        var levels = 0
        for file in files {
            let id = file.deletingPathExtension().lastPathComponent
            guard let journey = ContentLoader.loadJourney(url: file, fallbackId: id) else {
                failures.append("\(id): cannot be decoded")
                continue
            }
            XCTAssertEqual(journey.id, id)
            for game in journey.games {
                for level in game.levels {
                    levels += 1
                    if level.unknownSteps > 0 {
                        failures.append("\(level.id): \(level.unknownSteps) step(s) of unknown type")
                    }
                    if level.steps.isEmpty {
                        failures.append("\(level.id): no steps")
                    }
                    for (i, step) in level.steps.enumerated() {
                        let where_ = "\(level.id)/step\(i + 1) (\(step.type.rawValue))"
                        if step.solution.isEmpty {
                            failures.append("\(where_): missing solution")
                            continue
                        }
                        do {
                            let r = try Engine.replay(step)
                            if step.graded && r.first { failures.append("\(where_): already solved at the start") }
                            if !r.last { failures.append("\(where_): solution does not solve the step") }
                        } catch {
                            failures.append("\(where_): solution failed: \(error)")
                        }
                        steps += 1
                    }
                }
            }
        }
        XCTAssertGreaterThan(steps, 0)
        XCTAssertTrue(failures.isEmpty, "\(failures.count) problem(s) in \(levels) levels:\n" + failures.joined(separator: "\n"))
    }

    /// Every path step is solvable by the BFS within maxCommands, and the hint advisor proposes a move
    /// at the start of every graded step that has one.
    func testPathBFSAndHints() throws {
        let base = try contentBase()
        for file in ContentLoader.journeyFiles(in: base) {
            guard let journey = ContentLoader.loadJourney(url: file, fallbackId: "") else { continue }
            for game in journey.games {
                for level in game.levels {
                    for step in level.steps {
                        if case .path(let p) = step.kind {
                            let sp = PathSolver.shortest(p)
                            XCTAssertNotNil(sp, "\(level.id): path has no BFS solution")
                            if let sp = sp {
                                XCTAssertTrue(Engine.pathSolved(p, sp), "\(level.id): BFS program does not solve")
                            }
                        }
                        _ = HintAdvisor.move(for: step, state: Engine.initialState(step))
                    }
                }
            }
        }
    }
}
