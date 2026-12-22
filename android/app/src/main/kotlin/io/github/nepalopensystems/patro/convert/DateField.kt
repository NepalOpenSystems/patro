package io.github.nepalopensystems.patro.convert

import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.PatroDay
import java.time.YearMonth

/** One wheel of the converter. */
internal enum class DateField(val typeable: Boolean) {
    BS_DAY(true),
    BS_MONTH(false),
    BS_YEAR(true),
    AD_DAY(true),
    AD_MONTH(false),
    AD_YEAR(true),
    ;

    /** The day [steps] rows from [serial], or null past the end of the calendar. */
    fun moved(serial: Int, steps: Int): Int? {
        if (steps == 0) return serial
        val to = when (this) {
            BS_DAY, AD_DAY -> serial + steps
            BS_MONTH -> PatroCalendar.addMonthsBs(serial, steps)
            BS_YEAR -> PatroCalendar.addMonthsBs(serial, 12 * steps)
            AD_MONTH -> PatroCalendar.addMonthsAd(serial, steps)
            AD_YEAR -> PatroCalendar.addMonthsAd(serial, 12 * steps)
        }
        return to.takeIf { it != serial && PatroCalendar.day(it) != null }
    }

    fun text(day: PatroDay, language: Language): String = when (this) {
        BS_DAY -> Names.number(day.day, language)
        BS_MONTH -> Names.month(day.month, language)
        BS_YEAR -> Names.number(day.year, language)
        AD_DAY -> day.adDay.toString()
        AD_MONTH -> Names.adMonth(day.adMonth)
        AD_YEAR -> day.adYear.toString()
    }

    /** The day that a typed number stands for, or null while it is not a valid one. */
    fun typed(day: PatroDay, input: String): Int? {
        val number = parse(input) ?: return null
        return when (this) {
            BS_DAY -> (day.serial + number - day.day)
                .takeIf { number >= 1 && number <= PatroCalendar.monthLength(day.monthIndex) }

            BS_YEAR -> moved(day.serial, number - day.year)
                .takeIf { number in PatroCalendar.FIRST_YEAR..PatroCalendar.LAST_YEAR }

            AD_DAY -> (day.serial + number - day.adDay)
                .takeIf { number >= 1 && number <= YearMonth.of(day.adYear, day.adMonth + 1).lengthOfMonth() }

            AD_YEAR -> moved(day.serial, number - day.adYear).takeIf { number in 1901..2099 }

            BS_MONTH, AD_MONTH -> null
        }
    }

    /** The leading digits, Latin or Devanagari. */
    private fun parse(input: String): Int? {
        var number: Int? = null
        for (c in input.trim()) {
            val digit = when (c) {
                in '0'..'9' -> c - '0'
                in '०'..'९' -> c - '०'
                else -> break
            }
            number = (number ?: 0) * 10 + digit
        }
        return number
    }
}
