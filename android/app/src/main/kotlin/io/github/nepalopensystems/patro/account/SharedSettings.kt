package io.github.nepalopensystems.patro.account

import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Places
import io.github.nepalopensystems.patro.data.FontChoice
import io.github.nepalopensystems.patro.data.Look
import io.github.nepalopensystems.patro.data.Settings

// The settings an account shares between devices, as firebase/CONTRACT.md describes them.

/** What to do to one field of the account's settings. */
sealed interface Change {
    data class Put(val value: Any) : Change

    /** Back to never chosen. */
    data object Clear : Change

    data class Add(val place: String) : Change

    data class Remove(val place: String) : Change
}

/**
 * One setting under the name every app uses for it. [read] gives null for what has no default and was not chosen, and
 * [write] takes the default for a value it does not know.
 */
private class Field(val name: String, val read: (Settings) -> Any?, val write: Settings.(Any?) -> Settings)

private inline fun <reified E : Enum<E>> named(value: Any?, default: E): E =
    enumValues<E>().find { it.name.lowercase() == value } ?: default

private val Defaults = Settings()

private fun flag(name: String, read: (Settings) -> Boolean, write: Settings.(Boolean) -> Settings) =
    Field(name, read) { write(it as? Boolean ?: read(Defaults)) }

private val PlaceId = Regex("[a-z0-9-]{2,20}")

private val Fields = listOf(
    Field("language", { if (it.language == Language.NEPALI) "ne" else "en" }) {
        copy(
            language = when (it) {
                "ne" -> Language.NEPALI
                "en" -> Language.ENGLISH
                else -> Defaults.language
            },
        )
    },
    Field("look", { it.look.name.lowercase() }) { copy(look = named(it, Look.AUTO)) },
    Field("font", { it.font.name.lowercase() }) { copy(font = named(it, FontChoice.ANEK)) },
    // A theme that is not there may still be on its way, so any id is kept.
    Field("theme", { it.theme }) { copy(theme = (it as? String)?.takeIf(::isId) ?: Defaults.theme) },
    flag("showTithi", { it.showTithi }) { copy(showTithi = it) },
    flag("showHolidays", { it.showHolidays }) { copy(showHolidays = it) },
    flag("showSecondDate", { it.showSecondDate }) { copy(showSecondDate = it) },
    flag("showSecondClock", { it.showSecondClock }) { copy(showSecondClock = it) },
    flag("openWithOther", { it.openWithOther }) { copy(openWithOther = it) },
    Field("otherPlace", { it.otherPlace }) { copy(otherPlace = (it as? String)?.takeIf(PlaceId::matches)) },
)

private const val PLACES = "places"

internal const val MOST_PLACES = 30

/** Built-in theme ids are shorter than the 8 letters of a made one, and are letters only. */
private val AnyId = Regex("[A-Za-z0-9_-]{1,40}")

internal fun isId(value: String) = AnyId.matches(value)

// The stand-in for a place Patro does not know means nothing on another device.
private fun Settings.sharedPlaces(): List<String>? =
    places?.filter { it != Places.HERE && PlaceId.matches(it) }?.take(MOST_PLACES)

/** These settings after a change by the person, with the names of what they have now chosen. */
internal fun Settings.choosingSince(before: Settings): Settings {
    val changed = Fields.filter { it.read(this) != it.read(before) }.map { it.name }
    val placed = if (places != before.places) listOf(PLACES) else emptyList()
    val all = (chosen + changed + placed) - Fields.filter { it.read(this) == null }.map { it.name }.toSet()
    return if (all == chosen) this else copy(chosen = all)
}

/** What to send after the person changed [before] into [after]. Only what changed: that is the whole merge. */
internal fun changes(before: Settings, after: Settings): Map<String, Change> = buildMap {
    for (field in Fields) {
        val value = field.read(after)
        val isNew = field.name in after.chosen && field.name !in before.chosen
        if (isNew || value != field.read(before)) {
            put(field.name, if (value == null) Change.Clear else Change.Put(value))
        }
    }
    val old = before.sharedPlaces()
    val new = after.sharedPlaces() ?: return@buildMap
    val change = when {
        old == new -> null

        old == null -> Change.Put(new)

        new.size == old.size + 1 && new.dropLast(1) == old -> Change.Add(new.last())

        new.size == old.size - 1 && old - (old - new.toSet()).toSet() == new -> Change.Remove(
            (old - new.toSet()).single(),
        )

        else -> Change.Put(new)
    }
    if (change != null) put(PLACES, change)
}

/** The account's settings on this device. A field that is not there was never chosen, and gets its default. */
internal fun Settings.receive(remote: Map<String, Any?>): Settings {
    val received = Fields.fold(this) { settings, field -> field.write(settings, remote[field.name]) }
    val list = (remote[PLACES] as? List<*>)?.filterIsInstance<String>()?.filter { PlaceId.matches(it) }
    val here = if (list != null && places.orEmpty().contains(Places.HERE)) listOf(Places.HERE) else emptyList()
    val names = Fields.map { it.name } + PLACES
    return received.copy(
        places = list?.let { (here + it).distinct() },
        chosen = names.filterTo(LinkedHashSet()) { remote[it] != null },
    )
}

/**
 * The first meeting of this device and an account. What the account has wins, and what only this device has is added.
 * Returns the settings for this device, and what the account lacks.
 */
internal fun Settings.meet(remote: Map<String, Any?>): Pair<Settings, Map<String, Any>> {
    val missing = LinkedHashMap<String, Any>()
    for (field in Fields) {
        if (field.name in chosen && remote[field.name] == null) field.read(this)?.let { missing[field.name] = it }
    }
    val mine = sharedPlaces()
    if (mine != null && PLACES in chosen) {
        val theirs = (remote[PLACES] as? List<*>)?.filterIsInstance<String>()
        val all = (theirs.orEmpty() + mine).distinct().take(MOST_PLACES)
        if (all != theirs) missing[PLACES] = all
    }
    return receive(remote + missing) to missing
}
