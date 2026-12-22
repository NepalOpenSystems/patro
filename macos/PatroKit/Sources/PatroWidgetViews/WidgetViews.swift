import PatroCalendar
import PatroUI
import SwiftUI

/// How the desktop wants the widget: in colour, or as white shapes that the system tints.
struct WidgetPalette {
    let background: Color
    let ink: Color
    let sub: Color
    let red: Color
    let gold: Color
    let line: Color
    let today: Color
    let moonDark: Color
    let moonLit: Color
    let isFlat: Bool

    static let light = WidgetPalette(
        background: .white, ink: Color(hex: 0x16213E), sub: Color(hex: 0x56617F), red: .simrik,
        gold: Color(hex: 0x8A5A00), line: Color(hex: 0xE1E9F4), today: .simrik, moonDark: Color(hex: 0x24305A),
        moonLit: Color(hex: 0xFFE9A8), isFlat: false)

    static let dark = WidgetPalette(
        background: Color(hex: 0x141D40), ink: .white, sub: Color(hex: 0xAEB9DC), red: Color(hex: 0xFF8A98),
        gold: Color(hex: 0xFFD25E), line: Color(hex: 0x2B3764), today: .simrik, moonDark: Color(hex: 0x24305A),
        moonLit: Color(hex: 0xFFE9A8), isFlat: false)

    static let flat = WidgetPalette(
        background: .clear, ink: .white, sub: .white, red: .white, gold: .white, line: .white.opacity(0.25),
        today: .white.opacity(0.3), moonDark: .white.opacity(0.25), moonLit: .white, isFlat: true)
}

/// Any of the widgets, at any size it comes in.
public struct PatroWidgetView: View {
    let kind: WidgetKind
    let size: WidgetSize
    let moment: WidgetMoment
    let isFlat: Bool
    @Environment(\.colorScheme) private var scheme

    public init(kind: WidgetKind, size: WidgetSize, moment: WidgetMoment, isFlat: Bool = false) {
        self.kind = kind
        self.size = size
        self.moment = moment
        self.isFlat = isFlat
    }

    private var palette: WidgetPalette { isFlat ? .flat : scheme == .dark ? .dark : .light }

    public var body: some View {
        GeometryReader { proxy in
            let scale = max(proxy.size.width / size.width, 0.01)
            let height = proxy.size.height / scale
            content(height: height)
                .frame(width: size.width, height: height)
                .clipped()
                .scaleEffect(scale, anchor: .topLeading)
        }
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder
    private func content(height: Double) -> some View {
        if let day = moment.day {
            switch kind {
            case .today: TodayWidget(moment: moment, day: day, size: size, palette: palette, height: height)
            case .week: WeekWidget(moment: moment, day: day, palette: palette)
            case .month: MonthWidget(moment: moment, day: day, palette: palette, height: height)
            case .moon: MoonWidget(moment: moment, isFlat: isFlat, height: height)
            case .clocks: ClocksWidget(moment: moment, isFlat: isFlat, height: height)
            case .world: WorldWidget(moment: moment, isFlat: isFlat, height: height)
            case .countdown: CountdownWidget(moment: moment, day: day)
            }
        }
    }
}

/// What lies under a widget. The system takes it away for the tinted and clear looks.
public struct PatroWidgetBackground: View {
    let kind: WidgetKind
    @Environment(\.colorScheme) private var scheme

    public init(kind: WidgetKind) { self.kind = kind }

    public var body: some View {
        switch kind {
        case .moon:
            LinearGradient(colors: [Color(hex: 0x0D1639), Color(hex: 0x33478C)], startPoint: .top, endPoint: .bottom)
        case .countdown:
            LinearGradient(
                colors: [Color(hex: 0xD2283F), Color(hex: 0xAE1832)], startPoint: .topLeading, endPoint: .bottomTrailing
            )
        case .today, .clocks, .world: Color(hex: 0x1B2F66)
        case .week, .month: (scheme == .dark ? WidgetPalette.dark : .light).background
        }
    }
}

// MARK: Today

private struct TodayWidget: View {
    let moment: WidgetMoment
    let day: PatroDay
    let size: WidgetSize
    let palette: WidgetPalette
    let height: Double

    private var text: DayText { DayText(day, moment.language) }
    private var tithi: String { Names.tithi(day.tithiIndex, moment.language) }

    var body: some View {
        switch size {
        case .small: small
        case .medium: medium
        case .large: large
        }
    }

