package io.github.nepalopensystems.patro.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import io.github.nepalopensystems.patro.FeedbackKind
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.ui.BaseText
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalFonts
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.MainButton
import io.github.nepalopensystems.patro.ui.pressable

internal const val REPOSITORY = "https://github.com/NepalOpenSystems/patro"

private fun FeedbackKind.icon() = when (this) {
    FeedbackKind.WRONG_DATE ->
        "M6.5 5h11A2.5 2.5 0 0 1 20 7.5v10a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 17.5v-10A2.5 2.5 0 0 1 6.5 5z" +
            "M4 10h16M8 3v4M16 3v4M10 13l4 4M14 13l-4 4"

    FeedbackKind.WISH ->
        "M9.5 18h5M10.5 21h3M12 3a6 6 0 0 0-3.5 10.9c.6.5 1 1.2 1 2V16h5v-.1c0-.8.4-1.5 1-2A6 6 0 0 0 12 3z"

    FeedbackKind.BROKEN -> "M12 4l9 15.500H3zM12 10v4.500M12 17h.01"
}

private fun FeedbackKind.title(state: PatroState) = when (this) {
    FeedbackKind.WRONG_DATE -> state.text("मिति, तिथि वा बिदा मिलेन", "A date, tithi or holiday is wrong")
    FeedbackKind.WISH -> state.text("केही नयाँ चाहियो", "I would like something new")
    FeedbackKind.BROKEN -> state.text("एप राम्ररी चलेन", "Something is not working")
}

/** Patro has no server for messages, so this fills in a GitHub issue that the person sends. */
@Composable
fun FeedbackPanel(state: PatroState, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val context = LocalContext.current
    val message = rememberTextFieldState()
    Column(
        modifier
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(top = 14.dp, bottom = LocalMetrics.current.bottom + 16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (kind in FeedbackKind.entries) Kind(state, kind)
        }
        val hint = state.text("यहाँ लेख्नुहोस्। एक वाक्य भए पुग्छ।", "Write here. One sentence is enough.")
        val family = LocalFonts.current.text
        val style = remember(colors.ink, family) {
            BaseText.merge(TextStyle(color = colors.ink, fontSize = 17.sp, lineHeight = 24.sp, fontFamily = family))
        }
        BasicTextField(
            state = message,
            modifier = Modifier
                .padding(top = 14.dp)
                .fillMaxWidth()
                .height(132.dp)
                .semantics { contentDescription = hint },
            textStyle = style,
            cursorBrush = SolidColor(colors.accent),
            decorator = { field ->
                Box(Modifier.background(colors.bar, RoundedCornerShape(18.dp)).padding(16.dp, 14.dp)) {
                    if (message.text.isEmpty()) {
                        Label(hint, size = 17.sp, lineHeight = 24.sp, color = colors.mute, maxLines = 2)
                    }
                    field()
                }
            },
        )
        state.feedbackAbout?.let { About(state, it) }
        MainButton(state.text("GitHub मा पठाउनुहोस्", "Send on GitHub"), Modifier.padding(top = 18.dp).fillMaxWidth()) {
            val title = state.feedbackKind.title(state)
            val body = listOfNotNull(message.text.toString().trim(), state.feedbackAbout)
                .filter { it.isNotEmpty() }
                .joinToString("\n\n")
            val issue = "$REPOSITORY/issues/new".toUri().buildUpon()
                .appendQueryParameter("title", title)
                .appendQueryParameter("body", body)
                .build()
            if (context.open(issue, state)) state.overlay = null
        }
        Label(
            state.text(
                "GitHub खुल्छ र त्यहाँको खाता चाहिन्छ। पठाएको कुरा सबैले देख्छन्।",
                "Opens GitHub, where you need an account. Anyone can read what you send.",
            ),
            Modifier.fillMaxWidth().padding(top = 12.dp),
            size = 14.5.sp,
            lineHeight = 20.sp,
            color = colors.mute,
            align = TextAlign.Center,
            maxLines = 3,
        )
    }
}

@Composable
private fun Kind(state: PatroState, kind: FeedbackKind) {
    val colors = LocalColors.current
    val chosen = state.feedbackKind == kind
    val ring = rememberUpdatedState(if (chosen) colors.accent else Color.Transparent)
    Row(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .pressable(dip = 0.98f) { state.feedbackKind = kind }
            .semantics { selected = chosen }
            .background(colors.bar, RoundedCornerShape(18.dp))
            .ring(ring, 2.dp, 18.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(kind.icon(), colors.icon, size = 22.dp)
        Label(kind.title(state), size = 17.sp, weight = FontWeight.SemiBold)
    }
}

/** What goes along with the message, with a cross to leave it out. */
@Composable
private fun About(state: PatroState, about: String) {
    val colors = LocalColors.current
    val remove = state.text("नपठाउने", "Remove")
    Row(
        Modifier.padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(state.text("साथमा जान्छ", "Sent with it"), size = 14.5.sp, color = colors.mute)
        Row(
            Modifier
                .height(48.dp)
                .pressable(remove) { state.feedbackAbout = null }
                .padding(vertical = 6.dp)
                .background(colors.selected, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(
                about,
                Modifier.weight(1f, fill = false),
                size = 14.5.sp,
                lineHeight = 17.sp,
                weight = FontWeight.SemiBold,
                maxLines = 2,
            )
            LineIcon("M2 2l8 8M10 2l-8 8", colors.ink, size = 12.dp, viewport = 12f)
        }
    }
}

/** Opens a link in whatever app handles it. Says so when none does. */
internal fun Context.open(link: Uri, state: PatroState): Boolean = try {
    startActivity(Intent(Intent.ACTION_VIEW, link))
    true
} catch (_: ActivityNotFoundException) {
    state.toast = state.text("यो खोल्ने एप भेटिएन", "No app can open this")
    false
}

/** Patro's page in the Play Store, in the browser where there is no store. */
internal fun Context.openStore(state: PatroState) {
    val store = Intent(Intent.ACTION_VIEW, "market://details?id=$packageName".toUri())
    try {
        startActivity(store)
    } catch (_: ActivityNotFoundException) {
        open("https://play.google.com/store/apps/details?id=$packageName".toUri(), state)
    }
}
