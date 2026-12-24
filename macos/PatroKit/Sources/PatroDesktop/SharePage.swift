import AppKit
import PatroCalendar
import PatroUI
import SwiftUI

/// Sends today's page of the calendar to a friend, with the link to Patro.
struct SharePage: View {
    private static let leafWidth = 264.0
    private static let leafScale = leafWidth / Leaf.size.width
    private static let leafHeight = Leaf.size.height * leafScale
    private static let above = 26.0
    private static let below = 24.0

    let preferences: Preferences
    /// Holds the page still at this time, for pictures.
    private let fixedNow: Date?
    private let icon: NSImage

    /// Seconds into the swing, and into the tear.
    @State private var swing = 0.0
    @State private var tear: Double
    /// Where the pointer is over the leaf, from -1 to 1.
    @State private var lean = CGPoint.zero
    @State private var note: String?
    @State private var copies = 0
    @State private var sharing = Sharing()

    @Environment(\.colorScheme) private var scheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.typeface) private var typeface

    init(
        preferences: Preferences, now: Date? = nil, tear: Double = 0, note: String? = nil,
        icon: NSImage = NSApplication.shared.applicationIconImage
    ) {
        self.preferences = preferences
        fixedNow = now
        self.icon = icon
        _tear = State(initialValue: tear)
        _note = State(initialValue: note)
    }

    private var language: Language { preferences.language }
    private var palette: PagePalette { .of(scheme, preferences.themes.current) }
    private var moves: Bool { !reduceMotion && fixedNow == nil }

    static func invitation(_ language: Language) -> String {
        language(
            "म नेपाली मिति, तिथि र बिदा पात्रोमा हेर्छु। तपाईं पनि हेर्नुहोस्:",
            "I use Patro for Nepali dates, tithi and holidays. Have a look:")
    }

    /// What the share picker gets: the words with the link, and the picture if there is one.
    static func items(_ language: Language, picture: URL?) -> [Any] {
        let words = invitation(language) + " " + Links.invite.absoluteString
        return picture.map { [words, $0] } ?? [words]
    }

    var body: some View {
        VStack(spacing: 0) {
            PageTitle(title: language("साथीलाई पठाउनुहोस्", "Share with a friend"))
            ScrollView {
                TimelineView(.everyMinute) { timeline in
                    if let leaf = leaf(at: fixedNow ?? timeline.date) {
                        VStack(spacing: 0) {
                            stage(leaf)
                            words(leaf)
                        }
                    }
                }
                .padding(.bottom, 24)
            }
            .scrollBounceBehavior(.basedOnSize)
        }
        .overlay(alignment: .bottom) { toast }
        .frame(width: 390)
        .foregroundStyle(palette.ink)
        .background {
            LinearGradient(
                colors: [palette.accent.mix(with: palette.background, by: 0.84, in: .device), palette.background],
                startPoint: .top, endPoint: UnitPoint(x: 0.5, y: 0.57)
            )
            .background(palette.background)
        }
        .onAppear {
            guard moves else { return }
            withAnimation(.linear(duration: Swing.length)) { swing = Swing.length }
        }
        .task(id: copies) {
            guard copies > 0, (try? await Task.sleep(for: .seconds(2.6))) != nil else { return }
            note = nil
        }
    }

    private func leaf(at now: Date) -> Leaf? {
        let place = preferences.home
        let local = place.local(now)
        return PatroCalendar.day(local.serial).map {
            Leaf(
                theme: preferences.themes.current, place: place, minute: local.minute, day: $0, language: language,
                icon: icon)
        }
    }

    // MARK: The leaf

    /// The page hangs from its two clips, swings when it arrives, and leans after the pointer.
    private func stage(_ leaf: Leaf) -> some View {
        let words = leaf.words
        return ZStack {
            paper(leaf)
                .rotationEffect(.degrees(1.2), anchor: .top)
                .offset(x: 3, y: 5)
                .accessibilityHidden(true)
            paper(leaf)
                .modifier(Tear(time: tear))
                .accessibilityElement()
                .accessibilityAddTraits(.isImage)
                .accessibilityLabel(
                    language(
                        "आजको पाना: \(words.weekday), \(words.day) \(words.month), \(words.tithi), र पात्रोको QR कोड",
                        "Today’s page: \(words.weekday), \(words.day) \(words.month), \(words.tithi), with Patro’s QR code"
                    ))
        }
        .overlay(alignment: .top) { clips }
        .rotation3DEffect(.degrees(lean.y * -7), axis: (1, 0, 0), anchor: .top, perspective: 0.3)
        .rotation3DEffect(.degrees(lean.x * 11), axis: (0, 1, 0), anchor: .top, perspective: 0.3)
        .animation(.timingCurve(0.3, 0.9, 0.25, 1, duration: 0.5), value: lean)
        .modifier(Swing(time: moves ? swing : Swing.length))
        .padding(.top, Self.above)
        .padding(.bottom, Self.below)
        .frame(maxWidth: .infinity)
        .contentShape(.rect)
        .onContinuousHover { phase in
            guard moves, case .active(let at) = phase else {
                lean = .zero
                return
            }
            lean = CGPoint(x: at.x / 195 - 1, y: at.y / (Self.above + Self.leafHeight + Self.below) * 2 - 1)
        }
    }

    private func paper(_ leaf: Leaf) -> some View {
        leaf.scaleEffect(Self.leafScale)
            .frame(width: Self.leafWidth, height: Self.leafHeight)
            .clipShape(.rect(cornerRadius: 20))
            .background { shade }
    }

    /// Painted, since the system's own shadow can fall upwards inside a view that is turned in space.
    private var shade: some View {
        Canvas { context, size in
            let page = CGRect(origin: .zero, size: size).insetBy(dx: 40, dy: 40)
            for (blur, down, opacity) in [(14.0, 14.0, 0.26), (1, 1, 0.18)] {
                var context = context
                context.addFilter(.blur(radius: blur))
                context.fill(
                    Path(roundedRect: page.offsetBy(dx: 0, dy: down), cornerRadius: 20),
                    with: .color(Color(hex: 0x0A1024, opacity: opacity)))
            }
        }
        .padding(-40)
    }

    private var clips: some View {
        HStack(spacing: Self.leafWidth / 2 - 13) {
            ForEach(0..<2, id: \.self) { _ in
                Capsule()
                    .fill(LinearGradient(colors: [.white, Color(hex: 0xCBD8F2)], startPoint: .top, endPoint: .bottom))
                    .frame(width: 13, height: 36)
                    .shadow(color: Color(hex: 0x0A1024, opacity: 0.35), radius: 2.5, y: 2)
            }
        }
        .offset(y: -13)
        .accessibilityHidden(true)
    }

    // MARK: The words and buttons

    private func words(_ leaf: Leaf) -> some View {
        VStack(spacing: 0) {
            wrapped(language("आजको पाना साथीलाई", "Give a friend today’s page"), 24, .bold)
                .accessibilityAddTraits(.isHeader)
            wrapped(
                language(
                    "साथी छेउमै छ? उसको फोनको क्यामेराले कोड हेर्न दिनुहोस्।",
                    "Right beside you? Let them point their camera at the code."), 16
            )
            .foregroundStyle(palette.mute)
            .frame(maxWidth: 300)
            message
            Button {
                share(leaf)
            } label: {
                label("M20.5 3.5L10 14M20.5 3.5L14 20.5L10 14L3.5 10z", language("पठाउनुहोस्", "Share"), .bold)
                    .foregroundStyle(.white)
                    .background(palette.accent, in: .rect(cornerRadius: 18))
            }
            .buttonStyle(PagePressStyle())
            .keyboardShortcut(.defaultAction)
            .background { Anchor(sharing: sharing) }
            Button(action: copy) {
                label(
                    "M9.5 13.5l3-3M10 8l1.5-1.5A3.2 3.2 0 0 1 16 11l-1.5 1.5M12 16l-1.5 1.5A3.2 3.2 0 0 1 6 13l1.5-1.5",
                    language("लिङ्क कपी गर्नुहोस्", "Copy link"), .semibold
                )
                .background(palette.bar, in: .rect(cornerRadius: 18))
            }
            .buttonStyle(PagePressStyle())
            .padding(.top, 10)
            wrapped(
                language(
                    "अहिले लिङ्कले GitHub मा रहेको पात्रोको पाना खोल्छ। एप स्टोरमा आउन बाँकी छ।",
                    "For now the link opens Patro’s page on GitHub. The app is not in any store yet."), 14
            )
            .foregroundStyle(palette.mute)
            .frame(maxWidth: 300)
            .padding(.top, 14)
        }
        .padding(.horizontal, 24)
    }

    /// The invitation as the friend will read it.
    private var message: some View {
        let link = Links.invite.absoluteString.replacingOccurrences(of: "https://", with: "")
        let address = Text(verbatim: link).font(typeface.font(16, .semibold)).foregroundStyle(palette.link)
        return Text("\(Self.invitation(language))\n\(address)")
            .font(typeface.font(16))
            .lineHeight(.exact(points: 22))
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .background(
                palette.bar,
                in: UnevenRoundedRectangle(
                    cornerRadii: .init(topLeading: 20, bottomLeading: 20, bottomTrailing: 6, topTrailing: 20))
            )
            .padding(.top, 16)
            .padding(.bottom, 14)
    }

    private func wrapped(_ text: String, _ size: Double, _ weight: Typeface.Weight = .regular) -> some View {
        Text(text)
            .font(typeface.font(size, weight))
            .lineHeight(.exact(points: (size * 1.34).rounded()))
            .multilineTextAlignment(.center)
            .fixedSize(horizontal: false, vertical: true)
    }

    private func label(_ icon: String, _ title: String, _ weight: Typeface.Weight) -> some View {
        HStack(spacing: 9) {
            LineIcon(icon, box: 24, width: 2).frame(width: 22, height: 22)
            Text(title).type(17, weight).padding(.top, 4)
        }
        .frame(maxWidth: .infinity)
        .frame(height: 54)
    }

    @ViewBuilder private var toast: some View {
        if let note {
            Text(note).font(typeface.font(16, .semibold))
                .padding(EdgeInsets(top: 12, leading: 20, bottom: 9, trailing: 20))
                .foregroundStyle(palette.background)
                .background(palette.ink, in: .rect(cornerRadius: 22))
                .shadow(color: Color(hex: 0x0A1024, opacity: 0.3), radius: 14, y: 10)
                .padding(.bottom, 26)
                .allowsHitTesting(false)
        }
    }

    // MARK: Sending

    private func share(_ leaf: Leaf) {
        sharing.chosen = fly
        let file = URL.temporaryDirectory.appending(path: "patro.png")
        // Without a picture the words go alone.
        let written: Void? = try? leaf.png(typeface)?.write(to: file)
        sharing.show(Self.items(language, picture: written.map { file }))
    }

    private func copy() {
        NSPasteboard.general.clearContents()
        NSPasteboard.general.setString(Links.invite.absoluteString, forType: .string)
        let message = language("लिङ्क कपी भयो", "Link copied")
        note = message
        AccessibilityNotification.Announcement(message).post()
        copies += 1
        fly()
    }

    /// Tears the page off, with the next one beneath. The same page then lies on top again.
    private func fly() {
        guard moves, tear == 0 else { return }
        withAnimation(.linear(duration: Tear.length)) {
            tear = Tear.length
        } completion: {
            tear = 0
        }
    }
}

