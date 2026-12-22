package io.github.nepalopensystems.patro.month

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalFonts
import io.github.nepalopensystems.patro.ui.SettleEasing
import io.github.nepalopensystems.patro.ui.Simrik
import io.github.nepalopensystems.patro.ui.patroSpring
import io.github.nepalopensystems.patro.ui.pressable
import kotlin.math.roundToInt

val CellWidth = 52.dp
val CellHeight = 56.dp
private val SwipeThreshold = 44.dp

/** The weeks of the month. Folded, only the chosen week has any height. */
@Composable
fun MonthGrid(state: PatroState, cells: MonthCells, month: Boolean, modifier: Modifier = Modifier) {
    val open = remember { Animatable(if (month) 1f else 0f) }
    LaunchedEffect(month) { open.animateTo(if (month) 1f else 0f, patroSpring()) }
    val progress = open.asState()
    // The hidden weeks wait for the first frame, to keep startup short.
    var warm by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        warm = true
    }
    val pick: (Int) -> Unit = remember(state) {
        { serial ->
            val target = PatroCalendar.day(serial)
            if (target != null) state.select(serial, target.monthIndex.compareTo(state.monthIndex).coerceIn(-1, 1))
        }
    }

    val slide = rememberSlide(state)
    val direction = state.direction
    Box(
        modifier
            .pointerInput(state) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (total < -SwipeThreshold.toPx()) state.step(1)
                        if (total > SwipeThreshold.toPx()) state.step(-1)
                    },
                ) { change, amount ->
                    change.consume()
                    total += amount
                }
            }
            .graphicsLayer {
                translationX = (1 - slide.value) * 60.dp.toPx() * direction
                alpha = slide.value.coerceIn(0f, 1f)
            },
    ) {
        Highlight(cells, progress)
        Column {
            cells.weeks.forEachIndexed { index, week ->
                key(index) {
                    val chosen = index == cells.selectedWeek
                    if (chosen || month || warm) Week(week, progress, chosen, hidden = !chosen && !month, pick)
                }
            }
        }
    }
}

/** 0 to 1 each time the calendar moves a week or a month. */
@Composable
private fun rememberSlide(state: PatroState): State<Float> {
    val rolls = state.rolls
    val initial = remember { rolls }
    val slide = remember(rolls) { Animatable(if (rolls == initial || state.direction == 0) 1f else 0f) }
    LaunchedEffect(slide) { slide.animateTo(1f, tween(420, easing = SettleEasing)) }
    return slide.asState()
}

@Composable
private fun Highlight(cells: MonthCells, open: State<Float>) {
    val column = animateFloatAsState(cells.selectedWeekday.toFloat(), patroSpring(), label = "column")
    val row = animateFloatAsState(cells.selectedWeek.toFloat(), patroSpring(), label = "row")
    val color = animateColorAsState(
        if (cells.selectedIsToday) Simrik else LocalColors.current.selected,
        tween(300),
        label = "highlight",
    )
    Spacer(
        Modifier
            .offset(1.dp, 1.dp)
            .size(50.dp, 54.dp)
            .graphicsLayer {
                translationX = column.value * CellWidth.toPx()
                translationY = row.value * CellHeight.toPx() * open.value.coerceAtLeast(0f)
            }
            .drawBehind { drawRoundRect(color.value, cornerRadius = CornerRadius(16.dp.toPx())) },
    )
}

@Composable
private fun Week(week: List<CellData?>, open: State<Float>, chosen: Boolean, hidden: Boolean, pick: (Int) -> Unit) {
    Row(
        Modifier
            .layout { measurable, constraints ->
                val row = measurable.measure(constraints)
                val height = if (chosen) row.height else (row.height * open.value.coerceAtLeast(0f)).roundToInt()
                layout(row.width, height) { row.place(0, 0) }
            }
            .graphicsLayer {
                clip = true
                alpha = if (chosen) 1f else open.value.coerceIn(0f, 1f)
            }
            .then(if (hidden) Modifier.clearAndSetSemantics { } else Modifier),
    ) {
        for (cell in week) {
            if (cell == null) Spacer(Modifier.size(CellWidth, CellHeight)) else DayCell(cell, pick)
        }
    }
}

@Composable
private fun DayCell(cell: CellData, pick: (Int) -> Unit) {
    val colors = LocalColors.current
    val filled = cell.selected && cell.today
    val main = when {
        filled -> Color.White
        cell.dayOff -> colors.red
        else -> colors.ink
    }
    val second = if (filled || cell.dayOff) main else colors.mute
    val shape = RoundedCornerShape(17.dp)
    Box(
        Modifier
            .size(CellWidth, CellHeight)
            .pressable { pick(cell.serial) }
            .semantics {
                contentDescription = cell.label
                selected = cell.selected
            }
            .graphicsLayer { alpha = if (cell.inMonth) 1f else 0.38f }
            .then(if (cell.today && !cell.selected) Modifier.border(2.dp, colors.red, shape) else Modifier),
    ) {
        Column(
            Modifier.fillMaxSize().clearAndSetSemantics { },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val withTithi = cell.tithi != null
            Row(
                Modifier.height(if (withTithi) 32.dp else 52.dp).padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Label(
                    cell.big,
                    size = if (withTithi) 22.sp else 25.sp,
                    lineHeight = 28.sp,
                    weight = FontWeight.SemiBold,
                    color = main,
                )
                Column {
                    if (cell.monthTag.isNotEmpty()) {
                        Label(
                            cell.monthTag,
                            size = 10.5.sp,
                            lineHeight = 11.sp,
                            weight = FontWeight.Bold,
                            color = second,
                        )
                    }
                    if (cell.small.isNotEmpty()) {
                        Label(cell.small, size = 13.sp, lineHeight = 11.sp, weight = FontWeight.Medium, color = second)
                    }
                }
            }
            if (cell.tithi != null) {
                Label(
                    cell.tithi,
                    Modifier.wrapContentWidth(unbounded = true),
                    size = 11.5.sp,
                    lineHeight = 16.sp,
                    weight = if (cell.keyTithi) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                        filled -> Color.White
                        cell.keyTithi -> colors.gold
                        else -> colors.mute
                    },
                    family = LocalFonts.current.narrow,
                )
            }
        }
        if (cell.holidayDot) {
            Spacer(Modifier.offset(23.dp, 2.dp).size(5.dp).drawBehind { drawCircle(main) })
        }
    }
}
