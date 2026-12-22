package io.github.nepalopensystems.patro.widget

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.data.Settings
import io.github.nepalopensystems.patro.sky.BOTTOM
import io.github.nepalopensystems.patro.sky.BrushBackdrop
import io.github.nepalopensystems.patro.sky.Craters
import io.github.nepalopensystems.patro.sky.GOLD
import io.github.nepalopensystems.patro.sky.SkyDay
import io.github.nepalopensystems.patro.sky.SkyFrame
import io.github.nepalopensystems.patro.sky.SkyLand
import io.github.nepalopensystems.patro.sky.SkyMoon
import io.github.nepalopensystems.patro.sky.SkyTrack
import io.github.nepalopensystems.patro.sky.design
import io.github.nepalopensystems.patro.sky.moonPose
import io.github.nepalopensystems.patro.ui.BaseText
import io.github.nepalopensystems.patro.ui.Simrik
import io.github.nepalopensystems.patro.ui.patroFonts
import io.github.nepalopensystems.patro.ui.setMoon
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The design's size for each widget, in its own units. [themed] ones take their colours from the wallpaper. */
internal enum class WidgetKind(val width: Float, val height: Float, val themed: Boolean) {
    TODAY(338f, 158f, false),
    DATE(158f, 158f, true),
    SMALL_DATE(158f, 72f, true),
    MOON(158f, 158f, false),
    WEEK(338f, 158f, true),
    WEEK_STRIP(338f, 78f, true),
    MONTH(338f, 354f, true),
    ;

    /** A widget pulled short or tall takes the layout made for that shape. */
    fun fitting(width: Float, height: Float): WidgetKind = when (this) {
        DATE, SMALL_DATE -> if (height / width < 0.7f) SMALL_DATE else DATE
        WEEK, WEEK_STRIP -> if (height / width < 0.36f) WEEK_STRIP else WEEK
        else -> this
    }
}

internal class WidgetColors(
    val background: Color,
    val ink: Color,
    val soft: Color,
    val accent: Color,
    val gold: Color,
    val today: Color,
) {
    companion object {
        private val light = WidgetColors(
            background = Color.White,
            ink = Color(0xFF16213E),
            soft = Color(0xFF56617F),
            accent = Simrik,
            gold = Color(0xFF8A5A00),
            today = Simrik,
        )
        private val dark = WidgetColors(
            background = Color(0xFF141D40),
            ink = Color.White,
            soft = Color(0xFFAEB9DC),
            accent = Color(0xFFFF8A98),
            gold = Color(0xFFFFD25E),
            today = Simrik,
        )

        fun of(context: Context, isDark: Boolean): WidgetColors = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> wallpaper(context, isDark)
            isDark -> dark
            else -> light
        }

        /** Light widgets are all in the wallpaper's colours. Dark ones take only today's. */
        @RequiresApi(Build.VERSION_CODES.S)
        private fun wallpaper(context: Context, isDark: Boolean): WidgetColors {
            val strong = Color(context.getColor(android.R.color.system_accent1_600))
            if (isDark) return with(dark) { WidgetColors(background, ink, soft, accent, gold, strong) }
            return WidgetColors(
                background = Color(context.getColor(android.R.color.system_accent1_100)),
                ink = Color(context.getColor(android.R.color.system_accent1_900)),
                soft = Color(context.getColor(android.R.color.system_accent2_600)),
                accent = strong,
                gold = strong,
                today = strong,
            )
        }
    }
}

/**
 * Draws widgets into bitmaps, after design/Widget.dc.html. A launcher cannot show the app's fonts or its sky, so each
 * widget is one picture. Lengths are the design's units; a bigger widget gets the same layout, scaled and spread out.
 */
internal class WidgetArt(context: Context, private val settings: Settings, private val content: WidgetContent) {
    private val fonts = patroFonts(settings.font, content.isNepali)
    private val measurer =
        TextMeasurer(
            createFontFamilyResolver(context),
            LocaleList(context.resources.configuration.locales.toLanguageTags()),
            Density(1f),
            LayoutDirection.Ltr,
            cacheSize = 0,
        )

