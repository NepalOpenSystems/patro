package io.github.nepalopensystems.patro.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.PatroDay
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.data.FontChoice
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.fontFamily
import io.github.nepalopensystems.patro.ui.pressable
import kotlinx.coroutines.delay

private const val PICK_MILLIS = 420L
private const val LEAVE_MILLIS = 420
private const val SCRIM_MILLIS = 350
private val Scrim = Color(0xFF0A1024).copy(alpha = 0.62f)
private val EnterEasing = CubicBezierEasing(0.2f, 1.2f, 0.3f, 1f)
private val DropEasing = CubicBezierEasing(0.5f, 0f, 0.8f, 0.4f)
private val FadeEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/**
 * The two questions of the first open: the language, showing today's date the way each choice will write it, and then
 * the place. Nothing is saved as answered until both are.
 */
@Composable
fun WelcomePrompt(state: PatroState, modifier: Modifier = Modifier) {
    var picked by rememberSaveable { mutableStateOf<Language?>(null) }
    var askPlace by rememberSaveable { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    val enter = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(600, delayMillis = 350, easing = EnterEasing)) }
    val arrive = remember { Animatable(0f) }
    LaunchedEffect(picked) {
        val language = picked ?: return@LaunchedEffect
        if (!askPlace) {
            delay(PICK_MILLIS)
            state.setLanguage(language)
            leave.animateTo(1f, tween(LEAVE_MILLIS, easing = LinearEasing))
            askPlace = true
        }
        leave.snapTo(0f)
        arrive.animateTo(1f, tween(500, easing = EnterEasing))
    }
    LaunchedEffect(done) {
        if (!done) return@LaunchedEffect
        leave.animateTo(1f, tween(LEAVE_MILLIS, easing = LinearEasing))
        state.update { it.copy(welcomed = true) }
    }
    Box(
        modifier
            .drawBehind {
                val faded = if (done) (leave.value * LEAVE_MILLIS / SCRIM_MILLIS).coerceAtMost(1f) else 0f
                drawRect(Scrim, alpha = 1f - FadeEasing.transform(faded))
            }
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 12.dp, bottom = LocalMetrics.current.bottom + 12.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            fun Modifier.dropping(entrance: Animatable<Float, *>, drop: Dp) = graphicsLayer {
                val arrived = entrance.value
                val scale = 0.96f + 0.04f * arrived
                scaleX = scale
                scaleY = scale
                alpha = arrived.coerceIn(0f, 1f)
                translationY = (1 - arrived) * 60.dp.toPx() + DropEasing.transform(leave.value) * drop.toPx()
            }
            if (askPlace) {
                PlaceQuestion(state, Modifier.imePadding().dropping(arrive, 780.dp)) { places ->
                    if (!done) {
                        state.startWith(places)
                        done = true
                    }
                }
            } else {
                Card(state, picked, { if (picked == null) picked = it }, Modifier.dropping(enter, 520.dp))
            }
        }
    }
}

@Composable
private fun Card(state: PatroState, picked: Language?, onPick: (Language) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val family = fontFamily(FontChoice.ANEK)
    val today = checkNotNull(PatroCalendar.day(state.home.local(state.now).serial))
    Column(
        modifier
            .widthIn(max = 366.dp)
            .fillMaxWidth()
            .background(colors.background, RoundedCornerShape(32.dp))
            .semantics {
                paneTitle = "भाषा छान्नुहोस्, Choose your language"
                isTraversalGroup = true
            }
            .padding(start = 18.dp, end = 18.dp, top = 26.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        for (line in listOf("भाषा छान्नुहोस्", "Choose your language")) {
            Label(line, size = 26.sp, lineHeight = 34.sp, weight = FontWeight.Bold, family = family)
        }
        Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (language in Language.entries) {
                Choice(language, today, picked == language) { onPick(language) }
            }
        }
        Column(Modifier.padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            for (line in listOf("पछि सेटिङमा बदल्न सकिन्छ", "You can change this later in Settings")) {
                Label(
                    line,
                    size = 15.sp,
                    lineHeight = 21.sp,
                    color = colors.mute,
                    family = family,
                    align = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun Choice(language: Language, today: PatroDay, chosen: Boolean, onPick: () -> Unit) {
    val colors = LocalColors.current
    val family = fontFamily(FontChoice.ANEK)
    val nepali = language == Language.NEPALI
    val nepaliDay = Names.digits(today.day.toString())
    val englishDay = today.adDay.toString()
    val name = if (nepali) "नेपाली" else "English"
    val example = if (nepali) {
        "${Names.weekday(today.weekday, language)}, $nepaliDay ${Names.month(today.month, language)}"
    } else {
        "${Names.weekdayShort(today.weekday, language)}, $englishDay ${Names.adMonth(today.adMonth)}"
    }
    val accent =
        animateColorAsState(if (chosen) colors.accent else colors.accent.copy(alpha = 0f), tween(200), label = "picked")
    Row(
        Modifier
            .fillMaxWidth()
            .height(100.dp)
            .pressable(dip = 0.97f, onClick = onPick)
            .semantics {
                selected = chosen
                contentDescription = "$name, $example"
            }
            .background(colors.bar, RoundedCornerShape(24.dp))
            .ring(accent, 3.dp, 24.dp)
            .padding(start = 14.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .size(72.dp)
                .background(colors.button, RoundedCornerShape(20.dp))
                .clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(
                if (nepali) nepaliDay else englishDay,
                size = 38.sp,
                lineHeight = 44.sp,
                weight = FontWeight.SemiBold,
                color = Color.White,
                family = family,
            )
            Label(
                if (nepali) englishDay else nepaliDay,
                size = 17.sp,
                weight = FontWeight.Medium,
                color = Color.White,
                family = family,
            )
        }
        Column(Modifier.weight(1f).clearAndSetSemantics { }) {
            Label(name, size = 28.sp, lineHeight = 34.sp, weight = FontWeight.Bold, family = family)
            Label(example, size = 16.sp, lineHeight = 21.sp, color = colors.mute, family = family)
        }
        Box(
            Modifier.size(32.dp).drawBehind { drawCircle(accent.value) },
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(
                if (chosen) "M4.5 10.5l3.8 3.8 7.2-8" else "M7.5 4l6 6-6 6",
                if (chosen) Color.White else colors.mute,
                size = 20.dp,
                viewport = 20f,
                stroke = 2.4f,
            )
        }
    }
}
