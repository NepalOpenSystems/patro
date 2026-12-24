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
import io.github.nepalopensystems.patro.account.Account
import io.github.nepalopensystems.patro.account.Cloud
import io.github.nepalopensystems.patro.account.MOST_PLACES
import io.github.nepalopensystems.patro.account.SettingsHolder
import io.github.nepalopensystems.patro.account.SignedIn
import io.github.nepalopensystems.patro.account.choosingSince
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.LocalMoment
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.PatroDay
import io.github.nepalopensystems.patro.calendar.Place
import io.github.nepalopensystems.patro.calendar.Places
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.data.Habits
import io.github.nepalopensystems.patro.data.Settings
import io.github.nepalopensystems.patro.sky.scrubTo
import io.github.nepalopensystems.patro.theme.PatroTheme
import io.github.nepalopensystems.patro.theme.ThemeMaker
import io.github.nepalopensystems.patro.theme.ThemeShelf
import io.github.nepalopensystems.patro.theme.Themes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * The saved ids as they read on this phone. The stand-in "here" means the place the phone is in, which by now may have
 * a place of its own in the list.
 */
private fun List<String>.readAt(here: Place): List<String> = map { if (it == Places.HERE) here.id else it }.distinct()

/** The places in the person's order. Before the first choice that is where they are and Nepal, or Nepal alone. */
internal fun chosenPlaces(settings: Settings, here: Place): List<Place> {
    val ids = settings.places
        ?: if (settings.welcomed) listOf(here.id, Places.Kathmandu.id) else listOf(Places.Kathmandu.id)
    // An account may hold only places that a newer Patro knows.
    return (ids + listOfNotNull(settings.otherPlace)).readAt(here)
        .mapNotNull { if (it == here.id) here else Places.byId(it) }
        .ifEmpty { listOf(Places.Kathmandu) }
}

internal fun homeOf(places: List<Place>, here: Place): Place =
    if (here in places) here else places.find { it == Places.Kathmandu } ?: places.first()

enum class Screen { TODAY, MONTH, WORLD, CONVERT }

enum class Overlay { SETTINGS, PLACES, FEEDBACK, ACCOUNT, DATES }

enum class FeedbackKind { WRONG_DATE, WISH, BROKEN }

/** Whole pages that slide in over everything, opened from Settings. */
enum class Page { THEMES, DEVICES, OPEN_SOURCE, SHARE }

/**
 * The whole app hangs off one instant: the real time, plus the shift the person has dragged. Every screen reads from it.
 *
 * [shift], [instant] and [minute] change on every frame while someone drags or the sky glides. Read them in a draw or
 * layout lambda, or through derivedStateOf, so that a drag never recomposes a screen.
 */
