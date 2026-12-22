package io.github.nepalopensystems.patro.month

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.PatroDay
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.MoonIcon
import io.github.nepalopensystems.patro.ui.pressable

private const val TITHI_DAYS = 45
private const val HOLIDAY_DAYS = 200

/** Ekadashi, Purnima and Aunsi. */
private val KeyTithis = listOf(intArrayOf(10, 25), intArrayOf(14), intArrayOf(29))

private class Ahead(val day: PatroDay, val days: Int)

private fun inDays(days: Int, language: Language): String = when {
    language == Language.NEPALI -> if (days == 1) "भोलि" else "${Names.number(days, language)} दिनमा"
    else -> if (days == 1) "Tomorrow" else "In $days days"
}

private fun bothDates(day: PatroDay, language: Language, showSecondDate: Boolean): String {
    val nepali = "${Names.number(day.day, Language.NEPALI)} ${Names.month(day.month, Language.NEPALI)}"
    val english = "${day.adDay} ${Names.adMonthShort(day.adMonth)}"
    val (first, second) = if (language == Language.NEPALI) nepali to english else english to nepali
    return if (showSecondDate) "$first, $second" else first
}

/** The next three key tithis, nearest first. */
@Composable
fun Upcoming(state: PatroState, modifier: Modifier = Modifier) {
    val serial = state.selected
    val next = remember(serial) {
        KeyTithis.mapNotNull { wanted ->
            (1 until TITHI_DAYS).firstNotNullOfOrNull { days ->
                PatroCalendar.day(serial + days)?.takeIf { it.tithiIndex in wanted }?.let { Ahead(it, days) }
            }
        }.sortedBy { it.days }
    }
    val language = state.language
    val mute = LocalColors.current.mute
    Row(modifier.fillMaxWidth().padding(horizontal = 11.dp)) {
        for (ahead in next) {
            val index = ahead.day.tithiIndex
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 64.dp)
                    .pressable { state.select(ahead.day.serial, 1) }
                    .semantics(mergeDescendants = true) { },
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The middle of the tithi, which is close enough at this size.
                    MoonIcon(index * 12 + 6.0, 16.dp)
                    Label(Names.tithi(index, language), size = 15.sp, weight = FontWeight.SemiBold)
                }
                Label(inDays(ahead.days, language), size = 14.sp, color = mute)
                Label(bothDates(ahead.day, language, state.settings.showSecondDate), size = 14.sp, color = mute)
            }
        }
    }
}

private class NextHoliday(val name: String, val ahead: Ahead)

private fun holidaysAfter(serial: Int, language: Language, count: Int): List<NextHoliday> {
    val found = ArrayList<NextHoliday>(count)
    var last: String? = null
    var days = 1
    while (days < HOLIDAY_DAYS && found.size < count) {
        val day = PatroCalendar.day(serial + days)
        val name = day?.holiday?.let { if (language == Language.NEPALI) it.ne else it.en }
        if (day != null && name != null && name != last) found += NextHoliday(name, Ahead(day, days))
        last = name
        days++
    }
    return found
}

/** In place of the tithi block when tithis are turned off: today's holiday and the next ones. */
@Composable
fun HolidaySection(state: PatroState, count: Int, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val language = state.language
    val serial = state.selected
    val show = state.settings.showHolidays
    val holidays = remember(serial, language, show, count) {
        if (show) holidaysAfter(serial, language, count) else emptyList()
    }
    val today = state.day.holiday.takeIf { show }
    val line = if (holidays.isNotEmpty() || today != null) colors.line else Color.Transparent
    Column(
        modifier
            .fillMaxWidth()
            .padding(start = 11.dp, end = 11.dp, top = 10.dp)
            .drawBehind { drawRect(line, size = Size(size.width, 1.dp.toPx())) }
            .padding(top = 11.dp),
    ) {
        if (today != null) {
            Label(
                state.text(today.ne, today.en),
                Modifier.padding(bottom = 4.dp),
                size = 20.sp,
                weight = FontWeight.Bold,
                color = colors.red,
            )
        }
        for (holiday in holidays) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .pressable { state.select(holiday.ahead.day.serial, 1) }
                    .semantics(mergeDescendants = true) { },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Label(holiday.name, size = 17.sp, lineHeight = 25.sp, weight = FontWeight.SemiBold)
                    Label(
                        bothDates(holiday.ahead.day, language, state.settings.showSecondDate),
                        size = 14.sp,
                        lineHeight = 18.sp,
                        color = colors.mute,
                    )
                }
                Label(inDays(holiday.ahead.days, language), size = 15.sp, color = colors.mute)
            }
        }
    }
}
