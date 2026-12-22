import PatroCalendar
import SwiftUI

/// Counts the moon's jumps. It pops when it comes out, and bobs when the day changes or it is tapped.
struct MoonBounce: Equatable {
    var count = 0
    var isPop = true
}

private struct BounceFrame {
    var width = 1.0
    var height = 1.0
    /// 0 to 1 over the sparks' flight.
    var flight = 1.0
}

struct MoonView: View {
    let moon: MoonPose
    let colors: SkyColors
    let isFlat: Bool
    let isLive: Bool
    let bounce: MoonBounce

    var body: some View {
        if isLive {
            KeyframeAnimator(initialValue: BounceFrame(), trigger: bounce) { frame in
                picture(frame)
            } keyframes: { _ in
                let pop = bounce.isPop
                KeyframeTrack(\.width) {
                    MoveKeyframe(pop ? 0.2 : 1)
                    CubicKeyframe(pop ? 1.24 : 1.2, duration: pop ? 0.45 : 0.225)
                    CubicKeyframe(pop ? 0.92 : 0.94, duration: 0.2)
                    CubicKeyframe(1.035, duration: 0.15)
                    CubicKeyframe(1, duration: 0.12)
                }
                KeyframeTrack(\.height) {
                    MoveKeyframe(pop ? 0.2 : 1)
                    CubicKeyframe(pop ? 1.24 : 1.12, duration: pop ? 0.45 : 0.225)
                    CubicKeyframe(pop ? 0.92 : 0.98, duration: 0.2)
                    CubicKeyframe(1.035, duration: 0.15)
                    CubicKeyframe(1, duration: 0.12)
                }
                KeyframeTrack(\.flight) {
                    MoveKeyframe(0)
                    LinearKeyframe(0, duration: 0.22)
                    LinearKeyframe(1, duration: 0.9)
                }
            }
        } else {
            picture(BounceFrame())
        }
    }

    private func picture(_ frame: BounceFrame) -> some View {
        Canvas { context, size in
            context.translateBy(x: size.width / 2, y: size.height / 2)
            if !isFlat { drawSparks(context, frame.flight) }
            context.scaleBy(x: frame.width, y: frame.height)
            let away = 1 - colors.stars
            let haze = colors.top.mix(colors.low, 0.45)
            let spots = RGB(0xEBD49C).mix(RGB(0xFFFFFF).mix(haze, 0.32), away)
            MoonFace.draw(
                in: context, elongation: min(moon.elongation, 179.9), face: MoonPose.degrees(moon.face),
                tilt: MoonPose.degrees(moon.tilt),
                lit: isFlat ? .white : Color(RGB(0xFFF3CF).mix(RGB(0xFFFFFF), away * 0.8)),
                spots: isFlat ? .clear : Color(spots))
        }
        .frame(width: 140, height: 140)
        .opacity(moon.opacity)
    }

    private static let spark = Path(
        svg: "M0-5.500 1.300-1.300 5.500 0 1.300 1.300 0 5.500-1.300 1.300-5.500 0-1.300-1.300z")

    private func drawSparks(_ context: GraphicsContext, _ flight: Double) {
        guard flight > 0, flight < 1, colors.stars > 0 else { return }
        let rising = flight < 0.35
        let t = rising ? flight / 0.35 : (flight - 0.35) / 0.65
        let k = 1 - (1 - t) * (1 - t)
        let size = rising ? k : 1 - k
        for (i, angle) in [12.0, 58, 101, 150, 204, 252, 310].enumerated() {
            var spark = context
            spark.rotate(by: .degrees(angle))
            spark.translateBy(x: 0, y: -34 - Double(i % 3) * 5)
            let scale = [1, 0.65, 0.85][i % 3]
            spark.scaleBy(x: scale, y: scale)
            spark.translateBy(x: 0, y: rising ? 12 - 16 * k : -4 - 12 * k)
            spark.scaleBy(x: size, y: size)
            spark.opacity = colors.stars * size
            spark.fill(Self.spark, with: .color(Color(hex: 0xFFE9A8)))
        }
    }
}

/// The sun's slow glow. Core Animation runs it in the window server, so the app itself does no work for it.
struct Breath: NSViewRepresentable {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    final class GlowView: NSView {
        private let glow = CAShapeLayer()

        override init(frame: NSRect) {
            super.init(frame: frame)
            wantsLayer = true
            glow.path = CGPath(ellipseIn: CGRect(x: -22, y: -22, width: 44, height: 44), transform: nil)
            glow.fillColor = CGColor(srgbRed: 1, green: 210 / 255, blue: 94 / 255, alpha: 0.28)
            layer?.addSublayer(glow)
        }

        @available(*, unavailable)
        required init?(coder: NSCoder) { fatalError("init(coder:) is not used") }

        override func layout() {
            super.layout()
            CATransaction.begin()
            CATransaction.setDisableActions(true)
            glow.position = CGPoint(x: bounds.midX, y: bounds.midY)
            CATransaction.commit()
        }

        override func hitTest(_ point: NSPoint) -> NSView? { nil }

        func breathe(_ on: Bool) {
            guard on != (glow.animation(forKey: "breathe") != nil) else { return }
            guard on else { return glow.removeAnimation(forKey: "breathe") }
            let animation = CABasicAnimation(keyPath: "transform.scale")
            animation.fromValue = 1
            animation.toValue = 1.18
            animation.duration = 2.5
            animation.autoreverses = true
            animation.repeatCount = .infinity
            animation.timingFunction = CAMediaTimingFunction(name: .easeInEaseOut)
            animation.preferredFrameRateRange = CAFrameRateRange(minimum: 15, maximum: 30, preferred: 30)
            glow.add(animation, forKey: "breathe")
        }

        override func viewDidMoveToWindow() {
            super.viewDidMoveToWindow()
            if window == nil { breathe(false) }
        }
    }

    func makeNSView(context: Context) -> GlowView { GlowView() }

    func updateNSView(_ view: GlowView, context: Context) { view.breathe(!reduceMotion) }
}
