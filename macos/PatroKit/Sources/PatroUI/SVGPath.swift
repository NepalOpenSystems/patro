import SwiftUI

extension Path {
    /// Reads the drawing commands the design uses: M, L, H, V, C, S, A and Z, in both cases.
    package init(svg: String) {
        self.init()
        var scanner = SVGScanner(svg)
        var command: UInt8 = 0
        var at = CGPoint.zero
        var start = CGPoint.zero
        // The last control point, which S mirrors.
        var control: CGPoint?
        while let next = scanner.command(after: command) {
            command = next
            let relative = command >= UInt8(ascii: "a")
            let base = relative ? at : .zero
            func point() -> CGPoint { CGPoint(x: base.x + scanner.number(), y: base.y + scanner.number()) }
            let mirrored = control.map { CGPoint(x: 2 * at.x - $0.x, y: 2 * at.y - $0.y) } ?? at
            control = nil
            switch command | 0x20 {
            case UInt8(ascii: "m"):
                at = point()
                start = at
                move(to: at)
                // More pairs after a move are lines.
                command = relative ? UInt8(ascii: "l") : UInt8(ascii: "L")
            case UInt8(ascii: "l"):
                at = point()
                addLine(to: at)
            case UInt8(ascii: "h"):
                at.x = base.x + scanner.number()
                addLine(to: at)
            case UInt8(ascii: "v"):
                at.y = base.y + scanner.number()
                addLine(to: at)
            case UInt8(ascii: "c"):
                let (a, b, end) = (point(), point(), point())
                addCurve(to: end, control1: a, control2: b)
                (at, control) = (end, b)
            case UInt8(ascii: "s"):
                let (b, end) = (point(), point())
                addCurve(to: end, control1: mirrored, control2: b)
                (at, control) = (end, b)
            case UInt8(ascii: "a"):
                let (rx, ry, turn) = (scanner.number(), scanner.number(), scanner.number())
                let (isLarge, isClockwise) = (scanner.number() != 0, scanner.number() != 0)
                let end = point()
                assert(turn == 0, "Turned arcs are not used")
                addArc(from: at, to: end, rx, ry, isLarge: isLarge, isClockwise: isClockwise)
                at = end
            case UInt8(ascii: "z"):
                closeSubpath()
                at = start
            default:
                assertionFailure("Unknown path command \(Character(Unicode.Scalar(command)))")
                return
            }
        }
    }
}

extension Path {
    /// The arc of an ellipse between two points, as SVG describes it.
    private mutating func addArc(
        from a: CGPoint, to b: CGPoint, _ rx: Double, _ ry: Double, isLarge: Bool, isClockwise: Bool
    ) {
        guard a != b, rx > 0, ry > 0 else { return addLine(to: b) }
        // On a circle of radius 1, the centre lies on the line through the middle of the two points.
        let half = CGPoint(x: (a.x - b.x) / 2 / rx, y: (a.y - b.y) / 2 / ry)
        let length = hypot(half.x, half.y)
        let grow = max(length, 1)
        let away = (max(0, grow * grow - length * length)).squareRoot() / length * (isLarge == isClockwise ? -1 : 1)
        let centre = CGPoint(
            x: (a.x + b.x) / 2 + away * half.y * rx, y: (a.y + b.y) / 2 - away * half.x * ry)
        func angle(_ p: CGPoint) -> Double { atan2((p.y - centre.y) / ry, (p.x - centre.x) / rx) }
        var sweep = angle(b) - angle(a)
        if isClockwise, sweep < 0 { sweep += 2 * .pi }
        if !isClockwise, sweep > 0 { sweep -= 2 * .pi }
        addRelativeArc(
            center: .zero, radius: 1, startAngle: .radians(angle(a)), delta: .radians(sweep),
            transform: CGAffineTransform(a: rx * grow, b: 0, c: 0, d: ry * grow, tx: centre.x, ty: centre.y))
    }
}

private struct SVGScanner {
    private let bytes: [UInt8]
    private var i = 0

    init(_ text: String) { bytes = Array(text.utf8) }

    private mutating func skipSpace() {
        while i < bytes.count, bytes[i] == UInt8(ascii: " ") || bytes[i] == UInt8(ascii: ",") { i += 1 }
    }

    /// The next command letter, or the last one again when numbers follow. Nil at the end.
    mutating func command(after last: UInt8) -> UInt8? {
        skipSpace()
        guard i < bytes.count else { return nil }
        guard bytes[i] >= UInt8(ascii: "A") else { return last | 0x20 == UInt8(ascii: "z") || last == 0 ? nil : last }
        defer { i += 1 }
        return bytes[i]
    }

    mutating func number() -> Double {
        skipSpace()
        let start = i
        var hasDot = false
        while i < bytes.count {
            let c = bytes[i]
            if c == UInt8(ascii: "."), !hasDot {
                hasDot = true
            } else if !(c == UInt8(ascii: "-") && i == start || (UInt8(ascii: "0")...UInt8(ascii: "9")).contains(c)) {
                break
            }
            i += 1
        }
        return Double(String(decoding: bytes[start..<i], as: UTF8.self)) ?? 0
    }
}
