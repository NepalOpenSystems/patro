package io.github.nepalopensystems.patro.pages

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.settings.REPOSITORY
import io.github.nepalopensystems.patro.settings.open
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.LocalReduceMotion
import io.github.nepalopensystems.patro.ui.MainButton
import io.github.nepalopensystems.patro.ui.SettleEasing
import io.github.nepalopensystems.patro.ui.ambientFrames
import kotlinx.coroutines.delay

private const val PAGE_WIDTH = 390f
private const val STAGE_HEIGHT = 696f

/** The design draws its header 44 down, under its own status bar. */
private const val DESIGN_HEADER_TOP = 44f

/**
 * Patro on the person's other devices, after design/Devices. [canSignUp] shows the invitation to make an account,
 * which only makes sense where accounts work.
 */
@Composable
fun DevicesPage(
    state: PatroState,
    modifier: Modifier = Modifier,
    canSignUp: Boolean = false,
    onSignUp: () -> Unit = {},
) {
    val colors = LocalColors.current
    val metrics = LocalMetrics.current
    val still = LocalReduceMotion.current
    var chosen by rememberSaveable { mutableStateOf<Device?>(null) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var byHand by rememberSaveable { mutableStateOf(false) }
    var up by remember { mutableStateOf(still) }

    fun pick(device: Device) {
        chosen = device.takeIf { it != chosen }
        step = 0
        byHand = false
    }

    val sky = rememberDeviceSky(state.todaySerial, state.place, still)
    val motion = rememberDeviceMotion(chosen, up, still)
    LaunchedEffect(Unit) {
        delay(60)
        up = true
    }
    Playing(sky, still)
    StepClock(chosen, byHand || still) { step = (step + 1) % 3 }
    BackHandler(chosen != null) { chosen = null }

    val scroll = rememberScrollState()
    val headerTop = metrics.top + 4.dp
    val shift = headerTop - DESIGN_HEADER_TOP.dp
    Box(modifier.background(colors.background)) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(scroll)
                .heightIn(min = metrics.height),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Stage(state, chosen, step, byHand, still, sky, motion, ::pick, Modifier.shiftedStage(shift)) {
                step = it
                byHand = true
            }
            val bottom = Modifier.padding(start = 12.dp, end = 12.dp, bottom = metrics.bottom + 14.dp)
            if (canSignUp) {
                SignUp(state, chosen, bottom.width((PAGE_WIDTH - 24).dp), onSignUp)
            } else {
                Box(bottom)
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(headerTop + 52.dp)
                .drawBehind { drawRect(colors.background, alpha = (scroll.value / 24.dp.toPx()).coerceIn(0f, 1f)) },
        )
        Box(Modifier.align(Alignment.TopCenter).padding(top = headerTop).width(PAGE_WIDTH.dp).height(48.dp)) {
            BackButton(
                state,
                colors.background.copy(alpha = if (colors.isDark) 0.4f else 0.72f),
                Modifier.padding(start = 10.dp),
            ) { if (chosen != null) chosen = null else state.page = null }
            Label(
                state.text("अरू उपकरणमा पात्रो", "On your other devices"),
                Modifier.align(Alignment.Center).semantics { heading() },
                size = 18.sp,
                lineHeight = 24.sp,
                weight = FontWeight.Bold,
            )
        }
    }
}

/** The stage at its design size, moved by [shift] so that its header clears this phone's status bar. */
private fun Modifier.shiftedStage(shift: Dp): Modifier = layout { measurable, _ ->
    val width = PAGE_WIDTH.dp.roundToPx()
    val height = STAGE_HEIGHT.dp.roundToPx()
    val stage = measurable.measure(Constraints.fixed(width, height))
    layout(width, height + shift.roundToPx()) { stage.place(0, shift.roundToPx()) }
}

/** Runs the page's one endless clock, only while the page is in front of someone. */
@Composable
private fun Playing(sky: DeviceSky, still: Boolean) {
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(sky, still, owner) {
        if (still) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // Time away is not counted, so the sun carries on from where it was.
            val start = sky.elapsed.longValue
            val first = withFrameNanos { it }
            ambientFrames { sky.elapsed.longValue = start + (it - first) / 1_000_000 }
        }
    }
}

/** The steps play by themselves until someone taps one. */
@Composable
private fun StepClock(chosen: Device?, stopped: Boolean, onNext: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val next by rememberUpdatedState(onNext)
    LaunchedEffect(chosen, stopped, owner) {
        if (chosen == null || chosen.soon || stopped) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(STEP_MILLIS)
                next()
            }
        }
    }
}

