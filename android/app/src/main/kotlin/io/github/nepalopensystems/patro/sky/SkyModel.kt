package io.github.nepalopensystems.patro.sky

import androidx.compose.ui.graphics.Path
import io.github.nepalopensystems.patro.calendar.Astronomy
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.calendar.SunDay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

// Design coordinates: 390 wide, the horizon at [HORIZON], the composable's bottom at [BOTTOM].
internal const val WIDTH = 390f
internal const val BOTTOM = 430f
internal const val HORIZON = 322f

internal const val GOLD = 0xFFFFD25E.toInt()
internal const val WHITE = 0xFFFFFFFF.toInt()

internal fun xAt(minute: Double): Float = (minute / 1440 * WIDTH).toFloat()

/** The sun's height on the picture. Below the horizon it sinks at most 40 units. */
internal fun yAt(sun: SunDay, minute: Double): Float {
    val height = 150 * sin(Astronomy.altitude(sun, minute) * PI / 180)
    return (if (height > 0) HORIZON - height else HORIZON + 40 * tanh(-height / 40)).toFloat()
}

private fun arc(sun: SunDay, from: Double, to: Double) = Path().apply {
    if (to - from < 1) return@apply
    for (i in 0..40) {
        val minute = from + (to - from) * i / 40
        if (i == 0) moveTo(xAt(minute), yAt(sun, minute)) else lineTo(xAt(minute), yAt(sun, minute))
    }
}

/** What only changes with the day or the place. */
internal class SkyDay(val serial: Int, val place: Place) {
    val sun: SunDay = Astronomy.sun(serial, place)
    val dayArc = arc(sun, sun.rise, sun.set)
    val dawnArc = arc(sun, 0.0, sun.rise)
    val duskArc = arc(sun, sun.set, 1440.0)
}

/** Where the moon is drawn: position, angle from the sun (0 to 180), opacity and its two rotations. */
internal data class MoonPose(val x: Float, val y: Float, val e: Float, val o: Float, val face: Float, val tilt: Float) {
    fun towards(goal: MoonPose, k: Float) = MoonPose(
        x + (goal.x - x) * k,
        y + (goal.y - y) * k,
        e + (goal.e - e) * k,
        o + (goal.o - o) * k,
        nearest(face, goal.face, k),
        nearest(tilt, goal.tilt, k),
    )

    private fun nearest(a: Float, b: Float, k: Float) = a + ((b - a + 540f).mod(360f) - 180f) * k
}

internal fun litShare(elongation: Float): Float = ((1 - cos(elongation * PI / 180)) / 2).toFloat()

/** Everything the layers draw at one moment. */
internal class SkyFrame(
    val day: SkyDay,
    val minute: Double,
    /** The minute right now in the place, or NaN when another day is shown. */
    val nowMinute: Double,
    val moon: MoonPose,
    goal: MoonPose,
    /** The lit percentage of the moon where it is heading. */
    val moonPercent: Int,
) {
    private val colors = Sky.colors(day.sun, minute)
    val top = colors.top
    val low = colors.low
    val land = colors.land
    val night = colors.stars

    val isDay = minute >= day.sun.rise && minute <= day.sun.set
    val sunX = xAt(minute)
    val sunY = yAt(day.sun, minute)
    val hasGhost = !nowMinute.isNaN() && abs(nowMinute - minute) > 6

    val goalX = goal.x
    val goalY = goal.y
    val moonSeen = goal.y < 246 && goal.o > 0.3f
    val moonTappable = goal.y < 262 && goal.o > 0.3f
    val moonOn = moon.o > 0.02f && moon.y < 345
    val moonLit = litShare(moon.e)
    val stars = night * (1 - 0.45f * moonLit * (if (moonSeen) 1 else 0))
}

/** The real moon: across for its hour angle on the sun's own scale, up for its height. */
internal fun moonPose(day: SkyDay, minute: Double, night: Float): Pair<MoonPose, Int> {
    val moon = Astronomy.moon(day.serial, minute, day.place)
    val up = sin(moon.altitude * PI / 180)
    val gap = min(moon.elongation, 360 - moon.elongation).toFloat()
    val visible = max(night, if (gap > 50) 0.85f else 0f) * (if (moon.lit < 0.012) 0 else 1)
    val y = if (up > 0) 292 - 165 * up.pow(0.7) else 292 - moon.altitude * 5
    return MoonPose(
        xAt(day.sun.noon + moon.hourAngle * 4),
        y.toFloat(),
        gap,
        visible,
        moon.face.toFloat(),
        moon.tilt.toFloat(),
    ) to (moon.lit * 100).roundToInt()
}
