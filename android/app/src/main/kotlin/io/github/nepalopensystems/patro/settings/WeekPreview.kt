package io.github.nepalopensystems.patro.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.PatroDay
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.sky.SkyCrop
import io.github.nepalopensystems.patro.sky.SkyPicture
import io.github.nepalopensystems.patro.ui.BaseText
import io.github.nepalopensystems.patro.ui.FoldEasing
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalFonts
import io.github.nepalopensystems.patro.ui.LocalTheme
import kotlin.math.roundToInt

private const val FOLD_MILLIS = 420
private const val STAGGER_MILLIS = 28
private val InkEasing = CubicBezierEasing(0f, 0f, 0.58f, 1f)

private val PreviewCrop = SkyCrop(0f, 226f, 390f, 98f)

/** Darkens the sky behind the clocks. */
private val PreviewShade = Brush.verticalGradient(
    0f to Color(0x940A1024),
    0.45f to Color(0x800A1024),
    1f to Color(0x000A1024),
)

/** The sky over home right now, in the theme being worn. */
@Composable
internal fun HomeSky(
    state: PatroState,
    crop: SkyCrop,
    modifier: Modifier = Modifier,
    showMoon: Boolean = false,
    minute: Double? = null,
) {
    val home = state.home
    val now = remember(home, minute) { { minute ?: home.local(state.now).minute } }
    val today = home.local(state.now).serial
    SkyPicture(LocalTheme.current, home, today, crop, now, modifier, showMoon)
}

