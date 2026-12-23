import Foundation
import Testing

@testable import PatroCalendar

struct CalendarTests {
    @Test(arguments: [
        (2000, 1, 1, 1943, 4, 14, 3), (2080, 1, 1, 2023, 4, 14, 5), (2081, 1, 1, 2024, 4, 13, 6),
        (2082, 1, 1, 2025, 4, 14, 1), (2083, 1, 1, 2026, 4, 14, 2), (2083, 9, 7, 2026, 12, 22, 2),
    ])
    func knownDates(year: Int, month: Int, day: Int, adYear: Int, adMonth: Int, adDay: Int, weekday: Int) throws {
        let serial = ADDate.serial(year: adYear, month: adMonth - 1, day: adDay)
        let found = try #require(PatroCalendar.day(serial))
        #expect((found.year, found.month, found.day) == (year, month - 1, day))
        #expect((found.adYear, found.adMonth, found.adDay) == (adYear, adMonth - 1, adDay))
        #expect(found.weekday == weekday)
    }

    @Test func outOfRange() {
        let end = PatroCalendar.monthStart(PatroCalendar.monthCount)
        for serial in [PatroCalendar.monthStart(0) - 1, end, .min, .max] { #expect(PatroCalendar.day(serial) == nil) }
        #expect(PatroCalendar.day(PatroCalendar.monthStart(0))?.year == PatroCalendar.firstYear)
        #expect(PatroCalendar.day(end - 1)?.year == PatroCalendar.lastYear)
    }

    @Test func adDatesMatchFoundation() throws {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .gmt
        for serial in stride(from: -18891, to: 27131, by: 13) {
            let parts = calendar.dateComponents(
                [.year, .month, .day], from: Date(timeIntervalSince1970: Double(serial) * 86400))
            let ad = ADDate(serial: serial)
            #expect((parts.year, parts.month, parts.day) == (ad.year, ad.month + 1, ad.day))
            #expect(ADDate.serial(year: ad.year, month: ad.month, day: ad.day) == serial)
            #expect(PatroCalendar.adMonth(containing: serial).contains(serial))
        }
        #expect(PatroCalendar.adMonth(containing: ADDate.serial(year: 2028, month: 1, day: 9)).count == 29)
    }

    /// The total lunar eclipse of 3 March 2026 and the total solar eclipse of 12 August 2026.
    @Test func fullAndNewMoonAtTheEclipsesOf2026() {
        let full = Astronomy.tithi(ADDate.serial(year: 2026, month: 2, day: 3), minute: 1039).elongation
        #expect(abs(full - 180) < 1)
        let new = Astronomy.tithi(ADDate.serial(year: 2026, month: 7, day: 12), minute: 1411).elongation
        #expect(new < 1 || new > 359)
    }
}

struct NamesTests {
    @Test(arguments: [
        (0, "12:00 AM", "राति १२:००"), (239, "3:59 AM", "राति ३:५९"), (240, "4:00 AM", "बिहान ४:००"),
        (720, "12:00 PM", "दिउँसो १२:००"), (960, "4:00 PM", "साँझ ४:००"), (1140, "7:00 PM", "राति ७:००"),
        (1439.6, "12:00 AM", "राति १२:००"), (-1, "11:59 PM", "राति ११:५९"),
    ])
    func clock(minute: Double, en: String, ne: String) {
        #expect(Names.clock(minute, .english) == en)
        #expect(Names.clock(minute, .nepali) == ne)
    }

    @Test func numbersAndNames() {
        #expect(Names.number(2083, .nepali) == "२०८३")
        #expect(Names.month(8, .nepali) == "पुस")
        #expect(Names.weekdayShort(2, .english) == "Tue")
        #expect(Names.adMonthShort(11) == "Dec")
        #expect(Names.tithi(14, .english) == "Purnima")
        #expect(Names.tithi(29, .nepali) == "औंसी")
        let key: [Int] = (0..<30).filter(Names.isKeyTithi)
        #expect(key == [10, 14, 25, 29] as [Int])
    }
}

struct PlaceTests {
    @Test func knownZonesAndOldAliases() throws {
        #expect(Place.forZone(try #require(TimeZone(identifier: "Asia/Katmandu"))) == .kathmandu)
        #expect(Place.forZone(try #require(TimeZone(identifier: "Asia/Calcutta"))) == Place.byID("del"))
        #expect(Place.forZone(try #require(TimeZone(identifier: "US/Pacific"))).id == "lax")
        #expect(Place.forZone(try #require(TimeZone(identifier: "Australia/Perth"))).id == "perth")
    }

    @Test func everyPlaceHasAZoneThatLeadsBackToOneOfIts() throws {
        #expect(Set(Place.all.map(\.id)).count == Place.all.count)
        #expect(Place.kathmandu.id == "ktm" && Place.sydney.id == "syd")
        for place in Place.all {
            let first = try #require(Place.all.first { $0.zone.identifier == place.zone.identifier })
            #expect(Place.forZone(place.zone) == first, "\(place.id)")
        }
    }

    @Test func searchFindsWhatTheOtherAppsFind() throws {
        for row in try Vectors.rows("search.json", "search") {
            let found = Place.find(row.string(0))
            #expect(found.count == row.int(1), "\(row.string(0))")
            #expect(found.prefix(8).map(\.id) == row.cells[2] as? [String], "\(row.string(0))")
        }
    }

    @Test func unknownZoneGetsAStandIn() throws {
        let place = Place.forZone(try #require(TimeZone(identifier: "Pacific/Marquesas")))
        #expect(place.id == "here")
        #expect(place.en == "Marquesas")
        #expect(place.longitude == -142.5)
        #expect(place.skyline == .city)
    }
}
