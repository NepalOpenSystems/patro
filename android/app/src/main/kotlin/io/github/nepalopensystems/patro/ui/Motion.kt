package io.github.nepalopensystems.patro.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring

/** The shared spring: about 0.6 s, one small overshoot. Sheet, rows and highlights all move on it together. */
fun <T> patroSpring(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.5f, stiffness = 260f)

val SettleEasing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)
val RollEasing = CubicBezierEasing(0.2f, 1.3f, 0.4f, 1f)
val FoldEasing = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f)
