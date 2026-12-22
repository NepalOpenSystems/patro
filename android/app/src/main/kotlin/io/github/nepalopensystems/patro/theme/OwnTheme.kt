package io.github.nepalopensystems.patro.theme

import androidx.compose.runtime.Immutable
import io.github.nepalopensystems.patro.calendar.SkyTones
import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** A theme someone made: a name, a colour and a picture. Every colour is worked out from the one [hue]. */
@Immutable
@Serializable
data class OwnTheme(
    val id: String,
    val name: String,
    /** 0 to 359. */
    val hue: Int,
    /** Whether the skyline of the place stands in it too. */
    val skyline: Boolean = true,
    /** Names the picture's file. A new picture gets a new version. */
    val picture: String? = null,
    val x: Float = 195f,
    val y: Float = 232f,
    val width: Float = 160f,
    val inFront: Boolean = true,
    val softEdges: Boolean = false,
    /** The account it belongs to. Null while it is only on this device. */
    val owner: String? = null,
) {
    val placement: Placement get() = Placement(x, y, width, inFront, softEdges)
}

/** [picture] is null while the file is being read. */
fun OwnTheme.toTheme(picture: ThemePicture?): PatroTheme {
    val palette = palette(hue)
    return PatroTheme(
        id, name, name, "तपाईंले बनाएको", "Made by you",
        light = palette.light.colors(isDark = false),
        dark = palette.dark.colors(isDark = true),
        sky = palette.sky,
        scenery = if (skyline) Scenery.PLACE else Scenery.HILLS,
        picture = picture,
    )
}

internal class Palette(val light: Tones, val dark: Tones, val sky: SkyTones)

private const val SATURATION = 0.6

private val palettes = HashMap<Int, Palette>()

/** The whole palette for one colour, after P.make in the design's patro.js. */
@Synchronized
internal fun palette(hue: Int): Palette = palettes.getOrPut(hue.mod(360)) { makePalette(hue.mod(360).toDouble()) }

private fun makePalette(h: Double): Palette {
    val s = SATURATION
    return Palette(
        light = Tones(
            accent = readable(h, 0.72, 0.45, 5.4),
            background = 0xFFFFFF,
            bar = hsl(h, s * 0.8, 0.96),
            selected = hsl(h, s * 0.8, 0.9),
            ink = hsl(h, s * 0.75, 0.13),
        ),
        dark = Tones(
            accent = readable(h, s, 0.52, 4.6),
            background = hsl(h, s * 0.65, 0.12),
            bar = hsl(h, s * 0.6, 0.18),
            selected = hsl(h, s * 0.6, 0.27),
            ink = hsl(h, s * 0.6, 0.96),
        ),
        sky = SkyTones(
            listOf(
                SkyTones.Moment(hsl(h, s * 0.8, 0.11), hsl(h, s * 0.7, 0.27), hsl(h, s * 0.75, 0.12)),
                SkyTones.Moment(hsl(h, s * 0.75, 0.22), hsl(h + 18, s * 0.5, 0.52), hsl(h, s * 0.7, 0.16)),
                SkyTones.Moment(readable(h, s * 0.85, 0.36, 6.5), hsl(28.0, 0.95, 0.8), hsl(h, s * 0.7, 0.21)),
                SkyTones.Moment(readable(h, s, 0.4, 6.0), hsl(h, s * 0.9, 0.85), hsl(h, s * 0.75, 0.24)),
                SkyTones.Moment(readable(h, s, 0.4, 6.4), hsl(h, s * 0.9, 0.78), hsl(h, s * 0.75, 0.21)),
            ),
        ),
    )
}

/** The lightest tone of a colour, from [lightness] down, on which white text has at least this [contrast]. */
private fun readable(hue: Double, saturation: Double, lightness: Double, contrast: Double): Int {
    var l = lightness
    var color = hsl(hue, saturation, l)
    while (l > 0.05 && whiteContrast(color) < contrast) {
        l -= 0.01
        color = hsl(hue, saturation, l)
    }
    return color
}

internal fun whiteContrast(rgb: Int): Double {
    fun light(shift: Int): Double {
        val x = ((rgb shr shift) and 0xFF) / 255.0
        return if (x <= 0.04045) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4)
    }
    return 1.05 / (0.2126 * light(16) + 0.7152 * light(8) + 0.0722 * light(0) + 0.05)
}

internal fun hsl(hue: Double, saturation: Double, lightness: Double): Int {
    val h = hue.mod(360.0)
    val a = saturation * min(lightness, 1 - lightness)
    fun channel(n: Int): Int {
        val k = (n + h / 30) % 12
        return (255 * (lightness - a * max(-1.0, minOf(k - 3, 9 - k, 1.0)))).roundToInt()
    }
    return (channel(0) shl 16) or (channel(8) shl 8) or channel(4)
}
