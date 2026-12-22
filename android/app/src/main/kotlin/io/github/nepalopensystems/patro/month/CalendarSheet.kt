package io.github.nepalopensystems.patro.month

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.Screen
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.pressable
import io.github.nepalopensystems.patro.ui.sheetRoom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val HandleHeight = 26.dp
private val HeaderHeight = 44.dp
private val WeekdaysHeight = 24.dp
private val DragThreshold = 40.dp

/** The calendar on the Today screen (one week) and the Month screen. */
@Composable
fun CalendarSheet(state: PatroState, modifier: Modifier = Modifier) {
    val metrics = LocalMetrics.current
    val monthIndex = state.monthIndex
    val month = state.screen == Screen.MONTH
    val grid = rememberMonthCells(state)
    val rows = grid.weeks.size
    PrecomputeNeighbours(monthIndex)

    val gridTarget = CellHeight * if (month) rows else 1
    val available = metrics.sheetRoom(state.screen) - HandleHeight - HeaderHeight - WeekdaysHeight - gridTarget
    val drag = Modifier.pointerInput(state) {
        var total = 0f
        detectVerticalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = {
                val opens = total < -DragThreshold.toPx() && state.screen == Screen.TODAY
                val folds = total > DragThreshold.toPx() && state.screen == Screen.MONTH
                if (opens || folds) state.toggleMonth()
            },
        ) { change, amount ->
            change.consume()
            total += amount
        }
    }

    Layout(
        content = {
            Column(drag) {
                Handle(state)
                Header(state, monthIndex)
                Weekdays(state)
            }
            Box(drag) { MonthGrid(state, grid, month) }
            Box(Modifier.verticalScroll(rememberScrollState())) {
                if (state.settings.showTithi) {
                    TithiSection(state, available, sixRows = month && rows > 5)
                } else {
                    HolidaySection(state, count = if (month && rows > 5) 2 else 3)
                }
            }
        },
        modifier = modifier.padding(horizontal = 13.dp),
    ) { (top, weeks, below), constraints ->
        val width = constraints.maxWidth
        val loose = Constraints(minWidth = width, maxWidth = width)
        val header = top.measure(loose)
        val days = weeks.measure(loose)
        val used = header.height + days.height
        val room = (metrics.sheetRoom(state.screen).roundToPx() - used).coerceAtLeast(0)
        val rest = below.measure(Constraints(minWidth = width, maxWidth = width, maxHeight = room))
        layout(width, constraints.maxHeight) {
            header.place(0, 0)
            days.place(0, header.height)
            rest.place(0, used)
        }
    }
}

/** Sunrise tithis of the months on either side, so that a swipe finds them ready. */
@Composable
private fun PrecomputeNeighbours(monthIndex: Int) {
    LaunchedEffect(monthIndex) {
        withContext(Dispatchers.Default) {
            for (index in intArrayOf(monthIndex + 1, monthIndex - 1)) {
                if (index !in 0 until PatroCalendar.monthCount) continue
                val first = PatroCalendar.monthStart(index)
                for (serial in first - 6..first + PatroCalendar.monthLength(index) + 6) {
                    PatroCalendar.day(serial)?.tithiIndex
                }
            }
        }
    }
}

@Composable
private fun Handle(state: PatroState) {
    val label = if (state.screen == Screen.MONTH) {
        state.text("हप्ता मात्र देखाउनुहोस्", "Show one week")
    } else {
        state.text("पूरा महिना देखाउनुहोस्", "Show full month")
    }
    Box(
        Modifier.fillMaxWidth().height(HandleHeight)
            .pressable { state.toggleMonth() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Spacer(Modifier.size(40.dp, 5.dp).background(LocalColors.current.grab, RoundedCornerShape(3.dp)))
    }
}

@Composable
private fun Header(state: PatroState, monthIndex: Int) {
    val language = state.language
    val (title, span) = remember(monthIndex, language) {
        val start = PatroCalendar.monthStart(monthIndex)
        val first = checkNotNull(PatroCalendar.day(start))
        val last = checkNotNull(PatroCalendar.day(start + PatroCalendar.monthLength(monthIndex) - 1))
        val firstYear = if (first.adYear != last.adYear) " ${first.adYear}" else ""
        "${Names.month(first.month, language)} ${Names.number(first.year, language)}" to
            "${Names.adMonthShort(first.adMonth)}$firstYear – ${Names.adMonthShort(last.adMonth)} ${last.adYear}"
    }
    Row(
        Modifier.fillMaxWidth().height(HeaderHeight).padding(start = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f)) {
            Label(title, Modifier.alignByBaseline(), size = 22.sp, weight = FontWeight.Bold)
            Label(
                span,
                Modifier.alignByBaseline().padding(start = 10.dp),
                size = 15.sp,
                color = LocalColors.current.mute,
            )
        }
        Arrow("M12.5 4l-6 6 6 6", state.text("अघिल्लो", "Previous")) { state.step(-1) }
        Arrow("M7.5 4l6 6-6 6", state.text("अर्को", "Next")) { state.step(1) }
    }
}

@Composable
private fun Arrow(path: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(HeaderHeight).pressable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(path, LocalColors.current.ink, size = 20.dp, viewport = 20f, stroke = 2.2f)
    }
}

@Composable
private fun Weekdays(state: PatroState) {
    val colors = LocalColors.current
    Row(Modifier.height(WeekdaysHeight)) {
        for (weekday in 0..6) {
            Label(
                Names.weekdayShort(weekday, state.language),
                Modifier.width(CellWidth),
                size = 14.sp,
                lineHeight = 19.sp,
                weight = FontWeight.Medium,
                color = if (weekday == 6) colors.red else colors.mute,
                align = TextAlign.Center,
            )
        }
    }
}
