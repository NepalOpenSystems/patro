package io.github.nepalopensystems.patro.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.sky.SkyDay
import io.github.nepalopensystems.patro.sky.SkyFrame
import io.github.nepalopensystems.patro.sky.StillSky
import io.github.nepalopensystems.patro.sky.SunPath
import io.github.nepalopensystems.patro.sky.design
import io.github.nepalopensystems.patro.sky.moonPose
import io.github.nepalopensystems.patro.theme.Placement
import io.github.nepalopensystems.patro.theme.ThemeMaker
import io.github.nepalopensystems.patro.ui.Dates
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.LocalReduceMotion
import io.github.nepalopensystems.patro.ui.pressable
import kotlin.math.max

/** The design's sky is this high. The rounded edge of the panel covers its foot. */
private const val SKY = 430f
private val PanelEdge = 22.dp
private val Glass = Color(0x470A1436)

/** The sky with the picture in it, which fingers move and resize. */
@Composable
internal fun ThemeStage(state: PatroState, pick: () -> Unit, modifier: Modifier = Modifier) {
    val maker = state.maker
    val metrics = LocalMetrics.current
    BoxWithConstraints(modifier.clipToBounds(), contentAlignment = Alignment.TopCenter) {
        val stage = maxHeight
        StageSky(state)
        if (stage >= 300.dp) {
            Dates(state, Modifier.width(390.dp).offset(y = metrics.top + 66.dp))
        }
        Box(Modifier.width(390.dp).fillMaxSize()) {
            when {
                maker.image == null -> AddPicture(state, pick)
                maker.tab == ThemeMaker.Tab.PICTURE -> PictureHandles(state, stage, metrics.top + 58.dp)
            }
            BackButton(state, Glass, Modifier.offset(10.dp, metrics.top + 6.dp), Color.White) { leave(state) }
            if (maker.image != null) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset((-14).dp, metrics.top + 6.dp)
                        .height(48.dp)
                        .pressable { state.startPeek() }
                        .background(Glass, RoundedCornerShape(24.dp))
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Label(
                        state.text("पात्रोमा हेर्नुहोस्", "See in the app"),
                        weight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
            Hint(state)
        }
        Spacer(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(PanelEdge)
                .background(
                    LocalColors.current.background,
                    RoundedCornerShape(topStart = PanelEdge, topEnd = PanelEdge),
                ),
        )
    }
}

@Composable
private fun StageSky(state: PatroState) {
    val maker = state.maker
    val home = state.home
    val serial = home.local(state.now).serial
    val day = remember(home, serial) { SkyDay(serial, home) }
    val sky = remember { StillSky(0f) }
    val path = remember { SunPath() }
    // Worked out again for a new time or colour, not while the picture is dragged.
    val frame by remember(day) {
        derivedStateOf {
            val theme = maker.worn
            val at = maker.minute
            val (pose, percent) = moonPose(day, at, Sky.colors(day.sun, at).stars, theme.scenery)
            SkyFrame(day, at, Double.NaN, pose, pose, percent, theme)
        }
    }
    Canvas(Modifier.fillMaxSize().graphicsLayer { }) {
        val now = frame
        val litMoon = with(sky) { draw(now, maker.picture) }
        if (maker.image != null) {
            design {
                with(path) {
                    dayPath(now, litMoon)
                    sun(now)
                }
            }
        }
    }
}

@Composable
private fun BoxScope.AddPicture(state: PatroState, pick: () -> Unit) {
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .offset(y = (-86).dp)
            .size(200.dp, 128.dp)
            .pressable(dip = 0.96f, onClick = pick)
            .background(Color(0x6B0A1436), RoundedCornerShape(26.dp))
            .drawBehind {
                val dash = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 6.dp.toPx()))
                drawRoundRect(
                    Color.White,
                    cornerRadius = CornerRadius(26.dp.toPx()),
                    style = Stroke(2.dp.toPx(), pathEffect = dash),
                )
            },
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LineIcon(
            "M12 16V4.5M7 9l5-5 5 5M4.5 15.5V18a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2v-2.5",
            Color.White,
            size = 34.dp,
        )
        Label(
            if (state.maker.isReading) {
                state.text("तस्बिर खुल्दैछ", "Opening the picture")
            } else {
                state.text("तस्बिर राख्नुहोस्", "Add a picture")
            },
            size = 18.sp,
            weight = FontWeight.Bold,
            color = Color.White,
        )
    }
}

