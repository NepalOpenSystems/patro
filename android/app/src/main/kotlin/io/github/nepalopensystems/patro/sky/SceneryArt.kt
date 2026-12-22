package io.github.nepalopensystems.patro.sky

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.theme.Scenery
import io.github.nepalopensystems.patro.ui.svgPath
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** One shape of a scene. Its colour follows the time of day. */
internal class SceneryLayer(
    private val path: Path,
    private val alpha: (SkyFrame) -> Float,
    private val color: (SkyFrame) -> Int,
) {
    fun DrawScope.draw(frame: SkyFrame) = drawPath(path, Color(color(frame)), alpha(frame))
}

/** What is drawn [back] behind the ground and in [front] of it. */
internal class SceneryArt(val back: List<SceneryLayer>, val front: List<SceneryLayer>) {
    companion object {
        private val made = HashMap<Scenery, SceneryArt>()

        /** Null for the scenes that SkyLand draws. Each scene is made once, after design/Sky.dc.html. */
        @Synchronized
        fun of(scenery: Scenery): SceneryArt? = when (scenery) {
            Scenery.PLACE, Scenery.HILLS -> null
            Scenery.RHODODENDRON -> made.getOrPut(scenery) { rhododendrons() }
            Scenery.LAKE -> made.getOrPut(scenery) { lake() }
            Scenery.MARIGOLD -> made.getOrPut(scenery) { marigolds() }
            Scenery.DHAKA -> made.getOrPut(scenery) { dhaka() }
        }
    }
}

/** Collects shapes under a name. The numbers from [next] are the same every time, so a scene never changes. */
private class Shapes {
    private val paths = HashMap<String, Path>()
    private var seed = 17L

    fun next(): Double {
        seed = seed * 16807 % 2147483647
        return seed / 2147483647.0
    }

    operator fun get(name: String): Path = paths.getOrPut(name) { Path() }

    fun dot(name: String, x: Double, y: Double, radius: Double) =
        this[name].addOval(Rect(Offset(x.toFloat(), y.toFloat()), radius.toFloat()))

    fun box(name: String, x: Double, y: Double, width: Double, height: Double) =
        this[name].addRect(Rect(x.toFloat(), y.toFloat(), (x + width).toFloat(), (y + height).toFloat()))

    fun svg(name: String, data: String, dx: Double = 0.0) = this[name].addPath(svgPath(data), Offset(dx.toFloat(), 0f))

    /** A line of soft hills across the widest window. */
    fun hills(name: String, base: Double, height: Double, width: Double, phase: Double) {
        val path = this[name]
        path.moveTo(-400f, 324f)
        for (x in -400..790 step 10) {
            val wave = sin(x / width + phase) + 0.5 * sin(x / width * 2.3 + phase * 3)
            path.lineTo(x.toFloat(), (base - height * wave).toFloat())
        }
        path.lineTo(790f, 324f)
        path.close()
    }

    fun layer(name: String, alpha: Float = 1f, color: (SkyFrame) -> Int) = SceneryLayer(this[name], { alpha }, color)
}

/** The scene repeats to fill wide windows. */
private val Tiles = doubleArrayOf(-390.0, 0.0, 390.0)

/** A colour that sinks into the land, more so at night. */
private fun lit(rgb: Int, shade: Double = 0.1): (SkyFrame) -> Int = { Sky.mix(rgb, it.land, shade + 0.5 * it.night) }

/** Between the land and the horizon: 0 is the land. */
private fun haze(frame: SkyFrame, k: Double) = Sky.mix(frame.land, frame.low, k)

private fun snow(frame: SkyFrame) = Sky.mix(frame.low, if (frame.night > 0.5f) 0x8C97C4 else 0xFFFFFF, 0.55)

