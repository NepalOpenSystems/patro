package io.github.nepalopensystems.patro.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.FeedbackKind
import io.github.nepalopensystems.patro.Overlay
import io.github.nepalopensystems.patro.Page
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.data.Look
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.pressable

@Composable
fun SettingsPanel(state: PatroState, modifier: Modifier = Modifier, scroll: ScrollState = rememberScrollState()) {
    Column(modifier) {
        WeekPreview(state, Modifier.padding(top = 8.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .bleed(11.dp)
                .verticalScroll(scroll)
                .padding(top = 12.dp, bottom = LocalMetrics.current.bottom + 16.dp),
        ) {
            if (state.account.isSignedIn) {
                InSync(state)
            } else if (state.account.canSignUp) {
                Invitation(state)
            }
            LookGroup(state)
            CalendarGroup(state)
            TimeGroup(state)
            AboutGroup(state)
        }
    }
}

/** A small heading over a card. */
@Composable
private fun Group(title: String, padding: PaddingValues, content: @Composable ColumnScope.() -> Unit) {
    Column {
        val colors = LocalColors.current
        Label(
            title,
            Modifier.padding(start = 6.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
            size = 16.sp,
            lineHeight = 22.sp,
            weight = FontWeight.SemiBold,
            color = colors.mute,
        )
        Column(
            Modifier.fillMaxWidth().background(colors.card, RoundedCornerShape(22.dp)).padding(padding),
            content = content,
        )
    }
}

private val Rows = PaddingValues(horizontal = 16.dp, vertical = 2.dp)

@Composable
private fun LookGroup(state: PatroState) {
    val settings = state.settings
    Group(state.text("रङ र अक्षर", "Theme and font"), PaddingValues(16.dp, 14.dp, 16.dp, 16.dp)) {
        TitleWithValue(state.text("थिम", "Theme"), state.theme.about(state.language))
        ThemeTiles(state, Modifier.padding(top = 6.dp))
        OwnThemesRow(state, Modifier.padding(top = 10.dp))
        TitleWithValue(
            state.text("अक्षर", "Font"),
            settings.font.label,
            Modifier.padding(top = 14.dp),
        )
        FontCards(state, Modifier.padding(top = 6.dp))
        Segments(
            title = state.text("उज्यालो वा अँध्यारो", "Light or dark"),
            options = if (state.isNepali) {
                listOf("फोनजस्तै", "उज्यालो", "अँध्यारो")
            } else {
                listOf("Auto", "Light", "Dark")
            },
            chosen = settings.look.ordinal,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            height = 46.dp,
        ) { index -> state.choose { it.copy(look = Look.entries[index]) } }
    }
}

@Composable
private fun TitleWithValue(title: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Label(title, Modifier.alignByBaseline(), size = 17.sp, lineHeight = 24.sp, weight = FontWeight.SemiBold)
        Label(
            value,
            Modifier.alignByBaseline(),
            size = 14.sp,
            lineHeight = 24.sp,
            color = LocalColors.current.mute,
        )
    }
}

@Composable
private fun CalendarGroup(state: PatroState) {
    val settings = state.settings
    Group(state.text("पात्रोमा देखिने", "Shown in the calendar"), Rows) {
        ToggleRow(
            state.text("तिथि", "Tithi"),
            state.text("सप्तमी, अष्टमी, एकादशी र चन्द्रमा", "Saptami, Ashtami, Ekadashi and the moon"),
            settings.showTithi,
            divided = false,
        ) { state.choose { it.copy(showTithi = !it.showTithi) } }
        ToggleRow(
            state.text("चाडपर्व र बिदा", "Festivals and holidays"),
            state.text("रातो रङ र पर्वको नाम", "Red days and festival names"),
            settings.showHolidays,
        ) { state.choose { it.copy(showHolidays = !it.showHolidays) } }
        ToggleRow(
            state.text("अङ्ग्रेजी मिति", "Nepali date"),
            state.text("नेपाली मितिको छेउमा", "Beside the English date"),
            settings.showSecondDate,
        ) { state.choose { it.copy(showSecondDate = !it.showSecondDate) } }
    }
}

@Composable
private fun TimeGroup(state: PatroState) {
    val settings = state.settings
    val other = state.other
    Group(state.text("समय र भाषा", "Time and language"), Rows) {
        if (other != null) {
            ToggleRow(
                state.text("दोस्रो घडी", "Second clock"),
                state.text("अर्को ठाउँको समय माथि देखाउने", "Another place’s time at the top"),
                settings.showSecondClock,
                divided = false,
            ) { state.choose { it.copy(showSecondClock = !it.showSecondClock) } }
        }
        SegmentRow(
            title = state.text("भाषा", "Language"),
            options = listOf("नेपाली", "English"),
            chosen = settings.language.ordinal,
            divided = other != null,
        ) { index ->
            val language = Language.entries[index]
            if (language != state.language) state.setLanguage(language)
        }
        if (other != null) {
            SegmentRow(
                title = state.text("खोल्दा देखिने ठाउँ", "Open with"),
                options = listOf(state.placeName(state.home), state.placeName(other)),
                chosen = if (settings.openWithOther) 1 else 0,
            ) { index ->
                if ((index == 1) != settings.openWithOther) state.setOpenWithOther(index == 1)
            }
        }
    }
}

private const val DEVICES = "M5 4.5h12A1.5 1.5 0 0 1 18.5 6v2M3.5 13V6A1.5 1.5 0 0 1 5 4.5M1.5 16.5h11" +
    "M16 11h4.5a1.5 1.5 0 0 1 1.5 1.5V19a1.5 1.5 0 0 1-1.5 1.5H16a1.5 1.5 0 0 1-1.5-1.5v-6.5A1.5 1.5 0 0 1 16 11z"
private const val HEART =
    "M12 20.5S3.5 15.5 3.5 9.3A4.6 4.6 0 0 1 12 6.8a4.6 4.6 0 0 1 8.5 2.5c0 6.2-8.5 11.2-8.5 11.2z" +
        "M9.8 10.2L8 12l1.8 1.8M14.2 10.2L16 12l-1.8 1.8"
private const val STAR = "M12 3.5l2.7 5.5 6 .9-4.4 4.2 1 6-5.3-2.8-5.3 2.8 1-6L3.3 9.9l6-.9z"
private const val SPEECH =
    "M6.5 4.5h11A2.5 2.5 0 0 1 20 7v7a2.5 2.5 0 0 1-2.5 2.5H12l-4.5 4v-4h-1A2.5 2.5 0 0 1 4 14V7" +
        "a2.5 2.5 0 0 1 2.5-2.5zM8.5 9h7M8.5 12.3h4.5"
private const val PLANE = "M20.5 3.5L10 14M20.5 3.5L14 20.5L10 14L3.5 10z"
internal const val ONWARD = "M7 4l5 5-5 5"
private const val OUTWARD = "M6 5h7v7M13 5l-8 8"
private const val INFO = "M12 3.5a8.5 8.5 0 1 0 0 17 8.5 8.5 0 0 0 0-17zM12 11v5M12 8h.01"

@Composable
private fun AboutGroup(state: PatroState) {
    val context = LocalContext.current
    Group(state.text("पात्रोबारे", "About Patro"), Rows) {
        LinkRow(
            PLANE,
            state.text("साथीलाई पठाउनुहोस्", "Share with a friend"),
            state.text("आजको पाना र पात्रोको लिङ्क", "Today’s page, with a link to Patro"),
            divided = false,
        ) { state.openShare() }
        LinkRow(
            DEVICES,
            state.text("अरू उपकरणमा पात्रो", "Patro on your other devices"),
            state.text("फोन, Mac, वेब। राख्ने तरिका हेर्नुहोस्", "Phone, Mac or web. See how to add it"),
        ) { state.page = Page.DEVICES }
        LinkRow(
            HEART,
            state.text("यो पात्रो सबैको हो", "Patro is open source"),
            state.text("खुला स्रोत। तपाईं पनि बनाउन सक्नुहुन्छ", "Why it matters, and how to help"),
        ) { state.page = Page.OPEN_SOURCE }
        LinkRow(
            INFO,
            state.text("मिति कत्तिको पक्का छ?", "How sure are the dates?"),
            state.text("कहाँ फरक पर्न सक्छ, हेर्नुहोस्", "What can differ, and why"),
        ) { state.overlay = Overlay.DATES }
        LinkRow(
            STAR,
            state.text("पात्रोलाई रेटिङ दिनुहोस्", "Rate Patro"),
            state.text("प्ले स्टोर खुल्छ", "Opens the Play Store"),
            arrow = OUTWARD,
        ) { context.openStore(state) }
        LinkRow(
            SPEECH,
            state.text("सुझाव पठाउनुहोस्", "Send feedback"),
            state.text("गल्ती देख्नुभयो वा केही चाहियो?", "Spotted a mistake, or want something?"),
        ) { state.giveFeedback(FeedbackKind.WISH) }
    }
}

@Composable
private fun LinkRow(
    icon: String,
    title: String,
    detail: String,
    arrow: String = ONWARD,
    divided: Boolean = true,
    onOpen: () -> Unit,
) {
    val colors = LocalColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .pressable(dip = 0.98f, onClick = onOpen)
            .dividerAbove(divided, colors.line),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(icon, colors.icon)
        Column(Modifier.weight(1f)) {
            Label(title, size = 17.sp, lineHeight = 22.sp, weight = FontWeight.SemiBold, maxLines = Int.MAX_VALUE)
            Label(detail, size = 14.sp, lineHeight = 18.sp, color = colors.mute, maxLines = Int.MAX_VALUE)
        }
        LineIcon(arrow, colors.mute, size = 18.dp, viewport = 18f)
    }
}
