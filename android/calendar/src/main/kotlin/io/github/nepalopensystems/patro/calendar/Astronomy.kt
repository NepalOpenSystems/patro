package io.github.nepalopensystems.patro.calendar

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor

/** Minutes [start] and [end] are Nepal time, relative to the midnight of the day asked about. */
public data class Tithi(val index: Int, val elongation: Double, val startMinute: Double, val endMinute: Double)

/** Angles in degrees; [noon], [rise] and [set] in minutes after local midnight. */
public data class SunDay(
    val latitude: Double,
    val declination: Double,
    val noon: Double,
    val rise: Double,
    val set: Double,
)

/** Angles in degrees; [lit] is the lit share, 0 to 1. */
public data class MoonPosition(
    val altitude: Double,
    val hourAngle: Double,
    val elongation: Double,
    val lit: Double,
    val tilt: Double,
    val face: Double,
)

/** Null when the moon does not rise or set that day. */
public data class MoonTimes(val rise: Double?, val set: Double?)

/** Nepal time is UTC+5:45. */
private const val NEPAL_OFFSET = 345
private const val RAD = PI / 180

private fun sind(degrees: Double): Double = kotlin.math.sin(degrees * RAD)
private fun cosd(degrees: Double): Double = kotlin.math.cos(degrees * RAD)
private fun tand(degrees: Double): Double = kotlin.math.tan(degrees * RAD)
private fun mod(x: Double, n: Double): Double = ((x % n) + n) % n

/** Julian centuries from J2000 for a civil date and minute in Nepal time. */
private fun centuries(serial: Int, minute: Double): Double =
    (serial + (minute - NEPAL_OFFSET) / 1440 + 2440587.5 + 69.0 / 86400 - 2451545) / 36525

private fun sunLongitude(t: Double): Double {
    val m = 357.52911 + 35999.05029 * t
    return 280.46646 + 36000.76983 * t + (1.914602 - 0.004817 * t) * sind(m) + 0.019993 * sind(2 * m) +
        0.000289 * sind(3 * m) - 0.00569
}

private fun moonLongitude(t: Double): Double {
    val l = 218.3164477 + 481267.88123421 * t
    val d = 297.8501921 + 445267.1114034 * t
    val s = 357.5291092 + 35999.0502909 * t
    val m = 134.9633964 + 477198.8675055 * t
    val f = 93.272095 + 483202.0175233 * t
    return l + 6.288774 * sind(m) + 1.274027 * sind(2 * d - m) + 0.658314 * sind(2 * d) + 0.213618 * sind(2 * m) -
        0.185116 * sind(s) - 0.114332 * sind(2 * f) + 0.058793 * sind(2 * d - 2 * m) +
        0.057066 * sind(2 * d - s - m) + 0.053322 * sind(2 * d + m) + 0.045758 * sind(2 * d - s) -
        0.040923 * sind(s - m) - 0.03472 * sind(d) - 0.030383 * sind(s + m) + 0.015327 * sind(2 * d - 2 * f) -
        0.012528 * sind(m + 2 * f) + 0.01098 * sind(m - 2 * f) + 0.010675 * sind(4 * d - m) +
        0.010034 * sind(3 * m) + 0.008548 * sind(4 * d - 2 * m) - 0.007888 * sind(2 * d + s - m) -
        0.006766 * sind(2 * d + s) - 0.005163 * sind(d - m)
}

/** Moon's ecliptic longitude ahead of the sun's, 0 to 360. */
private fun elongation(serial: Int, minute: Double): Double {
    val t = centuries(serial, minute)
    return mod(moonLongitude(t) - sunLongitude(t), 360.0)
}

public object Astronomy {
    private const val BISECTIONS = 24
    private const val TITHI_SPAN = 1700.0

    public fun sun(serial: Int, place: Place = Places.Kathmandu): SunDay {
        val offset = if (place == Places.Kathmandu) {
            NEPAL_OFFSET
        } else {
            val midnight = serial * 1440.0
            place.offsetMinutes(midnight + 720 - place.offsetMinutes(midnight))
        }
        val t = centuries(serial, (720 + NEPAL_OFFSET - offset).toDouble())
        val longitude = sunLongitude(t)
        val obliquity = 23.4373
        val declination = asin(sind(obliquity) * sind(longitude)) / RAD
        val rightAscension = atan2(cosd(obliquity) * sind(longitude), cosd(longitude)) / RAD
        val meanLongitude = 280.46646 + 36000.76983 * t
        val equationOfTime = mod(meanLongitude - 0.0057 - rightAscension + 180, 360.0) - 180
        val noon = 720 + offset - 4 * place.longitude - 4 * equationOfTime
        val cosHour = (sind(-0.833) - sind(place.latitude) * sind(declination)) /
            (cosd(place.latitude) * cosd(declination))
        val hour = kotlin.math.acos(cosHour.coerceIn(-1.0, 1.0)) / RAD
        return SunDay(place.latitude, declination, noon, noon - 4 * hour, noon + 4 * hour)
    }

    /** The sun's height in degrees at a local minute. */
    public fun altitude(sun: SunDay, minute: Double): Double = asin(
        sind(sun.latitude) * sind(sun.declination) +
            cosd(sun.latitude) * cosd(sun.declination) * cosd((minute - sun.noon) / 4),
    ) / RAD

