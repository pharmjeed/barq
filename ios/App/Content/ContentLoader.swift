import Foundation

/// All bundled content: index.json + every journey file listed in it (§1).
struct BarqContent {
    var index: ContentIndex
    var journeys: [Journey]
    var baseURL: URL?

    static let empty = BarqContent(index: ContentIndex(), journeys: [], baseURL: nil)

    func journey(_ id: String) -> Journey? { journeys.first { $0.id == id } }

    func game(_ id: String) -> Game? {
        for j in journeys {
            if let g = j.games.first(where: { $0.id == id }) { return g }
        }
        return nil
    }

    func level(_ id: String) -> Level? {
        for j in journeys {
            for g in j.games {
                if let l = g.levels.first(where: { $0.id == id }) { return l }
            }
        }
        return nil
    }

    /// The game that contains a level.
    func gameOf(level id: String) -> Game? {
        for j in journeys {
            for g in j.games where g.levels.contains(where: { $0.id == id }) { return g }
        }
        return nil
    }

    func character(_ id: String) -> CharacterInfo? { index.characters.first { $0.id == id } }

    func characterImageURL(_ id: String) -> URL? {
        guard let base = baseURL else { return nil }
        let rel = character(id)?.image ?? "characters/\(id).png"
        return base.appendingPathComponent(rel)
    }

    /// Ordered journey ids (index order; falls back to the loaded files).
    var journeyOrder: [String] {
        index.journeys.isEmpty ? journeys.map { $0.id } : index.journeys
    }
}

enum ContentLoader {
    /// The `content` folder reference inside a bundle.
    static func contentURL(in bundle: Bundle) -> URL? {
        if let url = bundle.url(forResource: "content", withExtension: nil) { return url }
        let candidate = bundle.bundleURL.appendingPathComponent("content")
        if FileManager.default.fileExists(atPath: candidate.path) { return candidate }
        return nil
    }

    static func load(bundle: Bundle = .main) -> BarqContent {
        guard let base = contentURL(in: bundle) else { return .empty }
        return load(from: base)
    }

    static func load(from base: URL) -> BarqContent {
        var index = ContentIndex()
        if let data = try? Data(contentsOf: base.appendingPathComponent("index.json")),
           let json = try? JSON.parse(data) {
            index = ContentIndex(json: json)
        }
        var ids = index.journeys
        if ids.isEmpty { ids = journeyFiles(in: base).map { $0.deletingPathExtension().lastPathComponent } }
        var journeys: [Journey] = []
        for id in ids {
            let url = base.appendingPathComponent("journeys").appendingPathComponent("\(id).json")
            if let j = loadJourney(url: url, fallbackId: id) { journeys.append(j) }
        }
        return BarqContent(index: index, journeys: journeys, baseURL: base)
    }

    static func loadJourney(url: URL, fallbackId: String) -> Journey? {
        guard let data = try? Data(contentsOf: url), let json = try? JSON.parse(data) else { return nil }
        return Journey(json: json, fallbackId: fallbackId)
    }

    /// Every `*.json` file in `content/journeys` (sorted by name).
    static func journeyFiles(in base: URL) -> [URL] {
        let dir = base.appendingPathComponent("journeys")
        let files = (try? FileManager.default.contentsOfDirectory(at: dir, includingPropertiesForKeys: nil)) ?? []
        return files.filter { $0.pathExtension.lowercased() == "json" }
            .sorted { $0.lastPathComponent < $1.lastPathComponent }
    }
}
