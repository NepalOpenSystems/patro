package io.github.nepalopensystems.patro.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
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
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.sky.SkyCrop
import io.github.nepalopensystems.patro.sky.SkyPicture
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalReduceMotion
import io.github.nepalopensystems.patro.ui.MainButton
import io.github.nepalopensystems.patro.ui.pressable

private val Shade = Brush.verticalGradient(
    0f to Color(0xA8081238),
    0.46f to Color(0x99081238),
    0.72f to Color(0x00081238),
)
private val Bezel = Color(0xFF101A3C)
private val GrowEasing = CubicBezierEasing(0.2f, 1.3f, 0.3f, 1f)

/** The first thing in Settings without an account: the same day on a phone, a computer and another phone. */
@Composable
internal fun Invitation(state: PatroState, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(colors.card)) {
        Box(Modifier.fillMaxWidth().height(200.dp)) {
            SkyPicture(
                state.theme,
                state.home,
                state.home.local(state.now).serial,
                SkyCrop(0f, 116f, 390f, 222f),
                { 470.0 },
                Modifier.fillMaxSize(),
            )
            Spacer(Modifier.fillMaxSize().background(Shade))
        }
        Column {
            Label(
                state.text("पात्रो सबैतिर लैजानुहोस्", "Take Patro everywhere"),
                Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp).semantics { heading() },
                size = 23.sp,
                lineHeight = 29.sp,
                weight = FontWeight.Bold,
                color = Color.White,
            )
            Label(
                state.text(
                    "खाता खोल्नुहोस्। थिम, ठाउँ र सेटिङ हरेक फोन, Mac र ब्राउजरमा आफैँ पुग्छ।",
                    "Sign up and your theme, places and settings follow you to every phone, Mac and browser.",
                ),
                Modifier.padding(start = 18.dp, end = 18.dp, top = 3.dp),
                size = 15.5.sp,
                lineHeight = 21.sp,
                color = Color.White,
                maxLines = 3,
            )
            DayOnDevices(state, Modifier.padding(top = 12.dp))
            Box(Modifier.background(colors.card).padding(12.dp)) {
                MainButton(
                    state.text("निःशुल्क खाता खोल्नुहोस्", "Sign up free"),
                    Modifier.fillMaxWidth(),
                    onClick = state::openAccount,
                )
            }
        }
    }
}

@Composable
private fun DayOnDevices(state: PatroState, modifier: Modifier = Modifier) {
    val still = LocalReduceMotion.current
    val flow = remember { Animatable(0f) }
    LaunchedEffect(still) {
        while (!still) {
            flow.snapTo(0f)
            flow.animateTo(1f, tween(2_400, easing = LinearEasing))
        }
    }
    Row(
        modifier
            .clearAndSetSemantics { }
            .fillMaxWidth()
            .height(84.dp)
            .clipToBounds()
            .drawBehind {
                val dots = PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 9.dp.toPx()), -50.dp.toPx() * flow.value)
                val y = 42.dp.toPx()
                for (side in listOf(-1, 1)) {
                    drawLine(
                        Color(0xFFFFD25E),
                        Offset(center.x + (if (side < 0) -94 else 60).dp.toPx(), y),
                        Offset(center.x + (if (side < 0) -60 else 94).dp.toPx(), y),
                        3.dp.toPx(),
                        StrokeCap.Round,
                        dots,
                    )
                }
            },
        horizontalArrangement = Arrangement.spacedBy(38.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        Device(state, 46.dp, 82.dp, 25, delay = 250)
        Device(state, 112.dp, 76.dp, 32, delay = 370)
        Device(state, 46.dp, 82.dp, 25, delay = 490)
    }
}

