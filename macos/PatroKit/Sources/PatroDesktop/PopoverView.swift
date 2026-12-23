import PatroCalendar
import PatroUI
import SwiftUI

public struct PopoverView: View {
    public static let size = CGSize(width: 340, height: 646)

    let model: PopoverModel
    @Environment(\.colorScheme) private var scheme

    public init(model: PopoverModel) { self.model = model }

    public var body: some View {
        let palette = Palette.of(scheme, model.preferences.themes.current)
        VStack(spacing: 0) {
            PopoverSky(model: model).frame(height: 284)
            MonthView(model: model, palette: palette).padding(.horizontal, 16).padding(.top, 6)
            Spacer(minLength: 0)
            if model.invitation?.isShown == true {
                InvitationCard(model: model, palette: palette)
            } else {
                FooterView(model: model, palette: palette)
            }
        }
        .overlay(alignment: .bottomTrailing) {
            if model.invitation?.isShown != true { MoreMenu(model: model, palette: palette) }
        }
        .overlay(alignment: .bottom) { PlaceOffer(model: model, palette: palette) }
        .frame(width: Self.size.width, height: Self.size.height)
        .foregroundStyle(palette.ink)
        .background(palette.background)
        .clipShape(.rect(cornerRadius: 14))
        .environment(\.typeface, model.preferences.typeface)
    }
}

/// Fades to a tint while pressed, so that every plain button answers the click.
struct PressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .contentShape(.rect)
            .opacity(configuration.isPressed ? 0.6 : 1)
    }
}

private struct PopoverSky: View {
    let model: PopoverModel

    var body: some View {
        let preferences = model.preferences
        let language = preferences.language
        let place = model.place
        var style = SkyStyle(crop: CGRect(x: 0, y: 59, width: 390, height: 326))
        style.pillTop = 186
        // The moon is 21 wide each way and stays under the dates.
        style.moonTop = 212
        return SkyView(
            serial: model.selected, minute: place.local(at: model.instant).minute,
            now: model.selected == model.today ? place.local(at: model.now).minute : nil, place: place,
            theme: preferences.themes.current, language: language,
            style: style,
            showsTithi: preferences.showsTithi, isLive: true, onScrub: model.scrub
        )
        .overlay(alignment: .top) {
            VStack(spacing: 6) {
                ChipRow {
                    ForEach(model.places) { chip($0, language) }
                    if preferences.other == nil { addPlace(language) }
                }
                .padding(.horizontal, 10)
                if let day = PatroCalendar.day(model.selected) {
                    dates(DayText(day, language), showsSecond: preferences.showsSecondDate)
                }
            }
            .padding(.top, 10)
        }
    }

    /// Alone, a place gives no hint that there could be more.
    private func addPlace(_ language: Language) -> some View {
        Button {
            model.openSettings(.places)
        } label: {
            LineIcon("M12 5v14M5 12h14", box: 24, width: 2.2).frame(width: 18, height: 18)
                .frame(width: 32, height: 32)
                .foregroundStyle(.white)
                .background(Color(hex: 0x0A1436, opacity: 0.3), in: .rect(cornerRadius: 10))
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(language("ठाउँ थप्नुहोस्", "Add a place"))
        .help(language("ठाउँ थप्नुहोस्", "Add a place"))
    }

    private func chip(_ place: Place, _ language: Language) -> some View {
        // A single place is not a choice.
        let isOn = place == model.place && model.places.count > 1
        return Button {
            model.pick(place: place)
        } label: {
            HStack(spacing: 4) {
                Text(place.clockName(language)).type(14, .medium).lineLimit(1).minimumScaleFactor(0.7)
                Spacer(minLength: 0)
                Text(Names.clock(place.local(at: model.now).minute, language)).type(14, .bold).fixedSize()
            }
            .padding(.horizontal, 10)
            .padding(.top, 4)
            .frame(height: 32)
            .foregroundStyle(isOn ? Color(hex: 0x16213E) : .white)
            .background(
                isOn ? .white.opacity(0.95) : Color(hex: 0x0A1436, opacity: 0.3), in: .rect(cornerRadius: 10))
        }
        .buttonStyle(PressStyle())
        .accessibilityAddTraits(isOn ? .isSelected : [])
        .animation(.easeInOut(duration: 0.3), value: isOn)
    }

    private func dates(_ text: DayText, showsSecond: Bool) -> some View {
        HStack(spacing: 0) {
            HStack(spacing: 10) {
                Text(text.main.day).type(58, .semibold, line: 60)
                names(text.main, .leading)
            }
            Spacer(minLength: 8)
            HStack(spacing: 8) {
                names(text.second, .trailing)
                Text(text.second.day).type(38, .medium, line: 60)
            }
            .opacity(showsSecond ? 1 : 0)
            .animation(.easeInOut(duration: 0.2), value: showsSecond)
        }
        .fixedSize(horizontal: false, vertical: true)
        .foregroundStyle(.white)
        .padding(.horizontal, 18)
        .allowsHitTesting(false)
        .accessibilityElement(children: .combine)
    }

    private func names(_ side: DayText.Side, _ alignment: HorizontalAlignment) -> some View {
        VStack(alignment: alignment, spacing: 0) {
            Text(side.monthYear).type(16, .semibold, line: 20)
            Text(side.weekday).type(16, line: 20)
        }
    }
}

/// The clocks share the width evenly, unless a long name needs more than its half.
private struct ChipRow: Layout {
    private let spacing = 6.0

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        CGSize(width: proposal.replacingUnspecifiedDimensions().width, height: 32)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX
        for (view, width) in zip(subviews, widths(subviews, in: bounds.width)) {
            view.place(at: CGPoint(x: x, y: bounds.minY), proposal: ProposedViewSize(width: width, height: 32))
            x += width + spacing
        }
    }

