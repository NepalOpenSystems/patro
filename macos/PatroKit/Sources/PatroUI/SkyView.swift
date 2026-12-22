import PatroCalendar
import SwiftUI

/// The sky over a place. Set `onScrub` to let a drag move the sun through the day.
public struct SkyView: View {
    private struct Moment: Equatable {
        let serial: Int
        let place: Place
    }

    let serial: Int
    let minute: Double
    let now: Double?
    let place: Place
    let theme: SkyTheme
    let language: Language
    let style: SkyStyle
    let showsTithi: Bool
    let isLive: Bool
    let onScrub: ((Double) -> Void)?

    @Environment(\.typeface) private var typeface
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var oldLook: SkyLook?
    @State private var arrival = 1.0
    @State private var bounce = MoonBounce()
    @State private var showsTip = false

    public init(
        serial: Int, minute: Double, now: Double? = nil, place: Place, theme: SkyTheme = .himal,
        language: Language, style: SkyStyle, showsTithi: Bool = true, isLive: Bool = false,
        onScrub: ((Double) -> Void)? = nil
    ) {
        self.serial = serial
        self.minute = minute
        self.now = now
        self.place = place
        self.theme = theme
        self.language = language
        self.style = style
        self.showsTithi = showsTithi
        self.isLive = isLive
        self.onScrub = onScrub
    }

    public var body: some View {
        let day = SkyDay(serial: serial, place: place)
        let look = SkyLook(theme: theme, skyline: place.skyline)
        let moon = day.moon(minute, over: look.scene, style: style)
        let picture = SkyPicture(
            minute: minute, moon: moon, arrival: arrival, day: day, now: now,
            look: look,
            oldLook: oldLook ?? look, language: language, typeface: typeface, style: style,
            isLive: isLive, bounce: bounce)
        if isLive {
            picture
                .animation(
                    reduceMotion ? nil : .timingCurve(0.22, 0.8, 0.36, 1, duration: 0.75),
                    value: Moment(serial: serial, place: place)
                )
                .overlay { if onScrub != nil { controls(day, moon) } }
                .onChange(of: look) { old, new in
                    // A picture being moved about follows the hand at once.
                    guard !reduceMotion, old.theme.theme.id != new.theme.theme.id || old.skyline != new.skyline else {
                        oldLook = nil
                        return
                    }
                    oldLook = old
                    arrival = 0
                    withAnimation(.easeOut(duration: 0.7)) { arrival = 1 }
                }
                .onChange(of: moon.isSeen, initial: true) { _, seen in if seen { jump(pop: true) } }
                .onChange(of: Moment(serial: serial, place: place)) { if moon.isSeen { jump(pop: false) } }
        } else {
            picture
        }
    }

    private func jump(pop: Bool) {
        guard !reduceMotion else { return }
        bounce = MoonBounce(count: bounce.count + 1, isPop: pop)
    }

    private func controls(_ day: SkyDay, _ moon: MoonPose) -> some View {
        GeometryReader { proxy in
            let frame = SkyFrame(size: proxy.size, crop: style.crop)
            Color.clear
                .contentShape(.rect)
                .gesture(
                    DragGesture(minimumDistance: 0).onChanged { drag in
                        let x = (drag.location.x - frame.origin.x) / frame.scale
                        onScrub?(min(max((x / Scenery.width * 1440).rounded(), 0), 1439))
                    }
                )
                .frame(height: proxy.size.height * 0.56)
                .frame(maxHeight: .infinity, alignment: .bottom)
                .accessibilityElement()
                .accessibilityLabel(language == .nepali ? "दिनको समय सार्नुहोस्" : "Move through the day")
                .accessibilityValue(Names.clock(minute, language))
                .accessibilityAdjustableAction { direction in
                    let step = direction == .increment ? 15.0 : -15
                    onScrub?(min(max(minute + step, 0), 1439))
                }
            if moon.y < 262, moon.opacity > 0.3 {
                let at = frame.point(CGPoint(x: moon.x, y: moon.y))
                let text = tip(day, moon)
                Button {
                    jump(pop: false)
                    showsTip = true
                } label: {
                    Circle().fill(.clear).contentShape(.circle)
                }
                .buttonStyle(.plain)
                .frame(width: 56, height: 56)
                .accessibilityLabel(text)
                .position(at)
                if showsTip {
                    Text(text)
                        .type(15, .semibold, line: 28)
                        .foregroundStyle(Color(hex: 0x16213E))
                        .padding(.horizontal, 13)
                        .background(.white, in: .capsule)
                        .fixedSize()
                        .position(x: min(max(at.x, 90), proxy.size.width - 90), y: at.y + 44)
                        .allowsHitTesting(false)
                        .transition(.opacity.combined(with: .scale(0.9)))
                        .task(id: bounce) {
                            try? await Task.sleep(for: .seconds(2.6))
                            if !Task.isCancelled { showsTip = false }
                        }
                }
            }
        }
        .animation(.easeOut(duration: 0.22), value: showsTip)
    }

    private func tip(_ day: SkyDay, _ moon: MoonPose) -> String {
        let nepali = language == .nepali
        let percent = Int((moon.lit * 100).rounded())
        let nepalMinute = minute + 345 - Double(place.offsetMinutes(at: Double(serial) * 1440))
        let tithi = Names.tithi(Astronomy.tithiIndex(serial, minute: nepalMinute), language)
        let name = showsTithi ? tithi : nepali ? "चन्द्रमा" : "Moon"
        return name + ", " + (nepali ? Names.digits("\(percent)") + "% उज्यालो" : "\(percent)% lit")
    }
}
