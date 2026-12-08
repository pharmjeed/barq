import XCTest
@testable import Barq

/// Brief test 2: progress rules (ENGINE-SPEC §4).
final class ProgressRulesTests: XCTestCase {
    let catalog = ProgressCatalog.synthetic()

    private func levels(_ game: String) -> [String] { (1...5).map { game + "L" + twoDigits($0) } }

    private func completeGame(_ game: String, _ p: inout ProfileProgress) {
        for l in levels(game) { ProgressRules.completeLevel(l, catalog: catalog, progress: &p) }
    }

    private func completeJourney(_ j: Int, _ p: inout ProfileProgress) {
        let jid = "J" + twoDigits(j)
        for g in 1...5 { completeGame(jid + "G" + twoDigits(g), &p) }
    }

    func testLevelsOneToFourGiveNoSpark() {
        var p = ProfileProgress()
        for l in levels("J01G01").prefix(4) {
            let grant = ProgressRules.completeLevel(l, catalog: catalog, progress: &p)
            XCTAssertNil(grant.spark)
        }
        XCTAssertTrue(p.sparks.isEmpty)
    }

    func testLevelFiveAfterOneToFourGivesOneSpark() {
        var p = ProfileProgress()
        for l in levels("J01G01").prefix(4) { ProgressRules.completeLevel(l, catalog: catalog, progress: &p) }
        let grant = ProgressRules.completeLevel("J01G01L05", catalog: catalog, progress: &p)
        XCTAssertEqual(grant.spark, "spark.J01G01")
        XCTAssertEqual(p.sparks, ["spark.J01G01"])
    }

    func testLevelFiveAloneGivesNoSpark() {
        var p = ProfileProgress()
        let grant = ProgressRules.completeLevel("J01G01L05", catalog: catalog, progress: &p)
        XCTAssertNil(grant.spark)
    }

    func testReplayGrantsNothingAgain() {
        var p = ProfileProgress()
        completeGame("J01G01", &p)
        for l in levels("J01G01") {
            let grant = ProgressRules.completeLevel(l, catalog: catalog, progress: &p)
            XCTAssertFalse(grant.newLevel)
            XCTAssertNil(grant.spark)
            XCTAssertNil(grant.fragment)
        }
        XCTAssertEqual(p.sparks.count, 1)
        XCTAssertEqual(p.completedLevels.count, 5)
    }

    func testFiveSparksGiveOneFragmentAndOpenNextJourney() {
        var p = ProfileProgress()
        XCTAssertFalse(ProgressRules.isJourneyAvailable("J02", catalog: catalog, progress: p, exploreMode: false))
        for g in 1...4 { completeGame("J01G" + twoDigits(g), &p) }
        XCTAssertTrue(p.fragments.isEmpty)
        var fragments: [String] = []
        for l in levels("J01G05") {
            if let f = ProgressRules.completeLevel(l, catalog: catalog, progress: &p).fragment { fragments.append(f) }
        }
        XCTAssertEqual(fragments, ["fragment.J01"])
        XCTAssertEqual(p.fragments, ["fragment.J01"])
        XCTAssertTrue(ProgressRules.isJourneyAvailable("J02", catalog: catalog, progress: p, exploreMode: false))
        XCTAssertFalse(ProgressRules.isJourneyAvailable("J03", catalog: catalog, progress: p, exploreMode: false))
        XCTAssertTrue(ProgressRules.isJourneyAvailable("J09", catalog: catalog, progress: p, exploreMode: true))
        // replaying the journey never grants a second fragment
        completeJourney(1, &p)
        XCTAssertEqual(p.fragments.count, 1)
    }

    func testThirteenFragmentsNoFinaleFourteenFinale() {
        var p = ProfileProgress()
        for j in 1...13 { completeJourney(j, &p) }
        XCTAssertEqual(p.fragments.count, 13)
        XCTAssertFalse(ProgressRules.finaleAvailable(catalog: catalog, progress: p))
        var unlocked = false
        for g in 1...5 {
            for l in levels("J14G" + twoDigits(g)) {
                if ProgressRules.completeLevel(l, catalog: catalog, progress: &p).finaleUnlocked { unlocked = true }
            }
        }
        XCTAssertEqual(p.fragments.count, 14)
        XCTAssertTrue(unlocked)
        XCTAssertTrue(ProgressRules.finaleAvailable(catalog: catalog, progress: p))
    }

