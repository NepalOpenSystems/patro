package io.github.nepalopensystems.patro.pages

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.settings.TILE_MINUTE
import io.github.nepalopensystems.patro.sky.SkyCrop
import io.github.nepalopensystems.patro.sky.SkyPicture
import io.github.nepalopensystems.patro.theme.MAX_OWN_THEMES
import io.github.nepalopensystems.patro.theme.OwnTheme
import io.github.nepalopensystems.patro.theme.PatroTheme
import io.github.nepalopensystems.patro.theme.Starter
import io.github.nepalopensystems.patro.theme.ThemeMaker
import io.github.nepalopensystems.patro.theme.ThemePicture
import io.github.nepalopensystems.patro.theme.ThemeShelf
import io.github.nepalopensystems.patro.theme.toTheme
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.MainButton
import io.github.nepalopensystems.patro.ui.RollEasing
import io.github.nepalopensystems.patro.ui.pressable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Enough pixels for the picture in a small tile. */
private const val TILE_SIDE = 480

internal const val LOCK =
    "M7 10.500V8a5 5 0 0 1 10 0v2.500M6.500 10.500h11A1.500 1.500 0 0 1 19 12v7a1.500 1.500 0 0 1" +
        "-1.500 1.500h-11A1.500 1.500 0 0 1 5 19v-7a1.500 1.500 0 0 1 1.500-1.500z"

/** The person's own themes: the list, the place to make one, and a card for each. */
@Composable
fun ThemesPage(state: PatroState, modifier: Modifier = Modifier) {
    val maker = state.maker
    BackHandler(maker.view != ThemeMaker.View.LIST) { leave(state) }
    Crossfade(maker.view, modifier, tween(220), label = "themes") { view ->
        when (view) {
            ThemeMaker.View.LIST -> ThemeList(state)
            ThemeMaker.View.EDIT -> ThemeEditor(state)
            ThemeMaker.View.CARD -> maker.shown?.let(state.themes::find)?.let { ThemeCard(state, it) }
        }
    }
}

/** Back to the list. A theme that was being made can be picked up again for a moment. */
internal fun leave(state: PatroState) {
    val maker = state.maker
    val unsaved = maker.view == ThemeMaker.View.EDIT && maker.isChanged
    maker.view = ThemeMaker.View.LIST
    if (unsaved) {
        state.say(state.text("थिम राखिएन", "Theme not saved")) { maker.view = ThemeMaker.View.EDIT }
    }
}

/** [own] with its picture, which appears once it is read. */
@Composable
internal fun ownTheme(state: PatroState, own: OwnTheme, side: Int = TILE_SIDE): PatroTheme {
    val image by produceState(state.themes.theme(own).picture?.image, own.picture, state.themes.arrivals) {
        val version = own.picture
        value = if (version == null) null else state.themes.read(version, side) ?: value
    }
    return remember(own, image) { state.themes.theme(own, image) }
}

@Composable
private fun ThemeList(state: PatroState) {
    val colors = LocalColors.current
    val metrics = LocalMetrics.current
    Box(Modifier.fillMaxSize().background(colors.page), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.width(390.dp).padding(top = metrics.top + 6.dp)) {
            Row(
                Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackButton(state, Color.Transparent) { state.page = null }
                Label(
                    state.text("आफ्नै थिम", "Your own themes"),
                    Modifier.padding(start = 2.dp).semantics { heading() },
                    size = 24.sp,
                    weight = FontWeight.Bold,
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 19.dp, end = 19.dp, top = 8.dp, bottom = metrics.bottom + 24.dp),
            ) {
                Invitation(state)
                if (state.themes.own.isNotEmpty()) Mine(state)
            }
        }
    }
}

private val InvitationShade = Brush.verticalGradient(
    0f to Color(0x4D081238),
    0.4f to Color(0x29081238),
    0.55f to Color(0x00081238),
)

