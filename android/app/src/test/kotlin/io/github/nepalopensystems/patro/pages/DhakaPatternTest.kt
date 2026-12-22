package io.github.nepalopensystems.patro.pages

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class DhakaPatternTest {
    @Test
    fun `the first row alternates two colours across the whole cloth`() {
        assertEquals(DhakaShade.B, dhakaShade(0, 0))
        assertEquals(DhakaShade.A, dhakaShade(1, 0))
        assertEquals(DhakaShade.A, dhakaShade(DHAKA_COLUMNS - 1, 20))
    }

    @Test
    fun `a diamond has its colours from the middle out`() {
        assertEquals(DhakaShade.A, dhakaShade(8, 11))
        assertEquals(DhakaShade.B, dhakaShade(11, 11))
        assertEquals(DhakaShade.C, dhakaShade(13, 11))
        assertEquals(DhakaShade.A, dhakaShade(16, 11))
        assertNull(dhakaShade(10, 11))
        assertNull(dhakaShade(8, 1))
    }

    @Test
    fun `neighbouring cells join into one run`() {
        assertEquals(listOf(0..1, 50..51), dhakaRuns { it < 2 || it >= 50 })
        assertEquals(emptyList<IntRange>(), dhakaRuns { false })
    }

    @Test
    fun `rows weave from the bottom up and all are done at the end of the opening`() {
        assertEquals(0f, dhakaRowProgress(0, 0.15f))
        assertEquals(0.5f, dhakaRowProgress(0, 0.4f), 0.001f)
        assertEquals(0f, dhakaRowProgress(DHAKA_BASE_ROWS - 1, 2f))
        for (row in 0 until DHAKA_BASE_ROWS) {
            assertEquals(1f, dhakaRowProgress(row, DHAKA_OPENING_SECONDS), 0.001f)
        }
    }
}
