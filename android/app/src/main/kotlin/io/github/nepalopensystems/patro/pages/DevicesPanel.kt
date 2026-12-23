package io.github.nepalopensystems.patro.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.BuildConfig
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.theme.Themes
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalFonts
import io.github.nepalopensystems.patro.ui.MainButton
import io.github.nepalopensystems.patro.ui.SettleEasing
import io.github.nepalopensystems.patro.ui.pressable
import io.github.nepalopensystems.patro.ui.svgPath
import kotlinx.coroutines.delay

private const val COPIED_MILLIS = 2000L

/** One button for each device; the chosen one is pressed again to see them all. */
@Composable
internal fun DeviceTabs(state: PatroState, chosen: Device?, modifier: Modifier = Modifier, onPick: (Device) -> Unit) {
    val colors = LocalColors.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (device in Device.entries) {
            val on = device == chosen
            val color = if (on) colors.ink else colors.mute
            Column(
                Modifier
                    .weight(1f)
                    .height(66.dp)
                    .pressable(role = Role.Tab) { onPick(device) }
                    .semantics { selected = on }
                    .background(if (on) colors.selected else Color.Transparent, RoundedCornerShape(18.dp)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                LineIcon(device.icon, color, size = 28.dp, viewport = 28f)
                Label(
                    device.label(state.language),
                    Modifier.padding(top = 3.dp),
                    size = 14.sp,
                    lineHeight = 20.sp,
                    weight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                    color = color,
                    family = LocalFonts.current.narrow,
                )
            }
        }
    }
}

/** What all the screens are about, and the themes to try on them. */
@Composable
internal fun Welcome(state: PatroState, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    Column(modifier.padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(
            state.text("एउटै आकाश, हरेक स्क्रिनमा", "One sky, every screen"),
            Modifier.semantics { heading() },
            size = 28.sp,
            lineHeight = 36.sp,
            weight = FontWeight.Bold,
            align = TextAlign.Center,
            maxLines = 2,
        )
        Label(
            state.text(
                "कुनै एउटा छान्नुहोस्, त्यसमा पात्रो कहाँ पुग्यो देखाउँछौँ।",
                "Pick a device to see how far Patro has come.",
            ),
            Modifier.padding(start = 11.dp, end = 11.dp, top = 2.dp),
            size = 16.5.sp,
            lineHeight = 23.sp,
            color = colors.mute,
            align = TextAlign.Center,
            maxLines = 3,
        )
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (theme in Themes.all) ThemeDot(state, theme.id, theme.name(state.language))
        }
        Label(
            state.text("रङ फेर्नुहोस्, आकाश पनि फेरिन्छ", "Change the theme, and the sky changes with it"),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            size = 15.sp,
            lineHeight = 20.sp,
            color = colors.mute,
            align = TextAlign.Center,
            maxLines = 2,
        )
    }
}

private fun swatch(id: String): Pair<Color, Color> = when (id) {
    "lali" -> Color(0xFFF2688C) to Color(0xFFB5245F)
    "phewa" -> Color(0xFF7FD0CC) to Color(0xFF0B6E75)
    "saya" -> Color(0xFFFFC21A) to Color(0xFFD9620F)
    "dhaka" -> Color(0xFFFFC542) to Color(0xFF5B3CA8)
    else -> Color(0xFF4E9BE0) to Color(0xFFC4203A)
}

@Composable
private fun ThemeDot(state: PatroState, id: String, name: String) {
    val colors = LocalColors.current
    val on = state.theme.id == id
    val (upper, lower) = swatch(id)
    Canvas(
        Modifier
            .size(56.dp, 52.dp)
            .pressable(role = Role.RadioButton) { if (!on) state.choose { it.copy(theme = id) } }
            .semantics {
                contentDescription = name
                selected = on
            },
    ) {
        val radius = 20.dp.toPx()
        if (on) {
            drawCircle(colors.accent, radius + 6.dp.toPx())
            drawCircle(colors.background, radius + 3.dp.toPx())
        }
        val corner = Offset(center.x - radius, center.y - radius)
        val box = Size(2 * radius, 2 * radius)
        drawArc(upper, 180f, 180f, true, corner, box)
        drawArc(lower, 0f, 180f, true, corner, box)
    }
}

/** How to get Patro onto the chosen device, one step lit at a time. */
@Composable
internal fun Guide(
    state: PatroState,
    device: Device,
    step: Int,
    byHand: Boolean,
    still: Boolean,
    onStep: (Int) -> Unit,
    onCopy: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Label(
                device.title(state.language),
                Modifier.weight(1f).semantics { heading() },
                size = 24.sp,
                lineHeight = 32.sp,
                weight = FontWeight.Bold,
            )
            CopyLink(state, device, onCopy)
            OpenLink(state, Modifier.padding(start = 6.dp), onOpen)
        }
        Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // Each device starts with empty rings.
            key(device) {
                device.steps(state.language).forEachIndexed { i, text ->
                    Step(state, i, text, step, byHand || still, still) { onStep(i) }
                }
            }
        }
    }
}

