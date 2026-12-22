package io.github.nepalopensystems.patro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.LocalMoment
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.PatroDay
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.Places
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class Screen { TODAY, MONTH, WORLD, CONVERT }

enum class Overlay { SETTINGS, PLACES }

/**
 * The whole app hangs off one instant: the real time, plus the shift the person has dragged. Every screen reads from it.
 *
 * [shift], [instant] and [minute] change on every frame while someone drags or the sky glides. Read them in a draw or
 * layout lambda, or through derivedStateOf, so that a drag never recomposes a screen.
 */
@Stable
class PatroState(
    settings: Settings,
    val home: Place,
    now: Double,
    private val scope: CoroutineScope,
    private val onSettings: (Settings) -> Unit,
) {
    var settings by mutableStateOf(settings)
        private set

    fun update(change: (Settings) -> Settings) {
        settings = change(settings)
        onSettings(settings)
    }

    val language: Language get() = settings.language
    val isNepali: Boolean get() = settings.language == Language.NEPALI

    /** Picks the string for the current language. */
    fun text(ne: String, en: String): String = if (isNepali) ne else en

    // Time
    var now by mutableDoubleStateOf(now)
    var shift by mutableDoubleStateOf(0.0)
        private set
    val instant: Double get() = now + shift

    /** Whether the time has been moved away from now. */
    val isShifted: Boolean by derivedStateOf { abs(shift) >= 0.5 }
    private var glide: Job? = null

    /** Set when the person has turned animations off: glides become jumps. */
    var reduceMotion = false

    fun dragShift(to: Double) {
        glide?.cancel()
        shift = to
    }

    /** Moves the time smoothly, so the sky travels there. */
    fun glideShift(to: Double) {
        glide?.cancel()
        if (reduceMotion) {
            shift = to
            return
        }
        glide = scope.launch {
            val distance = abs(to - shift)
            Animatable(shift.toFloat()).animateTo(
                to.toFloat(),
                tween(durationMillis = 900 + distance.coerceAtMost(900.0).toInt(), easing = FastOutSlowInEasing),
            ) { shift = value.toDouble() }
            shift = to
        }
    }

    // Places
    val other: Place = if (home == Places.Kathmandu) Places.Sydney else Places.Kathmandu
    val start: Place get() = if (settings.openWithOther) other else home
    private var placeChoice by mutableStateOf<Place?>(null)
    val place: Place get() = placeChoice ?: start
    val places: List<Place> by derivedStateOf {
        val ids = this.settings.places ?: listOf(home.id, other.id)
        val chosen = ids.mapNotNull { if (it == home.id) home else Places.byId(it) }
        if (home in chosen) chosen else listOf(home) + chosen
    }

    fun placeName(place: Place): String =
        if (place == Places.Kathmandu) text("नेपाल", "Nepal") else text(place.ne, place.en)

    fun togglePlace(place: Place) {
        if (place == home) return
        val next = if (place in places) places - place else places + place
        if (placeChoice == place) placeChoice = null
        update { it.copy(places = next.map(Place::id)) }
    }

    /** The clock in [place] at the shown instant. */
    val moment: LocalMoment get() = place.local(instant)
    val minute: Double get() = moment.minute

    /** Today and the time right now in [place], whatever has been dragged. */
    val todaySerial: Int by derivedStateOf { place.local(this.now).serial }

    // The chosen day. A phone clock outside the table shows the table's nearest day.
    private val tableDays =
        PatroCalendar.monthStart(0)..<PatroCalendar.monthStart(PatroCalendar.monthCount)
    private var selectedChoice by mutableStateOf<Int?>(null)
    val selected: Int by derivedStateOf { (selectedChoice ?: moment.serial).coerceIn(tableDays) }
    val day: PatroDay by derivedStateOf { checkNotNull(PatroCalendar.day(selected)) }

    /** The chosen day is the day of the shown instant, so its tithi can be the one running at that very time. */
    val isLive: Boolean by derivedStateOf { selected == moment.serial }
    private var monthChoice by mutableStateOf<Int?>(null)
    val monthIndex: Int by derivedStateOf { monthChoice ?: day.monthIndex }

    /** Goes up by one each time the big dates should roll. */
    var rolls by mutableIntStateOf(0)
        private set

    /** 1 when the calendar last moved forward, -1 when back, 0 when it stayed. */
    var direction by mutableIntStateOf(0)
        private set

    fun select(serial: Int, direction: Int = 0) {
        val day = PatroCalendar.day(serial) ?: return
        this.direction = direction
        selectedChoice = serial
        monthChoice = day.monthIndex
        rolls++
    }

    /** Selects a day without the roll, for the converter wheels. */
    fun turnTo(serial: Int) {
        val day = PatroCalendar.day(serial) ?: return
        direction = 0
        selectedChoice = serial
        monthChoice = day.monthIndex
    }

    /** One week on the Today screen, one month on the Month screen. */
    fun step(by: Int) {
        if (screen != Screen.MONTH) return select(selected + 7 * by, by)
        val first = PatroCalendar.monthStart(monthIndex)
        val next = PatroCalendar.addMonthsBs(first, by)
        if (next == first) return
        select(if (selected - day.day + 1 == first) PatroCalendar.addMonthsBs(selected, by) else next, by)
    }

    private fun backToToday() {
        selectedChoice = null
        monthChoice = null
        direction = 0
        rolls++
    }

    fun showPlace(place: Place) {
        glide?.cancel()
        placeChoice = place
        backToToday()
    }

    /** Opens [place] from World time. */
    fun openPlace(place: Place) {
        showPlace(place)
        shift = 0.0
        screen = Screen.TODAY
    }

    fun setOpenWithOther(value: Boolean) {
        update { it.copy(openWithOther = value) }
        placeChoice = null
        backToToday()
    }

    fun setLanguage(language: Language) {
        update { it.copy(language = language) }
        direction = 0
        rolls++
    }

    fun convertToday() {
        selectedChoice = null
        monthChoice = null
        shift = 0.0
    }

    // Where the person is
    var screen by mutableStateOf(Screen.TODAY)
        private set
    var overlay by mutableStateOf<Overlay?>(null)

    fun goTo(screen: Screen) {
        glide?.cancel()
        shift = 0.0
        if (screen == Screen.TODAY) backToToday() else direction = 0
        this.screen = screen
    }

    /** Opens or folds the month without losing the chosen day. */
    fun toggleMonth() {
        direction = 0
        screen = if (screen == Screen.MONTH) Screen.TODAY else Screen.MONTH
    }
}
