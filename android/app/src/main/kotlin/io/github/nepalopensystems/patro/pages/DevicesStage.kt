package io.github.nepalopensystems.patro.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.sky.BOTTOM
import io.github.nepalopensystems.patro.sky.SkyDay
import io.github.nepalopensystems.patro.sky.SkyFrame
import io.github.nepalopensystems.patro.sky.SkyLand
import io.github.nepalopensystems.patro.sky.SkyMoon
import io.github.nepalopensystems.patro.sky.WIDTH
import io.github.nepalopensystems.patro.sky.design
import io.github.nepalopensystems.patro.sky.moonPose
import io.github.nepalopensystems.patro.sky.skyBackdrop
import io.github.nepalopensystems.patro.sky.xAt
import io.github.nepalopensystems.patro.sky.yAt
import io.github.nepalopensystems.patro.theme.PatroTheme
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalTheme
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

internal val MoveEasing = CubicBezierEasing(0.3f, 0.9f, 0.25f, 1f)
internal val CssEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

// The page's sky is the part of the 390 by 430 sky that starts at (65, 155.3), half as big again, from 90 down.
private const val ZOOM = 1.5f
private const val CROP_X = 65f
private const val CROP_Y = 155.3f
private const val SKY_TOP = 90f
private const val SKY_HEIGHT = 330f

private fun pageX(skyX: Float) = (skyX - CROP_X) * ZOOM

private fun pageY(skyY: Float) = SKY_TOP + (skyY - CROP_Y) * ZOOM

/** The one sky of the page at the looping clock's minute. All fields are read while drawing. */
@Stable
internal class DeviceSky(private val day: SkyDay, private val theme: State<PatroTheme>, still: Boolean) {
    /** Milliseconds the page has been playing. Drives everything that never ends. */
    val elapsed = mutableLongStateOf(0L)

    private val minute = derivedStateOf { if (still) STILL_MINUTE else loopMinute(elapsed.longValue) }

    val frame: State<SkyFrame> = derivedStateOf {
        val at = minute.value
        val scenery = theme.value.scenery
        val (moon, percent) = moonPose(day, at, Sky.colors(day.sun, at).stars, scenery)
        SkyFrame(day, at, Double.NaN, moon, moon, percent, theme.value)
    }

    val sunX: Float get() = pageX(frame.value.sunX)
    val sunY: Float get() = pageY(frame.value.sunY)

    /** The sun's way over the page, from rise to set. */
    val arc: Path = Path().apply {
        val sun = day.sun
        for (i in 0..36) {
            val at = sun.rise + (sun.set - sun.rise) * i / 36
            val x = pageX(xAt(at))
            val y = pageY(yAt(sun, at))
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
    }

    /** 0 to 1 as the sun comes up to a screen that stands at [at]; 0 for one with nothing to show. */
    fun warmth(device: Device, at: Stance): Float {
        if (!frame.value.isDay || device.soon) return 0f
        val x = sunX
        val y = sunY
        val dx = maxOf(at.x - x, 0f, x - at.x - device.width * at.scale)
        val dy = maxOf(at.y - y, 0f, y - at.y - device.height * at.scale)
        return max(0f, 1 - hypot(dx, dy) / 46)
    }
}

@Composable
internal fun rememberDeviceSky(serial: Int, place: Place, still: Boolean): DeviceSky {
    val theme = rememberUpdatedState(LocalTheme.current)
    return remember(serial, place, still) { DeviceSky(SkyDay(serial, place), theme, still) }
}

/** The six devices on their way from one arrangement to the next, moved together as CSS transitions would. */
@Stable
internal class DeviceMotion(private val still: Boolean) {
    private val count = Device.entries.size
    private val from = Array(count) { Device.entries[it].stance(null, up = still) }
    private val to = from.copyOf()
    private val fadeFrom = FloatArray(count) { if (still) 1f else 0f }
    private val fadeTo = fadeFrom.copyOf()
    private val move = Animatable(0f, Float.VectorConverter)
    private val fade = Animatable(0f, Float.VectorConverter)

