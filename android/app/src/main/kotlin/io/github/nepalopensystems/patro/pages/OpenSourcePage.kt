package io.github.nepalopensystems.patro.pages

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import io.github.nepalopensystems.patro.FeedbackKind
import io.github.nepalopensystems.patro.Page
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.settings.REPOSITORY
import io.github.nepalopensystems.patro.settings.open
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.LocalReduceMotion
import io.github.nepalopensystems.patro.ui.MainButton
import io.github.nepalopensystems.patro.ui.SettleEasing
import io.github.nepalopensystems.patro.ui.pressable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Long enough to watch the thread being woven before the page goes where the work is. */
private const val WEAVING_MILLIS = 1_900L
private const val NOTE_MILLIS = 2_600L
private const val PASS_MILLIS = 1_000

/** A way to help, with the colour of the thread it adds. */
private enum class Way(
    val thread: Color,
    val ne: String,
    val en: String,
    val detailNe: String,
    val detailEn: String,
    val staysInApp: Boolean = false,
) {
    CORRECT(
        Color(0xFFD3202F),
        "मिति वा बिदा सच्याउनुहोस्",
        "Correct a date or holiday",
        "एक मिनेट लाग्छ",
        "Takes a minute",
        staysInApp = true,
    ),
    TRANSLATE(
        Color(0xFFF2A81D),
        "अनुवाद गर्नुहोस्",
        "Translate",
        "मैथिली, नेपाल भाषा, तामाङ वा तपाईंको भाषा",
        "Maithili, Tamang or your own language",
    ),
    THEME(
        Color(0xFF2F7FD0),
        "थिम बनाउनुहोस्",
        "Draw a theme",
        "तपाईंको ठाउँको आकाश र रङ",
        "The sky and colours of your place",
    ),
    CODE(
        Color(0xFF1E8F6B),
        "कोड लेख्नुहोस्",
        "Write code",
        "फोन, Mac, वेब, Windows र Linux",
        "Phones, Mac, web, Windows and Linux",
    ),
    TELL(
        Color(0xFF7A3FB0),
        "साथीलाई सुनाउनुहोस्",
        "Tell a friend",
        "लिङ्क कपी हुन्छ",
        "Copies the link",
        staysInApp = true,
    ),
}

/** A new one for every showing, so that the same words stay up again for their full time. */
private class Note(val text: String)

/** What has happened since the page opened. */
@Stable
private class Visit(threads: List<Int>, private val onThreads: (List<Int>) -> Unit) {
    var threads by mutableStateOf(threads)
        private set

    /** Goes up with every thread added. */
    var taps by mutableIntStateOf(0)
        private set
    var chosen: Way? = null
        private set
    var note by mutableStateOf<Note?>(null)

    fun add(way: Way, note: String) {
        threads = threads + way.ordinal
        onThreads(threads)
        chosen = way
        this.note = Note(note)
        taps++
    }
}

@Composable
fun OpenSourcePage(state: PatroState, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val metrics = LocalMetrics.current
    val scroll = rememberScrollState()
    var kept by rememberSaveable { mutableStateOf(listOf<Int>()) }
    val visit = remember { Visit(kept) { kept = it } }
    WeaveThenGo(state, visit, scroll)

    Box(modifier.background(colors.background)) {
        Column(Modifier.verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
            Loom(visit)
            Words(state, visit, Modifier.width(390.dp))
        }
        StatusBarBacking(scroll)
        val glass = if (colors.isDark) Color(0xFF141834).copy(alpha = 0.7f) else Color.White.copy(alpha = 0.86f)
        Box(Modifier.align(Alignment.TopCenter).width(390.dp)) {
            BackButton(state, glass, Modifier.padding(start = 10.dp, top = metrics.top + 4.dp)) { state.page = null }
        }
        NotePill(
            visit.note,
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 24.dp, end = 24.dp, bottom = metrics.bottom + 26.dp),
        )
    }
}

/** The cloth with its two clocks: one for the opening, and a new one for each added thread. */
@Composable
private fun Loom(visit: Visit) {
    val still = LocalReduceMotion.current
    val opening = remember { Animatable(if (still) DHAKA_OPENING_SECONDS else 0f) }
    LaunchedEffect(still) {
        if (still) {
            opening.snapTo(DHAKA_OPENING_SECONDS)
        } else {
            val left = DHAKA_OPENING_SECONDS - opening.value
            opening.animateTo(DHAKA_OPENING_SECONDS, tween((left * 1000).toInt(), easing = LinearEasing))
        }
    }
    val pass = remember(visit.taps) { Animatable(if (visit.taps == 0 || still) 1f else 0f) }
    LaunchedEffect(pass) { pass.animateTo(1f, tween(PASS_MILLIS, easing = LinearEasing)) }
    val threads = remember(visit.threads) { visit.threads.map { Way.entries[it].thread } }
    OpenSourceLoom(threads, opening = { opening.value }, pass = { pass.value })
}

