// The search of core/reference/places.mjs. It compares bytes, as a whole letter with its marks would not match a part.

import Foundation

extension Place {
    /// Best matches first. Equal ones keep the order of the list. An empty query finds every place.
    public static func find(_ query: String) -> [Place] {
        let wanted = fold(query)
        guard !wanted.isEmpty else { return all }
        var ranks: [[Place]] = [[], [], [], []]
        for (place, words) in zip(all, index) {
            if let rank = words.rank(wanted) { ranks[rank].append(place) }
        }
        return Array(ranks.joined())
    }

    /// Whether a search would find this place, for the stand-in that is not on the list.
    public func matches(_ query: String) -> Bool {
        let wanted = Self.fold(query)
        return wanted.isEmpty || Words(self).rank(wanted) != nil
    }

    /// Folded once, at the first search.
    private static let index = all.map(Words.init)

    private struct Words: Sendable {
        /// Each begins with a space, so that a space before a query finds the start of a word.
        let names: [[UInt8]]
        let countries: [[UInt8]]
        let also: [UInt8]

        init(_ place: Place) {
            func padded(_ text: String) -> [UInt8] { Array((" " + Place.fold(text)).utf8) }
            names = [padded(place.ne), padded(place.en)]
            countries = [padded(place.countryNe), padded(place.countryEn), padded(place.countryAlso)]
            also = padded(place.also)
        }

        /// 0 is the best match, nil is none.
        func rank(_ wanted: String) -> Int? {
            let start = Array((" " + wanted).utf8)
            if names.contains(where: { $0.starts(with: start) }) || countries.contains(start) { return 0 }
            if names.contains(where: { $0.firstRange(of: start) != nil }) || also.firstRange(of: start) != nil {
                return 1
            }
            if countries.contains(where: { $0.firstRange(of: start) != nil }) { return 2 }
            // The middle of a word says little until there are three letters.
            guard wanted.utf16.count > 2 else { return nil }
            let part = Array(wanted.utf8)
            let holds = { (text: [UInt8]) in text.firstRange(of: part) != nil }
            return names.contains(where: holds) || holds(also) || countries.contains(where: holds) ? 3 : nil
        }
    }

    /// Makes spellings that people mix up the same: capitals and accents, long and short vowels, स श ष, ब व, and the
    /// many ways to write a nasal. Only for comparing, never for showing.
    static func fold(_ text: String) -> String {
        let scalars = text.decomposedStringWithCanonicalMapping.lowercased().unicodeScalars.filter {
            switch $0.value {
            case 0x300...0x36F, 0x93C, 0x200C, 0x200D, 0x27, 0x2019, 0x2E: false
            default: true
            }
        }
        var folded = String.UnicodeScalarView()
        var isGap = false
        var i = scalars.startIndex
        while i < scalars.endIndex {
            let scalar = scalars[i]
            i = scalars.index(after: i)
            if scalar.properties.isWhitespace || ",()/-".unicodeScalars.contains(scalar) {
                isGap = true
                continue
            }
            let written: Unicode.Scalar
            switch scalar {
            case "\u{901}", "\u{902}":
                // Before प फ ब भ म the nasal is म.
                let isLabial = i < scalars.endIndex && ("प"..."म").contains(scalars[i])
                written = isLabial ? "म" : "न"
            case "ङ", "ञ", "ण": written = "न"
            case "\u{94D}": continue
            case "\u{940}": written = "\u{93F}"
            case "\u{942}": written = "\u{941}"
            case "श", "ष": written = "स"
            case "व": written = "ब"
            default: written = scalar
            }
            if isGap, !folded.isEmpty { folded.append(" ") }
            isGap = false
            folded.append(written)
        }
        return String(folded)
    }
}