    private func widths(_ subviews: Subviews, in width: Double) -> [Double] {
        let room = width - spacing * Double(subviews.count - 1)
        let ideal = subviews.map { $0.sizeThatFits(.unspecified).width }
        guard subviews.count == 2 else { return [room] }
        // The second may be the button to add a place, which keeps its size.
        if subviews[1].sizeThatFits(.infinity).width <= ideal[1] { return [room - ideal[1], ideal[1]] }
        if ideal.allSatisfy({ $0 <= room / 2 }) { return [room / 2, room / 2] }
        let spare = room - ideal[0] - ideal[1]
        if spare >= 0 { return ideal.map { $0 + spare / 2 } }
        // Both do not fit: the shorter one keeps what it needs, up to its half.
        let first = ideal[0] <= ideal[1] ? min(ideal[0], room / 2) : room - min(ideal[1], room / 2)
        return [first, room - first]
    }
}

private struct MonthView: View {
    let model: PopoverModel
    let palette: Palette

    var body: some View {
        let preferences = model.preferences
        let language = preferences.language
        let grid = MonthGrid(month: model.month)
        VStack(spacing: 0) {
            header(grid, language)
            HStack(spacing: 0) {
                ForEach(0..<7, id: \.self) { i in
                    Text(Names.weekdayShort(i, language)).type(13, line: 20).frame(width: 44)
                        .foregroundStyle(i == 6 ? palette.red : palette.mute)
                }
            }
            .accessibilityHidden(true)
            let height = grid.rows > 5 ? 36.0 : 42
            ForEach(0..<grid.rows, id: \.self) { row in
                HStack(spacing: 0) {
                    ForEach(0..<7, id: \.self) { column in
                        if let day = grid.days[row * 7 + column] {
                            DayCell(
                                day: day, isInMonth: day.monthIndex == grid.month, isToday: day.serial == model.today,
                                isSelected: day.serial == model.selected, isRed: preferences.isRed(day),
                                language: language, showsTithi: preferences.showsTithi,
                                showsHolidays: preferences.showsHolidays, showsSecond: preferences.showsSecondDate,
                                height: height, palette: palette, pick: model.pick(day:)
                            )
                            .equatable()
                        } else {
                            Color.clear.frame(width: 44, height: height)
                        }
                    }
                }
            }
        }
    }

