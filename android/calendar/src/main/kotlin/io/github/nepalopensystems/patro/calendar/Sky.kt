package io.github.nepalopensystems.patro.calendar

import kotlin.math.floor

/** Colours are 0xFFRRGGBB; [stars] is how visible the stars are, 0 to 1. */
public data class SkyColors(val top: Int, val low: Int, val land: Int, val stars: Float)

private const val OPAQUE = 0xFF000000.toInt()

private class Key(val minute: Int, top: Int, low: Int, land: Int) {
    val tone = SkyTones.Moment(top, low, land)
}

// Minutes from sunrise (first half of the day) or to sunset (second half).
private val DAWN = arrayOf(
    Key(-95, 0x0A1436, 0x1C2C5E, 0x101B40),
    Key(-35, 0x1B2C66, 0x8E6A8C, 0x1A2450),
    Key(4, 0x22559A, 0xFFC08A, 0x1F3562),
    Key(70, 0x1A65AE, 0xBFE0F0, 0x1F4A72),
    Key(200, 0x1762B0, 0xA9D8F2, 0x1D4F78),
)
private val DUSK = arrayOf(
    Key(-95, 0x0A1436, 0x1C2C5E, 0x101B40),
    Key(-35, 0x1D2558, 0xA05C7C, 0x191F48),
    Key(4, 0x2A4488, 0xFF9C66, 0x22305E),
    Key(70, 0x1D5CA4, 0xFFDDA6, 0x24476C),
    Key(200, 0x1762B0, 0xA9D8F2, 0x1D4F78),
)

/** A theme's own sky at each of [Sky]'s five moments: night, first light, sunrise, morning, day. */
public class SkyTones(moments: List<Moment>) {
    public class Moment(public val top: Int, public val low: Int, public val land: Int)

    internal val moments = moments.toTypedArray()

    /** The sky at its brightest. */
    public val day: Moment get() = moments.last()

    init {
        require(moments.size == DAWN.size) { "A sky has ${DAWN.size} moments" }
    }
}

public object Sky {
    /** The sky's colours at a minute of the day. A theme passes its own [tones]. */
    public fun colors(sun: SunDay, minute: Double, tones: SkyTones? = null): SkyColors {
        val morning = minute < sun.noon
        val keys = if (morning) DAWN else DUSK
        val x = (if (morning) minute - sun.rise else sun.set - minute)
            .coerceIn(keys.first().minute.toDouble(), keys.last().minute.toDouble())
        var i = 0
        while (i < keys.size - 2 && x > keys[i + 1].minute) i++
        val t = (x - keys[i].minute) / (keys[i + 1].minute - keys[i].minute)
        val from = tones?.moments?.get(i) ?: keys[i].tone
        val to = tones?.moments?.get(i + 1) ?: keys[i + 1].tone
        return SkyColors(
            top = mix(from.top, to.top, t),
            low = mix(from.low, to.low, t),
            land = mix(from.land, to.land, t),
            stars = ((-20 - x) / 60).coerceIn(0.0, 1.0).toFloat(),
        )
    }

    /** Blends two colours channel by channel; [t] is 0 for [a] and 1 for [b]. The result is opaque. */
    public fun mix(a: Int, b: Int, t: Double): Int =
        OPAQUE or (channel(a, b, t, 16) shl 16) or (channel(a, b, t, 8) shl 8) or channel(a, b, t, 0)

    private fun channel(a: Int, b: Int, t: Double, shift: Int): Int {
        val x = (a shr shift) and 0xFF
        val y = (b shr shift) and 0xFF
        return floor(x + (y - x) * t + 0.5).toInt().coerceIn(0, 255)
    }
}