/// Swings on the clips, `time` seconds after arriving.
@Animatable
private struct Swing: ViewModifier {
    static let length = 1.9
    var time: Double

    func body(content: Content) -> some View {
        let curve = UnitCurve.bezier(
            startControlPoint: UnitPoint(x: 0.35, y: 0), endControlPoint: UnitPoint(x: 0.3, y: 1))
        let swing = KeyframeTimeline(initialValue: 0.0) {
            MoveKeyframe(-62)
            LinearKeyframe(22, duration: 0.3 * Self.length, timingCurve: curve)
            LinearKeyframe(-11, duration: 0.25 * Self.length, timingCurve: curve)
            LinearKeyframe(4, duration: 0.23 * Self.length, timingCurve: curve)
            LinearKeyframe(0, duration: 0.22 * Self.length, timingCurve: curve)
        }
        return content.rotation3DEffect(
            .degrees(swing.value(time: time)), axis: (1, 0, 0), anchor: .top, perspective: 0.3)
    }
}

/// One clip lets go first, then the page is carried off.
@Animatable
private struct Tear: ViewModifier {
    static let length = 1.1
    private static let first = 0.28 * length

    private struct Pose {
        var turn = 0.0
        var away = 0.0
    }

    var time: Double

    func body(content: Content) -> some View {
        let curve = UnitCurve.bezier(
            startControlPoint: UnitPoint(x: 0.5, y: 0), endControlPoint: UnitPoint(x: 0.7, y: 0.4))
        let path = KeyframeTimeline(initialValue: Pose()) {
            KeyframeTrack(\Pose.turn) {
                LinearKeyframe(-13, duration: Self.first, timingCurve: curve)
                LinearKeyframe(0, duration: Self.length - Self.first, timingCurve: curve)
            }
            KeyframeTrack(\Pose.away) {
                LinearKeyframe(0, duration: Self.first)
                LinearKeyframe(1, duration: Self.length - Self.first, timingCurve: curve)
            }
        }
        let pose = path.value(time: time)
        let away = pose.away
        let clip = UnitPoint(x: 0.74, y: 0.04)
        return
            content
            .rotationEffect(.degrees(pose.turn), anchor: clip)
            .rotation3DEffect(.degrees(75 * away), axis: (0.4, 1, 0.5), anchor: clip, perspective: 0.3)
            .scaleEffect(1 - 0.35 * away, anchor: clip)
            .visualEffect { view, box in view.offset(x: 0.9 * away * box.size.width, y: -1.5 * away * box.size.height) }
    }
}

/// The system's share picker. It says when a way to send was picked, and only then does the page tear off.
@MainActor
private final class Sharing: NSObject, @MainActor NSSharingServicePickerDelegate {
    weak var anchor: NSView?
    var chosen: () -> Void = {}

    func show(_ items: [Any]) {
        guard let anchor else { return }
        let picker = NSSharingServicePicker(items: items)
        picker.delegate = self
        picker.show(relativeTo: anchor.bounds, of: anchor, preferredEdge: .maxY)
    }

    func sharingServicePicker(_ picker: NSSharingServicePicker, didChoose service: NSSharingService?) {
        if service != nil { chosen() }
    }
}

/// The view the picker opens from.
private struct Anchor: NSViewRepresentable {
    let sharing: Sharing

    func makeNSView(context: Context) -> NSView {
        let view = NSView()
        sharing.anchor = view
        return view
    }

    func updateNSView(_ view: NSView, context: Context) {}
}