    private func sky(_ crop: CGRect, zone: (Double, Double, Double), height: Double) -> some View {
        var style = SkyStyle.widget(crop: crop)
        style.isFlat = palette.isFlat
        style.isSmall = size == .small
        style.moonZone = zone
        return SkyView(
            serial: day.serial, minute: moment.local.minute, place: moment.home, language: moment.language, style: style
        )
        .frame(width: size.width, height: height)
        .clipped()
    }

    private var small: some View {
        ZStack(alignment: .top) {
            sky(CGRect(x: 65, y: 129, width: 260, height: 260), zone: (0, 900, 0), height: height)
            HStack(alignment: .top, spacing: 0) {
                Text(text.main.day).type(54, .semibold, line: 58)
                Spacer(minLength: 0)
                VStack(alignment: .trailing, spacing: 0) {
                    Text(text.second.day).type(25, .medium, line: 24)
                    Text(text.second.month).type(13, line: 16)
                }
                .padding(.top, 5)
            }
            .padding(.horizontal, 15)
            .padding(.top, 8)
            VStack(alignment: .leading, spacing: 0) {
                Text(text.main.month + ", " + text.main.weekday).type(15, .semibold, line: 17)
                Text(tithi).type(13, line: 15)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading)
            .padding(.horizontal, 15)
            .padding(.bottom, 6)
        }
        .foregroundStyle(.white)
    }

    private var medium: some View {
        ZStack(alignment: .top) {
            sky(CGRect(x: -45, y: 146, width: 480, height: 224.4), zone: (172, 172, 250), height: height)
            HStack(alignment: .top, spacing: 0) {
                HStack(spacing: 9) {
                    Text(text.main.day).type(50, .semibold, line: 52)
                    names(text.main.monthYear, text.main.weekday, .leading)
                }
                .padding(.top, 9)
                Spacer(minLength: 0)
                names(text.second.full, tithi, .trailing).padding(.top, 15)
            }
            .padding(.horizontal, 16)
            sunTimes.frame(maxHeight: .infinity, alignment: .bottom).padding(.bottom, 5)
        }
        .foregroundStyle(.white)
    }

    private var large: some View {
        VStack(spacing: 0) {
            ZStack(alignment: .top) {
                sky(CGRect(x: -5, y: 120, width: 400, height: 236.7), zone: (196, 146, 285), height: 200)
                HStack(alignment: .top, spacing: 0) {
                    HStack(spacing: 10) {
                        Text(text.main.day).type(62, .semibold, line: 64)
                        VStack(alignment: .leading, spacing: 0) {
                            Text(text.main.monthYear).type(17, .semibold, line: 19)
                            Text(text.main.weekday).type(14, line: 19)
                        }
                    }
                    .padding(.top, 9)
                    Spacer(minLength: 0)
                    VStack(alignment: .trailing, spacing: 0) {
                        Text(text.second.day).type(32, .medium, line: 34)
                        Text(text.second.monthYear).type(14, line: 18)
                    }
                    .padding(.top, 12)
                }
                .padding(.horizontal, 16)
                sunTimes.padding(.top, 173)
            }
            .foregroundStyle(.white)
            .frame(height: 200)
            details
        }
        .frame(maxHeight: .infinity, alignment: .top)
        .background(palette.background)
    }

    private var details: some View {
        let language = moment.language
        let (now, until) = moment.tithi
        return VStack(spacing: 0) {
            HStack(spacing: 11) {
                MoonIcon(elongation: now.elongation, dark: palette.moonDark, lit: palette.moonLit)
                    .frame(width: 38, height: 38)
                VStack(alignment: .leading, spacing: 0) {
                    Text(Names.tithi(now.index, language)).type(19, .semibold, line: 22)
                    Text(until).type(13, line: 17).foregroundStyle(palette.sub)
                }
                Spacer(minLength: 0)
            }
            .frame(height: 50)
            ForEach(Upcoming.after(day.serial, count: 2)) { next in
                let text = DayText(next.day, language)
                palette.line.frame(height: 1)
                HStack(spacing: 11) {
                    Text(text.main.day).type(24, .semibold, line: 28).foregroundStyle(palette.red)
                        .frame(minWidth: 31, alignment: .leading)
                    VStack(alignment: .leading, spacing: 0) {
                        Text(next.holiday.name(language)).type(14, .semibold, line: 17)
                        Text(text.main.dayMonth + ", " + text.second.dayMonth).type(12, line: 15)
                            .foregroundStyle(palette.sub)
                    }
                    Spacer(minLength: 0)
                    Text(away(next.daysAway, language)).type(13).foregroundStyle(palette.sub).fixedSize()
                }
                .frame(height: 41)
            }
        }
        .foregroundStyle(palette.ink)
        .padding(.horizontal, 16)
        .padding(.top, 9)
    }

