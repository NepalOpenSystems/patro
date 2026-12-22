import PatroCalendar
import SwiftUI

/// The lit part of the moon for an elongation in degrees, 0 to 360.
public struct MoonShape: Shape {
    static let radius = 21.0

    public var elongation: Double

    public init(elongation: Double) { self.elongation = elongation }

    public func path(in rect: CGRect) -> Path {
        Path(moon: elongation, radius: min(rect.width, rect.height) / 2)
            .offsetBy(dx: rect.midX, dy: rect.midY)
    }
}

extension Path {
    init(moon elongation: Double, radius r: Double) {
        self.init()
        let c = cos(elongation * .pi / 180)
        let waxing = elongation < 180
        move(to: CGPoint(x: 0, y: -r))
        halfEllipse(side: waxing ? r : -r, from: -r)
        halfEllipse(side: abs(c) * r * ((c > 0) == waxing ? 1 : -1), from: r)
        closeSubpath()
    }

    /// Half an ellipse from (0, `y`) to (0, -`y`), passing through (`side`, 0).
    private mutating func halfEllipse(side: Double, from y: Double) {
        let k = 0.5522847498
        addCurve(
            to: CGPoint(x: side, y: 0), control1: CGPoint(x: side * k, y: y), control2: CGPoint(x: side, y: y * k))
        addCurve(
            to: CGPoint(x: 0, y: -y), control1: CGPoint(x: side, y: -y * k), control2: CGPoint(x: side * k, y: -y))
    }
}

/// A small moon showing its phase on a dark disc.
public struct MoonIcon: View {
    let elongation: Double
    let dark: Color
    let lit: Color

    public init(elongation: Double, dark: Color, lit: Color) {
        self.elongation = elongation
        self.dark = dark
        self.lit = lit
    }

    public var body: some View {
        ZStack {
            Circle().fill(dark)
            MoonShape(elongation: elongation).fill(lit)
        }
        .accessibilityHidden(true)
    }
}

/// The moon's face, 44 units across, drawn around the middle of the context.
public enum MoonFace {
    private static let craters: Path = {
        var path = Path()
        let spots = [
            (-6, -7, 4.6), (4.5, -9.5, 2.6), (6.5, 2.5, 5.2), (-5, 7.5, 3.4), (-12.5, 1.5, 2), (4, 13, 2),
        ]
        for (x, y, r) in spots { path.addEllipse(in: CGRect(x: x - r, y: y - r, width: 2 * r, height: 2 * r)) }
        return path
    }()

    /// Only the lit part is drawn; the rest of the moon is plain sky. Angles in degrees.
    public static func draw(
        in context: GraphicsContext, elongation: Double, face: Double = 0, tilt: Double = 0, lit: Color, spots: Color
    ) {
        var context = context
        context.rotate(by: .degrees(face))
        context.clip(to: Path(moon: min(max(elongation, 0.5), 359.5), radius: MoonShape.radius))
        context.rotate(by: .degrees(tilt - face))
        context.fill(Path(ellipseIn: CGRect(x: -22, y: -22, width: 44, height: 44)), with: .color(lit))
        context.fill(craters, with: .color(spots))
    }
}
