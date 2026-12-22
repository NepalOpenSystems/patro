import Foundation
import PatroCalendar
import SwiftUI

/// The scenery of a drawn theme. The shapes are made once; their colours follow the time of day.
struct ThemeScenery: Sendable {
    enum Part: Hashable {
        case far, middle, snow, shade, mirror, ripples
        case leaves
        case petals(Int)
        case hull, trim, rower, skin, hat, oar
        case walls, roof, beam, windows
        case marigolds(Int)
        case glow, lamps, flames
        case weave
        case stitches(Int)
    }

    struct Layer {
        let part: Part
        let color: RGB
        var opacity = 1.0
    }

    private var paths: [Part: Path] = [:]
    private let reach: ClosedRange<Double>

    /// Only what a normal crop shows. Wide crops also need what stands left and right of it.
    static func of(_ theme: DrawnTheme, wide: Bool) -> ThemeScenery {
        switch theme {
        case .himal, .lali: wide ? laliWide : lali
        case .phewa: wide ? phewaWide : phewa
        case .saya: wide ? sayaWide : saya
        case .dhaka: wide ? dhakaWide : dhaka
        }
    }

    private static let near = -10.0...400.0
    private static let everything = -400.0...790.0
    private static let lali = ThemeScenery(near) { $0.growLaliguras() }
    private static let laliWide = ThemeScenery(everything) { $0.growLaliguras() }
    private static let phewa = ThemeScenery(near) { $0.fillLake() }
    private static let phewaWide = ThemeScenery(everything) { $0.fillLake() }
    private static let saya = ThemeScenery(near) { $0.lightLamps() }
    private static let sayaWide = ThemeScenery(everything) { $0.lightLamps() }
    private static let dhaka = ThemeScenery(near) { $0.weave() }
    private static let dhakaWide = ThemeScenery(everything) { $0.weave() }

    private init(_ reach: ClosedRange<Double>, draw: (inout ThemeScenery) -> Void) {
        self.reach = reach
        draw(&self)
    }

    subscript(part: Part) -> Path { paths[part] ?? Path() }

    // MARK: Colours

    static func layers(_ theme: DrawnTheme, _ sky: SkyColors) -> (back: [Layer], front: [Layer]) {
        let night = sky.stars
        // Everything sinks towards the colour of the land as it gets dark.
        func dim(_ color: UInt32, _ amount: Double = 0.1) -> RGB { RGB(color).mix(sky.land, amount + 0.5 * night) }
        let far = sky.land.mix(sky.low, 0.55)
        let middle = sky.land.mix(sky.low, 0.28)
        let snow = sky.low.mix(night > 0.5 ? RGB(0x8C97C4) : .white, 0.55)
        switch theme {
        case .himal: return ([], [])
        case .lali:
            return (
                [
                    Layer(part: .snow, color: snow),
                    Layer(part: .far, color: far.mix(RGB(0x5E9A7A), 0.3)),
                    Layer(part: .middle, color: middle.mix(RGB(0x2F7A5A), 0.4)),
                ],
                [
                    Layer(part: .leaves, color: dim(0x174A38)), Layer(part: .petals(0), color: dim(0xE0315F)),
                    Layer(part: .petals(1), color: dim(0xF2688C)), Layer(part: .petals(2), color: dim(0xFFA9BC)),
                ]
            )
        case .phewa:
            return (
                [
                    Layer(part: .far, color: far), Layer(part: .snow, color: snow),
                    Layer(part: .shade, color: sky.low.mix(sky.top, 0.42), opacity: 0.6),
                    Layer(part: .middle, color: middle),
                ],
                [
                    Layer(part: .mirror, color: snow, opacity: 0.16),
                    Layer(part: .ripples, color: .white, opacity: 0.2),
                    Layer(part: .oar, color: dim(0x5B3418)), Layer(part: .rower, color: dim(0xF4F1E6)),
                    Layer(part: .skin, color: dim(0xB9794F)), Layer(part: .hat, color: dim(0xC4203A)),
                    Layer(part: .hull, color: dim(0xC9702B)), Layer(part: .trim, color: dim(0xFFC857)),
                ]
            )
        case .saya:
            return (
                [Layer(part: .far, color: far), Layer(part: .middle, color: middle)],
                [
                    Layer(part: .walls, color: dim(0xC4532A)), Layer(part: .roof, color: dim(0x4A1D12)),
                    Layer(part: .beam, color: dim(0x7A2E16)),
                    Layer(part: .windows, color: RGB(0xFFE08A).mix(RGB(0xFFD25E), night)),
                    Layer(part: .leaves, color: dim(0x3E5A24)), Layer(part: .marigolds(0), color: dim(0xF58A07, 0)),
                    Layer(part: .marigolds(1), color: dim(0xFFC21A, 0)),
                    Layer(part: .marigolds(2), color: dim(0xE2620A, 0)),
                    Layer(part: .glow, color: RGB(0xFFD25E), opacity: 0.14 + 0.2 * night),
                    Layer(part: .lamps, color: dim(0xD9763C)), Layer(part: .flames, color: RGB(0xFFE27A)),
                ]
            )
        case .dhaka:
            let threads: [UInt32] = [0x7A3FB0, 0xFFC542, 0xE4405A, 0xFFFFFF, 0x2A1458]
            return (
                [Layer(part: .weave, color: sky.land.mix(sky.low, 0.5), opacity: 0.75)],
                threads.enumerated().map { Layer(part: .stitches($0.offset), color: dim($0.element)) }
            )
        }
    }

