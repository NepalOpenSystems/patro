import PatroCalendar
import SwiftUI

/// Which part of the picture to show, and how much of it.
public struct SkyStyle: Sendable {
    /// The part of the 390 by 430 design that fills the view. It keeps to the bottom when the shape differs.
    public var crop: CGRect
    public var showsPath = true
    public var showsLabels = true
    public var showsPill = true
    /// Widgets: only the day's path, without the night line and the sun's ring at night.
    public var isQuiet = false
    /// Widgets: a plain sky behind text, with no moon or snow.
    public var isCalm = false
    /// The time by the sun stays under this, clear of what a view writes over the sky.
    public var pillTop = 0.0
    public var showsMoon = true
    /// Widgets: white shapes for the tinted and clear looks.
    public var isFlat = false
    /// Widgets: no town, for small sizes.
    public var isSmall = false
    /// As high as the moon climbs. A view that writes over the sky lowers it.
    public var moonTop = 127.0
    /// Widgets keep the moon clear of their text: it fades outside this left, top and right.
    public var moonZone: (left: Double, top: Double, right: Double)?

    public init(crop: CGRect) { self.crop = crop }

    public static func widget(crop: CGRect) -> SkyStyle {
        var style = SkyStyle(crop: crop)
        style.isQuiet = true
        style.showsLabels = false
        style.showsPill = false
        return style
    }

    /// Only the picture, for small samples and cards.
    public static func plain(crop: CGRect) -> SkyStyle {
        var style = widget(crop: crop)
        style.showsPath = false
        style.showsMoon = false
        return style
    }
}

/// Where the moon is drawn: position, angle from the sun (0 to 180), opacity, and its two rotations as
/// directions so that they turn the short way round.
struct MoonPose: Animatable {
    var x: Double
    var y: Double
    var elongation: Double
    var opacity: Double
    var face: CGPoint
    var tilt: CGPoint

    typealias Pair = AnimatablePair<Double, Double>

    var animatableData: AnimatablePair<AnimatablePair<Pair, Pair>, AnimatablePair<Pair, Pair>> {
        get {
            .init(.init(.init(x, y), .init(elongation, opacity)), .init(.init(face.x, face.y), .init(tilt.x, tilt.y)))
        }
        set {
            (x, y) = (newValue.first.first.first, newValue.first.first.second)
            (elongation, opacity) = (newValue.first.second.first, newValue.first.second.second)
            face = CGPoint(x: newValue.second.first.first, y: newValue.second.first.second)
            tilt = CGPoint(x: newValue.second.second.first, y: newValue.second.second.second)
        }
    }

    static func direction(_ degrees: Double) -> CGPoint {
        CGPoint(x: cos(degrees * .pi / 180), y: sin(degrees * .pi / 180))
    }

    static func degrees(_ direction: CGPoint) -> Double { atan2(direction.y, direction.x) * 180 / .pi }

    var lit: Double { (1 - cos(elongation * .pi / 180)) / 2 }
    /// High and bright enough to matter to the stars and the snow.
    var isSeen: Bool { y < 246 && opacity > 0.3 }
}

/// What only changes with the day or the place.
struct SkyDay {
    let serial: Int
    let place: Place
    let sun: SunDay

    init(serial: Int, place: Place) {
        self.serial = serial
        self.place = place
        sun = Astronomy.sun(serial, at: place)
    }

    static func x(_ minute: Double) -> Double { minute / 1440 * Scenery.width }

    /// The sun's height on the picture. Below the horizon it sinks at most 40 units.
    func y(_ minute: Double) -> Double {
        let height = 150 * sin(Astronomy.altitude(sun, minute) * .pi / 180)
        return height > 0 ? Scenery.horizon - height : Scenery.horizon + 40 * tanh(-height / 40)
    }

    func point(_ minute: Double) -> CGPoint { CGPoint(x: Self.x(minute), y: y(minute)) }

    func arc(from: Double, to: Double) -> Path {
        guard to - from >= 1 else { return Path() }
        return Path { path in
            path.move(to: point(from))
            for i in 1...40 { path.addLine(to: point(from + (to - from) * Double(i) / 40)) }
        }
    }

    /// The real moon: across for its hour angle on the sun's own scale, up for its height.
    func moon(_ minute: Double, over scene: Landscape, style: SkyStyle) -> MoonPose {
        let moon = Astronomy.moon(serial, minute: minute, at: place)
        let night = SkyColors(sun, minute: minute).stars
        let up = sin(moon.altitude * .pi / 180)
        let gap = min(moon.elongation, 360 - moon.elongation)
        let base = scene.hasMountains ? 268.0 : 288.0
        let x = Self.x(sun.noon + moon.hourAngle * 4)
        let y = up > 0 ? base - (base - style.moonTop) * pow(up, 0.7) : base - moon.altitude * 5
        var opacity = moon.lit < 0.012 || style.isCalm || !style.showsMoon ? 0 : max(night, gap > 50 ? 0.85 : 0)
        opacity *= Scenery.moonClearance(x: x, y: y, over: scene)
        if let zone = style.moonZone {
            opacity *= min(max(min(x - zone.left, y - zone.top, zone.right - x) / 10, 0), 1)
        }
        return MoonPose(
            x: x, y: y, elongation: gap, opacity: opacity, face: MoonPose.direction(moon.face),
            tilt: MoonPose.direction(moon.tilt))
    }
}
