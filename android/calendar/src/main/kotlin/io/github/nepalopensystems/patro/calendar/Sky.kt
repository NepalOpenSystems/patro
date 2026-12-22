package io.github.nepalopensystems.patro.calendar

import kotlin.math.floor

/** Colours are 0xFFRRGGBB; [stars] is how visible the stars are, 0 to 1. */
public data class SkyColors(val top: Int, val low: Int, val land: Int, val stars: Float)

private const val OPAQUE = 0xFF000000.toInt()

private class Key(val minute: Int, top: Int, low: Int, land: Int) {
    val top = OPAQUE or top
    val low = OPAQUE or low
    val land = OPAQUE or land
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

public object Sky {
    public fun colors(sun: SunDay, minute: Double): SkyColors {
        val morning = minute < sun.noon
        val keys = if (morning) DAWN else DUSK
        val x = (if (morning) minute - sun.rise else sun.set - minute)
            .coerceIn(keys.first().minute.toDouble(), keys.last().minute.toDouble())
        var i = 0
        while (i < keys.size - 2 && x > keys[i + 1].minute) i++
        val from = keys[i]
        val to = keys[i + 1]
        val t = (x - from.minute) / (to.minute - from.minute)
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
