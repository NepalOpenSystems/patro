package io.github.nepalopensystems.patro

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TIMEOUT_MILLIS = 10_000L

/** Opens the real app, picks English and visits the four tabs. */
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private val englishChoice = hasContentDescription("English,", substring = true)

    @Test
    fun picksALanguageAndVisitsEveryTab() {
        // On a new install the language prompt hides everything behind it.
        compose.waitUntil(TIMEOUT_MILLIS) { exists(isTab) || exists(englishChoice) }
        pickEnglish()

        visit(tab = "Month", expect = hasContentDescription("Show one week"))
        visit(tab = "World", expect = hasText("World time"))
        visit(tab = "Convert", expect = hasText("Date converter"))
        visit(tab = "Today", expect = hasContentDescription("Show full month"))
    }

    /** The language is asked once per install, so a later run switches from the top bar instead. */
    private fun pickEnglish() {
        if (exists(englishChoice)) {
            compose.onNode(englishChoice).performClick()
            // Then Patro asks about the person's place. Nepal alone will do.
            waitFor(hasText("Not now"))
            compose.onNode(hasText("Not now")).performClick()
            compose.waitUntil(TIMEOUT_MILLIS) { !exists(hasText("Not now")) }
        } else if (exists(hasContentDescription("Switch to English"))) {
            compose.onNode(hasContentDescription("Switch to English")).performClick()
        }
        waitFor(isTab and hasText("Today"))
    }

    private fun visit(tab: String, expect: SemanticsMatcher) {
        compose.onNode(isTab and hasText(tab)).performClick()
        waitFor(expect)
    }

    private fun exists(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(TIMEOUT_MILLIS) { exists(matcher) }
}
