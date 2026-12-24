package io.github.nepalopensystems.patro.calendar

import java.time.LocalDate
import java.util.concurrent.atomic.AtomicReferenceArray

private const val AD_MIN_YEAR = 1L
private const val AD_MAX_YEAR = 9999L

/** 13 April 1918 as days since 1970-01-01: the first day of 1 Baisakh 1975 BS. */
private const val TABLE_START = -18891

/** Month lengths minus 29, twelve digits a year, 1975 to 2100 BS. Later years are forecasts. */
private const val MONTH_TABLE =
    "223321101011232321110012132321110102223222101011223321101011232321110012222322011011223222101011" +
        "223321101011232321110012222322011011223222101011232321101011232321110012222322011011223222101011" +
        "232321110011232321110102223222101011223222101011232321110011232321110102223222101011223222101011" +
        "232321110012132321110102223222101011223321101011232321110012132321110102223222101011223321101011" +
        "232321110012222322011002223222101011223321101011232321110012222322011011223222101011223321101011" +
        "232321110012222322011011223222101011232321101011232321110102222322101011223222101011232321110011" +
        "232321110102222322101011223222101011232321110012132321110102223222101011223231101011232321110012" +
        "132321110102223222101011223321101011232321110012132322011002223222101011223321101011232321110012" +
        "222322011011223222101011223321101011232321110012222322011011223222101011232321101011232321110012" +
        "222322101011223222101011232321110011232321110102222322101011223222101011232321110011232321110102" +
        "223222101011223231101011232321110012132321110102223222101011223321101011232321110012222322010102" +
        "223222101011223321101011232321110012222322011002223222101011223321101011232321110012222322011011" +
        "223222101011232321101011232321110012222322101011223222101011232321110011232321110102222322101011" +
        "223222101011232321110011232321110102223222101011223222101011223221110111232312110111132321110111" +
        "223222101111123312110111132321110111132321110111223222110111123321110111132321110111223221110111" +
        "223222101111123321101011232321110111223222010102223222100111232312101011"

/** First day of every month, plus the day after the last one. */
private val monthStarts: IntArray = IntArray(MONTH_TABLE.length + 1).also { starts ->
    starts[0] = TABLE_START
    for (i in MONTH_TABLE.indices) starts[i + 1] = starts[i] + 29 + (MONTH_TABLE[i] - '0')
}

/** Bikram Sambat calendar, 1975 to 2100 BS. Serials are days since 1970-01-01. */
public object PatroCalendar {
    public const val FIRST_YEAR: Int = 1975
    public const val LAST_YEAR: Int = 2100

    /** The last year with an official calendar. Move it once the next one is out. */
    public const val LAST_OFFICIAL_YEAR: Int = 2083

    public val monthCount: Int = MONTH_TABLE.length

    private val endSerial: Int = monthStarts[MONTH_TABLE.length]
    private val days = AtomicReferenceArray<PatroDay?>(endSerial - TABLE_START)

    /** Running month number for a BS year and a month in 0..11. */
    public fun monthIndex(year: Int, month: Int): Int = (year - FIRST_YEAR) * 12 + month

    public fun monthLength(monthIndex: Int): Int = 29 + (MONTH_TABLE[monthIndex] - '0')

    /** Serial of the first day; [monthCount] itself gives the day after the table. */
    public fun monthStart(monthIndex: Int): Int = monthStarts[monthIndex]

    /** The day for a serial, or null outside the table. The same instance is returned each time. */
    public fun day(serial: Int): PatroDay? {
        if (serial < TABLE_START || serial >= endSerial) return null
        val slot = serial - TABLE_START
        days.get(slot)?.let { return it }
        val created = create(serial)
        return if (days.compareAndSet(slot, null, created)) created else days.get(slot)
    }

    /** Same day of the month [n] BS months away, held inside the month; unchanged if that leaves the table. */
    public fun addMonthsBs(serial: Int, n: Int): Int {
        val from = day(serial) ?: return serial
        val target = from.monthIndex.toLong() + n
        if (target < 0 || target >= monthCount) return serial
        val index = target.toInt()
        return monthStarts[index] + minOf(from.day, monthLength(index)) - 1
    }

    /** Same day of the month [n] AD months away, held inside the month; unchanged if that leaves the table. */
    public fun addMonthsAd(serial: Int, n: Int): Int {
        val from = day(serial) ?: return serial
        val total = from.adYear * 12L + from.adMonth + n
        val year = Math.floorDiv(total, 12L)
        if (year < AD_MIN_YEAR || year > AD_MAX_YEAR) return serial
        val first = LocalDate.of(year.toInt(), Math.floorMod(total, 12L).toInt() + 1, 1)
        val result = first.toEpochDay().toInt() + minOf(from.adDay, first.lengthOfMonth()) - 1
        return if (result >= TABLE_START && result < endSerial) result else serial
    }

    private fun create(serial: Int): PatroDay {
        var low = 0
        var high = monthCount
        while (high - low > 1) {
            val mid = (low + high) ushr 1
            if (monthStarts[mid] <= serial) low = mid else high = mid
        }
        val year = FIRST_YEAR + low / 12
        val month = low % 12
        val day = serial - monthStarts[low] + 1
        val ad = LocalDate.ofEpochDay(serial.toLong())
        return PatroDay(
            serial = serial,
            monthIndex = low,
            year = year,
            month = month,
            day = day,
            // 1970-01-01 was a Thursday.
            weekday = Math.floorMod(serial + 4, 7),
            adYear = ad.year,
            adMonth = ad.monthValue - 1,
            adDay = ad.dayOfMonth,
            holiday = Holidays.find(year, month, day),
        )
    }
}

/** One day. Months are 0..11, [weekday] is 0 for Sunday. */
public class PatroDay internal constructor(
    public val serial: Int,
    public val monthIndex: Int,
    public val year: Int,
    public val month: Int,
    public val day: Int,
    public val weekday: Int,
    public val adYear: Int,
    public val adMonth: Int,
    public val adDay: Int,
    public val holiday: Holiday?,
) {
    public val isDayOff: Boolean = weekday == 6 || holiday != null

    /** Sun in Kathmandu. */
    public val sun: SunDay by lazy(LazyThreadSafetyMode.PUBLICATION) { Astronomy.sun(serial) }

    // Benign race: every thread computes the same value.
    @Volatile
    private var cachedTithiIndex = -1

    /** 0..29, the tithi running at sunrise in Kathmandu. Much cheaper than [tithi]. */
    public val tithiIndex: Int
        get() {
            var index = cachedTithiIndex
            if (index < 0) {
                index = Astronomy.tithiIndexAt(serial, sun.rise)
                cachedTithiIndex = index
            }
            return index
        }

    /** The tithi running at sunrise in Kathmandu, with its start and end. */
    public val tithi: Tithi by lazy(LazyThreadSafetyMode.PUBLICATION) { Astronomy.tithiAt(serial, sun.rise) }

    override fun equals(other: Any?): Boolean = other is PatroDay && other.serial == serial

    override fun hashCode(): Int = serial

    override fun toString(): String = "PatroDay($year-${month + 1}-$day, serial=$serial)"
}
