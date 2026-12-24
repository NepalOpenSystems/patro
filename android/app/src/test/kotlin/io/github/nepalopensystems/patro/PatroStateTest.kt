package io.github.nepalopensystems.patro

import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.Places
import io.github.nepalopensystems.patro.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class PatroStateTest {
    private val saved = mutableListOf<Settings>()

    // 06:00 UTC on 15 June 2026, late morning in Kathmandu.
    private val now = LocalDateTime.of(2026, 6, 15, 6, 0).toEpochSecond(ZoneOffset.UTC) / 60.0

    private val state = PatroState(Settings(), Places.Kathmandu, now, CoroutineScope(Dispatchers.Unconfined)) {
        saved += it
    }

    private val today = state.selected

    @Test
    fun `selecting a day shows its month`() {
        state.select(today + 40, direction = 1)

        assertEquals(today + 40, state.selected)
        assertEquals(PatroCalendar.day(today + 40)?.monthIndex, state.monthIndex)
        assertEquals(1, state.direction)
        assertFalse(state.isLive)
    }

    @Test
    fun `selecting a day outside the calendar does nothing`() {
        state.select(Int.MAX_VALUE)

        assertEquals(today, state.selected)
        assertEquals(0, state.rolls)
    }

    @Test
    fun `a step on the Today screen is one week`() {
        state.step(1)
        assertEquals(today + 7, state.selected)

        state.step(-2)
        assertEquals(today - 7, state.selected)
        assertEquals(-2, state.direction)
    }

    @Test
    fun `a step on the Month screen is one month`() {
        state.goTo(Screen.MONTH)
        val month = state.monthIndex
        val day = state.day.day

        state.step(1)
        assertEquals(month + 1, state.monthIndex)
        assertEquals(minOf(day, PatroCalendar.monthLength(month + 1)), state.day.day)

        state.step(-1)
        assertEquals(month, state.monthIndex)
    }

    @Test
    fun `stepping forward into a shorter month keeps the day inside it`() {
        val long = (state.monthIndex until PatroCalendar.monthCount - 1)
            .first { PatroCalendar.monthLength(it) > PatroCalendar.monthLength(it + 1) }
        state.goTo(Screen.MONTH)
        state.select(lastDayOf(long))

        state.step(1)

        assertEquals(lastDayOf(long + 1), state.selected)
    }

    @Test
    fun `stepping back into a shorter month keeps the day inside it`() {
        val long = (state.monthIndex until PatroCalendar.monthCount)
            .first { PatroCalendar.monthLength(it) > PatroCalendar.monthLength(it - 1) }
        state.goTo(Screen.MONTH)
        state.select(lastDayOf(long))

        state.step(-1)

        assertEquals(lastDayOf(long - 1), state.selected)
    }

    @Test
    fun `dragging the time moves the instant and the live day`() {
        state.dragShift(1440.0)

        assertTrue(state.isShifted)
        assertEquals(now + 1440.0, state.instant)
        assertEquals(today + 1, state.selected)
        assertEquals(today, state.todaySerial)
    }

    @Test
    fun `changing the place drops the chosen day`() {
        state.select(today + 100)

        state.showPlace(Places.Sydney)

        assertEquals(Places.Sydney, state.place)
        assertEquals(state.moment.serial, state.selected)
        assertEquals(state.day.monthIndex, state.monthIndex)
    }

    @Test
    fun `home cannot be removed`() {
        state.togglePlace(Places.Kathmandu)

        assertTrue(Places.Kathmandu in state.places)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun `toggling a place saves the list`() {
        state.togglePlace(Places.Sydney)
        assertEquals(listOf(Places.Kathmandu.id, Places.Sydney.id), saved.last().places)

        state.togglePlace(Places.Sydney)
        assertFalse(Places.Sydney in state.places)
        assertEquals(listOf(Places.Kathmandu.id), saved.last().places)
    }

    @Test
    fun `the second clock picked on another device is followed until its place is removed`() {
        state.receive(Settings(places = listOf("ktm", "syd"), otherPlace = "lon"))
        assertEquals("lon", state.other?.id)
        assertEquals(listOf("ktm", "syd", "lon"), state.places.map { it.id })

        state.togglePlace(checkNotNull(state.other))
        assertEquals(Places.Sydney, state.other)
        assertEquals(null, saved.last().otherPlace)
        assertEquals(listOf("ktm", "syd"), saved.last().places)
    }

    @Test
    fun `where the phone is stays a guess until it is added`() {
        val abroad = PatroState(Settings(), Places.Sydney, now, CoroutineScope(Dispatchers.Unconfined)) { }
        assertEquals(Places.Kathmandu, abroad.home)

        abroad.startWith(listOf(Places.Sydney))
        assertEquals(Places.Sydney, abroad.home)
        assertEquals(listOf(Places.Sydney, Places.Kathmandu), abroad.places)
    }

    @Test
    fun `places that only a newer Patro knows are kept but not shown`() {
        val settings = Settings(places = listOf("moonbase"), welcomed = true)
        val old = PatroState(settings, Places.Sydney, now, CoroutineScope(Dispatchers.Unconfined)) { saved += it }
        assertEquals(listOf(Places.Kathmandu), old.places)

        old.togglePlace(Places.Sydney)
        assertEquals(listOf("moonbase", Places.Sydney.id), saved.last().places)
    }

    @Test
    fun `changing the language is saved`() {
        state.setLanguage(Language.ENGLISH)

        assertEquals(Language.ENGLISH, state.language)
        assertEquals(Language.ENGLISH, saved.last().language)
    }

    private val perth = Places.forZone(ZoneId.of("Australia/Perth"))

    private fun stateIn(here: Place, settings: Settings) =
        PatroState(settings, here, now, CoroutineScope(Dispatchers.Unconfined)) { saved += it }

    @Test
    fun `a saved stand-in is now the place the phone is in`() {
        val old = stateIn(perth, Settings(places = listOf("here", "ktm", perth.id), welcomed = true))
        assertEquals(listOf(perth, Places.Kathmandu), old.places)
        assertEquals(perth, old.home)

        old.togglePlace(Places.Sydney)
        assertEquals(listOf(perth.id, "ktm", "syd"), saved.last().places)
    }

    @Test
    fun `a saved stand-in stays while the zone has no place`() {
        val here = Places.forZone(ZoneId.of("America/Nuuk"))
        val state = stateIn(here, Settings(places = listOf("here", "ktm"), welcomed = true))
        assertEquals(listOf(here, Places.Kathmandu), state.places)

        state.togglePlace(Places.Sydney)
        assertEquals(listOf("here", "ktm", "syd"), saved.last().places)
    }

    @Test
    fun `no more than 30 places are kept, counting unknown ids but not the stand-in`() {
        val here = Places.forZone(ZoneId.of("America/Nuuk"))
        val others = Places.all.filter { it != Places.Kathmandu && it != Places.Sydney }.map { it.id }
        val ids = listOf("ktm", "moonbase") + others.take(27)
        val state = stateIn(here, Settings(places = ids, welcomed = true))

        state.togglePlace(here)
        state.togglePlace(Places.Sydney)
        assertEquals(ids + "here" + "syd", saved.last().places)

        val next = checkNotNull(Places.byId(others[27]))
        saved.clear()
        state.togglePlace(next)
        assertTrue(saved.isEmpty())
        assertEquals("३० वटासम्म ठाउँ राख्न सकिन्छ। पहिले एउटा हटाउनुहोस्।", state.toast)

        state.togglePlace(Places.Sydney)
        assertFalse(Places.Sydney in state.places)
        state.togglePlace(next)
        assertTrue(next in state.places)
    }

    private fun lastDayOf(month: Int): Int = PatroCalendar.monthStart(month) + PatroCalendar.monthLength(month) - 1
}
