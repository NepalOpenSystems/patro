package io.github.nepalopensystems.patro.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

/** Text in the chosen font. Sizes are the design's pixels. */
@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 16.sp,
    lineHeight: TextUnit = size * 1.3f,
    weight: FontWeight = FontWeight.Normal,
    color: Color = LocalColors.current.ink,
    family: FontFamily = LocalFonts.current.text,
    align: TextAlign = TextAlign.Unspecified,
    maxLines: Int = 1,
    autoSize: TextAutoSize? = null,
) {
    val style = remember(size, lineHeight, weight, color, family, align) {
        BaseText.merge(
            TextStyle(
                color = color,
                fontSize = size,
                lineHeight = lineHeight,
                fontWeight = weight,
                fontFamily = family,
                textAlign = align,
            ),
        )
    }
    BasicText(
        text = text,
        modifier = if (maxLines == 1) modifier.opticalLine(size, lineHeight) else modifier,
        style = style,
        maxLines = maxLines,
        softWrap = maxLines > 1,
        overflow = if (maxLines > 1) TextOverflow.Ellipsis else TextOverflow.Visible,
        autoSize = autoSize,
    )
}

/**
 * Makes one line of text exactly [lineHeight] tall with its digits in the middle, in every font. By default tall
 * Devanagari glyphs stretch the line and push the text off centre.
 */
private fun Modifier.opticalLine(size: TextUnit, lineHeight: TextUnit) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val height = constraints.constrainHeight(lineHeight.roundToPx())
    val baseline = placeable[FirstBaseline]
    val target = (height / 2f + size.toPx() * 0.33f).roundToInt()
    layout(placeable.width, height, mapOf(FirstBaseline to target)) { placeable.place(0, target - baseline) }
}

/** A line icon from SVG path data drawn on a [viewport] sized square, as in the design. */
@Composable
fun LineIcon(
    path: String,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    viewport: Float = 24f,
    stroke: Float = 2f,
) {
    val shape = remember(path) { svgPath(path) }
    Canvas(modifier.size(size)) {
        scale(this.size.width / viewport, Offset.Zero) {
            drawPath(shape, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

fun svgPath(data: String): Path = PathParser().parsePathString(data).toPath()

/** The lit part of the moon at [elongation] degrees, in a circle of [radius] round the origin. */
fun Path.setMoon(elongation: Double, radius: Float) {
    rewind()
    val c = cos(elongation * PI / 180)
    val waxing = elongation < 180
    val rx = maxOf(0.01f, (abs(c) * radius).toFloat())
    arcTo(Rect(-radius, -radius, radius, radius), -90f, if (waxing) 180f else -180f, true)
    arcTo(Rect(-rx, -radius, rx, radius), 90f, if ((c > 0) == waxing) -180f else 180f, false)
    close()
}

/** A small moon showing its phase. [stroke] is the rim. */
@Composable
fun MoonIcon(elongation: Double, size: Dp, modifier: Modifier = Modifier, craters: Boolean = false) {
    val colors = LocalColors.current
    val lit = remember { Path() }
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2 - 0.5.dp.toPx()
        lit.setMoon(elongation, r)
        drawContext.transform.translate(center.x, center.y)
        drawCircle(colors.moonOff, r, Offset.Zero)
        drawPath(lit, colors.moonOn)
        if (craters) {
            val u = r / 33
            drawCircle(colors.moonOff, 7 * u, Offset(-9 * u, -10 * u), alpha = 0.13f)
            drawCircle(colors.moonOff, 9 * u, Offset(8 * u, 4 * u), alpha = 0.13f)
            drawCircle(colors.moonOff, 4 * u, Offset(-7 * u, 14 * u), alpha = 0.13f)
        }
        drawCircle(colors.moonRim, r, Offset.Zero, style = Stroke(1.dp.toPx()))
        drawContext.transform.translate(-center.x, -center.y)
    }
}

/** The one main action of a card or page. */
@Composable
fun MainButton(
    text: String,
    modifier: Modifier = Modifier,
    height: Dp = 54.dp,
    size: TextUnit = 18.sp,
    background: Color = LocalColors.current.button,
    color: Color = Color.White,
    icon: String? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .height(height)
            .pressable(dip = 0.97f, onClick = onClick)
            .background(background, RoundedCornerShape(minOf(height / 3, 24.dp)))
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) LineIcon(icon, color, size = 22.dp)
            Label(
                text,
                size = size,
                weight = FontWeight.SemiBold,
                color = color,
                align = TextAlign.Center,
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = size),
            )
        }
    }
}
