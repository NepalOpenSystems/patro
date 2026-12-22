package io.github.nepalopensystems.patro.month

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.data.FontChoice
import io.github.nepalopensystems.patro.ui.BaseText
import io.github.nepalopensystems.patro.ui.patroFonts
import io.github.nepalopensystems.patro.widget.WidgetType
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val PIXELS = 4f
private const val GAP = 4f

/** Every tithi name must fit its day with air on both sides, in every font and language. */
@RunWith(AndroidJUnit4::class)
class TithiFitTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** At the largest text that PatroApp allows. */
    @Test
    fun namesFitTheMonthView() {
        val density = Density(PIXELS, 1.12f)
        val resolver = createFontFamilyResolver(context)
        val measurer = TextMeasurer(resolver, LocaleList("en"), density, LayoutDirection.Ltr, cacheSize = 0)
        check(CellWidth.value) { font, language ->
            val family = patroFonts(font, language == Language.NEPALI).narrow
            return@check { name, isKey ->
                val weight = if (isKey) FontWeight.Bold else FontWeight.Normal
                val style = BaseText.merge(TextStyle(fontSize = 11.5.sp, fontWeight = weight, fontFamily = family))
                measurer.measure(name, style, softWrap = false).size.width / PIXELS
            }
        }
    }

    /** The week and month widgets' columns are a seventh of 314 units. */
    @Test
    fun namesFitTheWidgets() = check(314f / 7) { font, language ->
        val type = WidgetType(context, font, language == Language.NEPALI)
        return@check { name, isKey ->
            val weight = if (isKey) WidgetType.Weight.SEMI_BOLD else WidgetType.Weight.NORMAL
            type.paint(weight, isNarrow = true).apply { textSize = 11f }.measureText(name)
        }
    }

    private fun check(room: Float, measure: (FontChoice, Language) -> (String, Boolean) -> Float) {
        for (font in FontChoice.entries) {
            for (language in Language.entries) {
                val widthOf = measure(font, language)
                for (index in 0..29) {
                    val name = Names.tithi(index, language)
                    val width = widthOf(name, Names.isKeyTithi(index))
                    assertTrue("$name in $font is $width wide in $room", width > 0 && width <= room - GAP)
                }
            }
        }
    }
}
