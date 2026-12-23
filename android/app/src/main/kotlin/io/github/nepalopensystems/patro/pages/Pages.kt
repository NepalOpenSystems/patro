package io.github.nepalopensystems.patro.pages

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import io.github.nepalopensystems.patro.Page
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.theme.ThemeMaker
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.SettleEasing
import io.github.nepalopensystems.patro.ui.pressable

/** The page that is open, over everything else. It slides in from the side and back out. */
@Composable
fun Pages(state: PatroState, modifier: Modifier = Modifier) {
    val open = state.page
    var last by remember { mutableStateOf(Page.THEMES) }
    if (open != null) last = open
    AnimatedVisibility(
        open != null,
        modifier,
        enter = slideInHorizontally(tween(420, easing = SettleEasing)) { it },
        exit = slideOutHorizontally(tween(320, easing = SettleEasing)) { it },
    ) {
        BackHandler(open != null) { if (open == Page.SHARE) state.closeShare() else state.page = null }
        val onSky = last == Page.THEMES && state.maker.view == ThemeMaker.View.EDIT
        DarkStatusIcons(!LocalColors.current.isDark && !onSky)
        val title = when (last) {
            Page.THEMES -> state.text("आफ्नै थिम", "Your own themes")
            Page.DEVICES -> state.text("अरू उपकरणमा पात्रो", "Patro on your other devices")
            Page.OPEN_SOURCE -> state.text("यो पात्रो सबैको हो", "Patro is open source")
            Page.SHARE -> state.text("साथीलाई पठाउनुहोस्", "Share with a friend")
        }
        val page = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .semantics { paneTitle = title }
        when (last) {
            Page.THEMES -> ThemesPage(state, page)

            Page.DEVICES -> DevicesPage(
                state,
                page,
                canSignUp = state.account.canSignUp && !state.account.isSignedIn,
                onSignUp = state::openAccount,
            )

            Page.OPEN_SOURCE -> OpenSourcePage(state, page)

            Page.SHARE -> SharePage(state, page)
        }
    }
}

/** The clock and battery of the phone are white over the sky, and must be dark over a light page. */
@Composable
private fun DarkStatusIcons(on: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, on) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val before = bars.isAppearanceLightStatusBars
        bars.isAppearanceLightStatusBars = on
        onDispose { bars.isAppearanceLightStatusBars = before }
    }
}

/** The round button at the top left of a page. */
@Composable
internal fun BackButton(
    state: PatroState,
    background: Color,
    modifier: Modifier = Modifier,
    color: Color = LocalColors.current.ink,
    onBack: () -> Unit,
) {
    val label = state.text("फर्कनुहोस्", "Back")
    Box(
        modifier
            .size(48.dp)
            .pressable(onClick = onBack)
            .semantics { contentDescription = label }
            .background(background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon("M13.5 4.5L7 11l6.5 6.5", color, size = 22.dp, viewport = 22f, stroke = 2.2f)
    }
}
