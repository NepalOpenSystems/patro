package io.github.nepalopensystems.patro

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.nepalopensystems.patro.account.FirebaseCloud
import io.github.nepalopensystems.patro.calendar.Astronomy
import io.github.nepalopensystems.patro.calendar.PatroCalendar
import io.github.nepalopensystems.patro.calendar.Places
import io.github.nepalopensystems.patro.calendar.local
import io.github.nepalopensystems.patro.data.Settings
import io.github.nepalopensystems.patro.data.SettingsStore
import io.github.nepalopensystems.patro.data.ThemeStore
import io.github.nepalopensystems.patro.theme.ThemeShelf
import io.github.nepalopensystems.patro.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext
import java.time.ZoneId

class PatroViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SettingsStore(application)
    private val themeStore = ThemeStore(application, viewModelScope)
    private val saves = Channel<Settings>(Channel.CONFLATED)

    /** Null until the saved settings are read. The splash screen covers that moment. */
    var state by mutableStateOf<PatroState?>(null)
        private set

    init {
        viewModelScope.launch {
            val settings = store.load()
            val own = themeStore.load()
            val themes = ThemeShelf(own, themeStore)
            themes.prepare(settings.theme)
            val now = nowMinutes()
            val here = withContext(Dispatchers.Default) {
                warmUp(now)
                Places.forZone(ZoneId.systemDefault())
            }
            // Compose's own dispatcher, so animations started from the state run on the display's frames.
            state = PatroState(
                settings,
                here,
                now,
                viewModelScope + AndroidUiDispatcher.Main,
                themes,
                FirebaseCloud(application),
                store.account(),
                store.habits(here.local(now).serial).also { store.saveHabits(it) },
                { account -> viewModelScope.launch { store.saveAccount(account) } },
                { habits -> viewModelScope.launch { store.saveHabits(habits) } },
            ) { saves.trySend(it) }
            themeStore.tidy(own)
            // Once the app has settled: catch up any widget the system has let go stale.
            delay(3_000)
            withContext(Dispatchers.Default) {
                Widgets.refresh(application)
                Widgets.publishPreviews(application)
            }
        }
        viewModelScope.launch {
            for (settings in saves) {
                store.save(settings)
                withContext(Dispatchers.Default) {
                    Widgets.refresh(application)
                    Widgets.publishPreviews(application)
                }
            }
        }
    }

    /** Works out this month away from the main thread, so the first frame finds everything ready. */
    private fun warmUp(now: Double) {
        val today = PatroCalendar.day(Places.Kathmandu.local(now).serial) ?: return
        val first = PatroCalendar.monthStart(today.monthIndex)
        for (serial in first - 7..first + 38) PatroCalendar.day(serial)?.tithiIndex
        Astronomy.tithiAt(today.serial, today.sun.rise)
    }
}

fun nowMinutes(): Double = System.currentTimeMillis() / 60_000.0