    fun x(i: Int): Float = mix(from[i].x, to[i].x, move.value)

    fun y(i: Int): Float = mix(from[i].y, to[i].y, move.value)

    fun scale(i: Int): Float = mix(from[i].scale, to[i].scale, move.value)

    fun alpha(i: Int): Float = mix(fadeFrom[i], fadeTo[i], fade.value)

    /** Where device [i] is heading. */
    fun goal(i: Int): Stance = to[i]

    private fun mix(a: Float, b: Float, k: Float) = a + (b - a) * k

    suspend fun goTo(chosen: Device?, up: Boolean) {
        for (device in Device.entries) {
            val i = device.ordinal
            from[i] = Stance(x(i), y(i), scale(i))
            fadeFrom[i] = alpha(i)
            to[i] = device.stance(chosen, up)
            fadeTo[i] = if (up && (chosen == null || chosen == device)) 1f else 0f
        }
        if (still) {
            move.snapTo(1f)
            fade.snapTo(1f)
            return
        }
        move.snapTo(0f)
        fade.snapTo(0f)
        coroutineScope {
            launch { move.animateTo(1f, tween(750, easing = MoveEasing)) }
            fade.animateTo(1f, tween(400, easing = CssEase))
        }
    }
}

@Composable
internal fun rememberDeviceMotion(chosen: Device?, up: Boolean, still: Boolean): DeviceMotion {
    val motion = remember(still) { DeviceMotion(still) }
    LaunchedEffect(motion, chosen, up) { motion.goTo(chosen, up) }
    return motion
}

/** Puts a full size device where [motion] has it. Parts may stick out of it, so the fade uses no off-screen layer. */
internal fun Modifier.deviceAt(motion: DeviceMotion, device: Device): Modifier = this
    .size(device.width.dp, device.height.dp)
    .graphicsLayer {
        val i = device.ordinal
        transformOrigin = TransformOrigin(0f, 0f)
        translationX = motion.x(i) * density
        translationY = motion.y(i) * density
        scaleX = motion.scale(i)
        scaleY = scaleX
        alpha = motion.alpha(i)
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }

/** The air of the page behind everything: a wash of the sky's colours, the sun's way, the horizon and the sun. */
@Composable
internal fun Air(sky: DeviceSky, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val dark = colors.isDark
    Spacer(
        modifier.graphicsLayer { }.drawWithCache {
            val unit = density
            val dashes = Stroke(
                1.5f,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 7f)),
            )
            val ring = Stroke(2.dp.toPx())
            val sunColor = if (dark) Color(0xFFFFD25E) else Color(0xFFF0A41C)
            val wash = Wash(colors.background, dark, 500 * unit)
            onDrawBehind {
                val frame = sky.frame.value
                // Wider windows than the design get the wash and the horizon all the way across.
                val side = size.width
                drawRect(wash.of(frame.top, frame.low), Offset(-side, -size.height), Size(3 * side, size.height * 2))
                val canvas = drawContext.canvas
                canvas.save()
                canvas.scale(unit, unit)
                drawPath(sky.arc, colors.grab, style = dashes)
                canvas.restore()
                drawLine(colors.grab, Offset(-side, 340 * unit), Offset(2 * side, 340 * unit), unit, alpha = 0.5f)
                if (frame.isDay) {
                    val sun = Offset(sky.sunX * unit, sky.sunY * unit)
                    drawCircle(sunColor, 30 * unit, sun, alpha = 0.14f)
                    drawCircle(sunColor, 17 * unit, sun, alpha = 0.9f, style = ring)
                }
            }
        },
    )
}

/** The gradient behind the page, rebuilt only when the sky's colours change. */
private class Wash(private val background: Color, private val dark: Boolean, private val height: Float) {
    private var top = 0
    private var low = 0
    private var brush: Brush? = null

