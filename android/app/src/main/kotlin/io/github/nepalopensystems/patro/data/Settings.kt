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
    /** The id of a theme that comes with Patro, or of one the person made. */
    val theme: String = "himal",
    val showTithi: Boolean = true,
    val showHolidays: Boolean = true,
    val showSecondDate: Boolean = true,
    val showSecondClock: Boolean = true,
    /** False opens on the place the person is in, true on the other place. */
    val openWithOther: Boolean = false,
    /** Every place shown, in the person's order. Null until the list is first edited. */
    val places: List<String>? = null,
    /** The place of the second clock, which some of Patro's apps let people pick. Null for the first that is not home. */
    val otherPlace: String? = null,
    /** False until the questions of the first open are answered. */
    val welcomed: Boolean = false,
    /** The names of the settings the person has chosen, which an account shares. The rest are still the defaults. */
    val chosen: Set<String> = emptySet(),
)
