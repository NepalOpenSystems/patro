package io.github.nepalopensystems.patro.settings

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.Page
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.pages.ownTheme
import io.github.nepalopensystems.patro.sky.SkyCrop
import io.github.nepalopensystems.patro.sky.SkyPicture
import io.github.nepalopensystems.patro.theme.PatroTheme
import io.github.nepalopensystems.patro.theme.Scenery
import io.github.nepalopensystems.patro.theme.Themes
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.pressable

/** Small pictures of a theme show a bright morning, whatever the time is. */
internal const val TILE_MINUTE = 545.0

private val TickEasing = CubicBezierEasing(0.3f, 1.7f, 0.5f, 1f)

/** The most telling corner of each scene. */
private fun cropOf(theme: PatroTheme) = when (theme.scenery) {
    Scenery.RHODODENDRON -> SkyCrop(300f, 236f, 90f, 98f)
    Scenery.LAKE -> SkyCrop(262f, 214f, 118f, 128f)
    Scenery.MARIGOLD -> SkyCrop(303f, 252f, 84f, 92f)
    else -> SkyCrop(292f, 236f, 90f, 98f)
}

/** The themes that come with Patro, each as a piece of its own sky. */
@Composable
internal fun ThemeTiles(state: PatroState, modifier: Modifier = Modifier) {
    val title = state.text("थिम", "Theme")
    Row(
        modifier.fillMaxWidth().bleed(6.dp).semantics {
            contentDescription = title
            isTraversalGroup = true
        },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (theme in Themes.all) ThemeTile(state, theme, Modifier.weight(1f))
    }
}

@Composable
private fun ThemeTile(state: PatroState, theme: PatroTheme, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val chosen = state.settings.theme == theme.id
    val tick = animateFloatAsState(if (chosen) 1f else 0f, tween(300, easing = TickEasing), label = "tick")
    val ring = rememberUpdatedState(if (chosen) colors.accent else Color.Transparent)
    val label = theme.name(state.language) + ", " + theme.about(state.language)
    Column(
        modifier
            .pressable { if (!chosen) state.choose { it.copy(theme = theme.id) } }
            .semantics {
                selected = chosen
                contentDescription = label
            }
            .background(if (chosen) colors.selected else Color.Transparent, RoundedCornerShape(19.dp))
            .ring(ring, 2.5.dp, 19.dp)
            .padding(start = 3.dp, end = 3.dp, top = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(78.dp).clip(RoundedCornerShape(16.dp))) {
            SkyPicture(
                theme,
                state.home,
                state.home.local(state.now).serial,
                cropOf(theme),
                { TILE_MINUTE },
                Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(20.dp)
                    .graphicsLayer {
                        alpha = tick.value.coerceIn(0f, 1f)
                        scaleX = 0.4f + 0.6f * tick.value
                        scaleY = scaleX
                    }
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                LineIcon(
                    "M3 7.5l2.7 2.7L11 4.5",
                    theme.light.accent,
                    size = 14.dp,
                    viewport = 14f,
                    stroke = 2.6f,
                )
            }
        }
        Label(
            theme.name(state.language),
            Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 3.dp),
            size = 14.sp,
            lineHeight = 20.sp,
            weight = if (chosen) FontWeight.Bold else FontWeight.Medium,
            align = TextAlign.Center,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp),
        )
    }
}

/** Opens the page for making themes. It shows the person's own theme while that is worn. */
@Composable
internal fun OwnThemesRow(state: PatroState, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    val worn = state.themes.find(state.settings.theme)
    val shown = (worn ?: state.themes.own.firstOrNull())?.let { ownTheme(state, it) } ?: Sample
    val ring = rememberUpdatedState(if (worn != null) colors.accent else Color.Transparent)
    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .pressable(dip = 0.98f) { state.page = Page.THEMES }
            .background(colors.field, RoundedCornerShape(18.dp))
            .ring(ring, 2.5.dp, 18.dp)
            .padding(start = 8.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkyPicture(
            shown,
            state.home,
            state.home.local(state.now).serial,
            SkyCrop(240f, 232f, 150f, 104f),
            { TILE_MINUTE },
            Modifier.size(58.dp, 40.dp).clip(RoundedCornerShape(12.dp)),
        )
        Label(
            if (state.themes.own.isEmpty()) {
                state.text("आफ्नै थिम बनाउनुहोस्", "Make your own theme")
            } else {
                state.text("आफ्नै थिम", "Your own themes")
            },
            Modifier.weight(1f),
            size = 16.5.sp,
            weight = FontWeight.SemiBold,
        )
        LineIcon(ONWARD, colors.mute, size = 18.dp, viewport = 18f)
    }
}

private val Sample = Themes.all[1]
