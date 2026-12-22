package io.github.nepalopensystems.patro.convert

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import io.github.nepalopensystems.patro.PatroState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Only one wheel is in motion at a time. */
internal class Hand {
    private var wheel: WheelState? = null
    private var job: Job? = null

    fun take(next: WheelState) {
        job?.cancel()
        if (wheel != next) wheel?.offset = 0f
        wheel = next
    }

    fun drop() {
        job?.cancel()
        wheel?.offset = 0f
    }

    fun move(scope: CoroutineScope, motion: suspend () -> Unit) {
        job = scope.launch { motion() }
    }
}

/**
 * One wheel's motion. Rows are counted from the day it was grabbed on, so that a month turned away and back returns to
 * the same day. [offset] is how far the rows sit from rest, in pixels.
 */
internal class WheelState(
    private val field: DateField,
    private val state: PatroState,
    private val hand: Hand,
    private val scope: CoroutineScope,
    private val haptics: HapticFeedback,
) {
    var offset by mutableFloatStateOf(0f)

    /** Height of a row in pixels. */
    var row = 1f

    private var anchor = 0
    private var rows = 0
    private var travel = 0f

    fun grab() {
        hand.take(this)
        anchor = state.selected
        rows = 0
        travel = offset
    }

    fun drag(delta: Float) {
        if (roll(travel + delta)) travel += delta
    }

    fun release(velocity: Float, still: Boolean) = hand.move(scope) {
        if (!still) {
            AnimationState(travel, velocity).animateDecay(exponentialDecay(FRICTION, row)) {
                if (!roll(value)) cancelAnimation()
            }
        }
        animate(offset, 0f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { value, _ ->
            offset = value
        }
    }

    /** Turns [by] rows, as when a neighbouring row is tapped. */
    fun turn(by: Int) {
        offset = 0f
        grab()
        hand.move(scope) {
            animate(0f, -by * row, animationSpec = tween(220)) { value, _ -> roll(value) }
            offset = 0f
        }
    }

    /** Moves the wheel to [to] pixels from where it was grabbed. False at the end of the calendar. */
    private fun roll(to: Float): Boolean {
        val next = (-to / row).roundToInt()
        if (next != rows) {
            val serial = field.moved(anchor, next) ?: return false
            rows = next
            state.turnTo(serial)
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
        offset = to + next * row
        return true
    }

    private companion object {
        const val FRICTION = 0.69f
    }
}
