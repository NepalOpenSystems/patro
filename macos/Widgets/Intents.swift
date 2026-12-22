import AppIntents
import PatroCalendar
import PatroWidgetViews
import WidgetKit

/// A widget's settings, turned into what it shows.
protocol PatroIntent: WidgetConfigurationIntent {
    func moment(at date: Date, kind: WidgetKind) -> WidgetMoment
}

enum WidgetLanguage: String, AppEnum {
    case nepali, english

    static let typeDisplayRepresentation: TypeDisplayRepresentation = "Language"
    static let caseDisplayRepresentations: [WidgetLanguage: DisplayRepresentation] = [
        .nepali: "नेपाली", .english: "English",
    ]

    var language: Language { self == .nepali ? .nepali : .english }
}

struct PlaceEntity: AppEntity {
    static let typeDisplayRepresentation: TypeDisplayRepresentation = "Place"
    static let defaultQuery = PlaceQuery()

    let id: String
    var place: Place { Place.byID(id) ?? .kathmandu }

    var displayRepresentation: DisplayRepresentation {
        DisplayRepresentation(title: "\(place.en) \(place.ne)", subtitle: "\(place.countryEn)")
    }
}

struct PlaceQuery: EntityStringQuery {
    func entities(for identifiers: [String]) async -> [PlaceEntity] {
        identifiers.filter { Place.byID($0) != nil }.map(PlaceEntity.init)
    }

    func entities(matching string: String) async -> [PlaceEntity] {
        Place.all.filter { place in
            [place.ne, place.en, place.countryNe, place.countryEn].contains { $0.localizedStandardContains(string) }
        }
        .map { PlaceEntity(id: $0.id) }
    }

    func suggestedEntities() async -> [PlaceEntity] { Place.all.map { PlaceEntity(id: $0.id) } }
}

struct LanguageIntent: PatroIntent {
    static let title: LocalizedStringResource = "Patro"

    @Parameter(title: "Language", default: .nepali) var language: WidgetLanguage

    func moment(at date: Date, kind: WidgetKind) -> WidgetMoment {
        WidgetMoment(date: date, language: language.language, home: .forZone(.current))
    }
}

struct PlaceIntent: PatroIntent {
    static let title: LocalizedStringResource = "Patro"

    @Parameter(title: "Language", default: .nepali) var language: WidgetLanguage
    @Parameter(title: "Place", description: "Where this Mac is, unless you pick another place.") var place: PlaceEntity?

    func moment(at date: Date, kind: WidgetKind) -> WidgetMoment {
        let home = place?.place ?? .forZone(.current)
        let first = home == .kathmandu ? Place.sydney : home
        return WidgetMoment(date: date, language: language.language, home: home, places: [first, .kathmandu])
    }
}

struct WorldIntent: PatroIntent {
    static let title: LocalizedStringResource = "Patro"

    @Parameter(title: "Language", default: .nepali) var language: WidgetLanguage
    @Parameter(title: "First place") var first: PlaceEntity?
    @Parameter(title: "Second place") var second: PlaceEntity?
    @Parameter(title: "Third place") var third: PlaceEntity?

    func moment(at date: Date, kind: WidgetKind) -> WidgetMoment {
        let home = Place.forZone(.current)
        // Nepal, this place, then others until there are three.
        var spare = [.kathmandu, home, Place.byID("nyc"), Place.byID("doh"), .sydney].compactMap(\.self)
        var places: [Place] = []
        for chosen in [first?.place, second?.place, third?.place] {
            let next = chosen ?? spare.first { !places.contains($0) } ?? .kathmandu
            places.append(next)
            spare.removeAll { $0 == next }
        }
        return WidgetMoment(date: date, language: language.language, home: home, places: places)
    }
}
