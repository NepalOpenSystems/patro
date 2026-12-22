import AppKit
import PatroCalendar
import PatroUI
import SwiftUI

/// Patro on phones and computers: one sky that shows only through their screens.
struct DevicesPage: View {
    private static let size = CGSize(width: 390, height: 844)
    private static let stageHeight = 482.0
    private static let stepSeconds = 3.6
    private static let daySeconds = 26.0
    /// Mid morning. A still page shows it, and the day starts from it.
    private static let stillMinute = 640.0

    let settings: SettingsModel
    /// Holds the sky still, for pictures.
    private let fixedMinute: Double?
    private let now: Date

    @State private var chosen: Device?
    @State private var step: Int
    /// A person picked a step, so they no longer play by themselves.
    @State private var isByHand: Bool
    @State private var isUp: Bool
    @State private var isSeen = false
    @State private var ring = 1.0
    @State private var opened = Date.now
    @State private var stepStart = Date.now
    @State private var copies = 0
    @State private var isCopied: Bool
    @State private var shownTheme: SkyTheme
    @State private var ripple = 0.0
    @State private var isScrolled = false

    @Environment(\.colorScheme) private var scheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.openURL) private var openURL
    @Environment(\.typeface) private var typeface

    init(
        settings: SettingsModel, chosen: Device? = nil, step: Int? = nil, minute: Double? = nil, isCopied: Bool = false,
        now: Date = .now
    ) {
        self.settings = settings
        fixedMinute = minute
        self.now = now
        _chosen = State(initialValue: chosen)
        _step = State(initialValue: step ?? 0)
        _isByHand = State(initialValue: step != nil)
        _isUp = State(initialValue: minute != nil || chosen != nil)
        _isCopied = State(initialValue: isCopied)
        _shownTheme = State(initialValue: settings.preferences.themes.current)
    }

    private var preferences: Preferences { settings.preferences }
    private var language: Language { preferences.language }
    private var theme: SkyTheme { preferences.themes.current }
    private var colors: DeviceColors { DeviceColors(scheme, theme) }
    private var moves: Bool { isSeen && !reduceMotion && fixedMinute == nil }

    var body: some View {
        let colors = colors
        GeometryReader { proxy in
            ScrollView {
                VStack(spacing: 0) {
                    stage(colors)
                    panel(colors).frame(maxWidth: .infinity, minHeight: 214, alignment: .top)
                    Spacer(minLength: 0)
                    account(colors)
                }
                .frame(width: Self.size.width)
                .frame(minHeight: min(proxy.size.height, Self.size.height), alignment: .top)
                .frame(maxWidth: .infinity)
            }
            .scrollBounceBehavior(.basedOnSize)
            .onScrollGeometryChange(for: Bool.self) {
                $0.contentOffset.y + $0.contentInsets.top > 4
            } action: {
                isScrolled = $1
            }
        }
        .overlay(alignment: .top) {
            PageTitle(title: language("अरू उपकरणमा पात्रो", "On your other devices"))
                .background(colors.page.background.opacity(isScrolled ? 0.94 : 0))
                .animation(.easeOut(duration: 0.2), value: isScrolled)
        }
        .foregroundStyle(colors.page.ink)
        .background(colors.page.background)
        .background { WindowSight(isSeen: $isSeen) }
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.8), value: theme.theme.id)
        .onAppear {
            withAnimation(reduceMotion ? nil : .timingCurve(0.3, 0.9, 0.25, 1, duration: 0.75)) { isUp = true }
        }
        .onChange(of: theme) { old, _ in spread(from: old) }
        .task(id: Playing(device: chosen, step: step, isByHand: isByHand, moves: moves)) { await play() }
        .task(id: copies) {
            guard copies > 0 else { return }
            try? await Task.sleep(for: .seconds(2))
            if !Task.isCancelled { isCopied = false }
        }
    }

    // MARK: Choosing

    private struct Playing: Equatable {
        let device: Device?
        let step: Int
        let isByHand: Bool
        let moves: Bool
    }

    private func choose(_ device: Device) {
        stepStart = .now
        isCopied = false
        withAnimation(reduceMotion ? nil : .timingCurve(0.3, 0.9, 0.25, 1, duration: 0.75)) {
            chosen = device == chosen ? nil : device
            step = 0
            isByHand = false
        }
    }

    private func show(step: Int) {
        stepStart = .now
        isByHand = true
        self.step = step
    }

    /// The three steps play by themselves until someone picks one.
    private func play() async {
        ring = 1
        guard moves, !isByHand, let chosen, !chosen.isSoon else { return }
        ring = 0
        try? await Task.sleep(for: .milliseconds(30))
        withAnimation(.linear(duration: Self.stepSeconds - 0.1)) { ring = 1 }
        try? await Task.sleep(for: .seconds(Self.stepSeconds))
        guard !Task.isCancelled else { return }
        stepStart = .now
        step = (step + 1) % 3
    }

    private func copy() {
        NSPasteboard.general.clearContents()
        NSPasteboard.general.setString(Links.source.absoluteString, forType: .string)
        isCopied = true
        copies += 1
    }

    /// A new theme spreads over the old one from below.
    private func spread(from old: SkyTheme) {
        guard moves else {
            shownTheme = theme
            return
        }
        shownTheme = old
        ripple = 0
        let new = theme
        withAnimation(.timingCurve(0.45, 0.05, 0.3, 1, duration: 1.1)) {
            ripple = 1
        } completion: {
            guard new == theme else { return }
            shownTheme = new
            ripple = 0
        }
    }

    // MARK: The stage

    private func stage(_ colors: DeviceColors) -> some View {
        let place = preferences.home
        let serial = place.local(now).serial
        let sun = Astronomy.sun(serial, at: place)
        let date = DeviceDate(serial: serial, language: language)
        return TimelineView(.animation(minimumInterval: 1.0 / 30, paused: !moves)) { timeline in
            let minute = minute(at: timeline.date)
            let sunAt = sunPoint(sun, minute)
            let isDay = minute > sun.rise && minute < sun.set
            let elapsed = moves ? max(0, timeline.date.timeIntervalSince(stepStart)) : nil
            ZStack(alignment: .topLeading) {
                air(sun, minute, colors).accessibilityHidden(true)
                heavens(sun, sunAt, isDay, moves ? timeline.date.timeIntervalSince(opened) : 0, colors)
                ForEach(Device.allCases, id: \.self) { device in
                    DeviceBody(device: device, colors: colors, glow: glow(device, sunAt, isDay))
                        .placed(box(device))
                        .opacity(opacity(device)).accessibilityHidden(true)
                }
                sky(serial, minute, place)
                ForEach(Device.allCases, id: \.self) { device in
                    screen(
                        device, colors, date, pop: 1 + 0.09 * glow(device, sunAt, isDay),
                        elapsed: device == chosen ? elapsed : nil)
                }
            }
        }
        .frame(width: Self.size.width, height: Self.stageHeight, alignment: .topLeading)
        .overlay(
            alignment: .topLeading
        ) { code(colors) }
        .overlay(alignment: .topLeading) {
            tabs(colors)
                .offset(x: 12, y: 402)
        }
        .clipped()
    }

    private func minute(at date: Date) -> Double {
        if let fixedMinute { return fixedMinute }
        guard moves else { return Self.stillMinute }
        // Slow daylight from 385 to 1075, then a quick night.
        let start = (Self.stillMinute - 385) / 690 * 0.78
        let turn = (date.timeIntervalSince(opened) / Self.daySeconds + start)
            .truncatingRemainder(dividingBy: 1)
        let minute = turn < 0.78 ? 385 + turn / 0.78 * 690 : 1075 + (turn - 0.78) / 0.22 * 750
        return minute.truncatingRemainder(dividingBy: 1440)
    }

    /// The sun on the page, on the same scale as the sky in the screens.
    private func sunPoint(_ sun: SunDay, _ minute: Double) -> CGPoint {
        let height = 150 * sin(Astronomy.altitude(sun, minute) * .pi / 180)
        let y = height > 0 ? 322 - height : 322 + 40 * tanh(-height / 40)
        return CGPoint(x: (minute / 1440 * 390 - 65) * 1.5, y: 90 + (y - 155.3) * 1.5)
    }

    private func box(_ device: Device) -> DeviceBox { device.box(chosen: chosen, isUp: isUp) }

    private func opacity(_ device: Device) -> Double { isUp && (chosen == nil || chosen == device) ? 1 : 0 }

    private func glow(_ device: Device, _ sun: CGPoint, _ isDay: Bool) -> Double {
        guard isDay, !device.isSoon else { return 0 }
        let box = box(device)
        let (width, height) = (device.screen.width * box.scale, device.screen.height * box.scale)
        let dx = max(box.x - sun.x, 0, sun.x - box.x - width)
        let dy = max(box.y - sun.y, 0, sun.y - box.y - height)
        return max(0, 1 - hypot(dx, dy) / 46)
    }

    private func air(_ sun: SunDay, _ minute: Double, _ colors: DeviceColors) -> some View {
        let sky = SkyColors(sun, minute: minute, tones: theme.colors?.sky)
        let isDark = colors.page.isDark
        return ZStack {
            colors.page.background
            LinearGradient(
                stops: [
                    .init(color: Color(sky.top).opacity(isDark ? 0.3 : 0.2), location: 0),
                    .init(color: Color(sky.low).opacity(isDark ? 0.26 : 0.34), location: 0.66),
                    .init(color: Color(sky.low).opacity(0), location: 0.96),
                ], startPoint: .top, endPoint: .bottom)
        }
        .frame(width: 390, height: 500)
    }

    /// The sun's way behind the devices, and the line that joins them once signed in.
    private func heavens(_ sun: SunDay, _ at: CGPoint, _ isDay: Bool, _ time: Double, _ colors: DeviceColors)
        -> some View
    {
        let isLinked = settings.isSignedIn == true && chosen == nil && isUp
        return Canvas { context, _ in
            let arc = Path { path in
                for index in 0...36 {
                    let point = sunPoint(sun, sun.rise + (sun.set - sun.rise) * Double(index) / 36)
                    if index == 0 { path.move(to: point) } else { path.addLine(to: point) }
                }
            }
            context.stroke(
                arc, with: .color(colors.grab), style: StrokeStyle(lineWidth: 1.5, lineCap: .round, dash: [1, 7]))
            context.stroke(Path(svg: "M0 340H390"), with: .color(colors.grab.opacity(0.5)), lineWidth: 1)
            if isDay {
                let gold = Color(hex: colors.page.isDark ? 0xFFD25E : 0xF0A41C)
                func circle(_ r: Double) -> Path {
                    Path(ellipseIn: CGRect(x: at.x - r, y: at.y - r, width: 2 * r, height: 2 * r))
                }
                context.fill(circle(30), with: .color(gold.opacity(0.14)))
                context.stroke(circle(17), with: .color(gold.opacity(0.9)), lineWidth: 2)
            }
            if isLinked {
                func middle(_ device: Device) -> CGPoint {
                    let box = device.box(chosen: nil, isUp: true)
                    return CGPoint(
                        x: box.x + device.screen.width * box.scale / 2, y: box.y + device.screen.height * box.scale / 2)
                }
                var link = Path()
                link.addLines([middle(.iphone), middle(.mac), middle(.android)])
                link.addLines([middle(.mac), middle(.web)])
                context.stroke(
                    link, with: .color(colors.page.accent),
                    style: StrokeStyle(
                        lineWidth: 2.5, lineCap: .round, dash: [1, 9],
                        dashPhase: -(time * 60 / 2.6).truncatingRemainder(dividingBy: 60)))
            }
        }
        .frame(width: 390, height: 440)
        .accessibilityHidden(true)
    }

    /// Drawn once, then cut to the shapes of all the screens.
    private func sky(_ serial: Int, _ minute: Double, _ place: Place) -> some View {
        func picture(_ theme: SkyTheme) -> some View {
            var style = SkyStyle.plain(crop: CGRect(x: 65, y: 155.3, width: 260, height: 220))
            style.showsMoon = true
            return SkyView(serial: serial, minute: minute, place: place, theme: theme, language: language, style: style)
                .frame(width: 390, height: 330)
        }
        return ZStack {
            if shownTheme == theme {
                picture(theme)
            } else {
                picture(shownTheme)
                picture(theme).mask {
                    Circle()
                        .frame(width: 880, height: 880)
                        .scaleEffect(ripple)
                        .position(x: 195, y: 389)
                }
            }
        }
        .frame(width: 390, height: 330)
        .offset(y: 90)
        .frame(width: 390, height: 440, alignment: .topLeading)
        .mask(alignment: .topLeading) {
            ZStack(alignment: .topLeading) {
                Color.clear
                ForEach(Device.allCases, id: \.self) { device in
                    RoundedRectangle(cornerRadius: device.radius)
                        .frame(width: device.screen.width, height: device.screen.height)
                        .placed(box(device))
                        .opacity(isUp ? 1 : 0)
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    private func screen(_ device: Device, _ colors: DeviceColors, _ date: DeviceDate, pop: Double, elapsed: Double?)
        -> some View
    {
        let isShown = opacity(device) > 0
        return Button {
            choose(device)
        } label: {
            DeviceScreen(
                device: device, colors: colors, language: language, date: date, isOn: chosen == device, step: step,
                pop: pop, elapsed: elapsed
            )
            .clipShape(.rect(cornerRadius: device.radius))
            .contentShape(.rect(cornerRadius: device.radius))
            .accessibilityHidden(true)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(name(device))
        .accessibilityAddTraits(chosen == device ? .isSelected : [])
        .placed(box(device))
        .opacity(opacity(device))
        .allowsHitTesting(isShown)
        .accessibilityHidden(!isShown)
    }

    @ViewBuilder private func code(_ colors: DeviceColors) -> some View {
        if let chosen, chosen.isPhone {
            VStack(spacing: 12) {
                QRCode()
                    .frame(width: 122, height: 122)
                    .padding(14)
                    .background(.white, in: .rect(cornerRadius: 24))
                    .shadow(color: Color(hex: 0x0A1028, opacity: 0.16), radius: 15, y: 10)
                    .accessibilityElement()
                    .accessibilityLabel(language("पात्रोको GitHub लिङ्कको QR कोड", "QR code with the link to Patro on GitHub"))
                wrapped(language("अर्को फोनको क्यामेराले हेर्नुहोस्", "Scan with the other phone"), 15, .semibold)
            }
            .frame(width: 150)
            .offset(x: 212, y: 136)
            .transition(.opacity.combined(with: .offset(y: 14)))
        }
    }

    private func tabs(_ colors: DeviceColors) -> some View {
        HStack(spacing: 2) {
            ForEach(Device.allCases, id: \.self) { device in
                let isOn = chosen == device
                Button {
                    choose(device)
                } label: {
                    VStack(spacing: 3) {
                        LineIcon(device.icon, box: 28, width: 2).frame(width: 28, height: 28)
                        Text(short(device))
                            .type(14, isOn ? .bold : .semibold)
                            .minimumScaleFactor(0.6)
                            .padding(.horizontal, 2)
                    }
                    .frame(maxWidth: .infinity)
                    .frame(height: 66)
                    .foregroundStyle(isOn ? colors.page.ink : colors.page.mute)
                    .background(isOn ? colors.page.selected : .clear, in: .rect(cornerRadius: 18))
                }
                .buttonStyle(PagePressStyle())
                .accessibilityLabel(name(device))
                .accessibilityAddTraits(isOn ? .isSelected : [])
            }
        }
        .frame(width: 366)
        .accessibilityElement(children: .contain)
    }

    private func short(_ device: Device) -> String {
        switch device {
        case .iphone: "iPhone"
        case .android: "Android"
        case .mac: "Mac"
        case .web: language("वेब", "Web")
        case .windows: "Windows"
        case .linux: "Linux"
        }
    }

    private func name(_ device: Device) -> String {
        switch device {
        case .android: language("Android फोन", "Android phone")
        case .mac: language("अर्को Mac", "Another Mac")
        case .web: language("ब्राउजर", "Browser")
        default: short(device)
        }
    }

    // MARK: The words under the devices

    /// Text that may take more than one line, whatever the font.
    private func wrapped(_ text: String, _ size: Double, _ weight: Typeface.Weight = .regular) -> some View {
        lines(text, size, weight).multilineTextAlignment(.center)
    }

    /// The fonts' own line heights are far looser than the design's, and differ from each other.
    private func lines(_ text: String, _ size: Double, _ weight: Typeface.Weight) -> some View {
        Text(text)
            .font(typeface.font(size, weight))
            .lineHeight(.exact(points: (size * 1.34).rounded()))
            .fixedSize(horizontal: false, vertical: true)
    }

    private func panel(_ colors: DeviceColors) -> some View {
        Group {
            if let chosen {
                if chosen.isSoon { later(chosen, colors) } else { install(chosen, colors) }
            } else {
                hero(colors)
            }
        }
        .padding(.horizontal, 24)
        .padding(.bottom, 10)
        .id(chosen)
        .transition(.asymmetric(insertion: .opacity.combined(with: .offset(y: 14)), removal: .identity))
    }

    private func hero(_ colors: DeviceColors) -> some View {
        VStack(spacing: 0) {
            wrapped(language("एउटै आकाश, हरेक स्क्रिनमा", "One sky, every screen"), 28, .bold)
                .padding(.top, 6)
                .accessibilityAddTraits(.isHeader)
            wrapped(
                language("कुनै एउटा छान्नुहोस्, त्यसमा पात्रो कहाँ पुग्यो देखाउँछौँ।", "Pick a device to see how far Patro has come on it."), 16.5
            )
            .foregroundStyle(colors.page.mute)
            .frame(maxWidth: 320)
            .padding(.top, 2)
            HStack(spacing: 6) { ForEach(DrawnTheme.allCases, id: \.self) { dot($0, colors) } }
                .padding(.top, 12)
                .accessibilityElement(children: .contain)
            wrapped(language("रङ फेर्नुहोस्, सबैतिर फेरिन्छ", "Change the theme, and it changes everywhere"), 15)
                .foregroundStyle(colors.page.mute)
        }
    }

    private func dot(_ drawn: DrawnTheme, _ colors: DeviceColors) -> some View {
        let halves: (UInt32, UInt32) =
            switch drawn {
            case .himal: (0x4E9BE0, 0xC4203A)
            case .lali: (0xF2688C, 0xB5245F)
            case .phewa: (0x7FD0CC, 0x0B6E75)
            case .saya: (0xFFC21A, 0xD9620F)
            case .dhaka: (0xFFC542, 0x5B3CA8)
            }
        let isOn = theme.theme == .drawn(drawn)
        return Button {
            preferences.themes.use(.drawn(drawn))
        } label: {
            Circle().fill(
                LinearGradient(
                    stops: [
                        .init(color: Color(hex: halves.0), location: 0.5),
                        .init(color: Color(hex: halves.1), location: 0.5),
                    ], startPoint: .top, endPoint: .bottom)
            )
            .frame(width: 40, height: 40)
            .overlay {
                Circle()
                    .stroke(colors.page.accent, lineWidth: 3)
                    .padding(-4.5)
                    .opacity(isOn ? 1 : 0)
            }
            .frame(width: 56, height: 52)
        }
        .buttonStyle(PagePressStyle())
        .accessibilityLabel(drawn.name(language))
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }

    /// The three steps for a device. None of them is in a store or online yet.
    private func instructions(_ device: Device) -> [String] {
        let scan = language(
            "नयाँ फोनको क्यामेराले कोड हेर्नुहोस्, GitHub खुल्छ", "Point the new phone’s camera at the code. It opens GitHub")
        let last =
            settings.isSignedIn == true
            ? language("साइन इन गर्नुहोस्, सबै आफैँ आउँछ", "Sign in, and everything is already there")
            : language("खोल्नुहोस्, आजको मिति अगाडि छ", "Open it, and today is right there")
        return switch device {
        case .iphone:
            [
                scan,
                language(
                    "App Store मा अझै छैन। GitHub मा पछ्याउनुहोस्",
                    "It is not in the App Store yet. Follow the project on GitHub"),
                language("आएपछि खोल्नुहोस्, आजको मिति अगाडि हुन्छ", "Once it is out, open it and today is right there"),
            ]
        case .android:
            [
                scan,
                language(
                    "Play Store मा अझै छैन। GitHub को स्रोत कोडबाट बनाउनुहोस्",
                    "It is not in the Play Store yet. Build it from the source on GitHub"), last,
            ]
        case .mac:
            [
                language("अर्को Mac मा GitHub को लिङ्क खोल्नुहोस्", "Open the GitHub link on the other Mac"),
                language(
                    "डाउनलोड अझै छैन। स्रोत कोडबाट बनाएर Applications मा राख्नुहोस्",
                    "No download yet. Build it from the source and move it to Applications"), last,
            ]
        case .web:
            [
                language("वेब संस्करण अझै अनलाइन छैन", "The web version is not online yet"),
                language("GitHub मा प्रोजेक्ट पछ्याउनुहोस्", "Follow the project on GitHub"),
                language("आएपछि Dock वा होम स्क्रिनमा राख्न सकिन्छ", "Once it is online, you can keep it in your dock"),
            ]
        case .windows, .linux: []
        }
    }

    private func install(_ device: Device, _ colors: DeviceColors) -> some View {
        VStack(spacing: 0) {
            HStack(spacing: 8) {
                Text(name(device))
                    .type(24, .bold)
                    .minimumScaleFactor(0.7)
                    .accessibilityAddTraits(.isHeader)
                Spacer(minLength: 0)
                Button(action: copy) {
                    HStack(spacing: 7) {
                        LineIcon(
                            isCopied
                                ? "M3.500 9.500l3.700 3.700L14.500 5.500"
                                : "M7.500 10.500l3-3M8 5l1.500-1.500a3.200 3.200 0 0 1 4.500 4.500L12.500 9.500"
                                    + "M10 13l-1.500 1.500A3.200 3.200 0 0 1 4 10L5.500 8.500", box: 18, width: 2.2
                        )
                        .frame(width: 18, height: 18)
                        .foregroundStyle(colors.page.accent)
                        Text(isCopied ? language("कपी भयो", "Copied") : language("लिङ्क कपी", "Copy link"))
                            .type(16, .semibold)
                            .padding(.top, 3)
                    }
                    .padding(.horizontal, 15)
                    .frame(height: 44)
                    .background(colors.page.bar, in: .capsule)
                }
                .buttonStyle(PagePressStyle())
                .fixedSize()
            }
            .frame(minHeight: 44)
            VStack(spacing: 2) {
                ForEach(Array(instructions(device).enumerated()), id: \.offset) { index, text in
                    row(index, text, colors)
                }
            }
            .padding(.horizontal, -8)
            .padding(.top, 8)
        }
    }

    private func row(_ index: Int, _ text: String, _ colors: DeviceColors) -> some View {
        let isOn = index == step
        return Button {
            show(step: index)
        } label: {
            HStack(spacing: 12) {
                ZStack {
                    Circle().stroke(colors.page.line, lineWidth: 2.5)
                    Circle()
                        .trim(from: 0, to: index < step ? 1 : isOn ? ring : 0)
                        .stroke(colors.page.accent, style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                    Text(Names.number(index + 1, language))
                        .type(17, .bold)
                        .padding(.top, 2)
                }
                .frame(width: 30, height: 30)
                .padding(2)
                lines(text, 16.5, isOn ? .bold : .medium)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.vertical, 5)
            }
            .padding(.leading, 8)
            .padding(.trailing, 10)
            .frame(minHeight: 50)
            .background(isOn ? colors.page.bar : .clear, in: .rect(cornerRadius: 17))
        }
        .buttonStyle(PagePressStyle())
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }

    private func later(_ device: Device, _ colors: DeviceColors) -> some View {
        VStack(spacing: 0) {
            wrapped(name(device), 24, .bold)
                .padding(.top, 4)
                .accessibilityAddTraits(.isHeader)
            wrapped(
                language(
                    "अझै बनेको छैन, बनाउने हात चाहियो। कोड GitHub मा खुला छ।",
                    "It is not built yet and needs hands. The code is open on GitHub."), 16.5
            )
            .foregroundStyle(colors.page.mute)
            .frame(maxWidth: 320)
            .padding(.top, 4)
            HStack(spacing: 10) {
                large(language("बनाउन सघाउनुहोस्", "Help build it"), colors.page.selected) { openURL(Links.contributing) }
                large(language("वेब हेर्नुहोस्", "About the web"), colors.page.bar) { choose(.web) }
            }
            .padding(.top, 18)
        }
    }

    private func large(_ title: String, _ fill: Color, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .type(16.5, .semibold)
                .minimumScaleFactor(0.7)
                .padding(.top, 3)
                .padding(.horizontal, 8)
                .frame(maxWidth: .infinity)
                .frame(height: 52)
                .background(fill, in: .rect(cornerRadius: 18))
        }
        .buttonStyle(PagePressStyle())
    }

    // MARK: The account

    @ViewBuilder private func account(_ colors: DeviceColors) -> some View {
        if let isSignedIn = settings.isSignedIn {
            Group { if isSignedIn { inSync(colors) } else { signUp(colors) } }
                .padding(12)
                .background(colors.page.bar, in: .rect(cornerRadius: 28))
                .padding(.horizontal, 12)
                .padding(.bottom, 14)
        }
    }

    private func signUp(_ colors: DeviceColors) -> some View {
        VStack(spacing: 0) {
            wrapped(
                chosen.map { !$0.isSoon } == true
                    ? language(
                        "अहिले खाता खोल्नुहोस्, नयाँमा थिम र ठाउँ तयार भेटिन्छ",
                        "Sign up now, and your theme and places will be waiting there")
                    : language("एउटा खाता, हरेक उपकरणमा तपाईंकै पात्रो", "One account, and every device is set up your way"), 16,
                .semibold
            )
            .padding(.horizontal, 8)
            .padding(.top, 2)
            .padding(.bottom, 10)
            Button(action: settings.signUp) {
                Text(language("निःशुल्क खाता खोल्नुहोस्", "Sign up free"))
                    .type(18, .bold)
                    .padding(.top, 3)
                    .minimumScaleFactor(0.8)
                    .frame(maxWidth: .infinity)
                    .frame(height: 54)
                    .foregroundStyle(.white)
                    .background(colors.page.accent, in: .rect(cornerRadius: 18))
            }
            .buttonStyle(PagePressStyle())
        }
    }

    private func inSync(_ colors: DeviceColors) -> some View {
        HStack(spacing: 14) {
            Circle()
                .fill(colors.page.accent)
                .frame(width: 44, height: 44)
                .overlay {
                    LineIcon("M5 12.500l4.700 4.700L19 7.500", box: 24, width: 2.8)
                        .frame(width: 24, height: 24)
                        .foregroundStyle(.white)
                }
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 0) {
                lines(language("तपाईंका उपकरण जोडिएका छन्", "Your devices are in sync"), 18, .bold)
                lines(language("अर्कोमा पनि यही खाताले साइन इन गर्नुहोस्", "Use the same account on the next one"), 15, .regular)
                    .foregroundStyle(colors.page.mute)
            }
            Spacer(minLength: 0)
        }
        .frame(minHeight: 64)
        .padding(.horizontal, 8)
    }
}

/// Tells whether any of the window can be seen, so that nothing moves unwatched.
private struct WindowSight: NSViewRepresentable {
    @Binding var isSeen: Bool

    func makeNSView(context: Context) -> Watcher { Watcher { isSeen = $0 } }

    func updateNSView(_ view: Watcher, context: Context) {}

    final class Watcher: NSView {
        private let report: (Bool) -> Void

        init(report: @escaping (Bool) -> Void) {
            self.report = report
            super.init(frame: .zero)
        }

        @available(*, unavailable) required init?(coder: NSCoder) { nil }

        override func viewDidMoveToWindow() {
            super.viewDidMoveToWindow()
            let center = NotificationCenter.default
            center.removeObserver(self)
            if let window {
                center.addObserver(
                    self, selector: #selector(look), name: NSWindow.didChangeOcclusionStateNotification, object: window)
            }
            // The view is still being updated, so the answer waits a turn.
            Task { look() }
        }

        @objc private func look() { report(window?.occlusionState.contains(.visible) ?? false) }
    }
}