    private func names(_ top: String, _ bottom: String, _ side: HorizontalAlignment) -> some View {
        VStack(alignment: side, spacing: 0) {
            Text(top).type(16, .semibold, line: 18)
            Text(bottom).type(14, line: 18)
        }
    }

    private var sunTimes: some View {
        let language = moment.language
        let sun = Astronomy.sun(day.serial, at: moment.home)
        return HStack {
            Text(language("सूर्योदय ", "Sunrise ") + Names.clockParts(sun.rise, language).time)
            Spacer()
            Text(language("सूर्यास्त ", "Sunset ") + Names.clockParts(sun.set, language).time)
        }
        .type(14, .semibold, line: 20)
        .padding(.horizontal, 16)
    }
}

private func away(_ days: Int, _ language: Language) -> String {
    language(Names.digits("\(days)") + " दिनमा", "in \(days) " + (days == 1 ? "day" : "days"))
}

// MARK: Days

/// Rows of seven days with their two dates and tithi.
private struct DaysGrid: View {
    let days: [PatroDay?]
    let today: Int
    let main: Range<Int>
    let language: Language
    let palette: WidgetPalette
    let rowHeight: Double

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 0) {
                ForEach(0..<7, id: \.self) { i in
                    Text(Names.weekdayShort(i, language)).type(12, .medium, line: 17).frame(maxWidth: .infinity)
                        .foregroundStyle(i == 6 ? palette.red : palette.sub)
                }
            }
            ForEach(0..<days.count / 7, id: \.self) { row in
                HStack(spacing: 0) {
                    ForEach(0..<7, id: \.self) { column in
                        if let day = days[row * 7 + column] { cell(day) } else { Color.clear }
                    }
                }
                .frame(height: rowHeight)
            }
        }
    }

    private func cell(_ day: PatroDay) -> some View {
        let isToday = day.serial == today
        let isKey = Names.isKeyTithi(day.tithiIndex)
        let text = DayText(day, language)
        return VStack(spacing: 0) {
            HStack(alignment: .firstTextBaseline, spacing: 2) {
                Text(text.main.day).type(rowHeight > 44 ? 19 : 17, .semibold)
                Text(text.second.day).type(11, .medium)
                    .foregroundStyle(isToday ? .white : day.isDayOff ? palette.red : palette.sub)
            }
            .frame(height: 21)
            Text(Names.tithi(day.tithiIndex, language))
                .type(11, isKey ? .semibold : .regular, line: 13, condensed: true)
                .foregroundStyle(isToday ? .white : isKey ? palette.gold : palette.sub)
        }
        .fixedSize()
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .foregroundStyle(isToday ? .white : day.isDayOff ? palette.red : palette.ink)
        .background(isToday ? palette.today : .clear, in: .rect(cornerRadius: 13))
        .opacity(main.contains(day.serial) ? 1 : 0.4)
    }
}

private struct WeekWidget: View {
    let moment: WidgetMoment
    let day: PatroDay
    let palette: WidgetPalette

    var body: some View {
        let language = moment.language
        let text = DayText(day, language)
        let start = day.serial - day.weekday
        VStack(spacing: 0) {
            HStack(alignment: .firstTextBaseline) {
                Text(text.main.monthYear).type(17, .semibold, line: 22)
                Spacer()
                Text(text.second.monthYear).type(13).foregroundStyle(palette.sub)
            }
            .padding(.horizontal, 6)
            .padding(.bottom, 6)
            DaysGrid(
                days: (0..<7).map { PatroCalendar.day(start + $0) }, today: day.serial, main: start..<start + 7,
                language: language, palette: palette, rowHeight: 50)
            if let next = Upcoming.after(day.serial, count: 1).first {
                HStack(spacing: 10) {
                    Text(next.holiday.name(language)).type(13, .semibold, line: 22).foregroundStyle(palette.red)
                    Spacer(minLength: 0)
                    Text(away(next.daysAway, language)).type(13, line: 22).foregroundStyle(palette.sub).fixedSize()
                }
                .padding(.horizontal, 6)
                .padding(.top, 7)
            }
        }
        .foregroundStyle(palette.ink)
        .padding(.horizontal, 12)
        .frame(maxHeight: .infinity)
    }
}

