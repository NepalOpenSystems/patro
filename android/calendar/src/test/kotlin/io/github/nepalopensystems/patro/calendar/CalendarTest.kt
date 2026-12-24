package io.github.nepalopensystems.patro.calendar

import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors

private fun serial(y: Int, m: Int, d: Int): Int = LocalDate.of(y, m, d).toEpochDay().toInt()

class CalendarTest {
    @ParameterizedTest(name = "{0}-{1}-{2} BS is {3}")
    @CsvSource(
        "2000, 1, 1, 1943-04-14, 3",
        "2080, 1, 1, 2023-04-14, 5",
        "2081, 1, 1, 2024-04-13, 6",
        "2082, 1, 1, 2025-04-14, 1",
        "2083, 1, 1, 2026-04-14, 2",
        "2083, 9, 7, 2026-12-22, 2",
    )
    fun knownDates(year: Int, month: Int, day: Int, ad: String, weekday: Int) {
        val date = LocalDate.parse(ad)
        val found = requireNotNull(PatroCalendar.day(date.toEpochDay().toInt()))
        assertEquals(listOf(year, month - 1, day), listOf(found.year, found.month, found.day))
        assertEquals(
            listOf(date.year, date.monthValue - 1, date.dayOfMonth),
            listOf(found.adYear, found.adMonth, found.adDay),
        )
        assertEquals(weekday, found.weekday)
    }

    @Test
    fun outOfRange() {
        val first = PatroCalendar.monthStart(0)
        val end = PatroCalendar.monthStart(PatroCalendar.monthCount)
        assertNull(PatroCalendar.day(first - 1))
        assertNull(PatroCalendar.day(end))
        assertNull(PatroCalendar.day(Int.MIN_VALUE))
        assertNull(PatroCalendar.day(Int.MAX_VALUE))
        assertEquals(PatroCalendar.FIRST_YEAR, PatroCalendar.day(first)?.year)
        assertEquals(PatroCalendar.LAST_YEAR, PatroCalendar.day(end - 1)?.year)
        assertEquals((PatroCalendar.LAST_YEAR - PatroCalendar.FIRST_YEAR + 1) * 12, PatroCalendar.monthCount)
        for (serial in listOf(first - 1, end)) {
            assertEquals(serial, PatroCalendar.addMonthsBs(serial, 1))
            assertEquals(serial, PatroCalendar.addMonthsAd(serial, 1))
        }
        for (n in listOf(-1, Int.MIN_VALUE)) {
            assertEquals(first, PatroCalendar.addMonthsBs(first, n))
            assertEquals(first, PatroCalendar.addMonthsAd(first, n))
        }
        for (n in listOf(1, Int.MAX_VALUE)) {
            assertEquals(end - 1, PatroCalendar.addMonthsBs(end - 1, n))
            assertEquals(end - 1, PatroCalendar.addMonthsAd(end - 1, n))
        }
    }

    @Test
    fun monthsRoundTrip() {
        val from = PatroCalendar.monthStart(PatroCalendar.monthIndex(2070, 0))
        val to = PatroCalendar.monthStart(PatroCalendar.monthIndex(2090, 0))
        for (serial in from until to) {
            val day = requireNotNull(PatroCalendar.day(serial))
            for (n in listOf(-13, -1, 1, 12)) {
                if (day.day <= 29) {
                    assertEquals(serial, PatroCalendar.addMonthsBs(PatroCalendar.addMonthsBs(serial, n), -n))
                }
                if (day.adDay <= 28) {
                    assertEquals(serial, PatroCalendar.addMonthsAd(PatroCalendar.addMonthsAd(serial, n), -n))
                }
            }
        }
    }

    @Test
    fun addingMonthsHoldsTheDayInsideTheMonth() {
        assertEquals(serial(2026, 2, 28), PatroCalendar.addMonthsAd(serial(2026, 1, 31), 1))
        assertEquals(serial(2024, 2, 29), PatroCalendar.addMonthsAd(serial(2024, 3, 31), -1))
        val index = PatroCalendar.monthIndex(2083, 0)
        val last = PatroCalendar.monthStart(index) + PatroCalendar.monthLength(index) - 1
        for (n in 1..24) {
            val day = requireNotNull(PatroCalendar.day(PatroCalendar.addMonthsBs(last, n)))
            assertEquals(index + n, day.monthIndex)
            assertEquals(minOf(PatroCalendar.monthLength(index), PatroCalendar.monthLength(index + n)), day.day)
        }
    }

