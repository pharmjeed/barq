import Foundation
import AVFoundation

// MARK: - Arabic TTS (ENGINE-SPEC §7)

@MainActor
final class Speech: NSObject, AVSpeechSynthesizerDelegate {
    private let synthesizer = AVSpeechSynthesizer()
    private var completions: [ObjectIdentifier: () -> Void] = [:]
    var enabled: Bool = true

    override init() {
        super.init()
        synthesizer.delegate = self
    }

    private lazy var voice: AVSpeechSynthesisVoice? = {
        if let v = AVSpeechSynthesisVoice(language: "ar-SA") { return v }
        return AVSpeechSynthesisVoice.speechVoices().first { $0.language.hasPrefix("ar") }
    }()

    var hasArabicVoice: Bool { voice != nil }

    /// Speaks a line (stops the previous one). `then` runs when it finishes (or at once if voice is off).
    func speak(_ text: String?, then completion: (() -> Void)? = nil) {
        guard let text = text?.trimmingCharacters(in: .whitespacesAndNewlines), !text.isEmpty,
              enabled, let voice = voice else {
            completion?()
            return
        }
        stop()
        let utterance = AVSpeechUtterance(string: text)
        utterance.voice = voice
        utterance.rate = AVSpeechUtteranceDefaultSpeechRate * 0.9
        utterance.pitchMultiplier = 1.05
        utterance.preUtteranceDelay = 0.05
        if let completion = completion {
            completions[ObjectIdentifier(utterance)] = completion
        }
        synthesizer.speak(utterance)
    }

    func stop() {
        if synthesizer.isSpeaking {
            synthesizer.stopSpeaking(at: .immediate)
        }
        completions.removeAll()
    }

    private func finished(_ id: ObjectIdentifier) {
        if let c = completions.removeValue(forKey: id) { c() }
    }

    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didFinish utterance: AVSpeechUtterance) {
        let id = ObjectIdentifier(utterance)
        Task { @MainActor [weak self] in
            self?.finished(id)
        }
    }

    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didCancel utterance: AVSpeechUtterance) {
        let id = ObjectIdentifier(utterance)
        Task { @MainActor [weak self] in
            self?.dropCompletion(id)
        }
    }

    private func dropCompletion(_ id: ObjectIdentifier) {
        completions.removeValue(forKey: id)
    }
}

// MARK: - Generated sine tones (no audio files)

enum UISound {
    case tap, pick, place, wobble, success, step, spark, fragment, hint, run
}

@MainActor
final class Tones {
    var enabled: Bool = true
    private var players: [AVAudioPlayer] = []
    private static let sampleRate = 22050

    /// UI sounds (mutable through the «sounds» setting).
    func play(_ sound: UISound) {
        guard enabled else { return }
        playBeeps(Tones.beeps(for: sound), force: true)
    }

    /// Plays content beeps. Content sounds are part of the task (listening games), so they ignore `enabled`
    /// unless `force` is false.
    func playBeeps(_ beeps: [Beep], force: Bool = true) {
        guard force || enabled, !beeps.isEmpty else { return }
        let data = Tones.wav(beeps)
        players.removeAll { !$0.isPlaying }
        guard let player = try? AVAudioPlayer(data: data) else { return }
        player.volume = 1.0
        player.prepareToPlay()
        player.play()
        players.append(player)
    }

    func stopAll() {
        for p in players { p.stop() }
        players.removeAll()
    }

    static func beeps(for sound: UISound) -> [Beep] {
        func b(_ f: Double, _ ms: Double, _ v: Double) -> Beep { Beep(frequency: f, milliseconds: ms, volume: v) }
        func rest(_ ms: Double) -> Beep { Beep(frequency: 0, milliseconds: ms, volume: 0, isRest: true) }
        switch sound {
        case .tap: return [b(660, 50, 0.25)]
        case .pick: return [b(740, 60, 0.3)]
        case .place: return [b(523, 60, 0.3), b(784, 70, 0.3)]
        case .wobble: return [b(330, 90, 0.25), b(294, 110, 0.2)]
        case .step: return [b(587, 50, 0.22)]
        case .run: return [b(440, 60, 0.25), b(554, 60, 0.25)]
        case .hint: return [b(880, 70, 0.22), rest(40), b(988, 90, 0.22)]
        case .success: return [b(523, 110, 0.35), b(659, 110, 0.35), b(784, 180, 0.35)]
        case .spark: return [b(784, 90, 0.35), b(988, 90, 0.35), b(1175, 90, 0.35), b(1568, 220, 0.3)]
        case .fragment: return [b(392, 140, 0.35), b(523, 140, 0.35), b(659, 140, 0.35), b(784, 320, 0.35)]
        }
    }

    /// 16-bit mono PCM WAV with short fades (no clicks).
    static func wav(_ beeps: [Beep]) -> Data {
        var samples: [Int16] = []
        let sr = Double(sampleRate)
        for beep in beeps {
            let count = max(0, Int(sr * beep.milliseconds / 1000.0))
            if beep.isRest || beep.frequency <= 0 {
                samples.append(contentsOf: [Int16](repeating: 0, count: count))
                continue
            }
            let fade = min(Double(count) / 2.0, sr * 0.008)
            let amp = 32767.0 * min(1.0, max(0.0, beep.volume)) * 0.9
            for i in 0..<count {
                var env = 1.0
                let di = Double(i)
                if fade > 0 {
                    if di < fade { env = di / fade }
                    let tail = Double(count - 1 - i)
                    if tail < fade { env = min(env, tail / fade) }
                }
                let v = sin(2.0 * Double.pi * beep.frequency * di / sr) * amp * env
                samples.append(Int16(max(-32767.0, min(32767.0, v))))
            }
        }
        if samples.isEmpty { samples = [0] }
        var data = Data()
        let dataBytes = UInt32(samples.count * 2)
        func append32(_ v: UInt32) { var x = v.littleEndian; withUnsafeBytes(of: &x) { data.append(contentsOf: $0) } }
        func append16(_ v: UInt16) { var x = v.littleEndian; withUnsafeBytes(of: &x) { data.append(contentsOf: $0) } }
        data.append(contentsOf: Array("RIFF".utf8))
        append32(36 + dataBytes)
        data.append(contentsOf: Array("WAVE".utf8))
        data.append(contentsOf: Array("fmt ".utf8))
        append32(16)
        append16(1)                      // PCM
        append16(1)                      // mono
        append32(UInt32(sampleRate))
        append32(UInt32(sampleRate * 2)) // byte rate
        append16(2)                      // block align
        append16(16)                     // bits per sample
        data.append(contentsOf: Array("data".utf8))
        append32(dataBytes)
        for s in samples { append16(UInt16(bitPattern: s)) }
        return data
    }

    static func configureSession() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .default, options: [.mixWithOthers])
        try? session.setActive(true)
    }
}