    /** [width] and [height] are in pixels. */
    fun draw(kind: WidgetKind, width: Int, height: Int, colors: WidgetColors): Bitmap {
        val shape = kind.fitting(width.toFloat(), height.toFloat())
        val bitmap = createBitmap(width, height)
        val unit = min(width / shape.width, height / shape.height)
        val area = Size(width / unit, height / unit)
        val canvas = Canvas(bitmap.asImageBitmap())
        if (shape == WidgetKind.TODAY) sky(canvas, unit, area)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(width.toFloat(), height.toFloat())) {
            scale(unit, Offset.Zero) {
                if (shape.themed) drawRect(colors.background, size = area)
                when (shape) {
                    WidgetKind.TODAY -> today(area)
                    WidgetKind.DATE -> date(area, colors)
                    WidgetKind.SMALL_DATE -> smallDate(area, colors)
                    WidgetKind.MOON -> moon(area)
                    WidgetKind.WEEK -> week(area, colors)
                    WidgetKind.WEEK_STRIP -> weekStrip(area, colors)
                    WidgetKind.MONTH -> month(area, colors)
                }
                if (shape != WidgetKind.MOON) roundCorners(area, if (shape == WidgetKind.SMALL_DATE) 36f else 28f)
            }
        }
        return bitmap
    }

    private fun DrawScope.roundCorners(area: Size, radius: Float) {
        val outside = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(-1f, -1f, area.width + 1, area.height + 1))
            addRoundRect(RoundRect(Rect(Offset.Zero, area), CornerRadius(min(radius, area.height / 2))))
        }
        drawPath(outside, Color.Black, blendMode = BlendMode.Clear)
    }

    // Today

    /** The app's own sky, still and without its labels, cropped so that the land runs along the bottom. */
    private fun sky(canvas: Canvas, unit: Float, area: Size) {
        val density = unit * WidgetKind.TODAY.width / SKY_WIDTH
        val ceiling = SKY_BOTTOM - area.height * unit / density
        val day = SkyDay(content.day.serial, content.home)
        val minute = content.moment.minute
        val (sighted, percent) = moonPose(day, minute, Sky.colors(day.sun, minute).stars)
        // The moon stays clear of the text: it fades outside the gap between the two dates.
        val room = minOf(sighted.x - 172f, sighted.y - ceiling - 26f, 250f - sighted.x)
        val pose = sighted.copy(o = sighted.o * (room / 10f).coerceIn(0f, 1f))
        val frame = SkyFrame(day, minute, Double.NaN, pose, pose, percent)
        val ball = SkyMoon()
        val track = SkyTrack(measurer, fonts.text, settings.language)
        val size = Size(area.width * unit, (BOTTOM - ceiling) * density)
        CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, canvas, size) {
            with(BrushBackdrop(ceiling)) { draw(frame, 0f) }
            if (frame.moonOn) {
                design {
                    val alpha = Paint().apply { alpha = pose.o.coerceIn(0f, 1f) }
                    canvas.saveLayer(Rect(Offset(pose.x, pose.y), 30f), alpha)
                    translate(pose.x, pose.y) { with(ball) { ball(frame, pose) } }
                    canvas.restore()
                }
            }
            with(SkyLand()) { draw(frame, day.place.skyline, 1f) }
            design {
                with(track) { dayPath(frame, ball.litShape(pose.e)) }
                if (frame.isDay) drawCircle(Color(GOLD), 22f, Offset(frame.sunX, frame.sunY), 0.28f)
            }
            if (frame.isDay) with(track) { drawSun(frame, false, 0f) }
        }
    }

    private fun DrawScope.today(area: Size) {
        val right = area.width - 16f
        val number = text(content.big, 16f, 9f, 50f, 52f, Color.White, FontWeight.SemiBold)
        val x = 16f + number + 9f
        text(content.monthYear, x, 17f, 16f, 18f, Color.White, FontWeight.SemiBold)
        text(content.weekday, x, 35f, 14f, 18f, Color.White)
        val rows = listOf(content.otherDate to 16f, content.tithi to 14f).filter { it.first.isNotEmpty() }
        rows.forEachIndexed { i, (line, size) ->
            val weight = if (size == 16f) FontWeight.SemiBold else FontWeight.Normal
            text(line, right, 17f + 18 * i, size, 18f, Color.White, weight, Side.RIGHT)
        }
        val bottom = area.height - 25f
        text(content.sunrise, 16f, bottom, 14f, 20f, Color.White, FontWeight.SemiBold)
        text(content.sunset, right, bottom, 14f, 20f, Color.White, FontWeight.SemiBold, Side.RIGHT)
    }

    // Date

    private fun DrawScope.date(area: Size, colors: WidgetColors) {
        text(content.big, 16f, 12f, 68f, 70f, colors.accent, FontWeight.SemiBold)
        // On the big number's baseline
        text(content.small, area.width - 16, 24.5f, 30f, 70f, colors.soft, FontWeight.Medium, Side.RIGHT)
        val room = area.width - 32
        val lines = if (content.tithi.isEmpty()) 1 else 2
        val top = area.height - 14 - 19 * lines
        val line = "${content.month}, ${content.weekday}"
        text(line, 16f, top, 15f, 19f, colors.ink, FontWeight.SemiBold, room = room)
        text(content.tithi, 16f, top + 19, 14f, 18f, colors.soft, room = room)
    }

    private fun DrawScope.smallDate(area: Size, colors: WidgetColors) {
        val middle = area.height / 2
        val x = 16 + text(content.big, 16f, middle - 25, 46f, 50f, colors.accent, FontWeight.SemiBold) + 11
        val room = area.width - x - 14
        val line = listOf(content.month, content.otherShort).filter { it.isNotEmpty() }.joinToString(", ")
        val top = if (content.tithi.isEmpty()) middle - 9 else middle - 18
        text(line, x, top, 15f, 18f, colors.ink, FontWeight.SemiBold, room = room)
        text(content.tithi, x, top + 18, 14f, 18f, colors.soft, room = room)
    }

    // Moon

    private fun DrawScope.moon(area: Size) = translate(area.width / 2, area.height / 2) {
        val scallops = Path().apply {
            for (i in 0..360) {
                val angle = i * PI / 180
                val r = 74.5 + 4.5 * cos(angle * 12)
                val x = (r * cos(angle)).toFloat()
                val y = (r * sin(angle)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(scallops, Brush.verticalGradient(listOf(Color(0xFF101B40), Color(0xFF34498F)), -79f, 79f))
        val elongation = content.running.elongation
        val lit = (1 - cos(elongation * PI / 180)) / 2
        translate(0f, -14f) {
            scale(1.3f, Offset.Zero) {
                val glow = Color(0xFFFFF1C4)
                drawCircle(
                    Brush.radialGradient(
                        0.35f to glow.copy(alpha = (0.4 * lit).toFloat()),
                        1f to glow.copy(alpha = 0f),
                        center = Offset.Zero,
                        radius = 44f,
                    ),
                    44f,
                    Offset.Zero,
                )
                val shape = Path().apply { setMoon(elongation.coerceIn(0.5, 359.5), 21f) }
                drawPath(shape, Color(0xFFFFEDBD))
                clipPath(shape) {
                    for (i in Craters.indices step 3) {
                        drawCircle(Color(0xFFE6CE93), Craters[i + 2], Offset(Craters[i], Craters[i + 1]))
                    }
                }
            }
        }
        text(content.runningTithi, 0f, 33f, 19f, 22f, Color.White, FontWeight.SemiBold, Side.MIDDLE, 96f)
    }

    // Week and month

    private fun DrawScope.week(area: Size, colors: WidgetColors) {
        val next = content.nextHoliday()
        val spare = area.height - if (next == null) 131f else 158f
        val row = 50 + (spare / 2).coerceAtMost(14f)
        val top = 14 + (area.height - (if (next == null) 81f else 108f) - row) / 2
        val right = area.width - 18
        text(content.monthYear, 18f, top, 17f, 22f, colors.ink, FontWeight.SemiBold)
        if (settings.showSecondDate) {
            text(content.otherMonthYear, right, top, 13f, 22f, colors.soft, side = Side.RIGHT)
        }
        grid(content.weekCells(), Rect(12f, top + 28, area.width - 12, top + 45 + row), row, colors)
        if (next == null) return
        val (name, away) = next
        val line = top + 45 + row + 9
        val width = text(away, right, line, 13f, 18f, colors.soft, side = Side.RIGHT)
        text(name, 18f, line, 13f, 18f, colors.accent, FontWeight.SemiBold, room = right - width - 28)
    }

    private fun DrawScope.weekStrip(area: Size, colors: WidgetColors) {
        val row = 46 + (area.height - 78).coerceAtMost(14f)
        val top = (area.height - 17 - row) / 2
        grid(content.weekCells(), Rect(8f, top, area.width - 8, top + 17 + row), row, colors)
    }

    private fun DrawScope.month(area: Size, colors: WidgetColors) {
        val right = area.width - 18
        val x = 18 + text(content.big, 18f, 12f, 44f, 46f, colors.accent, FontWeight.SemiBold) + 9
        text(content.monthYear, x, 16.5f, 17f, 20f, colors.ink, FontWeight.SemiBold)
        text(content.weekday, x, 36.5f, 13f, 17f, colors.soft)
        text(content.otherDate, right, 16.5f, 17f, 20f, colors.ink, FontWeight.SemiBold, Side.RIGHT)
        text(content.tithi, right, 36.5f, 13f, 17f, colors.soft, side = Side.RIGHT)
        val cells = content.monthCells()
        val row = (area.height - 86) / (cells.size / 7)
        grid(cells, Rect(12f, 64f, area.width - 12, area.height - 5), row, colors)
    }

    private fun DrawScope.grid(cells: List<WidgetCell?>, bounds: Rect, row: Float, colors: WidgetColors) {
        val column = bounds.width / 7
        content.weekdays.forEachIndexed { i, name ->
            val color = if (i == 6) colors.accent else colors.soft
            val centre = bounds.left + column * (i + 0.5f)
            text(name, centre, bounds.top, 12f, 17f, color, FontWeight.Medium, Side.MIDDLE, column)
        }
        cells.forEachIndexed { i, cell ->
            val at = Offset(bounds.left + column * (i % 7), bounds.top + 17 + row * (i / 7))
            if (cell != null) cell(cell, Rect(at, Size(column, row)), colors)
        }
    }

    private fun DrawScope.cell(cell: WidgetCell, box: Rect, colors: WidgetColors) {
        if (cell.today) drawRoundRect(colors.today, box.topLeft, box.size, CornerRadius(13f))
        val fade = if (cell.inMonth) 1f else 0.4f
        fun shade(color: Color) = if (cell.today) Color.White else color.copy(alpha = fade)
        val number = measure(cell.big, if (box.height > 44) 19f else 17f, FontWeight.SemiBold)
        val other = measure(cell.small, 11f, FontWeight.Medium)
        val top = box.center.y - if (cell.tithi.isEmpty()) 10.5f else 17f
        val baseline = top + 10.5f + number.layoutInput.style.fontSize.value * 0.33f
        val gap = if (cell.small.isEmpty()) 0f else 2f
        val left = box.center.x - (number.size.width + gap + other.size.width) / 2
        val ink = shade(if (cell.dayOff) colors.accent else colors.ink)
        put(number, left, baseline, ink)
        put(other, left + number.size.width + gap, baseline, shade(if (cell.dayOff) colors.accent else colors.soft))
        text(
            cell.tithi,
            box.center.x,
            top + 21,
            11f,
            13f,
            shade(if (cell.keyTithi) colors.gold else colors.soft),
            if (cell.keyTithi) FontWeight.SemiBold else FontWeight.Normal,
            Side.MIDDLE,
            box.width - 2,
            fonts.narrow,
        )
    }

    // Text

    private enum class Side { LEFT, MIDDLE, RIGHT }

    /** One line in a box [line] tall whose top is [y]. Shrinks to fit [room]. Returns the width. */
    private fun DrawScope.text(
        text: String,
        x: Float,
        y: Float,
        size: Float,
        line: Float,
        color: Color,
        weight: FontWeight = FontWeight.Normal,
        side: Side = Side.LEFT,
        room: Float = Float.MAX_VALUE,
        family: FontFamily = fonts.text,
    ): Float {
        if (text.isEmpty()) return 0f
        var layout = measure(text, size, weight, family)
        if (layout.size.width > room) layout = measure(text, size * room / layout.size.width, weight, family)
        val width = layout.size.width.toFloat()
        val left = when (side) {
            Side.LEFT -> x
            Side.MIDDLE -> x - width / 2
            Side.RIGHT -> x - width
        }
        put(layout, left, y + line / 2 + size * 0.33f, color)
        return width
    }

    private fun measure(text: String, size: Float, weight: FontWeight, family: FontFamily = fonts.text) =
        measurer.measure(
            text,
            BaseText.merge(TextStyle(fontSize = size.sp, fontWeight = weight, fontFamily = family)),
            softWrap = false,
            maxLines = 1,
        )

    private fun DrawScope.put(layout: TextLayoutResult, left: Float, baseline: Float, color: Color) =
        drawText(layout, color, Offset(left, baseline - layout.firstBaseline))

    private companion object {
        /** How much of the sky picture the design's 338 wide widget shows, and where that ends. */
        const val SKY_WIDTH = 480f
        const val SKY_BOTTOM = 370.4f
    }
}
