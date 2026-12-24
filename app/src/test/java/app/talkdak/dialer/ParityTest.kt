package app.talkdak.dialer

import app.talkdak.dialer.core.Favourite
import app.talkdak.dialer.core.Parity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParityTest {
    @Test fun blockMatchesAcrossPrefixes() {
        assertTrue(Parity.isBlocked("+8801712345678", listOf("01712345678")))
        assertFalse(Parity.isBlocked("01799999999", listOf("01712345678")))
    }
    @Test fun dndNeverSilencesEmergency() {
        assertTrue(Parity.shouldSilence("01712345678", dnd = true, blocked = emptyList()))
        assertFalse(Parity.shouldSilence("999", dnd = true, blocked = listOf("999")))
    }
    @Test fun favouriteToggle() {
        val fav = Favourite("Rahim", "01712345678")
        val added = Parity.toggleFavourite(emptyList(), fav)
        assertEquals(1, added.size)
        assertTrue(Parity.toggleFavourite(added, fav).isEmpty())
    }
    @Test fun t9MatchesName() {
        assertTrue(Parity.t9Matches("Rahim", "01712345678", "72446"))
        assertTrue(Parity.t9Matches("Rahim", "01712345678", "1712"))
        assertFalse(Parity.t9Matches("Rahim", "01712345678", "999"))
    }
    @Test fun speedDialKeys() {
        val map = mapOf("2" to "0171", "1" to "x")
        assertEquals("0171", Parity.speedDialNumber(map, "2"))
        assertEquals(null, Parity.speedDialNumber(map, "1"))
    }
    @Test fun logFilter() {
        assertTrue(Parity.logMatches("missed", true, Parity.LogFilter.MISSED))
        assertTrue(Parity.logMatches("blocked", true, Parity.LogFilter.MISSED))
        assertFalse(Parity.logMatches("outgoing", false, Parity.LogFilter.INCOMING))
    }
}