private fun rhododendrons(): SceneryArt = with(Shapes()) {
    for (dx in Tiles) {
        svg(
            "snow",
            "M-10 324V292l30-16 22 10 34-30 26 22 18-8 40 26 44-10 38-20 24 10 30-28 34 24 22-10 48 32V324z",
            dx,
        )
    }
    hills("far", 296.0, 8.0, 62.0, 1.0)
    hills("mid", 308.0, 7.0, 48.0, 2.4)
    fun flower(x: Double, y: Double, radius: Double, n: Int) {
        for (i in 0 until 6) {
            val a = i * 1.047 + n
            dot("petal${n % 3}", x + cos(a) * radius * 0.62, y + sin(a) * radius * 0.62, radius * 0.5)
        }
        dot("petal${(n + 1) % 3}", x, y, radius * 0.42)
    }
    for (dx in Tiles) {
        for ((edge, side) in listOf(-6.0 to 1, 396.0 to -1)) {
            for (i in 0 until 9) {
                val y = 318 - (9 - i) * 5.2 * (0.8 + next() * 0.3)
                dot("leaf", dx + edge + side * i * 11, y, 17.0 - i)
            }
            box("leaf", if (side > 0) dx - 10 else dx + 300, 312.0, 100.0, 14.0)
            for (i in 0 until 17) {
                val u = next().pow(1.25) * 92
                flower(dx + edge + side * u, 321 - next() * (60 - u * 0.5), 9.5 - u * 0.045, i)
            }
        }
    }
    for (i in 0 until 30) dot("leaf", -400 + i * 41 + next() * 20, 322.0, 5 + next() * 5)
    SceneryArt(
        back = listOf(
            layer("snow", color = ::snow),
            layer("far") { Sky.mix(haze(it, 0.55), 0x5E9A7A, 0.3) },
            layer("mid") { Sky.mix(haze(it, 0.28), 0x2F7A5A, 0.4) },
        ),
        front = listOf(
            layer("leaf", color = lit(0x174A38)),
            layer("petal0", color = lit(0xE0315F)),
            layer("petal1", color = lit(0xF2688C)),
            layer("petal2", color = lit(0xFFA9BC)),
        ),
    )
}

private fun lake(): SceneryArt = with(Shapes()) {
    hills("far", 290.0, 9.0, 70.0, 0.6)
    for (dx in Tiles) {
        svg(
            "snow",
            "M190 324L224 290 238 296 262 262 271 265 289 231 297 246 306 227 318 250 327 253 352 292 368 288 402 324z",
            dx,
        )
        svg("shade", "M306 227L318 250 327 253 352 292 368 288 402 324H338L322 297 329 282 311 262z", dx)
        svg("mirror", "M196 322l109 58 95-58z", dx)
    }
    hills("mid", 311.0, 6.0, 56.0, 2.0)
    for (i in 0 until 46) {
        val x = -400 + next() * 1190
        val y = 330 + next() * 90
        box("ripple", x, y, 10 + next() * 34, 2.0)
    }
    svg("hull", "M14 331c14 6 58 6 74-1-4 12-14 16-22 16H36c-10 0-18-5-22-15z")
    svg("trim", "M14 331c14 6 58 6 74-1l-1 4c-16 6-58 6-71 1z")
    svg("man", "M46 333c-1-9 2-15 8-15s8 6 8 15z")
    dot("face", 54.0, 312.0, 5.0)
    svg("hat", "M46 310c2-8 14-8 16 0z")
    svg("oar", "M62 320l22 26-2 1.500-22-26z")
    SceneryArt(
        back = listOf(
            layer("far") { haze(it, 0.55) },
            layer("snow", color = ::snow),
            layer("shade", 0.6f) { Sky.mix(it.low, it.top, 0.42) },
            layer("mid") { haze(it, 0.28) },
        ),
        front = listOf(
            layer("mirror", 0.16f, ::snow),
            layer("ripple", 0.2f) { WHITE },
            layer("oar", color = lit(0x5B3418)),
            layer("man", color = lit(0xF4F1E6)),
            layer("face", color = lit(0xB9794F)),
            layer("hat", color = lit(0xC4203A)),
            layer("hull", color = lit(0xC9702B)),
            layer("trim", color = lit(0xFFC857)),
        ),
    )
}

