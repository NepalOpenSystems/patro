package io.github.nepalopensystems.patro.sky

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Sky
import io.github.nepalopensystems.patro.calendar.Skyline
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.theme.PatroTheme
import io.github.nepalopensystems.patro.ui.LocalTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.min

internal val CssEaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
internal val CssEaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
private val CubicOut = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)

/** Seconds: the sparks start at 0.22 and fly for 0.9. */
internal const val BURST_SECONDS = 1.12f
private const val TIP_MILLIS = 2800

private data class MoonSight(val date: Long, val seen: Boolean)

/**
 * The sky's own animations. Values are read while drawing. Each "shown" key says which place or date the running
 * animation belongs to: until it catches up, the frame holds what was last drawn, so nothing jumps for a frame.
 */
internal class SkyMotion(private val state: PatroState, private val theme: State<PatroTheme>) {
    private val glide = Animatable(1f)
    private var placeShown by mutableStateOf(state.place)
    private var fromMinute = 0.0
    private var lastMinute = Double.NaN

    private val skylineFade = Animatable(1f)
    private var oldSkyline: Skyline = state.place.skyline

    private val slide = Animatable(1f)
    private var dateShown by mutableLongStateOf(date())
    private var fromMoon: MoonPose? = null
    private var lastMoon: MoonPose? = null

    /** Seconds since the moon popped in or was poked. */
    val burst = Animatable(BURST_SECONDS)

    /** True when the moon pops in from small, false when it only bobs. */
    var popping = false
        private set
    var pokes by mutableIntStateOf(0)
        private set
    var tipShown by mutableStateOf(false)
        private set
    val tip = Animatable(0.5f)
    val ghost = Animatable(1f)

    private var day: SkyDay? = null

    fun poke() {
        pokes++
    }

    /** The skyline being faded away from, and how far the new one has come in. */
    fun fromSkyline(): Skyline = if (placeShown == state.place) oldSkyline else placeShown.skyline

    fun skylineProgress(): Float = if (placeShown == state.place) skylineFade.value else 0f

    private fun date(): Long = state.selected.toLong() shl 32 or (state.place.id.hashCode().toLong() and 0xFFFFFFFF)

    private fun dayFor(): SkyDay {
        val place = state.place
        val serial = state.selected
        day?.let { if (it.serial == serial && it.place == place) return it }
        return SkyDay(serial, place).also { day = it }
    }

    private fun compute(): SkyFrame {
        val day = dayFor()
        var minute = state.minute
        if (day.place != placeShown) {
            if (!lastMinute.isNaN()) minute = lastMinute
        } else {
            val k = glide.value
            if (k < 1f) minute = fromMinute + (minute - fromMinute) * k
            lastMinute = minute
        }
        val theme = theme.value
        val night = Sky.colors(day.sun, minute).stars
        val (goal, percent) = moonPose(day, minute, night, theme.scenery)
        val date = date()
        val settled = date == dateShown
        val k = if (settled) slide.value else 0f
        val from = if (settled) fromMoon else lastMoon
        val moon = if (k < 1f && from != null) {
            val between = from.towards(goal, k)
            between.copy(o = min(between.o, moonClearance(between.x, between.y, day.place.skyline, theme.scenery)))
        } else {
            goal
        }
        if (settled) lastMoon = moon
        val now = if (state.isLive) day.place.local(state.now).minute else Double.NaN
        return SkyFrame(day, minute, now, moon, goal, percent, theme)
    }

    val frame: State<SkyFrame> = derivedStateOf(::compute)

    @Composable
    fun Run(still: Boolean) {
        LaunchedEffect(this) {
            snapshotFlow { state.place }.collectLatest { place ->
                if (place == placeShown) return@collectLatest
                fromMinute = lastMinute
                oldSkyline = placeShown.skyline
                glide.snapTo(0f)
                skylineFade.snapTo(0f)
                placeShown = place
                launch { skylineFade.animateTo(1f, tween(700, easing = CssEaseOut)) }
                glide.animateTo(1f, tween(750, easing = CubicOut))
            }
        }
        LaunchedEffect(this) {
            snapshotFlow(::date).collectLatest { date ->
                if (date == dateShown) return@collectLatest
                fromMoon = lastMoon
                slide.snapTo(0f)
                dateShown = date
                slide.animateTo(1f, tween(700, easing = CubicOut))
            }
        }
        LaunchedEffect(this) {
            var last: MoonSight? = null
            snapshotFlow { MoonSight(date(), frame.value.moonSeen) }.distinctUntilChanged().collect { sight ->
                val before = last
                last = sight
                val appeared = sight.seen && before?.seen != true
                if (appeared || (sight.seen && sight.date != before?.date)) launch { burst(pop = appeared) }
            }
        }
        LaunchedEffect(this) {
            snapshotFlow { frame.value.hasGhost }.distinctUntilChanged().collectLatest { shown ->
                if (!shown) return@collectLatest
                ghost.snapTo(0f)
                ghost.animateTo(1f, tween(700, easing = CssEaseOut))
            }
        }
        val count = pokes
        LaunchedEffect(count, still) {
            if (count == 0) return@LaunchedEffect
            launch { burst(pop = false) }
            tipShown = true
            if (still) {
                tip.snapTo(0.5f)
                delay(TIP_MILLIS.toLong())
            } else {
                tip.snapTo(0f)
                tip.animateTo(1f, tween(TIP_MILLIS, easing = LinearEasing))
            }
            tipShown = false
        }
    }

    private suspend fun burst(pop: Boolean) {
        popping = pop
        burst.snapTo(0f)
        burst.animateTo(BURST_SECONDS, tween((BURST_SECONDS * 1000).toInt(), easing = LinearEasing))
    }
}

@Composable
internal fun rememberSkyMotion(state: PatroState): SkyMotion {
    val theme = rememberUpdatedState(LocalTheme.current)
    return remember(state) { SkyMotion(state, theme) }
}
