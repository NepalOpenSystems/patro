package io.github.nepalopensystems.patro.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
            it[TITHI] = settings.showTithi
            it[HOLIDAYS] = settings.showHolidays
            it[SECOND_DATE] = settings.showSecondDate
            it[SECOND_CLOCK] = settings.showSecondClock
            it[OPEN_OTHER] = settings.openWithOther
            it[WELCOMED] = settings.welcomed
            val places = settings.places
            if (places == null) it.remove(PLACES) else it[PLACES] = places.joinToString(",")
        }
    }

    /** Which pictures the widget picker was last given. */
    suspend fun previewVersion(): String? = context.dataStore.data.first()[PREVIEWS]

    suspend fun savePreviewVersion(version: String) {
        context.dataStore.edit { it[PREVIEWS] = version }
    }

    private fun Preferences.toSettings(): Settings {
        val base = Settings()
        return Settings(
            language = Language.entries.find { it.name == this[LANGUAGE] } ?: base.language,
            look = Look.entries.find { it.name == this[LOOK] } ?: base.look,
            font = FontChoice.entries.find { it.name == this[FONT] } ?: base.font,
            showTithi = this[TITHI] ?: base.showTithi,
            showHolidays = this[HOLIDAYS] ?: base.showHolidays,
            showSecondDate = this[SECOND_DATE] ?: base.showSecondDate,
            showSecondClock = this[SECOND_CLOCK] ?: base.showSecondClock,
            openWithOther = this[OPEN_OTHER] ?: base.openWithOther,
            places = this[PLACES]?.split(',')?.filter { it.isNotEmpty() },
            welcomed = this[WELCOMED] ?: base.welcomed,
        )
    }

    private companion object {
        val LANGUAGE = stringPreferencesKey("language")
        val LOOK = stringPreferencesKey("look")
        val FONT = stringPreferencesKey("font")
        val TITHI = booleanPreferencesKey("tithi")
        val HOLIDAYS = booleanPreferencesKey("holidays")
        val SECOND_DATE = booleanPreferencesKey("second_date")
        val SECOND_CLOCK = booleanPreferencesKey("second_clock")
        val OPEN_OTHER = booleanPreferencesKey("open_with_other")
        val PLACES = stringPreferencesKey("places")
        val PREVIEWS = stringPreferencesKey("widget_previews")
        val WELCOMED = booleanPreferencesKey("welcomed")
    }
}