@Composable
private fun CopyLink(state: PatroState, device: Device, onCopy: () -> Unit) {
    val colors = LocalColors.current
    var copies by remember(device) { mutableIntStateOf(0) }
    var copied by remember(device) { mutableStateOf(false) }
    LaunchedEffect(copies) {
        if (copies == 0) return@LaunchedEffect
        copied = true
        delay(COPIED_MILLIS)
        copied = false
    }
    Row(
        Modifier
            .height(48.dp)
            .pressable {
                onCopy()
                copies++
            }
            .background(colors.bar, CircleShape)
            .padding(horizontal = 15.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(
            if (copied) {
                "M3.500 9.500l3.700 3.700L14.500 5.500"
            } else {
                "M7.500 10.500l3-3M8 5l1.500-1.500a3.200 3.200 0 0 1 4.500 4.500L12.500 9.500M10 13l-1.500 1.500" +
                    "A3.200 3.200 0 0 1 4 10L5.500 8.500"
            },
            colors.accent,
            size = 18.dp,
            viewport = 18f,
            stroke = 2.2f,
        )
        Label(
            if (copied) state.text("कपी भयो", "Copied") else state.text("लिङ्क कपी", "Copy link"),
            weight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun OpenLink(state: PatroState, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val colors = LocalColors.current
    val label = state.text("GitHub मा खोल्नुहोस्", "Open on GitHub")
    Box(
        modifier
            .size(48.dp)
            .pressable(onClick = onOpen)
            .semantics { contentDescription = label }
            .background(colors.bar, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(
            "M7 4H4v10h10v-3M10 3h5v5M15 3L8.500 9.500",
            colors.accent,
            size = 18.dp,
            viewport = 18f,
            stroke = 2.2f,
        )
    }
}

@Composable
private fun Step(
    state: PatroState,
    index: Int,
    text: String,
    current: Int,
    quick: Boolean,
    still: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalColors.current
    val on = index == current
    // The ring fills while its step is showing; the ones before it stay full.
    val ring = remember { Animatable(0f) }
    LaunchedEffect(index, current, quick, still) {
        val goal = if (index <= current) 1f else 0f
        when {
            still -> ring.snapTo(goal)

            on && !quick -> {
                ring.snapTo(0f)
                ring.animateTo(goal, tween(3500, easing = LinearEasing))
            }

            else -> ring.animateTo(goal, tween(200, easing = LinearEasing))
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .pressable(dip = 0.98f, onClick = onClick)
            .semantics(mergeDescendants = true) { selected = on }
            .background(if (on) colors.bar else Color.Transparent, RoundedCornerShape(17.dp))
            .padding(start = 8.dp, end = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                scale(density, Offset.Zero) {
                    val corner = Offset(2f, 2f)
                    val box = Size(30f, 30f)
                    drawArc(colors.line, 0f, 360f, false, corner, box, style = Stroke(2.5f))
                    val sweep = 360f * ring.value
                    drawArc(colors.accent, -90f, sweep, false, corner, box, style = Stroke(2.5f, cap = StrokeCap.Round))
                }
            }
            Label(Names.number(index + 1, state.language), size = 17.sp, weight = FontWeight.Bold)
        }
        Label(
            text,
            Modifier.weight(1f).padding(vertical = 4.dp),
            size = 16.5.sp,
            lineHeight = 21.sp,
            weight = if (on) FontWeight.Bold else FontWeight.Medium,
            maxLines = 3,
        )
    }
}

/** For the devices that have no app yet. */
@Composable
internal fun NotBuilt(
    state: PatroState,
    device: Device,
    onHelp: () -> Unit,
    onOther: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalColors.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Label(
            device.title(state.language),
            Modifier.padding(top = 4.dp).semantics { heading() },
            size = 24.sp,
            lineHeight = 32.sp,
            weight = FontWeight.Bold,
        )
        Label(
            state.text("अझै बनेको छैन। बनाउने हात चाहियो।", "Not built yet. It needs hands to build it."),
            Modifier.padding(start = 11.dp, end = 11.dp, top = 4.dp),
            size = 16.5.sp,
            lineHeight = 23.sp,
            color = colors.mute,
            align = TextAlign.Center,
            maxLines = 3,
        )
        Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val half = Modifier.weight(1f)
            MainButton(
                state.text("बनाउन सघाउनुहोस्", "Help build it"),
                half,
                height = 52.dp,
                size = 16.5.sp,
                background = colors.selected,
                color = colors.ink,
                onClick = onHelp,
            )
            MainButton(
                state.text("Android हेर्ने", "See Android"),
                half,
                height = 52.dp,
                size = 16.5.sp,
                background = colors.bar,
                color = colors.ink,
                onClick = onOther,
            )
        }
    }
}

/** The code to point another phone at, on white so that any camera reads it. */
@Composable
internal fun CodeCard(state: PatroState, still: Boolean, modifier: Modifier = Modifier) {
    val code = remember { svgPath(BuildConfig.INVITE_CODE_PATH) }
    val description = state.text("पात्रोको लिङ्कको QR कोड", "QR code with the link to Patro")
    val arrive = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { arrive.animateTo(1f, tween(500, delayMillis = 250, easing = SettleEasing)) }
    Column(
        modifier.width(150.dp).graphicsLayer {
            alpha = arrive.value
            translationY = 14.dp.toPx() * (1 - arrive.value)
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.background(Color.White, RoundedCornerShape(24.dp)).padding(14.dp)) {
            Canvas(Modifier.size(122.dp).semantics { contentDescription = description }) {
                scale(size.width / BuildConfig.INVITE_CODE_SIZE, Offset.Zero) { drawPath(code, QrInk) }
            }
        }
        Label(
            state.text("अर्को फोनको क्यामेराले हेर्नुहोस्", "Scan with the other phone"),
            Modifier.padding(top = 12.dp),
            size = 15.sp,
            lineHeight = 20.sp,
            weight = FontWeight.SemiBold,
            align = TextAlign.Center,
            maxLines = 3,
        )
    }
}
