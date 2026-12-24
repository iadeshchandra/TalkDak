package app.talkdak.dialer

import app.talkdak.dialer.account.AccountJson
import app.talkdak.dialer.core.PlainMessages
import app.talkdak.dialer.core.SipAccountConfig
import org.junit.Assert.*
import org.junit.Test

class MessagesTest {
    @Test fun registrationFailuresArePlainAndBilingual() {
        assertTrue(PlainMessages.registrationFailed("401 Unauthorized").contains("Password"))
        assertTrue(PlainMessages.registrationFailed("408 Request Timeout").contains("not answering"))
        assertTrue(PlainMessages.registrationFailed("DNS resolution failed").contains("Server address"))
        assertTrue(PlainMessages.registrationFailed("TLS handshake error").contains("Secure connection"))
        // Never a raw code alone: every message carries Bangla.
        listOf("401", "408", "404", "503", "unknown").forEach {
            assertTrue(PlainMessages.registrationFailed(it).any { c -> c.code in 0x0980..0x09FF })
        }
    }

    @Test fun callFailuresArePlain() {
        assertTrue(PlainMessages.callFailed("486 Busy Here").contains("busy"))
        assertTrue(PlainMessages.callFailed("603 Decline").contains("declined"))
    }

    @Test fun encryptionLabelNeverOverclaims() {
        assertTrue(PlainMessages.encryptionLabel(true, false).contains("Encrypted"))
        assertTrue(PlainMessages.encryptionLabel(false, true).contains("Not encrypted"))
        assertTrue(PlainMessages.encryptionLabel(null, false).contains("checking"))
    }

    @Test fun accountJsonRoundTripKeepsOnlyEncryptedPassword() {
        val config = SipAccountConfig(
            id = "a1", providerId = "bangla-call", providerName = "বাংলা কল Bangla Call",
            username = "09649123456", password = "secret-plain",
            domain = "sip.sarkercommunication.com", server = "sip.sarkercommunication.com",
            port = 5060, transport = "udp",
        )
        val json = AccountJson.encode(listOf(config to "ivbase64:cipherbase64"))
        assertFalse("plaintext password must never be stored", json.contains("secret-plain"))
        val decoded = AccountJson.decode(json)
        assertEquals(1, decoded.size)
        assertEquals("09649123456", decoded[0].username)
        assertEquals("ivbase64:cipherbase64", decoded[0].password)
        assertEquals("বাংলা কল Bangla Call · 09649123456", decoded[0].identityLabel)
        assertTrue(decoded[0].isCleartext)
        assertEquals(emptyList<SipAccountConfig>(), AccountJson.decode(""))
        assertEquals(emptyList<SipAccountConfig>(), AccountJson.decode("not json"))
    }
}
