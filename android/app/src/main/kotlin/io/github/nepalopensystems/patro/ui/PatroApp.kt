package io.github.nepalopensystems.patro.ui

import android.provider.Settings.Global
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.data.Look
import io.github.nepalopensystems.patro.theme.PatroTheme
import kotlin.math.hypot

private const val DESIGN_WIDTH = 390f

/** Wider windows keep the content at this many real dp and let the sky fill the rest. */
private const val MAX_COLUMN = 480f

@Composable
fun PatroApp(state: PatroState, modifier: Modifier = Modifier) {
    val systemDark = isSystemInDarkTheme()
    val wantDark = when (state.settings.look) {
        Look.AUTO -> systemDark
        Look.LIGHT -> false
        Look.DARK -> true
    }
    ThemeReveal(Worn(state.theme, wantDark), modifier) { worn ->
        val dark = worn.dark
        val resolver = LocalContext.current.contentResolver
        val still = remember { Global.getFloat(resolver, Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
        SideEffect { state.reduceMotion = still }
        val colors = worn.colors
        NavigationBarIcons(light = dark)
        BoxWithConstraints(Modifier.fillMaxSize().background(colors.background)) {
            val real = LocalDensity.current
            val unit = minOf(maxWidth.value, MAX_COLUMN) / DESIGN_WIDTH
            val density = remember(real, unit) {
                Density(real.density * unit, real.fontScale.coerceIn(0.9f, 1.12f))
            }
            val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
            val metrics = with(density) {
                Metrics(
                    width = constraints.maxWidth.toDp(),
                    height = constraints.maxHeight.toDp(),
                    top = insets.getTop(density).toDp(),
                    bottom = insets.getBottom(density).toDp(),
                )
            }
            CompositionLocalProvider(
                LocalDensity provides density,
                LocalMetrics provides metrics,
                LocalTheme provides worn.theme,
                LocalColors provides colors,
                LocalFonts provides remember(state.settings.font, state.isNepali) {
                    patroFonts(state.settings.font, state.isNepali)
                },
                LocalReduceMotion provides still,
            ) {
                Shell(state)
            }
        }
    }
}

@Composable
private fun NavigationBarIcons(light: Boolean) {
    val window = LocalActivity.current?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = !light
    }
}

/** A theme in one of its two looks. */
private class Worn(val theme: PatroTheme, val dark: Boolean) {
    val colors = theme.colors(dark)

    /** Whether going from one to the other is a change to show off, not just a picture that has been read. */
    fun looksLike(other: Worn) = theme.id == other.theme.id && colors == other.colors
}

/**
 * A new look: the new theme opens as a circle. The old theme is kept as one picture on the GPU with a growing hole in
 * it, so nothing recomposes while it plays.
 */
@Composable
private fun ThemeReveal(wanted: Worn, modifier: Modifier = Modifier, content: @Composable (Worn) -> Unit) {
    var shown by remember { mutableStateOf(wanted) }
    var before by remember { mutableStateOf<ImageBitmap?>(null) }
    var recording by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val layer = rememberGraphicsLayer()
    val hole = remember { Path() }
    val latest by rememberUpdatedState(wanted)
    LaunchedEffect(wanted.theme.id, wanted.colors) {
        if (wanted.looksLike(shown)) return@LaunchedEffect
        try {
            recording = true
            repeat(2) { withFrameNanos { } }
            before = layer.toImageBitmap()
            recording = false
            progress.snapTo(0f)
            shown = latest
            progress.animateTo(1f, tween(700, easing = CubicBezierEasing(0.45f, 0.05f, 0.3f, 1f)))
        } finally {
            recording = false
            shown = latest
            before = null
        }
    }
    Box(
        modifier.fillMaxSize().drawWithContent {
            if (recording) {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            } else {
                drawContent()
            }
            before?.let {
                val center = Offset(size.width * 0.78f, size.height * 0.72f)
                hole.rewind()
                hole.addOval(Rect(center, hypot(center.x, center.y) * progress.value))
                clipPath(hole, ClipOp.Difference) { drawImage(it) }
            }
        },
    ) { content(if (wanted.looksLike(shown)) wanted else shown) }
}