@Composable
private fun Device(state: PatroState, width: Dp, height: Dp, size: Int, delay: Int) {
    val colors = LocalColors.current
    val still = LocalReduceMotion.current
    val rise = remember { Animatable(if (still) 0f else 1f) }
    LaunchedEffect(Unit) { rise.animateTo(0f, tween(800, delay, GrowEasing)) }
    val shape = RoundedCornerShape(topStart = 11.dp, topEnd = 11.dp)
    Column(
        Modifier
            .size(width, height)
            .graphicsLayer { translationY = rise.value * 46.dp.toPx() }
            .background(colors.background, shape)
            .border(4.dp, Bezel, shape)
            .padding(top = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val (number, month) = todayIn(state)
        Label(number, size = size.sp, lineHeight = (size + 2).sp, weight = FontWeight.Bold, color = colors.icon)
        Label(month, size = 12.sp, lineHeight = 14.sp, weight = FontWeight.SemiBold)
    }
}

/** Today's number and month in the person's own calendar. */
internal fun todayIn(state: PatroState): Pair<String, String> {
    val day = PatroCalendar.day(state.home.local(state.now).serial) ?: return "" to ""
    return if (state.isNepali) {
        Names.number(day.day, Language.NEPALI) to Names.month(day.month, Language.NEPALI)
    } else {
        day.adDay.toString() to Names.adMonthShort(day.adMonth)
    }
}

/** The first thing in Settings with an account. */
@Composable
internal fun InSync(state: PatroState, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .pressable(dip = 0.98f) { state.openAccount() }
            .background(colors.card, RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp).background(colors.accent, CircleShape), contentAlignment = Alignment.Center) {
            LineIcon("M5 12.5l4.7 4.7L19 7.5", Color.White, stroke = 2.8f)
        }
        Column(Modifier.weight(1f)) {
            Label(
                if (state.account.isLeaving) {
                    state.text("खाता मेटाउन बाँकी छ", "Your account is not deleted yet")
                } else {
                    state.text("तपाईंका उपकरण जोडिएका छन्", "Your devices are in sync")
                },
                size = 18.sp,
                lineHeight = 23.sp,
                weight = FontWeight.Bold,
                maxLines = 2,
            )
            val email = state.account.login?.email.orEmpty()
            if (email.isNotEmpty()) Label(email, size = 14.5.sp, lineHeight = 19.sp, color = colors.mute)
        }
        LineIcon(ONWARD, colors.mute, size = 18.dp, viewport = 18f)
    }
}

private const val SHARED = "M4 7a2.5 2.5 0 0 1 2.5-2.5h5A2.5 2.5 0 0 1 14 7M4 7v10a2.5 2.5 0 0 0 2.5 2.5H10" +
    "M14 11h4.5a1.5 1.5 0 0 1 1.5 1.5V18a1.5 1.5 0 0 1-1.5 1.5H14a1.5 1.5 0 0 1-1.5-1.5v-5.5A1.5 1.5 0 0 1 14 11z"

/** Asks once, in the place of the three small dates, so that nothing is covered. Closing it means no. */
@Composable
internal fun AccountOffer(state: PatroState, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val no = state.text("अहिले होइन", "Not now")
    Row(
        modifier
            .fillMaxWidth()
            .height(70.dp)
            .background(colors.bar, RoundedCornerShape(20.dp))
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(SHARED, colors.icon, size = 26.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Label(
                state.text("यो रोजाइ जोगाउने?", "Keep these choices?"),
                lineHeight = 21.sp,
                weight = FontWeight.SemiBold,
            )
            val theme = state.theme.name(state.language)
            val places = Names.number(state.places.size, state.language)
            val many = if (state.places.size == 1) "place" else "places"
            Label(
                state.text("$theme थिम, $places ठाउँ", "$theme theme, $places $many"),
                size = 14.sp,
                lineHeight = 18.sp,
                color = colors.mute,
            )
        }
        MainButton(state.text("खाता खोल्ने", "Sign up"), height = 48.dp, size = 16.sp, onClick = state::openAccount)
        Box(
            Modifier
                .size(44.dp, 48.dp)
                .pressable { state.isOfferingAccount = false }
                .semantics { contentDescription = no },
            contentAlignment = Alignment.Center,
        ) { LineIcon("M2.5 2.5l9 9M11.5 2.5l-9 9", colors.mute, size = 14.dp, viewport = 14f, stroke = 2.2f) }
    }
}

/** The sky with today on three devices, at the top of the account's own panel. */
@Composable
internal fun AccountSky(state: PatroState, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val (number, month) = todayIn(state)
    Box(
        modifier.clearAndSetSemantics { }.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(26.dp)),
        contentAlignment = Alignment.Center,
    ) {
        HomeSky(state, SkyCrop(0f, 184f, 390f, 150f), Modifier.fillMaxSize())
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            for (wide in listOf(false, true, false)) {
                Column(
                    Modifier
                        .size(if (wide) 118.dp else 60.dp, if (wide) 84.dp else 104.dp)
                        .background(colors.background, RoundedCornerShape(13.dp)),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Label(number, size = 30.sp, lineHeight = 34.sp, weight = FontWeight.Bold, color = colors.icon)
                    Label(month, Modifier.width(60.dp), size = 13.sp, lineHeight = 16.sp, align = TextAlign.Center)
                }
            }
        }
    }
}
