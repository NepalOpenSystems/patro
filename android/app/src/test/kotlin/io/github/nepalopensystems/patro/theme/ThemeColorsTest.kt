package io.github.nepalopensystems.patro.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.nepalopensystems.patro.ui.PatroColors
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Text must read in every theme, the ones people make included. */
class ThemeColorsTest {
    @Test
    fun `text reads in the themes that come with Patro`() {
        for (theme in Themes.all) {
            check("${theme.id} light", theme.light)
            check("${theme.id} dark", theme.dark)
        }
    }

    @Test
    fun `text reads whatever colour a theme is made from`() {
        for (hue in 0 until 360 step 3) {
            val theme = OwnTheme("theme-0001", "Any", hue).toTheme(null)
            check("$hue light", theme.light)
            check("$hue dark", theme.dark)
        }
    }

    private fun check(name: String, colors: PatroColors) {
        assertReads("$name ink", colors.ink, colors.background, 7f)
        assertReads("$name mute", colors.mute, colors.background, 4.5f)
        assertReads("$name mute on a bar", colors.mute, colors.bar, 4.5f)
        assertReads("$name button", Color.White, colors.button, 4.5f)
        assertReads("$name holiday", colors.red, colors.background, 4.5f)
    }

    private fun assertReads(name: String, text: Color, on: Color, least: Float) {
        val (dark, light) = listOf(text.luminance(), on.luminance()).sorted()
        val contrast = (light + 0.05f) / (dark + 0.05f)
        assertTrue(contrast >= least, "$name has a contrast of only $contrast")
    }
}
