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
    public val zone: ZoneId,
    public val latitude: Double,
    public val longitude: Double,
    public val skyline: Skyline,
) {
    override fun equals(other: Any?): Boolean = other is Place && other.id == id

    override fun hashCode(): Int = id.hashCode()

    override fun toString(): String = "Place($id, ${zone.id})"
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
    public val Kathmandu: Place = place(
        "ktm", "काठमाडौं", "Kathmandu", "नेपाल", "Nepal", "Asia/Kathmandu", 27.7172, 85.324, Skyline.KATHMANDU,
    )
    public val Sydney: Place = place(
        "syd", "सिड्नी", "Sydney", "अस्ट्रेलिया", "Australia", "Australia/Sydney", -33.8688, 151.2093, Skyline.SYDNEY,
    )

    public val all: List<Place> = listOf(
        Kathmandu,
        Sydney,
        place("mel", "मेलबर्न", "Melbourne", "अस्ट्रेलिया", "Australia", "Australia/Melbourne", -37.8136, 144.9631),
        place("doh", "दोहा", "Doha", "कतार", "Qatar", "Asia/Qatar", 25.2854, 51.531, Skyline.GULF),
        place("dxb", "दुबई", "Dubai", "यूएई", "UAE", "Asia/Dubai", 25.2048, 55.2708, Skyline.GULF),
        place("ruh", "रियाद", "Riyadh", "साउदी अरब", "Saudi Arabia", "Asia/Riyadh", 24.7136, 46.6753, Skyline.GULF),
        place("kul", "क्वालालम्पुर", "Kuala Lumpur", "मलेसिया", "Malaysia", "Asia/Kuala_Lumpur", 3.139, 101.6869),
        place("tyo", "टोकियो", "Tokyo", "जापान", "Japan", "Asia/Tokyo", 35.6762, 139.6503),
        place("sel", "सोल", "Seoul", "दक्षिण कोरिया", "South Korea", "Asia/Seoul", 37.5665, 126.978),
        place("del", "दिल्ली", "Delhi", "भारत", "India", "Asia/Kolkata", 28.6139, 77.209),
        place("lon", "लन्डन", "London", "बेलायत", "United Kingdom", "Europe/London", 51.5074, -0.1278),
        place("lis", "लिस्बन", "Lisbon", "पोर्चुगल", "Portugal", "Europe/Lisbon", 38.7223, -9.1393),
        place("nyc", "न्यूयोर्क", "New York", "अमेरिका", "United States", "America/New_York", 40.7128, -74.006),
        place("dfw", "डालस", "Dallas", "अमेरिका", "United States", "America/Chicago", 32.7767, -96.797),
        place("lax", "लस एन्जलस", "Los Angeles", "अमेरिका", "United States", "America/Los_Angeles", 34.0522, -118.2437),
        place("tor", "टोरन्टो", "Toronto", "क्यानडा", "Canada", "America/Toronto", 43.6532, -79.3832),
    )

    public fun byId(id: String): Place? = all.firstOrNull { it.id == id }

    /**
     * The place for a time zone: a known one, else a stand-in with id "here" whose longitude is
     * guessed from the zone's standard offset.
     */
    public fun forZone(zone: ZoneId): Place {
        val id = when (zone.id) {
            "Asia/Katmandu" -> "Asia/Kathmandu"
            "Asia/Calcutta" -> "Asia/Kolkata"
            else -> zone.id
        }
        all.firstOrNull { it.zone.id == id }?.let { return it }
        val name = id.substringAfterLast('/').replace('_', ' ')
        val standardMinutes = zone.rules.getStandardOffset(Instant.now()).totalSeconds / 60
        return Place(
            "here", name, name, "यो ठाउँ", "This place",
            ZoneId.of(
                id,
            ),
            25.0, standardMinutes / 4.0, Skyline.CITY,
        )
    }

    private fun place(
        id: String,
        ne: String,
        en: String,
        countryNe: String,
        countryEn: String,
        zone: String,
        latitude: Double,
        longitude: Double,
        skyline: Skyline = Skyline.CITY,
    ) = Place(id, ne, en, countryNe, countryEn, ZoneId.of(zone), latitude, longitude, skyline)
}
