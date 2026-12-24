import PatroCalendar
import PatroUI
import SwiftUI

public struct SettingsView: View {
    @Bindable var model: SettingsModel
    /// What the picker's search starts with, for pictures of it.
    var placeQuery = ""
    @Environment(\.colorScheme) private var scheme

    public init(model: SettingsModel) { self.model = model }

    public var body: some View {
        let palette = SettingsPalette.of(scheme, model.preferences.themes.current)
        let language = model.preferences.language
        VStack(spacing: 0) {
            Text(model.pane.title(language)).type(16, .bold).padding(.top, 3).frame(height: 46)
                .accessibilityAddTraits(.isHeader)
            tabs(palette, language)
            Group {
                switch model.pane {
                case .general: GeneralPane(model: model, preferences: model.preferences)
                case .bar: BarPane(model: model, preferences: model.preferences)
                case .calendar: CalendarPane(preferences: model.preferences, now: model.now)
                case .places:
                    PlacesPane(preferences: model.preferences, now: model.now, query: placeQuery).id(model.openings)
                case .about: AboutPane(language: language, openPage: model.openPage)
                }
            }
            .padding(.horizontal, 24)
            .padding(.vertical, 18)
        }
        .frame(width: SettingsPane.width)
        .frame(maxHeight: .infinity, alignment: .top)
        .foregroundStyle(palette.ink)
        .background(palette.background)
        .environment(\.settingsPalette, palette)
        .environment(\.typeface, model.preferences.typeface)
    }

    private func tabs(_ palette: SettingsPalette, _ language: Language) -> some View {
        let index = SettingsPane.allCases.firstIndex(of: model.pane) ?? 0
        return ZStack(alignment: .topLeading) {
            RoundedRectangle(cornerRadius: 12).fill(palette.well)
                .frame(width: 86, height: 54)
                .offset(x: Double(index) * 90 + 2)
                .animation(.spring(duration: 0.3, bounce: 0.15), value: index)
            HStack(spacing: 0) {
                ForEach(SettingsPane.allCases, id: \.self) { pane in
                    let isOn = pane == model.pane
                    Button {
                        model.stopRecording()
                        model.pane = pane
                    } label: {
                        VStack(spacing: 3) {
                            LineIcon(pane.icon, box: pane == .general ? 24 : 22).frame(width: 22, height: 22)
                            Text(pane.title(language)).type(13.5, isOn ? .bold : .medium, line: 17)
                        }
                        .foregroundStyle(isOn ? palette.hot : palette.mute)
                        .frame(width: 90, height: 54)
                        .contentShape(.rect)
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(isOn ? .isSelected : [])
                }
            }
        }
        .accessibilityElement(children: .contain)
        .frame(maxWidth: .infinity)
        .frame(height: 62, alignment: .top)
        .overlay(alignment: .bottom) { palette.line.frame(height: 1) }
    }
}

private struct GeneralPane: View {
    let model: SettingsModel
    @Bindable var preferences: Preferences
    @Environment(\.settingsPalette) private var palette

