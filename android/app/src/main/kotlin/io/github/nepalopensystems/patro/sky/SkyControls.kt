package io.github.nepalopensystems.patro.sky

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Astronomy
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.Places
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.pressable
import kotlin.math.abs
import kotlin.math.roundToInt

private const val LAST_MINUTE = 1439.0

/** Moves the time so that the clock in the place reads [minute], staying within the shown day. */
internal fun PatroState.scrubTo(minute: Double) {
    dragShift(shift + minute.coerceIn(0.0, LAST_MINUTE) - this.minute)
}

/** A sideways drag moves the time with the finger: the full width is a whole day. Upward drags are left alone. */
private suspend fun PointerInputScope.scrub(state: PatroState) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    var x = 0f
    var y = 0f
    var start = 0f
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
        if (!change.pressed || change.isConsumed) return@awaitEachGesture
        val moved = change.positionChange()
        x += moved.x
        y += moved.y
        if (abs(y) > viewConfiguration.touchSlop && abs(y) >= abs(x)) return@awaitEachGesture
        if (abs(x) > viewConfiguration.touchSlop) {
            start = x
            change.consume()
            break
        }
    }
    fun move(dx: Float) = state.scrubTo(state.minute + dx / size.width * 1440)
    move(start)
    horizontalDrag(down.id) {
        move(it.positionChange().x)
        it.consume()
    }
}

/** The lower part of the sky, which TalkBack reads as a slider through the day. */
@Composable
internal fun BoxScope.Scrubber(state: PatroState) {
    val minute = remember(state) { derivedStateOf { state.minute.roundToInt().coerceAtMost(LAST_MINUTE.toInt()) } }
    val label = state.text("दिनको समय सार्नुहोस्", "Move through the day")
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .fillMaxHeight(0.56f)
            .pointerInput(state) { scrub(state) }
            .semantics {
                contentDescription = label
                stateDescription = Names.clock(minute.value.toDouble(), state.language)
                progressBarRangeInfo = ProgressBarRangeInfo(minute.value.toFloat(), 0f..LAST_MINUTE.toFloat())
                setProgress {
                    state.scrubTo(it.toDouble())
                    true
                }
            },
    )
}

private fun tipText(state: PatroState, frame: SkyFrame): String {
    val name = if (!state.settings.showTithi) {
        state.text("चन्द्रमा", "Moon")
    } else {
        val index = if (state.isLive) {
            val nepal = Places.Kathmandu.local(state.instant)
            Astronomy.tithiIndexAt(nepal.serial, nepal.minute)
        } else {
            state.day.tithiIndex
        }
        Names.tithi(index, state.language)
    }
    val percent = Names.number(frame.moonPercent, state.language)
    return name + ", " + state.text("$percent% उज्यालो", "$percent% lit")
}

/** A tap target over the moon, and the little note it shows. */
@Composable
internal fun BoxScope.MoonTap(state: PatroState, motion: SkyMotion) {
    val frame = motion.frame
    val tappable by remember(frame) { derivedStateOf { frame.value.moonTappable } }
    if (!tappable) return
    val text by remember(state, frame) { derivedStateOf { tipText(state, frame.value) } }
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .offset {
                val now = frame.value
                IntOffset(
                    ((now.goalX - WIDTH / 2) * density).roundToInt(),
                    ((now.goalY - BOTTOM + 28) * density).roundToInt(),
                )
            }
            .size(56.dp)
            .clip(CircleShape)
            .pressable(onClick = motion::poke)
            .semantics { contentDescription = text },
    )
    if (!motion.tipShown) return
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .graphicsLayer {
                val t = motion.tip.value
                val entering = CssEaseOut.transform((t / 0.08f).coerceIn(0f, 1f))
                val leaving = CssEaseOut.transform(((t - 0.85f) / 0.15f).coerceIn(0f, 1f))
                val now = frame.value
                alpha = entering * (1 - leaving)
                scaleX = 0.9f + 0.1f * entering
                scaleY = scaleX
                translationX = (now.goalX - WIDTH / 2) * density
                translationY = (now.goalY + 30 - BOTTOM - 6 * (1 - entering)) * density + size.height
            }
            .background(Color.White, RoundedCornerShape(14.dp))
            .padding(start = 13.dp, end = 13.dp, top = 3.dp, bottom = 3.dp),
    ) {
        Label(text, size = 15.sp, lineHeight = 22.sp, weight = FontWeight.SemiBold, color = Color(0xFF16213E))
    }
}
