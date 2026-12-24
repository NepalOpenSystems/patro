package io.github.nepalopensystems.patro.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.FeedbackKind
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Names
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.MainButton

/** How far the dates can be trusted, and where to say that one is wrong. */
@Composable
fun DatesPanel(state: PatroState, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val year = PatroCalendar.LAST_OFFICIAL_YEAR.toString()
    val nepaliYear = Names.digits(year)
    Column(
        modifier
            .bleed(11.dp)
            .verticalScroll(rememberScrollState())
            .padding(top = 14.dp, bottom = LocalMetrics.current.bottom + 16.dp),
    ) {
        Label(
            state.text(
                "पात्रो स्वयंसेवकले बनाएको हो, सरकारी होइन। पूजाआजा, कानुनी काम वा अरू महत्त्वपूर्ण कुराका लागि " +
                    "आधिकारिक पात्रो पनि हेर्नुहोस्।",
                "Patro is made by volunteers, not the government. For a puja, legal work or anything else that " +
                    "matters, check the official patro too.",
            ),
            Modifier.padding(horizontal = 6.dp),
            size = 17.sp,
            lineHeight = 25.sp,
            maxLines = Int.MAX_VALUE,
        )
        Column(
            Modifier
                .padding(top = 16.dp)
                .fillMaxWidth()
                .background(colors.card, RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 2.dp),
        ) {
            Item(
                state.text("मिति", "Dates"),
                state.text(
                    "$nepaliYear सालपछिका मिति अनुमान हुन्। आधिकारिक पात्रो आएपछि महिना एक दिन घटीबढी हुन सक्छ।",
                    "Years after $year BS are forecasts. A month can turn out a day longer or shorter once the " +
                        "official patro is out.",
                ),
                divided = false,
            )
            Item(
                state.text("तिथि", "Tithi"),
                state.text(
                    "काठमाडौंको सूर्योदयमा चलिरहेको तिथि देखाइन्छ। सूर्योदयतिर तिथि फेरिँदा अर्को पात्रोमा एक दिन " +
                        "फरक देखिन सक्छ।",
                    "Each day shows the tithi at sunrise in Kathmandu. When it changes close to sunrise, another " +
                        "patro can be a day apart.",
                ),
            )
            Item(
                state.text("चाडपर्व र बिदा", "Festivals and holidays"),
                state.text(
                    "अहिले $nepaliYear सालका बिदा मात्र छन्। इद र कुनै ठाउँ वा समुदायका बिदा नहुन सक्छन्। " +
                        "सरकारले बिदा थप्न वा सार्न पनि सक्छ।",
                    "Only $year BS is in so far. Eid, and holidays for one area or community, may be missing. " +
                        "The government can also add or move a day.",
                ),
            )
            Item(
                state.text("सूर्य र चन्द्रमा", "Sun and moon"),
                state.text(
                    "समथर, खुला ठाउँका लागि हिसाब गरिएको समय हो। डाँडाले गर्दा ढिलो वा चाँडो देखिन सक्छ।",
                    "Times are worked out for flat, open land. Hills can make them look earlier or later.",
                ),
            )
        }
        MainButton(
            state.text("मिलेन? हामीलाई भन्नुहोस्", "Looks wrong? Tell us"),
            Modifier.padding(top = 18.dp).fillMaxWidth(),
        ) { state.giveFeedback(FeedbackKind.WRONG_DATE) }
    }
}

@Composable
private fun Item(title: String, text: String, divided: Boolean = true) {
    val colors = LocalColors.current
    Column(Modifier.fillMaxWidth().dividerAbove(divided, colors.line).padding(vertical = 14.dp)) {
        Label(
            title,
            Modifier.semantics { heading() },
            size = 17.sp,
            lineHeight = 22.sp,
            weight = FontWeight.SemiBold,
            maxLines = Int.MAX_VALUE,
        )
        Label(
            text,
            Modifier.padding(top = 4.dp),
            size = 15.sp,
            lineHeight = 21.sp,
            color = colors.mute,
            maxLines = Int.MAX_VALUE,
        )
    }
}
