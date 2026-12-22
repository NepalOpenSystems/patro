package io.github.nepalopensystems.patro.account

import io.github.nepalopensystems.patro.theme.OwnTheme
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ThemeDocumentsTest {
    private val theme = OwnTheme("theme-0001", "Gaun", 22, true, picture = "picture-01", owner = "me")

    @Test
    fun `a theme comes back as it was sent`() {
        assertEquals(theme, ownTheme(theme.id, "me", theme.fields()))
        val plain = theme.copy(picture = null)
        assertEquals(plain, ownTheme(plain.id, "me", plain.fields()))
    }

    @Test
    fun `only the changed fields are sent, and a lost picture goes`() {
        assertEquals(mapOf("name" to "Ghar"), theme.copy(name = "Ghar").changedFields(theme))
        assertEquals(
            mapOf("pictureVersion" to null, "placement" to null),
            theme.copy(picture = null).changedFields(theme),
        )
    }

    @Test
    fun `an id that could name another file is refused`() {
        assertNull(ownTheme("../../secret", "me", theme.fields()))
        val fields = theme.fields() + ("pictureVersion" to "../../secret")
        assertNull(ownTheme(theme.id, "me", fields)?.picture)
    }

    @Test
    fun `a document without a name or a colour is no theme`() {
        assertNull(ownTheme(theme.id, "me", theme.fields() - "hue"))
        assertNull(ownTheme(theme.id, "me", theme.fields() + ("name" to "  ")))
    }

    @Test
    fun `a wild placement is brought back into reach`() {
        val fields = theme.fields() + ("placement" to mapOf("x" to 1e9, "y" to Double.NaN, "width" to -5))
        val read = checkNotNull(ownTheme(theme.id, "me", fields))
        assertEquals(700f, read.x)
        assertEquals(theme.y, read.y)
    }
}
