package io.github.nepalopensystems.patro.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HabitsTest {
    private val new = Habits(firstDay = 100)

    @Test
    fun `an account is offered after two choices, from the second day on`() {
        assertFalse(new.copy(choices = 2).isTimeToOfferAccount(100))
        assertFalse(new.copy(choices = 1).isTimeToOfferAccount(101))
        assertTrue(new.copy(choices = 2).isTimeToOfferAccount(101))
    }

    @Test
    fun `an account is offered once`() {
        assertFalse(new.copy(choices = 9, offeredAccount = 101).isTimeToOfferAccount(900))
    }

    @Test
    fun `a rating is asked after ten days, five of them with Patro`() {
        assertFalse(new.copy(days = 5).isTimeToRate(109))
        assertFalse(new.copy(days = 4).isTimeToRate(110))
        assertTrue(new.copy(days = 5).isTimeToRate(110))
    }

    @Test
    fun `two weeks pass between two questions`() {
        val offered = new.copy(days = 9, offeredAccount = 105)
        assertFalse(offered.isTimeToRate(118))
        assertTrue(offered.isTimeToRate(119))
        assertFalse(new.copy(choices = 5, askedToRate = 110).isTimeToOfferAccount(120))
    }

    @Test
    fun `a day counts once however often Patro is opened`() {
        assertEquals(1, new.openedOn(100).days)
        assertEquals(2, new.openedOn(101).openedOn(101).days)
    }
}
