package io.github.nepalopensystems.patro.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.Places
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.sky.SkyCrop
import io.github.nepalopensystems.patro.sky.SkyPicture
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalTheme
import io.github.nepalopensystems.patro.ui.MainButton
import io.github.nepalopensystems.patro.ui.SettleEasing
import io.github.nepalopensystems.patro.ui.pressable

/** Where many Nepalis abroad live, offered without a search. */
private val Offered = listOf("doh", "dxb", "kul", "tyo", "syd", "nyc", "lon", "sel")
private const val MAX_PANES = 4
private const val MOST_CHIPS = 12

/**
 * The second question of the first open. The place is a guess from the phone's time zone, so no permission is needed,
 * and nothing is added until the person agrees.
 */
@Composable
internal fun PlaceQuestion(state: PatroState, modifier: Modifier = Modifier, onDone: (List<Place>) -> Unit) {
    val colors = LocalColors.current
    val here = state.here
    val away = here != Places.Kathmandu
    var pickedIds by rememberSaveable { mutableStateOf(if (away) listOf(here.id) else emptyList()) }
    val picked = pickedIds.mapNotNull { id -> if (id == here.id) here else Places.byId(id) }
    val name = state.text(here.ne, here.en)
    val title = if (away) {
        state.text("तपाईं ${name}मा हुनुहुन्छ जस्तो छ", "Looks like you are in $name")
    } else {
        state.text("तपाईं नेपालमा हुनुहुन्छ जस्तो छ", "Looks like you are in Nepal")
    }
    val detail = if (away) {
        state.text(
            "पात्रोमा थप्ने? नेपालको र ${name}को समय सँगै देखिन्छ।",
            "Add it to your calendar? You will see $name and Nepal side by side.",
        )
    } else {
        state.text(
            "पात्रो तयार छ। विदेशमा आफन्त छन् भने त्यहाँको समय पनि राख्नुहोस्।",
            "Your calendar is ready. Family abroad? Keep their time here too.",
        )
    }
    Column(
        modifier
            .widthIn(max = 366.dp)
            .fillMaxWidth()
            .background(colors.background, RoundedCornerShape(32.dp))
            .semantics {
                paneTitle = title
                isTraversalGroup = true
            }
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
    ) {
        Panes(state, (picked + Places.Kathmandu).takeLast(MAX_PANES))
        Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 14.dp)) {
            Label(
                title,
                Modifier.semantics { heading() },
                size = 25.sp,
                lineHeight = 32.sp,
                weight = FontWeight.Bold,
                maxLines = 2,
            )
            Label(
                detail,
                Modifier.padding(top = 3.dp),
                size = 16.sp,
                lineHeight = 22.sp,
                color = colors.mute,
                maxLines = 3,
            )
            MorePlaces(state, picked) { place ->
                if (place.id in pickedIds) {
                    pickedIds = pickedIds - place.id
                } else if (state.hasRoomFor(place, pickedIds + Places.Kathmandu.id)) {
                    // Nepal is always kept too, so it counts.
                    pickedIds = pickedIds + place.id
                }
            }
            MainButton(addText(state, picked), Modifier.fillMaxWidth().padding(top = 12.dp), height = 56.dp) {
                onDone(picked)
            }
            Box(
                Modifier.fillMaxWidth().height(48.dp).then(
                    if (picked.isEmpty()) Modifier else Modifier.pressable { onDone(emptyList()) },
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (picked.isNotEmpty()) {
                    Label(
                        state.text("अहिले होइन", "Not now"),
                        size = 16.5.sp,
                        weight = FontWeight.SemiBold,
                        color = colors.mute,
                    )
                }
            }
        }
    }
}

private fun addText(state: PatroState, picked: List<Place>): String = when (picked.size) {
    0 -> state.text("नेपालको समयबाट सुरु गर्नुहोस्", "Start with Nepal time")

    1 -> state.text("${picked[0].ne} थप्नुहोस्", "Add ${picked[0].en}")

    else -> state.text(
        "${Names.number(picked.size, state.language)} ठाउँ थप्नुहोस्",
        "Add ${picked.size} places",
    )
}

private val PaneShade = Brush.verticalGradient(
    0f to Color(0x6B0A1436),
    0.5f to Color(0x330A1436),
    0.7f to Color(0x000A1436),
)

