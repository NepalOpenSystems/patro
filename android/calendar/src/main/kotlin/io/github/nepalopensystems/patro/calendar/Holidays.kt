package io.github.nepalopensystems.patro.calendar

public data class Holiday(val ne: String, val en: String)

/** Public holidays for everyone. Only 2083 BS is known so far. */
internal object Holidays {
    private const val YEAR = 2083
    private const val SLOTS_PER_MONTH = 33

    private val table: Array<Holiday?> = arrayOfNulls<Holiday>(12 * SLOTS_PER_MONTH).also { t ->
        fun put(month: Int, day: Int, ne: String, en: String) {
            t[(month - 1) * SLOTS_PER_MONTH + day] = Holiday(ne, en)
        }
        put(1, 1, "नयाँ वर्ष २०८३", "Nepali New Year")
        put(1, 18, "बुद्ध जयन्ती, मजदुर दिवस", "Buddha Jayanti, Labour Day")
        put(2, 15, "गणतन्त्र दिवस", "Republic Day")
        put(5, 12, "रक्षाबन्धन", "Raksha Bandhan")
        put(5, 19, "कृष्ण जन्माष्टमी", "Krishna Janmashtami")
        put(6, 3, "संविधान दिवस", "Constitution Day")
        put(6, 25, "घटस्थापना", "Ghatasthapana")
        put(6, 31, "दशैं बिदा", "Dashain holiday")
        put(7, 29, "छठ पर्व", "Chhath")
        put(9, 9, "उधौली, योमरी पुन्हि", "Udhauli, Yomari Punhi")
        put(9, 10, "क्रिसमस", "Christmas Day")
        put(9, 15, "तमु ल्होसार", "Tamu Lhosar")
        put(9, 27, "पृथ्वी जयन्ती", "Prithvi Jayanti")
        put(10, 1, "माघे संक्रान्ति", "Maghe Sankranti")
        put(10, 16, "शहीद दिवस", "Martyrs’ Day")
        put(10, 24, "सोनाम ल्होसार", "Sonam Lhosar")
        put(11, 7, "प्रजातन्त्र दिवस", "Democracy Day")
        put(11, 22, "महाशिवरात्रि", "Maha Shivaratri")
        put(11, 24, "महिला दिवस", "Women’s Day")
        put(11, 25, "ग्याल्पो ल्होसार", "Gyalpo Lhosar")
        put(12, 7, "फागु पूर्णिमा (पहाड)", "Fagu Purnima (hills)")
        put(12, 8, "फागु पूर्णिमा (तराई)", "Fagu Purnima (Terai)")
        for (day in 1..6) put(7, day, "दशैं बिदा", "Dashain holiday")
        for (day in 22..26) put(7, day, "तिहार बिदा", "Tihar holiday")
    }

    fun find(year: Int, month: Int, day: Int): Holiday? =
        if (year == YEAR) table[month * SLOTS_PER_MONTH + day] else null
}
