package io.github.nepalopensystems.patro.account

import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.data.Look
import io.github.nepalopensystems.patro.data.Settings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SharedSettingsTest {
    private val fresh = Settings()

    private fun Settings.choosing(change: Settings.() -> Settings) = change().choosingSince(this)

    @Test
    fun `only what changed is sent`() {
        val after = fresh.choosing { copy(theme = "phewa", look = Look.DARK) }

        assertEquals(setOf("theme", "look"), after.chosen)
        assertEquals(mapOf("look" to Change.Put("dark"), "theme" to Change.Put("phewa")), changes(fresh, after))
    }

    @Test
    fun `going back to the default is a choice too`() {
        val dark = fresh.choosing { copy(look = Look.DARK) }
        val auto = dark.choosing { copy(look = Look.AUTO) }

        assertEquals(mapOf("look" to Change.Put("auto")), changes(dark, auto))
    }

    @Test
    fun `one place more or less is sent as just that`() {
        val before = fresh.copy(places = listOf("syd", "ktm"), chosen = setOf("places"))

        val more = changes(before, before.copy(places = listOf("syd", "ktm", "lon")))
        val fewer = changes(before, before.copy(places = listOf("ktm")))
        val moved = changes(before, before.copy(places = listOf("ktm", "syd")))

        assertEquals(mapOf("places" to Change.Add("lon")), more)
        assertEquals(mapOf("places" to Change.Remove("syd")), fewer)
        assertEquals(mapOf("places" to Change.Put(listOf("ktm", "syd"))), moved)
    }

    @Test
    fun `the place of the second clock is followed, and cleared when it is gone`() {
        val before = fresh.receive(mapOf("otherPlace" to "lon"))
        val after = before.choosing { copy(otherPlace = null) }

        assertEquals("lon", before.otherPlace)
        assertEquals(setOf("otherPlace"), before.chosen)
        assertEquals(emptySet<String>(), after.chosen)
        assertEquals(mapOf("otherPlace" to Change.Clear), changes(before, after))
        assertNull(before.receive(mapOf("otherPlace" to "../x")).otherPlace)
    }

    @Test
    fun `a place without a name of its own stays on the device`() {
        val before = fresh.copy(places = listOf("here", "ktm"), chosen = setOf("places"))

        assertTrue(changes(before, before.copy(places = listOf("ktm"))).isEmpty())
        assertEquals(listOf("here", "ktm", "lon"), before.receive(mapOf("places" to listOf("ktm", "lon"))).places)
    }

    @Test
    fun `a field that is gone or not understood gets its default`() {
        val settings = fresh.copy(theme = "dhaka", language = Language.ENGLISH, showTithi = false)

        val received = settings.receive(mapOf("language" to "fr", "showTithi" to "no", "theme" to "../../etc"))

        assertEquals(fresh.theme, received.theme)
        assertEquals(Language.NEPALI, received.language)
        assertTrue(received.showTithi)
        assertNull(received.places)
    }

    @Test
    fun `on the first meeting the account wins, and gets what it lacks`() {
        val device = fresh.choosing {
            copy(theme = "phewa", language = Language.ENGLISH, places = listOf("syd", "ktm"))
        }

        val (settings, missing) = device.meet(mapOf("theme" to "dhaka", "places" to listOf("ktm", "lon")))

        assertEquals("dhaka", settings.theme)
        assertEquals(Language.ENGLISH, settings.language)
        assertEquals(listOf("ktm", "lon", "syd"), settings.places)
        assertEquals(mapOf("language" to "en", "places" to listOf("ktm", "lon", "syd")), missing)
    }

    @Test
    fun `defaults are not sent on the first meeting`() {
        assertTrue(fresh.meet(emptyMap()).second.isEmpty())
    }
}
