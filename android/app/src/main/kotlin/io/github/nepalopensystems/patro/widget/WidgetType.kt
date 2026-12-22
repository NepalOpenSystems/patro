package io.github.nepalopensystems.patro.widget

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import io.github.nepalopensystems.patro.R
import io.github.nepalopensystems.patro.data.FontChoice

/**
 * The app's fonts as plain Android paints, the same as patroFonts() in the app. Widgets are drawn in the background,
 * and Compose's own fonts live in a cache that is shared with the screen and only safe to use from there.
 */
internal class WidgetType(private val context: Context, private val choice: FontChoice, private val isNepali: Boolean) {
    enum class Weight(val value: Int) { NORMAL(400), MEDIUM(500), SEMI_BOLD(600) }

    private val paints = HashMap<Pair<Weight, Boolean>, Paint>()
    private val typefaces = HashMap<Int, Typeface>()

    /** [isNarrow] is for tithi names in calendar cells. The paint is reused, so set its size and colour each time. */
    fun paint(weight: Weight, isNarrow: Boolean): Paint = paints.getOrPut(weight to isNarrow) {
        val font = if (isNarrow && !isNepali) FontChoice.ANEK else choice
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
            typeface = typefaces.getOrPut(resource(font, weight)) { context.resources.getFont(resource(font, weight)) }
            if (font != FontChoice.MUKTA) fontVariationSettings = axes(font, weight, isNarrow)
        }
    }

    private fun resource(font: FontChoice, weight: Weight) = when (font) {
        FontChoice.ANEK -> R.font.anek_devanagari

        FontChoice.NOTO -> R.font.noto_sans_devanagari

        FontChoice.BALOO -> R.font.baloo_2

        FontChoice.MUKTA -> when (weight) {
            Weight.NORMAL -> R.font.mukta_regular
            Weight.MEDIUM -> R.font.mukta_medium
            Weight.SEMI_BOLD -> R.font.mukta_semibold
        }
    }

    private fun axes(font: FontChoice, weight: Weight, isNarrow: Boolean): String {
        val width = when {
            !isNarrow -> 100
            isNepali -> 88
            else -> 75
        }
        return if (font == FontChoice.BALOO) "'wght' ${weight.value}" else "'wght' ${weight.value}, 'wdth' $width"
    }
}
