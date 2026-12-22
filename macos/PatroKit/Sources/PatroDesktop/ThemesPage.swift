import PatroCalendar
import PatroUI
import SwiftUI
import UniformTypeIdentifiers

/// The page for making themes: the list, the editor, and a finished theme.
struct ThemesPage: View {
    @State private var maker: ThemeMaker
    @Environment(\.colorScheme) private var scheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    init(preferences: Preferences) { _maker = State(initialValue: ThemeMaker(preferences: preferences)) }

    init(maker: ThemeMaker) { _maker = State(initialValue: maker) }

    var body: some View {
        ZStack {
            switch maker.screen {
            case .list:
                ThemeList(maker: maker).environment(\.pagePalette, .of(scheme, maker.themes.current))
                    .transition(.opacity)
            case .edit:
                ThemeEditor(maker: maker).environment(\.pagePalette, .of(scheme, maker.sky)).transition(.opacity)
            case .card(let id):
                if let theme = maker.themes.own.first(where: { $0.id == id }) {
                    let sky = maker.themes.sky(.own(theme))
                    ThemeCard(maker: maker, theme: theme, sky: sky).environment(\.pagePalette, .of(scheme, sky))
                        .transition(.opacity.combined(with: .scale(reduceMotion ? 1 : 0.96)))
                }
            }
        }
        .animation(.spring(duration: 0.38, bounce: 0.12), value: maker.screen)
        .overlay(alignment: .bottom) { toast }
        .frame(width: 390)
    }

    @ViewBuilder private var toast: some View {
        ZStack {
            if let toast = maker.toast {
                HStack(spacing: 14) {
                    Text(toast.text)
                    if toast.undo != nil {
                        Button(maker.preferences.language("फिर्ता", "Undo")) { maker.undo() }
                            .buttonStyle(PressStyle()).foregroundStyle(Color(hex: 0xFFD25E))
                    }
                }
                .type(16, .semibold)
                .padding(.top, 4)
                .foregroundStyle(.white)
                .padding(.horizontal, 20)
                .padding(.vertical, 10)
                .background {
                    RoundedRectangle(cornerRadius: 22).fill(Color(hex: 0x16213E))
                        .shadow(color: Color(hex: 0x080E28, opacity: 0.4), radius: 13, y: 8)
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 26)
                .transition(.opacity)
                .task(id: toast.id) {
                    AccessibilityNotification.Announcement(toast.text).post()
                    try? await Task.sleep(for: .seconds(toast.undo == nil ? 2.4 : 5))
                    if !Task.isCancelled { maker.toast = nil }
                }
            }
        }
        .animation(.easeOut(duration: 0.2), value: maker.toast)
    }
}

/// Goes back a step. It stands to the right of the window's own buttons.
private struct BackButton: View {
    let language: Language
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            LineIcon("M14.5 5L8 12l6.5 7", box: 24, width: 2).frame(width: 36, height: 36)
        }
        .buttonStyle(PressStyle())
        .keyboardShortcut(.cancelAction)
        .accessibilityLabel(language("पछाडि", "Back"))
        .padding(.leading, 82)
        .frame(height: PageTitle.height)
    }
}

// MARK: The list

private struct ThemeList: View {
    let maker: ThemeMaker
    @Environment(\.pagePalette) private var palette

    private static let kite = "M8 3v10M3 8h10"