    // MARK: Drawing

    /// The picture repeats on both sides of the middle.
    private static let tiles = [-390.0, 0, 390]

    /// The same scattering every time.
    private struct Scatter {
        private var seed = 17
        mutating func next() -> Double {
            seed = seed * 16807 % 2_147_483_647
            return Double(seed) / 2_147_483_647
        }
    }

    private mutating func add(_ part: Part, from: Double, to: Double, _ draw: (inout Path) -> Void) {
        guard to >= reach.lowerBound, from <= reach.upperBound else { return }
        draw(&paths[part, default: Path()])
    }

    private mutating func dot(_ part: Part, _ x: Double, _ y: Double, _ r: Double) {
        add(part, from: x - r, to: x + r) {
            $0.addEllipse(in: CGRect(x: x - r, y: y - r, width: 2 * r, height: 2 * r))
        }
    }

    private mutating func box(_ part: Part, _ x: Double, _ y: Double, _ width: Double, _ height: Double) {
        add(part, from: x, to: x + width) { $0.addRect(CGRect(x: x, y: y, width: width, height: height)) }
    }

    private mutating func shape(_ part: Part, _ svg: String, dx: Double = 0) {
        let path = Path(svg: svg).offsetBy(dx: dx, dy: 0)
        add(part, from: path.boundingRect.minX, to: path.boundingRect.maxX) { $0.addPath(path) }
    }

    private mutating func hills(_ part: Part, base: Double, height: Double, width: Double, phase: Double) {
        add(part, from: -400, to: 790) { path in
            path.move(to: CGPoint(x: -400, y: 324))
            for x in stride(from: -400.0, through: 790, by: 10) {
                let wave = sin(x / width + phase) + 0.5 * sin(x / width * 2.3 + phase * 3)
                path.addLine(to: CGPoint(x: x, y: base - height * wave))
            }
            path.addLine(to: CGPoint(x: 790, y: 324))
            path.closeSubpath()
        }
    }

    private mutating func growLaliguras() {
        var scatter = Scatter()
        hills(.far, base: 296, height: 8, width: 62, phase: 1)
        hills(.middle, base: 308, height: 7, width: 48, phase: 2.4)
        for tile in Self.tiles {
            shape(
                .snow,
                "M-10 324V292l30-16 22 10 34-30 26 22 18-8 40 26 44-10 38-20 24 10 30-28 34 24 22-10 48 32V324z",
                dx: tile)
            for (edge, side) in [(-6.0, 1.0), (396, -1)] {
                for i in 0..<9 {
                    let k = Double(i)
                    dot(
                        .leaves, tile + edge + side * k * 11, 318 - (9 - k) * 5.2 * (0.8 + scatter.next() * 0.3),
                        17 - k)
                }
                box(.leaves, side > 0 ? tile - 10 : tile + 300, 312, 100, 14)
                for i in 0..<17 {
                    let u = pow(scatter.next(), 1.25) * 92
                    let y = 321 - scatter.next() * (60 - u * 0.5)
                    bloom(tile + edge + side * u, y, 9.5 - u * 0.045, i)
                }
            }
        }
        for i in 0..<30 {
            let x = -400 + Double(i) * 41 + scatter.next() * 20
            dot(.leaves, x, 322, 5 + scatter.next() * 5)
        }
    }

    private mutating func bloom(_ x: Double, _ y: Double, _ r: Double, _ n: Int) {
        for i in 0..<6 {
            let a = Double(i) * 1.047 + Double(n)
            dot(.petals(n % 3), x + cos(a) * r * 0.62, y + sin(a) * r * 0.62, r * 0.5)
        }
        dot(.petals((n + 1) % 3), x, y, r * 0.42)
    }

