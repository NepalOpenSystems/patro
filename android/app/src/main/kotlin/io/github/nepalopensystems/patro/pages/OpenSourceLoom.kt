package io.github.nepalopensystems.patro.pages

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.LocalReduceMotion
import io.github.nepalopensystems.patro.ui.ambientFrames
import io.github.nepalopensystems.patro.ui.blend
import io.github.nepalopensystems.patro.ui.svgPath
import kotlin.math.PI
import kotlin.math.tan

private const val CLOTH_WIDTH = 390f
private const val CELL = 7.5f
private const val ROW_HEIGHT = 9f
private const val CLOTH_BOTTOM = 36f
private const val SHUTTLE_WIDTH = 44f
private const val SHUTTLE_HEIGHT = 14f

/** The design leaves this much room for the status bar; a taller one makes the loom taller by the difference. */
private const val DESIGN_TOP = 44
private const val LOOM_HEIGHT = 300

private val WeaveEasing = CubicBezierEasing(0.4f, 0.1f, 0.4f, 1f)
private val SwayEasing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

private val Ground = Color(0xFF8E1230)
private val Marigold = Color(0xFFF2A81D)
private val ShadeColors = listOf(Marigold, Color(0xFFFBF3E2), Color(0xFF2A1458))

/**
 * The loom at the top of the page. [threads] are the rows people have added, bottom first. The animated values are
 * read only while drawing: [opening] in seconds since the page opened, [pass] from 0 to 1 while the newest thread is
 * being woven.
 */
@Composable
internal fun OpenSourceLoom(
    threads: List<Color>,
    opening: () -> Float,
    pass: () -> Float,
    modifier: Modifier = Modifier,
) {
    val colors = LocalColors.current
    val extra = (LocalMetrics.current.top - DESIGN_TOP.dp).coerceAtLeast(0.dp)
    val loom = if (colors.isDark) {
        blend(colors.background, Color.Black, 0.18)
    } else {
        blend(colors.bar, Color(0xFFF6E9D2), 0.5)
    }
    val warp = if (colors.isDark) Color.White.copy(alpha = 0.13f) else Color(0xFF785028).copy(alpha = 0.2f)
    val veil = remember(colors.isDark, colors.background) {
        val top = if (colors.isDark) colors.background else Color.White.copy(alpha = 0.75f)
        Brush.verticalGradient(listOf(top, top.copy(alpha = 0f)))
    }
    Box(modifier.fillMaxWidth().height(LOOM_HEIGHT.dp + extra).clipToBounds().background(loom)) {
        Box(Modifier.matchParentSize().warp(warp))
        Box(Modifier.align(Alignment.TopCenter).width(CLOTH_WIDTH.dp).fillMaxHeight().cloth(threads, opening, pass))
        Fringe(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).size(CLOTH_WIDTH.dp, 31.dp))
        Box(Modifier.fillMaxWidth().height(110.dp).background(veil))
    }
}

private fun Modifier.warp(color: Color) = drawWithCache {
    val lines = Path()
    var x = 3f
    while (x < size.width / density) {
        lines.moveTo(x, 0f)
        lines.lineTo(x, size.height / density)
        x += 6f
    }
    val stroke = Stroke(1f)
    onDrawBehind { designPixels { drawPath(lines, color, style = stroke) } }
}

