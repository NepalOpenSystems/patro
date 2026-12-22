import PatroUI
import SwiftUI

/// A line drawing in a square box, scaled to its frame.
struct LineIcon: View {
    enum Name {
        case gear, bar, calendar, globe, info, search, check, open
    }

    private let path: Path
    private let box: Double
    private let width: Double

    init(_ svg: String, box: Double, width: Double) {
        path = Path(svg: svg)
        self.box = box
        self.width = width
    }

    init(_ name: Name, box: Double = 22, width: Double = 1.7) {
        path = Self.paths[name] ?? Path()
        self.box = box
        self.width = width
    }

    var body: some View {
        Drawing(path: path, box: box)
            .stroke(style: StrokeStyle(lineWidth: width, lineCap: .round, lineJoin: .round))
            .frame(maxWidth: box, maxHeight: box)
            .accessibilityHidden(true)
    }

    private struct Drawing: Shape {
        let path: Path
        let box: Double

        func path(in rect: CGRect) -> Path {
            let scale = min(rect.width, rect.height) / box
            return path.applying(CGAffineTransform(a: scale, b: 0, c: 0, d: scale, tx: rect.minX, ty: rect.minY))
        }
    }

    private static let paths: [Name: Path] = [
        .gear: gear,
        .bar: Path { path in
            path.addRoundedRect(in: CGRect(x: 2, y: 4, width: 18, height: 14), cornerSize: CGSize(width: 3, height: 3))
            path.addPath(Path(svg: "M2 8.5h18M13.5 6.3h3.5"))
        },
        .calendar: Path { path in
            path.addRoundedRect(in: CGRect(x: 3, y: 4, width: 16, height: 15), cornerSize: CGSize(width: 3, height: 3))
            path.addPath(Path(svg: "M3 9h16M7.5 2.5V5.5M14.5 2.5V5.5"))
        },
        .globe: Path { path in
            path.addEllipse(in: CGRect(x: 2.5, y: 2.5, width: 17, height: 17))
            path.addPath(
                Path(svg: "M2.5 11h17M11 2.5c3 2.5 4 5.5 4 8.5s-1 6-4 8.5c-3-2.5-4-5.500-4-8.500s1-6 4-8.500"))
        },
        .info: Path { path in
            path.addEllipse(in: CGRect(x: 2.5, y: 2.5, width: 17, height: 17))
            path.addPath(Path(svg: "M11 10v5M11 7h.01"))
        },
        .search: Path { path in
            path.addEllipse(in: CGRect(x: 2, y: 2, width: 10, height: 10))
            path.addPath(Path(svg: "M11 11l4 4"))
        },
        .check: Path(svg: "M3.500 9.500l3.800 3.800 7.200-8"),
        .open: Path(svg: "M5 3h8v8M13 3 3.500 12.500"),
    ]

    /// Eight rounded teeth around a hub.
    private static let gear = Path { path in
        path.addEllipse(in: CGRect(x: 8.8, y: 8.8, width: 6.4, height: 6.4))
        let outline = Path { ring in
            for tooth in 0..<8 {
                let middle = Double(tooth) * 45
                for (angle, radius) in [(-13.5, 7.9), (-10.5, 10.6), (10.5, 10.6), (13.5, 7.9)] {
                    let turn = (middle + angle) * .pi / 180
                    let point = CGPoint(x: 12 + radius * sin(turn), y: 12 - radius * cos(turn))
                    if ring.isEmpty { ring.move(to: point) } else { ring.addLine(to: point) }
                }
            }
            ring.closeSubpath()
        }
        path.addPath(outline)
    }
}
