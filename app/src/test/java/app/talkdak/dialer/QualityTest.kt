package app.talkdak.dialer

import app.talkdak.dialer.core.NetworkKind
import app.talkdak.dialer.core.Quality
import app.talkdak.dialer.core.QualityMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityTest {
    @Test fun autoAdaptsToNetwork() {
        assertEquals(64, Quality.profile(QualityMode.AUTO, NetworkKind.WIFI).opusCapKbps)
        assertEquals(32, Quality.profile(QualityMode.AUTO, NetworkKind.CELL_4G).opusCapKbps)
        assertEquals(16, Quality.profile(QualityMode.AUTO, NetworkKind.CELL_2G).opusCapKbps)
    }
    @Test fun opusFirstEveryMode() {
        QualityMode.entries.forEach {
            assertEquals("opus", Quality.profile(it, NetworkKind.CELL_3G).codecOrder.first())
        }
    }
    @Test fun fmtpHasFecDtxCap() {
        val f = Quality.opusFmtp(16)
        assertTrue(f.contains("useinbandfec=1"))
        assertTrue(f.contains("usedtx=1"))
        assertTrue(f.contains("maxaveragebitrate=16000"))
    }
    @Test fun ratingThresholds() {
        assertEquals(Quality.Rating.EXCELLENT, Quality.rate(0.5f, 20f))
        assertEquals(Quality.Rating.GOOD, Quality.rate(3f, 60f))
        assertEquals(Quality.Rating.WEAK, Quality.rate(12f, 150f))
        assertEquals(Quality.Rating.UNKNOWN, Quality.rate(-1f, -1f))
    }
    @Test fun slowDetectionAndStorage() {
        assertTrue(Quality.isSlow(NetworkKind.CELL_3G))
        assertEquals(QualityMode.DATA_SAVER, QualityMode.fromStorage("DATA_SAVER"))
        assertEquals(QualityMode.AUTO, QualityMode.fromStorage("junk"))
    }
}
