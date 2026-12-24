package io.github.nepalopensystems.patro.month

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.Screen
import io.github.nepalopensystems.patro.calendar.Astronomy
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroDay
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.Places
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.settings.AccountOffer
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.pressable
import io.github.nepalopensystems.patro.ui.setMoon
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

/** Nepal time is UTC+5:45. */
private const val NEPAL_OFFSET = 345

/** A tithi with its start and end as absolute minutes in Nepal time. */
private data class TithiSpan(val index: Int, val start: Double, val end: Double)

private fun span(serial: Int, minute: Double): TithiSpan {
    val tithi = Astronomy.tithiAt(serial, minute)
    val midnight = serial * 1440.0
    return TithiSpan(tithi.index, midnight + tithi.startMinute, midnight + tithi.endMinute)
}

private fun nepalMinutes(instant: Double): Double = instant + NEPAL_OFFSET

/** The tithi block and the coming up row, which gives way first when there is not enough room. */
@Composable
fun TithiSection(state: PatroState, available: Dp, sixRows: Boolean, modifier: Modifier = Modifier) {
    val shown = animateFloatAsState(if (sixRows) 0f else 1f, tween(300), label = "upcoming")
    Layout(
        content = {
            TithiBlock(state)
            if (state.isOfferingAccount) AccountOffer(state) else Upcoming(state)
        },
        modifier = modifier,
    ) { (block, upcoming), constraints ->
        val loose = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        val top = block.measure(loose)
        val row = upcoming.measure(loose)
        // The row's touch height has some air under its text, which may be cut.
        val fits = top.height + row.height - 8.dp.roundToPx() <= available.roundToPx()
        val height = top.height + if (fits && !sixRows) row.height else 0
        layout(constraints.maxWidth, height) {
            top.place(0, 0)
            if (fits && shown.value > 0f) row.placeWithLayer(0, top.height) { alpha = shown.value.coerceIn(0f, 1f) }
        }
    }
}

@Composable
private fun TithiBlock(state: PatroState) {
    val colors = LocalColors.current
    val language = state.language
    val day = state.day
    val live = state.isLive
    val place = state.place

    val tithi = rememberTithi(state, day, live)
    val elongation: () -> Double = remember(state, day, live, tithi) {
        if (!live) {
            { day.tithi.elongation }
        } else {
            {
                val current = tithi.value
                val share = (nepalMinutes(state.instant) - current.start) / (current.end - current.start)
                (current.index + share.coerceIn(0.0, 0.999)) * 12
            }
        }
    }
    val current = tithi.value
    val till = remember(current, place, language, day) { until(current, place, language, day.serial) }
    val holiday = day.holiday.takeIf { state.settings.showHolidays }
    val line = colors.line

    Row(
        Modifier
            .padding(start = 11.dp, end = 11.dp, top = 10.dp)
            .drawBehind { drawRect(line, size = Size(size.width, 1.dp.toPx())) }
            .padding(top = 15.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MoonOrb(state, day, elongation)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Label(
                    Names.tithi(current.index, language),
                    Modifier.alignByBaseline(),
                    size = 25.sp,
                    lineHeight = 30.sp,
                    weight = FontWeight.Bold,
                )
                Label(
                    Names.paksha(current.index, language),
                    Modifier.alignByBaseline(),
                    size = 14.sp,
                    color = colors.mute,
                )
            }
            Label(till, size = 15.sp, color = colors.mute)
            if (state.screen == Screen.TODAY) MoonLine(state, day, elongation)
            if (holiday != null) {
                Label(
                    state.text(holiday.ne, holiday.en),
                    size = 16.sp,
                    weight = FontWeight.SemiBold,
                    color = colors.red,
                )
            }
        }
    }
}

/**
 * The tithi running at the shown instant, or at sunrise on another day. While dragging it searches again only when the
 * time leaves the tithi already found.
 */