    func testLevelUnlockOrderAndStates() {
        var p = ProfileProgress()
        guard let game = catalog.game("J01G01") else { return XCTFail() }
        XCTAssertEqual(ProgressRules.levelStatus("J01G01L01", in: game, progress: p), .available)
        XCTAssertEqual(ProgressRules.levelStatus("J01G01L02", in: game, progress: p), .locked)
        XCTAssertEqual(ProgressRules.gameStatus(game, progress: p), .new)
        XCTAssertEqual(ProgressRules.journeyStatus("J01", catalog: catalog, progress: p, exploreMode: false), .available)
        XCTAssertEqual(ProgressRules.journeyStatus("J02", catalog: catalog, progress: p, exploreMode: false), .locked)
        ProgressRules.completeLevel("J01G01L01", catalog: catalog, progress: &p)
        XCTAssertEqual(ProgressRules.levelStatus("J01G01L01", in: game, progress: p), .completed)
        XCTAssertEqual(ProgressRules.levelStatus("J01G01L02", in: game, progress: p), .available)
        XCTAssertEqual(ProgressRules.gameStatus(game, progress: p), .inProgress)
        XCTAssertEqual(ProgressRules.journeyStatus("J01", catalog: catalog, progress: p, exploreMode: false), .inProgress)
        completeGame("J01G01", &p)
        XCTAssertEqual(ProgressRules.gameStatus(game, progress: p), .completed)
    }

    func testTwoProfilesNeverShareProgress() {
        var data = AppData()
        let saif = Profile(nickname: "سيف", character: "saif")
        let layla = Profile(nickname: "ليلى", character: "layla")
        data.profiles = [saif, layla]
        var ps = data.progress(for: saif.id)
        completeGame("J01G01", &ps)
        data.progress[saif.id] = ps
        XCTAssertEqual(data.progress(for: saif.id).sparks, ["spark.J01G01"])
        XCTAssertTrue(data.progress(for: layla.id).completedLevels.isEmpty)
        XCTAssertTrue(data.progress(for: layla.id).sparks.isEmpty)
        var pl = data.progress(for: layla.id)
        ProgressRules.completeLevel("J01G01L01", catalog: catalog, progress: &pl)
        data.progress[layla.id] = pl
        XCTAssertEqual(data.progress(for: layla.id).completedLevels, ["J01G01L01"])
        XCTAssertEqual(data.progress(for: saif.id).completedLevels.count, 5)
    }

    func testDemoSeed() {
        let p = ProgressRules.demoProgress(catalog: catalog)
        XCTAssertTrue(p.fragments.contains("fragment.J01"))
        XCTAssertEqual(p.sparks.filter { $0.hasPrefix("spark.J01") }.count, 5)
        XCTAssertTrue(p.completedLevels.contains("J02G01L03"))
        XCTAssertFalse(p.completedLevels.contains("J02G01L04"))
        XCTAssertEqual(ProgressRules.continueLevel(catalog: catalog, progress: p, exploreMode: false), "J02G01L04")
    }

    func testSessionClock() {
        var clock = SessionClock()
        XCTAssertEqual(clock.evaluate(profileId: "a", day: "d", usedMinutes: 10, baseMinutes: 20), .idle)
        XCTAssertEqual(clock.evaluate(profileId: "a", day: "d", usedMinutes: 18.5, baseMinutes: 20), .warning)
        XCTAssertEqual(clock.evaluate(profileId: "a", day: "d", usedMinutes: 19, baseMinutes: 20), .idle)
        XCTAssertEqual(clock.evaluate(profileId: "a", day: "d", usedMinutes: 20, baseMinutes: 20), .limit)
        clock.extend(profileId: "a", day: "d", minutes: 10)
        XCTAssertEqual(clock.evaluate(profileId: "a", day: "d", usedMinutes: 20, baseMinutes: 20), .idle)
        XCTAssertEqual(clock.evaluate(profileId: "b", day: "d", usedMinutes: 20, baseMinutes: 20), .limit)
    }
}

/// Brief test 3: the state file (ENGINE-SPEC §5).
final class StoreTests: XCTestCase {
    private var dir: URL!

    override func setUpWithError() throws {
        dir = FileManager.default.temporaryDirectory.appendingPathComponent("barq-tests-\(UUID().uuidString)")
        try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
    }

    override func tearDownWithError() throws {
        try? FileManager.default.removeItem(at: dir)
    }

