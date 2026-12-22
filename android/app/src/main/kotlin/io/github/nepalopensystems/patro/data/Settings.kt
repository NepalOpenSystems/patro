package io.github.nepalopensystems.patro.data

import androidx.compose.runtime.Immutable
import io.github.nepalopensystems.patro.calendar.Language

enum class Look { AUTO, LIGHT, DARK }

enum class FontChoice(val label: String) {
    ANEK("Anek"),
    MUKTA("Mukta"),
    NOTO("Noto Sans"),
    BALOO("Baloo 2"),
}

/** Everything the person can choose. Saved on the device. */
@Immutable
data class Settings(
    val language: Language = Language.NEPALI,
    val look: Look = Look.AUTO,
    val font: FontChoice = FontChoice.ANEK,
    val showTithi: Boolean = true,
    val showHolidays: Boolean = true,
    val showSecondDate: Boolean = true,
    val showSecondClock: Boolean = true,
    /** False opens on the place the person is in, true on the other place. */
    val openWithOther: Boolean = false,
    /** Places added to World time, on top of home and the other place. Null until the list is first edited. */
    val places: List<String>? = null,
    /** False until a language has been picked on first open. */
    val welcomed: Boolean = false,
)
