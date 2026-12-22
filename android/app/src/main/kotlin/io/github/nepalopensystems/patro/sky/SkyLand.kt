package io.github.nepalopensystems.patro.sky

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.calendar.Skyline
import io.github.nepalopensystems.patro.theme.Placement
import io.github.nepalopensystems.patro.theme.Scenery
import io.github.nepalopensystems.patro.theme.ThemePicture
import io.github.nepalopensystems.patro.ui.svgPath
import kotlin.math.max

/** From here on a picture reaches both edges of the sky, so its sides need no fading. */
private const val FULL_WIDTH = 388f

/** Mountains or far hills, the near hill, the ground and the town. The paths are parsed once. */
internal class SkyLand {
    private val mountains = svgPath(
        "M-400 324V300l40-14 46-22 38 24 44-18 52-30 40 32 38-14 42 20 36-10 24-14 30-28 14 6 12-14 20 30 26 10 " +
            "34-34 24-22 12 9 10-7 26 38 30 8 34-26 28-20 30 32 26 8 32-24 40 26 50-20 48 24 60-26 60 30 80-14V324z",
    )
    private val snowShade = svgPath(
        "M66 258l20 30 26 10-30 26H40l24-34zM182 242l26 38 30 8-22 36h-60l28-40-4-18zM290 242l30 32 26 8-10 42h-60l20-46z",
    )
    private val farHills = svgPath(
        "M-400 324v-34c60-20 120 2 190-8s110-28 170-16 80 14 150 2 90-26 160-12 90 16 150 4 110-10 370 8v56z",
    )
    private val hill = svgPath(
        "M-400 324v-14c80-18 130 6 200-6s120-16 190-2 70-18 130-14 70 18 130 8 80-22 140-8 90 12 150 0 120-8 250 6v30z",
    )
    private val kathmandu = svgPath(
        "M20 324v-10h52v10zM27 314v-9h38v9zM18 306l12-9h32l12 9zM33 298v-8h26v8zM25 291l11-8h20l11 8z " +
            "M38 284v-7h16v7zM31 278l9-7h12l9 7zM45 272v-11h2v11z " +
            "M318 324v-7h58v7zM325 317c0-22 44-22 44 0zM339 301v-9h16v9zM340 292l7-22 7 22zM346 271v-9h2v9z",
    )
    private val bridge = svgPath(
        "M250 324C276 254 356 254 382 324h-7C351 264 281 264 257 324zM240 307h150v5H240zM246 294h9v32h-9z " +
            "M377 294h9v32h-9z",
    )
    private val cables = svgPath(
        "M272 285v24M285 275v34M298 270v39M311 267v42M324 267v42M337 270v39M350 276v33M362 286v23",
    )
    private val shells = svgPath(
        "M8 324v-9h84v9zM14 316c1-16 9-27 22-33 3 13 1 25-6 33zM32 316c2-23 14-37 31-43 3 18 0 33-10 43z " +
            "M56 316c2-17 10-27 23-32 3 13 1 24-6 32z",
    )
    private val gulf = svgPath(
        "M24 324v-30c18 3 27 14 29 30zM22 324v-52h2.500v52zM58 324v-22h12v22zM74 324v-34h9v34z " +
            "M322 324v-14l4-4v-20l4-5v-19l3-5v-17l1.500-14 1.500 14v17l3 5v19l4 5v20l4 4v14z " +
            "M356 324v-26h11v26zM371 324v-16h12v16zM304 324v-15h11v15z",
    )
    private val city = svgPath(
        "M8 324v-22h12v22zM23 324v-38h13v38zM39 324v-29l7-8 7 8v29zM56 324v-19h14v19zM73 324v-30h9v30z " +
            "M312 324v-20h12v20zM327 324v-36h11v36zM341 324v-48h4v-8h2v8h4v48zM355 324v-31h12v31zM370 324v-18h13v18z",
    )
    private val cableStroke = Stroke(1.6f)

