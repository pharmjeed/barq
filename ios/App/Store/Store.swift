import Foundation

// MARK: - Persisted shape (ENGINE-SPEC §5)

struct AppSettings: Codable, Equatable {
    var parentIntroDone: Bool = false
    var sessionLimitMin: Int = 20
    var voiceOn: Bool = true
    var soundsOn: Bool = true
    var reduceMotion: Bool = false
    var exploreMode: Bool = false

    init() {}

    enum CodingKeys: String, CodingKey {
        case parentIntroDone, sessionLimitMin, voiceOn, soundsOn, reduceMotion, exploreMode
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        parentIntroDone = (try? c.decodeIfPresent(Bool.self, forKey: .parentIntroDone)) ?? false
        sessionLimitMin = (try? c.decodeIfPresent(Int.self, forKey: .sessionLimitMin)) ?? 20
        voiceOn = (try? c.decodeIfPresent(Bool.self, forKey: .voiceOn)) ?? true
        soundsOn = (try? c.decodeIfPresent(Bool.self, forKey: .soundsOn)) ?? true
        reduceMotion = (try? c.decodeIfPresent(Bool.self, forKey: .reduceMotion)) ?? false
        exploreMode = (try? c.decodeIfPresent(Bool.self, forKey: .exploreMode)) ?? false
    }
}

struct Profile: Codable, Equatable, Identifiable {
    var id: String
    var nickname: String
    var ageBand: String
    var character: String
    var createdAt: String

    init(id: String = UUID().uuidString, nickname: String, ageBand: String = "5-6", character: String = "",
         createdAt: String = Profile.isoNow()) {
        self.id = id
        self.nickname = nickname
        self.ageBand = ageBand
        self.character = character
        self.createdAt = createdAt
    }

    enum CodingKeys: String, CodingKey { case id, nickname, ageBand, character, createdAt }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        nickname = (try? c.decodeIfPresent(String.self, forKey: .nickname)) ?? ""
        ageBand = (try? c.decodeIfPresent(String.self, forKey: .ageBand)) ?? "5-6"
        character = (try? c.decodeIfPresent(String.self, forKey: .character)) ?? ""
        createdAt = (try? c.decodeIfPresent(String.self, forKey: .createdAt)) ?? ""
    }

    static func isoNow() -> String {
        ISO8601DateFormatter().string(from: Date())
    }
}

struct AppData: Codable, Equatable {
    var schema: Int = 1
    var settings = AppSettings()
    var profiles: [Profile] = []
    var activeProfileId: String? = nil
    var progress: [String: ProfileProgress] = [:]

    init() {}

    enum CodingKeys: String, CodingKey { case schema, settings, profiles, activeProfileId, progress }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        // `schema` must be present: it is how we recognise our own file
        schema = try c.decode(Int.self, forKey: .schema)
        settings = (try? c.decodeIfPresent(AppSettings.self, forKey: .settings)) ?? AppSettings()
        profiles = (try? c.decodeIfPresent([Profile].self, forKey: .profiles)) ?? []
        activeProfileId = (try? c.decodeIfPresent(String.self, forKey: .activeProfileId)) ?? nil
        progress = (try? c.decodeIfPresent([String: ProfileProgress].self, forKey: .progress)) ?? [:]
    }

    var activeProfile: Profile? {
        guard let id = activeProfileId else { return nil }
        return profiles.first { $0.id == id }
    }

    func progress(for profileId: String) -> ProfileProgress {
        progress[profileId] ?? ProfileProgress()
    }
}

// MARK: - File store with atomic write and .bak recovery

enum LoadOutcome: Equatable {
    case fresh
    case loaded
    case restoredFromBackup
    case resetAfterCorruption
}

final class StateStore {
    static let fileName = "barq-state.json"

    let directory: URL
    var mainURL: URL { directory.appendingPathComponent(StateStore.fileName) }
    var tmpURL: URL { directory.appendingPathComponent(StateStore.fileName + ".tmp") }
    var bakURL: URL { directory.appendingPathComponent(StateStore.fileName + ".bak") }