    private func header(_ grid: MonthGrid, _ language: Language) -> some View {
        let first = PatroCalendar.monthStart(grid.month)
        let start = PatroCalendar.day(first)
        let end = PatroCalendar.day(first + PatroCalendar.monthLength(grid.month) - 1)
        return HStack(spacing: 0) {
            if let start, let end {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text(Names.month(start.month, language) + " " + Names.number(start.year, language)).type(18, .bold)
                    Text(
                        "\(Names.adMonthShort(start.adMonth)) – \(Names.adMonthShort(end.adMonth)) \(String(end.adYear))"
                    )
                    .type(14)
                    .foregroundStyle(palette.mute)
                }
                .padding(.leading, 6)
                .accessibilityElement(children: .combine)
                .accessibilityAddTraits(.isHeader)
            }
            Spacer(minLength: 0)
            arrow("M11 4 6 9l5 5", language("अघिल्लो महिना", "Previous month"), -1)
            arrow("M7 4l5 5-5 5", language("अर्को महिना", "Next month"), 1)
        }
        .frame(height: 38)
    }

    private func arrow(_ path: String, _ label: String, _ step: Int) -> some View {
        Button {
            model.turn(by: step)
        } label: {
            LineIcon(path, box: 18, width: 2.2).frame(width: 34, height: 34)
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(label)
    }
}

/// Redrawn only when something it shows changes, which keeps picking a day to two cells.
private struct DayCell: View, @MainActor Equatable {
    let day: PatroDay
    let isInMonth: Bool
    let isToday: Bool
    let isSelected: Bool
    let isRed: Bool
    let language: Language
    let showsTithi: Bool
    let showsHolidays: Bool
    let showsSecond: Bool
    let height: Double
    let palette: Palette
    let pick: (PatroDay) -> Void
    @Environment(\.typeface) private var typeface

    static func == (a: DayCell, b: DayCell) -> Bool {
        a.day == b.day && a.isInMonth == b.isInMonth && a.isToday == b.isToday && a.isSelected == b.isSelected
            && a.isRed == b.isRed && a.language == b.language && a.showsTithi == b.showsTithi
            && a.showsHolidays == b.showsHolidays && a.showsSecond == b.showsSecond && a.height == b.height
            && a.palette == b.palette
    }