    /**
     * [from] is the skyline that [fade] leaves behind. [picture] is the theme's own picture. A still picture of the sky
     * has no labels on its ground, so it needs no [groundShade] over the picture's foot.
     */
    fun DrawScope.draw(
        frame: SkyFrame,
        from: Skyline,
        fade: Float,
        picture: ThemePicture? = frame.theme.picture,
        groundShade: Boolean = true,
    ) = design {
        val art = SceneryArt.of(frame.theme.scenery)
        if (art != null) {
            for (layer in art.back) with(layer) { draw(frame) }
            ground(Color(frame.land))
            for (layer in art.front) with(layer) { draw(frame) }
            return@design
        }
        val plain = frame.theme.scenery == Scenery.HILLS
        val to = if (plain) Skyline.CITY else frame.day.place.skyline
        val new = if (from == to || plain) 1f else fade
        val old = if (new == 1f) to else from
        if (new < 1f) behind(frame, old, 1f)
        behind(frame, to, new)
        if (picture != null && !picture.at.inFront) picture(picture, frame)
        drawPath(hill, Color(Sky.mix(frame.land, frame.low, 0.32)))
        val land = Color(frame.land)
        ground(land)
        if (!plain) {
            if (new < 1f) town(old, land, 1f - new)
            town(to, land, new)
        }
        if (picture != null && picture.at.inFront) {
            picture(picture, frame)
            if (groundShade) shade(land)
        }
    }

    private fun DrawScope.ground(color: Color) {
        val left = minOf(-400f, WIDTH / 2 - size.width / density / 2)
        drawRect(color, Offset(left, HORIZON), Size(max(1190f, WIDTH - 2 * left), 130f))
    }

    /** Keeps the labels on the ground readable over a picture. */
    private fun DrawScope.shade(land: Color) {
        val left = minOf(-400f, WIDTH / 2 - size.width / density / 2)
        val brush = Brush.verticalGradient(
            0f to land.copy(alpha = 0f),
            0.24f to land.copy(alpha = 0.66f),
            1f to land.copy(alpha = 0.8f),
            startY = 316f,
            endY = 456f,
        )
        drawRect(brush, Offset(left, 316f), Size(max(1190f, WIDTH - 2 * left), 140f))
    }

    /** Dims with the sky at night. Soft edges let a photo melt into it. */
    private fun DrawScope.picture(picture: ThemePicture, frame: SkyFrame) {
        val image = picture.image
        val at = picture.at
        val box = Rect(Offset(at.x - at.width / 2, at.y - at.width / image.width * image.height / 2), at.size(image))
        val light = 1 - 0.5f * frame.night
        val tint = ColorMatrix().apply { setToSaturation(1 - 0.25f * frame.night) }
        for (row in 0 until 3) for (column in 0 until 3) tint[row, column] *= light
        val canvas = drawContext.canvas
        if (at.softEdges) canvas.saveLayer(box, Paint())
        translate(box.left, box.top) {
            scale(at.width / image.width, Offset.Zero) {
                drawImage(image, colorFilter = ColorFilter.colorMatrix(tint))
            }
        }
        if (at.softEdges) {
            val down = Brush.verticalGradient(
                0f to Color.Transparent,
                0.45f to Color.Black,
                startY = box.top,
                endY = box.bottom,
            )
            drawRect(down, box.topLeft, box.size, blendMode = BlendMode.DstIn)
            if (at.width < FULL_WIDTH) {
                val across = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.12f to Color.Black,
                    0.88f to Color.Black,
                    1f to Color.Transparent,
                    startX = box.left,
                    endX = box.right,
                )
                drawRect(across, box.topLeft, box.size, blendMode = BlendMode.DstIn)
            }
            canvas.restore()
        }
    }

    private fun Placement.size(image: ImageBitmap) = Size(width, width / image.width * image.height)

    private fun DrawScope.behind(frame: SkyFrame, skyline: Skyline, alpha: Float) {
        if (skyline != Skyline.KATHMANDU) {
            drawPath(farHills, Color(Sky.mix(frame.low, frame.top, 0.3)), alpha)
            return
        }
        val moonlit = Sky.mix(
            0xFF5F70A6.toInt(),
            0xFFA9B8E4.toInt(),
            if (frame.moonSeen) frame.moonLit.toDouble() else 0.0,
        )
        val snow = Sky.mix(frame.low, if (frame.night > 0.5f) moonlit else WHITE, 0.6)
        drawPath(mountains, Color(snow), alpha)
        drawPath(snowShade, Color(Sky.mix(frame.low, frame.top, 0.4)), 0.7f * alpha)
    }

    private fun DrawScope.town(skyline: Skyline, land: Color, alpha: Float) {
        when (skyline) {
            Skyline.KATHMANDU -> drawPath(kathmandu, land, alpha)

            Skyline.SYDNEY -> {
                drawPath(bridge, land, alpha)
                drawPath(cables, land, alpha, cableStroke)
                drawPath(shells, land, alpha)
            }

            Skyline.GULF -> drawPath(gulf, land, alpha)

            Skyline.CITY -> drawPath(city, land, alpha)
        }
    }
}
