package io.github.nepalopensystems.patro.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.nepalopensystems.patro.account.SignedIn
import io.github.nepalopensystems.patro.account.choosingSince
import io.github.nepalopensystems.patro.calendar.Language
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsStore(private val context: Context) {
    suspend fun load(): Settings = context.dataStore.data.first().toSettings()

    suspend fun save(settings: Settings) {
        context.dataStore.edit {
            it[LANGUAGE] = settings.language.name
            it[LOOK] = settings.look.name
            it[FONT] = settings.font.name
            it[THEME] = settings.theme
            it[TITHI] = settings.showTithi
            it[HOLIDAYS] = settings.showHolidays
            it[SECOND_DATE] = settings.showSecondDate
            it[SECOND_CLOCK] = settings.showSecondClock
            it[OPEN_OTHER] = settings.openWithOther
            it[WELCOMED] = settings.welcomed
            it[CHOSEN] = settings.chosen
            val places = settings.places
            if (places == null) it.remove(PLACES) else it[PLACES] = places.joinToString(",")
            val other = settings.otherPlace
            if (other == null) it.remove(OTHER_PLACE) else it[OTHER_PLACE] = other
        }
    }

    /** Which pictures the widget picker was last given. */
    suspend fun previewVersion(): String? = context.dataStore.data.first()[PREVIEWS]

    suspend fun savePreviewVersion(version: String) {
        context.dataStore.edit { it[PREVIEWS] = version }
    }

    suspend fun habits(today: Int): Habits {
        val saved = context.dataStore.data.first()
        val first = saved[FIRST_DAY] ?: return Habits(today)
        return Habits(
            first,
            saved[LAST_DAY] ?: first,
            saved[DAYS] ?: 1,
            saved[CHOICES] ?: 0,
            saved[OFFERED_ACCOUNT],
            saved[ASKED_TO_RATE],
        ).openedOn(today)
    }

    suspend fun saveHabits(habits: Habits) {
        context.dataStore.edit {
            it[FIRST_DAY] = habits.firstDay
            it[LAST_DAY] = habits.lastDay
            it[DAYS] = habits.days
            it[CHOICES] = habits.choices
            if (habits.offeredAccount != null) it[OFFERED_ACCOUNT] = habits.offeredAccount
            if (habits.askedToRate != null) it[ASKED_TO_RATE] = habits.askedToRate
        }
    }

    /** Which account this device follows, kept here so that nothing of Firebase has to start without one. */
    suspend fun account(): SignedIn? {
        val saved = context.dataStore.data.first()
        return saved[ACCOUNT]?.let { SignedIn(it, saved[LEAVING] == true) }
    }

    suspend fun saveAccount(account: SignedIn?) {
        context.dataStore.edit {
            if (account == null) it.remove(ACCOUNT) else it[ACCOUNT] = account.uid
            if (account?.isLeaving == true) it[LEAVING] = true else it.remove(LEAVING)
        }
    }

    private fun Preferences.toSettings(): Settings {
        val base = Settings()
        return Settings(
            language = Language.entries.find { it.name == this[LANGUAGE] } ?: base.language,
            look = Look.entries.find { it.name == this[LOOK] } ?: base.look,
            font = FontChoice.entries.find { it.name == this[FONT] } ?: base.font,
            theme = this[THEME] ?: base.theme,
            showTithi = this[TITHI] ?: base.showTithi,
            showHolidays = this[HOLIDAYS] ?: base.showHolidays,
            showSecondDate = this[SECOND_DATE] ?: base.showSecondDate,
            showSecondClock = this[SECOND_CLOCK] ?: base.showSecondClock,
            openWithOther = this[OPEN_OTHER] ?: base.openWithOther,
            places = this[PLACES]?.split(',')?.filter { it.isNotEmpty() },
            otherPlace = this[OTHER_PLACE],
            welcomed = this[WELCOMED] ?: base.welcomed,
            chosen = this[CHOSEN].orEmpty(),
        ).let {
            // Saved before Patro kept track: whatever is not the default was chosen.
            if (CHOSEN in this) it else it.choosingSince(Settings())
        }
    }

    private companion object {
        val LANGUAGE = stringPreferencesKey("language")
        val LOOK = stringPreferencesKey("look")
        val FONT = stringPreferencesKey("font")
        val THEME = stringPreferencesKey("theme")
        val TITHI = booleanPreferencesKey("tithi")
        val HOLIDAYS = booleanPreferencesKey("holidays")
        val SECOND_DATE = booleanPreferencesKey("second_date")
        val SECOND_CLOCK = booleanPreferencesKey("second_clock")
        val OPEN_OTHER = booleanPreferencesKey("open_with_other")
        val PLACES = stringPreferencesKey("places")
        val OTHER_PLACE = stringPreferencesKey("other_place")
        val PREVIEWS = stringPreferencesKey("widget_previews")
        val CHOSEN = stringSetPreferencesKey("chosen")
        val FIRST_DAY = intPreferencesKey("first_day")
        val CHOICES = intPreferencesKey("choices")
        val LAST_DAY = intPreferencesKey("last_day")
        val DAYS = intPreferencesKey("days")
        val OFFERED_ACCOUNT = intPreferencesKey("offered_account")
        val ASKED_TO_RATE = intPreferencesKey("asked_to_rate")
        val ACCOUNT = stringPreferencesKey("account")
        val LEAVING = booleanPreferencesKey("leaving")
        val WELCOMED = booleanPreferencesKey("welcomed")
    }
}