@Composable
private fun screenDate(state: PatroState): ScreenDate {
    val serial = state.todaySerial.coerceIn(
        PatroCalendar.monthStart(0),
        PatroCalendar.monthStart(PatroCalendar.monthCount) - 1,
    )
    val nepali = state.isNepali
    return remember(serial, nepali) {
        val day = checkNotNull(PatroCalendar.day(serial))
        val first = checkNotNull(PatroCalendar.day(PatroCalendar.monthStart(day.monthIndex)))
        ScreenDate(
            big = if (nepali) Names.digits(day.day.toString()) else day.adDay.toString(),
            month = if (nepali) Names.month(day.month, state.language) else Names.adMonthShort(day.adMonth),
            bar = barDate(day.day, day.month),
            day = day.day,
            monthLength = PatroCalendar.monthLength(day.monthIndex),
            firstWeekday = first.weekday,
        )
    }
}

/** The page as the design places it, 390 by 696. */
@Composable
private fun Stage(
    state: PatroState,
    chosen: Device?,
    step: Int,
    byHand: Boolean,
    still: Boolean,
    sky: DeviceSky,
    motion: DeviceMotion,
    onPick: (Device) -> Unit,
    modifier: Modifier = Modifier,
    onStep: (Int) -> Unit,
) {
    val context = LocalContext.current
    val date = screenDate(state)
    val words = ScreenWords(state.text("पात्रो", "Patro"), state.text("बन्दैछ", "Soon"))
    Box(modifier) {
        Air(sky, Modifier.size(PAGE_WIDTH.dp, 500.dp))
        for (device in Device.entries) DeviceFrame(device, sky, motion)
        SharedSky(sky, motion, Modifier.size(PAGE_WIDTH.dp, 440.dp))
        for (device in Device.entries) {
            DeviceScreen(device, device == chosen, step, date, words, sky, motion, still) { onPick(device) }
        }
        if (chosen != null && chosen.isPhone) CodeCard(state, still, Modifier.offset(212.dp, 136.dp))
        DeviceTabs(state, chosen, Modifier.offset(12.dp, 402.dp).width((PAGE_WIDTH - 24).dp), onPick)
        // What is under the tabs rises into place each time the choice changes.
        val arrive = remember(chosen) { Animatable(if (still) 1f else 0f) }
        LaunchedEffect(arrive) { arrive.animateTo(1f, tween(450, easing = SettleEasing)) }
        val panel = Modifier
            .offset(24.dp, 482.dp)
            .width((PAGE_WIDTH - 48).dp)
            .graphicsLayer {
                alpha = arrive.value
                translationY = 14.dp.toPx() * (1 - arrive.value)
            }
        val open: () -> Unit = { context.open(REPOSITORY.toUri(), state) }
        when {
            chosen == null -> Welcome(state, panel)

            chosen.soon -> NotBuilt(
                state,
                chosen,
                onHelp = open,
                onOther = { onPick(Device.ANDROID) },
                modifier = panel,
            )

            else -> Guide(
                state,
                chosen,
                step,
                byHand,
                still,
                onStep,
                onCopy = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Patro", REPOSITORY))
                },
                onOpen = open,
                modifier = panel,
            )
        }
    }
}

@Composable
private fun SignUp(state: PatroState, chosen: Device?, modifier: Modifier = Modifier, onSignUp: () -> Unit) {
    val colors = LocalColors.current
    Column(modifier.background(colors.bar, RoundedCornerShape(28.dp)).padding(12.dp)) {
        Label(
            if (chosen == null || chosen.soon) {
                state.text(
                    "एउटा खाता, हरेक उपकरणमा तपाईंकै पात्रो",
                    "One account, and every device is set up your way",
                )
            } else {
                state.text(
                    "अहिले खाता खोल्नुहोस्, नयाँमा थिम र ठाउँ तयार भेटिन्छ",
                    "Sign up now, and your theme and places will be waiting there",
                )
            },
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 10.dp),
            lineHeight = 21.sp,
            weight = FontWeight.SemiBold,
            align = TextAlign.Center,
            maxLines = 3,
        )
        MainButton(
            state.text("निःशुल्क खाता खोल्नुहोस्", "Sign up free"),
            Modifier.fillMaxWidth(),
            onClick = onSignUp,
        )
    }
}
