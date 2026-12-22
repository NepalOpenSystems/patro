package io.github.nepalopensystems.patro.widget

import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Places
import io.github.nepalopensystems.patro.data.Settings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class WidgetContentTest {
    /** 22 December 2026, 9:41 in Kathmandu. */
    private val morning =
        LocalDate.of(2026, 12, 22).toEpochSecond(LocalTime.of(9, 41), ZoneOffset.ofHoursMinutes(5, 45)) / 60.0

    private fun content(settings: Settings = Settings(), now: Double = morning) =
        WidgetContent(settings, Places.Kathmandu, now)

    @Test
    fun `says the day in Nepali`() {
        val content = content()
        assertEquals("७", content.big)
        assertEquals("22", content.small)
        assertEquals("पुस २०८३", content.monthYear)
        assertEquals("22 Dec 2026", content.otherDate)
        assertEquals("मंगलबार", content.weekday)
        assertEquals("त्रयोदशी", content.tithi)
        assertEquals("सूर्योदय ६:५१", content.sunrise)
        assertEquals("सूर्यास्त ५:१४", content.sunset)
    }

    @Test
    fun `says the day in English`() {
        val content = content(Settings(language = Language.ENGLISH))
        assertEquals("22", content.big)
        assertEquals("Dec 2026", content.monthYear)
        assertEquals("७ पुस", content.otherShort)
        assertEquals("Udhauli, Yomari Punhi" to "in 2 days", content.nextHoliday())
    }

    @Test
    fun `turns over at local midnight`() {
        val midnight = morning + (24 * 60 - 9 * 60 - 41)
        assertEquals("७", content(now = midnight - 1).big)
        assertEquals("८", content(now = midnight).big)
    }

    @Test
    fun `the week holds today once`() {
        val week = content().weekCells()
        assertEquals(7, week.size)
        assertEquals(2, week.indexOfFirst { it?.today == true })
        assertEquals(1, week.count { it?.today == true })
    }

    @Test
    fun `each language shows its own month in whole weeks`() {
        val nepali = content().monthCells().filterNotNull()
        assertEquals(0, nepali.size % 7)
        assertEquals("१", nepali.first { it.inMonth }.big)
        val english = content(Settings(language = Language.ENGLISH)).monthCells().filterNotNull()
        assertEquals(0, english.size % 7)
        assertEquals(31, english.count { it.inMonth })
        assertEquals("1", english.first { it.inMonth }.big)
    }

    @Test
    fun `follows the settings`() {
        val content = content(Settings(showTithi = false, showSecondDate = false, showHolidays = false))
        assertEquals("", content.tithi)
        assertEquals("", content.otherDate)
        assertNull(content.nextHoliday())
        assertFalse(content.weekCells().filterNotNull().any { it.small.isNotEmpty() || it.tithi.isNotEmpty() })
    }

    @Test
    fun `a clock outside the table still draws`() {
        assertEquals(7, content(now = 0.0 - 200 * 365 * 1440.0).weekCells().size)
        assertEquals(7, content(now = 200 * 365 * 1440.0).weekCells().size)
    }

    @Test
    fun `a resized widget takes the layout for its shape`() {
        assertEquals(WidgetKind.SMALL_DATE, WidgetKind.DATE.fitting(180f, 95f))
        assertEquals(WidgetKind.DATE, WidgetKind.SMALL_DATE.fitting(180f, 200f))
        assertEquals(WidgetKind.WEEK_STRIP, WidgetKind.WEEK.fitting(380f, 95f))
        assertEquals(WidgetKind.WEEK, WidgetKind.WEEK_STRIP.fitting(380f, 200f))
    }
}
