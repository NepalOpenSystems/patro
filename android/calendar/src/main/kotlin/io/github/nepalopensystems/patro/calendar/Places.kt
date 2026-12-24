package io.github.nepalopensystems.patro.calendar

import java.time.Instant
import java.time.ZoneId
import kotlin.math.floor

/** Which skyline the sky picture draws. */
public enum class Skyline { KATHMANDU, SYDNEY, GULF, CITY }

/** A place to show the sky for. Two places are equal when their [id] is. */
public class Place(
    public val id: String,
    public val ne: String,
    public val en: String,
    public val countryNe: String,
    public val countryEn: String,
    internal val zoneId: String,
    public val latitude: Double,
    public val longitude: Double,
    public val skyline: Skyline,
    /** Other names to search by. */
    internal val also: String = "",
    internal val countryAlso: String = "",
) {
    /** Read on first use: there are hundreds of places and few are ever shown. */
    public val zone: ZoneId by lazy(LazyThreadSafetyMode.PUBLICATION) { ZoneId.of(zoneId) }

    override fun equals(other: Any?): Boolean = other is Place && other.id == id

    override fun hashCode(): Int = id.hashCode()

    override fun toString(): String = "Place($id, $zoneId)"
}

/** A wall clock reading: date, minute after midnight and minutes ahead of UTC. */
public data class LocalMoment(val serial: Int, val minute: Double, val offsetMinutes: Int)

/** Minutes ahead of UTC at an instant (minutes since the Unix epoch), read at the start of its hour. */
public fun Place.offsetMinutes(instant: Double): Int {
    val hour = floor(instant / 60).toLong()
    return Math.floorDiv(zone.rules.getOffset(Instant.ofEpochSecond(hour * 3600)).totalSeconds, 60)
}

/** The local date and time at an instant (minutes since the Unix epoch). */
public fun Place.local(instant: Double): LocalMoment {
    val offset = offsetMinutes(instant)
    val wall = instant + offset
    val serial = floor(wall / 1440).toInt()
    return LocalMoment(serial, wall - serial * 1440.0, offset)
}

public object Places {
    /** The id of the stand-in for a time zone that has no place. */
    public const val HERE: String = "here"

    /** Every place there is, in the order of the shared list. The popular ones come first. */
    public val all: List<Place> = placeTable()

    public val popular: List<Place> get() = all.subList(0, POPULAR_PLACES)

    private val ids by lazy { all.associateBy { it.id } }
    private val index by lazy { all.map(::Searchable) }

    public val Kathmandu: Place = all.first { it.id == "ktm" }
    public val Sydney: Place = all.first { it.id == "syd" }

    public fun byId(id: String): Place? = ids[id]

    /** Best matches first, equal ones in the order of the list. An empty query finds every place. */
    public fun find(query: String): List<Place> {
        val wanted = fold(query)
        if (wanted.isEmpty()) return all
        return index.mapNotNull { searchable -> searchable.rank(wanted)?.let { it to searchable.place } }
            .sortedBy { it.first }
            .map { it.second }
    }

    /** Gets [find] ready, away from the main thread. */
    public fun prepareSearch() {
        check(index.isNotEmpty())
    }

    /**
     * The place for a time zone: the first one in the list with that zone, else a stand-in with id [HERE] whose
     * longitude is guessed from the zone's standard offset.
     */
    public fun forZone(zone: ZoneId): Place {
        val id = zoneAliases[zone.id] ?: zone.id
        all.firstOrNull { it.zoneId == id }?.let { return it }
        val name = zone.id.substringAfterLast('/').replace('_', ' ')
        val standardMinutes = zone.rules.getStandardOffset(Instant.now()).totalSeconds / 60
        return Place(
            HERE, name, name, "यो ठाउँ", "This place", zone.id, 25.0, standardMinutes / 4.0, Skyline.CITY,
        )
    }
}