@Composable
private fun rememberTithi(state: PatroState, day: PatroDay, live: Boolean): State<TithiSpan> =
    remember(state, day, live) {
        if (!live) {
            val tithi = day.tithi
            val midnight = day.serial * 1440.0
            val span = TithiSpan(tithi.index, midnight + tithi.startMinute, midnight + tithi.endMinute)
            derivedStateOf { span }
        } else {
            var found: TithiSpan? = null
            derivedStateOf {
                val now = nepalMinutes(state.instant)
                found?.takeIf { now >= it.start && now < it.end }
                    ?: Places.Kathmandu.local(state.instant).let { span(it.serial, it.minute) }.also { found = it }
            }
        }
    }

private fun until(tithi: TithiSpan, place: Place, language: Language, serial: Int): String {
    val end = place.local(tithi.end - NEPAL_OFFSET)
    val time = Names.clock(end.minute, language)
    val days = end.serial - serial
    val next = Names.tithi((tithi.index + 1) % 30, language)
    return if (language == Language.NEPALI) {
        val prefix = if (days > 0) {
            "भोलि "
        } else if (days < 0) {
            "अघिल्लो दिन "
        } else {
            ""
        }
        "$prefix$time सम्म, त्यसपछि $next"
    } else {
        val suffix = if (days > 0) {
            " tomorrow"
        } else if (days < 0) {
            " the day before"
        } else {
            ""
        }
        "Until $time$suffix, then $next"
    }
}

/** Moonrise or moonset and how much of the moon is lit. */
@Composable
private fun MoonLine(state: PatroState, day: PatroDay, elongation: () -> Double) {
    val place = state.place
    val language = state.language
    val times = remember(day, place) { Astronomy.moonTimes(day.serial, place) }
    val lit by remember(elongation) { derivedStateOf { ((1 - cos(elongation() * PI / 180)) * 50).roundToInt() } }
    val rise = times.rise
    val time = Names.clock(rise ?: times.set ?: 0.0, language)
    val percent = Names.number(lit, language)
    Label(
        when {
            lit < 2 -> state.text("आज राति चन्द्रमा देखिँदैन", "No moon to see tonight")

            // Far north the moon can stay up, or down, all day.
            rise == null && times.set == null -> state.text("चन्द्रमा $percent% उज्यालो", "Moon $percent% lit")

            rise != null -> state.text("चन्द्रोदय $time, $percent% उज्यालो", "Moonrise $time, $percent% lit")

            else -> state.text("चन्द्रास्त $time, $percent% उज्यालो", "Moonset $time, $percent% lit")
        },
        size = 15.sp,
        color = LocalColors.current.mute,
    )
}

/** The moon of the moment. Tapping it glides the sky to the best minute to see it, tapping again glides back. */
@Composable
private fun MoonOrb(state: PatroState, day: PatroDay, elongation: () -> Double) {
    val colors = LocalColors.current
    val place = state.place
    val best = remember(day, place) {
        Astronomy.bestMoonMinute(day.serial, place)
            ?: (Astronomy.sun(day.serial, place).set + 100).roundToInt().toDouble()
    }
    val there by remember(state, best) { derivedStateOf { abs(state.minute - best) < 3 } }
    val label = if (there) {
        state.text("अहिलेको आकाशमा फर्कनुहोस्", "Back to the sky now")
    } else {
        state.text("आकाशमा चन्द्रमा हेर्नुहोस्", "See the moon in the sky")
    }
    val lit = remember { Path() }
    Canvas(
        Modifier
            .size(68.dp)
            .pressable(dip = 0.9f) { state.glideShift(if (there) 0.0 else state.shift + best - state.minute) }
            .semantics { contentDescription = label },
    ) {
        val unit = 1.dp.toPx()
        lit.setMoon(elongation(), 33 * unit)
        translate(center.x, center.y) {
            drawCircle(colors.moonOff, 33 * unit, Offset.Zero)
            drawPath(lit, colors.moonOn)
            drawCircle(colors.moonOff, 7 * unit, Offset(-9 * unit, -10 * unit), alpha = 0.13f)
            drawCircle(colors.moonOff, 9 * unit, Offset(8 * unit, 4 * unit), alpha = 0.13f)
            drawCircle(colors.moonOff, 4 * unit, Offset(-7 * unit, 14 * unit), alpha = 0.13f)
            drawCircle(colors.moonRim, 32.5f * unit, Offset.Zero, style = Stroke(unit))
        }
    }
}
