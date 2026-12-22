package io.github.nepalopensystems.patro.sky

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.ui.setMoon
import io.github.nepalopensystems.patro.ui.svgPath
import kotlin.math.abs
import kotlin.math.min

/** Side of the square layer the moon and its sparks are drawn in. */
internal const val MOON_BOX = 140f

private val PopEasing = CubicBezierEasing(0.3f, 0.7f, 0.4f, 1f)

private val PopTimes = floatArrayOf(0f, 0.5f, 0.72f, 0.88f, 1f)
private val PopScale = floatArrayOf(0.2f, 1.24f, 0.92f, 1.04f, 1f)
private val BobTimes = floatArrayOf(0f, 0.3f, 0.58f, 0.8f, 1f)
private val BobScaleX = floatArrayOf(1f, 1.2f, 0.94f, 1.03f, 1f)
private val BobScaleY = floatArrayOf(1f, 1.12f, 0.98f, 1.03f, 1f)

/** Value along CSS keyframes, eased between each pair as CSS does. */
private fun keyframes(t: Float, times: FloatArray, values: FloatArray, easing: Easing): Float {
    if (t >= 1f) return values[values.size - 1]
    var i = 0
    while (t > times[i + 1]) i++
    val k = easing.transform((t - times[i]) / (times[i + 1] - times[i]))
    return values[i] + (values[i + 1] - values[i]) * k
}

/** x, y, radius. */
private val Craters = floatArrayOf(
    -6f, -7f, 4.6f, 4.5f, -9.5f, 2.6f, 6.5f, 2.5f, 5.2f, -5f, 7.5f, 3.4f, -12.5f, 1.5f, 2f, 4f, 13f, 2f,
)
private val SparkAngles = floatArrayOf(12f, 58f, 101f, 150f, 204f, 252f, 310f)
private val SparkScales = floatArrayOf(1f, 0.65f, 0.85f)

internal class SkyMoon {
    private val spark = svgPath("M0-5.500 1.300-1.300 5.500 0 1.300 1.300 0 5.500-1.300 1.300-5.500 0-1.300-1.300z")
    private val dark = Path()
    private var darkFor = Float.NaN

    fun DrawScope.draw(frame: SkyFrame, motion: SkyMotion) {
        val seconds = motion.burst.value
        val pose = frame.moon
        scale(density, Offset.Zero) {
            translate(MOON_BOX / 2, MOON_BOX / 2) {
                sparks((seconds - 0.22f) / 0.9f, frame.night)
                val t = seconds / if (motion.popping) 0.9f else 0.75f
                val sx: Float
                val sy: Float
                if (motion.popping) {
                    sx = keyframes(t, PopTimes, PopScale, PopEasing)
                    sy = sx
                } else {
                    sx = keyframes(t, BobTimes, BobScaleX, CssEaseOut)
                    sy = keyframes(t, BobTimes, BobScaleY, CssEaseOut)
                }
                scale(sx, sy, Offset.Zero) { ball(frame, pose) }
            }
        }
    }

    private fun DrawScope.ball(frame: SkyFrame, pose: MoonPose) {
        val away = 1.0 - frame.night
        val raw = Sky.mix(frame.top, frame.low, 0.45)
        val lit = Sky.mix(0xFFFFF3CF.toInt(), WHITE, away * 0.8)
        val spot = Sky.mix(0xFFEBD49C.toInt(), Sky.mix(WHITE, raw, 0.32), away)
        val off = Sky.mix(raw, if (frame.night > 0.5f) 0xFF3A4A7C.toInt() else raw, 0.45)
        rotate(pose.tilt, Offset.Zero) {
            drawCircle(Color(lit), 21f, Offset.Zero)
            val color = Color(spot)
            for (i in Craters.indices step 3) drawCircle(color, Craters[i + 2], Offset(Craters[i], Craters[i + 1]))
        }
        if (!(abs(pose.e - darkFor) < 0.1f)) {
            darkFor = pose.e
            dark.setMoon(180.0 + min(179.9f, pose.e), 21.4f)
        }
        rotate(pose.face, Offset.Zero) { drawPath(dark, Color(off)) }
    }

    /** [t] runs 0 to 1 over the flight; outside it nothing shows. */
    private fun DrawScope.sparks(t: Float, night: Float) {
        if (night <= 0f || t >= 1f) return
        val start = t.coerceAtLeast(0f)
        val rising = start < 0.35f
        val k = CssEaseOut.transform(if (rising) start / 0.35f else (start - 0.35f) / 0.65f)
        val y = if (rising) 12 - 16 * k else -4 - 12 * k
        val size = if (rising) k else 1 - k
        if (size <= 0f) return
        for (i in SparkAngles.indices) {
            rotate(SparkAngles[i], Offset.Zero) {
                translate(0f, -34f - i % 3 * 5) {
                    scale(SparkScales[i % 3], Offset.Zero) {
                        translate(0f, y) {
                            scale(size, Offset.Zero) { drawPath(spark, Color(0xFFFFE9A8), night * size) }
                        }
                    }
                }
            }
        }
    }
}