/** After a tap: up to the loom, wait while the thread is woven, then go. Another tap starts over. */
@Composable
private fun WeaveThenGo(state: PatroState, visit: Visit, scroll: ScrollState) {
    val context = LocalContext.current
    LaunchedEffect(visit.taps) {
        val way = visit.chosen ?: return@LaunchedEffect
        launch { scroll.animateScrollTo(0) }
        delay(WEAVING_MILLIS)
        if (state.page != Page.OPEN_SOURCE) return@LaunchedEffect
        when (way) {
            Way.CORRECT -> state.giveFeedback(FeedbackKind.WRONG_DATE)

            Way.TELL -> {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("Patro", REPOSITORY))
                visit.note = Note(state.text("लिङ्क कपी भयो", "Link copied"))
            }

            Way.TRANSLATE, Way.THEME, Way.CODE -> context.open(REPOSITORY.toUri(), state)
        }
    }
    LaunchedEffect(visit.note) {
        if (visit.note == null) return@LaunchedEffect
        delay(NOTE_MILLIS)
        visit.note = null
    }
}

@Composable
private fun Words(state: PatroState, visit: Visit, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val context = LocalContext.current
    Column(modifier.padding(start = 24.dp, top = 18.dp, end = 24.dp, bottom = LocalMetrics.current.bottom + 34.dp)) {
        Label(
            state.text("यो पात्रो सबैको हो", "This calendar belongs to everyone"),
            Modifier.semantics { heading() },
            size = 31.sp,
            lineHeight = 38.sp,
            weight = FontWeight.Bold,
            maxLines = 3,
        )
        Label(
            state.text(
                "पात्रोको कोड सार्वजनिक छ। यो कसरी बनेको छ, जोसुकैले हेर्न सक्छ, र सच्याउन र अझ राम्रो बनाउन सघाउन सक्छ।",
                "Patro’s code is public. Anyone can see how it is made, and help fix it and make it better.",
            ),
            Modifier.padding(top = 8.dp),
            size = 17.5.sp,
            lineHeight = 26.sp,
            color = colors.mute,
            maxLines = 6,
        )
        Column(Modifier.padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Reason(
                "M9 22s5-8.500 13-8.500S35 22 35 22s-5 8.500-13 8.500S9 22 9 22z" +
                    "M22 18a4 4 0 1 0 0 8 4 4 0 0 0 0-8z",
                state.text("लुकाइएको केही छैन", "Nothing is hidden"),
                state.text(
                    "मिति र तिथि कसरी निकालिन्छ, तपाईंको जानकारी कहाँ जान्छ, जोसुकैले जाँच्न सक्छ।",
                    "Anyone can check how dates and tithi are worked out, and where your information goes.",
                ),
            )
            Reason(
                "M12 14h20v18H12zM12 19.500h20M17 11v5M27 11v5M17.500 25.500l3 3 6-5.500",
                state.text("गल्ती मिलेर सच्याउँछौँ", "Mistakes get fixed together"),
                state.text(
                    "एक जनाले बिदा वा तिथि नमिलेको देखे, सबैको पात्रो सच्चिन्छ।",
                    "When one person spots a wrong holiday or tithi, everyone’s calendar is put right.",
                ),
            )
        }
        Label(
            state.text("तपाईंको धागो थप्नुहोस्", "Add your thread"),
            Modifier.padding(top = 34.dp).semantics { heading() },
            size = 25.sp,
            lineHeight = 32.sp,
            weight = FontWeight.Bold,
            maxLines = 2,
        )
        Label(
            state.text("कोड लेख्न आउनु पर्दैन।", "You do not have to write code."),
            Modifier.padding(top = 2.dp, bottom = 12.dp),
            size = 16.5.sp,
            lineHeight = 23.sp,
            color = colors.mute,
            maxLines = 2,
        )
        Ways(state, visit)
        MainButton(
            state.text("GitHub मा हेर्नुहोस्", "See it on GitHub"),
            Modifier.padding(top = 22.dp).fillMaxWidth(),
            height = 56.dp,
            background = colors.ink,
            color = colors.background,
        ) { context.open(REPOSITORY.toUri(), state) }
        Label(
            REPOSITORY.removePrefix("https://"),
            Modifier.fillMaxWidth().padding(top = 10.dp),
            size = 15.sp,
            lineHeight = 21.sp,
            color = colors.mute,
            align = TextAlign.Center,
        )
    }
}