    var body: some View {
        let language = maker.preferences.language
        let own = maker.themes.own
        VStack(spacing: 0) {
            PageTitle(title: language("आफ्नै थिम", "Your own themes"))
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    hero(language)
                    if own.isEmpty {
                        heading(language("वा यीमध्ये एउटाबाट सुरु गर्नुहोस्", "Or start with one of these"))
                        SampleRow(maker: maker, tile: palette.card) { sample in
                            maker.make()
                            maker.use(sample)
                        }
                    } else {
                        heading(language("तपाईंका", "Yours"))
                        LazyVGrid(columns: Array(repeating: GridItem(spacing: 14), count: 2), spacing: 18) {
                            ForEach(own) { tile($0, language) }
                        }
                    }
                }
                .padding(EdgeInsets(top: 8, leading: 19, bottom: 40, trailing: 19))
            }
            .scrollBounceBehavior(.basedOnSize)
        }
        .foregroundStyle(palette.ink)
        .background(palette.page)
    }

    private func heading(_ text: String) -> some View {
        Text(text).type(16, .semibold, line: 22).foregroundStyle(palette.mute)
            .padding(EdgeInsets(top: 26, leading: 4, bottom: 10, trailing: 4))
            .accessibilityAddTraits(.isHeader)
    }

    private func hero(_ language: Language) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(language("आफ्नो आकाश, आफ्नै तस्बिर", "Your sky, your picture")).type(26, .bold, line: 32)
                .minimumScaleFactor(0.75).lineLimit(1)
                .accessibilityAddTraits(.isHeader)
            Text(language("तस्बिर राख्नुहोस्, सार्नुहोस्, नाम दिनुहोस्।", "Add a picture, place it, give it a name."))
                .type(16, line: 22)
            Spacer(minLength: 0)
            Button {
                maker.make()
            } label: {
                Text(language("थिम बनाउनुहोस्", "Make a theme")).type(18, .bold).padding(.top, 4)
                    .frame(maxWidth: .infinity).frame(height: 54)
                    .foregroundStyle(Color(hex: 0x16213E))
                    .background(.white, in: .rect(cornerRadius: 18))
            }
            .buttonStyle(PagePressStyle())
        }
        .foregroundStyle(.white)
        .padding(EdgeInsets(top: 22, leading: 14, bottom: 14, trailing: 14))
        .frame(height: 300)
        .background { HeroSky(maker: maker) }
        .clipShape(.rect(cornerRadius: 28))
    }

    private func tile(_ theme: OwnTheme, _ language: Language) -> some View {
        Button {
            maker.screen = .card(theme.id)
        } label: {
            VStack(alignment: .leading, spacing: 0) {
                ThemeSample(theme: maker.themes.sky(.own(theme)), crop: Self.crop(theme)).frame(height: 128)
                    .clipShape(.rect(cornerRadius: 22))
                    .overlay {
                        if maker.themes.current.theme.id == theme.id {
                            RoundedRectangle(cornerRadius: 22).strokeBorder(palette.accent, lineWidth: 3)
                        }
                    }
                Text(theme.name).type(17, .semibold, line: 22).lineLimit(1).truncationMode(.tail)
                    .padding(EdgeInsets(top: 8, leading: 6, bottom: 0, trailing: 6))
            }
        }
        .buttonStyle(PagePressStyle())
        .accessibilityAddTraits(maker.themes.current.theme.id == theme.id ? .isSelected : [])
    }

    /// Looks closely at the picture.
    private static func crop(_ theme: OwnTheme) -> CGRect {
        guard let art = theme.art else { return CGRect(x: 110, y: 170, width: 170, height: 128) }
        if art.width > 300 { return CGRect(x: 100, y: 196, width: 220, height: 166) }
        return CGRect(x: min(max(art.x - 105, 0), 180), y: min(max(art.y - 79, 0), 196), width: 210, height: 158)
    }
}

/// The kite over the hills, as an example of what can be made.
private struct HeroSky: View {
    let maker: ThemeMaker
    @State private var sky = SkyTheme(.own(OwnTheme(id: "hero", hue: 196)))

    var body: some View {
        ThemeSample(theme: sky, crop: CGRect(x: 20, y: 66, width: 350, height: 298), minute: 560)
            .overlay {
                LinearGradient(
                    stops: [
                        .init(color: Color(hex: 0x081238, opacity: 0.3), location: 0),
                        .init(color: Color(hex: 0x081238, opacity: 0.16), location: 0.4),
                        .init(color: Color(hex: 0x081238, opacity: 0), location: 0.55),
                    ], startPoint: .top, endPoint: .bottom)
            }
            .onAppear {
                guard let picture = maker.drawing(.kite).flatMap(ThemePicture.init(drawing:)) else { return }
                let art = SampleArt.kite.art("hero", aspect: picture.aspect)
                sky = SkyTheme(.own(OwnTheme(id: "hero", hue: 196, art: art)), picture: picture.image)
            }
    }
}

private struct SampleRow: View {
    let maker: ThemeMaker
    let tile: Color
    let pick: (SampleArt) -> Void

