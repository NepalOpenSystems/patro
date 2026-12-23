package io.github.nepalopensystems.patro.world

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.Overlay
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.Screen
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.LocalMoment
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.LocalReduceMotion
import io.github.nepalopensystems.patro.ui.PillButton
import io.github.nepalopensystems.patro.ui.ambientFrames
import io.github.nepalopensystems.patro.ui.pressable
import io.github.nepalopensystems.patro.ui.sheetRoom
import kotlin.math.abs
import kotlin.math.roundToInt

private const val HOUR = 60.0

/** Where the hour buttons are heading, so that quick taps add up while the sky is still on its way. */
private class HourSteps {
    private var target = 0.0
    private var tappedAt = 0L

    fun next(shift: Double, by: Double): Double {
        val time = SystemClock.uptimeMillis()
        target = (if (time - tappedAt < 900) target else shift) + by
        tappedAt = time
        return target
    }

    fun forget() {
        tappedAt = 0L
    }
}

/** The same moment everywhere. Dragging sideways moves it for every place at once. */
@Composable
fun WorldSheet(state: PatroState, modifier: Modifier = Modifier) {
    val room = LocalMetrics.current.sheetRoom(Screen.WORLD)
    val steps = remember { HourSteps() }
    val seconds = frameSeconds()
    Box(modifier) {
        Column(Modifier.fillMaxWidth().height(room).padding(start = 24.dp, end = 24.dp, top = 18.dp)) {
            Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                Label(
                    state.text("विश्व समय", "World time"),
                    Modifier.weight(1f),
                    size = 26.sp,
                    weight = FontWeight.Bold,
                )
                PillButton(state.text("ठाउँ थप्नुहोस्", "Add place")) { state.overlay = Overlay.PLACES }
            }
            LazyColumn(
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 536.dp)
                    .dragTime(state, steps),
            ) {
                items(state.places, key = { it.id }) { PlaceSky(state, it, seconds) }
            }
            TimeButtons(state, steps)
            Hint(state)
        }
    }
}

/** One frame clock for every loop in the list, or null when animations are off. */
@Composable
private fun frameSeconds(): (() -> Float)? {
    val still = LocalReduceMotion.current
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        val start = withInfiniteAnimationFrameNanos { it }
        ambientFrames { seconds.floatValue = (it - start) / 1e9f }
    }
    val read = remember { { seconds.floatValue } }
    return if (still) null else read
}

private class Drag(var from: Double = 0.0, var pixels: Float = 0f)

/** Dragging right goes back in time, in steps that keep the home clock on quarter hours. */
@Composable
private fun Modifier.dragTime(state: PatroState, steps: HourSteps): Modifier {
    val density = LocalDensity.current.density
    val drag = remember { Drag() }
    val draggable = rememberDraggableState { delta ->
        drag.pixels += delta
        val shift = drag.from - drag.pixels / density * 1440 / STRIP_WIDTH
        state.dragShift(if (abs(shift) < 10) 0.0 else snapToQuarter(state, shift))
    }
    return draggable(
        draggable,
        Orientation.Horizontal,
        onDragStarted = {
            steps.forget()
            drag.from = state.shift
            drag.pixels = 0f
        },
    )
}

private fun snapToQuarter(state: PatroState, shift: Double): Double {
    val minute = state.home.local(state.now + shift).minute
    return shift + (minute / 15).roundToInt() * 15 - minute
}

/** A length of time in words, empty for none. */
private fun duration(minutes: Double, language: Language): String {
    val total = abs(minutes).roundToInt()
    val hours = total / 60
    val rest = total % 60
    val nepali = language == Language.NEPALI
    val h = if (hours > 0) Names.number(hours, language) + if (nepali) " घण्टा" else " h" else ""
    val m = if (rest > 0) " " + Names.number(rest, language) + if (nepali) " मिनेट" else " min" else ""
    return (h + m).trim()
}

private data class Reading(val sub: String, val date: String, val before: String, val time: String, val after: String)

