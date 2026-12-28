package app.talkdak.dialer

import android.telecom.Call
import app.talkdak.dialer.core.CallPhase
import app.talkdak.dialer.core.ProvisioningParser
import app.talkdak.dialer.core.RecordingPolicy
import app.talkdak.dialer.telecom.SimCallLogic
import org.junit.Assert.*
import org.junit.Test

class V1FinishTest {
    @Test fun recordingNeedsSettingConsentAndConnected() {
        assertFalse(RecordingPolicy.canStart(false, true, CallPhase.CONNECTED, false))
        assertFalse(RecordingPolicy.canStart(true, false, CallPhase.CONNECTED, false))
        assertFalse(RecordingPolicy.canStart(true, true, CallPhase.RINGING, false))
        assertFalse(RecordingPolicy.canStart(true, true, CallPhase.CONNECTED, true))
        assertTrue(RecordingPolicy.canStart(true, true, CallPhase.CONNECTED, false))
    }
    @Test fun recordingFileNameSanitised() {
        assertEquals("talkdak-123-8809649123456.wav",
            RecordingPolicy.fileName(123, "+880 9649-123456"))
        assertEquals("talkdak-1-unknown.wav", RecordingPolicy.fileName(1, ""))
    }
    @Test fun qrCodeNeverCarriesPassword() {
        val p = ProvisioningParser.parse(
            "talkdak://add?provider=bd/bangla-call&username=09649&password=secret")
        assertNotNull(p)
        assertEquals("09649", p!!.username)
        // Provisioning has no password field at all — secret is dropped.
        assertFalse(p.toString().contains("secret"))
        assertNull(ProvisioningParser.parse("https://example.com/qr"))
        assertNull(ProvisioningParser.parse("WIFI:S:home;P:secret;;"))
    }
    @Test fun simPhaseMapping() {
        assertEquals(SimCallLogic.Phase.RINGING, SimCallLogic.phase(Call.STATE_RINGING))
        assertEquals(SimCallLogic.Phase.ACTIVE, SimCallLogic.phase(Call.STATE_ACTIVE))
        assertEquals(SimCallLogic.Phase.HOLDING, SimCallLogic.phase(Call.STATE_HOLDING))
        assertEquals(SimCallLogic.Phase.DISCONNECTED, SimCallLogic.phase(Call.STATE_DISCONNECTED))
        assertTrue(SimCallLogic.canAnswer(Call.STATE_RINGING))
        assertFalse(SimCallLogic.canAnswer(Call.STATE_ACTIVE))
        assertTrue(SimCallLogic.isIncoming(Call.STATE_RINGING, Call.Details.DIRECTION_UNKNOWN))
    }
}