    var body: some View {
        let language = preferences.language
        VStack(spacing: 16) {
            if let isSignedIn = model.isSignedIn {
                SyncCard(
                    preferences: preferences, isSignedIn: isSignedIn, isWaiting: model.account?.isWaiting == true,
                    action: model.signUp)
            }
            SettingsBox {
                ThemePicker(preferences: preferences) { model.openPage(.themes) }
                let font = language("अक्षर", "Font")
                SettingsRow(title: font) {
                    SegmentedChoice(
                        title: font, width: 340,
                        options: Typeface.allCases.map { .init(value: $0, label: $0.label, typeface: $0) },
                        selection: $preferences.typeface)
                }
                let look = language("उज्यालो वा अँध्यारो", "Light or dark")
                SettingsRow(title: look) {
                    SegmentedChoice(
                        title: look, width: 270,
                        options: [
                            .init(value: .auto, label: language("Mac जस्तै", "Like the Mac")),
                            .init(value: .light, label: language("उज्यालो", "Light")),
                            .init(value: .dark, label: language("अँध्यारो", "Dark")),
                        ], selection: $preferences.look)
                }
            }
            SettingsBox {
                let languageTitle = language("भाषा", "Language")
                SettingsRow(title: languageTitle) {
                    SegmentedChoice(
                        title: languageTitle, width: 200,
                        options: [.init(value: .nepali, label: "नेपाली"), .init(value: .english, label: "English")],
                        selection: $preferences.language)
                }
                SwitchRow(
                    title: language("Mac खोल्दा आफैँ सुरु हुने", "Open at login"),
                    isOn: Binding(get: { model.opensAtLogin }, set: { model.setOpensAtLogin($0) }))
                SettingsRow(
                    title: language("किबोर्डबाट खोल्ने", "Keyboard shortcut"),
                    note: model.isShortcutTaken
                        ? language("यो सर्टकट अर्कै एपले चलाइरहेको छ", "Another app is using that shortcut")
                        : language("जुनसुकै एपबाट पात्रो खोल्नुहोस्", "Open the calendar from any app")
                ) { recorder(language) }
            }
        }
        // Every font has a sample here, so all of them load.
        .onAppear { for face in Typeface.allCases { face.register() } }
    }

    private func recorder(_ language: Language) -> some View {
        Button(action: model.startRecording) {
            Group {
                if model.isRecording {
                    Text(language("कुञ्जी थिच्नुहोस्", "Press keys")).type(14.5, .semibold).padding(.top, 3)
                } else {
                    Text(preferences.shortcut.label).font(.system(size: 14.5, weight: .semibold))
                }
            }
            .padding(.horizontal, 14)
            .frame(minWidth: 108)
            .frame(height: 30)
            .background(palette.well, in: .rect(cornerRadius: 9))
            .overlay {
                if model.isRecording {
                    RoundedRectangle(cornerRadius: 9).inset(by: -1).stroke(palette.hot, lineWidth: 2)
                }
            }
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(language("नयाँ सर्टकट राख्नुहोस्", "Set a new shortcut"))
        .accessibilityValue(preferences.shortcut.label)
    }
}

private struct BarPane: View {
    let model: SettingsModel
    @Bindable var preferences: Preferences
    private var now: Date { model.now }
    @Environment(\.settingsPalette) private var palette

    var body: some View {
        let language = preferences.language
        VStack(spacing: 16) {
            preview
            SettingsBox {
                ForEach(BarText.allCases, id: \.self) { choice($0, language) }
            }
            SettingsBox {
                let title = language("आइकन", "Icon")
                SettingsRow(
                    title: title, note: language("चन्द्रमा आजको तिथिअनुसार बदलिन्छ", "The moon follows tonight’s tithi")
                ) {
                    // Without any text the icon has to stay.
                    let icons: [BarIcon] = preferences.barText == .none ? [.moon, .day] : BarIcon.allCases
                    SegmentedChoice(
                        title: title, width: Double(icons.count) * 266 / 3 + 4,
                        options: icons.map { .init(value: $0, label: label($0, language)) },
                        selection: Binding(get: { preferences.shownIcon }, set: { preferences.barIcon = $0 }))
                }
            }
        }
    }

    private func label(_ icon: BarIcon, _ language: Language) -> String {
        switch icon {
        case .moon: language("चन्द्रमा", "Moon")
        case .day: language("गते", "Day")
        case .none: language("नराख्ने", "None")
        }
    }

