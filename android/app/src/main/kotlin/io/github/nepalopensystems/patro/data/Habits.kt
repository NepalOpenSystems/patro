package io.github.nepalopensystems.patro.data

/** What decides when Patro may ask for something. It stays on the device. Days are day numbers. */
data class Habits(
    /** The first day Patro was opened. */
    val firstDay: Int,
    val lastDay: Int = firstDay,
    /** On how many days Patro was opened. */
    val days: Int = 1,
    /** Choices made that people would miss on another device. */
    val choices: Int = 0,
    /** When an account was offered. Never twice. */
    val offeredAccount: Int? = null,
    /** When the store was last asked to show its rating window. */
    val askedToRate: Int? = null,
) {
    fun openedOn(day: Int): Habits = if (day == lastDay) this else copy(lastDay = day, days = days + 1)

    /** Once, from the second day on, after two choices worth keeping. */
    fun isTimeToOfferAccount(today: Int): Boolean =
        offeredAccount == null && today > firstDay && choices >= 2 && isQuiet(today)

    /** After ten days with Patro, opened on at least five of them. */
    fun isTimeToRate(today: Int): Boolean = askedToRate == null && today - firstDay >= 10 && days >= 5 && isQuiet(today)

    /** Two weeks pass between any two questions. */
    private fun isQuiet(today: Int) = listOfNotNull(offeredAccount, askedToRate).all { today - it >= 14 }
}