    var body: some View {
        HStack(alignment: .top, spacing: 10) {
            ForEach(SampleArt.allCases, id: \.self) { sample in
                Button {
                    pick(sample)
                } label: {
                    VStack(spacing: 6) {
                        RoundedRectangle(cornerRadius: 20).fill(tile).frame(height: 92)
                            .overlay {
                                if let image = maker.drawing(sample) {
                                    let fill = sample == .village
                                    Image(nsImage: image).resizable()
                                        .aspectRatio(contentMode: fill ? .fill : .fit)
                                        .padding(fill ? 0 : 10)
                                }
                            }
                            .clipShape(.rect(cornerRadius: 20))
                        Text(sample.name(maker.preferences.language)).type(14, line: 18)
                            .multilineTextAlignment(.center)
                    }
                    .frame(maxWidth: .infinity)
                }
                .buttonStyle(PagePressStyle())
            }
        }
    }
}

// MARK: The editor

private struct ThemeEditor: View {
    @Bindable var maker: ThemeMaker
    @Environment(\.pagePalette) private var palette
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.typeface) private var typeface
    @State private var isPicking = false
    @State private var isDropping = false

    private static let stageHeight = 408.0

    var body: some View {
        let language = maker.preferences.language
        VStack(spacing: 0) {
            ZStack(alignment: .topLeading) {
                canvas(language)
                ZStack(alignment: .topLeading) {
                    if maker.draft.art == nil {
                        addButton(language)
                    } else if maker.step == .picture {
                        ThemeStage(maker: maker)
                    }
                }
                .frame(width: 390, height: Self.stageHeight, alignment: .topLeading)
                .contentShape(.rect)
                .clipped()
                .onDrop(of: [.image], isTargeted: $isDropping, perform: drop)
                BackButton(language: language) { maker.screen = .list }.foregroundStyle(.white)
            }
            .frame(width: 390, height: Self.stageHeight, alignment: .topLeading)
            panel(language)
                .background(palette.background, in: .rect(topLeadingRadius: 28, topTrailingRadius: 28))
        }
        .foregroundStyle(palette.ink)
        .background(palette.background)
        .fileImporter(isPresented: $isPicking, allowedContentTypes: [.image]) { result in
            if case .success(let file) = result { Task { await maker.use(file: file) } }
        }
    }

    // MARK: The canvas

    private func canvas(_ language: Language) -> some View {
        var style = SkyStyle(crop: CGRect(x: 0, y: 0, width: 390, height: 430))
        style.showsPill = false
        style.showsPath = maker.draft.art != nil
        style.showsLabels = false
        style.showsMoon = false
        let place = maker.preferences.home
        let serial = place.local(at: Date.now.timeIntervalSince1970 / 60).serial
        return SkyView(
            serial: serial, minute: maker.minute, place: place, theme: maker.sky, language: language, style: style,
            showsTithi: false, isLive: true
        )
        .frame(width: 390, height: 430)
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.8), value: maker.minute)
        .overlay(alignment: .top) { if let day = PatroCalendar.day(serial) { dates(DayText(day, language)) } }
        .overlay(alignment: .bottom) {
            if let note = note(language) {
                Text(note).type(14.5, line: 20).foregroundStyle(.white)
                    .shadow(color: Color(hex: 0x0A1436, opacity: 0.6), radius: 3)
                    .padding(.bottom, 26)
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    private func note(_ language: Language) -> String? {
        guard maker.step == .picture, let art = maker.draft.art else { return nil }
        if !maker.hasMoved {
            return language("तान्दा सर्छ, कुनाबाट ठूलो सानो हुन्छ", "Drag to move, pull a corner to resize")
        }
        let hidesDate = art.y - art.height / 2 < 168 && art.x + art.width * 0.4 > 20 && !art.isSoft
        return hidesDate ? language("तस्बिर मितिको पछाडि पर्‍यो", "The picture is behind the date") : nil
    }

    private func dates(_ text: DayText) -> some View {
        HStack(alignment: .bottom) {
            VStack(alignment: .leading, spacing: 0) {
                Text(text.main.day).type(88, .semibold, line: 80)
                Text(text.main.monthYear).type(20, .semibold, line: 25)
                Text(text.main.weekday).type(16, line: 20)
            }
            Spacer(minLength: 8)
            VStack(alignment: .trailing, spacing: 0) {
                Text(text.second.day).type(52, .medium, line: 50)
                Text(text.second.monthYear).type(20, .semibold, line: 25)
                Text(text.second.weekday).type(16, line: 20)
            }
        }
        .foregroundStyle(.white)
        .padding(.horizontal, 25)
        .padding(.top, 60)
    }

    private func addButton(_ language: Language) -> some View {
        Button {
            isPicking = true
        } label: {
            VStack(spacing: 8) {
                LineIcon(
                    "M12 16V4.5M7 9l5-5 5 5M4.5 15.5V18a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2v-2.5", box: 24, width: 2
                )
                .frame(width: 34, height: 34)
                Text(language("तस्बिर राख्नुहोस्", "Add a picture")).type(18, .bold).minimumScaleFactor(0.8)
            }
            .padding(.horizontal, 10)
            .frame(width: 200, height: 132)
            .foregroundStyle(.white)
            .background(Color(hex: 0x0A1436, opacity: isDropping ? 0.62 : 0.42), in: .rect(cornerRadius: 26))
            .overlay {
                RoundedRectangle(cornerRadius: 26)
                    .strokeBorder(.white, style: StrokeStyle(lineWidth: 2, dash: isDropping ? [] : [7, 5]))
            }
        }
        .buttonStyle(PagePressStyle())
        .padding(.leading, 95)
        .padding(.top, 222)
    }

    private func drop(_ providers: [NSItemProvider]) -> Bool {
        guard let provider = providers.first(where: { $0.hasItemConformingToTypeIdentifier(UTType.image.identifier) })
        else { return false }
        _ = provider.loadDataRepresentation(for: .image) { data, _ in
            Task { @MainActor in await maker.use(data) }
        }
        return true
    }

    // MARK: The controls

    private func panel(_ language: Language) -> some View {
        VStack(spacing: 0) {
            PageSegments(
                title: language("चरण", "Steps"),
                options: [
                    .init(value: .picture, label: language("तस्बिर", "Picture")),
                    .init(value: .colors, label: language("रङ", "Colours")),
                    .init(value: .name, label: language("नाम", "Name")),
                ], selection: $maker.step)
            ScrollView {
                ZStack(alignment: .top) {
                    switch maker.step {
                    case .picture: if maker.draft.art == nil { start(language) } else { picture(language) }
                    case .colors: colors(language)
                    case .name: name(language)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .top)
                .padding(.top, 12)
                .transition(.opacity)
            }
            .scrollBounceBehavior(.basedOnSize)
            .animation(reduceMotion ? nil : .easeOut(duration: 0.25), value: maker.step)
            HStack(spacing: 12) {
                PageSegments(
                    title: language("दिनको समय", "Time of day"),
                    options: Self.times.map { .init(value: $0.minute, label: $0.name(language), icon: $0.icon) },
                    selection: time
                )
                .frame(width: 160)
                next(language)
            }
            .padding(.top, 8)
            .padding(.bottom, 18)
        }
        .padding(.horizontal, 19)
        .padding(.top, 14)
    }

    private func next(_ language: Language) -> some View {
        let isOff = maker.step == .name && !maker.canSave
        let title =
            switch maker.step {
            case .picture: language("अब रङ", "Next: colours")
            case .colors: language("अब नाम", "Next: name")
            case .name: language("थिम राख्नुहोस्", "Save theme")
            }
        return Button {
            switch maker.step {
            case .picture: maker.step = .colors
            case .colors: maker.step = .name
            case .name: maker.save()
            }
        } label: {
            Text(title).type(17.5, .bold).minimumScaleFactor(0.75).lineLimit(1).padding(.top, 4).padding(.horizontal, 8)
                .frame(maxWidth: .infinity).frame(height: 54)
                .foregroundStyle(isOff ? palette.mute : .white)
                .background(isOff ? palette.selected : palette.accent, in: .rect(cornerRadius: 18))
        }
        .buttonStyle(PagePressStyle())
        .keyboardShortcut(.defaultAction)
        .disabled(isOff)
    }

    private struct Time {
        let minute: Double
        let ne: String
        let en: String
        let icon: String

        func name(_ language: Language) -> String { language(ne, en) }
    }

    private static let times = [
        Time(
            minute: 435, ne: "बिहान", en: "Morning",
            icon: "M12 5v3M4 17h16M7.5 17a4.5 4.5 0 0 1 9 0M5.5 10.5L7 12M18.5 10.5L17 12M9.8 6.8L12 4.6l2.2 2.2"),
        Time(
            minute: 700, ne: "दिउँसो", en: "Midday",
            icon: "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8M12 3v1.5M12 19.5V21M3 12h1.5M19.5 12H21M5.6 5.6l1.1 1.1"
                + "M17.3 17.3l1.1 1.1M18.4 5.6l-1.1 1.1M6.7 17.3l-1.1 1.1"),
        Time(
            minute: 1018, ne: "साँझ", en: "Evening",
            icon: "M12 4.5v3.5M4 17h16M7.5 17a4.5 4.5 0 0 1 9 0M5.5 10.5L7 12M18.5 10.5L17 12M9.8 6.2L12 8.4l2.2-2.2"),
        Time(minute: 1260, ne: "राति", en: "Night", icon: "M19.5 14.5A8 8 0 1 1 9.5 4.5a6.5 6.5 0 0 0 10 10z"),
    ]

    private var time: Binding<Double> {
        Binding {
            Self.times.min { abs($0.minute - maker.minute) < abs($1.minute - maker.minute) }?.minute ?? 700
        } set: {
            maker.minute = $0
        }
    }

    private func heading(_ text: String) -> some View {
        Text(text).type(16, .semibold, line: 22).frame(maxWidth: .infinity, alignment: .leading)
    }

    private func start(_ language: Language) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            heading(language("वा यीमध्ये एउटाबाट सुरु गर्नुहोस्", "Or start with one of these"))
                .padding(EdgeInsets(top: 4, leading: 4, bottom: 10, trailing: 4))
            SampleRow(maker: maker, tile: palette.bar) { maker.use($0) }
            Text(
                language(
                    "पृष्ठभूमि नभएको तस्बिर आकाशमा उभिन्छ। फोटोका किनार आफैँ आकाशमा मिल्छन्।",
                    "A cut-out picture stands in the sky. A photo melts into it with soft edges.")
            )
            .font(typeface.font(14.5))
            .fixedSize(horizontal: false, vertical: true)
            .foregroundStyle(palette.mute)
            .padding(EdgeInsets(top: 14, leading: 4, bottom: 4, trailing: 4))
        }
    }

    private func picture(_ language: Language) -> some View {
        VStack(spacing: 10) {
            HStack(spacing: 12) {
                LineIcon(Self.frame, box: 24, width: 2).frame(width: 18, height: 18)
                PageSlider(
                    title: language("तस्बिरको आकार", "Picture size"), value: art(\.width, 200), range: 40...620,
                    track: [palette.selected, palette.selected])
                LineIcon(Self.frame, box: 24, width: 2).frame(width: 28, height: 28)
            }
            .foregroundStyle(palette.mute)
            PageSegments(
                title: language("कहाँ राख्ने", "Where it stands"),
                options: [
                    .init(value: true, label: language("अगाडि", "In front")),
                    .init(value: false, label: language("डाँडापछाडि", "Behind the hills")),
                ], selection: art(\.isInFront, true))
            HStack(spacing: 10) {
                PageSwitch(title: language("नरम किनार", "Soft edges"), isOn: art(\.isSoft, false))
                PageSwitch(title: language("ठाउँको दृश्य", "Skyline"), isOn: $maker.draft.showsSkyline)
            }
            HStack(spacing: 0) {
                action(language("अर्को राख्ने", "Replace"), palette.link) { isPicking = true }
                action(language("बीचमा", "Centre"), palette.link) { maker.change { $0.x = 195 } }
                action(language("हटाउने", "Remove"), palette.red) { maker.removePicture() }
            }
        }
    }

    private static let frame =
        "M7 16l4-5 3 3.5 2.5-2.5 3 4M5 4.5h14A2.5 2.5 0 0 1 21.5 7v10a2.5 2.5 0 0 1-2.5 2.5H5A2.5 2.5 0 0 1 2.5 17"
        + "V7A2.5 2.5 0 0 1 5 4.5z"

    private func art<Value>(_ path: WritableKeyPath<ThemeArt, Value>, _ none: Value) -> Binding<Value> {
        Binding {
            maker.draft.art?[keyPath: path] ?? none
        } set: { value in
            maker.change { $0[keyPath: path] = value }
        }
    }

    private func action(_ title: String, _ color: Color, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title).type(15.5, .semibold).padding(.top, 4).frame(maxWidth: .infinity).frame(height: 40)
                .foregroundStyle(color)
        }
        .buttonStyle(PressStyle())
    }

    private func colors(_ language: Language) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            if maker.draft.art != nil, !maker.hues.isEmpty {
                HStack(spacing: 10) {
                    heading(language("तस्बिरकै रङ", "From your picture"))
                    ForEach(maker.hues, id: \.self) { swatch($0, 52, language) }
                }
                .padding(.vertical, 4)
            }
            heading(language("तयार रङ", "Ready colours")).padding(.vertical, 6)
            HStack(spacing: 0) {
                ForEach(Array(ThemeMaker.readyHues.enumerated()), id: \.offset) { index, hue in
                    if index > 0 { Spacer(minLength: 0) }
                    swatch(hue, 42, language)
                }
            }
            .padding(.horizontal, 6)
            heading(language("वा आफ्नै रङ", "Or any colour")).padding(.top, 12)
            PageSlider(
                title: language("आफ्नै रङ", "Any colour"), value: $maker.draft.hue, range: 0...359, track: Self.rainbow)
        }
    }

    private static let rainbow = [0xD64545, 0xC99A2E, 0x5FA838, 0x2FA38C, 0x2F7FC9, 0x6A51C9, 0xC044A0, 0xD64545]
        .map { Color(hex: $0) }

    private func swatch(_ hue: Double, _ size: Double, _ language: Language) -> some View {
        let gap = abs(hue - maker.draft.hue)
        let isOn = min(gap, 360 - gap) < 3
        let sky = ThemeColors(hue: hue).sky.day
        return Button {
            maker.draft.hue = hue
        } label: {
            Circle()
                .fill(
                    LinearGradient(
                        stops: [
                            .init(color: Color(sky.top), location: 0.28), .init(color: Color(sky.low), location: 1),
                        ],
                        startPoint: .top, endPoint: .bottom)
                )
                .frame(width: size, height: size)
                .overlay { if isOn { Circle().inset(by: -4.5).stroke(palette.accent, lineWidth: 3) } }
        }
        .buttonStyle(PagePressStyle())
        .accessibilityLabel(language("रङ ", "Colour ") + Names.number(Int(hue), language))
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }

    private func name(_ language: Language) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            NameField(maker: maker, prompt: language("नाम, जस्तै मेरो गाउँ", "Name, such as My village"))
            HStack(spacing: 8) {
                LineIcon(
                    "M7 10.5V8a5 5 0 0 1 10 0v2.5M6.5 10.5h11A1.5 1.5 0 0 1 19 12v7a1.5 1.5 0 0 1-1.5 1.5h-11"
                        + "A1.5 1.5 0 0 1 5 19v-7a1.5 1.5 0 0 1 1.5-1.5z", box: 24, width: 2
                )
                .frame(width: 20, height: 20)
                Text(language("तपाईं मात्र। अरूले देख्दैनन्।", "Only you. Nobody else sees it.")).type(15, line: 20)
                    .padding(.top, 3)
            }
            .foregroundStyle(palette.mute)
            .padding(.horizontal, 6)
        }
        .padding(.top, 4)
    }
}

