package app.talkdak.dialer

import app.talkdak.dialer.core.CallTheme
import org.junit.Assert.*
import org.junit.Test

class CallThemeTest {
    @Test fun storageRoundtripAndFallback() {
        CallTheme.entries.forEach {
            assertEquals(it, CallTheme.fromStorage(it.name))
        }
        assertEquals(CallTheme.EMERALD_PULSE, CallTheme.fromStorage(null))
        assertEquals(CallTheme.EMERALD_PULSE, CallTheme.fromStorage("junk"))
    }
    @Test fun minimalIsStillOthersAnimated() {
        assertFalse(CallTheme.MINIMAL_DARK.animated)
        assertTrue(CallTheme.AURORA.animated)
        assertTrue(CallTheme.EMERALD_PULSE.animated)
        assertTrue(CallTheme.SUNSET_GLASS.animated)
    }
}
