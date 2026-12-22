import AppKit
import PatroCalendar
import PatroUI
import SwiftUI

/// Why the code is open, and five ways to help. Each way chosen weaves its own thread into a Dhaka cloth.
struct OpenSourcePage: View {
    let preferences: Preferences
    @Environment(\.colorScheme) private var scheme
    @Environment(\.typeface) private var typeface
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.openURL) private var openURL

    /// The ways chosen so far, oldest first.
    @State private var threads: [Way]
    /// Seconds into the first weaving.
    @State private var intro: Double
    /// How many threads are woven. A fraction is one still on its way.
    @State private var woven: Double
    @State private var note: String?
    @State private var taps = 0
    @State private var isScrolled = false
    @State private var position = ScrollPosition()

    init(preferences: Preferences, threads: [Way] = [], isWoven: Bool = false, note: String? = nil) {
        self.preferences = preferences
        _threads = State(initialValue: threads)
        _intro = State(initialValue: isWoven ? Loom.introLength : 0)
        _woven = State(initialValue: Double(threads.count))
        _note = State(initialValue: note)
    }

    enum Way: Int, CaseIterable {
        case fix, translate, theme, code, tell

        var thread: UInt32 {
            switch self {
            case .fix: 0xD3202F
            case .translate: 0xF2A81D
            case .theme: 0x2F7FD0
            case .code: 0x1E8F6B
            case .tell: 0x7A3FB0
            }
        }

        /// Telling a friend only copies the link.
        var destination: URL? {
            switch self {
            case .fix: Links.issues
            case .translate, .theme: Links.contributing
            case .code: Links.source
            case .tell: nil
            }
        }

        func title(_ language: Language) -> String {
            switch self {
            case .fix: language("मिति वा बिदा सच्याउनुहोस्", "Correct a date or holiday")
            case .translate: language("अनुवाद गर्नुहोस्", "Translate")
            case .theme: language("थिम बनाउनुहोस्", "Draw a theme")
            case .code: language("कोड लेख्नुहोस्", "Write code")
            case .tell: language("साथीलाई सुनाउनुहोस्", "Tell a friend")
            }
        }

        func detail(_ language: Language) -> String {
            switch self {
            case .fix: language("एक मिनेट लाग्छ", "Takes a minute")
            case .translate: language("मैथिली, नेपाल भाषा, तामाङ वा तपाईंको भाषा", "Maithili, Tamang or your own language")
            case .theme: language("तपाईंको ठाउँको आकाश र रङ", "The sky and colours of your place")
            case .code: language("फोन, Mac, वेब, Windows र Linux", "Phones, Mac, web, Windows and Linux")
            case .tell: language("लिङ्क कपी हुन्छ", "Copies the link")
            }
        }
    }

    private var language: Language { preferences.language }
    private var palette: PagePalette { PagePalette.of(scheme, preferences.themes.current) }

    var body: some View {
        ScrollView {
            VStack(spacing: 0) {
                header
                story
            }
        }
        .scrollIndicators(.never)
        .scrollPosition($position)
        .onScrollGeometryChange(for: Bool.self) {
            $0.contentOffset.y > Loom.height - PageTitle.height
        } action: {
            isScrolled = $1
        }
        // Keeps scrolled text from running under the window's buttons.
        .overlay(alignment: .top) {
            if isScrolled { palette.background.frame(height: PageTitle.height) }
        }
        .overlay(alignment: .bottom) { toast }
        .frame(width: 390)
        .foregroundStyle(palette.ink)
        .background(palette.background)
        .onAppear {
            guard !reduceMotion, intro < Loom.introLength else { return }
            withAnimation(.linear(duration: Loom.introLength)) { intro = Loom.introLength }
        }
        // Both waits end with the page, so nothing opens after it is closed.
        .task(id: taps) {
            guard taps > 0, let url = threads.last?.destination else { return }
            // Long enough to watch the thread go in.
            if !reduceMotion, (try? await Task.sleep(for: .seconds(1.9))) == nil { return }
            openURL(url)
        }
        .task(id: taps) {
            guard taps > 0, (try? await Task.sleep(for: .seconds(2.6))) != nil else { return }
            note = nil
        }
    }

    private func choose(_ way: Way) {
        if way == .tell {
            NSPasteboard.general.clearContents()
            NSPasteboard.general.setString(Links.source.absoluteString, forType: .string)
        }
        let message =
            way == .tell
            ? language("लिङ्क कपी भयो", "Link copied") : language("तपाईंको धागो बुनिँदैछ", "Weaving your thread")
        note = message
        AccessibilityNotification.Announcement(message).post()
        withAnimation(reduceMotion ? nil : .linear(duration: 1)) {
            threads.append(way)
            woven = Double(threads.count)
        }
        withAnimation(reduceMotion ? nil : .smooth) { position.scrollTo(edge: .top) }
        taps += 1
    }

    // MARK: Parts

    private var header: some View {
        let isDark = palette.isDark
        let ground =
            isDark
            ? palette.background.mix(with: .black, by: 0.18, in: .device)
            : palette.bar.mix(with: Color(hex: 0xF6E9D2), by: 0.5, in: .device)
        return Loom(
            threads: threads.map(\.thread), ground: ground,
            warp: isDark ? .white.opacity(0.13) : Color(hex: 0x785028, opacity: 0.2),
            intro: reduceMotion ? Loom.introLength : intro, woven: reduceMotion ? Double(threads.count) : woven
        )
        .frame(width: 390, height: Loom.height)
        .overlay(alignment: .top) {
            LinearGradient(
                colors: isDark
                    ? [palette.background, palette.background.opacity(0)] : [.white.opacity(0.75), .white.opacity(0)],
                startPoint: .top, endPoint: .bottom
            )
            .frame(height: 110)
        }
        .accessibilityHidden(true)
    }

    private var story: some View {
        VStack(alignment: .leading, spacing: 0) {
            paragraph(language("यो पात्रो सबै मिलेर बनाऔँ", "Let’s make this calendar together"), 31, .bold, line: 38)
                .accessibilityAddTraits(.isHeader)
            paragraph(
                language(
                    "पात्रो कसरी बनेको छ, जोसुकैले हेर्न सक्छ, र यसलाई सच्याउन र अझ राम्रो बनाउन मद्दत गर्न सक्छ।",
                    "Anyone can see how Patro is made, and help to fix it and make it better."),
                17.5, line: 26
            )
            .foregroundStyle(palette.mute)
            .padding(.top, 8)

            VStack(alignment: .leading, spacing: 18) {
                reason(
                    language("लुकाइएको केही छैन", "Nothing is hidden"),
                    language(
                        "मिति र तिथि कसरी निकालिन्छ, तपाईंको जानकारी कहाँ जान्छ, जोसुकैले जाँच्न सक्छ।",
                        "Anyone can check how dates and tithi are worked out, and where your information goes."),
                    "M9 22s5-8.500 13-8.500S35 22 35 22s-5 8.500-13 8.500S9 22 9 22z"
                        + "M22 18a4 4 0 1 0 0 8 4 4 0 0 0 0-8z")
                reason(
                    language("गल्ती मिलेर सच्याउँछौँ", "Mistakes get fixed together"),
                    language(
                        "एक जनाले बिदा वा तिथि नमिलेको देखे, सबैको पात्रो सच्चिन्छ।",
                        "When one person spots a wrong holiday or tithi, everyone’s calendar is put right."),
                    "M12 14h20v18H12zM12 19.500h20M17 11v5M27 11v5M17.500 25.500l3 3 6-5.500")
                reason(
                    language("काम सबैको सामु हुन्छ", "Built in the open"),
                    language(
                        "के बदलियो र के बाँकी छ, जोसुकैले GitHub मा हेर्न सक्छ।",
                        "Anyone can see on GitHub what has changed and what is still to do."),
                    "M22 33V21M22 24c0-5 3.500-8.500 10-9 0 6-4 9-10 9z"
                        + "M22 28c0-4-3-7-9-7.500 0 5 3.500 7.500 9 7.500zM15 33h14")
            }
            .padding(.top, 22)

            paragraph(language("तपाईंको धागो थप्नुहोस्", "Add your thread"), 25, .bold, line: 32)
                .accessibilityAddTraits(.isHeader)
                .padding(.top, 34)
            paragraph(language("कोड लेख्न आउनु पर्दैन।", "You do not have to write code."), 16.5, line: 23)
                .foregroundStyle(palette.mute)
                .padding(.top, 2)
                .padding(.bottom, 12)
            VStack(spacing: 8) {
                ForEach(Way.allCases, id: \.self) { row($0) }
            }
            .padding(.horizontal, -8)

            Button {
                openURL(Links.source)
            } label: {
                Text(language("GitHub मा हेर्नुहोस्", "See it on GitHub")).type(18, .bold).padding(.top, 5)
                    .frame(maxWidth: .infinity)
                    .frame(height: 56)
                    .foregroundStyle(palette.background)
                    .background(palette.ink, in: .rect(cornerRadius: 19))
            }
            .buttonStyle(PagePressStyle())
            .padding(.top, 22)
            Text(verbatim: "github.com/NepalOpenSystems/patro").type(15)
                .foregroundStyle(palette.mute)
                .frame(maxWidth: .infinity)
                .padding(.top, 10)
        }
        .padding(EdgeInsets(top: 18, leading: 24, bottom: 34, trailing: 24))
    }

    /// Text that wraps. `type` keeps to one line.
    private func paragraph(_ text: String, _ size: Double, _ weight: Typeface.Weight = .regular, line: Double)
        -> some View
    {
        Text(text).font(typeface.font(size, weight)).lineHeight(.exact(points: line))
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func reason(_ title: String, _ detail: String, _ drawing: String) -> some View {
        let tint = palette.isDark ? palette.accent.mix(with: .white, by: 0.45, in: .device) : palette.accent
        return HStack(alignment: .top, spacing: 14) {
            LineIcon(drawing, box: 44, width: 2.2)
                .foregroundStyle(tint)
                .frame(width: 44, height: 44)
                .background(palette.bar, in: .rect(cornerRadius: 14))
            VStack(alignment: .leading, spacing: 1) {
                paragraph(title, 18.5, .bold, line: 24)
                paragraph(detail, 16, line: 23).foregroundStyle(palette.mute)
            }
            .padding(.top, 2)
        }
        .accessibilityElement(children: .combine)
    }

    private func row(_ way: Way) -> some View {
        Button {
            choose(way)
        } label: {
            HStack(spacing: 14) {
                VStack(alignment: .leading, spacing: 0) {
                    paragraph(way.title(language), 17.5, .semibold, line: 23)
                    paragraph(way.detail(language), 15, line: 20).foregroundStyle(palette.mute)
                }
                .padding(.top, 2)
                LineIcon(way == .tell ? "M7 4l5 5-5 5" : "M6 5h7v7M13 5l-8 8", box: 18, width: 2)
                    .foregroundStyle(palette.mute)
                    .frame(width: 18, height: 18)
            }
            .padding(EdgeInsets(top: 8, leading: 22, bottom: 8, trailing: 14))
            .frame(minHeight: 68)
            .background(alignment: .leading) { edge(way) }
            .background(palette.bar)
            .clipShape(.rect(cornerRadius: 20))
        }
        .buttonStyle(PagePressStyle())
        .accessibilityHint(way.destination == nil ? "" : language("GitHub खोल्छ", "Opens GitHub"))
    }

    /// A strip of the cloth in the colour of the thread.
    private func edge(_ way: Way) -> some View {
        Canvas { context, size in
            context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(Color(hex: way.thread)))
            var blocks = Path()
            for (index, y) in stride(from: 0, to: size.height, by: 16).enumerated() {
                blocks.addRect(CGRect(x: index.isMultiple(of: 2) ? 4 : 0, y: y, width: 4, height: 8))
            }
            context.fill(blocks, with: .color(way == .translate ? .white : Color(hex: 0xF2A81D)))
        }
        .frame(width: 8)
        .accessibilityHidden(true)
    }

    @ViewBuilder private var toast: some View {
        if let note {
            Text(note).font(typeface.font(16, .semibold))
                .multilineTextAlignment(.center)
                .padding(EdgeInsets(top: 12, leading: 20, bottom: 9, trailing: 20))
                .foregroundStyle(palette.background)
                .background(palette.ink, in: .rect(cornerRadius: 22))
                .shadow(color: Color(hex: 0x0A1024, opacity: 0.3), radius: 14, y: 10)
                .padding(.horizontal, 24)
                .padding(.bottom, 26)
                .allowsHitTesting(false)
        }
    }
}