    fun of(skyTop: Int, skyLow: Int): Brush = brush?.takeIf { top == skyTop && low == skyLow }
        ?: Brush.verticalGradient(
            0f to mixed(skyTop, if (dark) 0.3 else 0.2),
            0.66f to mixed(skyLow, if (dark) 0.26 else 0.34),
            0.96f to background,
            startY = 0f,
            endY = height,
        ).also {
            brush = it
            top = skyTop
            low = skyLow
        }

    private fun mixed(color: Int, share: Double): Color {
        val base = android.graphics.Color.argb(background.alpha, background.red, background.green, background.blue)
        return Color(Sky.mix(base, color, share))
    }
}

/** The layers of the sky that a screen shows. Built once; only their colours and places change. */
private class SkyPainter {
    private val backdrop = skyBackdrop()
    private val moon = SkyMoon()
    private val land = SkyLand()
    private val layer = Paint()
    private val glow = Brush.radialGradient(
        0.2f to Color(0x61FFF1C4),
        0.5f to Color(0x29FFF1C4),
        1f to Color(0x00FFF1C4),
        center = Offset.Zero,
        radius = 84f,
    )

    fun DrawScope.draw(frame: SkyFrame, seconds: Float) {
        with(backdrop) { draw(frame, seconds) }
        val pose = frame.moon
        if (frame.moonOn) {
            design {
                val canvas = drawContext.canvas
                canvas.save()
                canvas.translate(pose.x, pose.y)
                layer.alpha = pose.o.coerceIn(0f, 1f)
                canvas.saveLayer(MoonBounds, layer)
                with(moon) { ball(frame, pose) }
                canvas.restore()
                canvas.restore()
            }
        }
        with(land) { draw(frame, frame.day.place.skyline, 1f, groundShade = false) }
        if (frame.moonOn && frame.night > 0f) {
            design {
                translate(pose.x, pose.y) {
                    drawCircle(glow, 84f, Offset.Zero, alpha = (pose.o * frame.moonLit * frame.night).coerceIn(0f, 1f))
                }
            }
        }
    }

    private companion object {
        val MoonBounds = Rect(-30f, -30f, 30f, 30f)
    }
}

