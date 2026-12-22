package io.github.nepalopensystems.patro.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.calendar.SkyTones
import io.github.nepalopensystems.patro.ui.DarkColors
import io.github.nepalopensystems.patro.ui.LightColors
import io.github.nepalopensystems.patro.ui.PatroColors

/** What stands under a theme's sky. [moonFloor] is the height at which the moon is gone behind it. */
enum class Scenery(val moonFloor: Float) {
    /** The skyline of the place that is shown. */
    PLACE(276f),
    RHODODENDRON(276f),
    LAKE(226f),
    MARIGOLD(276f),
    DHAKA(240f),

    /** Only hills, for a picture of one's own. */
    HILLS(276f),
}

/** A picture in the sky: its middle and width on the 390 by 430 sky, as in the design. */
@Immutable
data class Placement(
    val x: Float,
    val y: Float,
    val width: Float,
    val inFront: Boolean = true,
    val softEdges: Boolean = false,
)

@Immutable
class ThemePicture(val image: ImageBitmap, val at: Placement)

/** The app's colours, its sky and what stands in it. Days off stay red in every theme. */
@Immutable
class PatroTheme(
    val id: String,
    private val ne: String,
    private val en: String,
    private val aboutNe: String,
    private val aboutEn: String,
    val light: PatroColors,
    val dark: PatroColors,
    /** Null keeps the usual sky. */
    val sky: SkyTones? = null,
    val scenery: Scenery = Scenery.PLACE,
    val picture: ThemePicture? = null,
) {
    fun name(language: Language): String = if (language == Language.NEPALI) ne else en

    fun about(language: Language): String = if (language == Language.NEPALI) aboutNe else aboutEn

    fun colors(dark: Boolean): PatroColors = if (dark) this.dark else light
}

/** The five colours a theme chooses for one look. All others are worked out from them. */
internal class Tones(val accent: Int, val background: Int, val bar: Int, val selected: Int, val ink: Int) {
    fun colors(isDark: Boolean): PatroColors {
        val base = if (isDark) DarkColors else LightColors
        return base.copy(
            background = opaque(background),
            ink = opaque(ink),
            mute = mix(ink, background, if (isDark) 0.32 else 0.3),
            line = mix(bar, ink, 0.09),
            grab = mix(selected, ink, if (isDark) 0.18 else 0.14),
            selected = opaque(selected),
            bar = opaque(bar),
            thumb = if (isDark) mix(selected, 0xFFFFFF, 0.08) else base.thumb,
            moonRim = if (isDark) mix(selected, ink, 0.15) else base.moonRim,
            switchOff = mix(selected, ink, if (isDark) 0.2 else 0.32),
            accent = opaque(accent),
            button = opaque(accent),
        )
    }

    private fun mix(a: Int, b: Int, t: Double) = Color(Sky.mix(a, b, t))
}

private fun opaque(rgb: Int) = Color(0xFF000000.toInt() or rgb)

private fun moment(top: Int, low: Int, land: Int) = SkyTones.Moment(top, low, land)

/** The themes that come with Patro, in the order Settings shows them. */
object Themes {
    val Himal = PatroTheme(
        "himal",
        "हिमाल",
        "Himal",
        "तपाईंको ठाउँको आकाश",
        "The sky where you are",
        LightColors,
        DarkColors,
    )

    val all: List<PatroTheme> = listOf(
        Himal,
        PatroTheme(
            "lali", "लालीगुराँस", "Laliguras", "फुलेको गुराँसको वन", "Rhododendrons in bloom",
            light = Tones(0xB5245F, 0xFFFFFF, 0xFBEFF3, 0xF7DBE5, 0x331426).colors(isDark = false),
            dark = Tones(0xCC3D74, 0x2A1226, 0x3B1C36, 0x55294A, 0xFBEEF4).colors(isDark = true),
            sky = SkyTones(
                listOf(
                    moment(0x1E0E2C, 0x4A2347, 0x16242E),
                    moment(0x3B1C4A, 0xA3557A, 0x1F2C38),
                    moment(0x7A2A5C, 0xFFB79A, 0x2A3C3C),
                    moment(0x96305F, 0xFBCBC2, 0x255243),
                    moment(0x9C2F5B, 0xF4B9C4, 0x1F5B46),
                ),
            ),
            scenery = Scenery.RHODODENDRON,
        ),
        PatroTheme(
            "phewa", "फेवा", "Phewa", "ताल र माछापुच्छ्रे", "The lake and Machhapuchhre",
            light = Tones(0x0B6E75, 0xFFFFFF, 0xE9F5F3, 0xCFEAE6, 0x0F2E36).colors(isDark = false),
            dark = Tones(0x11797F, 0x0A2630, 0x12363F, 0x1D4E5A, 0xEAF7F6).colors(isDark = true),
            sky = SkyTones(
                listOf(
                    moment(0x05202C, 0x164A5C, 0x06303E),
                    moment(0x0E3B50, 0x6E8F9E, 0x0C3F50),
                    moment(0x176075, 0xFFCF9E, 0x14505E),
                    moment(0x0E6675, 0xB4E6D9, 0x10606C),
                    moment(0x0B6472, 0x95D9CD, 0x0E5C68),
                ),
            ),
            scenery = Scenery.LAKE,
        ),
        PatroTheme(
            "saya", "सयपत्री", "Sayapatri", "तिहारको फूल र दियो", "Tihar marigolds and lamps",
            light = Tones(0xB4470A, 0xFFFFFF, 0xFDF2E3, 0xFBE1BE, 0x3A1B0D).colors(isDark = false),
            dark = Tones(0xBE5009, 0x2B1612, 0x3E231B, 0x5A3426, 0xFDF1E4).colors(isDark = true),
            sky = SkyTones(
                listOf(
                    moment(0x23101F, 0x5E2A2C, 0x2E1218),
                    moment(0x47192E, 0xB4583C, 0x3C161C),
                    moment(0x8A3218, 0xFFBE6E, 0x5A2217),
                    moment(0x98400F, 0xFFCF85, 0x6E2C14),
                    moment(0xA64A0C, 0xFFC868, 0x722F12),
                ),
            ),
            scenery = Scenery.MARIGOLD,
        ),
        PatroTheme(
            "dhaka", "ढाका", "Dhaka", "ढाका कपडाको बुट्टा", "The woven Dhaka pattern",
            light = Tones(0x5B3CA8, 0xFFFFFF, 0xF2EFFB, 0xE1D9F7, 0x211645).colors(isDark = false),
            dark = Tones(0x7A5BD0, 0x1A133D, 0x292056, 0x3C3076, 0xF1EDFD).colors(isDark = true),
            sky = SkyTones(
                listOf(
                    moment(0x120D33, 0x3A2F78, 0x1A1140),
                    moment(0x2A1C5C, 0x8A5AA0, 0x251550),
                    moment(0x4A3090, 0xF7B2A8, 0x321C60),
                    moment(0x4E3CA0, 0xD3C2F5, 0x38206A),
                    moment(0x4B3A9C, 0xBDA9EE, 0x351F66),
                ),
            ),
            scenery = Scenery.DHAKA,
        ),
    )

    fun byId(id: String): PatroTheme? = all.firstOrNull { it.id == id }
}
