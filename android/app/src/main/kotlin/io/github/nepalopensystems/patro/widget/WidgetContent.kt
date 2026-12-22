package io.github.nepalopensystems.patro.widget

import io.github.nepalopensystems.patro.calendar.Astronomy
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.LocalMoment
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.PatroDay
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.Places
import io.github.nepalopensystems.patro.calendar.Tithi
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.data.Settings
import java.time.LocalDate

/** One day in the week and month widgets. */
internal class WidgetCell(
    val big: String,
    val small: String,
    val tithi: String,
    val keyTithi: Boolean,
    val dayOff: Boolean,
    val today: Boolean,
    val inMonth: Boolean,
)

/** Everything the widgets say, for one instant (minutes since the Unix epoch) at [home]. */
internal class WidgetContent(private val settings: Settings, val home: Place, now: Double) {
    private val language = settings.language
    val isNepali = language == Language.NEPALI
    val moment: LocalMoment = home.local(now)

    // A phone clock outside the table shows the table's nearest day.
    val day: PatroDay = checkNotNull(
        PatroCalendar.day(
            moment.serial.coerceIn(
                PatroCalendar.monthStart(0),
                PatroCalendar.monthStart(PatroCalendar.monthCount) - 1,
            ),
        ),
    )
    private val sun = Astronomy.sun(day.serial, home)

    /** The tithi running at this very time, which is not always the day's own. */
    val running: Tithi = Places.Kathmandu.local(now).let { Astronomy.tithiAt(it.serial, it.minute) }

    val big: String = big(day)
    val small: String = small(day)
    val month: String = if (isNepali) nepaliMonth(day) else Names.adMonthShort(day.adMonth)
    val monthYear = if (isNepali) nepaliMonthYear() else englishMonthYear()
    val otherMonthYear = if (isNepali) englishMonthYear() else nepaliMonthYear()
    val otherShort = other("${day.adDay} ${Names.adMonthShort(day.adMonth)}", "$small ${nepaliMonth(day)}")
    val otherDate = other("${day.adDay} ${englishMonthYear()}", "$small ${nepaliMonthYear()}")
    val weekday = Names.weekday(day.weekday, language)
    val tithi = if (settings.showTithi) Names.tithi(day.tithiIndex, language) else ""
    val runningTithi = Names.tithi(running.index, language)
    val sunrise = (if (isNepali) "सूर्योदय " else "Sunrise ") + Names.clockParts(sun.rise, language).time
    val sunset = (if (isNepali) "सूर्यास्त " else "Sunset ") + Names.clockParts(sun.set, language).time
    val weekdays = List(7) { Names.weekdayShort(it, language) }

    fun weekCells(): List<WidgetCell?> = cells(day.serial - day.weekday, 1) { true }

    /** Whole weeks: the Nepali month in Nepali, the English month in English. */
    fun monthCells(): List<WidgetCell?> {
        val days = if (isNepali) {
            val first = PatroCalendar.monthStart(day.monthIndex)
            first..<first + PatroCalendar.monthLength(day.monthIndex)
        } else {
            val first = LocalDate.of(day.adYear, day.adMonth + 1, 1)
            first.toEpochDay().toInt()..<first.plusMonths(1).toEpochDay().toInt()
        }
        val lead = Math.floorMod(days.first - (day.serial - day.weekday), 7)
        return cells(days.first - lead, (lead + days.count() + 6) / 7) { it in days }
    }

    /** The name of the next festival and how far away it is. */
    fun nextHoliday(): Pair<String, String>? {
        if (!settings.showHolidays) return null
        for (ahead in 1..HOLIDAY_SEARCH) {
            val holiday = PatroCalendar.day(day.serial + ahead)?.holiday ?: continue
            return if (isNepali) {
                holiday.ne to Names.number(ahead, language) + " दिनमा"
            } else {
                holiday.en to if (ahead == 1) "in 1 day" else "in $ahead days"
            }
        }
        return null
    }

    /** What a screen reader says for any of the widgets. */
    val description = listOf("$big $monthYear", weekday, otherDate, runningTithi)
        .filter { it.isNotEmpty() }
        .joinToString(", ")

    private fun cells(from: Int, weeks: Int, inMonth: (Int) -> Boolean) = List(weeks * 7) { i ->
        PatroCalendar.day(from + i)?.let {
            WidgetCell(
                big = big(it),
                small = small(it),
                tithi = if (settings.showTithi) Names.tithi(it.tithiIndex, language) else "",
                keyTithi = Names.isKeyTithi(it.tithiIndex),
                dayOff = it.weekday == 6 || (settings.showHolidays && it.holiday != null),
                today = it.serial == day.serial,
                inMonth = inMonth(it.serial),
            )
        }
    }

    private fun big(day: PatroDay): String = if (isNepali) Names.number(day.day, language) else day.adDay.toString()

    private fun small(day: PatroDay): String = other(day.adDay.toString(), Names.number(day.day, Language.NEPALI))

    /** The other calendar's date: English beside Nepali and the other way round, if the person wants to see it. */
    private fun other(english: String, nepali: String) = when {
        !settings.showSecondDate -> ""
        isNepali -> english
        else -> nepali
    }

    private fun nepaliMonth(day: PatroDay): String = Names.month(day.month, Language.NEPALI)

    private fun nepaliMonthYear() = "${nepaliMonth(day)} ${Names.number(day.year, Language.NEPALI)}"

    private fun englishMonthYear() = "${Names.adMonthShort(day.adMonth)} ${day.adYear}"

    private companion object {
        const val HOLIDAY_SEARCH = 120
    }
}
