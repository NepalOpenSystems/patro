package io.github.nepalopensystems.patro.sky

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/** The sky's gradient and stars. [seconds] drives the twinkle. */
internal interface SkyBackdrop {
    fun DrawScope.draw(frame: SkyFrame, seconds: Float)
}

internal fun skyBackdrop(): SkyBackdrop =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ShaderBackdrop() else BrushBackdrop()

// One pass: gradient, at most one star per 40 unit cell, and a little noise so that the gradient does not band.
private const val SKY_SHADER = """
uniform float2 origin;
uniform float scale;
layout(color) uniform half4 top;
layout(color) uniform half4 low;
uniform float stars;
uniform float time;
uniform float3 moon;

float hash(float2 p) {
    float3 q = fract(float3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

half4 main(float2 pixel) {
    float2 p = (pixel - origin) / scale;
    half3 color = mix(top.rgb, low.rgb, half(clamp((p.y / 324.0 - 0.3) / 0.7, 0.0, 1.0)));
    if (stars > 0.0 && p.y < 252.0) {
        float2 cell = floor(p / 40.0);
        float a = hash(cell);
        float b = hash(cell + 19.19);
        float2 star = (cell + 0.06 + 0.88 * float2(a, b)) * 40.0;
        if (star.y <= 250.0 && distance(star, moon.xy) > moon.z) {
            float radius = 0.5 + 0.9 * hash(cell + 47.47);
            float cover = clamp((radius - distance(p, star)) * scale + 0.5, 0.0, 1.0);
            float twinkle = 0.72 + 0.28 * sin(time * (0.8 + 1.6 * a) + 6.2832 * b);
            color = mix(color, half3(1.0), half(cover * stars * twinkle));
        }
    }
    float noise = fract(52.9829189 * fract(dot(pixel, float2(0.06711056, 0.00583715))));
    color += half((noise - 0.5) / 255.0);
    return half4(color, 1.0);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class ShaderBackdrop : SkyBackdrop {
    private val shader = RuntimeShader(SKY_SHADER)
    private val brush = object : ShaderBrush() {
        override fun createShader(size: Size) = shader
    }

    override fun DrawScope.draw(frame: SkyFrame, seconds: Float) {
        shader.setFloatUniform("origin", size.width / 2 - WIDTH / 2 * density, size.height - BOTTOM * density)
        shader.setFloatUniform("scale", density)
        shader.setColorUniform("top", frame.top)
        shader.setColorUniform("low", frame.low)
        shader.setFloatUniform("stars", frame.stars)
        shader.setFloatUniform("time", seconds)
        shader.setFloatUniform("moon", frame.moon.x, frame.moon.y, frame.moonGap)
        drawRect(brush)
    }
}

/** Before Android 13, and in widgets: a plain gradient and the design's sixty stars, repeated to fill larger windows. */
internal class BrushBackdrop(private val gradientTop: Float = 0f) : SkyBackdrop {
    private val stars = FloatArray(STARS * 3).also { stars ->
        var seed = 7L
        fun random(): Double {
            seed = seed * 16807 % 2147483647
            return seed / 2147483647.0
        }
        for (i in 0 until STARS) {
            stars[i * 3] = floor(random() * WIDTH + 0.5).toFloat()
            stars[i * 3 + 1] = floor(random() * 250 + 0.5).toFloat()
            stars[i * 3 + 2] = floor((0.5 + random() * 0.9) * 10 + 0.5).toFloat() / 10
        }
    }
    private var top = 0
    private var low = 0
    private var gradient: Brush? = null

    override fun DrawScope.draw(frame: SkyFrame, seconds: Float) = design {
        val left = WIDTH / 2 - size.width / density / 2
        val right = WIDTH - left
        val ceiling = BOTTOM - size.height / density
        val brush = gradient?.takeIf { top == frame.top && low == frame.low }
            ?: Brush.verticalGradient(
                0.3f to Color(frame.top),
                1f to Color(frame.low),
                startY = gradientTop,
                endY = 324f,
            ).also {
                gradient = it
                top = frame.top
                low = frame.low
            }
        drawRect(brush, Offset(left, ceiling), Size(right - left, BOTTOM - ceiling))
        if (frame.stars <= 0f) return@design
        var dy = 0f
        while (dy + 250 > ceiling) {
            var dx = floor(left / WIDTH) * WIDTH
            while (dx < right) {
                for (i in 0 until STARS) {
                    val at = Offset(stars[i * 3] + dx, stars[i * 3 + 1] + dy)
                    if (hypot(at.x - frame.moon.x, at.y - frame.moon.y) < frame.moonGap) continue
                    val twinkle = 0.72f + 0.28f * sin(seconds * (0.8f + i % 7 * 0.25f) + i)
                    drawCircle(
                        Color.White,
                        stars[i * 3 + 2],
                        at,
                        alpha = frame.stars * twinkle,
                    )
                }
                dx += WIDTH
            }
            dy -= 250
        }
    }

    private companion object {
        const val STARS = 60
    }
}

/** Draws in design units: x 0..390 in the middle, y 430 at the bottom. */
internal inline fun DrawScope.design(block: DrawScope.() -> Unit) {
    val context = drawContext
    val canvas = context.canvas
    canvas.save()
    canvas.translate(size.width / 2 - WIDTH / 2 * density, size.height - BOTTOM * density)
    canvas.scale(density, density)
    block()
    canvas.restore()
}
