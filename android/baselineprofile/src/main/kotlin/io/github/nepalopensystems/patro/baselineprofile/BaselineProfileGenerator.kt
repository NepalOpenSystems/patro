package io.github.nepalopensystems.patro.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Records what the app runs, so that it is compiled ahead of time on people's phones. */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    /** Cold start only. These classes are also placed first in the dex files. */
    @Test
    fun startup() = rule.collect(packageName = TARGET, includeInStartupProfile = true) {
        pressHome()
        startInEnglish()
    }

    @Test
    fun journeys() = rule.collect(packageName = TARGET) {
        pressHome()
        startInEnglish()
        dragSky()
        openMonth()
        swipeMonths()
        dragWorldTime()
        turnConverter()
        openSettings()
    }
}