private fun reading(state: PatroState, place: Place, moment: LocalMoment): Reading {
    val language = state.language
    val ahead = (moment.offsetMinutes - state.home.local(state.instant).offsetMinutes).toDouble()
    val difference = duration(ahead, language)
    val sub = when {
        place == state.home -> state.text("तपाईं यहाँ", "You are here")
        difference.isEmpty() -> state.text("उही समय", "same time")
        else -> difference + " " + if (ahead < 0) state.text("पछाडि", "behind") else state.text("अगाडि", "ahead")
    }
    val date = PatroCalendar.day(moment.serial)?.let { day ->
        val nepali = "${Names.digits(day.day.toString())} ${Names.month(day.month, Language.NEPALI)}"
        val english = "${day.adDay} ${Names.adMonthShort(day.adMonth)}"
        val (first, second) = if (state.isNepali) nepali to english else english to nepali
        val both = if (state.settings.showSecondDate) "$first, $second" else first
        "${Names.weekdayShort(day.weekday, language)}, $both"
    }.orEmpty()
    val clock = Names.clockParts(moment.minute, language)
    return Reading(sub, date, clock.before, clock.time, clock.after)
}

@Composable
private fun PlaceSky(state: PatroState, place: Place, seconds: (() -> Float)?) {
    val mute = LocalColors.current.mute
    val moment = remember(state, place) { derivedStateOf { place.local(state.instant) } }
    val reading by remember(state, place, moment) { derivedStateOf { reading(state, place, moment.value) } }
    Column(Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 7.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                Column(
                    Modifier.heightIn(min = 44.dp).pressable { state.openPlace(place) },
                    verticalArrangement = Arrangement.Center,
                ) {
                    Label(
                        state.placeName(place),
                        size = 20.sp,
                        lineHeight = 24.sp,
                        weight = FontWeight.Bold,
                        autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 20.sp),
                    )
                    Label(reading.sub, size = 14.5.sp, lineHeight = 19.sp, color = mute)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Row(Modifier.height(32.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (reading.before.isNotEmpty()) {
                        Label(reading.before, Modifier.alignByBaseline(), size = 15.sp, color = mute)
                    }
                    Label(
                        reading.time,
                        Modifier.alignByBaseline(),
                        size = 32.sp,
                        lineHeight = 32.sp,
                        weight = FontWeight.SemiBold,
                    )
                    if (reading.after.isNotEmpty()) {
                        Label(reading.after, Modifier.alignByBaseline(), size = 15.sp, color = mute)
                    }
                }
                Label(reading.date, size = 14.5.sp, lineHeight = 19.sp, color = mute)
            }
        }
        Box(Modifier.padding(top = 5.dp)) { SkyStrip(state, place, { moment.value }, seconds) }
    }
}

@Composable
private fun TimeButtons(state: PatroState, steps: HourSteps) {
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp).height(48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HourButton("M12.5 4l-6 6 6 6", state.text("एक घण्टा अघि", "One hour back")) {
            state.glideShift(steps.next(state.shift, -HOUR))
        }
        val colors = LocalColors.current
        val shifted = state.isShifted
        val fill = animateColorAsState(if (shifted) colors.button else colors.bar, tween(250), label = "back to now")
        Box(
            Modifier
                .weight(1f)
                .height(48.dp)
                .pressable {
                    steps.forget()
                    state.glideShift(0.0)
                }
                .drawBehind { drawRoundRect(fill.value, cornerRadius = CornerRadius(16.dp.toPx())) },
            contentAlignment = Alignment.Center,
        ) {
            Label(
                if (shifted) state.text("अहिलेमा फर्कनुहोस्", "Back to now") else state.text("अहिले", "Now"),
                size = 17.sp,
                weight = FontWeight.SemiBold,
                color = if (shifted) Color.White else colors.ink,
            )
        }
        HourButton("M7.5 4l6 6-6 6", state.text("एक घण्टा पछि", "One hour forward")) {
            state.glideShift(steps.next(state.shift, HOUR))
        }
    }
}

@Composable
private fun HourButton(icon: String, label: String, onClick: () -> Unit) {
    val colors = LocalColors.current
    Box(
        Modifier
            .width(64.dp)
            .height(48.dp)
            .pressable(onClick = onClick)
            .semantics { contentDescription = label }
            .background(colors.bar, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) { LineIcon(icon, colors.ink, size = 20.dp, viewport = 20f, stroke = 2.2f) }
}

@Composable
private fun Hint(state: PatroState) {
    val hint by remember(state) {
        derivedStateOf {
            val shift = state.shift
            if (abs(shift) < 0.5) {
                state.text("समय सार्न दायाँ बायाँ तान्नुहोस्", "Drag sideways to move through time")
            } else {
                duration(shift, state.language) +
                    if (shift > 0) state.text(" पछि", " later") else state.text(" अघि", " earlier")
            }
        }
    }
    Label(
        hint,
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
        size = 14.5.sp,
        color = LocalColors.current.mute,
        align = TextAlign.Center,
    )
}
