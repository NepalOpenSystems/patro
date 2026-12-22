package io.github.nepalopensystems.patro.sky

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.Screen
import io.github.nepalopensystems.patro.ui.LocalFonts
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.LocalReduceMotion
import io.github.nepalopensystems.patro.ui.ambientFrames
import io.github.nepalopensystems.patro.ui.sheetTop

private const val GLOW_BOX = 44f

/**
 * The sky over the Today and Month screens, after design/Sky.dc.html. Layers, back to front: sky, moon, land, the sun's
 * path, its glow, then the sun and time. Each is its own GPU layer and is redrawn only when what it reads changes.
 */
@Composable
fun SkyScene(state: PatroState, modifier: Modifier = Modifier) {
    val still = LocalReduceMotion.current
    val motion = rememberSkyMotion(state)
    val frame = motion.frame
    motion.Run(still)

    val backdrop = remember { skyBackdrop() }
    val land = remember { SkyLand() }
    val moon = remember { SkyMoon() }
    val track = rememberTrack(state)
    val seconds = rememberSeconds(state, { frame.value }, still)

    // The scene is measured from its bottom edge and the dates from the top of the window.
    val metrics = LocalMetrics.current
    val datesEnd = (metrics.top + 172.dp - (metrics.sheetTop(Screen.TODAY) + 22.dp)).value + BOTTOM

    Box(modifier.clipToBounds()) {
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            with(backdrop) { draw(frame.value, seconds.value) }
        }
        Spacer(
            Modifier
                .align(Alignment.BottomCenter)
                .size(MOON_BOX.dp)
                .graphicsLayer {
                    val now = frame.value
                    translationX = (now.moon.x - WIDTH / 2) * density
                    translationY = (now.moon.y - BOTTOM + MOON_BOX / 2) * density
                    alpha = if (now.moonOn) now.moon.o.coerceIn(0f, 1f) else 0f
                }
                .drawBehind { with(moon) { draw(frame.value, motion) } },
        )
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            with(land) { draw(frame.value, motion.fromSkyline(), motion.skylineProgress()) }
        }
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            with(track) { drawSunPath(frame.value, motion.ghost.value, datesEnd, moon.litShape(frame.value.moon.e)) }
        }
        SunGlow({ frame.value }, { seconds.value })
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            with(track) { drawSun(frame.value, state.screen == Screen.TODAY, datesEnd) }
        }
        Scrubber(state)
        MoonTap(state, motion)
    }
}

/** Breathes by scaling its layer, so nothing is redrawn. */
@Composable
private fun BoxScope.SunGlow(frame: () -> SkyFrame, seconds: () -> Float) {
    Spacer(
        Modifier
            .align(Alignment.BottomCenter)
            .size(GLOW_BOX.dp)
            .graphicsLayer {
                val now = frame()
                translationX = (now.sunX - WIDTH / 2) * density
                translationY = (now.sunY - BOTTOM + GLOW_BOX / 2) * density
                alpha = if (now.isDay) 1f else 0f
                val phase = seconds() % 5f / 2.5f
                val breath = CssEaseInOut.transform(if (phase < 1f) phase else 2f - phase)
                scaleX = 1f + 0.18f * breath
                scaleY = scaleX
            }
            .drawBehind { drawCircle(Color(GOLD), size.minDimension / 2, alpha = 0.28f) },
    )
}

@Composable
private fun rememberTrack(state: PatroState): SkyTrack {
    val resolver = LocalFontFamilyResolver.current
    val fontScale = LocalDensity.current.fontScale
    val font = LocalFonts.current.text
    val language = state.language
    val locales = LocalLocaleList.current
    return remember(resolver, locales, fontScale, font, language) {
        // One unit of text is one design pixel: the canvas does the scaling.
        val measurer = TextMeasurer(resolver, locales, Density(1f, fontScale), LayoutDirection.Ltr)
        SkyTrack(measurer, font, language)
    }
}

/** Seconds for the twinkle and the breathing. Runs only while something that uses it can be seen. */
@Composable
private fun rememberSeconds(state: PatroState, frame: () -> SkyFrame, still: Boolean): State<Float> {
    val seconds = remember { mutableFloatStateOf(0f) }
    val running by remember(state, still) {
        derivedStateOf {
            !still && state.overlay == null && (state.screen == Screen.TODAY || state.screen == Screen.MONTH) &&
                (frame().isDay || frame().stars > 0.01f)
        }
    }
    LaunchedEffect(running) {
        if (running) ambientFrames { seconds.floatValue = (it % 3_600_000_000_000L) / 1e9f }
    }
    return seconds
}
