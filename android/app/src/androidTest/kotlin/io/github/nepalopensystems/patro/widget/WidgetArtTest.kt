package io.github.nepalopensystems.patro.widget

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.calendar.Places
import io.github.nepalopensystems.patro.data.Settings
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Draws every widget in several states. The pictures stay in the app's cache folder for a person to look at. */
@RunWith(AndroidJUnit4::class)
class WidgetArtTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val folder = File(context.cacheDir, "widgets").apply { mkdirs() }

    @Test
    fun drawsEveryWidget() {
        val nepal = ZoneOffset.ofHoursMinutes(5, 45)
        fun at(hour: Int, minute: Int) = LocalDateTime.of(2026, 12, 22, hour, minute).toEpochSecond(nepal) / 60.0
        val english = Settings(language = Language.ENGLISH)
        draw("morning", WidgetContent(Settings(), Places.Kathmandu, at(9, 41)), Settings(), false, 1f)
        draw("night", WidgetContent(english, Places.Kathmandu, at(20, 30)), english, true, 1f)
        draw("sydney", WidgetContent(english, Places.Sydney, at(9, 41)), english, false, 1.3f)
        val bare = Settings(showTithi = false, showSecondDate = false, showHolidays = false)
        draw("bare", WidgetContent(bare, Places.Kathmandu, at(17, 0)), bare, false, 1f)
    }

    private fun draw(name: String, content: WidgetContent, settings: Settings, dark: Boolean, tall: Float) {
        val art = WidgetArt(context, settings, content)
        val colors = WidgetColors.of(context, dark)
        for (kind in WidgetKind.entries) {
            val bitmap = art.draw(kind, (kind.width * 3).toInt(), (kind.height * 3 * tall).toInt(), colors)
            assertTrue(kind.name, bitmap.getPixel(bitmap.width / 2, bitmap.height / 2) ushr 24 == 0xFF)
            File(folder, "$name-${kind.name.lowercase()}.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
}