    public fun tithiAt(serial: Int, minute: Double): Tithi {
        val now = elongation(serial, minute)
        val index = floor(now / 12).toInt()
        val from = (index * 12).toDouble()

        var low = minute
        var high = minute + TITHI_SPAN
        repeat(BISECTIONS) {
            val mid = (low + high) / 2
            if (mod(elongation(serial, mid) - from, 360.0) < 12) low = mid else high = mid
        }
        val end = low

        low = minute - TITHI_SPAN
        high = minute
        repeat(BISECTIONS) {
            val mid = (low + high) / 2
            if (mod(elongation(serial, mid) - from + 180, 360.0) >= 180) high = mid else low = mid
        }
        return Tithi(index, now, high, end)
    }

    /** 0..29 at a minute in Nepal time, without searching for the start and end. */
    public fun tithiIndexAt(serial: Int, minute: Double): Int = floor(elongation(serial, minute) / 12).toInt()

    public fun moon(serial: Int, minute: Double, place: Place): MoonPosition {
        val offset = place.offsetMinutes(serial * 1440.0 + minute - place.offsetMinutes(serial * 1440.0))
        val t = centuries(serial, minute + NEPAL_OFFSET - offset)
        val d = 297.8501921 + 445267.1114034 * t
        val m = 134.9633964 + 477198.8675055 * t
        val f = 93.272095 + 483202.0175233 * t
        val l = moonLongitude(t)
        val obliquity = 23.4393 - 0.013 * t
        val b = 5.128122 * sind(f) + 0.280602 * sind(m + f) + 0.277693 * sind(m - f) + 0.173237 * sind(2 * d - f) +
            0.055413 * sind(2 * d - m + f) + 0.046271 * sind(2 * d - m - f) + 0.032573 * sind(2 * d + f)
        val dec = asin(sind(b) * cosd(obliquity) + cosd(b) * sind(obliquity) * sind(l)) / RAD
        val ra = atan2(sind(l) * cosd(obliquity) - tand(b) * sind(obliquity), cosd(l)) / RAD
        val sunL = sunLongitude(t)
        val sunDec = asin(sind(obliquity) * sind(sunL)) / RAD
        val sunRa = atan2(cosd(obliquity) * sind(sunL), cosd(sunL)) / RAD
        val hourAngle = mod(
            280.46061837 + 360.98564736629 * (serial + (minute - offset) / 1440 + 2440587.5 - 2451545) +
                place.longitude - ra + 180,
            360.0,
        ) - 180
        val lat = place.latitude
        val altitude = asin(sind(lat) * sind(dec) + cosd(lat) * cosd(dec) * cosd(hourAngle)) / RAD
        val elongation = mod(l - sunL, 360.0)
        val tilt = atan2(sind(hourAngle), tand(lat) * cosd(dec) - sind(dec) * cosd(hourAngle)) / RAD
        val limb = atan2(
            cosd(sunDec) * sind(sunRa - ra),
            sind(sunDec) * cosd(dec) - cosd(sunDec) * sind(dec) * cosd(sunRa - ra),
        ) / RAD
        return MoonPosition(
            // Parallax: the moon looks lower from the surface than from the Earth's centre.
            altitude = altitude - 0.95 * cosd(altitude),
            hourAngle = hourAngle,
            elongation = elongation,
            lit = (1 - cosd(elongation)) / 2,
            tilt = tilt,
            face = tilt - limb - 90,
        )
    }

    public fun moonTimes(serial: Int, place: Place): MoonTimes {
        var rise: Double? = null
        var set: Double? = null
        fun height(minute: Double): Double = moon(serial, minute, place).altitude + 0.83

        var below = height(0.0) < 0
        for (m in 10..1440 step 10) {
            val nowBelow = height(m.toDouble()) < 0
            if (below != nowBelow) {
                var low = (m - 10).toDouble()
                var high = m.toDouble()
                repeat(8) {
                    val mid = (low + high) / 2
                    if ((height(mid) < 0) == below) low = mid else high = mid
                }
                if (below) rise = (low + high) / 2 else set = (low + high) / 2
            }
            below = nowBelow
        }
        return MoonTimes(rise, set)
    }

    /**
     * The best minute of the day to see the moon in a dark sky: evening first, then before dawn.
     * Null around the new moon.
     */
    public fun bestMoonMinute(serial: Int, place: Place): Double? {
        val sun = sun(serial, place)
        if (moon(serial, sun.set, place).lit < 0.015) return null
        var best = -1
        var height = 12.0

        var m = ceil(sun.set + 45).toInt()
        while (m < 1440) {
            val altitude = moon(serial, m.toDouble(), place).altitude
            if (altitude > height) {
                height = altitude
                best = m
                if (altitude > 40) break
            }
            m += 10
        }
        if (best < 0) {
            m = floor(sun.rise - 45).toInt()
            while (m > 0) {
                val altitude = moon(serial, m.toDouble(), place).altitude
                if (altitude > height) {
                    height = altitude
                    best = m
                    if (altitude > 40) break
                }
                m -= 10
            }
        }
        if (best < 0) {
            height = 3.0
            m = ceil(sun.set + 25).toInt()
            while (m < sun.set + 60) {
                val altitude = moon(serial, m.toDouble(), place).altitude
                if (altitude > height) {
                    height = altitude
                    best = m
                }
                m += 5
            }
        }
        return if (best < 0) null else best.toDouble()
    }
}