/** One sky for the whole page: only the screens of the devices let it through. */
@Composable
internal fun SharedSky(sky: DeviceSky, motion: DeviceMotion, modifier: Modifier = Modifier) {
    val painter = remember { SkyPainter() }
    Spacer(
        modifier.graphicsLayer { }.drawWithCache {
            val unit = density
            val zoomed = Density(unit * ZOOM, fontScale)
            val scope = CanvasDrawScope()
            val whole = Size(WIDTH * ZOOM * unit, BOTTOM * ZOOM * unit)
            val screens = Path()
            onDrawBehind {
                screens.rewind()
                for (device in Device.entries) screens.addScreen(motion, device, unit)
                clipPath(screens) {
                    clipRect(top = SKY_TOP * unit, bottom = (SKY_TOP + SKY_HEIGHT) * unit) {
                        translate(pageX(0f) * unit, pageY(0f) * unit) {
                            drawIntoCanvas { canvas ->
                                scope.draw(zoomed, LayoutDirection.Ltr, canvas, whole) {
                                    with(painter) { draw(sky.frame.value, sky.elapsed.longValue / 1000f) }
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

private fun Path.addScreen(motion: DeviceMotion, device: Device, unit: Float) {
    val i = device.ordinal
    val scale = motion.scale(i) * unit
    val x = motion.x(i) * unit
    val y = motion.y(i) * unit
    val w = device.width * scale
    val h = device.height * scale
    val r = device.corner * scale
    moveTo(x + r, y)
    lineTo(x + w - r, y)
    quadraticTo(x + w, y, x + w, y + r)
    lineTo(x + w, y + h - r)
    quadraticTo(x + w, y + h, x + w - r, y + h)
    lineTo(x + r, y + h)
    quadraticTo(x, y + h, x, y + h - r)
    lineTo(x, y + r)
    quadraticTo(x, y, x + r, y)
    close()
}

/** The case of one device, and its stand. The sun passing near it lights a golden glow round it. */
@Composable
internal fun DeviceFrame(device: Device, sky: DeviceSky, motion: DeviceMotion, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val dark = colors.isDark
    val web = device == Device.WEB
    val shell = if (dark) Color(0xFF2C3860) else Color(0xFF141B38)
    val metal = if (dark) Color(0xFF5D6B98) else Color(0xFFBFC8DA)
    val side = if (web) 2f else 6f
    val top = if (web) 24f else 6f
    val bottom = when {
        web -> 2f
        device == Device.MAC -> 4f
        else -> 6f
    }
    val shape = when {
        device.isPhone -> RoundedCornerShape((device.corner + 6).dp)
        web -> RoundedCornerShape(11.dp, 11.dp, 7.dp, 7.dp)
        device == Device.MAC -> RoundedCornerShape(12.dp, 12.dp, 2.dp, 2.dp)
        else -> RoundedCornerShape(11.dp)
    }
    val rim = when {
        web -> colors.grab
        dark -> Color(0xFF4A5A8C)
        else -> null
    }
    Box(modifier.deviceAt(motion, device)) {
        val width = device.width + 2 * side
        val height = device.height + top + bottom
        val body = Modifier.at(-side, -top, width, height)
        Spacer(
            body
                .dropShadow(shape) {
                    radius = 34.dp.toPx()
                    offset = Offset(0f, 14.dp.toPx())
                    color = Color(0xFF0A1024)
                    alpha = if (dark) 0.5f else 0.24f
                }
                .dropShadow(shape) {
                    radius = 50.dp.toPx()
                    color = Color(0xFFFFBE3C)
                    alpha = 0.6f * sky.warmth(device, motion.goal(device.ordinal))
                },
        )
        if (rim != null) {
            Spacer(Modifier.at(-side - 1.5f, -top - 1.5f, width + 3, height + 3).background(rim, shape))
        }
        Spacer(body.background(if (web) colors.bar else shell, shape))
        when {
            device == Device.MAC -> Spacer(
                Modifier.at(-26f, 180f, 332f, 11f).background(metal, RoundedCornerShape(2.dp, 2.dp, 12.dp, 12.dp)),
            )

            device.soon -> {
                Spacer(Modifier.at(126f, 182f, 28f, 25f).background(metal))
                Spacer(
                    Modifier.at(92f, 206f, 96f, 7f).background(metal, RoundedCornerShape(7.dp, 7.dp, 2.dp, 2.dp)),
                )
            }

            web -> Spacer(Modifier.at(0f, 0f, device.width, device.height).drawBehind { browserBar(colors.selected) })
        }
    }
}

/**
 * A part of a case, given in the device's own design pixels. It may be larger than the screen and stick out of it,
 * which a required size would centre instead.
 */
private fun Modifier.at(x: Float, y: Float, width: Float, height: Float): Modifier = layout { measurable, _ ->
    val part = measurable.measure(Constraints.fixed(width.dp.roundToPx(), height.dp.roundToPx()))
    layout(0, 0) { part.place(x.dp.roundToPx(), y.dp.roundToPx()) }
}

/** The dots and the address field over a browser's window. */
private fun DrawScope.browserBar(field: Color) {
    val unit = density
    drawCircle(BrowserDots.Red, 4 * unit, Offset(14 * unit, -10 * unit))
    drawCircle(BrowserDots.Yellow, 4 * unit, Offset(27 * unit, -10 * unit))
    drawCircle(BrowserDots.Green, 4 * unit, Offset(40 * unit, -10 * unit))
    drawRoundRect(field, Offset(57 * unit, -17 * unit), Size(196 * unit, 14 * unit), CornerRadius(7 * unit))
}

private object BrowserDots {
    val Red = Color(0xFFF0616D)
    val Yellow = Color(0xFFF6BF4F)
    val Green = Color(0xFF5CC46A)
}
