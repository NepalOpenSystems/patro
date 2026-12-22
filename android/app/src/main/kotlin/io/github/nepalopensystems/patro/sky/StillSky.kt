package io.github.nepalopensystems.patro.sky

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.theme.PatroTheme
import io.github.nepalopensystems.patro.theme.ThemePicture
import kotlin.math.max

/** The app's own sky without its path or labels, for widgets and small pictures of a theme. */
internal class StillSky(ceiling: Float) {
    private val backdrop = BrushBackdrop(ceiling)
    private val moon = SkyMoon()
    private val moonPaint = Paint()

    /** Returns the lit part of the moon round the origin, which the sun's path passes behind. */
    fun DrawScope.draw(frame: SkyFrame, picture: ThemePicture? = frame.theme.picture): Path {
        val pose = frame.moon
        with(backdrop) { draw(frame, 0f) }
        if (frame.moonOn) {
            design {
                val canvas = drawContext.canvas
                moonPaint.alpha = pose.o.coerceIn(0f, 1f)
                canvas.saveLayer(Rect(Offset(pose.x, pose.y), 30f), moonPaint)
                translate(pose.x, pose.y) { with(moon) { ball(frame, pose) } }
                canvas.restore()
            }
        }
        with(land) { draw(frame, frame.day.place.skyline, 1f, picture, groundShade = false) }
        return moon.litShape(pose.e)
    }

    private companion object {
        /** Only holds paths, so every picture can share it. */
        val land = SkyLand()
    }
}

/** The part of the 390 by 430 sky that a small picture shows. */
@Immutable
class SkyCrop(val x: Float, val y: Float, val width: Float, val height: Float)

/** A still of [theme]'s sky over [place]. It is redrawn only when [minute] changes. */
@Composable
internal fun SkyPicture(
    theme: PatroTheme,
    place: Place,
    serial: Int,
    crop: SkyCrop,
    minute: () -> Double,
    modifier: Modifier = Modifier,
    showMoon: Boolean = false,
) {
    val day = remember(place, serial) { SkyDay(serial, place) }
    Spacer(
        modifier
            .clipToBounds()
            .graphicsLayer { }
            .drawWithCache {
                val at = minute()
                val night = Sky.colors(day.sun, at).stars
                val (seen, percent) = moonPose(day, at, night, theme.scenery)
                val pose = if (showMoon) seen else seen.copy(o = 0f)
                val frame = SkyFrame(day, at, Double.NaN, pose, pose, percent, theme)
                val sky = StillSky(crop.y)
                // Fills the box, the crop's bottom edge on the box's.
                val scale = max(size.width / crop.width, size.height / crop.height)
                val left = size.width / 2 - (crop.x + crop.width / 2) * scale
                val top = size.height - (crop.y + crop.height) * scale
                val scope = CanvasDrawScope()
                onDrawBehind {
                    translate(left, top) {
                        drawIntoCanvas { canvas ->
                            val stage = Size(WIDTH * scale, BOTTOM * scale)
                            scope.draw(Density(scale), LayoutDirection.Ltr, canvas, stage) { with(sky) { draw(frame) } }
                        }
                    }
                }
            },
    )
}