    var body: some View {
        let nepali = Names.digits("\(day.day)")
        let gregorian = "\(day.adDay)"
        let isFilled = isToday && isSelected
        let isKey = Names.isKeyTithi(day.tithiIndex)
        let ink = isFilled ? .white : isRed ? palette.red : palette.ink
        let tithi = Names.tithi(day.tithiIndex, language)
        let holiday = showsHolidays ? day.holiday?.name(language) : nil
        Button {
            pick(day)
        } label: {
            VStack(spacing: 0) {
                HStack(spacing: 3) {
                    Text(language(nepali, gregorian)).type(18, .semibold)
                    if showsSecond {
                        Text(language(gregorian, nepali)).type(12, .medium)
                            .foregroundStyle(isFilled ? .white : isRed ? palette.red : palette.mute)
                    }
                }
                .frame(height: 21)
                if showsTithi {
                    Text(tithi).type(10.5, isKey ? .bold : .regular, line: 13, condensed: true)
                        .environment(\.typeface, typeface.forTithi(in: language))
                        .foregroundStyle(isFilled ? .white : isKey ? palette.gold : palette.mute)
                }
            }
            .fixedSize()
            .foregroundStyle(ink)
            .frame(width: 44, height: height)
            .background(isFilled ? palette.accent : isSelected ? palette.selected : .clear, in: .rect(cornerRadius: 11))
            .overlay {
                if isToday, !isSelected { RoundedRectangle(cornerRadius: 11).strokeBorder(palette.red, lineWidth: 2) }
            }
        }
        .buttonStyle(PressStyle())
        .opacity(isInMonth ? 1 : 0.38)
        .animation(.easeInOut(duration: 0.2), value: isSelected)
        .help([tithi, holiday].compactMap(\.self).joined(separator: ", "))
        .accessibilityLabel(
            [DayText(day, language).main.full, DayText(day, language).main.weekday, tithi, holiday]
                .compactMap(\.self).joined(separator: ", ")
        )
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

private struct FooterView: View {
    let model: PopoverModel
    let palette: Palette

    var body: some View {
        let preferences = model.preferences
        let language = preferences.language
        let tithi = model.tithi
        if let day = PatroCalendar.day(model.selected) {
            let holiday = preferences.showsHolidays ? day.holiday : nil
            HStack(spacing: 12) {
                if preferences.showsTithi {
                    ZStack {
                        Circle().fill(palette.moonDark).padding(0.5)
                        MoonShape(elongation: tithi.elongation).fill(palette.moonLit).padding(0.5)
                    }
                    .frame(width: 40, height: 40)
                    .accessibilityHidden(true)
                }
                VStack(alignment: .leading, spacing: 0) {
                    HStack(alignment: .firstTextBaseline, spacing: 8) {
                        Text(
                            preferences.showsTithi
                                ? Names.tithi(tithi.index, language) : Names.weekday(day.weekday, language)
                        )
                        .type(18, .bold)
                        .fixedSize()
                        Text(
                            holiday?.name(language)
                                ?? (preferences.showsTithi ? Names.paksha(tithi.index, language) : "")
                        )
                        .type(14)
                        .minimumScaleFactor(0.8)
                        .foregroundStyle(holiday == nil ? palette.mute : palette.red)
                    }
                    .frame(height: 23)
                    .padding(.trailing, 36)
                    Text(
                        preferences.showsTithi
                            ? tithi.until : "\(day.adDay) \(Names.adMonth(day.adMonth)) \(String(day.adYear))"
                    )
                    .type(14, line: 18)
                    .foregroundStyle(palette.mute)
                }
                Spacer(minLength: 0)
            }
            .padding(.top, 10)
            .overlay(alignment: .top) { palette.line.frame(height: 1) }
            .padding(.horizontal, 22)
            .padding(.bottom, 14)
            .accessibilityElement(children: .combine)
        }
    }
}

private struct MoreMenu: View {
    let model: PopoverModel
    let palette: Palette
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let language = model.preferences.language
        let isOpen = model.isMenuOpen
        ZStack(alignment: .bottomTrailing) {
            if isOpen {
                // A click anywhere else closes the menu first.
                Color.clear.contentShape(.rect).onTapGesture { model.isMenuOpen = false }.accessibilityHidden(true)
            }
            VStack(spacing: 0) {
                item(language("सेटिङ", "Settings"), "⌘ ,") { model.openSettings(nil) }
                item(language("पात्रो बन्द गर्नुहोस्", "Quit Patro"), "⌘ Q", model.quit)
            }
            .padding(5)
            .frame(width: 210)
            .background {
                RoundedRectangle(cornerRadius: 13).fill(palette.menu)
                    .shadow(color: Color(hex: 0x080E28, opacity: 0.34), radius: 17, y: 12)
                RoundedRectangle(cornerRadius: 13).stroke(palette.line)
            }
            .scaleEffect(isOpen || reduceMotion ? 1 : 0.92, anchor: UnitPoint(x: 0.92, y: 1))
            .animation(.spring(duration: 0.24, bounce: 0.3), value: isOpen)
            .opacity(isOpen ? 1 : 0)
            .animation(.easeInOut(duration: 0.14), value: isOpen)
            .allowsHitTesting(isOpen)
            .accessibilityHidden(!isOpen)
            .padding(.bottom, 70)
            .padding(.trailing, 14)
            Button {
                model.isMenuOpen.toggle()
            } label: {
                LineIcon(.gear, box: 24, width: 2)
                    .frame(width: 19, height: 19)
                    .foregroundStyle(palette.mute)
                    .frame(width: 32, height: 32)
                    .background(isOpen ? palette.selected : .clear, in: .rect(cornerRadius: 9))
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(language("थप", "More"))
            .padding(.bottom, 32)
            .padding(.trailing, 14)
        }
    }

    private func item(_ title: String, _ keys: String, _ action: @escaping () -> Void) -> some View {
        MenuRow(title: title, keys: keys, palette: palette) {
            model.isMenuOpen = false
            action()
        }
    }
}

private struct MenuRow: View {
    let title: String
    let keys: String
    let palette: Palette
    let action: () -> Void
    @State private var isHovered = false

    var body: some View {
        Button(action: action) {
            HStack {
                Text(title).type(15)
                Spacer()
                Text(keys).font(.system(size: 13, weight: .medium)).foregroundStyle(palette.mute)
            }
            .padding(.horizontal, 10)
            .padding(.top, 3)
            .frame(height: 34)
            .background(isHovered ? palette.selected : .clear, in: .rect(cornerRadius: 8))
        }
        .buttonStyle(PressStyle())
        .onHover { isHovered = $0 }
    }
}
