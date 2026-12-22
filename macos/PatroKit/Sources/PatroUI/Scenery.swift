import PatroCalendar
import SwiftUI

/// The land in design coordinates: 390 wide, the horizon at 322. Each path is read once.
enum Scenery {
    static let horizon = 322.0
    static let width = 390.0
    static let mountains = Path(
        svg: """
            M-400 324V300l40-14 46-22 38 24 44-18 52-30 40 32 38-14 42 20 36-10 24-14 30-28 14 6 12-14 20 30 26 \
            10 34-34 24-22 12 9 10-7 26 38 30 8 34-26 28-20 30 32 26 8 32-24 40 26 50-20 48 24 60-26 60 30 \
            80-14V324z
            """)
    static let snowShade = Path(
        svg: """
            M66 258l20 30 26 10-30 26H40l24-34zM182 242l26 38 30 8-22 36h-60l28-40-4-18zM290 242l30 32 26 8-10 \
            42h-60l20-46z
            """)
    static let farHills = Path(
        svg: """
            M-400 324v-34c60-20 120 2 190-8s110-28 170-16 80 14 150 2 90-26 160-12 90 16 150 4 110-10 370 8v56z
            """)
    static let hill = Path(
        svg: """
            M-400 324v-14c80-18 130 6 200-6s120-16 190-2 70-18 130-14 70 18 130 8 80-22 140-8 90 12 150 0 120-8 \
            250 6v30z
            """)
    static let kathmandu = Path(
        svg: """
            M20 324v-10h52v10zM27 314v-9h38v9zM18 306l12-9h32l12 9zM33 298v-8h26v8zM25 291l11-8h20l11 8z M38 \
            284v-7h16v7zM31 278l9-7h12l9 7zM45 272v-11h2v11z M318 324v-7h58v7zM325 317c0-22 44-22 44 0zM339 \
            301v-9h16v9zM340 292l7-22 7 22zM346 271v-9h2v9z
            """)
    static let bridge = Path(
        svg: """
            M250 324C276 254 356 254 382 324h-7C351 264 281 264 257 324zM240 307h150v5H240zM246 294h9v32h-9z \
            M377 294h9v32h-9z
            """)
    static let cables = Path(
        svg: """
            M272 285v24M285 275v34M298 270v39M311 267v42M324 267v42M337 270v39M350 276v33M362 286v23
            """)
    static let shells = Path(
        svg: """
            M8 324v-9h84v9zM14 316c1-16 9-27 22-33 3 13 1 25-6 33zM32 316c2-23 14-37 31-43 3 18 0 33-10 43z M56 \
            316c2-17 10-27 23-32 3 13 1 24-6 32z
            """)
    static let gulf = Path(
        svg: """
            M24 324v-30c18 3 27 14 29 30zM22 324v-52h2.500v52zM58 324v-22h12v22zM74 324v-34h9v34z M322 \
            324v-14l4-4v-20l4-5v-19l3-5v-17l1.500-14 1.500 14v17l3 5v19l4 5v20l4 4v14z M356 324v-26h11v26zM371 \
            324v-16h12v16zM304 324v-15h11v15z
            """)
    static let city = Path(
        svg: """
            M8 324v-22h12v22zM23 324v-38h13v38zM39 324v-29l7-8 7 8v29zM56 324v-19h14v19zM73 324v-30h9v30z M312 \
            324v-20h12v20zM327 324v-36h11v36zM341 324v-48h4v-8h2v8h4v48zM355 324v-31h12v31zM370 324v-18h13v18z
            """)

    /// The top of the Kathmandu mountains, left to right.
    private static let ridge: [CGPoint] = [
        .init(x: -400, y: 300), .init(x: -360, y: 286), .init(x: -314, y: 264), .init(x: -276, y: 288),
        .init(x: -232, y: 270), .init(x: -180, y: 240), .init(x: -140, y: 272), .init(x: -102, y: 258),
        .init(x: -60, y: 278), .init(x: -24, y: 268), .init(x: 0, y: 254), .init(x: 30, y: 226),
        .init(x: 44, y: 232), .init(x: 56, y: 218), .init(x: 76, y: 248), .init(x: 102, y: 258),
        .init(x: 136, y: 224), .init(x: 160, y: 202), .init(x: 172, y: 211), .init(x: 182, y: 204),
        .init(x: 208, y: 242), .init(x: 238, y: 250), .init(x: 272, y: 224), .init(x: 300, y: 204),
        .init(x: 330, y: 236), .init(x: 356, y: 244), .init(x: 388, y: 220), .init(x: 428, y: 246),
        .init(x: 478, y: 226), .init(x: 526, y: 250), .init(x: 586, y: 224), .init(x: 646, y: 254),
        .init(x: 726, y: 240),
    ]

    private static func ridge(at x: Double) -> Double {
        guard let next = ridge.firstIndex(where: { $0.x > x }), next > 0 else { return 300 }
        let (a, b) = (ridge[next - 1], ridge[next])
        return a.y + (b.y - a.y) * (x - a.x) / (b.x - a.x)
    }

    /// 1 for a moon in the open sky, falling to 0 as it comes down to the hills, so that they never cut through it.
    static func moonClearance(x: Double, y: Double, over scene: Landscape) -> Double {
        var room = 99.0
        for d in stride(from: -20.0, through: 20, by: 4) {
            let edge = y + (MoonShape.radius * MoonShape.radius - d * d).squareRoot()
            room = min(room, (scene.hasMountains ? ridge(at: x + d) : scene.clearSky) - edge)
        }
        let k = min(max((scene.hasMountains ? room + 16 : room) / 14, 0), 1)
        return k * k * (3 - 2 * k)
    }

    /// Two numbers for each star's place and one for its size, all 0 to 1. The same sky every time.
    static let stars: [(x: Double, y: Double, r: Double)] = {
        var seed = 7
        func next() -> Double {
            seed = seed * 16807 % 2_147_483_647
            return Double(seed) / 2_147_483_647
        }
        return (0..<60).map { _ in (next(), next(), next()) }
    }()
}
