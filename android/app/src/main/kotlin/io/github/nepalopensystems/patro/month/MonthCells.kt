package io.github.nepalopensystems.patro.month

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.PatroDay
import io.github.nepalopensystems.patro.data.Settings

/** What one cell of the grid shows. A null cell is outside the calendar table. */
@Immutable
data class CellData(
    val serial: Int,
    val big: String,
    val small: String,
    /** The English month, above the first of it. */
    val monthTag: String,
    val tithi: String?,
    val keyTithi: Boolean,
    val dayOff: Boolean,
    val holidayDot: Boolean,
    val inMonth: Boolean,
    val today: Boolean,
    val selected: Boolean,
    val label: String,
)

@Immutable
data class MonthCells(
    val monthIndex: Int,
    val weeks: List<List<CellData?>>,
    val selectedWeek: Int,
    val selectedWeekday: Int,
    val selectedIsToday: Boolean,
)

@Composable
fun rememberMonthCells(state: PatroState): MonthCells {
    val monthIndex = state.monthIndex
    val selected = state.selected
    val today = state.todaySerial
    val settings = state.settings
    return remember(monthIndex, selected, today, settings) {
        val first = checkNotNull(PatroCalendar.day(PatroCalendar.monthStart(monthIndex)))
        val gridStart = first.serial - first.weekday
        val rows = (first.weekday + PatroCalendar.monthLength(monthIndex) + 6) / 7
        val weeks = List(rows) { row ->
            List(7) { column ->
                PatroCalendar.day(gridStart + row * 7 + column)?.let { day ->
                    cell(day, monthIndex, selected, today, settings)
                }
            }
        }
        val offset = selected - gridStart
        MonthCells(monthIndex, weeks, (offset / 7).coerceIn(0, rows - 1), Math.floorMod(offset, 7), selected == today)
    }
}

private fun cell(day: PatroDay, monthIndex: Int, selected: Int, today: Int, settings: Settings): CellData {
    val language = settings.language
    val showTithi = settings.showTithi
    val showSecondDate = settings.showSecondDate
    val nepali = language == Language.NEPALI
    val nepaliDay = Names.number(day.day, Language.NEPALI)
    val englishDay = day.adDay.toString()
    val holiday = day.holiday.takeIf { settings.showHolidays }
    val tithiIndex = if (showTithi) day.tithiIndex else -1
    val tithi = if (showTithi) Names.tithi(tithiIndex, language) else null
    return CellData(
        serial = day.serial,
        big = if (nepali) nepaliDay else englishDay,
        small = when {
            !showSecondDate -> ""
            nepali -> englishDay
            else -> nepaliDay
        },
        monthTag = if (showSecondDate && nepali && day.adDay == 1) Names.adMonthShort(day.adMonth) else "",
        tithi = tithi,
        keyTithi = showTithi && Names.isKeyTithi(tithiIndex),
        dayOff = day.weekday == 6 || holiday != null,
        holidayDot = holiday != null,
        inMonth = day.monthIndex == monthIndex,
        today = day.serial == today,
        selected = day.serial == selected,
        label = buildString {
            append(nepaliDay).append(' ').append(Names.month(day.month, Language.NEPALI))
            append(", ").append(day.adDay).append(' ').append(Names.adMonth(day.adMonth))
            if (tithi != null) append(", ").append(tithi)
            if (holiday != null) append(", ").append(if (nepali) holiday.ne else holiday.en)
        },
    )
}