private struct NameField: View {
    @Bindable var maker: ThemeMaker
    let prompt: String
    @Environment(\.typeface) private var typeface
    @Environment(\.pagePalette) private var palette
    @FocusState private var isFocused: Bool

    var body: some View {
        TextField(prompt, text: $maker.draft.name, prompt: Text(prompt).foregroundStyle(palette.mute))
            .textFieldStyle(.plain)
            .font(typeface.font(19, .semibold))
            .padding(.horizontal, 18)
            .padding(.top, 5)
            .frame(height: 54)
            .background(palette.bar, in: .rect(cornerRadius: 17))
            .focused($isFocused)
            .onAppear { isFocused = true }
            .onChange(of: maker.draft.name) { _, name in
                if name.count > ThemeMaker.nameLength { maker.draft.name = String(name.prefix(ThemeMaker.nameLength)) }
            }
    }
}

/// The picture's frame, to drag and to pull by its corners.
private struct ThemeStage: View {
    let maker: ThemeMaker
    @Environment(\.pagePalette) private var palette
    @State private var start: ThemeArt?
    @FocusState private var isFocused: Bool

    private static let space = NamedCoordinateSpace.named("stage")

    var body: some View {
        if let art = maker.draft.art {
            let box = CGRect(
                x: art.x - art.width / 2, y: art.y - art.height / 2, width: art.width, height: art.height)
            ZStack(alignment: .topLeading) {
                Color.clear.contentShape(.rect).gesture(move(art)).simultaneousGesture(pinch(art))
                if maker.isCentred {
                    Rectangle().fill(.white.opacity(0.85)).frame(width: 2).padding(.leading, 194)
                }
                RoundedRectangle(cornerRadius: 6)
                    .stroke(.white, style: StrokeStyle(lineWidth: 2, dash: [7, 5]))
                    .frame(width: box.width, height: box.height)
                    .offset(x: box.minX, y: box.minY)
                    .allowsHitTesting(false)
                ForEach(0..<4) { corner in
                    let isRight = corner % 2 == 1
                    let isLow = corner > 1
                    // Held inside the canvas, so that a large picture can still be made smaller.
                    let x = isRight ? min(box.maxX, 376) : max(box.minX, 14)
                    let y = isLow ? min(box.maxY, 394) : max(box.minY, 66)
                    Circle().fill(.white).frame(width: 18, height: 18)
                        .background { Circle().fill(palette.accent).frame(width: 24, height: 24) }
                        .shadow(color: Color(hex: 0x0A1024, opacity: 0.4), radius: 4, y: 2)
                        .frame(width: 44, height: 44)
                        .contentShape(.circle)
                        .pointerStyle(
                            .frameResize(
                                position: isLow
                                    ? (isRight ? .bottomTrailing : .bottomLeading)
                                    : (isRight ? .topTrailing : .topLeading))
                        )
                        .gesture(pull(art))
                        .offset(x: x - 22, y: y - 22)
                }
            }
            .coordinateSpace(Self.space)
            .focusable()
            .focused($isFocused)
            .focusEffectDisabled()
            .onAppear { isFocused = true }
            .onKeyPress(phases: [.down, .repeat], action: press)
            .accessibilityElement()
            .accessibilityLabel(
                maker.preferences.language("तस्बिर। बाण कुञ्जीले सार्छ।", "The picture. The arrow keys move it."))
        }
    }

