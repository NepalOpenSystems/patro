package io.github.nepalopensystems.patro.ui

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import io.github.nepalopensystems.patro.R
import io.github.nepalopensystems.patro.data.FontChoice

private val weights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

@OptIn(ExperimentalTextApi::class)
private fun variable(resource: Int, width: Float? = null) = FontFamily(
    weights.map {
        val weight = FontVariation.weight(it.weight)
        val settings = if (width == null) {
            FontVariation.Settings(weight)
        } else {
            FontVariation.Settings(weight, FontVariation.width(width))
        }
        Font(resource, it, variationSettings = settings)
    },
)

private val anek by lazy { variable(R.font.anek_devanagari, 100f) }
private val anekNarrow by lazy { variable(R.font.anek_devanagari, 88f) }
private val anekNarrowest by lazy { variable(R.font.anek_devanagari, 75f) }
private val noto by lazy { variable(R.font.noto_sans_devanagari, 100f) }
private val notoNarrow by lazy { variable(R.font.noto_sans_devanagari, 88f) }
private val baloo by lazy { variable(R.font.baloo_2) }
private val mukta by lazy {
    FontFamily(
        Font(R.font.mukta_regular, FontWeight.Normal),
        Font(R.font.mukta_medium, FontWeight.Medium),
        Font(R.font.mukta_semibold, FontWeight.SemiBold),
        Font(R.font.mukta_bold, FontWeight.Bold),
    )
}

fun fontFamily(choice: FontChoice): FontFamily = when (choice) {
    FontChoice.ANEK -> anek
    FontChoice.MUKTA -> mukta
    FontChoice.NOTO -> noto
    FontChoice.BALOO -> baloo
}

/** English tithi names are long, so they always use the narrowest Anek. */
fun patroFonts(choice: FontChoice, nepali: Boolean) = PatroFonts(
    text = fontFamily(choice),
    narrow = when {
        !nepali -> anekNarrowest
        choice == FontChoice.ANEK -> anekNarrow
        choice == FontChoice.NOTO -> notoNarrow
        else -> fontFamily(choice)
    },
)
