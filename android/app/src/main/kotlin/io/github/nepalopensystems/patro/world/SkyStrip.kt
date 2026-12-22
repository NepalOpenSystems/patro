package io.github.nepalopensystems.patro.world

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.LocalMoment
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.calendar.Skyline
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.ui.BaseText
import io.github.nepalopensystems.patro.ui.LocalFonts
import io.github.nepalopensystems.patro.ui.svgPath
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

private const val MIDDLE = STRIP_WIDTH / 2

/**
 * The sky over one place, with the shown instant on the middle line. [seconds] drives the small loops and is null when
 * animations are off. Everything that moves is read while drawing, so a drag never recomposes.
 */
@Composable
internal fun SkyStrip(state: PatroState, place: Place, moment: () -> LocalMoment, seconds: (() -> Float)?) {
    val days = remember(place) { SkyDays(place) }
    val serial = remember(moment) { derivedStateOf { moment().serial } }
    val day = remember(days, serial) { derivedStateOf { days[serial.value] } }

    val slid by remember(state) { derivedStateOf { abs(state.shift) >= 10 } }
    val ghost = animateFloatAsState(if (slid) 1f else 0f, tween(if (slid) 300 else 0), label = "ghost")
    val nowMinute = remember(place, state.now) { place.local(state.now).minute }
    val measurer = rememberTextMeasurer()
    val family = LocalFonts.current.text
    val language = state.language
    val nowLabel = remember(nowMinute, language, family, measurer) {
        val parts = Names.clockParts(nowMinute, language)
        val text = if (language == Language.NEPALI) "अहिले ${parts.time}" else "Now ${parts.time} ${parts.after}"
        val style =
            TextStyle(color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = family)
        measurer.measure(text, BaseText.merge(style))
    }

    Canvas(Modifier.size(STRIP_WIDTH.dp, STRIP_HEIGHT.dp).clip(RoundedCornerShape(16.dp))) {
        val sky = day.value
        val minute = moment().minute
        val time = seconds?.invoke()
        val offset = MIDDLE - tileX(minute)
        val ghostAlpha = ghost.value
        val ghostX = if (ghostAlpha > 0f) {
            (MIDDLE - (state.shift / 1440 * STRIP_WIDTH).toFloat()).coerceIn(9f, STRIP_WIDTH - 9)
        } else {
            0f
        }
        val light = sky.light(minute)
        val land = Color(Sky.mix(LAND_NIGHT, LAND_DAY, light))

        scale(density, Offset.Zero) {
            translate(left = offset) {
                drawRect(sky.sky, Offset(-offset, 0f), Size(STRIP_WIDTH, STRIP_HEIGHT))
            }
            drawRect(haze, size = Size(STRIP_WIDTH, STRIP_HEIGHT))
            val neighbour = offset + if (offset > 0) -STRIP_WIDTH else STRIP_WIDTH
            translate(left = offset) { tile(sky, time) }
            translate(left = neighbour) { tile(sky, time) }
            farLand(place.skyline, light.toFloat())
            if (sky.hasMoon) {
                translate(left = offset) { moon(sky, time) }
                translate(left = neighbour) { moon(sky, time) }
            }
            land(place.skyline, land)
            if (ghostAlpha > 0f) ghost(ghostX, sky.height(nowMinute).coerceAtMost(45f), ghostAlpha)
            drawLine(Color.White, Offset(MIDDLE, 0f), Offset(MIDDLE, STRIP_HEIGHT), 2.5f)
            translate(MIDDLE, sky.height(minute)) {
                if (minute >= sky.rise && minute <= sky.set) sun(time) else setSun(land)
            }
        }
        if (ghostAlpha > 0f) nowText(nowLabel, ghostX, ghostAlpha)
    }
}

private const val LAND_NIGHT = 0xFF16234F.toInt()
private const val LAND_DAY = 0xFF1F5080.toInt()

private val haze = Brush.verticalGradient(
    0.2f to Color(0x00FFFFFF),
    0.74f to Color(0x33FFFFFF),
    startY = 0f,
    endY = STRIP_HEIGHT,
)
private val warm = Brush.radialGradient(
    listOf(Color(0xBFFFC27A), Color(0x00FFC27A)),
    center = Offset.Zero,
    radius = 34f,
)
private val starStrokes = listOf(1.5f, 2.1f, 1.2f).map { Stroke(it, cap = StrokeCap.Round) }
private val starPeriods = floatArrayOf(4.5f, 6.5f, 8f)
private val starLeads = floatArrayOf(0f, 2f, 5f)
private val arcStroke =
    Stroke(2f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 6f)))
