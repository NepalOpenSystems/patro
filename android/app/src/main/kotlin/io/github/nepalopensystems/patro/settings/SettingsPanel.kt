package io.github.nepalopensystems.patro.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.data.Look
import io.github.nepalopensystems.patro.ui.LocalMetrics

@Composable
fun SettingsPanel(state: PatroState, modifier: Modifier = Modifier) {
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(bottom = LocalMetrics.current.bottom + 16.dp),
    ) {
        WeekPreview(state, Modifier.padding(top = 10.dp))
        Toggles(state, Modifier.padding(top = 4.dp))
        FontCards(state, Modifier.padding(top = 12.dp))
        Column(Modifier.padding(top = 8.dp)) {
            val settings = state.settings
            SegmentRow(
                title = state.text("रूप", "Look"),
                width = 232.dp,
                options = if (state.isNepali) {
                    listOf("फोनजस्तै", "उज्यालो", "अँध्यारो")
                } else {
                    listOf("Auto", "Light", "Dark")
                },
                chosen = settings.look.ordinal,
            ) { index -> state.update { it.copy(look = Look.entries[index]) } }
            SegmentRow(
                title = state.text("भाषा", "Language"),
                width = 180.dp,
                options = listOf("नेपाली", "English"),
                chosen = settings.language.ordinal,
            ) { index ->
                val language = Language.entries[index]
                if (language != state.language) state.setLanguage(language)
            }
            SegmentRow(
                title = state.text("खोल्दा देखिने ठाउँ", "Open with"),
                width = 180.dp,
                options = listOf(state.placeName(state.home), state.placeName(state.other)),
                chosen = if (settings.openWithOther) 1 else 0,
            ) { index ->
                if ((index == 1) != settings.openWithOther) state.setOpenWithOther(index == 1)
            }
        }
    }
}
