package io.github.nepalopensystems.patro.convert

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.FeedbackKind
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.Screen
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.MoonIcon
import io.github.nepalopensystems.patro.ui.PillButton
import io.github.nepalopensystems.patro.ui.pressable
import io.github.nepalopensystems.patro.ui.sheetRoom
import java.util.Locale
import kotlin.math.abs

/** Six wheels, three Nepali and three English, all showing the one chosen date. */
@Composable
fun ConverterSheet(state: PatroState, modifier: Modifier = Modifier) {
    val room = LocalMetrics.current.sheetRoom(Screen.CONVERT)
    val focus = LocalFocusManager.current
    val hand = remember { Hand() }
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .height(room)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 8.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                val title = state.text("मिति रूपान्तरण", "Date converter")
                Label(title, Modifier.weight(1f), size = 26.sp, weight = FontWeight.Bold)
                PillButton(state.text("आज", "Today")) {
                    focus.clearFocus()
                    hand.drop()
                    state.convertToday()
                }
            }
            if (state.isNepali) {
                NepaliGroup(state, hand)
                EnglishGroup(state, hand)
            } else {
                EnglishGroup(state, hand)
                NepaliGroup(state, hand)
            }
            Summary(state)
            if (state.day.year > LAST_OFFICIAL_YEAR) Forecast(state)
            Box(
                Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth()
                    .height(50.dp)
                    .pressable {
                        focus.clearFocus()
                        state.openConverted()
                    }
                    .background(LocalColors.current.button, RoundedCornerShape(17.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Label(
                    state.text("पात्रोमा हेर्नुहोस्", "See in calendar"),
                    size = 17.sp,
                    weight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun NepaliGroup(state: PatroState, hand: Hand) = WheelGroup(
    state,
    hand,
    title = state.text("नेपाली मिति (वि.सं.)", "Nepali date (BS)"),
    day = DateField.BS_DAY to state.text("नेपाली गते", "Nepali day"),
    month = DateField.BS_MONTH,
    year = DateField.BS_YEAR to state.text("नेपाली साल", "Nepali year"),
)

@Composable
private fun EnglishGroup(state: PatroState, hand: Hand) = WheelGroup(
    state,
    hand,
    title = state.text("अङ्ग्रेजी मिति (ई.सं.)", "English date (AD)"),
    day = DateField.AD_DAY to state.text("अङ्ग्रेजी मितिको दिन", "English day"),
    month = DateField.AD_MONTH,
    year = DateField.AD_YEAR to state.text("अङ्ग्रेजी मितिको साल", "English year"),
)

@Composable
private fun WheelGroup(
    state: PatroState,
    hand: Hand,
    title: String,
    day: Pair<DateField, String>,
    month: DateField,
    year: Pair<DateField, String>,
) {
    val colors = LocalColors.current
    Column(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .background(colors.bar, RoundedCornerShape(22.dp))
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
    ) {
        Label(
            title,
            Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
            size = 15.sp,
            weight = FontWeight.SemiBold,
            color = colors.mute,
        )
        Box {
            Box(
                Modifier
                    .offset(y = 44.dp)
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(colors.thumb, RoundedCornerShape(14.dp)),
            )
            Row {
                Wheel(state, day.first, day.second, hand, Modifier.width(82.dp))
                // The design gives the month wheels no name of their own, so TalkBack hears the group's.
                Wheel(state, month, title, hand, Modifier.weight(1f))
                Wheel(state, year.first, year.second, hand, Modifier.width(112.dp))
            }
        }
    }
}

/** The last year with an official calendar. Move it once the next one is out. */
private const val LAST_OFFICIAL_YEAR = 2083

/** One quiet line under a date that is still a calculation. The date goes along with the message. */
@Composable
private fun Forecast(state: PatroState) {
    val colors = LocalColors.current
    val day = state.day
    val about = "${day.day} ${Names.month(day.month, Language.ENGLISH)} ${day.year} BS = " +
        "${day.adDay} ${Names.adMonthShort(day.adMonth)} ${day.adYear}"
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pressable(dip = 0.98f) { state.giveFeedback(FeedbackKind.WRONG_DATE, about) }
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(
            state.text("आधिकारिक पात्रो नआउँदासम्म यो अनुमान हो।", "A forecast until the official calendar is out."),
            Modifier.weight(1f),
            size = 14.5.sp,
            lineHeight = 19.sp,
            color = colors.mute,
            maxLines = 2,
        )
        Label(state.text("मिलेन?", "Looks wrong?"), size = 14.5.sp, weight = FontWeight.SemiBold, color = colors.accent)
    }
}

/** The weekday, how far the date is from today, and its tithi. */
@Composable
private fun Summary(state: PatroState) {
    val day = state.day
    val week = if (state.isNepali) {
        val nepali = Names.weekday(day.weekday, Language.NEPALI)
        if (state.settings.showSecondDate) "$nepali, ${Names.weekday(day.weekday, Language.ENGLISH)}" else nepali
    } else {
        Names.weekday(day.weekday, Language.ENGLISH)
    }
    val days = day.serial - state.todaySerial
    val count = String.format(Locale.US, "%,d", abs(days))
    val distance = when {
        days == 0 -> state.text("आज", "Today")
        state.isNepali -> "आजभन्दा ${Names.digits(count)} दिन ${if (days > 0) "पछि" else "अघि"}"
        else -> "$count day${if (abs(days) > 1) "s" else ""} ${if (days > 0) "from now" else "ago"}"
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Label(week, size = 23.sp, lineHeight = 28.sp, weight = FontWeight.Bold)
            Label(distance, size = 16.sp, color = LocalColors.current.mute)
        }
        if (state.settings.showTithi) {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                MoonIcon(day.tithi.elongation, 34.dp)
                Label(Names.tithi(day.tithi.index, state.language), size = 17.sp, weight = FontWeight.SemiBold)
            }
        }
    }
}
