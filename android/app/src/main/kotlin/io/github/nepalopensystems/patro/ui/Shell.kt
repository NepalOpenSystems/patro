package io.github.nepalopensystems.patro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.Overlay
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.Screen
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.convert.ConverterSheet
import io.github.nepalopensystems.patro.month.CalendarSheet
import io.github.nepalopensystems.patro.settings.PlacesPanel
import io.github.nepalopensystems.patro.settings.SettingsPanel
import io.github.nepalopensystems.patro.settings.WelcomePrompt
import io.github.nepalopensystems.patro.sky.SkyScene
import io.github.nepalopensystems.patro.world.WorldSheet

/** Height of the bottom bar above the system navigation. */
val BottomBarHeight = 78.dp

/** How far below the top of the window the sheet rests on each screen. Small phones give up some sky. */
fun Metrics.sheetTop(screen: Screen): Dp = when (screen) {
    Screen.TODAY -> minOf(top + 408.dp, height - bottom - BottomBarHeight - 330.dp).coerceAtLeast(top + 300.dp)
    Screen.MONTH -> minOf(top + 202.dp, height - bottom - BottomBarHeight - 548.dp).coerceAtLeast(top + 196.dp)
    Screen.WORLD, Screen.CONVERT -> top + 74.dp
}

/** Room for a sheet's content between its top edge and the bottom bar. */
fun Metrics.sheetRoom(screen: Screen): Dp = height - bottom - BottomBarHeight - sheetTop(screen)

@Composable
fun Shell(state: PatroState, modifier: Modifier = Modifier) {
    BackHandler(state.overlay != null || state.screen != Screen.TODAY) {
        if (state.overlay != null) state.overlay = null else state.goTo(Screen.TODAY)
    }
    Box(modifier.fillMaxSize()) {
        // Screen readers stay on the language prompt until it is answered.
        val behind = if (state.settings.welcomed) Modifier else Modifier.clearAndSetSemantics { }
        Box(Modifier.fillMaxSize().then(behind)) { Screens(state) }
        if (!state.settings.welcomed) WelcomePrompt(state, Modifier.fillMaxSize())
    }
}

@Composable
private fun Screens(state: PatroState) {
    val metrics = LocalMetrics.current
    val colors = LocalColors.current
    Box(Modifier.fillMaxSize()) {
        SkyScene(state, Modifier.fillMaxWidth().height(metrics.sheetTop(Screen.TODAY) + 22.dp))
        Box(Modifier.align(Alignment.TopCenter).width(390.dp).fillMaxHeight()) {
            TopBar(state, Modifier.offset(y = metrics.top + 6.dp))
            Hero(state, Modifier.offset(y = metrics.top + 74.dp))
            OtherClocks(state, Modifier.offset(y = metrics.sheetTop(Screen.TODAY) - 34.dp))
        }
        // Keyed so that only a change of screen moves the sheet, not system bars that report their size after launch.
        val sheetY = key(metrics) {
            animateDpAsState(metrics.sheetTop(state.screen), patroSpring(), label = "sheet")
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(metrics.height + 60.dp)
                .graphicsLayer { translationY = sheetY.value.toPx() }
                .background(colors.background, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)),
            contentAlignment = Alignment.TopCenter,
        ) {
            val content = Modifier.width(390.dp).fillMaxHeight()
            when (state.screen) {
                Screen.TODAY, Screen.MONTH -> CalendarSheet(state, content)
                Screen.WORLD -> Rise { WorldSheet(state, content) }
                Screen.CONVERT -> Rise { ConverterSheet(state, content) }
            }
        }
        BottomBar(state, Modifier.align(Alignment.BottomCenter))
        Overlays(state)
    }
}

/** New screens come up 24 px and fade in. */
@Composable
private fun Rise(content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(400, easing = SettleEasing)) }
    Box(
        Modifier.graphicsLayer {
            translationY = (1 - progress.value) * 24.dp.toPx()
            alpha = progress.value
        },
    ) { content() }
}

@Composable
private fun TopBar(state: PatroState, modifier: Modifier = Modifier) {
    val places = buildList {
        add(state.home)
        val second = if (state.place != state.home) state.place else state.places.find { it != state.home }
        if (second != null && (state.settings.showSecondClock || second == state.place)) add(second)
    }
    Row(modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (place in places) PlaceChip(state, place)
        }
        Box(
            Modifier.size(44.dp)
                .pressable { state.setLanguage(if (state.isNepali) Language.ENGLISH else Language.NEPALI) }
                .semantics { contentDescription = if (state.isNepali) "Switch to English" else "नेपालीमा हेर्नुहोस्" },
            contentAlignment = Alignment.Center,
        ) {
            Label(if (state.isNepali) "EN" else "ने", size = 17.sp, weight = FontWeight.SemiBold, color = Color.White)
        }
        val settings = state.text("सेटिङ", "Settings")
        Box(
            Modifier.size(44.dp)
                .pressable { state.overlay = Overlay.SETTINGS }
                .semantics { contentDescription = settings },
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(
                "M3.5 8H11.5M17.5 8H20.5M3.5 16H6.5M12.5 16H20.5M11.7 8A2.8 2.8 0 1 0 17.3 8A2.8 2.8 0 1 0 11.7 8Z" +
                    "M6.7 16A2.8 2.8 0 1 0 12.3 16A2.8 2.8 0 1 0 6.7 16Z",
                Color.White,
            )
        }
    }
}

