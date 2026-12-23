package app.talkdak.dialer

import app.talkdak.dialer.preset.DialRules
import app.talkdak.dialer.preset.PresetParser
import app.talkdak.dialer.preset.Verification
import org.junit.Assert.*
import org.junit.Test

class PresetTest {
    private val bdJson = """
    {"schema":2,"country":"BD","country_name_en":"Bangladesh","country_name_local":"বাংলাদেশ",
     "providers":[
       {"id":"bangla-call","country":"BD","name_en":"Bangla Call","name_local":"বাংলা কল",
        "prefixes":["09649"],"sip_domain":null,"sip_server":null,"port":null,"transport":null,
        "verification":"candidate",
        "candidate":{"sip_server":"sip.sarkercommunication.com","port":5060,"transport":"udp"}},
       {"id":"alaap","country":"BD","name_en":"Alaap","name_local":"আলাপ",
        "prefixes":["09696","09697"],"verification":"listed"}]}
    """.trimIndent()

    @Test fun parsesPackAndTiers() {
        val pack = PresetParser.parseCountryPack(bdJson)
        assertEquals("BD", pack.code); assertEquals(2, pack.providers.size)
        val bc = pack.providers.first { it.id == "bangla-call" }
        assertEquals(Verification.CANDIDATE, bc.verification)
        assertFalse("candidate must never one-tap login", bc.canOneTapLogin)
        assertTrue(bc.isCleartext)
        assertEquals("sip.sarkercommunication.com", bc.candidateServer)
    }
    @Test fun prefixAutoDetect() {
        val pack = PresetParser.parseCountryPack(bdJson)
        assertEquals("bangla-call",
            PresetParser.detectByNumber("09649123456", listOf(pack))?.id)
        assertEquals("alaap",
            PresetParser.detectByNumber("09697123456", listOf(pack))?.id)
        assertNull(PresetParser.detectByNumber("01712345678", listOf(pack)))
    }
    @Test fun dialRules() {
        assertEquals("8801712345678", DialRules.normalise("01712-345 678"))
        assertEquals("8801712345678", DialRules.normalise("+8801712345678"))
        assertEquals("09649123456", DialRules.normalise("09649123456"))
        assertTrue(DialRules.isCallable("09649123456"))
        assertFalse(DialRules.isCallable("12"))
    }
}
