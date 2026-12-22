package io.github.nepalopensystems.patro.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role

/** A tap target that dips a little under the finger. The scale is a GPU layer, so nothing is redrawn. */
fun Modifier.pressable(
    label: String? = null,
    role: Role = Role.Button,
    enabled: Boolean = true,
    dip: Float = 0.95f,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) dip else 1f, spring(dampingRatio = 0.45f, stiffness = 700f), label = "press")
    graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }.clickable(source, indication = null, enabled = enabled, onClickLabel = label, role = role, onClick = onClick)
}
