package io.github.nepalopensystems.patro.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.data.FontChoice
import io.github.nepalopensystems.patro.data.Settings
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.fontFamily
import io.github.nepalopensystems.patro.ui.patroSpring
import io.github.nepalopensystems.patro.ui.pressable

@Composable
internal fun Toggles(state: PatroState, modifier: Modifier = Modifier) {
    val settings = state.settings
    fun flip(change: (Settings) -> Settings): () -> Unit = { state.update(change) }
    Column(modifier) {
        ToggleRow(
            state.text("तिथि", "Tithi"),
            state.text("सप्तमी, अष्टमी, एकादशी र चन्द्रमा", "Saptami, Ashtami, Ekadashi and the moon"),
            settings.showTithi,
            flip { it.copy(showTithi = !it.showTithi) },
        )
        ToggleRow(
            state.text("चाडपर्व र बिदा", "Festivals and holidays"),
            state.text("रातो रङ र पर्वको नाम", "Red days and festival names"),
            settings.showHolidays,
            flip { it.copy(showHolidays = !it.showHolidays) },
        )
        ToggleRow(
            state.text("अङ्ग्रेजी मिति", "Nepali date"),
            state.text("नेपाली मितिको छेउमा", "Beside the English date"),
            settings.showSecondDate,
            flip { it.copy(showSecondDate = !it.showSecondDate) },
        )
        ToggleRow(
            state.text("दोस्रो घडी", "Second clock"),
            state.text("अर्को ठाउँको समय माथि देखाउने", "Another place’s time at the top"),
            settings.showSecondClock,
            flip { it.copy(showSecondClock = !it.showSecondClock) },
        )
    }
}

@Composable
private fun ToggleRow(title: String, detail: String, on: Boolean, onFlip: () -> Unit) {
    val colors = LocalColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .pressable(role = Role.Switch, dip = 0.98f, onClick = onFlip)
            .semantics { toggleableState = ToggleableState(on) }
            .drawBehind {
                val line = 1.dp.toPx()
                drawRect(
                    colors.line,
                    topLeft = center.copy(x = 0f, y = size.height - line),
                    size = size.copy(height = line),
                )
            },
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Label(title, size = 17.sp, lineHeight = 22.sp, weight = FontWeight.SemiBold, maxLines = 2)
            Label(detail, size = 14.sp, lineHeight = 18.sp, color = colors.mute, maxLines = 2)
        }
        Switch(on)
    }
}

@Composable
private fun Switch(on: Boolean) {
    val colors = LocalColors.current
    val track = animateColorAsState(if (on) colors.switchOn else colors.switchOff, tween(250), label = "track")
    val x = animateDpAsState(if (on) 20.dp else 0.dp, patroSpring(), label = "knob")
    Box(
        Modifier
            .size(52.dp, 32.dp)
            .drawBehind { drawRoundRect(track.value, cornerRadius = CornerRadius(16.dp.toPx())) }
            .padding(3.dp),
    ) {
        Spacer(
            Modifier
                .size(26.dp)
                .graphicsLayer {
                    translationX = x.value.toPx()
                    shadowElevation = 2.dp.toPx()
                    shape = CircleShape
                }
                .background(Color.White, CircleShape),
        )
    }
}

/** Each font shows today's date in its own letters. */
@Composable
internal fun FontCards(state: PatroState, modifier: Modifier = Modifier) {
    val today = checkNotNull(PatroCalendar.day(state.home.local(state.now).serial))
    val nepali = Names.digits(today.day.toString())
    val english = today.adDay.toString()
    val group = state.text("अक्षर", "Font")
    Row(
        modifier.fillMaxWidth().semantics {
            contentDescription = group
            isTraversalGroup = true
        },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (choice in FontChoice.entries) {
            FontCard(
                choice = choice,
                big = if (state.isNepali) nepali else english,
                small = if (state.isNepali) english else nepali,
                chosen = choice == state.settings.font,
                modifier = Modifier.weight(1f),
            ) { state.update { it.copy(font = choice) } }
        }
    }
}

@Composable
private fun FontCard(
    choice: FontChoice,
    big: String,
    small: String,
    chosen: Boolean,
    modifier: Modifier = Modifier,
    onPick: () -> Unit,
) {
    val colors = LocalColors.current
    val family = fontFamily(choice)
    val ring = animateColorAsState(if (chosen) colors.red else colors.red.copy(alpha = 0f), tween(250), label = "ring")
    Column(
        modifier
            .height(70.dp)
            .pressable(onClick = onPick)
            .semantics {
                selected = chosen
                contentDescription = choice.label
            }
            .background(colors.bar, RoundedCornerShape(16.dp))
            .ring(ring, 2.dp, 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Label(
                big,
                Modifier.alignByBaseline(),
                size = 25.sp,
                lineHeight = 34.sp,
                weight = FontWeight.SemiBold,
                family = family,
            )
            Label(
                small,
                Modifier.alignByBaseline(),
                size = 16.sp,
                lineHeight = 34.sp,
                weight = FontWeight.Medium,
                family = family,
            )
        }
        Label(choice.label, size = 13.sp, lineHeight = 18.sp, color = colors.mute, family = family)
    }
}

/** A title and a segmented control whose thumb slides to the chosen option. */
@Composable
internal fun SegmentRow(title: String, width: Dp, options: List<String>, chosen: Int, onPick: (Int) -> Unit) {
    val colors = LocalColors.current
    val segment = (width - 8.dp) / options.size
    val x = animateDpAsState(segment * chosen, patroSpring(), label = "thumb")
    Row(
        Modifier.fillMaxWidth().height(52.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(title, Modifier.weight(1f), size = 17.sp, weight = FontWeight.SemiBold)
        Box(
            Modifier
                .width(width)
                .height(44.dp)
                .background(colors.bar, RoundedCornerShape(15.dp))
                .semantics {
                    contentDescription = title
                    isTraversalGroup = true
                }
                .padding(4.dp),
        ) {
            Spacer(
                Modifier
                    .size(segment, 36.dp)
                    .offset { IntOffset(x.value.roundToPx(), 0) }
                    .background(colors.thumb, RoundedCornerShape(12.dp)),
            )
            Row {
                options.forEachIndexed { index, option ->
                    Box(
                        Modifier
                            .size(segment, 36.dp)
                            .pressable { onPick(index) }
                            .semantics { selected = index == chosen }
                            .padding(start = 3.dp, end = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Label(
                            option,
                            size = 15.5.sp,
                            weight = FontWeight.SemiBold,
                            align = TextAlign.Center,
                            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 15.5.sp),
                        )
                    }
                }
            }
        }
    }
}
