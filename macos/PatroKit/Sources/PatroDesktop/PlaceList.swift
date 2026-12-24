import Foundation
import PatroCalendar
import PatroUI

/// The rows of the place picker.
struct PlaceSection: Identifiable {
    enum Kind { case yours, popular, all, found }

    let id: Kind
    let places: [Place]

    /// Nil for what a search found, which needs no header.
    func title(_ language: Language) -> String? {
        switch id {
        case .yours: language("तपाईंका ठाउँ", "Your places")
        case .popular: language("धेरैले राख्ने", "Popular")
        case .all: language("सबै ठाउँ", "All places")
        case .found: nil
        }
    }

    /// Shown where the list stops taking more.
    static func full(_ language: Language) -> String {
        language("३० वटासम्म ठाउँ राख्न सकिन्छ। पहिले एउटा हटाउनुहोस्।", "You can keep up to 30 places. Remove one first.")
    }

    /// `yours` and `home` are as they were when the picker opened, so that no row moves while it is in use.
    @MainActor
    static func list(
        query: String, here: Place, yours: [Place], home: Place, language: Language
    ) -> [PlaceSection] {
        // The stand-in for where this Mac is, when the list has no place for it.
        let standIn = Place.byID(here.id) == nil ? [here] : []
        let query = query.trimmingCharacters(in: .whitespaces)
        if !query.isEmpty {
            let found = (standIn.filter { $0.matches(query) } + Place.find(query)).filter { $0 != home }
            return found.isEmpty ? [] : [PlaceSection(id: .found, places: found)]
        }
        var above = Set(yours)
        above.insert(home)
        let popular = (standIn + Place.popular).filter { !above.contains($0) }
        above.formUnion(popular)
        return [
            PlaceSection(id: .yours, places: yours.filter { $0 != home }),
            PlaceSection(id: .popular, places: popular),
            PlaceSection(id: .all, places: byName(language).filter { !above.contains($0) }),
        ]
        .filter { !$0.places.isEmpty }
    }

    @MainActor private static var sorted: [Language: [Place]] = [:]

    /// Every listed place from A to Z, sorted once for each language.
    @MainActor
    private static func byName(_ language: Language) -> [Place] {
        if let places = sorted[language] { return places }
        let locale = Locale(identifier: language == .nepali ? "ne" : "en")
        let places = Place.all.sorted {
            $0.name(language).compare($1.name(language), locale: locale) == .orderedAscending
        }
        sorted[language] = places
        return places
    }
}