/// The cloth on its loom, in one canvas. It is drawn again only while `intro` or `woven` moves.
private struct Loom: View, Animatable {
    static let height = 300.0
    /// The last row starts after 2.025 seconds and takes half a second.
    static let introLength = 2.525
    private static let baseRows = 26
    private static let mostRows = 29.0
    private static let columns = 52
    private static let cell = 7.5
    private static let width = Double(columns) * cell
    private static let foot = 264.0
    private static let red: UInt32 = 0x8E1230
    private static let gold: UInt32 = 0xF2A81D
    private static let easing = UnitCurve.bezier(
        startControlPoint: UnitPoint(x: 0.4, y: 0.1), endControlPoint: UnitPoint(x: 0.4, y: 1))
    private static let shuttle = Path(svg: "M0 7C8 0 36 0 44 7 36 14 8 14 0 7z")
    private static let bobbin = Path(svg: "M11 7c5-3 17-3 22 0-5 3-17 3-22 0z")

    let threads: [UInt32]
    let ground: Color
    let warp: Color
    var intro: Double
    var woven: Double

    nonisolated var animatableData: AnimatablePair<Double, Double> {
        get { AnimatablePair(intro, woven) }
        set { (intro, woven) = (newValue.first, newValue.second) }
    }

    var body: some View {
        Canvas { context, size in
            context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(ground))
            var lines = Path()
            for x in stride(from: 3.0, to: Self.width, by: 6) {
                lines.move(to: CGPoint(x: x, y: 0))
                lines.addLine(to: CGPoint(x: x, y: size.height))
            }
            context.stroke(lines, with: .color(warp), lineWidth: 1)
            drawCloth(in: context)
            drawFringe(in: context)
            drawShuttle(in: context)
        }
    }

    /// How far the cloth has moved down to make room for new threads.
    private var sunk: Double {
        max(0, Double(Self.baseRows) + min(woven, Double(threads.count)) - Self.mostRows) * Self.cell
    }

    private func drawCloth(in context: GraphicsContext) {
        // One path for each colour.
        var grounds: [UInt32: Path] = [:]
        var cells: [UInt32: Path] = [:]
        var shade = Path()
        let sunk = sunk
        for row in 0..<(Self.baseRows + threads.count) {
            let thread = row < Self.baseRows ? nil : row - Self.baseRows
            let time =
                if let thread { woven - Double(thread) } else { (intro - 0.15 - Double(row) * 0.075) / 0.5 }
            let done = Self.easing.value(at: min(max(time, 0), 1))
            let top = Self.foot - Double(row + 1) * Self.cell + sunk
            guard done > 0, top < Self.foot else { continue }
            // Rows are woven from the left and the right in turn.
            let span = row.isMultiple(of: 2) ? 0...(Self.width * done) : (Self.width * (1 - done))...Self.width

            func add(_ path: inout Path, from: Double, to: Double, y: Double, height: Double) {
                let (a, b) = (max(from, span.lowerBound), min(to, span.upperBound))
                let tall = min(height, Self.foot - y)
                if b > a, tall > 0 { path.addRect(CGRect(x: a, y: y, width: b - a, height: tall)) }
            }

            let colour = thread.map { threads[$0] } ?? Self.red
            add(&grounds[colour, default: Path()], from: 0, to: Self.width, y: top, height: Self.cell)
            var x = 0
            while x < Self.columns {
                let paint = thread == nil ? Self.pattern(x, row) : (x % 6 == 2 ? 0xFFFFFF : nil)
                var end = x + 1
                while end < Self.columns,
                    paint == (thread == nil ? Self.pattern(end, row) : (end % 6 == 2 ? 0xFFFFFF : nil))
                {
                    end += 1
                }
                if let paint {
                    add(
                        &cells[paint, default: Path()], from: Double(x) * Self.cell, to: Double(end) * Self.cell,
                        y: top, height: 7)
                }
                x = end
            }
            add(&shade, from: 0, to: Self.width, y: top + 6.8, height: 0.7)
        }
        for (colour, path) in grounds { context.fill(path, with: .color(Color(hex: colour))) }
        for (colour, path) in cells { context.fill(path, with: .color(Color(hex: colour))) }
        context.fill(shade, with: .color(.black.opacity(0.16)))
    }

    /// The colour woven over the red at one place in the Dhaka pattern.
    private static func pattern(_ x: Int, _ y: Int) -> UInt32? {
        let (ivory, plum): (UInt32, UInt32) = (0xFBF3E2, 0x2A1458)
        let q = y % 20
        if q == 0 { return x.isMultiple(of: 2) ? ivory : gold }
        if q == 1 || q == 19 { return nil }
        let k = abs((x + 1) % 18 - 9) + abs(q - 11)
        return switch k {
        case 0, 1, 8: gold
        case 3: ivory
        case 5, 6: plum
        case 14...: k.isMultiple(of: 2) ? plum : ivory
        default: nil
        }
    }

    private func drawFringe(in context: GraphicsContext) {
        for (index, colour) in [Self.red, Self.gold].enumerated() {
            var strands = Path()
            for x in stride(from: 4 + index * 6, to: Int(Self.width), by: 12) {
                strands.move(to: CGPoint(x: Double(x), y: Self.foot - 1))
                strands.addLine(to: CGPoint(x: Double(x), y: Self.foot - 1 + Double(20 + x * 7 % 9)))
            }
            context.stroke(strands, with: .color(Color(hex: colour)), style: StrokeStyle(lineWidth: 3, lineCap: .round))
        }
    }

    /// Carries the newest thread across.
    private func drawShuttle(in context: GraphicsContext) {
        guard let colour = threads.last else { return }
        let time = woven - Double(threads.count - 1)
        guard time > 0, time < 1 else { return }
        let row = Self.baseRows + threads.count - 1
        let travel = 440 * Self.easing.value(at: time)
        var context = context
        context.translateBy(
            x: row.isMultiple(of: 2) ? travel - 44 : 396 - travel,
            y: Self.foot - Double(row) * Self.cell + sunk - 11)
        context.fill(Self.shuttle, with: .color(Color(hex: 0x8A4B22)))
        context.fill(Self.bobbin, with: .color(Color(hex: colour)))
    }
}