    private func sample(_ name: String) -> AppData {
        var d = AppData()
        d.settings.parentIntroDone = true
        d.settings.sessionLimitMin = 30
        let p = Profile(nickname: name, ageBand: "5-6", character: "layla")
        d.profiles = [p]
        d.activeProfileId = p.id
        var pr = ProfileProgress()
        pr.completedLevels = ["J02G01L01"]
        pr.hints = ["J02G01L01": 2]
        pr.predictions = ["J02G01L05": "3"]
        pr.playMinutes = ["2026-12-08": 14]
        d.progress[p.id] = pr
        return d
    }

    func testFreshWhenNothingSaved() {
        let store = StateStore(directory: dir)
        let r = store.load()
        XCTAssertEqual(r.outcome, .fresh)
        XCTAssertEqual(r.data, AppData())
    }

    func testWriteReadRoundTrip() throws {
        let store = StateStore(directory: dir)
        let a = sample("سيف")
        try store.save(a)
        XCTAssertTrue(FileManager.default.fileExists(atPath: store.mainURL.path))
        XCTAssertFalse(FileManager.default.fileExists(atPath: store.tmpURL.path))
        let r = store.load()
        XCTAssertEqual(r.outcome, .loaded)
        XCTAssertEqual(r.data, a)
    }

    func testSecondSaveKeepsBackup() throws {
        let store = StateStore(directory: dir)
        try store.save(sample("أ"))
        try store.save(sample("ب"))
        XCTAssertTrue(FileManager.default.fileExists(atPath: store.bakURL.path))
    }

    func testCorruptMainRestoresFromBackup() throws {
        let store = StateStore(directory: dir)
        let a = sample("سيف")
        var b = a
        b.settings.sessionLimitMin = 45
        try store.save(a)
        try store.save(b)          // main = b, .bak = a
        try Data("{ this is not json".utf8).write(to: store.mainURL)
        let r = store.load()
        XCTAssertEqual(r.outcome, .restoredFromBackup)
        XCTAssertEqual(r.data, a)
        // the restored data is the main file again, and the damaged file was kept
        let again = StateStore(directory: dir).load()
        XCTAssertEqual(again.outcome, .loaded)
        XCTAssertEqual(again.data, a)
        let names = try FileManager.default.contentsOfDirectory(atPath: dir.path)
        XCTAssertTrue(names.contains { $0.contains(".corrupt-") })
    }

    func testDeleteAllAlsoRemovesCorruptCopies() throws {
        let store = StateStore(directory: dir)
        try store.save(sample("سيف"))
        try store.save(sample("ليلى"))
        try Data("{ this is not json".utf8).write(to: store.mainURL)
        _ = store.load()           // keeps the damaged file as .corrupt-*
        store.deleteAll()
        let names = try FileManager.default.contentsOfDirectory(atPath: dir.path)
        XCTAssertTrue(names.filter { $0.hasPrefix(StateStore.fileName) }.isEmpty, "\(names.count) file(s) left")
    }

    func testSaveReplacingBackupForgetsTheDeletedChild() throws {
        let store = StateStore(directory: dir)
        var d = sample("سيف")
        let other = Profile(nickname: "ليلى", ageBand: "5-6", character: "layla")
        d.profiles.append(other)
        d.progress[other.id] = ProfileProgress()
        try store.save(d)
        try store.save(d)          // .bak now holds both children
        d.profiles.removeAll { $0.id == other.id }
        d.progress[other.id] = nil
        try store.saveReplacingBackup(d)
        let bak = try Data(contentsOf: store.bakURL)
        XCTAssertEqual(StateStore.decode(bak), d)
        XCTAssertFalse(String(decoding: bak, as: UTF8.self).contains(other.id))
    }

    func testBothCorruptStartsFreshWithNotice() throws {
        let store = StateStore(directory: dir)
        try Data("garbage".utf8).write(to: store.mainURL)
        try Data("garbage".utf8).write(to: store.bakURL)
        let r = store.load()
        XCTAssertEqual(r.outcome, .resetAfterCorruption)
        XCTAssertEqual(r.data, AppData())
    }

    func testToleratesMissingKeys() throws {
        let store = StateStore(directory: dir)
        try Data(#"{"schema": 1, "profiles": [{"id": "x", "nickname": "ليلى"}], "progress": {"x": {"sparks": ["spark.J01G01"]}}}"#.utf8)
            .write(to: store.mainURL)
        let r = store.load()
        XCTAssertEqual(r.outcome, .loaded)
        XCTAssertEqual(r.data.profiles.first?.nickname, "ليلى")
        XCTAssertEqual(r.data.progress(for: "x").sparks, ["spark.J01G01"])
        XCTAssertTrue(r.data.settings.voiceOn)
        XCTAssertEqual(r.data.settings.sessionLimitMin, 20)
    }
}
