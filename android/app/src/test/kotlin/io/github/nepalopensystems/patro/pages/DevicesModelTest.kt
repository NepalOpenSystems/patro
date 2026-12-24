package io.github.nepalopensystems.patro.pages

import io.github.nepalopensystems.patro.BuildConfig
import io.github.nepalopensystems.patro.calendar.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DevicesModelTest {
    @Test
    fun `the code reads as the invite link`() {
        assertEquals(BuildConfig.INVITE_LINK, read(BuildConfig.INVITE_CODE_PATH))
    }

    @Test
    fun `the loop has a slow day and a quick night`() {
        assertEquals(1075.0, loopMinute(19_760), 0.5)
        assertEquals(loopMinute(0), loopMinute(26_000), 0.001)
        assertTrue((0..26_000L step 40).all { loopMinute(it) in 0.0..1440.0 })
    }

    @Test
    fun `the chosen device comes forward and the others leave by the nearer side`() {
        assertEquals(Device.MAC.front, Device.MAC.stance(Device.MAC, up = true))
        assertTrue(Device.IPHONE.stance(Device.MAC, up = true).x < -40f)
        assertEquals(430f, Device.LINUX.stance(Device.MAC, up = true).x)
        assertEquals(Device.WEB.overview, Device.WEB.stance(null, up = true))
    }

    @Test
    fun `only devices with something to walk through have three steps`() {
        for (language in Language.entries) {
            for (device in Device.entries) assertEquals(if (device.soon) 0 else 3, device.steps(language).size)
        }
    }

    /** Reads the bytes of a version 3 code without error correction, enough for one that is known to be clean. */
    private fun read(path: String): String {
        val dark = Array(BuildConfig.INVITE_CODE_SIZE) { BooleanArray(BuildConfig.INVITE_CODE_SIZE) }
        for (run in Regex("""M(\d+) (\d+)h(\d+)v1""").findAll(path)) {
            val (x, y, width) = run.destructured
            for (i in 0 until width.toInt()) dark[y.toInt()][x.toInt() + i] = true
        }
        // Bits 2 to 4 of the format information, beside the top left finder, give the mask.
        val format = (0..4).fold(0) { bits, i -> bits shl 1 or if (dark[8][i]) 1 else 0 }
        val mask = (format xor 0b10101) and 0b111
        val bits = StringBuilder()
        var upwards = true
        var right = BuildConfig.INVITE_CODE_SIZE - 1
        while (right > 0) {
            if (right == 6) right--
            for (i in 0 until BuildConfig.INVITE_CODE_SIZE) {
                val y = if (upwards) BuildConfig.INVITE_CODE_SIZE - 1 - i else i
                for (x in intArrayOf(right, right - 1)) {
                    if (!reserved(x, y)) bits.append(if (dark[y][x] != masked(mask, x, y)) '1' else '0')
                }
            }
            upwards = !upwards
            right -= 2
        }
        return decode(bits.toString())
    }

    private fun decode(bits: String): String {
        // The bytes of blocks are interleaved; the level says into how many.
        val bytes = bits.chunked(8).filter { it.length == 8 }.map { it.toInt(2) }
        for ((data, blocks) in listOf(55 to 1, 44 to 1, 34 to 2, 26 to 2)) {
            val ordered = (0 until blocks).flatMap { block -> (block until data step blocks).map { bytes[it] } }
            val stream = ordered.joinToString("") { it.toString(2).padStart(8, '0') }
            if (!stream.startsWith("0100")) continue
            val length = stream.substring(4, 12).toInt(2)
            if (12 + 8 * length > stream.length) continue
            val text = String(ByteArray(length) { stream.substring(12 + 8 * it, 20 + 8 * it).toInt(2).toByte() })
            if (text.startsWith("http")) return text
        }
        return ""
    }

    private fun reserved(x: Int, y: Int): Boolean {
        val finder =
            (x <= 8 && y <= 8) || (x >= BuildConfig.INVITE_CODE_SIZE - 8 && y <= 8) ||
                (x <= 8 && y >= BuildConfig.INVITE_CODE_SIZE - 8)
        val timing = x == 6 || y == 6
        val alignment = x in 20..24 && y in 20..24
        return finder || timing || alignment
    }

    private fun masked(mask: Int, x: Int, y: Int): Boolean = when (mask) {
        0 -> (x + y) % 2 == 0
        1 -> y % 2 == 0
        2 -> x % 3 == 0
        3 -> (x + y) % 3 == 0
        4 -> (y / 2 + x / 3) % 2 == 0
        5 -> x * y % 2 + x * y % 3 == 0
        6 -> (x * y % 2 + x * y % 3) % 2 == 0
        else -> ((x + y) % 2 + x * y % 3) % 2 == 0
    }
}