    private var preview: some View {
        let content = BarContent(preferences, at: now)
        return LinearGradient(
            colors: [Color(hex: 0x2C55A8), Color(hex: 0x7FA6DC)], startPoint: .top, endPoint: .bottom
        )
        .frame(height: 74)
        .overlay(alignment: .top) {
            HStack(spacing: 12) {
                Spacer()
                HStack(spacing: 7) {
                    switch preferences.shownIcon {
                    case .moon: Image(nsImage: BarImage.moon(elongation: content.elongation))
                    case .day: Image(nsImage: BarImage.day(content.day, typeface: preferences.typeface))
                    case .none: EmptyView()
                    }
                    if !content.text.isEmpty { Text(content.text).type(15, .semibold).padding(.top, 3) }
                }
                .padding(.horizontal, 9)
                .frame(height: 26)
                .background(.white.opacity(0.24), in: .rect(cornerRadius: 7))
                Text(now, format: .dateTime.weekday().day().month().hour().minute())
                    .font(.system(size: 13.5, weight: .medium))
            }
            .padding(.horizontal, 14)
            .frame(height: 34)
            .foregroundStyle(.white)
            .background(Color(hex: 0x0C163A, opacity: 0.42))
        }
        .clipShape(.rect(cornerRadius: 12))
        .accessibilityHidden(true)
    }

    private func choice(_ text: BarText, _ language: Language) -> some View {
        let isOn = preferences.barText == text
        let (title, sample) = describe(text, language)
        return Button {
            // A time needs a place first.
            if text == .time, preferences.other == nil { model.pane = .places } else { preferences.barText = text }
        } label: {
            HStack(spacing: 12) {
                Circle().strokeBorder(isOn ? palette.accent : palette.off, lineWidth: isOn ? 6 : 2)
                    .frame(width: 18, height: 18)
                    .animation(.easeInOut(duration: 0.18), value: isOn)
                Text(title).type(16, .medium).padding(.top, 2)
                Spacer()
                Text(sample).type(14.5).foregroundStyle(palette.mute).padding(.top, 2)
            }
            .padding(.horizontal, 14)
            .frame(height: 46)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }

    private func describe(_ text: BarText, _ language: Language) -> (String, String) {
        let instant = now.timeIntervalSince1970 / 60
        let nepal = Place.kathmandu.local(at: instant)
        let day = PatroCalendar.day(preferences.home.local(at: instant).serial)
        let date = day.map { Names.number($0.day, language) + " " + Names.month($0.month, language) } ?? ""
        switch text {
        case .date: return (language("मिति", "Date"), date)
        case .tithi:
            let tithi = Names.tithi(Astronomy.tithiIndex(nepal.serial, minute: nepal.minute), language)
            return (language("मिति र तिथि", "Date and tithi"), date + ", " + tithi)
        case .time:
            return (
                language("अर्को ठाउँको समय", "Time in another place"),
                preferences.other.map { BarContent.time($0, instant, language) }
                    ?? language("पहिले ठाउँ छान्नुहोस्", "Pick a place first")
            )
        case .none: return (language("आइकन मात्र", "Icon only"), language("सबैभन्दा कम ठाउँ", "Takes the least room"))
        }
    }
}

private struct CalendarPane: View {
    @Bindable var preferences: Preferences
    let now: Date
    @Environment(\.settingsPalette) private var palette

    var body: some View {
        let language = preferences.language
        VStack(spacing: 16) {
            week(language)
            SettingsBox {
                SwitchRow(
                    title: language("तिथि", "Tithi"),
                    note: language("सप्तमी, अष्टमी, एकादशी र चन्द्रमा", "Saptami, Ashtami, Ekadashi and the moon"),
                    isOn: $preferences.showsTithi)
                SwitchRow(
                    title: language("चाडपर्व र बिदा", "Festivals and holidays"),
                    note: language("रातो रङ र पर्वको नाम", "Red days and festival names"),
                    isOn: $preferences.showsHolidays)
                SwitchRow(
                    title: language("अङ्ग्रेजी मिति", "Nepali date"),
                    note: language("नेपाली मितिको छेउमा", "Beside the English date"), isOn: $preferences.showsSecondDate)
            }
        }
    }

