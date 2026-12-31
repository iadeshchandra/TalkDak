package app.talkdak.dialer

import app.talkdak.dialer.core.MotionMode
import app.talkdak.dialer.core.MotionPolicyResolver
import app.talkdak.dialer.core.MotionTier
import app.talkdak.dialer.core.RingReliability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionReliabilityTest {
    private fun resolve(
        mode: MotionMode = MotionMode.AUTO, elder: Boolean = false,
        scale: Float = 1f, lowRam: Boolean = false, ramMb: Long = 8192,
        powerSave: Boolean = false,
    ) = MotionPolicyResolver.resolve(mode, elder, scale, lowRam, ramMb, powerSave)

    @Test fun capablePhoneGetsFullMotion() {
        val p = resolve()
        assertEquals(MotionTier.FULL, p.tier)
        assertTrue(p.infiniteAllowed)
        assertTrue(p.screenMs in 200..300)
    }

    @Test fun floorPhoneIsCalmEvenWhenFullPicked() {
        assertEquals(MotionTier.REDUCED, resolve(MotionMode.FULL, lowRam = true).tier)
        assertEquals(MotionTier.REDUCED, resolve(MotionMode.FULL, ramMb = 2048).tier)
        assertEquals(MotionTier.REDUCED, resolve(powerSave = true).tier)
        assertFalse(resolve(lowRam = true).infiniteAllowed)
    }

    @Test fun elderAndSystemReducedMotionWin() {
        assertEquals(MotionTier.REDUCED, resolve(MotionMode.FULL, elder = true).tier)
        // Android animator scale 0 = user turned animations off: stillness.
        assertEquals(MotionTier.OFF, resolve(MotionMode.FULL, scale = 0f).tier)
        assertEquals(MotionTier.OFF, resolve(MotionMode.OFF).tier)
        assertEquals(0, resolve(MotionMode.OFF).screenMs)
    }

    @Test fun motionModeStorageFallsBackToAuto() {
        assertEquals(MotionMode.AUTO, MotionMode.fromStorage(null))
        assertEquals(MotionMode.AUTO, MotionMode.fromStorage("junk"))
        assertEquals(MotionMode.REDUCED, MotionMode.fromStorage("REDUCED"))
    }

    @Test fun refreshDebounceAndBackoff() {
        assertTrue(RingReliability.shouldRefresh(0L, 1_000L))
        assertFalse(RingReliability.shouldRefresh(1_000L, 2_000L))
        assertTrue(RingReliability.shouldRefresh(1_000L, 20_000L))
        assertEquals(30_000L, RingReliability.retryDelayMs(0))
        assertEquals(300_000L, RingReliability.retryDelayMs(9))
    }

    @Test fun ringIssuesNameEveryBlocker() {
        assertTrue(RingReliability.issues(
            hasAccount = true, anyOnline = true, notificationsAllowed = true,
            fullScreenAllowed = true, batteryExempt = true,
            networkOnline = true).isEmpty())
        val issues = RingReliability.issues(
            hasAccount = true, anyOnline = false, notificationsAllowed = false,
            fullScreenAllowed = false, batteryExempt = false,
            networkOnline = false)
        assertEquals(
            listOf(RingReliability.Issue.NOT_ONLINE,
                RingReliability.Issue.NO_NETWORK,
                RingReliability.Issue.NOTIFICATIONS_OFF,
                RingReliability.Issue.FULL_SCREEN_OFF,
                RingReliability.Issue.BATTERY_RESTRICTED), issues)
        assertEquals(listOf(RingReliability.Issue.NO_ACCOUNT),
            RingReliability.issues(false, false, true, true, true, true)
                .filter { it == RingReliability.Issue.NO_ACCOUNT })
    }
}
