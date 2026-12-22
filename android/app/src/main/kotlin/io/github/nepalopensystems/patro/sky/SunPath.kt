package io.github.nepalopensystems.patro.sky

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import io.github.nepalopensystems.patro.calendar.Sky

/** Room for the day's path with its stroke, whatever the season. */
private val PathBounds = Rect(-10f, 160f, WIDTH + 10f, HORIZON + 6f)

/** The sun on its path without any text, which widgets share with the app. Everything is in design units. */
internal class SunPath {
    private val dots = Stroke(3f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 7f)))
    private val done = Stroke(3f, cap = StrokeCap.Round)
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

    fun DrawScope.sun(frame: SkyFrame) {
        val centre = Offset(frame.sunX, frame.sunY)
        if (frame.isDay) {
            drawCircle(Color(0xFFFFC93C), 13f, centre)
            drawCircle(Color(0xFFFFF3C9), 13f, centre, style = rim)
        } else {
            drawCircle(Color(frame.land), 9f, centre)
            drawCircle(Color(GOLD), 9f, centre, style = marker)
        }
    }
}