    private func week(_ language: Language) -> some View {
        let today = preferences.home.local(now).serial
        let start = today - (PatroCalendar.day(today)?.weekday ?? 0)
        return SettingsBox {
            HStack(spacing: 0) {
                ForEach(0..<7, id: \.self) { i in
                    if let day = PatroCalendar.day(start + i) { cell(day, isToday: start + i == today, language) }
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 10)
        }
        .accessibilityHidden(true)
    }

    private func cell(_ day: PatroDay, isToday: Bool, _ language: Language) -> some View {
        let text = DayText(day, language)
        let isKey = Names.isKeyTithi(day.tithiIndex)
        return VStack(spacing: 0) {
            HStack(alignment: .firstTextBaseline, spacing: 0) {
                Text(text.main.day).type(21, .semibold)
                Text(text.second.day).type(13).fixedSize()
                    .opacity(preferences.showsSecondDate ? 1 : 0)
                    .frame(width: preferences.showsSecondDate ? 21 : 0)
                    .animation(.easeInOut(duration: 0.3), value: preferences.showsSecondDate)
            }
            .frame(height: 28)
            Text(Names.tithi(day.tithiIndex, language)).type(13, line: 18, condensed: true)
                .environment(\.typeface, preferences.typeface.forTithi(in: language))
                .foregroundStyle(isToday ? .white : isKey ? palette.gold : palette.mute)
                .opacity(preferences.showsTithi ? 1 : 0)
                .animation(.easeInOut(duration: 0.2), value: preferences.showsTithi)
        }
        .padding(.top, 6)
        .frame(maxWidth: .infinity)
        .frame(height: 62, alignment: .top)
        .foregroundStyle(isToday ? .white : preferences.isRed(day) ? palette.red : palette.ink)
        .background(isToday ? palette.accent : .clear, in: .rect(cornerRadius: 12))
    }
}

private struct PlacesPane: View {
    @Bindable var preferences: Preferences
    let now: Date
    @State private var query: String
    /// The person's places and home as the pane found them.
    @State private var yours: [Place]
    @State private var home: Place
    @State private var isFull = false
    private static let messageHeight = 34.0
    @State private var position = ScrollPosition(edge: .top)
    @Environment(\.settingsPalette) private var palette

    init(preferences: Preferences, now: Date, query: String) {
        self.preferences = preferences
        self.now = now
        _query = State(initialValue: query)
        _yours = State(initialValue: preferences.others)
        _home = State(initialValue: preferences.home)
    }

    var body: some View {
        let language = preferences.language
        VStack(spacing: 16) {
            SettingsBox {
                SwitchRow(
                    title: language("दोस्रो घडी", "Second clock"),
                    note: language(
                        "तल छानेको ठाउँको समय पनि देखाउने", "Also show the time in a place picked below"),
                    isOn: $preferences.showsSecondClock)
                if preferences.others.count > 1, let other = preferences.other {
                    let title = language("घडीमा देखिने ठाउँ", "Place on the clock")
                    SettingsRow(title: title) {
                        Menu {
                            ForEach(preferences.others) { place in
                                Button(place.clockName(language)) { preferences.show(place) }
                            }
                        } label: {
                            HStack(spacing: 6) {
                                Text(other.clockName(language)).type(15, .semibold).padding(.top, 3)
                                LineIcon("M4 6l4 4 4-4", box: 16, width: 1.8).frame(width: 14, height: 14)
                            }
                            .padding(.horizontal, 12)
                            .frame(height: 30)
                            .background(palette.well, in: .rect(cornerRadius: 9))
                        }
                        .menuStyle(.button)
                        .buttonStyle(.plain)
                        .menuIndicator(.hidden)
                        .fixedSize()
                        .accessibilityLabel(title)
                        .accessibilityValue(other.clockName(language))
                    }
                }
                if let other = preferences.other {
                    let title = language("खोल्दा देखिने ठाउँ", "Open with")
                    SettingsRow(title: title) {
                        SegmentedChoice(
                            title: title, width: 300,
                            options: [
                                .init(value: false, label: preferences.home.clockName(language)),
                                .init(value: true, label: other.clockName(language)),
                            ], selection: $preferences.opensWithOther)
                    }
                }
            }
            SettingsBox {
                search(language)
                if isFull {
                    Text(PlaceSection.full(language)).type(14, .medium).foregroundStyle(palette.hot)
                        .padding(.horizontal, 14)
                        .padding(.top, 3)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .frame(height: Self.messageHeight)
                }
                list(language)
            }
        }
    }