    private mutating func fillLake() {
        var scatter = Scatter()
        hills(.far, base: 290, height: 9, width: 70, phase: 0.6)
        for tile in Self.tiles {
            shape(
                .snow,
                """
                M190 324L224 290 238 296 262 262 271 265 289 231 297 246 306 227 318 250 327 253 352 292 368 288 \
                402 324z
                """, dx: tile)
            shape(
                .shade, "M306 227L318 250 327 253 352 292 368 288 402 324H338L322 297 329 282 311 262z", dx: tile)
            shape(.mirror, "M196 322l109 58 95-58z", dx: tile)
        }
        hills(.middle, base: 311, height: 6, width: 56, phase: 2)
        for _ in 0..<46 {
            let x = -400 + scatter.next() * 1190
            let y = 330 + scatter.next() * 90
            let width = 10 + scatter.next() * 34
            add(.ripples, from: x, to: x + width) {
                $0.addRoundedRect(
                    in: CGRect(x: x - 1, y: y, width: width + 2, height: 2), cornerSize: CGSize(width: 1, height: 1))
            }
        }
        shape(.hull, "M14 331c14 6 58 6 74-1-4 12-14 16-22 16H36c-10 0-18-5-22-15z")
        shape(.trim, "M14 331c14 6 58 6 74-1l-1 4c-16 6-58 6-71 1z")
        shape(.rower, "M46 333c-1-9 2-15 8-15s8 6 8 15z")
        dot(.skin, 54, 312, 5)
        shape(.hat, "M46 310c2-8 14-8 16 0z")
        shape(.oar, "M62 320l22 26-2 1.500-22-26z")
    }

    private mutating func lightLamps() {
        hills(.far, base: 292, height: 9, width: 66, phase: 0.4)
        hills(.middle, base: 308, height: 7, width: 50, phase: 2)
        for tile in Self.tiles {
            box(.walls, tile + 14, 288, 62, 36)
            shape(.roof, "M4 290l14-20h54l14 20z", dx: tile)
            box(.beam, tile + 14, 290, 62, 3)
            for x in [22.0, 41, 60] { box(.windows, tile + x, 299, 9, 12) }
            for swag in 0..<3 {
                for i in 0...6 {
                    let x = tile + 14 + Double(swag) * 20.7 + Double(i) * 3.45
                    dot(.marigolds(i % 2), x, 293 + sin(Double(i) / 6 * .pi) * 5, 2.1)
                }
            }
            for i in 0..<11 { dot(.leaves, tile + 306 + Double(i) * 9.5, 320 - sin(Double(i) / 10 * 3) * 12, 9) }
            let flowers: [(Double, Double, Double, Int)] = [
                (318, 306, 12, 0), (343, 292, 15, 1), (370, 302, 14, 2), (331, 317, 10, 1), (356, 316, 11, 0),
                (386, 317, 11, 1),
            ]
            for (x, y, r, n) in flowers { marigold(tile + x, y, r, n) }
        }
        for x in stride(from: -386.0, to: 790, by: 44) {
            // The lamps leave room for the house and the flowers.
            let u = (x + 390).truncatingRemainder(dividingBy: 390)
            if u > 86, u < 292 { continue }
            shape(.lamps, "M-8 338h16c-1 6-4 8-8 8s-7-2-8-8z", dx: x)
            dot(.glow, x, 331, 10)
            shape(.flames, "M0 324c4 5 4 8 3 10a3.300 3.300 0 0 1-6 0c-1-2-1-5 3-10z", dx: x)
        }
    }

    private mutating func marigold(_ x: Double, _ y: Double, _ r: Double, _ n: Int) {
        for ring in 0..<3 {
            let radius = r * (1 - Double(ring) * 0.3)
            let count = 11 - ring * 3
            let part = Part.marigolds((ring + n) % 3)
            for i in 0..<count {
                let a = Double(i) / Double(count) * 2 * .pi + Double(ring)
                dot(part, x + cos(a) * radius * 0.72, y + sin(a) * radius * 0.72, radius * 0.3)
            }
            dot(part, x, y, radius * 0.72)
        }
    }

    private mutating func weave() {
        let cell = 6.5
        func height(_ x: Double) -> Double {
            let u = (x + 780).truncatingRemainder(dividingBy: 390)
            func gable(_ centre: Double, _ width: Double, _ height: Double) -> Double {
                height * (1 - abs(u - centre) / width)
            }
            return max(3, gable(38, 74, 10), gable(338, 88, 12), gable(196, 90, 5), gable(428, 74, 10))
        }
        for i in -62..<122 {
            let x = Double(i) * cell
            let behind = (3 + 3 * sin(x / 47) + 2 * sin(x / 19 + 1)).rounded() + 4
            box(.weave, x, 322 - behind * cell, cell + 0.2, behind * cell + 2)
            let rows = Int(height(x).rounded())
            for j in 0..<rows {
                let a = abs((i % 10 + 10) % 10 - 5) + abs(j % 10 - 4)
                let thread = j == rows - 1 ? 4 : a == 0 || a == 5 ? 1 : a == 1 || a == 4 ? 2 : a == 3 ? 3 : 0
                box(.stitches(thread), x, 322 - Double(j + 1) * cell, cell + 0.2, cell + 0.2)
            }
            box(.stitches(i % 2 == 0 ? 2 : 1), x, 324, cell, 3)
        }
    }
}
