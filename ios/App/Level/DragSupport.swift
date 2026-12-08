import SwiftUI
import Combine

/// The coordinate space of a play board (drag locations and drop frames share it).
enum PlaySpace {
    static let name = "barq.play"
    static var space: NamedCoordinateSpace { .named(name) }
}

/// Drag & drop state of one board: which source is being dragged, where, and the registered drop zones.
@MainActor
final class DragModel: ObservableObject {
    @Published var payload: String? = nil
    @Published var location: CGPoint = .zero
    @Published var hoverZone: String? = nil
    var ghost: Token? = nil
    var ghostSize: CGFloat = 56
    var frames: [String: CGRect] = [:]

    /// The smallest registered zone containing the point (inner slots win over a surrounding tray).
    func zone(at p: CGPoint) -> String? {
        var best: (String, CGFloat)? = nil
        for (id, f) in frames where f.insetBy(dx: -6, dy: -6).contains(p) {
            let area = f.width * f.height
            if best == nil || area < best!.1 { best = (id, area) }
        }
        return best?.0
    }

    func end() {
        payload = nil
        hoverZone = nil
        ghost = nil
    }
}

/// Registers a view's frame as a drop zone.
struct DropZone: ViewModifier {
    let id: String
    let drag: DragModel

    func body(content: Content) -> some View {
        content.background(
            GeometryReader { g in
                Color.clear
                    .onAppear { drag.frames[id] = g.frame(in: PlaySpace.space) }
                    .onChange(of: g.frame(in: PlaySpace.space)) { _, f in drag.frames[id] = f }
                    .onDisappear { drag.frames[id] = nil }
            }
        )
    }
}

/// Makes a view draggable (drag & drop) and tappable (tap-tap), with one gesture so both always work.
struct DragSource: ViewModifier {
    let payload: String
    let ghost: Token?
    var enabled: Bool = true
    /// False keeps the tap (tap-tap) working while a drag cannot start (e.g. an empty pan).
    var canDrag: Bool = true
    @ObservedObject var drag: DragModel
    let onTap: () -> Void
    let onDrop: (String?) -> Void

    func body(content: Content) -> some View {
        content
            .opacity(drag.payload == payload ? 0.35 : 1)
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0, coordinateSpace: PlaySpace.space)
                    .onChanged { v in
                        let d = (v.translation.width * v.translation.width + v.translation.height * v.translation.height).squareRoot()
                        if drag.payload == payload || (canDrag && d > 10 && drag.payload == nil) {
                            if drag.payload != payload {
                                drag.ghost = ghost
                                drag.payload = payload
                            }
                            drag.location = v.location
                            let z = drag.zone(at: v.location)
                            if drag.hoverZone != z { drag.hoverZone = z }
                        }
                    }
                    .onEnded { v in
                        let d = (v.translation.width * v.translation.width + v.translation.height * v.translation.height).squareRoot()
                        if drag.payload == payload {
                            let z = drag.zone(at: v.location)
                            drag.end()
                            onDrop(z)
                        } else if d <= 10 {
                            onTap()
                        }
                    },
                including: enabled ? .all : .subviews
            )
    }
}

extension View {
    func dropZone(_ id: String, _ drag: DragModel) -> some View {
        modifier(DropZone(id: id, drag: drag))
    }

    func dragSource(_ payload: String, ghost: Token?, enabled: Bool = true, canDrag: Bool = true, drag: DragModel,
                    onTap: @escaping () -> Void, onDrop: @escaping (String?) -> Void) -> some View {
        modifier(DragSource(payload: payload, ghost: ghost, enabled: enabled, canDrag: canDrag, drag: drag,
                            onTap: onTap, onDrop: onDrop))
    }
}

/// Draws the dragged token under the finger (top layer of the board).
struct DragGhostLayer: View {
    @ObservedObject var drag: DragModel

    var body: some View {
        GeometryReader { _ in
            if drag.payload != nil, let t = drag.ghost {
                TokenView(token: t, size: drag.ghostSize)
                    .scaleEffect(1.15)
                    .shadow(color: Color.black.opacity(0.25), radius: 6, y: 4)
                    .position(drag.location)
            }
        }
        .allowsHitTesting(false)
    }
}

/// A board wrapper: unmirrored geometry (§2), its own coordinate space and the drag ghost on top.
struct PlayBoard<Inner: View>: View {
    @ObservedObject var drag: DragModel
    @ViewBuilder var content: () -> Inner

    var body: some View {
        ZStack {
            content()
            DragGhostLayer(drag: drag)
        }
        .coordinateSpace(PlaySpace.space)
        .environment(\.layoutDirection, .leftToRight)
    }
}

/// Visual state of a drop target.
struct SlotFrame: View {
    var color: Color = Color.white
    var highlighted: Bool = false
    var mismatch: Bool = false
    var dashed: Bool = true
    var cornerRadius: CGFloat = 14

    var body: some View {
        RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
            .fill(color.opacity(0.35))
            .overlay(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .stroke(mismatch ? Theme.mismatch : (highlighted ? Theme.goldDeep : Theme.ink.opacity(0.35)),
                            style: StrokeStyle(lineWidth: mismatch || highlighted ? 4 : 2,
                                               dash: (dashed || mismatch) ? [7, 5] : []))
            )
    }
}