/** The sky right now over each place, side by side. A new one opens up from nothing. */
@Composable
private fun Panes(state: PatroState, places: List<Place>) {
    val timeSize = when (places.size) {
        1 -> 24.sp
        2 -> 22.sp
        3 -> 17.sp
        else -> 14.sp
    }
    Row(Modifier.fillMaxWidth().height(128.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (place in places) {
            key(place.id) {
                val grown = remember { Animatable(0.001f) }
                LaunchedEffect(Unit) { grown.animateTo(1f, tween(500, easing = SettleEasing)) }
                val moment = place.local(state.now)
                Box(Modifier.weight(grown.value).clip(RoundedCornerShape(22.dp))) {
                    SkyPicture(
                        LocalTheme.current,
                        place,
                        moment.serial,
                        SkyCrop(196f, 212f, 194f, 112f),
                        { moment.minute },
                        Modifier.fillMaxSize(),
                    )
                    Spacer(Modifier.fillMaxSize().background(PaneShade))
                    Column(Modifier.padding(start = 13.dp, end = 6.dp, top = 11.dp)) {
                        Label(
                            state.placeName(place),
                            size = 14.5.sp,
                            lineHeight = 19.sp,
                            weight = FontWeight.Medium,
                            color = Color.White,
                            maxLines = 2,
                            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.5.sp),
                        )
                        Label(
                            Names.clock(moment.minute, state.language),
                            size = timeSize,
                            lineHeight = 26.sp,
                            weight = FontWeight.Bold,
                            color = Color.White,
                            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = timeSize),
                        )
                    }
                }
            }
        }
    }
}

/** A few places to tap, and a search through all of them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MorePlaces(state: PatroState, picked: List<Place>, onFlip: (Place) -> Unit) {
    Column {
        val colors = LocalColors.current
        var searching by rememberSaveable { mutableStateOf(false) }
        val query = rememberTextFieldState()
        val focus = remember { FocusRequester() }
        LaunchedEffect(searching) { if (searching) focus.requestFocus() }
        val title = state.text("अरू ठाउँ पनि?", "Any other places?")
        Row(Modifier.fillMaxWidth().height(48.dp).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (searching) {
                    SearchField(
                        query,
                        state.text("सहर वा देश खोज्नुहोस्", "Find a city or country"),
                        focus = focus,
                    )
                } else {
                    Label(title, weight = FontWeight.SemiBold)
                }
            }
            val label = if (searching) {
                state.text("खोज बन्द गर्नुहोस्", "Close search")
            } else {
                state.text("ठाउँ खोज्नुहोस्", "Find a place")
            }
            Box(
                Modifier
                    .size(48.dp)
                    .pressable {
                        query.clearText()
                        searching = !searching
                    }
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                LineIcon(
                    if (searching) {
                        "M5.5 5.5l11 11M16.5 5.5l-11 11"
                    } else {
                        "M9.5 3.5a6 6 0 1 0 0 12 6 6 0 0 0 0-12M14 14l4.5 4.5"
                    },
                    colors.ink,
                    size = 22.dp,
                    viewport = 22f,
                    stroke = 2.1f,
                )
            }
        }
        val wanted = query.text.toString().trim()
        val found = remember(wanted) { if (wanted.isEmpty()) emptyList() else state.find(wanted) }
        val shown = if (wanted.isNotEmpty()) {
            // Only three rows of chips show, so there is no need to make more.
            found.filter { it != Places.Kathmandu }.take(MOST_CHIPS)
        } else {
            // The guess first, then what was found by searching, then the usual ones.
            (listOf(state.here) + picked.filter { it.id !in Offered } + Offered.mapNotNull(Places::byId))
                .filter { it != Places.Kathmandu }
                .distinct()
        }
        FlowRow(
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .height(152.dp)
                .clipToBounds()
                .semantics {
                    contentDescription = title
                    isTraversalGroup = true
                },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            maxLines = 3,
        ) {
            for (place in shown) key(place.id) { PlaceChip(state, place, place in picked) { onFlip(place) } }
            if (shown.isEmpty()) {
                Label(
                    state.text("यो नामको ठाउँ भेटिएन", "No place with that name"),
                    Modifier.padding(4.dp, 12.dp),
                    color = colors.mute,
                )
            }
        }
    }
}

@Composable
private fun PlaceChip(state: PatroState, place: Place, on: Boolean, onFlip: () -> Unit) {
    val colors = LocalColors.current
    val fill = animateColorAsState(if (on) colors.accent else colors.bar, tween(200), label = "chip")
    val ink = if (on) Color.White else colors.ink
    Row(
        Modifier
            .height(44.dp)
            .pressable(role = Role.Checkbox, onClick = onFlip)
            .semantics { toggleableState = ToggleableState(on) }
            .drawBehind { drawRoundRect(fill.value, cornerRadius = CornerRadius(size.height / 2)) }
            .padding(start = 12.dp, end = 15.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(
            if (on) "M3 8.5l3.3 3.3L13 5" else "M8 3.5v9M3.5 8h9",
            ink,
            size = 16.dp,
            viewport = 16f,
            stroke = 2.3f,
        )
        Label(state.text(place.ne, place.en), weight = FontWeight.SemiBold, color = ink)
    }
}
