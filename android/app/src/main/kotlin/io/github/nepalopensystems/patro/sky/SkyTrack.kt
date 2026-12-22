package io.github.nepalopensystems.patro.sky

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.ui.BaseText
import kotlin.math.abs
import kotlin.math.floor

/** A clock time laid out, kept until the shown minute changes. */
private class ClockText(
    private val measurer: TextMeasurer,
    private val style: TextStyle,
    private val language: Language,
    private val prefix: String = "",
) {
    private var total = -1
    private var layout: TextLayoutResult? = null

    fun of(minute: Double): TextLayoutResult {
        val now = floor(minute + 0.5).toInt()
        layout?.let { if (now == total) return it }
        total = now
        return measurer.measure(prefix + Names.clock(minute, language), style).also { layout = it }
    }
}

/** From the bottom of the clocks to the bottom of the month names. */
private const val DATES_HEIGHT = 112f

/** Room for the day's path with its stroke, whatever the season. */
private val PathBounds = Rect(-10f, 160f, WIDTH + 10f, HORIZON + 6f)

/** The sun's path with its labels, the moon's glow, the ghost of now, the sun and the time. */
internal class SkyTrack(private val measurer: TextMeasurer, font: FontFamily, private val language: Language) {
    private val base = BaseText.merge(TextStyle(fontFamily = font, color = Color.White))
    private val timeStyle = base.merge(TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
    private val nameStyle = base.merge(TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal))
    private val ghostText = ClockText(
        measurer,
        base.merge(TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)),
        language,
        if (language == Language.NEPALI) "अहिले " else "Now ",
    )
    private val pillText = ClockText(
        measurer,
        base.merge(TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16213E))),
        language,
    )

    private val riseName = measurer.measure(if (language == Language.NEPALI) "सूर्योदय" else "Sunrise", nameStyle)
    private val setName = measurer.measure(if (language == Language.NEPALI) "सूर्यास्त" else "Sunset", nameStyle)
    private var labelled: SkyDay? = null
    private var riseTime: TextLayoutResult? = null
    private var setTime: TextLayoutResult? = null

    private val dots = Stroke(3f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 7f)))
    private val done = Stroke(3f, cap = StrokeCap.Round)
    private val nightLine = Stroke(1.5f)
    private val ghostRing = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.5f, 3.57f)))
    private val outline = Stroke(3f, join = StrokeJoin.Round)
    private val rim = Stroke(2f)
    private val marker = Stroke(2.5f)
    private val layerPaint = Paint()
    private val air = Stroke(7f, join = StrokeJoin.Round)
    private val glow = Brush.radialGradient(
        0.2f to Color(0xFFFFF1C4).copy(alpha = 0.38f),
        0.5f to Color(0xFFFFF1C4).copy(alpha = 0.16f),
        1f to Color(0x00FFF1C4),
        center = Offset.Zero,
        radius = 84f,
    )

    /** Everything under the sun. [litMoon] is the lit part of the moon round the origin, before it is turned. */
    fun DrawScope.drawSunPath(frame: SkyFrame, ghostAlpha: Float, datesEnd: Float, litMoon: Path) = design {
        dayPath(frame, litMoon)
        drawPath(frame.day.dawnArc, Color.White, 0.3f, nightLine)
        drawPath(frame.day.duskArc, Color.White, 0.3f, nightLine)
        labels(frame.day)
        if (frame.hasGhost) ghost(frame, ghostAlpha, datesEnd)
    }

    /** The moon's glow and the path from sunrise to sunset, in design units. */
    fun DrawScope.dayPath(frame: SkyFrame, litMoon: Path) {
        val moon = frame.moon
        if (frame.moonOn) {
            translate(moon.x, moon.y) {
                val alpha = (moon.o * frame.moonLit * frame.night).coerceIn(0f, 1f)
                drawCircle(glow, 84f, Offset.Zero, alpha)
            }
        }
        val hidden = if (frame.moonOn) ((moon.o - 0.35f) / 0.3f).coerceIn(0f, 1f) else 0f
        if (hidden > 0f) {
            // The path passes behind the lit part of the moon, with a little air round it.
            val canvas = drawContext.canvas
            canvas.saveLayer(PathBounds, layerPaint)
            dayArcs(frame)
            translate(moon.x, moon.y) {
                rotate(moon.face, Offset.Zero) {
                    drawPath(litMoon, Color.Black, hidden, Fill, blendMode = BlendMode.DstOut)
                    drawPath(litMoon, Color.Black, hidden, air, blendMode = BlendMode.DstOut)
                }
            }
            canvas.restore()
        } else {
            dayArcs(frame)
        }
    }

    private fun DrawScope.dayArcs(frame: SkyFrame) {
        val night = frame.night
        val dotColor = if (night > 0.3f) 0xFFA9B7E6.toInt() else Sky.mix(frame.top, WHITE, 0.12)
        drawPath(frame.day.dayArc, Color(dotColor), 1 - 0.68f * night, dots)
        val sun = frame.day.sun
        if (minOf(sun.set, frame.minute) - sun.rise < 1) return
        clipRect(left = -10f, top = 0f, right = frame.sunX, bottom = BOTTOM) {
            drawPath(frame.day.dayArc, Color(GOLD), 1 - 0.75f * night, done)
        }
    }

    private fun DrawScope.labels(day: SkyDay) {
        if (day !== labelled) {
            labelled = day
            riseTime = measurer.measure(Names.clock(day.sun.rise, language), timeStyle)
            setTime = measurer.measure(Names.clock(day.sun.set, language), timeStyle)
        }
        val rise = xAt(day.sun.rise)
        val set = xAt(day.sun.set)
        drawCircle(Color.White, 4f, Offset(rise, HORIZON))
        drawCircle(Color.White, 4f, Offset(set, HORIZON))
        riseTime?.let { text(it, rise + 6, 355f) }
        setTime?.let { text(it, set - 6 - it.size.width, 355f) }
        text(riseName, rise + 6, 372f, 0.85f)
        text(setName, set - 6 - setName.size.width, 372f, 0.85f)
    }

    private fun DrawScope.text(layout: TextLayoutResult, x: Float, baseline: Float, alpha: Float = 1f) {
        drawText(layout, topLeft = Offset(x, baseline - layout.firstBaseline), alpha = alpha, drawStyle = Fill)
    }

    private fun DrawScope.ghost(frame: SkyFrame, alpha: Float, datesEnd: Float) {
        val x = xAt(frame.nowMinute)
        val y = yAt(frame.day.sun, frame.nowMinute)
        val centre = Offset(x, y)
        drawCircle(Color.White, 9f, centre, 0.22f * alpha)
        drawCircle(Color.White, 9f, centre, alpha, ghostRing)
        val layout = ghostText.of(frame.nowMinute)
        val at = Offset(
            x.coerceIn(56f, 334f) - layout.size.width / 2f,
            y + (if (abs(x - frame.sunX) < 100 || y - 30 < datesEnd) 27 else -17) - layout.firstBaseline,
        )
        drawText(layout, Color(frame.land), at, 0.45f * alpha, drawStyle = outline)
        drawText(layout, Color.White, at, alpha, drawStyle = Fill)
    }

    /** [datesEnd] is the design y where the month names under the big dates end. */
    fun DrawScope.drawSun(frame: SkyFrame, showTime: Boolean, datesEnd: Float) = design {
        val centre = Offset(frame.sunX, frame.sunY)
        if (frame.isDay) {
            drawCircle(Color(0xFFFFC93C), 13f, centre)
            drawCircle(Color(0xFFFFF3C9), 13f, centre, style = rim)
        } else {
            drawCircle(Color(frame.land), 9f, centre)
            drawCircle(Color(GOLD), 9f, centre, style = marker)
        }
        if (!showTime) return@design
        // On a short phone a high sun is level with the clocks at the top, so its time goes below it.
        val y = if (frame.sunY - 55 < datesEnd - DATES_HEIGHT) frame.sunY + 40 else frame.sunY - 40
        // A high sun lifts the time up between the two dates, so there it stays in the gap between them.
        val free = ((y - 15 - datesEnd) / 30).coerceIn(0f, 1f)
        val x = frame.sunX.coerceIn(lerp(160f, 58f, free), lerp(194f, 332f, free))
        drawRoundRect(Color.White, Offset(x - 50, y - 15), Size(100f, 30f), CornerRadius(15f))
        val layout = pillText.of(frame.minute)
        text(layout, x - layout.size.width / 2f, y + 5.5f)
    }
}