/** This week as the calendar will show it. What a toggle turns off folds away, one day after the other. */
@Composable
internal fun WeekPreview(state: PatroState, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val today = state.home.local(state.now).serial
    val week = remember(today) {
        val sunday = today - checkNotNull(PatroCalendar.day(today)).weekday
        List(7) { checkNotNull(PatroCalendar.day(sunday + it)) }
    }
    val ink = inkIn(state.settings.font)
    Column(
        modifier
            .fillMaxWidth()
            .bleed(11.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(colors.card)
            .padding(bottom = 6.dp)
            .clearAndSetSemantics { }
            .graphicsLayer {
                alpha = ink.value
                translationY = (1 - ink.value) * 5.dp.toPx()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(92.dp), contentAlignment = Alignment.TopCenter) {
            HomeSky(state, PreviewCrop, Modifier.fillMaxSize(), showMoon = true)
            Spacer(Modifier.fillMaxWidth().height(56.dp).background(PreviewShade))
            Clocks(state, Modifier.padding(top = 6.dp))
        }
        Row(Modifier.padding(top = 6.dp)) {
            week.forEachIndexed { index, day ->
                PreviewDay(state, day, index, isToday = day.serial == state.todaySerial)
            }
        }
    }
}

/** Goes from 0 to 1 each time [key] changes, but not when the panel opens. */
@Composable
private fun inkIn(key: Any): State<Float> {
    val ink = remember { Animatable(1f) }
    var last by remember { mutableStateOf(key) }
    LaunchedEffect(key) {
        if (key == last) return@LaunchedEffect
        last = key
        ink.snapTo(0f)
        ink.animateTo(1f, tween(400, easing = InkEasing))
    }
    return ink.asState()
}

@Composable
private fun Clocks(state: PatroState, modifier: Modifier = Modifier) {
    val other = state.other
    val second = fold(state.settings.showSecondClock && other != null, 0)
    Row(modifier) {
        Clock(state, state.home)
        if (other != null) {
            Box(Modifier.foldWidth(170.dp, second)) { Clock(state, other, Modifier.padding(start = 18.dp)) }
        }
    }
}

@Composable
private fun Clock(state: PatroState, place: Place, modifier: Modifier = Modifier) {
    val time by remember(state, place) {
        derivedStateOf { Names.clock(place.local(state.now).minute, state.language) }
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Label(state.placeName(place), size = 14.sp, lineHeight = 22.sp, color = Color.White)
        Label(time, size = 14.sp, lineHeight = 22.sp, weight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
private fun PreviewDay(state: PatroState, day: PatroDay, index: Int, isToday: Boolean) {
    val colors = LocalColors.current
    val fonts = LocalFonts.current
    val tithi = fold(state.settings.showTithi, index)
    val second = fold(state.settings.showSecondDate, index)
    val holidays = fold(state.settings.showHolidays, index)

    /** [plain] turning red when this day is off. */
    fun dayColor(plain: Color) = ColorProducer {
        when {
            isToday -> Color.White
            day.weekday == 6 -> colors.red
            day.holiday != null -> lerp(plain, colors.red, holidays.value)
            else -> plain
        }
    }
    val main = dayColor(colors.ink)
    val side = dayColor(colors.mute)
    val nepaliDay = Names.digits(day.day.toString())
    val englishDay = day.adDay.toString()

    Box(
        Modifier
            .size(52.dp, 56.dp)
            .then(if (isToday) Modifier.background(colors.button, RoundedCornerShape(17.dp)) else Modifier),
    ) {
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(Modifier.height(32.dp).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                PreviewText(
                    if (state.isNepali) nepaliDay else englishDay,
                    main,
                    size = 22.sp,
                    lineHeight = 28.sp,
                    weight = FontWeight.SemiBold,
                    modifier = Modifier.graphicsLayer {
                        // Bigger when there is no tithi below to make room for.
                        val scale = lerp(25f / 22f, 1f, tithi.value)
                        scaleX = scale
                        scaleY = scale
                    },
                )
                Column(Modifier.foldWidth(29.dp, second).padding(start = 3.dp)) {
                    if (state.isNepali && day.adDay == 1) {
                        PreviewText(Names.adMonthShort(day.adMonth), side, 10.5.sp, 13.sp, FontWeight.Bold)
                    }
                    PreviewText(if (state.isNepali) englishDay else nepaliDay, side, 13.sp, 13.sp, FontWeight.Medium)
                }
            }
            val key = Names.isKeyTithi(day.tithiIndex)
            PreviewText(
                Names.tithi(day.tithiIndex, state.language),
                ColorProducer {
                    if (isToday) {
                        Color.White
                    } else if (key) {
                        colors.gold
                    } else {
                        colors.mute
                    }
                },
                size = 11.5.sp,
                lineHeight = 16.sp,
                weight = if (key) FontWeight.Bold else FontWeight.Normal,
                family = fonts.narrow,
                modifier = Modifier.foldHeight(16.dp, tithi),
            )
        }
        if (day.holiday != null) {
            Box(
                Modifier
                    .padding(start = 23.dp, top = 2.dp)
                    .size(5.dp)
                    .graphicsLayer {
                        scaleX = holidays.value
                        scaleY = holidays.value
                    }
                    .drawBehind { drawCircle(if (isToday) Color.White else colors.red) },
            )
        }
    }
}

@Composable
private fun PreviewText(
    text: String,
    color: ColorProducer,
    size: TextUnit,
    lineHeight: TextUnit,
    weight: FontWeight,
    modifier: Modifier = Modifier,
    family: FontFamily = LocalFonts.current.text,
) {
    val style = remember(size, lineHeight, weight, family) {
        BaseText.merge(TextStyle(fontSize = size, lineHeight = lineHeight, fontWeight = weight, fontFamily = family))
    }
    BasicText(text, modifier, style, softWrap = false, maxLines = 1, color = color)
}

@Composable
private fun fold(shown: Boolean, index: Int): State<Float> = animateFloatAsState(
    if (shown) 1f else 0f,
    tween(FOLD_MILLIS, delayMillis = index * STAGGER_MILLIS, easing = FoldEasing),
    label = "fold",
)

/** Narrows to nothing as [fraction] goes to 0, never wider than [max]. */
private fun Modifier.foldWidth(max: Dp, fraction: State<Float>): Modifier = graphicsLayer {
    clip = true
    alpha = fraction.value
}.layout { measurable, _ ->
    val placeable = measurable.measure(Constraints())
    val width = (minOf(placeable.width, max.roundToPx()) * fraction.value).roundToInt().coerceAtLeast(0)
    layout(width, placeable.height) { placeable.place(0, 0) }
}

/** Shrinks to no height as [fraction] goes to 0, lifting away as it goes. */
private fun Modifier.foldHeight(full: Dp, fraction: State<Float>): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val height = (full.toPx() * fraction.value).roundToInt().coerceAtLeast(0)
    layout(placeable.width, height) {
        placeable.placeWithLayer(0, 0) {
            alpha = fraction.value
            translationY = (fraction.value - 1) * 6.dp.toPx()
        }
    }
}
