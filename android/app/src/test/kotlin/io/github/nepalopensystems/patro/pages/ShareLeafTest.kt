package io.github.nepalopensystems.patro.pages

import io.github.nepalopensystems.patro.BuildConfig
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

class ShareLeafTest {
    private val day = checkNotNull(PatroCalendar.day(LocalDate.of(2026, 12, 23).toEpochDay().toInt()))

    @Test
    fun `the English page leads with the English date`() {
        assertEquals(
            LeafWords("Wednesday", "23", "December 2026", "8 Poush 2083", "Chaturdashi", "Patro"),
            leafWords(day, Language.ENGLISH),
        )
    }

    @Test
    fun `the Nepali page leads with the Nepali date`() {
        assertEquals(
            LeafWords("बुधबार", "८", "पुस २०८३", "23 December 2026", "चतुर्दशी", "पात्रो"),
            leafWords(day, Language.NEPALI),
        )
    }

    @Test
    fun `what is shared is the invitation and then the link`() {
        assertEquals(
            "I use Patro for Nepali dates, tithi and holidays. Have a look: ${BuildConfig.INVITE_LINK}",
            shareText(Language.ENGLISH),
        )
        assertEquals(
            "म नेपाली मिति, तिथि र बिदा पात्रोमा हेर्छु। तपाईं पनि हेर्नुहोस्: ${BuildConfig.INVITE_LINK}",
            shareText(Language.NEPALI),
        )
    }
}
