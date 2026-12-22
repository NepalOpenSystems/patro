package io.github.nepalopensystems.patro.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** A tap target that dips a little under the finger. The scale is a GPU layer, so nothing is redrawn. */
fun Modifier.pressable(
    label: String? = null,
    role: Role = Role.Button,
    enabled: Boolean = true,
    dip: Float = 0.95f,
    onClick: () -> Unit,
): Modifier = clickable(
    interactionSource = null,
    indication = PressDip(dip),
    enabled = enabled,
    onClickLabel = label,
    role = role,
    onClick = onClick,
)

/** Compose creates the node on the first press, so a screen full of buttons costs nothing until one is touched. */
private data class PressDip(private val dip: Float) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressDipNode(interactionSource, dip)
}

private class PressDipNode(private val source: InteractionSource, private val dip: Float) :
    Modifier.Node(),
    LayoutModifierNode {
    private val scale = Animatable(1f)

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collectLatest { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> scale.animateTo(dip, Dip)

                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        // A quick tap still shows its dip.
                        if (scale.value > (1f + dip) / 2) scale.animateTo(dip, QuickDip)
                        scale.animateTo(1f, Dip)
                    }
                }
            }
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                scaleX = scale.value
                scaleY = scale.value
            }
        }
    }

    private companion object {
        val Dip = spring<Float>(dampingRatio = 0.45f, stiffness = 700f)
        val QuickDip = spring<Float>(stiffness = 4000f, visibilityThreshold = 0.01f)
    }
}