/** What can be made here, shown rather than told: a sky with a kite in it. */
@Composable
private fun Invitation(state: PatroState) {
    val resources = LocalResources.current
    val kite = Starter.KITE
    val image by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) { BitmapFactory.decodeResource(resources, kite.drawable).asImageBitmap() }
    }
    val theme = remember(image) {
        OwnTheme("", "", kite.hues.first()).toTheme(image?.let { ThemePicture(it, kite.at) })
    }
    Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(28.dp))) {
        SkyPicture(
            theme,
            state.home,
            state.home.local(state.now).serial,
            SkyCrop(20f, 66f, 350f, 298f),
            { 560.0 },
            Modifier.fillMaxSize(),
        )
        Spacer(Modifier.fillMaxSize().background(InvitationShade))
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 18.dp)) {
            Label(
                state.text("आफ्नो आकाश, आफ्नै तस्बिर", "Your sky, your picture"),
                size = 26.sp,
                lineHeight = 32.sp,
                weight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
            )
            Label(
                state.text(
                    "तस्बिर राख्नुहोस्, सार्नुहोस्, नाम दिनुहोस्।",
                    "Add a picture, place it, give it a name.",
                ),
                Modifier.padding(top = 2.dp),
                lineHeight = 22.sp,
                color = Color.White,
                maxLines = 2,
            )
        }
        MainButton(
            state.text("थिम बनाउनुहोस्", "Make a theme"),
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(14.dp),
            background = Color.White,
            color = Color(0xFF16213E),
        ) {
            if (state.themes.isFull) {
                val most = Names.number(MAX_OWN_THEMES, state.language)
                state.say(
                    state.text(
                        "$most थिम पुगे। नयाँका लागि एउटा मेटाउनुहोस्।",
                        "You have $most themes. Delete one to make room.",
                    ),
                )
            } else {
                state.maker.start()
            }
        }
    }
}