@Composable
private fun Reason(icon: String, title: String, detail: String, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    Row(modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        LineIcon(
            icon,
            colors.icon,
            Modifier.background(colors.bar, RoundedCornerShape(14.dp)),
            size = 44.dp,
            viewport = 44f,
            stroke = 2.2f,
        )
        Column(Modifier.padding(top = 2.dp)) {
            Label(title, size = 18.5.sp, lineHeight = 24.sp, weight = FontWeight.Bold, maxLines = 3)
            Label(
                detail,
                Modifier.padding(top = 1.dp),
                size = 16.sp,
                lineHeight = 23.sp,
                color = colors.mute,
                maxLines = 5,
            )
        }
    }
}

/** The five ways, a little wider than the text around them. */
@Composable
private fun Ways(state: PatroState, visit: Visit, modifier: Modifier = Modifier) {
    val weaving = state.text("तपाईंको धागो बुनिँदैछ", "Weaving your thread")
    Column(
        modifier.fillMaxWidth().widen(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (way in Way.entries) WayButton(state, way) { visit.add(way, weaving) }
    }
}

/** Lets the content reach [by] past the padding on both sides. */
private fun Modifier.widen(by: Dp) = layout { measurable, constraints ->
    val extra = by.roundToPx() * 2
    val placeable = measurable.measure(constraints.offset(horizontal = extra))
    layout(placeable.width - extra, placeable.height) { placeable.place(-by.roundToPx(), 0) }
}

@Composable
private fun WayButton(state: PatroState, way: Way, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalColors.current
    val weft = if (way == Way.TRANSLATE) Color.White else Color(0xFFF2A81D)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .pressable(dip = 0.97f, onClick = onClick)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.bar)
            .drawBehind { selvedge(way.thread, weft) }
            .padding(start = 22.dp, top = 6.dp, end = 14.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Label(
                state.text(way.ne, way.en),
                size = 17.5.sp,
                lineHeight = 23.sp,
                weight = FontWeight.SemiBold,
                maxLines = 3,
            )
            Label(
                state.text(way.detailNe, way.detailEn),
                size = 15.sp,
                lineHeight = 20.sp,
                color = colors.mute,
                maxLines = 3,
            )
        }
        val arrow = if (way.staysInApp) "M7 4l5 5-5 5" else "M6 5h7v7M13 5l-8 8"
        LineIcon(arrow, colors.mute, size = 18.dp, viewport = 18f)
    }
}

/** The woven edge down the left of a way, in the colour of its thread. */
private fun DrawScope.selvedge(thread: Color, weft: Color) {
    val half = 4.dp.toPx()
    val block = 8.dp.toPx()
    drawRect(thread, size = Size(2 * half, size.height))
    var y = 0f
    var right = true
    while (y < size.height) {
        drawRect(weft, Offset(if (right) half else 0f, y), Size(half, block))
        y += block * 2
        right = !right
    }
}

/** Once the loom has scrolled away, keeps the text from running under the clock. */
@Composable
private fun StatusBarBacking(scroll: ScrollState, modifier: Modifier = Modifier) {
    val top = LocalMetrics.current.top
    Box(
        modifier
            .fillMaxWidth()
            .height(top)
            .graphicsLayer { alpha = ((scroll.value - 200.dp.toPx()) / 40.dp.toPx()).coerceIn(0f, 1f) }
            .background(LocalColors.current.background),
    )
}

/** The short note that rises from the bottom after a tap. */
@Composable
private fun NotePill(note: Note?, modifier: Modifier = Modifier) {
    if (note == null) return
    val colors = LocalColors.current
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(400, easing = SettleEasing)) }
    val shape = RoundedCornerShape(22.dp)
    Label(
        note.text,
        modifier
            .graphicsLayer {
                alpha = rise.value.coerceIn(0f, 1f)
                translationY = (1f - rise.value) * 10.dp.toPx()
            }
            .semantics { liveRegion = LiveRegionMode.Polite }
            .dropShadow(shape, Shadow(28.dp, Color(0xFF0A1024), offset = DpOffset(0.dp, 10.dp), alpha = 0.3f))
            .background(colors.ink, shape)
            .padding(horizontal = 20.dp, vertical = 11.5.dp),
        weight = FontWeight.SemiBold,
        lineHeight = 21.sp,
        color = colors.background,
        align = TextAlign.Center,
        maxLines = 2,
    )
}