    @Test
    fun tithiIndexMatchesTithiFrom2070To2090() {
        val from = PatroCalendar.monthStart(PatroCalendar.monthIndex(2070, 0))
        val to = PatroCalendar.monthStart(PatroCalendar.monthIndex(2091, 0))
        for (serial in from until to) {
            val day = requireNotNull(PatroCalendar.day(serial))
            assertEquals(day.tithi.index, day.tithiIndex, "serial $serial")
            assertTrue(day.tithiIndex in 0..29)
        }
    }

    @Test
    fun daysAreSharedBetweenThreads() {
        val start = serial(2040, 1, 1)
        val pool = Executors.newFixedThreadPool(8)
        try {
            val results = pool.invokeAll(
                List(8) { java.util.concurrent.Callable { (start until start + 200).map { PatroCalendar.day(it) } } },
            ).map { it.get() }
            for (other in results) other.forEachIndexed { i, day -> assertSame(results[0][i], day) }
        } finally {
            pool.shutdown()
        }
    }

    // The total lunar eclipse of 3 March 2026 peaked at about 11:34 UTC, 17:19 in Nepal,
    // and the total solar eclipse of 12 August 2026 at about 17:46 UTC, 23:31 in Nepal.
    @Test
    fun fullAndNewMoonAtTheEclipsesOf2026() {
        assertEquals(180.0, Astronomy.tithiAt(serial(2026, 3, 3), 1039.0).elongation, 1.0)
        val newMoon = Astronomy.tithiAt(serial(2026, 8, 12), 1411.0).elongation
        assertTrue(newMoon < 1 || newMoon > 359, "elongation $newMoon")
    }

    @Test
    fun kathmanduWinterSun() {
        val sun = Astronomy.sun(serial(2026, 12, 22))
        assertEquals(-23.43, sun.declination, 0.05)
        assertTrue(sun.rise in 400.0..420.0, "rise ${sun.rise}")
        assertTrue(sun.set in 1025.0..1045.0, "set ${sun.set}")
    }
}

class NamesTest {
    @ParameterizedTest(name = "{0} is {1} and {2} {3}")
    @CsvSource(
        "0, 12:00, AM, राति, १२:००",
        "239, 3:59, AM, राति, ३:५९",
        "240, 4:00, AM, बिहान, ४:००",
        "545, 9:05, AM, बिहान, ९:०५",
        "720, 12:00, PM, दिउँसो, १२:००",
        "960, 4:00, PM, साँझ, ४:००",
        "1140, 7:00, PM, राति, ७:००",
        "1439.6, 12:00, AM, राति, १२:००",
        "-1, 11:59, PM, राति, ११:५९",
    )
    fun clock(minute: Double, time: String, half: String, period: String, nepali: String) {
        assertEquals("$time $half", Names.clock(minute, Language.ENGLISH))
        assertEquals("$period $nepali", Names.clock(minute, Language.NEPALI))
        assertEquals(ClockParts("", time, half), Names.clockParts(minute, Language.ENGLISH))
        assertEquals(ClockParts(period, nepali, ""), Names.clockParts(minute, Language.NEPALI))
    }

    @Test
    fun numbersAndNames() {
        assertEquals("२०८३", Names.number(2083, Language.NEPALI))
        assertEquals("2083", Names.number(2083, Language.ENGLISH))
        assertEquals("०१२३४५६७८९ a-b", Names.digits("0123456789 a-b"))
        assertEquals("पुस", Names.month(8, Language.NEPALI))
        assertEquals("Poush", Names.month(8, Language.ENGLISH))
        assertEquals("मंगलबार", Names.weekday(2, Language.NEPALI))
        assertEquals("Tue", Names.weekdayShort(2, Language.ENGLISH))
        assertEquals("December", Names.adMonth(11))
        assertEquals("Dec", Names.adMonthShort(11))
        assertEquals("Purnima", Names.tithi(14, Language.ENGLISH))
        assertEquals("औंसी", Names.tithi(29, Language.NEPALI))
        assertEquals("Pratipada", Names.tithi(15, Language.ENGLISH))
        assertEquals("शुक्ल पक्ष", Names.paksha(0, Language.NEPALI))
        assertEquals("Krishna, waning", Names.paksha(15, Language.ENGLISH))
        assertEquals(listOf(10, 14, 25, 29), (0..29).filter(Names::isKeyTithi))
    }
}