private struct MonthWidget: View {
    let moment: WidgetMoment
    let day: PatroDay
    let palette: WidgetPalette
    let height: Double

    /// A Nepali month in Nepali, a Gregorian one in English.
    private var month: Range<Int> {
        guard moment.language == .nepali else { return PatroCalendar.adMonth(containing: day.serial) }
        let start = PatroCalendar.monthStart(day.monthIndex)
        return start..<start + PatroCalendar.monthLength(day.monthIndex)
    }

    var body: some View {
        let language = moment.language
        let text = DayText(day, language)
        let month = month
        let start = month.lowerBound - (PatroCalendar.day(month.lowerBound)?.weekday ?? 0)
        let rows = (month.upperBound - start + 6) / 7
        VStack(spacing: 0) {
            HStack(spacing: 9) {
                Text(text.main.day).type(44, .semibold, line: 46).foregroundStyle(palette.red)
                names(text.main.monthYear, text.main.weekday, .leading)
                Spacer(minLength: 0)
                names(text.second.full, Names.tithi(day.tithiIndex, language), .trailing)
            }
            .frame(height: 40)
            .padding(.horizontal, 6)
            .padding(.bottom, 6)
            DaysGrid(
                days: (0..<rows * 7).map { PatroCalendar.day(start + $0) }, today: day.serial, main: month,
                language: language, palette: palette, rowHeight: ((height - 86) / Double(rows)).rounded(.down))
        }
        .foregroundStyle(palette.ink)
        .padding(.horizontal, 12)
        .padding(.top, 12)
        .frame(maxHeight: .infinity, alignment: .top)
    }

    private func names(_ top: String, _ bottom: String, _ side: HorizontalAlignment) -> some View {
        VStack(alignment: side, spacing: 0) {
            Text(top).type(17, .semibold, line: 20)
            Text(bottom).type(13, line: 17).foregroundStyle(palette.sub)
        }
    }
}

// MARK: Moon

private struct MoonWidget: View {
    let moment: WidgetMoment
    let isFlat: Bool
    let height: Double

    private static let stars: [(Double, Double, Double)] = [
        (22, 60, 1), (48, 38, 0.8), (70, 66, 1.2), (64, 18, 0.9), (142, 96, 1), (96, 100, 0.8), (146, 14, 1.1),
        (30, 84, 0.7),
    ]

    var body: some View {
        let language = moment.language
        let (tithi, until) = moment.tithi
        let lit = (1 - cos(tithi.elongation * .pi / 180)) / 2
        let percent = Int((lit * 100).rounded())
        ZStack(alignment: .topLeading) {
            Text(language(Names.digits("\(percent)") + "% उज्यालो", "\(percent)% lit")).type(13, .semibold, line: 17)
                .padding(.top, 12)
            VStack(alignment: .leading, spacing: 0) {
                Text(Names.tithi(tithi.index, language)).type(25, .semibold, line: 29).minimumScaleFactor(0.8)
                Text(until).type(13, line: 17).minimumScaleFactor(0.8)
            }
            .frame(maxHeight: .infinity, alignment: .bottomLeading)
            .padding(.bottom, 11)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.leading, 15)
        .padding(.trailing, 10)
        .background { sky(tithi, lit) }
        .foregroundStyle(.white)
    }

    private func sky(_ tithi: Tithi, _ lit: Double) -> some View {
        Canvas { context, _ in
            var stars = Path()
            for (x, y, r) in Self.stars {
                stars.addEllipse(in: CGRect(x: x - r, y: y - r, width: 2 * r, height: 2 * r))
            }
            context.fill(stars, with: .color(.white.opacity(lit > 0.9 ? 0.5 : 0.8)))
            context.translateBy(x: 108, y: 50)
            context.scaleBy(x: 1.55, y: 1.55)
            if !isFlat {
                let glow = Color(hex: 0xFFF1C4)
                context.fill(
                    Path(ellipseIn: CGRect(x: -44, y: -44, width: 88, height: 88)),
                    with: .radialGradient(
                        Gradient(stops: [
                            .init(color: glow.opacity(0.4 * lit), location: 0.35),
                            .init(color: glow.opacity(0), location: 1),
                        ]), center: .zero, startRadius: 0, endRadius: 44))
            }
            MoonFace.draw(
                in: context, elongation: tithi.elongation, lit: isFlat ? .white : Color(hex: 0xFFEDBD),
                spots: isFlat ? Color(hex: 0x3C2850, opacity: 0.22) : Color(hex: 0xE6CE93))
        }
        .accessibilityHidden(true)
    }
}