    private func move(_ art: ThemeArt) -> some Gesture {
        DragGesture(minimumDistance: 1, coordinateSpace: Self.space)
            .onChanged { drag in
                isFocused = true
                let from = start ?? art
                start = from
                maker.drag(from: from, by: drag.translation)
            }
            .onEnded { _ in end() }
    }

    private func pull(_ art: ThemeArt) -> some Gesture {
        DragGesture(minimumDistance: 1, coordinateSpace: Self.space)
            .onChanged { drag in
                let from = start ?? art
                start = from
                maker.resize(from: from, pull: drag.startLocation, to: drag.location)
            }
            .onEnded { _ in end() }
    }

    private func pinch(_ art: ThemeArt) -> some Gesture {
        MagnifyGesture()
            .onChanged { pinch in
                let from = start ?? art
                start = from
                maker.change { $0.width = from.width * pinch.magnification }
            }
            .onEnded { _ in end() }
    }

    private func end() {
        start = nil
        maker.endDrag()
    }

    private func press(_ key: KeyPress) -> KeyPress.Result {
        switch key.key {
        case .leftArrow: maker.change { $0.x -= 4 }
        case .rightArrow: maker.change { $0.x += 4 }
        case .upArrow: maker.change { $0.y -= 4 }
        case .downArrow: maker.change { $0.y += 4 }
        case "+", "=": maker.change { $0.width *= 1.06 }
        case "-": maker.change { $0.width *= 0.94 }
        default: return .ignored
        }
        return .handled
    }
}

