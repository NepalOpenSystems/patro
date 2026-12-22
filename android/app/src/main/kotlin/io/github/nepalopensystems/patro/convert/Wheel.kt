package io.github.nepalopensystems.patro.convert

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.ui.BaseText
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalFonts
import io.github.nepalopensystems.patro.ui.LocalReduceMotion
import io.github.nepalopensystems.patro.ui.pressable
import kotlinx.coroutines.flow.drop
import kotlin.math.abs

private val RowHeight = 44.dp

/**
 * A column of five rows with the chosen date in the middle; three show. It recomposes only when the date changes, and
 * the movement between rows is a GPU layer.
 */
@Composable
internal fun Wheel(state: PatroState, field: DateField, name: String, hand: Hand, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val still = LocalReduceMotion.current
    val wheel = remember(state, field, hand) { WheelState(field, state, hand, scope, haptics) }
    wheel.row = with(LocalDensity.current) { RowHeight.toPx() }

    val day = state.day
    val language = state.language
    val value = field.text(day, language)
    Box(
        modifier
            .height(RowHeight * 3)
            .clipToBounds()
            .semantics {
                contentDescription = name
                stateDescription = value
                // A step either side of the middle is what makes TalkBack treat the wheel as adjustable.
                progressBarRangeInfo = ProgressBarRangeInfo(0f, -1f..1f, steps = 1)
                setProgress { target ->
                    val serial = field.moved(state.selected, if (target > 0) 1 else -1)
                    if (target == 0f || serial == null) return@setProgress false
                    hand.drop()
                    state.turnTo(serial)
                    true
                }
            }
            .draggable(
                rememberDraggableState(wheel::drag),
                Orientation.Vertical,
                onDragStarted = {
                    focus.clearFocus()
                    wheel.grab()
                },
                onDragStopped = { wheel.release(it, still) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .requiredHeight(RowHeight * 5)
                .graphicsLayer { translationY = wheel.offset },
        ) {
            for (k in -2..2) {
                if (k == 0) {
                    if (field.typeable) {
                        TypeableRow(value, name) { input ->
                            field.typed(state.day, input)?.let(state::turnTo)
                        }
                    } else {
                        Row44 { Label(value, size = 22.sp, weight = FontWeight.Bold) }
                    }
                } else {
                    val text = field.moved(day.serial, k)?.let(PatroCalendar::day)?.let { field.text(it, language) }
                    Row44(
                        Modifier
                            .graphicsLayer { alpha = 1 - abs(k) * 0.32f }
                            .pressable(enabled = text != null) {
                                focus.clearFocus()
                                wheel.turn(k)
                            },
                    ) {
                        Label(
                            text.orEmpty(),
                            size = 19.sp,
                            weight = FontWeight.Medium,
                            color = LocalColors.current.mute,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Row44(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().height(RowHeight), contentAlignment = Alignment.Center) {
        content()
    }
}

@Composable
private fun TypeableRow(value: String, name: String, onType: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val ink = LocalColors.current.ink
    val family = LocalFonts.current.text
    val field = rememberTextFieldState(value)
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(focused, value) {
        if (!focused) field.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(focused) {
        if (!focused) return@LaunchedEffect
        // After the tap has placed the cursor.
        withFrameNanos { }
        field.edit { selection = TextRange(0, length) }
        // The first value is the date as it already stands.
        snapshotFlow { field.text.toString() }.drop(1).collect(onType)
    }

    val style = remember(ink, family) {
        BaseText.merge(
            TextStyle(
                color = ink,
                fontSize = 27.sp,
                lineHeight = 35.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = family,
                textAlign = TextAlign.Center,
            ),
        )
    }
    BasicTextField(
        state = field,
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .onFocusChanged { focused = it.isFocused }
            .border(2.dp, if (focused) Color(0xFF2F7FD0) else Color.Transparent, RoundedCornerShape(12.dp))
            .semantics { contentDescription = name },
        textStyle = style,
        inputTransformation = InputTransformation.maxLengthReject(4),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        onKeyboardAction = { focus.clearFocus() },
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(ink),
        decorator = { inner -> Box(Modifier.padding(top = 3.dp), contentAlignment = Alignment.Center) { inner() } },
    )
}
