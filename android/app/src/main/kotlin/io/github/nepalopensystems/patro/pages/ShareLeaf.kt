package io.github.nepalopensystems.patro.pages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.BuildConfig
import io.github.nepalopensystems.patro.R
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroDay
import io.github.nepalopensystems.patro.sky.SkyCrop
import io.github.nepalopensystems.patro.sky.SkyDay
import io.github.nepalopensystems.patro.sky.StillSky
import io.github.nepalopensystems.patro.sky.stillFrame
import io.github.nepalopensystems.patro.sky.stillSky
import io.github.nepalopensystems.patro.ui.BaseText
import io.github.nepalopensystems.patro.ui.LocalFonts
import io.github.nepalopensystems.patro.ui.LocalTheme
import io.github.nepalopensystems.patro.ui.svgPath

// Today's page of the calendar. What is on the screen is exactly what a friend gets, code and all, because some apps
// keep a picture and drop the words sent with it.

/** The page's size in its own units. */
internal const val LEAF_WIDTH = 300f
internal const val LEAF_HEIGHT = 392f
private const val LEAF_SKY = 244f
private const val CODE_SIDE = 104f
private val Ink = Color(0xFF16213E)
private val Mute = Color(0xFF56617F)
private val Crop = SkyCrop(20f, 85f, 350f, 285f)

/** The words on the page. The language's own calendar leads, and the other one follows on the paper. */
internal data class LeafWords(
    val weekday: String,
    val day: String,
    val month: String,
    val other: String,
    val tithi: String,
    val name: String,
)

internal fun leafWords(day: PatroDay, language: Language): LeafWords {
    val nepali = language == Language.NEPALI
    val bs = "${Names.month(day.month, language)} ${Names.number(day.year, language)}"
    val ad = "${Names.adMonth(day.adMonth)} ${day.adYear}"
    val weekday = Names.weekday(day.weekday, language)
    val tithi = Names.tithi(day.tithiIndex, language)
    return if (nepali) {
        LeafWords(weekday, Names.digits("${day.day}"), bs, "${day.adDay} $ad", tithi, "पात्रो")
    } else {
        LeafWords(weekday, "${day.adDay}", ad, "${day.day} $bs", tithi, "Patro")
    }
}

internal fun invitation(language: Language): String = if (language == Language.NEPALI) {
    "म नेपाली मिति, तिथि र बिदा पात्रोमा हेर्छु। तपाईं पनि हेर्नुहोस्:"
} else {
    "I use Patro for Nepali dates, tithi and holidays. Have a look:"
}

internal fun shareText(language: Language): String = "${invitation(language)} ${BuildConfig.INVITE_LINK}"

/** Draws the page over the whole width of its scope, for the screen and for the picture alike. */
@Composable
internal fun rememberLeaf(words: LeafWords, day: SkyDay, minute: Double): DrawScope.() -> Unit {
    val theme = LocalTheme.current
    val family = LocalFonts.current.text
    val measurer = rememberTextMeasurer()
    val iconBack = painterResource(R.drawable.ic_launcher_background)
    val iconFront = painterResource(R.drawable.ic_launcher_foreground)
    val code = remember { svgPath(BuildConfig.INVITE_CODE_PATH) }
    val frame = remember(theme, day, minute) { stillFrame(theme, day, minute) }
    val sky = remember { StillSky(Crop.y) }
    return remember(words, frame, family, measurer, iconBack, iconFront) {
        {
            val unit = size.width / LEAF_WIDTH

            /** Writes on the baseline [y], smaller if [text] is wider than [room]. [x] is the middle if [centred]. */
            fun write(
                text: String,
                x: Float,
                y: Float,
                px: Float,
                weight: FontWeight,
                color: Color = Color.White,
                room: Float = LEAF_WIDTH,
                centred: Boolean = false,
            ) {
                val shadow = if (color == Color.White) {
                    Shadow(Color(0x730A1024), Offset(0f, 2 * unit), 14 * unit)
                } else {
                    null
                }
                fun measure(size: Float) = measurer.measure(
                    text,
                    BaseText.merge(
                        TextStyle(
                            color = color,
                            fontSize = (size * unit).sp,
                            lineHeight = (size * unit * 1.3f).sp,
                            fontWeight = weight,
                            fontFamily = family,
                            shadow = shadow,
                        ),
                    ),
                    softWrap = false,
                    density = Density(1f),
                )
                var line = measure(px)
                if (line.size.width > room * unit) line = measure(px * room * unit / line.size.width)
                val left = x * unit - if (centred) line.size.width / 2f else 0f
                drawText(line, topLeft = Offset(left, y * unit - line.firstBaseline))
            }

            val skyBox = Size(size.width, LEAF_SKY * unit)
            clipRect(bottom = skyBox.height) { stillSky(sky, frame, Crop, skyBox) }
            drawRect(Color.White, Offset(0f, skyBox.height), Size(size.width, (LEAF_HEIGHT - LEAF_SKY) * unit))

            val middle = LEAF_WIDTH / 2
            write(words.weekday, middle, 60f, 19f, FontWeight.SemiBold, centred = true)
            write(words.day, middle, 152f, 108f, FontWeight.Bold, centred = true)
            write(words.month, middle, 184f, 23f, FontWeight.SemiBold, room = LEAF_WIDTH - 40, centred = true)

            val room = 154f
            write(words.other, 20f, LEAF_SKY + 38, 18f, FontWeight.Bold, Ink, room)
            write(words.tithi, 20f, LEAF_SKY + 62, 16f, FontWeight.Medium, Mute, room)
            write(words.name, 60f, LEAF_SKY + 114, 20f, FontWeight.Bold, Ink, room - 40)

            // The launcher icon: the middle two thirds of its layers, with round corners.
            translate(20 * unit, (LEAF_SKY + 91) * unit) {
                val side = 32 * unit
                val corners = Path().apply {
                    addRoundRect(RoundRect(0f, 0f, side, side, CornerRadius(side * 0.23f)))
                }
                clipPath(corners) {
                    translate(-side / 4, -side / 4) {
                        with(iconBack) { draw(Size(side * 1.5f, side * 1.5f)) }
                        with(iconFront) { draw(Size(side * 1.5f, side * 1.5f)) }
                    }
                }
            }

            translate((LEAF_WIDTH - CODE_SIDE - 18) * unit, (LEAF_SKY + 22) * unit) {
                scale(CODE_SIDE * unit / BuildConfig.INVITE_CODE_SIZE, Offset.Zero) { drawPath(code, Ink) }
            }
        }
    }
}
