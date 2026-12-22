import Testing

@testable import PatroCalendar

/// Every app must give the same answers as core/test-vectors.
struct VectorTests {
    @Test func tableBounds() throws {
        let file = try Vectors.file("days.json")
        #expect(file["monthCount"] as? Int == PatroCalendar.monthCount)
        #expect(file["first"] as? Int == PatroCalendar.monthStart(0))
        #expect(file["end"] as? Int == PatroCalendar.monthStart(PatroCalendar.monthCount))
    }

    @Test func days() throws {
        for row in try Vectors.rows("days.json", "days") {
            let day = try #require(PatroCalendar.day(row.int(0)))
            let found: [Int] = [
                day.year, day.month, day.day, day.adYear, day.adMonth, day.adDay, day.weekday, day.tithiIndex,
            ]
            #expect((1...8).map(row.int) == found, "serial \(day.serial)")
            #expect(row.row(9).map { Holiday(ne: $0.string(0), en: $0.string(1)) } == day.holiday)
            #expect(PatroCalendar.monthStart(day.monthIndex) + day.day - 1 == day.serial)
            #expect(PatroCalendar.monthIndex(year: day.year, month: day.month) == day.monthIndex)
        }
    }

    @Test func sun() throws {
        for row in try Vectors.rows("sun.json", "sun") {
            let sun = Astronomy.sun(row.int(1), at: try #require(row.place(0)))
            #expect(near(row.double(2), sun.latitude, degrees))
            #expect(near(row.double(3), sun.declination, degrees))
            #expect(near(row.double(4), sun.noon, minutes))
            #expect(near(row.double(5), sun.rise, minutes))
            #expect(near(row.double(6), sun.set, minutes))
            let altitude = try #require(row.row(7))
            #expect(near(altitude.double(1), Astronomy.altitude(sun, altitude.double(0)), degrees))
        }
    }

    @Test func moonPositions() throws {
        for row in try Vectors.rows("moon.json", "positions") {
            let moon = Astronomy.moon(row.int(1), minute: row.double(2), at: try #require(row.place(0)))
            let found = [moon.altitude, moon.hourAngle, moon.elongation, moon.lit, moon.tilt, moon.face]
            for (i, value) in found.enumerated() {
                #expect(near(row.double(i + 3), value, degrees), "\(row.cells) value \(i)")
            }
        }
    }

    @Test func moonTimes() throws {
        for row in try Vectors.rows("moon.json", "times") {
            let place = try #require(row.place(0))
            let times = Astronomy.moonTimes(row.int(1), at: place)
            #expect(near(row.optional(2), times.rise, minutes), "rise \(row.cells)")
            #expect(near(row.optional(3), times.set, minutes), "set \(row.cells)")
            #expect(near(row.optional(4), Astronomy.bestMoonMinute(row.int(1), at: place), minutes))
        }
    }

    @Test func tithi() throws {
        for row in try Vectors.rows("tithi.json", "tithi") {
            let tithi = Astronomy.tithi(row.int(0), minute: row.double(1))
            #expect(row.int(2) == tithi.index)
            #expect(row.int(2) == Astronomy.tithiIndex(row.int(0), minute: row.double(1)))
            #expect(near(row.double(3), tithi.elongation, degrees))
            #expect(near(row.double(4), tithi.start, minutes))
            #expect(near(row.double(5), tithi.end, minutes))
        }
    }

    @Test func zones() throws {
        for row in try Vectors.rows("zones.json", "zones") {
            let moment = try #require(row.place(0)).local(at: row.double(1))
            #expect(row.int(2) == moment.serial, "\(row.cells)")
            #expect(near(row.double(3), moment.minute, minutes), "\(row.cells)")
            #expect(row.int(4) == moment.offsetMinutes, "\(row.cells)")
        }
    }

    @Test func sky() throws {
        for row in try Vectors.rows("sky.json", "sky") {
            let sun = Astronomy.sun(row.int(1), at: try #require(row.place(0)))
            let colors = SkyColors(sun, minute: row.double(2))
            #expect(row.string(3) == hex(colors.top), "\(row.cells)")
            #expect(row.string(4) == hex(colors.low), "\(row.cells)")
            #expect(row.string(5) == hex(colors.land), "\(row.cells)")
            #expect(near(row.double(6), colors.stars, 1e-6))
        }
    }

    private func hex(_ color: RGB) -> String {
        let digits = String(color.value, radix: 16)
        return "#" + String(repeating: "0", count: 6 - digits.count) + digits
    }
}
