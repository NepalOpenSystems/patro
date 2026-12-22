package io.github.nepalopensystems.patro.world

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import io.github.nepalopensystems.patro.calendar.Astronomy
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.ui.setMoon
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Width of a strip, which is also the width of one day of sky. */
internal const val STRIP_WIDTH = 342f
internal const val STRIP_HEIGHT = 62f

internal fun tileX(minute: Double): Float = (minute / 1440 * STRIP_WIDTH).toFloat()

private class Star(val minute: Double, val y: Float)

/** The same scatter on every day, from a fixed seed. */
private val stars: List<Star> = run {
    var seed = 5L
    fun random(): Double {
        seed = seed * 16807 % 2147483647
        return seed / 2147483647.0
    }
    List(66) { Star((it + random()) * 1440 / 66, (4 + random() * 34).toFloat()) }
}

/**
 * One local day of sky at one place: everything that stays put while the time is dragged, laid out as a tile that is
 * [STRIP_WIDTH] wide. Dragging only slides the tile, moves the sun and recolours the land.
 */
internal class SkyDay(place: Place, serial: Int) {
    private val sun = Astronomy.sun(serial, place)
    private val horizon = cos((sun.rise - sun.noon) / 720 * PI)

    val rise = sun.rise
    val set = sun.set
    val riseX = tileX(sun.rise)
    val setX = tileX(sun.set)
    val cloudX = tileX(sun.noon - 150)
    val smallCloudX = tileX(sun.noon + 130)

    val sky: Brush = Brush.horizontalGradient(
        colorStops = Array(49) { it / 48f to Color(Sky.mix(NIGHT, DAY, light(it * 30.0))) },
        startX = 0f,
        endX = STRIP_WIDTH,
        tileMode = TileMode.Repeated,
    )

    /** Three groups, so that they can twinkle apart. */
    val starPaths: List<Path> = List(3) { Path() }.also { paths ->
        stars.forEachIndexed { i, star ->
            if (light(star.minute) < 0.12) {
                paths[i % 3].moveTo(tileX(star.minute), star.y)
                paths[i % 3].relativeLineTo(0.01f, 0f)
            }
        }
    }

    val arc: Path = Path().apply {
        for (i in 0..30) {
            val minute = sun.rise + (sun.set - sun.rise) * i / 30
            if (i == 0) moveTo(tileX(minute), height(minute)) else lineTo(tileX(minute), height(minute))
        }
    }

    private val moonMinute = Astronomy.bestMoonMinute(serial, place)
    val hasMoon = moonMinute != null
    val moonX: Float
    val moonY: Float
    val moonFace: Float
    val moonShape = Path()
    val moonHalo: Float

    init {
        val moon = moonMinute?.let { Astronomy.moon(serial, it, place) }
        moonX = moonMinute?.let(::tileX) ?: 0f
        moonY = moon?.let { (30 - 14 * sin(max(0.0, it.altitude) * PI / 180)).toFloat() } ?: 0f
        moonFace = moon?.face?.toFloat() ?: 0f
        moonHalo = moon?.let { (0.14 * it.lit * it.lit).toFloat() } ?: 0f
        if (moon != null) {
            moonShape.setMoon(min(moon.elongation, 360 - moon.elongation).coerceIn(0.5, 179.9), 7.5f)
        }
    }

    /** How light the sky is at a local minute, 0 at night to 1 by day. */
    fun light(minute: Double): Double {
        val fromNoon = abs((minute - sun.noon + 720).mod(1440.0) - 720)
        val x = (((sun.set - sun.rise) / 2 - fromNoon) / 330 + 0.5).coerceIn(0.0, 1.0)
        return x * x * (3 - 2 * x)
    }

    /** Where the sun rides in the strip at a local minute. */
    fun height(minute: Double): Float {
        val k = cos((minute - sun.noon) / 720 * PI) - horizon
        return (if (k > 0) 45 - 30 * (k / (1 - horizon)).pow(0.8) else 45 + 9 * (-k / (1 + horizon)).pow(0.6)).toFloat()
    }

    private companion object {
        const val NIGHT = 0xFF24386F.toInt()
        const val DAY = 0xFF7DBBEF.toInt()
    }
}

/** The last few days asked for, so dragging back and forth over midnight computes nothing twice. */
internal class SkyDays(private val place: Place) {
    private val days = object : LinkedHashMap<Int, SkyDay>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, SkyDay>): Boolean = size > 6
    }

    operator fun get(serial: Int): SkyDay = days.getOrPut(serial) { SkyDay(place, serial) }
}