private val arrowStroke = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val riseArrow = svgPath("M-3.5-11.5 0-15l3.5 3.5")
private val setArrow = svgPath("M-3.5-15 0-11.5l3.5-3.5")
private val cloud = svgPath("M-13 5a4 4 0 0 1 1-8 6.5 6.5 0 0 1 12-2 5 5 0 0 1 9 2 4 4 0 0 1 1 8z")
private val smallCloud = svgPath("M-9 4a3 3 0 0 1 1-6 5 5 0 0 1 9-1 3.6 3.6 0 0 1 6 1.5 3 3 0 0 1 1 5.5z")
private val rays = svgPath(
    "M0-10.5V-13M0 10.5V13M10.5 0H13M-10.5 0H-13M7.4-7.4 9.2-9.2M-7.4 7.4-9.2 9.2M7.4 7.4 9.2 9.2M-7.4-7.4-9.2-9.2",
)
private val raysStroke = Stroke(2f, cap = StrokeCap.Round)
private val sunRim = Stroke(1.5f)
private val setRim = Stroke(2f)

private val hills = svgPath("M0 46V41c26-7 48 2 74-1s44-7 70-1 46-6 74-2 40 5 62 0 40-4 62 1v8z")
private val himalaya = svgPath(
    "M0 46V36l16-7 14 6 20-15 13 9 11-5 19 14 24-6 18-12 9 6 22 10 25-9 20-15 12 8 7-4 18 16 26 3 24-14 18 12 26-5v18z",
)
private val farHills = svgPath("M0 46V38c40-8 70 0 110-4s70-5 120 0 80-3 112 1v11z")

private val kathmanduMarks = svgPath(
    "M20 324v-10h52v10zM27 314v-9h38v9zM18 306l12-9h32l12 9zM33 298v-8h26v8zM25 291l11-8h20l11 8zM38 284v-7h16v7z" +
        "M31 278l9-7h12l9 7zM45 272v-11h2v11zM318 324v-7h58v7zM325 317c0-22 44-22 44 0zM339 301v-9h16v9z" +
        "M340 292l7-22 7 22zM346 271v-9h2v9z",
)
private val sydneyMarks = svgPath(
    "M250 324C276 254 356 254 382 324h-7C351 264 281 264 257 324zM240 307h150v5H240zM246 294h9v32h-9z" +
        "M377 294h9v32h-9zM8 324v-9h84v9zM14 316c1-16 9-27 22-33 3 13 1 25-6 33z" +
        "M32 316c2-23 14-37 31-43 3 18 0 33-10 43z" +
        "M56 316c2-17 10-27 23-32 3 13 1 24-6 32z",
)
private val gulfMarks = svgPath(
    "M24 324v-30c18 3 27 14 29 30zM22 324v-52h2.5v52zM58 324v-22h12v22zM74 324v-34h9v34zM322 324v-14l4-4v-20l4-5v-19" +
        "l3-5v-17l1.5-14 1.5 14v17l3 5v19l4 5v20l4 4v14zM356 324v-26h11v26zM371 324v-16h12v16zM304 324v-15h11v15z",
)
private val cityMarks = svgPath(
    "M8 324v-22h12v22zM23 324v-38h13v38zM39 324v-29l7-8 7 8v29zM56 324v-19h14v19zM73 324v-30h9v30zM312 324v-20h12v20z" +
        "M327 324v-36h11v36zM341 324v-48h4v-8h2v8h4v48zM355 324v-31h12v31zM370 324v-18h13v18z",
)

private val ghostLine = PathEffect.dashPathEffect(floatArrayOf(1f, 5f))
private val ghostRing = Stroke(1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.6f, 2.5f)))

/** 0 to 1 and back once every [period] seconds, easing at both ends. */
private fun wave(time: Float, period: Float): Float = 0.5f - 0.5f * cos(2 * PI.toFloat() * time / period)

/** Stars, sunrise and sunset, the sun's path and clouds. */
private fun DrawScope.tile(day: SkyDay, time: Float?) {
    for (i in 0..2) {
        val dim = if (time == null) 0f else 0.75f * wave(time + starLeads[i], starPeriods[i])
        drawPath(day.starPaths[i], Color.White, 1 - dim, starStrokes[i])
    }
    glow(day.riseX)
    glow(day.setX)
    drawPath(day.arc, Color.White, 0.75f, arcStroke)
    translate(day.cloudX + if (time == null) 0f else -5 + 11 * wave(time, 28f), 24f) {
        drawPath(cloud, Color.White, 0.7f)
    }
    translate(day.smallCloudX + if (time == null) 0f else 6 - 11 * wave(time, 38f), 17f) {
        drawPath(smallCloud, Color.White, 0.5f)
    }
    horizonMark(day.riseX, Color(0xFFFFD25E), riseArrow, time)
    horizonMark(day.setX, Color(0xFFFFB05C), setArrow, time)
}

private fun DrawScope.glow(x: Float) {
    translate(x, 41f) {
        scale(1f, 24f / 34f, Offset.Zero) { drawCircle(warm, 34f, Offset.Zero) }
    }
}