// MARK: A finished theme

private struct ThemeCard: View {
    let maker: ThemeMaker
    let theme: OwnTheme
    let sky: SkyTheme
    @Environment(\.pagePalette) private var palette

    var body: some View {
        let language = maker.preferences.language
        let isOn = maker.themes.current.theme.id == theme.id
        ScrollView {
            VStack(spacing: 0) {
                mock(language).padding(.top, 44)
                Text(theme.name).type(30, .bold, line: 38).minimumScaleFactor(0.6).lineLimit(1).padding(.top, 26)
                    .accessibilityAddTraits(.isHeader)
                Text(language("तपाईंले बनाएको, तपाईं मात्रका लागि", "Made by you, only for you")).type(16, line: 22)
                    .foregroundStyle(palette.mute)
                Button {
                    if !isOn { maker.use(theme) }
                } label: {
                    Text(isOn ? language("यही चलिरहेको छ", "In use now") : language("यो थिम चलाउनुहोस्", "Use this theme"))
                        .type(18.5, .bold).padding(.top, 4)
                        .frame(maxWidth: .infinity).frame(height: 56)
                        .foregroundStyle(isOn ? palette.mute : .white)
                        .background(isOn ? palette.selected : palette.accent, in: .rect(cornerRadius: 19))
                }
                .buttonStyle(PagePressStyle())
                .padding(.top, 28)
                HStack(spacing: 8) {
                    action(language("सच्याउने", "Edit"), palette.ink) { maker.edit(theme) }
                    action(language("मेटाउने", "Delete"), palette.red) { maker.delete(theme) }
                }
                .padding(.top, 10)
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 24)
        }
        .scrollBounceBehavior(.basedOnSize)
        .overlay(alignment: .topLeading) { BackButton(language: language) { maker.screen = .list } }
        .foregroundStyle(palette.ink)
        .background(palette.page)
    }