/** The woven rows and the shuttle that lays the newest one. */
private fun Modifier.cloth(threads: List<Color>, opening: () -> Float, pass: () -> Float) =
    graphicsLayer().drawWithCache {
        val base = List(DHAKA_BASE_ROWS) { y ->
            DhakaShade.entries.map { shade -> cells { x -> dhakaShade(x, y) == shade } }
        }
        val stripes = cells { x -> x % 6 == 2 }
        val shuttle = svgPath("M0 7C8 0 36 0 44 7 36 14 8 14 0 7z")
        val eye = svgPath("M11 7c5-3 17-3 22 0-5 3-17 3-22 0z")
        val count = DHAKA_BASE_ROWS + threads.size
        val gone = (count - DHAKA_VISIBLE_ROWS).coerceAtLeast(0)
        val floor = size.height / density - CLOTH_BOTTOM
        onDrawBehind {
            designPixels {
                val seconds = opening()
                val passed = pass()
                for (row in gone until count) {
                    val top = floor - (row - gone) * CELL - ROW_HEIGHT
                    val progress = when {
                        row < DHAKA_BASE_ROWS -> dhakaRowProgress(row, seconds)
                        row == count - 1 -> passed
                        else -> 1f
                    }
                    if (progress <= 0f) continue
                    val woven = CLOTH_WIDTH * WeaveEasing.transform(progress)
                    val left = if (dhakaFromRight(row)) CLOTH_WIDTH - woven else 0f
                    clipRect(left, top, left + woven, top + ROW_HEIGHT) {
                        val thread = threads.getOrNull(row - DHAKA_BASE_ROWS)
                        drawRect(thread ?: Ground, Offset(0f, top), Size(CLOTH_WIDTH, ROW_HEIGHT))
                        translate(top = top + 1.5f) {
                            if (thread == null) {
                                base[row].forEachIndexed { shade, path -> drawPath(path, ShadeColors[shade]) }
                            } else {
                                drawPath(stripes, Color.White)
                            }
                        }
                        drawRect(Color.Black, Offset(0f, top + 8.3f), Size(CLOTH_WIDTH, 0.7f), alpha = 0.16f)
                    }
                }
                if (threads.isNotEmpty() && passed < 1f) {
                    val travelled = (CLOTH_WIDTH + SHUTTLE_WIDTH + 6f) * WeaveEasing.transform(passed)
                    val x = if (dhakaFromRight(count - 1)) CLOTH_WIDTH + 6f - travelled else travelled - SHUTTLE_WIDTH
                    val y = floor - (count - 1 - gone) * CELL + 3f - SHUTTLE_HEIGHT
                    translate(x, y) {
                        drawPath(shuttle, Color(0xFF8A4B22))
                        drawPath(eye, threads.last())
                    }
                }
            }
        }
    }

private fun cells(filled: (Int) -> Boolean) = Path().apply {
    for (run in dhakaRuns(filled)) addRect(Rect(run.first * CELL, 0f, (run.last + 1) * CELL, 7f))
}

/** The loose ends under the cloth, swaying while the page is in front. */
@Composable
private fun Fringe(modifier: Modifier = Modifier) {
    val lean = fringeLean()
    Box(
        modifier.graphicsLayer().drawWithCache {
            val crimson = strands(0)
            val gold = strands(1)
            val stroke = Stroke(3f, cap = StrokeCap.Round)
            onDrawBehind {
                designPixels {
                    val canvas = drawContext.canvas
                    canvas.save()
                    canvas.skew(tan(lean.floatValue * PI.toFloat() / 180f), 0f)
                    drawPath(crimson, Ground, style = stroke)
                    drawPath(gold, Marigold, style = stroke)
                    canvas.restore()
                }
            }
        },
    )
}

private fun strands(colour: Int) = Path().apply {
    for (x in 4 + colour * 6 until CLOTH_WIDTH.toInt() step 12) {
        moveTo(x.toFloat(), 0f)
        lineTo(x.toFloat(), 20f + x * 7 % 9)
    }
}

/** The angle of the fringe in degrees: -3 to 3 and back, 4.5 s each way. Zero when animations are off. */
@Composable
private fun fringeLean(): FloatState {
    val still = LocalReduceMotion.current
    val lean = remember(still) { mutableFloatStateOf(if (still) 0f else -3f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(still, lifecycle) {
        if (still) return@LaunchedEffect
        var start = 0L
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            ambientFrames { nanos ->
                if (start == 0L) start = nanos
                val turns = (nanos - start) / 4.5e9 % 2
                val there = (if (turns < 1) turns else 2 - turns).toFloat()
                lean.floatValue = 6f * SwayEasing.transform(there) - 3f
            }
        }
    }
    return lean
}

/** Draws in the design's pixels, which are this app's dp. */
private inline fun DrawScope.designPixels(draw: DrawScope.() -> Unit) = scale(density, Offset.Zero) { draw() }
