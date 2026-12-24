package app.talkdak.dialer

import app.talkdak.dialer.account.BackupCrypto
import app.talkdak.dialer.account.BackupData
import app.talkdak.dialer.account.BackupJson
import app.talkdak.dialer.core.CallRoute
import app.talkdak.dialer.core.EmergencyNumbers
import app.talkdak.dialer.core.ProvisioningParser
import app.talkdak.dialer.core.RouteMemory
import app.talkdak.dialer.core.SipAccountConfig
import org.junit.Assert.*
import org.junit.Test

class FinishBatchTest {
    @Test fun emergencyDetection() {
        listOf("999", "112", "911", "+880999", " 999 ").forEach {
            assertTrue(it, EmergencyNumbers.isEmergency(it))
        }
        listOf("09649123456", "01712345678", "12345", "").forEach {
            assertFalse(it, EmergencyNumbers.isEmergency(it))
        }
    }

    @Test fun routeMemoryRoundTripAndEmergencyOverride() {
        var map = RouteMemory.remember(emptyMap(), "01712-345678", CallRoute.Sip("acc1"))
        map = RouteMemory.remember(map, "+8801812345678", CallRoute.Sim2)
        assertEquals(CallRoute.Sip("acc1"), RouteMemory.recall(map, "8801712345678"))
        assertEquals(CallRoute.Sim2, RouteMemory.recall(map, "01812345678"))
        assertNull(RouteMemory.recall(map, "01900000000"))
        // Remembered SIP can never capture an emergency number.
        val poisoned = RouteMemory.remember(map, "999", CallRoute.Sip("acc1"))
        assertEquals(CallRoute.Sim1,
            RouteMemory.effective(poisoned, "999", CallRoute.Sip("acc1")))
        assertEquals(CallRoute.Sim1, CallRoute.decode("sim1"))
        assertNull(CallRoute.decode("sip:"))
        assertNull(CallRoute.decode("carrier-pigeon"))
    }

    @Test fun provisioningParseNeverCarriesPassword() {
        val prov = ProvisioningParser.parse(
            "talkdak://add?provider=bd/bangla-call&server=sip.example.com&port=5060" +
                "&transport=UDP&username=09649123456&password=should-not-matter" +
                "&recharge=https%3A%2F%2Fexample.com%2Fpay")!!
        assertEquals("bd/bangla-call", prov.providerRef)
        assertEquals("sip.example.com", prov.server)
        assertEquals(5060, prov.port)
        assertEquals("udp", prov.transport)
        assertEquals("https://example.com/pay", prov.rechargeUrl)
        assertNull(ProvisioningParser.parse("https://example.com/add"))
        assertNull(ProvisioningParser.parse("random text"))
        assertEquals("bd/alaap",
            ProvisioningParser.parse("talkdak://add?provider=bd/alaap")!!.providerRef)
        // Bad transport/port/recharge are dropped, not trusted.
        val bad = ProvisioningParser.parse(
            "talkdak://add?port=99999&transport=smoke-signal&recharge=javascript:alert(1)")!!
        assertNull(bad.port); assertNull(bad.transport); assertNull(bad.rechargeUrl)
    }

    @Test fun backupCryptoRoundTripAndWrongPassword() {
        val data = BackupData(
            accounts = listOf(SipAccountConfig(
                id = "a1", providerId = "bangla-call", providerName = "বাংলা কল",
                username = "09649123456", password = "s3cret!",
                domain = "sip.sarkercommunication.com",
                server = "sip.sarkercommunication.com", port = 5060,
                transport = "udp", rechargeUrl = "https://example.com/pay")),
            selectedId = "a1",
            routeMemory = mapOf("01712345678" to "sip:a1"),
            language = "bn", elderMode = true,
        )
        val envelope = BackupCrypto.encrypt(BackupJson.encode(data), "correct horse")
        assertFalse("ciphertext must not contain the password", envelope.contains("s3cret!"))
        assertFalse(envelope.contains("09649123456"))
        val restored = BackupJson.decode(BackupCrypto.decrypt(envelope, "correct horse")!!)!!
        assertEquals(data, restored)
        assertNull(BackupCrypto.decrypt(envelope, "wrong password"))
        assertNull(BackupCrypto.decrypt("garbage", "correct horse"))
        assertNull(BackupJson.decode("not json"))
    }
}