@Composable
private fun Mine(state: PatroState) {
    Column {
        Label(
            state.text("तपाईंका", "Yours"),
            Modifier.padding(start = 4.dp, top = 26.dp, bottom = 10.dp).semantics { heading() },
            lineHeight = 22.sp,
            weight = FontWeight.SemiBold,
            color = LocalColors.current.mute,
        )
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            for (pair in state.themes.own.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (own in pair) Tile(state, own, Modifier.weight(1f))
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** The part of the sky with the picture in it. */
private fun cropOf(own: OwnTheme) = when {
    own.picture == null -> SkyCrop(110f, 170f, 170f, 128f)
    own.width > 300 -> SkyCrop(100f, 196f, 220f, 166f)
    else -> SkyCrop((own.x - 105).coerceIn(0f, 180f), minOf(196f, own.y - 79), 210f, 158f)
}

@Composable
private fun Tile(state: PatroState, own: OwnTheme, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    Column(modifier.pressable { state.maker.show(own.id) }) {
        SkyPicture(
            ownTheme(state, own),
            state.home,
            state.home.local(state.now).serial,
            cropOf(own),
            { TILE_MINUTE },
            Modifier.fillMaxWidth().height(128.dp).clip(RoundedCornerShape(22.dp)),
        )
        Label(
            own.name,
            Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp),
            size = 17.sp,
            lineHeight = 22.sp,
            weight = FontWeight.SemiBold,
        )
        Row(
            Modifier.padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LineIcon(LOCK, colors.mute, size = 14.dp, stroke = 2.2f)
            Label(state.text("तपाईं मात्र", "Only you"), size = 14.sp, lineHeight = 19.sp, color = colors.mute)
        }
    }
}

/** A theme as it looks on a phone, with the button to wear it. */
@Composable
private fun ThemeCard(state: PatroState, own: OwnTheme) {
    val scope = rememberCoroutineScope()
    val metrics = LocalMetrics.current
    val theme = ownTheme(state, own, ThemeShelf.FULL_SIDE)
    val colors = theme.colors(LocalColors.current.isDark)
    val using = state.settings.theme == own.id
    Box(
        Modifier.fillMaxSize().background(if (colors.isDark) colors.background else colors.bar),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .width(390.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(top = metrics.top + 44.dp, bottom = metrics.bottom + 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Miniature(state, theme)
            Label(
                own.name,
                Modifier.padding(start = 24.dp, end = 24.dp, top = 26.dp).semantics { heading() },
                size = 30.sp,
                lineHeight = 38.sp,
                weight = FontWeight.Bold,
                color = colors.ink,
                align = TextAlign.Center,
                maxLines = 2,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LineIcon(LOCK, colors.mute, size = 17.dp, stroke = 2.1f)
                Label(
                    state.text("तपाईंले बनाएको, तपाईं मात्रका लागि", "Made by you, only for you"),
                    lineHeight = 22.sp,
                    color = colors.mute,
                )
            }
            MainButton(
                if (using) {
                    state.text("यही चलिरहेको छ", "In use now")
                } else {
                    state.text("यो थिम चलाउनुहोस्", "Use this theme")
                },
                Modifier.padding(start = 24.dp, end = 24.dp, top = 26.dp).fillMaxWidth(),
                height = 56.dp,
                size = 18.5.sp,
                background = colors.button,
            ) {
                if (!using) {
                    val image = theme.picture?.image
                    if (own.picture != null && image != null) state.themes.hold(own.picture, image)
                    state.choose { it.copy(theme = own.id) }
                    state.say(state.text("थिम लाग्यो", "Theme is on"))
                }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(state.text("सच्याउने", "Edit"), colors.ink) {
                    scope.launch {
                        val image = own.picture?.let { state.themes.read(it, ThemeShelf.FULL_SIDE) }
                        state.maker.edit(own, image)
                    }
                }
                TextButton(state.text("मेटाउने", "Delete"), colors.red) { delete(state, own) }
            }
        }
        BackButton(state, Color.Transparent, Modifier.align(Alignment.TopStart).padding(10.dp, metrics.top + 6.dp)) {
            state.maker.view = ThemeMaker.View.LIST
        }
    }
}

/** Gone at once, and back again with one tap for as long as the note shows. */
private fun delete(state: PatroState, own: OwnTheme) {
    val at = state.themes.own.indexOf(own)
    val using = state.settings.theme == own.id
    state.maker.view = ThemeMaker.View.LIST
    state.themes.remove(own.id)
    if (using) state.update { it.copy(theme = "himal") }
    state.say(state.text("थिम हट्यो", "Theme deleted")) {
        state.themes.insert(own, at)
        if (using) state.update { it.copy(theme = own.id) }
    }
}

@Composable
internal fun TextButton(text: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(48.dp).pressable(onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Label(text, weight = FontWeight.SemiBold, color = color) }
}

/** A small phone, a little askew, that lands on the page. */
@Composable
private fun Miniature(state: PatroState, theme: PatroTheme) {
    val colors = theme.colors(LocalColors.current.isDark)
    val today = state.home.local(state.now).serial
    val landing = remember { Animatable(0f) }
    LaunchedEffect(Unit) { landing.animateTo(1f, tween(700, easing = RollEasing)) }
    Box(
        Modifier
            .clearAndSetSemantics { }
            .size(252.dp, 450.dp)
            .graphicsLayer {
                val left = 1 - landing.value
                translationY = left * 60.dp.toPx()
                rotationZ = -2.5f - 4.5f * left
                scaleX = 1 - 0.14f * left
                scaleY = scaleX
                alpha = landing.value.coerceIn(0f, 1f)
            }
            .background(Color(0xFF101A3C), RoundedCornerShape(45.dp))
            .padding(7.dp)
            .clip(RoundedCornerShape(38.dp))
            .background(colors.background),
    ) {
        SkyPicture(
            theme,
            state.home,
            today,
            SkyCrop(0f, 0f, 390f, 436f),
            { 1000.0 },
            Modifier.fillMaxWidth().height(266.dp),
        )
        MiniatureDates(state, today)
        Column(
            Modifier
                .offset(y = 250.dp)
                .fillMaxWidth()
                .height(200.dp)
                .background(colors.background, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .padding(start = 12.dp, end = 12.dp, top = 14.dp),
        ) {
            val day = PatroCalendar.day(today) ?: return@Column
            Label(
                monthOf(state, today),
                Modifier.padding(start = 6.dp, bottom = 6.dp),
                size = 17.sp,
                lineHeight = 22.sp,
                weight = FontWeight.Bold,
                color = colors.ink,
            )
            for (week in 0 until 3) {
                Row {
                    for (weekday in 0 until 7) {
                        val each = PatroCalendar.day(today - day.weekday - 7 + week * 7 + weekday)
                        val isToday = each?.serial == today
                        Box(
                            Modifier
                                .weight(1f)
                                .height(34.dp)
                                .background(
                                    if (isToday) colors.button else Color.Transparent,
                                    RoundedCornerShape(11.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (each == null) return@Box
                            Label(
                                if (state.isNepali) Names.number(each.day, Language.NEPALI) else each.adDay.toString(),
                                size = 17.sp,
                                weight = FontWeight.SemiBold,
                                color = when {
                                    isToday -> Color.White
                                    each.isDayOff -> colors.red
                                    else -> colors.ink
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniatureDates(state: PatroState, today: Int) {
    val day = PatroCalendar.day(today) ?: return
    val nepali = Names.number(day.day, Language.NEPALI)
    val english = day.adDay.toString()
    Row(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 34.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Label(
            if (state.isNepali) nepali else english,
            size = 58.sp,
            lineHeight = 56.sp,
            weight = FontWeight.SemiBold,
            color = Color.White,
        )
        Label(
            if (state.isNepali) english else nepali,
            size = 34.sp,
            lineHeight = 40.sp,
            weight = FontWeight.Medium,
            color = Color.White,
        )
    }
}

private fun monthOf(state: PatroState, serial: Int): String {
    val day = PatroCalendar.day(serial) ?: return ""
    return if (state.isNepali) {
        "${Names.month(day.month, state.language)} ${Names.number(day.year, state.language)}"
    } else {
        "${Names.adMonthShort(day.adMonth)} ${day.adYear}"
    }
}