private fun DrawScope.horizonMark(x: Float, color: Color, arrow: Path, time: Float?) {
    val rising = arrow === riseArrow
    translate(x, 41f) {
        drawCircle(color, 6.5f, Offset.Zero)
        var y = 0f
        var alpha = 1f
        if (time != null) {
            val p = time / 3.6f % 1f
            y = if (rising) 3 - 6 * p else 6 * p - 3
            alpha = when {
                p < 0.35f -> p / 0.35f
                p < 0.6f -> 1f
                else -> (1 - p) / 0.4f
            }
        }
        translate(top = y) { drawPath(arrow, Color.White, alpha.coerceIn(0f, 1f), arrowStroke) }
    }
}

private fun DrawScope.moon(day: SkyDay, time: Float?) {
    translate(day.moonX, day.moonY - if (time == null) 0f else 1.5f * wave(time, 7f)) {
        val pale = Color(0xFFFFF1C9)
        val crater = Color(0xFFE6CF96)
        drawCircle(pale, 13f, Offset.Zero, alpha = day.moonHalo)
        rotate(day.moonFace, Offset.Zero) {
            drawPath(day.moonShape, pale)
            clipPath(day.moonShape) {
                rotate(-day.moonFace, Offset.Zero) {
                    drawCircle(crater, 1.7f, Offset(-2.2f, -2.4f))
                    drawCircle(crater, 1.9f, Offset(2.4f, 1f))
                    drawCircle(crater, 1.2f, Offset(-1.8f, 3.2f))
                }
            }
        }
    }
}

/** The far mountains or hills, which stay behind the moon. */
private fun DrawScope.farLand(skyline: Skyline, light: Float) {
    if (skyline == Skyline.KATHMANDU) {
        drawPath(himalaya, Color.White, 0.28f + 0.42f * light)
    } else {
        drawPath(farHills, Color.White, 0.16f)
    }
}

private fun DrawScope.land(skyline: Skyline, color: Color) {
    drawPath(hills, color, 0.55f)
    val marks = when (skyline) {
        Skyline.KATHMANDU -> kathmanduMarks
        Skyline.SYDNEY -> sydneyMarks
        Skyline.GULF -> gulfMarks
        Skyline.CITY -> cityMarks
    }
    // The two ends of one 390 wide skyline, brought in to the sides of the strip.
    landmarks(marks, color, left = 8f, from = 0f, width = 100f)
    landmarks(marks, color, left = 268f, from = 234f, width = 160f)
    drawRect(color, Offset(0f, 45f), Size(STRIP_WIDTH, STRIP_HEIGHT - 45))
}

private fun DrawScope.landmarks(marks: Path, color: Color, left: Float, from: Float, width: Float) {
    translate(left, 13f) {
        scale(0.42f, Offset.Zero) {
            translate(-from, -244f) {
                clipRect(from, 244f, from + width, 322f) { drawPath(marks, color) }
            }
        }
    }
}

/** Where the sun is right now, while the strip shows another time. */
private fun DrawScope.ghost(x: Float, y: Float, alpha: Float) {
    drawLine(Color.White, Offset(x, 2f), Offset(x, 44f), 1.8f, StrokeCap.Round, ghostLine, alpha)
    drawCircle(Color(0xFF1B2C5E), 6.5f, Offset(x, y), alpha = 0.5f * alpha)
    drawCircle(Color.White, 6.5f, Offset(x, y), alpha = alpha, style = ghostRing)
}

/** Drawn outside the design scale, because the text is measured in real pixels. */
private fun DrawScope.nowText(label: TextLayoutResult, ghostX: Float, alpha: Float) {
    // The text sits on the side of the ghost line that keeps clear of the middle line and the edges.
    val before = (ghostX < MIDDLE) == (abs(ghostX - MIDDLE) < 86)
    val x = (ghostX + if (before) -8 else 8) * density - if (before) label.size.width else 0
    drawText(label, topLeft = Offset(x, 57.5f * density - label.firstBaseline), alpha = alpha)
}

private fun DrawScope.sun(time: Float?) {
    val puff = if (time == null) 1f else 1 + 0.16f * wave(time, 6f)
    drawCircle(Color(0xFFFFE08A), 14f * puff, Offset.Zero, alpha = 0.35f)
    rotate(if (time == null) 0f else time * 6 % 360, Offset.Zero) {
        drawPath(rays, Color(0xFFFFD75A), style = raysStroke)
    }
    drawCircle(Color(0xFFFFCB3D), 8f, Offset.Zero)
    drawCircle(Color(0xFFFFF3C9), 8f, Offset.Zero, style = sunRim)
}

private fun DrawScope.setSun(land: Color) {
    drawCircle(land, 4.5f, Offset.Zero)
    drawCircle(Color(0xFFFFD25E), 4.5f, Offset.Zero, style = setRim)
}