    private func search(_ language: Language) -> some View {
        let prompt = language("सहर वा देश खोज्नुहोस्", "Find a city or country")
        return HStack(spacing: 10) {
            LineIcon(.search, box: 17, width: 1.8).foregroundStyle(palette.mute)
            TextField(prompt, text: $query, prompt: Text(prompt).foregroundStyle(palette.mute))
                .textFieldStyle(.plain)
                .type(15.5)
                .labelsHidden()
                .padding(.top, 3)
        }
        .padding(.horizontal, 14)
        .frame(height: 44)
    }

    private func list(_ language: Language) -> some View {
        let sections = PlaceSection.list(
            query: query, here: preferences.here, yours: yours, home: home, language: language)
        let chosen = Set(preferences.others + [preferences.home])
        return ScrollView {
            LazyVStack(spacing: 0) {
                ForEach(sections) { section in
                    if let title = section.title(language) { header(title) }
                    ForEach(section.places) { row($0, language, isOn: chosen.contains($0)) }
                }
            }
            if sections.isEmpty {
                VStack(spacing: 10) {
                    Text(language("यो नामको ठाउँ भेटिएन", "No place with that name")).type(15)
                        .foregroundStyle(palette.mute)
                    if let ask = Links.ask(forPlace: query) {
                        Link(destination: ask) {
                            Text(language("यो ठाउँ थप्न भन्नुहोस्", "Ask us to add it")).type(15, .bold).padding(.top, 3)
                                .padding(.horizontal, 16)
                                .frame(height: 34)
                                .background(palette.well, in: .rect(cornerRadius: 10))
                        }
                        .buttonStyle(PressStyle())
                    }
                }
                .frame(maxWidth: .infinity)
                .padding(.top, 34)
            }
        }
        // The window keeps its height when there is a choice for the clock, or a message.
        .frame(height: (preferences.others.count > 1 ? 172 : 220) - (isFull ? Self.messageHeight + 1 : 0))
        .scrollPosition($position)
        .onChange(of: query) { position.scrollTo(edge: .top) }
    }

    private func header(_ title: String) -> some View {
        Text(title).type(12.5, .semibold).foregroundStyle(palette.mute)
            .padding(.horizontal, 14)
            .padding(.top, 6)
            .frame(maxWidth: .infinity, alignment: .leading)
            .frame(height: 24)
            .accessibilityAddTraits(.isHeader)
    }

    private func row(_ place: Place, _ language: Language, isOn: Bool) -> some View {
        Button {
            isFull = !preferences.toggle(place)
            if isFull { AccessibilityNotification.Announcement(PlaceSection.full(language)).post() }
        } label: {
            HStack(spacing: 10) {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text(place.name(language)).type(16, .semibold)
                    Text(place.country(language)).type(14).foregroundStyle(palette.mute)
                }
                .lineLimit(1)
                Spacer()
                Text(Names.clock(place.local(now).minute, language)).type(15)
                LineIcon(.check, box: 18, width: 2.3).foregroundStyle(palette.hot).opacity(isOn ? 1 : 0)
            }
            .padding(.horizontal, 14)
            .padding(.top, 3)
            .frame(height: 44)
            .background(isOn ? palette.pick : .clear)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }
}

private struct AboutPane: View {
    let language: Language
    let openPage: (Page) -> Void
    @Environment(\.settingsPalette) private var palette