@Composable
private fun PlaceChip(state: PatroState, place: Place) {
    val active = place == state.place
    val clock = place.local(state.now)
    val days = clock.serial - state.home.local(state.now).serial
    val relative = when {
        days < 0 -> ", " + state.text("हिजो", "yesterday")
        days > 0 -> ", " + state.text("भोलि", "tomorrow")
        else -> ""
    }
    val on = animateFloatAsState(if (active) 1f else 0f, tween(300), label = "chip")
    val ink = if (active) LightColors.ink else Color.White
    Column(
        Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .graphicsLayer { }
            .pressable { state.showPlace(place) }
            .semantics { selected = active }
            .background(if (on.value > 0.5f) Color.White.copy(alpha = 0.95f) else Color(0x470A1436))
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Label(
            state.placeName(place) + relative,
            size = 14.sp,
            lineHeight = 20.sp,
            weight = FontWeight.Medium,
            color = ink,
        )
        Label(
            Names.clock(clock.minute, state.language),
            size = 18.sp,
            lineHeight = 21.sp,
            weight = FontWeight.Bold,
            color = ink,
        )
    }
}

/** The two dates. The main language's date is the big one. */
@Composable
private fun Hero(state: PatroState, modifier: Modifier = Modifier) {
    val visible = animateFloatAsState(
        if (state.screen == Screen.TODAY || state.screen == Screen.MONTH) 1f else 0f,
        tween(250),
        label = "hero",
    )
    val day = state.day
    val language = state.language
    Row(
        modifier.fillMaxWidth().padding(start = 26.dp, end = 24.dp).graphicsLayer { alpha = visible.value },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        val nepaliDate = BigDate(
            Names.number(day.day, Language.NEPALI),
            "${Names.month(day.month, language)} ${Names.number(day.year, language)}",
            Names.weekday(day.weekday, Language.NEPALI),
        )
        val englishDate = BigDate(
            day.adDay.toString(),
            "${Names.adMonthShort(day.adMonth)} ${day.adYear}",
            Names.weekday(day.weekday, Language.ENGLISH),
        )
        DateBlock(if (state.isNepali) nepaliDate else englishDate, state.rolls, main = true)
        if (state.settings.showSecondDate) {
            DateBlock(if (state.isNepali) englishDate else nepaliDate, state.rolls, main = false)
        }
    }
}

private data class BigDate(val day: String, val month: String, val week: String)

@Composable
private fun DateBlock(date: BigDate, rolls: Int, main: Boolean) {
    val roll = remember { Animatable(1f) }
    var last by remember { mutableIntStateOf(rolls) }
    LaunchedEffect(rolls) {
        if (rolls == last) return@LaunchedEffect
        last = rolls
        roll.snapTo(0f)
        roll.animateTo(1f, tween(450, delayMillis = if (main) 0 else 50, easing = RollEasing))
    }
    Column(
        Modifier.graphicsLayer {
            translationY = (1 - roll.value) * 0.38f * size.height
            alpha = roll.value.coerceIn(0f, 1f)
        },
        horizontalAlignment = if (main) Alignment.Start else Alignment.End,
    ) {
        val align = if (main) TextAlign.Start else TextAlign.End
        Label(
            date.day,
            Modifier.height(if (main) 74.dp else 46.dp),
            size = if (main) 88.sp else 52.sp,
            lineHeight = if (main) 80.sp else 50.sp,
            weight = if (main) FontWeight.SemiBold else FontWeight.Medium,
            color = Color.White,
            align = align,
        )
        Label(
            date.month,
            size = 20.sp,
            lineHeight = 25.sp,
            weight = FontWeight.SemiBold,
            color = Color.White,
            align = align,
        )
        Label(date.week, size = 16.sp, lineHeight = 20.sp, color = Color.White, align = align)
    }
}

/** While the time is dragged, what it would be in the other places. Tap to come back to now. */
@Composable
private fun OtherClocks(state: PatroState, modifier: Modifier = Modifier) {
    val shown by remember(state) {
        derivedStateOf { state.screen == Screen.TODAY && kotlin.math.abs(state.shift) >= 10 && state.places.size > 1 }
    }
    AnimatedVisibility(shown, modifier, enter = fadeIn(tween(300)), exit = fadeOut(tween(150))) {
        val back = state.text("अहिलेमा फर्कनुहोस्", "Back to now")
        Row(
            Modifier.fillMaxWidth().height(32.dp).pressable(back) { state.glideShift(0.0) },
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (place in state.places.filter { it != state.place }.take(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Label(state.placeName(place), size = 14.5.sp, color = Color.White)
                    val time by remember(state, place) {
                        derivedStateOf { Names.clock(place.local(state.instant).minute, state.language) }
                    }
                    Label(time, size = 14.5.sp, weight = FontWeight.Bold, color = Color.White)
                }
            }
            LineIcon(
                "M3 6.5h6.5a3.5 3.5 0 0 1 0 7H6M5.8 3.5l-3 3 3 3",
                Color.White,
                size = 16.dp,
                viewport = 16f,
                stroke = 1.8f,
            )
        }
    }
}

