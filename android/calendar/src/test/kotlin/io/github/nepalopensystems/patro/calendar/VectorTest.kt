package io.github.nepalopensystems.patro.calendar

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory

class VectorTest {
    /** One test for each group, so a failure names the year or place it is in. */
    private fun grouped(
        file: String,
        section: String,
        group: (JsonArray) -> String,
        check: (JsonArray) -> Unit,
    ): List<DynamicTest> {
        val rows = Vectors.rows(file, section)
        check(rows.isNotEmpty()) { "$file has no $section" }
        return rows.groupBy(group).map { (name, some) ->
            dynamicTest("$section $name (${some.size})") { some.forEach(check) }
        }
    }

    @Test
    fun tableBounds() {
        val file = Vectors.file("days.json")
        assertEquals(file.getValue("monthCount").jsonPrimitive.content.toInt(), PatroCalendar.monthCount)
        assertEquals(file.getValue("first").jsonPrimitive.content.toInt(), PatroCalendar.monthStart(0))
        assertEquals(
            file.getValue("end").jsonPrimitive.content.toInt(),
            PatroCalendar.monthStart(PatroCalendar.monthCount),
        )
    }

    @TestFactory
    fun days() = grouped("days.json", "days", { "BS ${it.int(1)}" }) { row ->
        val serial = row.int(0)
        val day = requireNotNull(PatroCalendar.day(serial))
        assertEquals(
            (1..8).map { row.int(it) },
            listOf(day.year, day.month, day.day, day.adYear, day.adMonth, day.adDay, day.weekday, day.tithiIndex),
            "serial $serial",
        )
        val holiday = row[9].takeUnless { it is JsonNull }?.jsonArray
        assertEquals(
            holiday?.let { Holiday(it.string(0), it.string(1)) },
            day.holiday,
            "holiday of serial $serial",
        )
        assertEquals(day.weekday == 6 || day.holiday != null, day.isDayOff)
        assertEquals(PatroCalendar.monthIndex(day.year, day.month), day.monthIndex)
        assertEquals(serial, PatroCalendar.monthStart(day.monthIndex) + day.day - 1)
    }

    @TestFactory
    fun sun() = grouped("sun.json", "sun", { it.string(0) }) { row ->
        val label = "${row.string(0)} ${row.int(1)}"
        val sun = Astronomy.sun(row.int(1), Vectors.place(row.string(0)))
        assertEquals(row.double(2), sun.latitude, DEGREES, label)
        assertEquals(row.double(3), sun.declination, DEGREES, label)
        assertEquals(row.double(4), sun.noon, MINUTES, label)
        assertEquals(row.double(5), sun.rise, MINUTES, label)
        assertEquals(row.double(6), sun.set, MINUTES, label)
        val altitude = row[7].jsonArray
        assertEquals(altitude.double(1), Astronomy.altitude(sun, altitude.double(0)), DEGREES, label)
    }

    @TestFactory
    fun moonPositions() = grouped("moon.json", "positions", { it.string(0) }) { row ->
        val label = "${row.string(0)} ${row.int(1)} ${row.double(2)}"
        val moon = Astronomy.moon(row.int(1), row.double(2), Vectors.place(row.string(0)))
        assertEquals(row.double(3), moon.altitude, DEGREES, label)
        assertEquals(row.double(4), moon.hourAngle, DEGREES, label)
        assertEquals(row.double(5), moon.elongation, DEGREES, label)
        assertEquals(row.double(6), moon.lit, DEGREES, label)
        assertEquals(row.double(7), moon.tilt, DEGREES, label)
        assertEquals(row.double(8), moon.face, DEGREES, label)
    }

    @TestFactory
    fun moonTimes() = grouped("moon.json", "times", { it.string(0) }) { row ->
        val label = "${row.string(0)} ${row.int(1)}"
        val place = Vectors.place(row.string(0))
        val times = Astronomy.moonTimes(row.int(1), place)
        assertMinute(row.doubleOrNull(2), times.rise, "rise $label")
        assertMinute(row.doubleOrNull(3), times.set, "set $label")
        assertMinute(row.doubleOrNull(4), Astronomy.bestMoonMinute(row.int(1), place), "best $label")
    }

    @TestFactory
    fun tithi() = grouped("tithi.json", "tithi", { "index ${it.int(2)}" }) { row ->
        val label = "${row.int(0)} ${row.double(1)}"
        val tithi = Astronomy.tithiAt(row.int(0), row.double(1))
        assertEquals(row.int(2), tithi.index, label)
        assertEquals(row.int(2), Astronomy.tithiIndexAt(row.int(0), row.double(1)), label)
        assertEquals(row.double(3), tithi.elongation, DEGREES, label)
        assertEquals(row.double(4), tithi.startMinute, MINUTES, label)
        assertEquals(row.double(5), tithi.endMinute, MINUTES, label)
    }

    @TestFactory
    fun zones() = grouped("zones.json", "zones", { it.string(0) }) { row ->
        val label = "${row.string(0)} ${row.double(1)}"
        val moment = Vectors.place(row.string(0)).local(row.double(1))
        assertEquals(row.int(2), moment.serial, label)
        assertEquals(row.double(3), moment.minute, MINUTES, label)
        assertEquals(row.int(4), moment.offsetMinutes, label)
    }

    @TestFactory
    fun sky() = grouped("sky.json", "sky", { it.string(0) }) { row ->
        val label = "${row.string(0)} ${row.int(1)} ${row.double(2)}"
        val colors = Sky.colors(Astronomy.sun(row.int(1), Vectors.place(row.string(0))), row.double(2))
        assertEquals(row.string(3), hex(colors.top), "top $label")
        assertEquals(row.string(4), hex(colors.low), "low $label")
        assertEquals(row.string(5), hex(colors.land), "land $label")
        assertEquals(row.double(6), colors.stars.toDouble(), 1e-6, "stars $label")
    }

    private fun hex(color: Int): String {
        assertEquals(0xFF, color ushr 24, "colour must be opaque")
        return "#%06x".format(color and 0xFFFFFF)
    }

    private fun assertMinute(expected: Double?, actual: Double?, label: String) {
        if (expected == null) {
            assertEquals(null, actual, label)
        } else {
            assertNotNull(actual, label)
            assertEquals(expected, actual!!, MINUTES, label)
        }
    }
}
