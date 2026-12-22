package io.github.nepalopensystems.patro.pages

internal const val DHAKA_COLUMNS = 52

/** The rows that are on the loom before anyone adds a thread. */
internal const val DHAKA_BASE_ROWS = 26

/** Older rows move down off the cloth once it is this tall. */
internal const val DHAKA_VISIBLE_ROWS = 29

private const val OPENING_DELAY = 0.15f
private const val ROW_STAGGER = 0.075f
private const val ROW_SECONDS = 0.5f

/** From the first row starting to the last row finishing when the page opens. */
internal const val DHAKA_OPENING_SECONDS = OPENING_DELAY + (DHAKA_BASE_ROWS - 1) * ROW_STAGGER + ROW_SECONDS

/** The three colours woven over the crimson ground. */
internal enum class DhakaShade { A, B, C }

/** The diamonds of the Dhaka pattern, repeating every 18 threads across and 20 rows up. Null shows the ground. */
internal fun dhakaShade(x: Int, y: Int): DhakaShade? {
    val row = y % 20
    val k = kotlin.math.abs((x + 1) % 18 - 9) + kotlin.math.abs(row - 11)
    return when {
        row == 0 -> if (x % 2 == 1) DhakaShade.A else DhakaShade.B
        row == 1 || row == 19 -> null
        k <= 1 || k == 8 -> DhakaShade.A
        k == 3 -> DhakaShade.B
        k == 5 || k == 6 -> DhakaShade.C
        k > 13 -> if (k % 2 == 1) DhakaShade.B else DhakaShade.C
        else -> null
    }
}

/** Neighbouring cells of one colour as single stretches, so that no seams show between them. */
internal fun dhakaRuns(filled: (Int) -> Boolean): List<IntRange> = buildList {
    var x = 0
    while (x < DHAKA_COLUMNS) {
        if (filled(x)) {
            var end = x
            while (end < DHAKA_COLUMNS && filled(end)) end++
            add(x until end)
            x = end
        } else {
            x++
        }
    }
}

/** How much of a base [row] is woven, before easing, [seconds] after the page opened. Rows start from the bottom. */
internal fun dhakaRowProgress(row: Int, seconds: Float): Float =
    ((seconds - OPENING_DELAY - row * ROW_STAGGER) / ROW_SECONDS).coerceIn(0f, 1f)

/** The shuttle goes there and back, so every other row is woven from the right. */
internal fun dhakaFromRight(row: Int): Boolean = row % 2 == 1