    init(directory: URL) {
        self.directory = directory
    }

    /// Application Support/Barq (private, local only).
    static func defaultDirectory() -> URL {
        let fm = FileManager.default
        let base = (try? fm.url(for: .applicationSupportDirectory, in: .userDomainMask, appropriateFor: nil, create: true))
            ?? fm.temporaryDirectory
        return base.appendingPathComponent("Barq", isDirectory: true)
    }

    private func ensureDirectory() {
        try? FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
    }

    static func decode(_ data: Data) -> AppData? {
        try? JSONDecoder().decode(AppData.self, from: data)
    }

    /// main → .bak → fresh. Never deletes a damaged file silently (it is kept as .corrupt).
    func load() -> (data: AppData, outcome: LoadOutcome) {
        let fm = FileManager.default
        let mainExists = fm.fileExists(atPath: mainURL.path)
        let bakExists = fm.fileExists(atPath: bakURL.path)
        if mainExists, let d = try? Data(contentsOf: mainURL), let data = StateStore.decode(d) {
            return (data, .loaded)
        }
        if bakExists, let d = try? Data(contentsOf: bakURL), let data = StateStore.decode(d) {
            if mainExists { keepCorrupt(mainURL) }
            // write the restored data back as the main file (the good .bak stays untouched)
            try? save(data)
            return (data, .restoredFromBackup)
        }
        if !mainExists && !bakExists {
            return (AppData(), .fresh)
        }
        if mainExists { keepCorrupt(mainURL) }
        return (AppData(), .resetAfterCorruption)
    }

    private func keepCorrupt(_ url: URL) {
        let fm = FileManager.default
        let stamp = Int(Date().timeIntervalSince1970)
        let dest = directory.appendingPathComponent(StateStore.fileName + ".corrupt-\(stamp)")
        try? fm.moveItem(at: url, to: dest)
    }

    /// write tmp → fsync → previous main becomes .bak → rename tmp → main.
    func save(_ data: AppData) throws {
        ensureDirectory()
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.sortedKeys]
        let bytes = try encoder.encode(data)
        let fm = FileManager.default
        if fm.fileExists(atPath: tmpURL.path) { try? fm.removeItem(at: tmpURL) }
        guard fm.createFile(atPath: tmpURL.path, contents: nil) else {
            throw CocoaError(.fileWriteUnknown)
        }
        let handle = try FileHandle(forWritingTo: tmpURL)
        do {
            try handle.write(contentsOf: bytes)
            try handle.synchronize()
            try handle.close()
        } catch {
            try? handle.close()
            throw error
        }
        if fm.fileExists(atPath: mainURL.path) {
            if fm.fileExists(atPath: bakURL.path) { try? fm.removeItem(at: bakURL) }
            try fm.copyItem(at: mainURL, to: bakURL)
        }
        if rename(tmpURL.path, mainURL.path) != 0 {
            throw CocoaError(.fileWriteUnknown)
        }
    }

    /// Saves, then makes the backup a copy of the new state as well. Used after deleting a child, so the
    /// previous file (which still holds that child) does not survive as .bak and come back on a restore.
    func saveReplacingBackup(_ data: AppData) throws {
        try save(data)
        let fm = FileManager.default
        if fm.fileExists(atPath: bakURL.path) { try fm.removeItem(at: bakURL) }
        try fm.copyItem(at: mainURL, to: bakURL)
    }

    /// Deletes every state file (parent «delete all data»): main, .tmp, .bak and any kept .corrupt-* copy.
    func deleteAll() {
        let fm = FileManager.default
        let names = (try? fm.contentsOfDirectory(atPath: directory.path)) ?? []
        for name in names where name.hasPrefix(StateStore.fileName) {
            try? fm.removeItem(at: directory.appendingPathComponent(name))
        }
    }
}