class PlacesTest {
    @Test
    fun knownZonesAndOldAliases() {
        assertEquals(Places.Kathmandu, Places.forZone(ZoneId.of("Asia/Kathmandu")))
        assertEquals(Places.Kathmandu, Places.forZone(ZoneId.of("Asia/Katmandu")))
        assertEquals(Places.byId("del"), Places.forZone(ZoneId.of("Asia/Calcutta")))
        assertEquals(Places.byId("ho-chi-minh-city"), Places.forZone(ZoneId.of("Asia/Saigon")))
        assertEquals(Places.Sydney, Places.forZone(ZoneId.of("Australia/Canberra")))
        assertEquals("per", Places.forZone(ZoneId.of("Australia/Perth")).id.take(3))
        assertNull(Places.byId("here"))
    }

    @Test
    fun aZoneGuessesItsFirstPlace() {
        for (place in Places.all) {
            assertEquals(Places.all.first { it.zone == place.zone }, Places.forZone(place.zone))
            assertEquals(place, Places.byId(place.id))
        }
        assertEquals(Places.all.size, Places.all.map { it.id }.toSet().size)
        // No place is listed under a name that the aliases replace.
        assertTrue(Places.all.none { it.zone.id in zoneAliases })
    }

    @Test
    fun theOldPlacesStayTheGuessOfTheirZones() {
        val old = "ktm syd mel doh dxb ruh kul tyo sel del lon lis nyc dfw lax tor".split(' ')
        for (id in old) assertEquals(id, Places.forZone(checkNotNull(Places.byId(id)).zone).id)
    }

    @Test
    fun searchMatchesTheVectors() {
        for (row in Vectors.rows("search.json", "search")) {
            val query = row.string(0)
            val found = Places.find(query)
            assertEquals(row.int(1), found.size, query)
            assertEquals(row[2].jsonArray.map { it.jsonPrimitive.content }, found.take(8).map { it.id }, query)
        }
    }

    @Test
    fun aStandInIsSearchedLikeAnyPlace() {
        val place = Places.forZone(ZoneId.of("America/Nuuk"))
        assertEquals("here", place.id)
        assertTrue(place.matches("nuu"))
        assertFalse(place.matches("tokyo"))
    }

    /** Far north the moon stays up, or down, for whole days, and the June sun sets after midnight. */
    @Test
    fun reykjavikHasDaysWithoutAMoonriseOrMoonset() {
        val place = checkNotNull(Places.byId("reykjavik"))
        val year = serial(2025, 1, 1)..serial(2025, 12, 31)
        val times = year.map { Astronomy.moonTimes(it, place) }
        assertTrue(times.any { it.rise == null && it.set == null })
        for (day in year) Astronomy.bestMoonMinute(day, place)
        assertTrue(Astronomy.sun(serial(2025, 6, 21), place).set > 1440)
    }

    @Test
    fun unknownZoneGetsAStandIn() {
        val place = Places.forZone(ZoneId.of("America/Nuuk"))
        assertEquals("here", place.id)
        assertEquals("Nuuk", place.en)
        assertEquals("Nuuk", place.ne)
        assertEquals("This place", place.countryEn)
        assertEquals("यो ठाउँ", place.countryNe)
        assertEquals(25.0, place.latitude)
        assertEquals(
            ZoneId.of("America/Nuuk").rules.getStandardOffset(Instant.now()).totalSeconds / 240.0,
            place.longitude,
        )
        assertEquals(Skyline.CITY, place.skyline)
        assertNotNull(Astronomy.sun(serial(2026, 12, 22), place))
    }

    @Test
    fun nepalTimeIsFiveFortyFiveAhead() {
        val moment = Places.Kathmandu.local(serial(2026, 12, 22) * 1440.0)
        assertEquals(LocalMoment(serial(2026, 12, 22), 345.0, 345), moment)
    }
}
