package io.github.nepalopensystems.patro.sky

import androidx.compose.ui.graphics.Path
import io.github.nepalopensystems.patro.calendar.Astronomy
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.calendar.Skyline
import io.github.nepalopensystems.patro.calendar.SunDay
import io.github.nepalopensystems.patro.theme.PatroTheme
import io.github.nepalopensystems.patro.theme.Scenery
import io.github.nepalopensystems.patro.theme.Themes
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

// Design coordinates: 390 wide, the horizon at [HORIZON], the composable's bottom at [BOTTOM].
internal const val WIDTH = 390f
internal const val BOTTOM = 430f
internal const val HORIZON = 322f
internal const val MOON_RADIUS = 21f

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
    val theme: PatroTheme = Themes.Himal,
) {
    private val colors = Sky.colors(day.sun, minute, theme.sky)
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

    /** No star shows this close to the moon, not even through its unlit part. */
    val moonGap = if (moon.o > 0.3f) 24f else 0f
    val stars = night * (1 - 0.45f * moonLit * (if (moonSeen) 1 else 0))
}

/** The top of the Kathmandu mountains, as x and y pairs. SkyLand draws the same line. */
private val Ridge = floatArrayOf(
    -400f, 300f, -360f, 286f, -314f, 264f, -276f, 288f, -232f, 270f, -180f, 240f, -140f, 272f, -102f, 258f, -60f, 278f,
    -24f, 268f, 0f, 254f, 30f, 226f, 44f, 232f, 56f, 218f, 76f, 248f, 102f, 258f, 136f, 224f, 160f, 202f, 172f, 211f,
    182f, 204f, 208f, 242f, 238f, 250f, 272f, 224f, 300f, 204f, 330f, 236f, 356f, 244f, 388f, 220f, 428f, 246f, 478f,
    226f, 526f, 250f, 586f, 224f, 646f, 254f, 726f, 240f,
)

private fun ridgeAt(x: Float): Float {
    val next = (0 until Ridge.size step 2).firstOrNull { Ridge[it] > x } ?: return 300f
    if (next == 0) return 300f
    val k = (x - Ridge[next - 2]) / (Ridge[next] - Ridge[next - 2])
    return Ridge[next - 1] + (Ridge[next + 1] - Ridge[next - 1]) * k
}

private fun hasMountains(skyline: Skyline, scenery: Scenery) = skyline == Skyline.KATHMANDU && scenery == Scenery.PLACE

/** 1 for a moon in the open sky, falling to 0 as it comes down to the hills, so that they never cut through it. */
internal fun moonClearance(x: Float, y: Float, skyline: Skyline, scenery: Scenery = Scenery.PLACE): Float {
    val mountains = hasMountains(skyline, scenery)
    var room = 99f
    for (d in -20..20 step 4) {
        val edge = y + sqrt((MOON_RADIUS * MOON_RADIUS - d * d))
        room = min(room, (if (mountains) ridgeAt(x + d) else scenery.moonFloor) - edge)
    }
    val k = ((if (mountains) room + 16 else room) / 14).coerceIn(0f, 1f)
    return k * k * (3 - 2 * k)
}

/** The real moon: across for its hour angle on the sun's own scale, up for its height. */
internal fun moonPose(
    day: SkyDay,
    minute: Double,
    night: Float,
    scenery: Scenery = Scenery.PLACE,
): Pair<MoonPose, Int> {
    val moon = Astronomy.moon(day.serial, minute, day.place)
    val up = sin(moon.altitude * PI / 180)
    val gap = min(moon.elongation, 360 - moon.elongation).toFloat()
    val visible = max(night, if (gap > 50) 0.85f else 0f) * (if (moon.lit < 0.012) 0 else 1)
    val base = if (hasMountains(day.place.skyline, scenery)) 268 else 288
    val x = xAt(day.sun.noon + moon.hourAngle * 4)
    val y = (if (up > 0) base - (base - 127) * up.pow(0.7) else base - moon.altitude * 5).toFloat()
    return MoonPose(
        x,
        y,
        gap,
        visible * moonClearance(x, y, day.place.skyline, scenery),
        moon.face.toFloat(),
        moon.tilt.toFloat(),
    ) to (moon.lit * 100).roundToInt()
}