@Stable
class PatroState(
    settings: Settings,
    /** Where the phone's time zone says it is. Only a guess: it joins the places when the person agrees. */
    val here: Place,
    now: Double,
    private val scope: CoroutineScope,
    val themes: ThemeShelf = ThemeShelf(),
    cloud: Cloud? = null,
    signedIn: SignedIn? = null,
    habits: Habits? = null,
    onSignedIn: (SignedIn?) -> Unit = {},
    private val onHabits: (Habits) -> Unit = {},
    private val onSettings: (Settings) -> Unit,
) : SettingsHolder {
    override var settings by mutableStateOf(settings)
        private set

    val account = Account(cloud, signedIn, this, themes, scope, onSignedIn)

    /** For everything the person changes. */
    fun update(change: (Settings) -> Settings) {
        val before = settings
        val after = change(before).choosingSince(before)
        settings = after
        onSettings(after)
        account.settingsChanged(before, after)
    }

    override fun receive(settings: Settings) {
        if (settings == this.settings) return
        this.settings = settings
        onSettings(settings)
    }

    private var habits = habits

    private fun remember(habits: Habits) {
        this.habits = habits
        onHabits(habits)
    }

    /** The offer of an account stands on the Today screen, in the place of the dates to come. */
    var isOfferingAccount by mutableStateOf(false)

    /** [update] for a choice that people would miss on another device. */
    fun choose(change: (Settings) -> Settings) {
        habits?.let { remember(it.copy(choices = it.choices + 1)) }
        update(change)
    }

    val language: Language get() = settings.language
    val isNepali: Boolean get() = settings.language == Language.NEPALI

    /** Picks the string for the current language. */
    fun text(ne: String, en: String): String = if (isNepali) ne else en

    // Theme

    /** A theme being tried out on the real calendar, before it is kept. */
    var peek by mutableStateOf<PatroTheme?>(null)

    /** Shows the theme that is being made on the real calendar, at the time of day it was seen in. */
    fun startPeek() {
        peek = maker.preview()
        overlay = null
        page = null
        goTo(Screen.TODAY)
        scrubTo(maker.minute)
    }

    fun endPeek() {
        peek = null
        backToToday()
        overlay = Overlay.SETTINGS
        page = Page.THEMES
    }

    /** The page where themes are made. */
    val maker = ThemeMaker(themes)

    /** A theme that is not there, or not yet, shows as Himal. The choice stays. */
    val theme: PatroTheme by derivedStateOf {
        peek ?: this.themes.theme(this.settings.theme) ?: Themes.Himal
    }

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
    val places: List<Place> by derivedStateOf { chosenPlaces(this.settings, here) }

    /** The place the person is in once they have added it, else Nepal. */
    val home: Place get() = homeOf(places, here)

    /** The place of the second clock: the one picked for it, else the first that is not home. Null without either. */
    val other: Place? get() = places.find { it.id == settings.otherPlace && it != home } ?: places.find { it != home }
    val start: Place get() = other?.takeIf { settings.openWithOther } ?: home
    private var placeChoice by mutableStateOf<Place?>(null)
    val place: Place get() = placeChoice ?: start

    fun placeName(place: Place): String =
        if (place == Places.Kathmandu) text("नेपाल", "Nepal") else text(place.ne, place.en)

    fun togglePlace(place: Place) {
        if (place == home) return
        // Ids that this version does not know are kept: a newer Patro on another device may know them.
        val ids = (settings.places ?: places.map(Place::id)).readAt(here)
        val isListed = place in places
        if (!isListed && !hasRoomFor(place, ids)) return
        if (placeChoice == place) placeChoice = null
        choose {
            it.copy(
                places = if (isListed) ids - place.id else ids + place.id,
                otherPlace = it.otherPlace.takeUnless { other -> isListed && other == place.id },
            )
        }
    }

    /** Whether [place] can join the saved [ids]. Says so kindly when it cannot. */
    fun hasRoomFor(place: Place, ids: List<String>): Boolean {
        if (place.id == Places.HERE || ids.count { it != Places.HERE } < MOST_PLACES) return true
        say(
            text(
                "३० वटासम्म ठाउँ राख्न सकिन्छ। पहिले एउटा हटाउनुहोस्।",
                "You can keep up to 30 places. Remove one first.",
            ),
        )
        return false
    }

    /** Keeps the places picked on first open: the one the person is in, Nepal, then the others in the order picked. */
    fun startWith(picked: List<Place>) {
        val (first, rest) = picked.partition { it == here }
        val list = (first + Places.Kathmandu + rest).distinct()
        placeChoice = null
        update { it.copy(places = list.map(Place::id)) }
        backToToday()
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
        // Keeping the language that was already there is a choice too.
        update { it.copy(language = language, chosen = it.chosen + "language") }
        direction = 0
        rolls++
    }

    fun convertToday() {
        selectedChoice = null
        monthChoice = null
        shift = 0.0
    }

    // Feedback
    var feedbackKind by mutableStateOf(FeedbackKind.WISH)

    /** What goes along with the message, such as the date that looks wrong. The person can take it off. */
    var feedbackAbout by mutableStateOf<String?>(null)

    fun giveFeedback(kind: FeedbackKind, about: String? = null) {
        feedbackKind = kind
        feedbackAbout = about
        page = null
        overlay = Overlay.FEEDBACK
    }

    /** A short note at the bottom of the screen that goes away by itself. */
    var toast by mutableStateOf<String?>(null)

    /** Takes back what [toast] tells of. */
    var undo: (() -> Unit)? by mutableStateOf(null)

    fun say(note: String, undo: (() -> Unit)? = null) {
        toast = note
        this.undo = undo
    }

    // Where the person is
    var screen by mutableStateOf(Screen.TODAY)
        private set
    var overlay by mutableStateOf<Overlay?>(null)
    var page by mutableStateOf<Page?>(null)

    /** The page to go back to from the share page, which another page can open. */
    private var pageUnder: Page? = null

    fun openShare() {
        pageUnder = page
        page = Page.SHARE
    }

    fun closeShare() {
        page = pageUnder
        pageUnder = null
    }

    /** Closing Settings or Places is the one moment when Patro may offer an account. */
    fun closeOverlay() {
        val closed = overlay
        // The note on the dates is read from Settings, so closing it goes back there.
        overlay = if (closed == Overlay.DATES) Overlay.SETTINGS else null
        if (closed != Overlay.SETTINGS && closed != Overlay.PLACES) return
        val habits = habits ?: return
        val today = here.local(now).serial
        if (account.isSignedIn || !account.canSignUp || !habits.isTimeToOfferAccount(today)) return
        remember(habits.copy(offeredAccount = today))
        isOfferingAccount = true
        goTo(Screen.TODAY)
    }

    /** Set when the store may show its rating window, which it does or does not as it likes. */
    var isTimeToRate by mutableStateOf(false)

    /** Opens the converted date in the calendar. A date that was found is a good moment to ask what Patro is worth. */
    fun openConverted() {
        goTo(Screen.MONTH)
        val habits = habits ?: return
        val today = here.local(now).serial
        if (!habits.isTimeToRate(today)) return
        remember(habits.copy(askedToRate = today))
        isTimeToRate = true
    }

    fun openAccount() {
        isOfferingAccount = false
        page = null
        overlay = Overlay.ACCOUNT
    }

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
