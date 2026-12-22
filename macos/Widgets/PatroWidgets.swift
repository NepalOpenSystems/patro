import AppIntents
import PatroCalendar
import PatroUI
import PatroWidgetViews
import SwiftUI
import WidgetKit

@main
struct PatroWidgets: WidgetBundle {
    var body: some Widget {
        TodayWidget()
        MonthWidget()
        WeekWidget()
        MoonWidget()
        ClocksWidget()
        WorldWidget()
        CountdownWidget()
    }
}

struct TodayWidget: Widget {
    var body: some WidgetConfiguration {
        PatroWidget<PlaceIntent>(kind: .today).configuration(
            "Today", "Both dates, the tithi, and the sun over your place.",
            [.systemSmall, .systemMedium, .systemLarge])
    }
}

struct MonthWidget: Widget {
    var body: some WidgetConfiguration {
        PatroWidget<LanguageIntent>(kind: .month).configuration(
            "Month", "The whole month with tithis and holidays.", [.systemLarge])
    }
}

struct WeekWidget: Widget {
    var body: some WidgetConfiguration {
        PatroWidget<LanguageIntent>(kind: .week).configuration(
            "Week", "This week, and the next holiday.", [.systemMedium])
    }
}

struct MoonWidget: Widget {
    var body: some WidgetConfiguration {
        PatroWidget<LanguageIntent>(kind: .moon).configuration(
            "Moon", "The moon tonight, and when its tithi ends.", [.systemSmall])
    }
}

struct ClocksWidget: Widget {
    var body: some WidgetConfiguration {
        PatroWidget<PlaceIntent>(kind: .clocks).configuration(
            "Two clocks", "The time where you are and in Nepal.", [.systemSmall])
    }
}

struct WorldWidget: Widget {
    var body: some WidgetConfiguration {
        PatroWidget<WorldIntent>(kind: .world).configuration(
            "Three places", "The time in Nepal and two other places.", [.systemMedium])
    }
}

struct CountdownWidget: Widget {
    var body: some WidgetConfiguration {
        PatroWidget<LanguageIntent>(kind: .countdown).configuration(
            "Next holiday", "Days left until the next festival or holiday.", [.systemSmall])
    }
}

/// What all the widgets share.
@MainActor
struct PatroWidget<Intent: PatroIntent> {
    let kind: WidgetKind

    func configuration(
        _ name: LocalizedStringResource, _ description: LocalizedStringResource, _ families: [WidgetFamily]
    ) -> some WidgetConfiguration {
        let kind = kind
        return AppIntentConfiguration(
            kind: kind.rawValue, intent: Intent.self, provider: PatroTimeline<Intent>(kind: kind)
        ) { entry in
            PatroEntryView(kind: kind, entry: entry)
        }
        .configurationDisplayName(name)
        .description(description)
        .supportedFamilies(families)
        .contentMarginsDisabled()
    }
}

struct PatroEntry: TimelineEntry {
    let moment: WidgetMoment
    var date: Date { moment.date }
}

struct PatroTimeline<Intent: PatroIntent>: AppIntentTimelineProvider {
    let kind: WidgetKind

    func placeholder(in context: Context) -> PatroEntry { PatroEntry(moment: Intent().moment(at: .now, kind: kind)) }

    func snapshot(for intent: Intent, in context: Context) async -> PatroEntry {
        PatroEntry(moment: intent.moment(at: .now, kind: kind))
    }

    func timeline(for intent: Intent, in context: Context) async -> Timeline<PatroEntry> {
        let home = intent.moment(at: .now, kind: kind).home
        let dates = WidgetSchedule.dates(for: kind, from: .now, home: home)
        return Timeline(entries: dates.map { PatroEntry(moment: intent.moment(at: $0, kind: kind)) }, policy: .atEnd)
    }
}

struct PatroEntryView: View {
    let kind: WidgetKind
    let entry: PatroEntry
    @Environment(\.widgetFamily) private var family
    @Environment(\.widgetRenderingMode) private var mode

    var body: some View {
        PatroWidgetView(kind: kind, size: size, moment: entry.moment, isFlat: mode != .fullColor)
            .containerBackground(for: .widget) { PatroWidgetBackground(kind: kind) }
    }

    private var size: WidgetSize {
        switch family {
        case .systemSmall: .small
        case .systemLarge: .large
        default: .medium
        }
    }
}
