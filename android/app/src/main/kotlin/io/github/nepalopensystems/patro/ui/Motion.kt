package io.github.nepalopensystems.patro.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import kotlinx.coroutines.delay

/** The shared spring: about 0.6 s, one small overshoot. Sheet, rows and highlights all move on it together. */
fun <T> patroSpring(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.5f, stiffness = 260f)

val SettleEasing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)
val RollEasing = CubicBezierEasing(0.2f, 1.3f, 0.4f, 1f)
val FoldEasing = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f)

/**
 * Runs the slow loops, such as twinkling stars, at about 30 frames a second. They take seconds to repeat, so the full
 * rate looks the same and costs twice the battery. Touch and transitions still run at the full rate.
 */
suspend fun ambientFrames(onFrame: (Long) -> Unit): Nothing {
    while (true) {
        withInfiniteAnimationFrameNanos(onFrame)
        delay(AMBIENT_PAUSE_MILLIS)
    }
}

/** A little under two 60 Hz frames, so that each pause ends in time for the next even frame. */
private const val AMBIENT_PAUSE_MILLIS = 25L