// MARK: Clocks

private struct ClockSky: View {
    let place: Place
    let moment: WidgetMoment
    let isFlat: Bool
    let crop: CGRect

    var body: some View {
        let local = place.local(at: moment.instant)
        var style = SkyStyle.widget(crop: crop)
        style.isCalm = true
        style.isFlat = isFlat
        style.showsPath = false
        return SkyView(
            serial: local.serial, minute: local.minute, place: place, language: moment.language, style: style)
    }
}

private struct ClocksWidget: View {
    let moment: WidgetMoment
    let isFlat: Bool
    let height: Double

    var body: some View {
        VStack(spacing: 0) {
            ForEach(moment.places.prefix(2)) { place in
                let clock = Names.clockParts(place.local(at: moment.instant).minute, moment.language)
                ClockSky(
                    place: place, moment: moment, isFlat: isFlat,
                    crop: CGRect(x: place.skyline == .sydney ? -62 : 232, y: 254, width: 158, height: 79)
                )
                .overlay(alignment: .topLeading) {
                    VStack(alignment: .leading, spacing: 0) {
                        Text(place.clockName(moment.language)).type(13, .medium, line: 16)
                        HStack(alignment: .firstTextBaseline, spacing: 5) {
                            if !clock.before.isEmpty, moment.language == .english { Text(clock.before).type(13) }
                            Text(clock.time).type(28, .semibold)
                            Text(moment.language(clock.before, clock.after)).type(13)
                        }
                        .frame(height: 32)
                    }
                    .padding(.leading, 15)
                    .padding(.top, 13)
                }
                .frame(height: height / 2)
                .clipped()
            }
        }
        .foregroundStyle(.white)
    }
}

private struct WorldWidget: View {
    let moment: WidgetMoment
    let isFlat: Bool
    let height: Double

    var body: some View {
        HStack(spacing: isFlat ? 1 : 0) {
            ForEach(moment.places.prefix(3)) { place in
                let clock = Names.clockParts(place.local(at: moment.instant).minute, moment.language)
                ClockSky(
                    place: place, moment: moment, isFlat: isFlat,
                    crop: CGRect(x: left(place.skyline), y: 182, width: 112, height: 158)
                )
                .overlay(alignment: .topLeading) {
                    VStack(alignment: .leading, spacing: 0) {
                        Text(place.clockName(moment.language)).type(14, .semibold, line: 18).minimumScaleFactor(0.7)
                        Text(clock.time).type(28, .semibold, line: 34)
                        Text(moment.language(clock.before, clock.after)).type(13, line: 16)
                    }
                    .padding(.leading, 13)
                    .padding(.trailing, 4)
                    .padding(.top, 11)
                }
                .frame(maxWidth: .infinity)
                .frame(height: height)
                .clipped()
            }
        }
        .foregroundStyle(.white)
    }

    private func left(_ skyline: Skyline) -> Double {
        switch skyline {
        case .kathmandu: 291
        case .sydney: -3
        case .gulf: 280
        case .city: 288
        }
    }
}

// MARK: Next holiday

private struct CountdownWidget: View {
    let moment: WidgetMoment
    let day: PatroDay

    var body: some View {
        let language = moment.language
        Group {
            if let next = Upcoming.after(day.serial, count: 1).first {
                let text = DayText(next.day, language)
                VStack(alignment: .leading, spacing: 0) {
                    Text(next.holiday.name(language)).font(Typeface.anek.font(16, .semibold)).lineLimit(2)
                    Spacer(minLength: 0)
                    HStack(alignment: .firstTextBaseline, spacing: 6) {
                        Text(Names.number(next.daysAway, language)).type(62, .semibold)
                        Text(language("दिन", next.daysAway == 1 ? "day" : "days")).type(18, .medium)
                    }
                    .frame(height: 60)
                    Text(text.main.dayMonth + ", " + text.second.dayMonth).type(13, line: 17)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
                .padding(.leading, 15)
                .padding(.trailing, 12)
                .padding(.vertical, 11)
            } else {
                Color.clear
            }
        }
        .foregroundStyle(.white)
        .background {
            Canvas { context, size in
                for (radius, opacity) in [(104.0, 0.07), (72, 0.08), (40, 0.1)] {
                    let box = CGRect(
                        x: size.width - radius, y: size.height - radius, width: radius * 2, height: radius * 2)
                    context.fill(Path(ellipseIn: box), with: .color(.white.opacity(opacity)))
                }
            }
        }
    }
}
