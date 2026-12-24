package io.github.nepalopensystems.patro.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.FeedbackKind
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.Places
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.calendar.matches
import io.github.nepalopensystems.patro.ui.BaseText
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalFonts
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.MainButton
import io.github.nepalopensystems.patro.ui.pressable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

@Composable
fun PlacesPanel(state: PatroState, modifier: Modifier = Modifier) {
    val query = rememberTextFieldState()
    val wanted by remember(query) { derivedStateOf { query.text.toString().trim() } }
    // As chosen when the picker opened, so that no row moves under the finger.
    val yours = remember { state.places }
    val popular = remember(state.here) {
        val standIn = listOf(state.here).filter { it.id == Places.HERE }
        (standIn + Places.popular).filter { it !in yours }
    }
    val rest = remember(state.language, popular) {
        val byName = Collator.getInstance(Locale.forLanguageTag(if (state.isNepali) "ne" else "en"))
        val above = (yours + popular).toSet()
        Places.all.filter { it !in above }.sortedWith(compareBy(byName) { state.text(it.ne, it.en) })
    }
    val found = remember(wanted) { if (wanted.isEmpty()) emptyList() else state.find(wanted) }
    // A new search starts at the top.
    val list = remember(wanted) { LazyListState() }
    LaunchedEffect(Unit) { withContext(Dispatchers.Default) { Places.prepareSearch() } }
    Column(modifier.imePadding()) {
        SearchField(query, state.text("सहर वा देश खोज्नुहोस्", "Find a city or country"), Modifier.padding(top = 12.dp))
        if (wanted.isNotEmpty() && found.isEmpty()) {
            MissingPlace(state, wanted)
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp),
            state = list,
            contentPadding = PaddingValues(bottom = LocalMetrics.current.bottom + 8.dp),
        ) {
            if (wanted.isEmpty()) {
                section(state, "तपाईंका ठाउँ", "Your places", yours)
                section(state, "धेरैले राख्ने", "Popular", popular)
                section(state, "सबै ठाउँ", "All places", rest)
            } else {
                rows(state, found)
            }
        }
    }
}

private fun LazyListScope.section(state: PatroState, ne: String, en: String, places: List<Place>) {
    if (places.isEmpty()) return
    item(key = "header $en", contentType = "header") {
        Label(
            state.text(ne, en),
            Modifier.padding(top = 14.dp, bottom = 2.dp).semantics { heading() },
            size = 14.5.sp,
            weight = FontWeight.SemiBold,
            color = LocalColors.current.mute,
        )
    }
    rows(state, places)
}

private fun LazyListScope.rows(state: PatroState, places: List<Place>) {
    items(places, key = Place::id, contentType = { "place" }) { PlaceRow(state, it) }
}

/** The search, with the stand-in for where the person is on top when it matches. */
internal fun PatroState.find(query: String): List<Place> {
    val standIn = listOf(here).filter { it.id == Places.HERE && it.matches(query) }
    return standIn + Places.find(query)
}

@Composable
private fun MissingPlace(state: PatroState, name: String) {
    Column(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Label(
            state.text("“$name” भेटिएन", "“$name” is not here yet"),
            size = 18.sp,
            weight = FontWeight.SemiBold,
            maxLines = 2,
            align = TextAlign.Center,
        )
        Label(
            state.text("भन्नुहोस्, हामी थप्छौँ।", "Tell us and we will add it."),
            Modifier.padding(top = 2.dp),
            size = 15.5.sp,
            lineHeight = 21.sp,
            color = LocalColors.current.mute,
        )
        MainButton(
            state.text("यो ठाउँ थपिदिनुहोस्", "Ask for this place"),
            Modifier.padding(top = 16.dp),
            height = 48.dp,
            size = 16.5.sp,
        ) { state.giveFeedback(FeedbackKind.WISH, name) }
    }
}

@Composable
internal fun SearchField(
    query: TextFieldState,
    hint: String,
    modifier: Modifier = Modifier,
    focus: FocusRequester? = null,
) {
    val colors = LocalColors.current
    val family = LocalFonts.current.text
    val style = remember(colors.ink, family) {
        BaseText.merge(TextStyle(color = colors.ink, fontSize = 17.sp, fontFamily = family))
    }
    BasicTextField(
        state = query,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(if (focus == null) Modifier else Modifier.focusRequester(focus))
            .semantics { contentDescription = hint },
        textStyle = style,
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(colors.ink),
        decorator = { field ->
            Box(
                Modifier.background(colors.bar, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.text.isEmpty()) Label(hint, size = 17.sp, color = colors.mute)
                field()
            }
        },
    )
}

@Composable
private fun PlaceRow(state: PatroState, place: Place) {
    val colors = LocalColors.current
    val chosen = place in state.places
    val locked = place == state.home
    val time by remember(state, place) {
        derivedStateOf { Names.clock(place.local(state.instant).minute, state.language) }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(62.dp)
            .pressable(role = Role.Checkbox, enabled = !locked, dip = 0.98f) { state.togglePlace(place) }
            .semantics { toggleableState = ToggleableState(chosen) }
            .drawBehind {
                val line = 1.dp.toPx()
                drawRect(
                    colors.line,
                    topLeft = center.copy(x = 0f, y = size.height - line),
                    size = size.copy(height = line),
                )
            },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Label(
                state.text(place.ne, place.en),
                size = 18.sp,
                lineHeight = 22.sp,
                weight = FontWeight.SemiBold,
                autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 18.sp),
            )
            Label(state.text(place.countryNe, place.countryEn), size = 14.5.sp, lineHeight = 19.sp, color = colors.mute)
        }
        Label(time, size = 17.sp, color = colors.mute)
        Check(chosen, locked)
    }
}

@Composable
private fun Check(on: Boolean, locked: Boolean) {
    val colors = LocalColors.current
    val accent = if (locked) colors.switchOff else colors.button
    val fill = animateColorAsState(if (on) accent else accent.copy(alpha = 0f), tween(200), label = "fill")
    val rim = animateColorAsState(if (on) accent else colors.grab, tween(200), label = "rim")
    val tick = animateFloatAsState(if (on) 1f else 0f, tween(200), label = "tick")
    Box(
        Modifier
            .size(28.dp)
            .drawBehind {
                drawCircle(fill.value)
                val stroke = 2.dp.toPx()
                drawCircle(rim.value, radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
            },
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(
            "M3.5 8.5l3 3 6-7",
            Color.White,
            Modifier.graphicsLayer { alpha = tick.value },
            size = 16.dp,
            viewport = 16f,
            stroke = 2.6f,
        )
    }
}