@Composable
private fun BoxScope.Hint(state: PatroState) {
    val maker = state.maker
    val isBehindDate by remember(maker) {
        derivedStateOf {
            val image = maker.image
            val at = maker.draft
            image != null && !at.softEdges && at.x + at.width * 0.4f > 20 &&
                at.y - at.width / image.width * image.height / 2 < 168
        }
    }
    val text = when {
        maker.image == null || maker.tab != ThemeMaker.Tab.PICTURE -> return

        !maker.moved -> state.text(
            "तान्दा सर्छ, कुनाबाट ठूलो सानो हुन्छ",
            "Drag to move, pull a corner to resize",
        )

        isBehindDate -> state.text("तस्बिर मितिको पछाडि पर्‍यो", "The picture is behind the date")

        else -> return
    }
    Label(
        text,
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = PanelEdge + 6.dp),
        size = 14.5.sp,
        lineHeight = 20.sp,
        color = Color.White,
        align = TextAlign.Center,
    )
}

/** The frame round the picture. Its corners stay in sight even when the picture reaches past the screen. */
private class Frame(val box: Rect, seen: Rect) {
    private val left = maxOf(box.left, minOf(seen.left, box.right))
    private val right = minOf(box.right, maxOf(seen.right, box.left))
    private val top = maxOf(box.top, minOf(seen.top, box.bottom))
    private val bottom = minOf(box.bottom, maxOf(seen.bottom, box.top))
    val corners = listOf(Offset(left, top), Offset(right, top), Offset(left, bottom), Offset(right, bottom))
}

private const val CORNER_REACH = 26f

/** One finger moves the picture, two pinch it, and a corner resizes it round its middle. */
@Composable
private fun PictureHandles(state: PatroState, stage: Dp, seenFrom: Dp) {
    val maker = state.maker
    val still = LocalReduceMotion.current
    val accent = LocalColors.current.accent
    val march = remember { Animatable(0f) }
    val nudge = remember { Animatable(0f) }
    LaunchedEffect(still) {
        while (!still) {
            march.snapTo(0f)
            march.animateTo(1f, tween(1600, easing = LinearEasing))
        }
    }
    LaunchedEffect(maker.draft.picture) {
        if (still || maker.moved) return@LaunchedEffect
        nudge.animateTo(
            0f,
            keyframes {
                durationMillis = 3000
                delayMillis = 700
                1f at 450
                -0.7f at 975
                0f at 1500
                1f at 1950
                -0.7f at 2475
            },
        )
    }
    // What lies above the design's sky on a tall phone.
    val above by rememberUpdatedState(stage.value - SKY)
    val seen by rememberUpdatedState(Rect(14f, seenFrom.value - above, 376f, SKY - PanelEdge.value - 14))
    fun frame(): Frame? {
        val image = maker.image ?: return null
        val at = maker.draft
        val size = Size(at.width, at.width / image.width * image.height)
        return Frame(Rect(Offset(at.x - size.width / 2, at.y - size.height / 2), size), seen)
    }
    val label = state.text("तान्दा सर्छ, कुनाबाट ठूलो सानो हुन्छ", "Drag to move, pull a corner to resize")
    Canvas(
        Modifier
            .fillMaxSize()
            .semantics {
                contentDescription = label
                customActions = pictureActions(state)
            }
            .pointerInput(maker) { handlePicture(maker, { above }) { frame() } },
    ) {
        val frame = frame() ?: return@Canvas
        design(above) {
            if (maker.onMiddle) drawRect(Color.White, Offset(194f, -above), Size(2f, stage.value), alpha = 0.85f)
            translate(9f * nudge.value, -5f * nudge.value) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(7f, 5f), -24f * march.value)
                drawRoundRect(
                    Color.White,
                    frame.box.topLeft,
                    frame.box.size,
                    CornerRadius(6f),
                    Stroke(2f, pathEffect = dash),
                )
                for (corner in frame.corners) {
                    drawCircle(accent, 12f, corner)
                    drawCircle(Color.White, 9f, corner)
                }
            }
        }
    }
}

/** Draws in design units, whose zero lies [above] units below the top of the stage. */
private inline fun DrawScope.design(above: Float, block: DrawScope.() -> Unit) {
    drawContext.transform.scale(density, density, Offset.Zero)
    drawContext.transform.translate(0f, above)
    block()
    drawContext.transform.translate(0f, -above)
    drawContext.transform.scale(1 / density, 1 / density, Offset.Zero)
}

