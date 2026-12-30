package app.talkdak.dialer

import app.talkdak.dialer.core.NetworkKind
import app.talkdak.dialer.core.PlainMessages
import app.talkdak.dialer.core.ProvisioningParser
import app.talkdak.dialer.core.Quality
import app.talkdak.dialer.core.QualityMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Mobile-reality audit regressions (2026-12-31): honest copy, https-only
 *  link-outs, offline quality floor. Static UI checks live in the audit
 *  report; these pin the pure-logic half. */
class MobileRealityTest {

    @Test fun userCopyHasNoEmDash() {
        val copy = listOf(
            PlainMessages.registrationOnline("Bangla Call"),
            PlainMessages.encryptionLabel(false, cleartextTransport = true),
            PlainMessages.encryptionLabel(true, cleartextTransport = false),
            PlainMessages.registrationFailed("401"),
            PlainMessages.callFailed("486"),
        )
        copy.forEach { assertFalse("em dash in copy: $it", it.contains("—")) }
    }

    @Test fun provisioningRejectsCleartextRechargeLink() {
        val http = ProvisioningParser.parse(
            "talkdak://add?provider=bd/bangla-call&recharge=http://example.com/pay")
        assertNull(http?.rechargeUrl)
        val https = ProvisioningParser.parse(
            "talkdak://add?provider=bd/bangla-call&recharge=https://example.com/pay")
        assertEquals("https://example.com/pay", https?.rechargeUrl)
    }

    @Test fun offlineAndUnknownNeverClaimFastNetwork() {
        assertEquals("No internet", Quality.networkLabel(NetworkKind.OFFLINE))
        assertEquals("Mobile data", Quality.networkLabel(NetworkKind.UNKNOWN))
        // Auto on offline/unknown stays at the clearest slow-network floor.
        assertEquals(16, Quality.profile(QualityMode.AUTO, NetworkKind.OFFLINE).opusCapKbps)
        assertEquals(32, Quality.profile(QualityMode.AUTO, NetworkKind.UNKNOWN).opusCapKbps)
    }
}
