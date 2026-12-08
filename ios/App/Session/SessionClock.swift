import Foundation

/// Per-profile daily foreground play time (ENGINE-SPEC §6 «Session limit»). Pure logic; AppModel feeds it seconds.
struct SessionClock {
    enum Event: Equatable { case idle, warning, limit }

    /// Minutes a parent added today, keyed by "profileId|day".
    private(set) var extraMinutes: [String: Double] = [:]
    private var warned: Set<String> = []

    static let warningLead: Double = 2

    static func dayKey(_ date: Date = Date()) -> String {
        let f = DateFormatter()
        f.calendar = Calendar(identifier: .gregorian)
        f.locale = Locale(identifier: "en_US_POSIX")
        f.timeZone = TimeZone.current
        f.dateFormat = "yyyy-MM-dd"
        return f.string(from: date)
    }

    private func key(_ profileId: String, _ day: String) -> String { profileId + "|" + day }

    func limit(profileId: String, day: String, baseMinutes: Int) -> Double {
        Double(baseMinutes) + (extraMinutes[key(profileId, day)] ?? 0)
    }

    mutating func extend(profileId: String, day: String, minutes: Double) {
        extraMinutes[key(profileId, day), default: 0] += minutes
        warned.remove(key(profileId, day))
    }

    /// Decides what happens with `usedMinutes` of play today.
    mutating func evaluate(profileId: String, day: String, usedMinutes: Double, baseMinutes: Int) -> Event {
        let lim = limit(profileId: profileId, day: day, baseMinutes: baseMinutes)
        if usedMinutes >= lim { return .limit }
        let k = key(profileId, day)
        if usedMinutes >= lim - SessionClock.warningLead && !warned.contains(k) {
            warned.insert(k)
            return .warning
        }
        return .idle
    }
}