private const val SUN = "M7.8 12A4.2 4.2 0 1 0 16.2 12A4.2 4.2 0 1 0 7.8 12ZM12 3v1.5M12 19.5V21M3 12h1.5M19.5 12H21" +
    "M5.6 5.6l1.1 1.1M17.3 17.3l1.1 1.1M18.4 5.6l-1.1 1.1M6.7 17.3l-1.1 1.1"
private const val CALENDAR =
    "M7 5H17A3.5 3.5 0 0 1 20.5 8.5V17A3.5 3.5 0 0 1 17 20.5H7A3.5 3.5 0 0 1 3.5 17V8.5A3.5 3.5 0 0 1 7 5Z" +
        "M3.5 10h17M8 2.5V6M16 2.5V6"
private const val CLOCK = "M3.5 12A8.5 8.5 0 1 0 20.5 12A8.5 8.5 0 1 0 3.5 12ZM12 7v5l3.3 2"
private const val SWAP = "M4 9h15l-4-4M20 15H5l4 4"

@Composable
private fun BottomBar(state: PatroState, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    Box(modifier.fillMaxWidth().background(colors.bar), contentAlignment = Alignment.TopCenter) {
        val x = animateDpAsState(97.5.dp * state.screen.ordinal, patroSpring(), label = "tab")
        Box(Modifier.width(390.dp).height(BottomBarHeight + LocalMetrics.current.bottom)) {
            Spacer(
                Modifier
                    .offset(17.dp, 10.dp)
                    .size(64.dp, 32.dp)
                    .graphicsLayer { translationX = x.value.toPx() }
                    .background(colors.thumb, RoundedCornerShape(16.dp)),
            )
            Row(Modifier.height(BottomBarHeight)) {
                Tab(state, Screen.TODAY, state.text("आज", "Today"), SUN, Modifier.weight(1f))
                Tab(state, Screen.MONTH, state.text("महिना", "Month"), CALENDAR, Modifier.weight(1f))
                Tab(state, Screen.WORLD, state.text("विश्व समय", "World"), CLOCK, Modifier.weight(1f))
                Tab(state, Screen.CONVERT, state.text("रूपान्तरण", "Convert"), SWAP, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Tab(state: PatroState, screen: Screen, name: String, icon: String, modifier: Modifier = Modifier) {
    val here = state.screen == screen
    Column(
        modifier
            .fillMaxHeight()
            .pressable(role = Role.Tab) { state.goTo(screen) }
            .semantics { selected = here }
            .padding(top = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        LineIcon(icon, LocalColors.current.ink)
        Label(name, size = 13.5.sp, lineHeight = 17.sp, weight = FontWeight.SemiBold)
    }
}

/** Settings and Places slide up over everything. */
@Composable
private fun Overlays(state: PatroState) {
    val metrics = LocalMetrics.current
    val colors = LocalColors.current
    val open = state.overlay
    var last by remember { mutableStateOf(Overlay.SETTINGS) }
    if (open != null) last = open
    val shown = animateFloatAsState(
        if (open != null) 1f else 0f,
        tween(420, easing = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f)),
        label = "overlay",
    )
    val present by remember { derivedStateOf { shown.value > 0f } }
    if (open == null && !present) return
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Spacer(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = shown.value * 0.5f }
                .background(Color(0xFF0A1024))
                .pointerInput(Unit) { detectTapGestures { state.overlay = null } },
        )
        val top = metrics.top + 36.dp
        Column(
            Modifier
                .width(minOf(metrics.width, 440.dp))
                .height(metrics.height)
                .graphicsLayer { translationY = top.toPx() + (1 - shown.value) * metrics.height.toPx() }
                .background(colors.background, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = top),
        ) {
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                val title = if (last ==
                    Overlay.SETTINGS
                ) {
                    state.text("सेटिङ", "Settings")
                } else {
                    state.text("ठाउँहरू", "Places")
                }
                Label(title, Modifier.weight(1f), size = 26.sp, weight = FontWeight.Bold)
                PillButton(state.text("भयो", "Done")) { state.overlay = null }
            }
            val panel = Modifier.fillMaxWidth().weight(1f)
            if (last == Overlay.SETTINGS) SettingsPanel(state, panel) else PlacesPanel(state, panel)
        }
    }
}

/** A quiet rounded button, such as Done or Add place. */
@Composable
fun PillButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(44.dp)
            .pressable(onClick = onClick)
            .background(LocalColors.current.bar, RoundedCornerShape(22.dp))
            .padding(horizontal = 17.dp),
        contentAlignment = Alignment.Center,
    ) { Label(text, weight = FontWeight.SemiBold) }
}
