package io.github.nepalopensystems.patro.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.theme.Themes

/** The design's colours. Names follow design/Main.dc.html. */
@Immutable
data class PatroColors(
    val isDark: Boolean,
    val background: Color,
    val ink: Color,
    val mute: Color,
    val line: Color,
    val grab: Color,
    val red: Color,
    val selected: Color,
    val bar: Color,
    val thumb: Color,
    val moonOff: Color,
    val moonOn: Color,
    val moonRim: Color,
    val gold: Color,
    val switchOff: Color,
    /** What is chosen or switched on. */
    val accent: Color,
    /** Today and the main buttons. White text on it always reads. */
    val button: Color,
) {
    /** A page of cards, such as Settings: the page, the cards on it, and the fields in a card. */
    val page: Color get() = if (isDark) background else bar
    val card: Color get() = if (isDark) bar else background
    val field: Color get() = if (isDark) selected else bar

    /** Line icons in the accent, lighter in the dark. */
    val icon: Color get() = if (isDark) blend(accent, Color.White, 0.45) else accent
}

internal fun blend(a: Color, b: Color, t: Double): Color = Color(Sky.mix(a.toArgb(), b.toArgb(), t))

/** Patro's red: today and the main buttons in the Himal theme, and the days off everywhere. */
val Simrik = Color(0xFFC4203A)

val LightColors = PatroColors(
    isDark = false,
    background = Color(0xFFFFFFFF),
    ink = Color(0xFF16213E),
    mute = Color(0xFF56617F),
    line = Color(0xFFDDE3EE),
    grab = Color(0xFFC3CBDB),
    red = Color(0xFFC4203A),
    selected = Color(0xFFDFE9F6),
    bar = Color(0xFFEEF3FA),
    thumb = Color(0xFFFFFFFF),
    moonOff = Color(0xFF24305A),
    moonOn = Color(0xFFFFE9A8),
    moonRim = Color(0xFF24305A),
    gold = Color(0xFF8A5A00),
    switchOff = Color(0xFFA3AEC4),
    accent = Simrik,
    button = Simrik,
)

val DarkColors = PatroColors(
    isDark = true,
    background = Color(0xFF111A35),
    ink = Color(0xFFEEF2FB),
    mute = Color(0xFFA9B4D2),
    line = Color(0xFF2A365C),
    grab = Color(0xFF46547F),
    red = Color(0xFFFF8A92),
    selected = Color(0xFF2A3866),
    bar = Color(0xFF1E2A4E),
    thumb = Color(0xFF3A4A80),
    moonOff = Color(0xFF0A1024),
    moonOn = Color(0xFFFFF1C9),
    moonRim = Color(0xFF46547F),
    gold = Color(0xFFFFD25E),
    switchOff = Color(0xFF56669A),
    accent = Color(0xFFD8405A),
    button = Simrik,
)

/**
 * The window in design units. One dp is one pixel of the 390 wide design, whatever the phone, because PatroApp scales
 * the density. Content sits in a 390 wide column in the middle; the sky fills the window.
 */
@Immutable
data class Metrics(val width: Dp, val height: Dp, val top: Dp, val bottom: Dp)

val LocalColors = staticCompositionLocalOf { LightColors }
val LocalTheme = staticCompositionLocalOf { Themes.Himal }
val LocalFonts = staticCompositionLocalOf { PatroFonts(FontFamily.Default, FontFamily.Default) }
val LocalMetrics = staticCompositionLocalOf<Metrics> { error("No metrics") }

/** True when the person has turned animations off. Compose finishes one-off animations at once by itself. */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** [text] is for everything, [narrow] for tithi names in calendar cells. */
@Immutable
data class PatroFonts(val text: FontFamily, val narrow: FontFamily)

val BaseText = TextStyle(
    fontSize = 16.sp,
    lineHeight = 21.sp,
    fontWeight = FontWeight.Normal,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)
