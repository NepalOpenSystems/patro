package io.github.nepalopensystems.patro.sky

import io.github.nepalopensystems.patro.calendar.Skyline
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

class MoonClearanceTest {
    @ParameterizedTest
    @EnumSource(Skyline::class)
    fun `a high moon is fully shown`(skyline: Skyline) {
        for (x in 0..390 step 10) assertEquals(1f, moonClearance(x.toFloat(), 150f, skyline))
    }

    @ParameterizedTest
    @EnumSource(Skyline::class)
    fun `the moon is gone before the hills can cut it`(skyline: Skyline) {
        for (x in 0..390 step 10) assertEquals(0f, moonClearance(x.toFloat(), 275f, skyline))
    }

    @ParameterizedTest
    @EnumSource(Skyline::class)
    fun `it only fades as it sets`(skyline: Skyline) {
        for (x in 0..390 step 10) {
            val fade = (150..290).map { moonClearance(x.toFloat(), it.toFloat(), skyline) }
            assertTrue(fade.zipWithNext().all { (above, below) -> below <= above })
        }
    }
}
