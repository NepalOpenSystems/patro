package io.github.nepalopensystems.patro.calendar

import java.text.Normalizer

// The search of core/reference/places.mjs. Every platform must match it.

private val Marks = Regex("[\u0300-\u036f\u093c\u200c\u200d'’.]")
private val LipNasal = Regex("[ँं](?=[प-म])")
private val Nasal = Regex("[ँंङञण]")
private val Sibilant = Regex("[शष]")

// \p{Z} stands for the spaces beyond ASCII, which \s only knows on Android.
private val Gaps = Regex("[\\s\\p{Z},()/-]+")

/**
 * Makes spellings that people mix up the same: capitals and accents, long and short vowels, स श ष, ब व, and the many
 * ways to write a nasal. Only for comparing, never for showing.
 */
internal fun fold(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
    .lowercase()
    .replace(Marks, "")
    .replace(LipNasal, "म")
    .replace(Nasal, "न")
    .replace("्", "")
    .replace('ी', 'ि')
    .replace('ू', 'ु')
    .replace(Sibilant, "स")
    .replace('व', 'ब')
    .replace(Gaps, " ")
    .trim()

private fun String.startsWord(wanted: String) = " $this".contains(" $wanted")

/** A place with its names folded once. */
internal class Searchable(val place: Place) {
    private val names = listOf(fold(place.ne), fold(place.en))
    private val countries = listOf(place.countryNe, place.countryEn, place.countryAlso).map(::fold)
    private val also = fold(place.also)

    /** 0 is the best match, null is none. [wanted] is folded already. */
    fun rank(wanted: String): Int? = when {
        names.any { it.startsWith(wanted) } || wanted in countries -> 0

        names.any { it.startsWord(wanted) } || also.startsWord(wanted) -> 1

        countries.any { it.startsWord(wanted) } -> 2

        // The middle of a word says little until there are three letters.
        wanted.length > 2 && (names + also + countries).any { wanted in it } -> 3

        else -> null
    }
}

/** Whether a search for [query] finds this place, for one that is not in the list. */
public fun Place.matches(query: String): Boolean {
    val wanted = fold(query)
    return wanted.isEmpty() || Searchable(this).rank(wanted) != null
}
