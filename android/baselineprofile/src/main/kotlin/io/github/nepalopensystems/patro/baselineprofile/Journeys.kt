package io.github.nepalopensystems.patro.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

internal const val TARGET = "io.github.nepalopensystems.patro"

private const val TIMEOUT_MILLIS = 5_000L
private const val PROMPT_MILLIS = 2_000L
private const val DRAG_STEPS = 30

private val englishChoice = By.descStartsWith("English,")

/** Starts the app and leaves it in English, so that every label below is known. */
internal fun MacrobenchmarkScope.startInEnglish() {
    startActivityAndWait()
    val choice = device.wait(Until.findObject(englishChoice), PROMPT_MILLIS)
    if (choice != null) {
        choice.click()
        device.wait(Until.gone(englishChoice), TIMEOUT_MILLIS)
    } else {
        device.findObject(By.desc("Switch to English"))?.click()
    }
    device.waitForIdle()
}

private fun MacrobenchmarkScope.find(selector: BySelector): UiObject2 =
    checkNotNull(device.wait(Until.findObject(selector), TIMEOUT_MILLIS)) { "Not on screen: $selector" }

/** The bottom bar is the lowest thing with its name; "Today" is also a button on the converter. */
private fun MacrobenchmarkScope.openTab(name: String) {
    find(By.text(name))
    device.findObjects(By.text(name)).maxBy { it.visibleBounds.top }.click()
    device.waitForIdle()
}

/** A sideways drag between two points well inside the screen, clear of the system back gesture. */
private fun MacrobenchmarkScope.drag(y: Int, forward: Boolean) {
    val left = device.displayWidth / 5
    val right = device.displayWidth - left
    device.swipe(if (forward) right else left, y, if (forward) left else right, y, DRAG_STEPS)
    device.waitForIdle()
}

internal fun MacrobenchmarkScope.dragSky() {
    val y = find(By.desc("Move through the day")).visibleBounds.centerY()
    drag(y, forward = true)
    drag(y, forward = false)
}

internal fun MacrobenchmarkScope.openMonth() {
    openTab("Month")
    find(By.desc("Show one week"))
}

internal fun MacrobenchmarkScope.swipeMonths() {
    // The grid starts under the weekday names, which sit under the arrows.
    val arrows = find(By.desc("Next")).visibleBounds
    val y = arrows.bottom + arrows.height() * 3
    repeat(3) { drag(y, forward = true) }
    repeat(3) { drag(y, forward = false) }
}

internal fun MacrobenchmarkScope.dragWorldTime() {
    openTab("World")
    find(By.text("World time"))
    drag(device.displayHeight / 2, forward = true)
    drag(device.displayHeight / 2, forward = false)
}

internal fun MacrobenchmarkScope.turnConverter() {
    openTab("Convert")
    find(By.desc("Nepali day")).swipe(Direction.UP, 0.8f)
    device.waitForIdle()
}

internal fun MacrobenchmarkScope.openSettings() {
    openTab("Today")
    find(By.desc("Settings")).click()
    find(By.text("Done")).click()
    device.wait(Until.gone(By.text("Done")), TIMEOUT_MILLIS)
}