    private func action(_ title: String, _ color: Color, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title).type(16, .semibold).padding(.top, 4).padding(.horizontal, 18).frame(height: 44)
                .foregroundStyle(color)
        }
        .buttonStyle(PressStyle())
    }

    /// The calendar wearing the theme.
    private func mock(_ language: Language) -> some View {
        let place = maker.preferences.home
        let today = place.local(at: Date.now.timeIntervalSince1970 / 60).serial
        return VStack(spacing: 0) {
            ThemeSample(theme: sky, crop: CGRect(x: 0, y: 0, width: 390, height: 436), minute: 1000)
                .frame(height: 266)
                .padding(.bottom, -16)
            VStack(alignment: .leading, spacing: 6) {
                if let day = PatroCalendar.day(today) {
                    Text(DayText(day, language).main.monthYear).type(17, .bold, line: 22).padding(.horizontal, 6)
                    days(from: today - day.weekday - 7, today: today, language)
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 12)
            .padding(.top, 16)
            .background(palette.background, in: .rect(topLeadingRadius: 20, topTrailingRadius: 20))
        }
        .overlay(alignment: .top) {
            if let day = PatroCalendar.day(today) { dates(DayText(day, language)) }
        }
        .frame(width: 238, height: 436)
        .clipShape(.rect(cornerRadius: 38))
        .background {
            RoundedRectangle(cornerRadius: 45).fill(Color(hex: 0x101A3C)).padding(-7)
                .shadow(color: Color(hex: 0x0A1024, opacity: 0.36), radius: 26, y: 20)
        }
        .rotationEffect(.degrees(-2.5))
        .accessibilityHidden(true)
    }

    private func dates(_ text: DayText) -> some View {
        HStack(alignment: .bottom) {
            VStack(alignment: .leading, spacing: 0) {
                Text(text.main.day).type(58, .semibold, line: 54)
                Text(text.main.monthYear).type(14, .semibold, line: 18)
            }
            Spacer(minLength: 0)
            VStack(alignment: .trailing, spacing: 0) {
                Text(text.second.day).type(34, .medium, line: 34)
                Text(text.second.monthYear).type(14, .semibold, line: 18)
            }
        }
        .foregroundStyle(.white)
        .padding(.horizontal, 18)
        .padding(.top, 30)
    }

    private func days(from first: Int, today: Int, _ language: Language) -> some View {
        Grid(horizontalSpacing: 0, verticalSpacing: 0) {
            ForEach(0..<3) { week in
                GridRow {
                    ForEach(0..<7) { weekday in
                        let serial = first + week * 7 + weekday
                        if let day = PatroCalendar.day(serial) {
                            let isToday = serial == today
                            Text(DayText(day, language).main.day).type(17, .semibold, line: 28).padding(.top, 4)
                                .frame(maxWidth: .infinity).frame(height: 34)
                                .foregroundStyle(
                                    isToday ? .white : maker.preferences.isRed(day) ? palette.red : palette.ink
                                )
                                .background(isToday ? palette.accent : .clear, in: .rect(cornerRadius: 11))
                        }
                    }
                }
            }
        }
    }
}