    var body: some View {
        let version = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.0"
        VStack(spacing: 0) {
            Image(nsImage: NSApplication.shared.applicationIconImage).resizable().frame(width: 104, height: 104)
                .accessibilityHidden(true)
            Text(language("पात्रो", "Patro")).type(26, .bold, line: 32).padding(.top, 12)
            Text(language("संस्करण \(Names.digits(version))", "Version \(version)")).type(14.5, line: 19)
                .foregroundStyle(palette.mute)
            Text(language("सबैका लागि खुला र निःशुल्क नेपाली पात्रो", "A free and open source Nepali calendar"))
                .type(15.5, line: 20)
                .padding(.top, 8)
            SettingsBox {
                page(
                    .share, "M20.5 3.5L10 14M20.5 3.5L14 20.5L10 14L3.5 10z",
                    language("साथीलाई पठाउनुहोस्", "Share with a friend"),
                    language("आजको पाना र पात्रोको लिङ्क", "Today’s page, with a link to Patro"))
                page(
                    .devices,
                    "M5 4.5h12A1.5 1.5 0 0 1 18.5 6v2M3.5 13V6A1.5 1.5 0 0 1 5 4.5M1.5 16.5h11M16 11h4.5a1.5 1.5 0 0 1 1.5 1.5V19a1.5 1.5 0 0 1-1.5 1.5H16a1.5 1.5 0 0 1-1.5-1.5v-6.5A1.5 1.5 0 0 1 16 11z",
                    language("अरू उपकरणमा पात्रो", "Patro on your other devices"),
                    language("फोन, Mac, वेब। राख्ने तरिका हेर्नुहोस्", "Phone, Mac or web. See how to add it"))
                page(
                    .openSource,
                    "M12 20.5S3.5 15.5 3.5 9.3A4.6 4.6 0 0 1 12 6.8a4.6 4.6 0 0 1 8.5 2.5c0 6.2-8.5 11.2-8.5 11.2zM9.8 10.2 8 12l1.8 1.8M14.2 10.2 16 12l-1.8 1.8",
                    language("पात्रो खुला स्रोत हो", "Patro is open source"),
                    language("खुला स्रोत। तपाईं पनि बनाउन सक्नुहुन्छ", "Why it matters, and how to help"))
                page(
                    .dates, "M12 3.5a8.5 8.5 0 1 0 0 17 8.5 8.5 0 0 0 0-17zM12 11v5M12 8h.01",
                    language("मिति कत्तिको पक्का छ?", "How sure are the dates?"),
                    language("कहाँ फरक पर्न सक्छ, हेर्नुहोस्", "What can differ, and why"))
                link(language("सोर्स कोड", "Source code"), Links.source)
                link(language("समस्या वा सुझाव पठाउनुहोस्", "Report a problem or an idea"), Links.issues)
            }
            .padding(.top, 20)
        }
        .padding(.top, 8)
    }

    private func page(_ page: Page, _ icon: String, _ title: String, _ note: String) -> some View {
        Button {
            openPage(page)
        } label: {
            HStack(spacing: 14) {
                LineIcon(icon, box: 24, width: 1.9).foregroundStyle(palette.hot)
                VStack(alignment: .leading, spacing: 0) {
                    Text(title).type(16, .medium, line: 20)
                    Text(note).type(13.5, line: 17).foregroundStyle(palette.mute)
                }
                Spacer(minLength: 0)
                LineIcon("M6 3l5 5-5 5", box: 16, width: 1.9).foregroundStyle(palette.mute)
            }
            .padding(.horizontal, 14)
            .padding(.top, 2)
            .frame(height: 58)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
    }

    private func link(_ title: String, _ url: URL) -> some View {
        Link(destination: url) {
            HStack {
                Text(title).type(16, .medium).padding(.top, 2)
                Spacer()
                LineIcon(.open, box: 16, width: 1.9).foregroundStyle(palette.mute)
            }
            .padding(.horizontal, 14)
            .frame(height: 46)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
    }
}
