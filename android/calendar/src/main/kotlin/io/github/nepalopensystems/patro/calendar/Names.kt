package io.github.nepalopensystems.patro.calendar

import kotlin.math.floor

public enum class Language { NEPALI, ENGLISH }

/** A clock reading in parts: the Nepali time of day goes [before], English AM or PM [after]. */
public data class ClockParts(val before: String, val time: String, val after: String)

private val MONTHS_NE = arrayOf(
    "वैशाख", "जेठ", "असार", "साउन", "भदौ", "असोज", "कात्तिक", "मंसिर", "पुस", "माघ", "फागुन", "चैत",
)
private val MONTHS_EN = arrayOf(
    "Baisakh", "Jestha", "Asar", "Shrawan", "Bhadra", "Ashwin",
    "Kartik", "Mangsir", "Poush", "Magh", "Falgun", "Chaitra",
)
private val WEEK_NE = arrayOf("आइतबार", "सोमबार", "मंगलबार", "बुधबार", "बिहीबार", "शुक्रबार", "शनिबार")
private val WEEK_NE_SHORT = arrayOf("आइत", "सोम", "मंगल", "बुध", "बिही", "शुक्र", "शनि")
private val WEEK_EN = arrayOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
private val WEEK_EN_SHORT = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
private val AD_MONTHS = arrayOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)
private val AD_MONTHS_SHORT = Array(AD_MONTHS.size) { AD_MONTHS[it].take(3) }
private val TITHI_NE = arrayOf(
    "प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पञ्चमी", "षष्ठी", "सप्तमी",
    "अष्टमी", "नवमी", "दशमी", "एकादशी", "द्वादशी", "त्रयोदशी", "चतुर्दशी",
)
private val TITHI_EN = arrayOf(
    "Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami", "Shashthi", "Saptami",
    "Ashtami", "Navami", "Dashami", "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi",
)

private const val PURNIMA = 14
private const val AUNSI = 29

/** Month and weekday arguments start at 0 (Baisakh, January, Sunday). */
public object Names {
    public fun month(m: Int, l: Language): String = if (l == Language.NEPALI) MONTHS_NE[m] else MONTHS_EN[m]

    public fun weekday(w: Int, l: Language): String = if (l == Language.NEPALI) WEEK_NE[w] else WEEK_EN[w]

    public fun weekdayShort(w: Int, l: Language): String =
        if (l == Language.NEPALI) WEEK_NE_SHORT[w] else WEEK_EN_SHORT[w]

    public fun adMonth(m: Int): String = AD_MONTHS[m]

    public fun adMonthShort(m: Int): String = AD_MONTHS_SHORT[m]

    public fun tithi(index: Int, l: Language): String {
        val nepali = l == Language.NEPALI
        return when (index) {
            PURNIMA -> if (nepali) "पूर्णिमा" else "Purnima"
            AUNSI -> if (nepali) "औंसी" else "Aunsi"
            else -> if (nepali) TITHI_NE[index % 15] else TITHI_EN[index % 15]
        }
    }

    public fun paksha(index: Int, l: Language): String = if (l == Language.NEPALI) {
        if (index < 15) "शुक्ल पक्ष" else "कृष्ण पक्ष"
    } else {
        if (index < 15) "Shukla, waxing" else "Krishna, waning"
    }

    /** Ekadashi, Purnima and Aunsi. */
    public fun isKeyTithi(index: Int): Boolean = index == 10 || index == 25 || index == PURNIMA || index == AUNSI

    public fun number(n: Int, l: Language): String = if (l == Language.NEPALI) digits(n.toString()) else n.toString()

    /** Replaces 0-9 with Devanagari digits. */
    public fun digits(s: String): String {
        val chars = s.toCharArray()
        for (i in chars.indices) {
            val c = chars[i]
            if (c in '0'..'9') chars[i] = '०' + (c - '0')
        }
        return String(chars)
    }

    public fun clock(minute: Double, l: Language): String {
        val parts = clockParts(minute, l)
        return if (l == Language.NEPALI) "${parts.before} ${parts.time}" else "${parts.time} ${parts.after}"
    }

    public fun clockParts(minute: Double, l: Language): ClockParts {
        val total = Math.floorMod(floor(minute + 0.5).toInt(), 1440)
        val hour = total / 60
        val minutes = total % 60
        val hour12 = if (hour % 12 == 0) 12 else hour % 12
        val time = if (minutes < 10) "$hour12:0$minutes" else "$hour12:$minutes"
        if (l != Language.NEPALI) return ClockParts("", time, if (hour < 12) "AM" else "PM")
        val period = when {
            hour < 4 -> "राति"
            hour < 12 -> "बिहान"
            hour < 16 -> "दिउँसो"
            hour < 19 -> "साँझ"
            else -> "राति"
        }
        return ClockParts(period, digits(time), "")
    }
}