private fun marigolds(): SceneryArt = with(Shapes()) {
    hills("far", 292.0, 9.0, 66.0, 0.4)
    hills("mid", 308.0, 7.0, 50.0, 2.0)
    fun marigold(x: Double, y: Double, radius: Double, n: Int) {
        for (ring in 0 until 3) {
            val r = radius * (1 - ring * 0.3)
            val petals = 11 - ring * 3
            val name = "marigold${(ring + n) % 3}"
            for (i in 0 until petals) {
                val a = i * 6.283 / petals + ring
                dot(name, x + cos(a) * r * 0.72, y + sin(a) * r * 0.72, r * 0.3)
            }
            dot(name, x, y, r * 0.72)
        }
    }
    for (dx in Tiles) {
        // A house with a garland, and flowers on the other side.
        box("wall", dx + 14, 288.0, 62.0, 36.0)
        svg("roof", "M4 290l14-20h54l14 20z", dx)
        box("beam", dx + 14, 290.0, 62.0, 3.0)
        for (x in listOf(22, 41, 60)) box("window", dx + x, 299.0, 9.0, 12.0)
        for (j in 0 until 3) {
            for (i in 0..6) {
                dot("marigold${i % 2}", dx + 14 + j * 20.7 + i * 3.45, 293 + sin(i / 6.0 * PI) * 5, 2.1)
            }
        }
        for (i in 0 until 11) dot("leaf", dx + 306 + i * 9.5, 320 - sin(i / 10.0 * 3) * 12, 9.0)
        marigold(dx + 318, 306.0, 12.0, 0)
        marigold(dx + 343, 292.0, 15.0, 1)
        marigold(dx + 370, 302.0, 14.0, 2)
        marigold(dx + 331, 317.0, 10.0, 1)
        marigold(dx + 356, 316.0, 11.0, 0)
        marigold(dx + 386, 317.0, 11.0, 1)
    }
    for (x in -386 until 790 step 44) {
        if (x.mod(390) in 87..291) continue
        svg("clay", "M-8 338h16c-1 6-4 8-8 8s-7-2-8-8z", x.toDouble())
        dot("halo", x.toDouble(), 331.0, 10.0)
        svg("flame", "M0 324c4 5 4 8 3 10a3.300 3.300 0 0 1-6 0c-1-2-1-5 3-10z", x.toDouble())
    }
    SceneryArt(
        back = listOf(layer("far") { haze(it, 0.55) }, layer("mid") { haze(it, 0.28) }),
        front = listOf(
            layer("wall", color = lit(0xC4532A)),
            layer("roof", color = lit(0x4A1D12)),
            layer("beam", color = lit(0x7A2E16)),
            layer("window") { Sky.mix(0xFFE08A, 0xFFD25E, it.night.toDouble()) },
            layer("leaf", color = lit(0x3E5A24)),
            layer("marigold0", color = lit(0xF58A07, 0.0)),
            layer("marigold1", color = lit(0xFFC21A, 0.0)),
            layer("marigold2", color = lit(0xE2620A, 0.0)),
            SceneryLayer(this["halo"], { 0.14f + 0.2f * it.night }) { GOLD },
            layer("clay", color = lit(0xD9763C)),
            layer("flame") { 0xFFFFE27A.toInt() },
        ),
    )
}

/** Hills woven from the squares of Dhaka cloth. */
private fun dhaka(): SceneryArt = with(Shapes()) {
    val cell = 6.5
    fun height(x: Double): Double {
        val u = x.mod(390.0)
        fun peak(middle: Int, width: Int, height: Int) = max(0.0, height * (1 - abs(u - middle) / width))
        return maxOf(3.0, peak(38, 74, 10), peak(338, 88, 12), maxOf(peak(196, 90, 5), peak(428, 74, 10)))
    }
    for (i in -62 until 122) {
        val x = i * cell
        val squares = height(x).roundToInt()
        val behind = (3 + 3 * sin(x / 47) + 2 * sin(x / 19 + 1)).roundToInt() + 4
        box("back", x, HORIZON - behind * cell, cell + 0.2, behind * cell + 2)
        for (j in 0 until squares) {
            val a = abs(i.mod(10) - 5) + abs(j % 10 - 4)
            val name = when {
                j == squares - 1 -> "edge"
                a == 0 || a == 5 -> "yellow"
                a == 1 || a == 4 -> "red"
                a == 3 -> "white"
                else -> "purple"
            }
            box(name, x, HORIZON - (j + 1) * cell, cell + 0.2, cell + 0.2)
        }
        box(if (i % 2 != 0) "yellow" else "red", x, 324.0, cell, 3.0)
    }
    SceneryArt(
        back = listOf(layer("back", 0.75f) { haze(it, 0.5) }),
        front = listOf(
            layer("purple", color = lit(0x7A3FB0)),
            layer("yellow", color = lit(0xFFC542)),
            layer("red", color = lit(0xE4405A)),
            layer("white", color = lit(0xFFFFFF)),
            layer("edge", color = lit(0x2A1458)),
        ),
    )
}