private suspend fun PointerInputScope.handlePicture(maker: ThemeMaker, above: () -> Float, frame: () -> Frame?) =
    awaitEachGesture {
        fun Offset.inDesign() = this / density - Offset(0f, above())
        val down = awaitFirstDown()
        val start = down.position.inDesign()
        val corner = frame()?.corners.orEmpty().any { (it - start).getDistance() < CORNER_REACH }
        var from = maker.draft.placement
        var fingers = 1
        var centre = start
        var spread = 0f
        while (true) {
            val event = awaitPointerEvent()
            val down = event.changes.filter { it.pressed }
            if (down.isEmpty()) break
            val now = event.calculateCentroid(useCurrent = true)
            if (down.size != fingers || event.changes.any { it.changedToUp() }) {
                // A finger more or less: carry on from here.
                fingers = down.size
                from = maker.draft.placement
                centre = down.fold(Offset.Zero) { sum, it -> sum + it.position }.div(down.size.toFloat()).inDesign()
                spread = event.calculateCentroidSize(useCurrent = true) / density
                continue
            }
            if (event.changes.none { it.positionChanged() } || now == Offset.Unspecified) continue
            val at = now.inDesign()
            when {
                fingers > 1 -> {
                    val zoom = event.calculateCentroidSize(useCurrent = true) / density / max(10f, spread)
                    maker.place { from.movedBy(at - centre).copy(width = from.width * zoom) }
                }

                corner -> {
                    val middle = Offset(from.x, from.y)
                    val zoom = (at - middle).getDistance() / max(12f, (centre - middle).getDistance())
                    maker.place { from.copy(width = from.width * zoom) }
                }

                else -> maker.drag(from.x + at.x - centre.x, from.y + at.y - centre.y)
            }
            event.changes.forEach { it.consume() }
        }
        maker.onMiddle = false
    }

private fun Placement.movedBy(by: Offset) = copy(x = x + by.x, y = y + by.y)

/** The same moves for people who do not drag. */
private fun pictureActions(state: PatroState): List<CustomAccessibilityAction> {
    fun action(ne: String, en: String, change: (Placement) -> Placement) =
        CustomAccessibilityAction(state.text(ne, en)) {
            state.maker.place(change)
            true
        }
    return listOf(
        action("बायाँ सार्नुहोस्", "Move left") { it.copy(x = it.x - 20) },
        action("दायाँ सार्नुहोस्", "Move right") { it.copy(x = it.x + 20) },
        action("माथि सार्नुहोस्", "Move up") { it.copy(y = it.y - 20) },
        action("तल सार्नुहोस्", "Move down") { it.copy(y = it.y + 20) },
        action("ठूलो बनाउनुहोस्", "Make it bigger") { it.copy(width = it.width * 1.15f) },
        action("सानो बनाउनुहोस्", "Make it smaller") { it.copy(width = it.width / 1.15f) },
    )
}

private const val KNOB = 15f

/** A line with a knob. [value] is read while drawing, so that dragging recomposes nothing. */
@Composable
internal fun Slider(
    label: String,
    value: () -> Float,
    range: ClosedFloatingPointRange<Float>,
    track: Brush,
    modifier: Modifier = Modifier,
    onChange: (Float) -> Unit,
) {
    val accent = LocalColors.current.accent
    val change by rememberUpdatedState(onChange)
    val span = range.endInclusive - range.start
    Spacer(
        modifier
            .height(48.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value(), range)
                setProgress { target ->
                    change(target.coerceIn(range))
                    true
                }
            }
            .pointerInput(range) {
                val knob = KNOB.dp.toPx()
                fun at(x: Float) = range.start + ((x - knob) / (size.width - 2 * knob)).coerceIn(0f, 1f) * span
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    change(at(down.position.x))
                    while (true) {
                        val finger = awaitPointerEvent().changes.first()
                        if (!finger.pressed) break
                        if (finger.positionChanged()) change(at(finger.position.x))
                        finger.consume()
                    }
                }
            }
            .drawBehind {
                val knob = KNOB.dp.toPx()
                val bar = 8.dp.toPx()
                drawRoundRect(
                    track,
                    Offset(0f, center.y - bar / 2),
                    Size(size.width, bar),
                    CornerRadius(bar / 2),
                )
                val x = knob + (value().coerceIn(range) - range.start) / span * (size.width - 2 * knob)
                drawCircle(Color(0x2E0A1024), knob + 1.5.dp.toPx(), Offset(x, center.y + 1.dp.toPx()))
                drawCircle(Color.White, knob, Offset(x, center.y))
                drawCircle(accent, knob - 4.dp.toPx(), Offset(x, center.y))
            },
    )
}
