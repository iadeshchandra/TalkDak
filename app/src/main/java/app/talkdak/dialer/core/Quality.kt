package app.talkdak.dialer.core

/** Call-quality modes. Auto adapts cap to network; provider codec support
 *  still decides what actually negotiates (docs/CALL-QUALITY.md). */
enum class QualityMode { AUTO, BEST, BALANCED, DATA_SAVER;
    companion object {
        fun fromStorage(v: String?): QualityMode =
            entries.firstOrNull { it.name.equals(v, true) } ?: AUTO
    }
}

enum class NetworkKind { WIFI, ETHERNET, CELL_5G, CELL_4G, CELL_3G, CELL_2G, OFFLINE, UNKNOWN }

data class QualityProfile(
    val opusCapKbps: Int, val bandwidthCapKbps: Int,
    val jitterMs: Int, val codecOrder: List<String>,
)

object Quality {
    fun profile(mode: QualityMode, net: NetworkKind): QualityProfile = when (mode) {
        QualityMode.BEST -> QualityProfile(64, 512, 60,
            listOf("opus", "g722", "g729", "pcmu", "pcma"))
        QualityMode.BALANCED -> QualityProfile(32, 128, 80,
            listOf("opus", "g722", "g729", "pcmu", "pcma"))
        QualityMode.DATA_SAVER -> QualityProfile(16, 64, 120,
            listOf("opus", "g729", "g722", "pcmu", "pcma"))
        QualityMode.AUTO -> when (net) {
            NetworkKind.WIFI, NetworkKind.ETHERNET, NetworkKind.CELL_5G ->
                profile(QualityMode.BEST, net)
            NetworkKind.CELL_4G, NetworkKind.UNKNOWN ->
                profile(QualityMode.BALANCED, net)
            NetworkKind.CELL_3G, NetworkKind.CELL_2G, NetworkKind.OFFLINE ->
                profile(QualityMode.DATA_SAVER, net)
        }
    }

    /** Opus fmtp: in-band FEC repairs lost packets, DTX saves silence data. */
    fun opusFmtp(capKbps: Int): String =
        "useinbandfec=1;usedtx=1;maxaveragebitrate=${capKbps * 1000}"

    fun isSlow(net: NetworkKind): Boolean =
        net == NetworkKind.CELL_3G || net == NetworkKind.CELL_2G ||
            net == NetworkKind.OFFLINE

    fun networkLabel(net: NetworkKind): String = when (net) {
        NetworkKind.WIFI -> "Wi-Fi"; NetworkKind.ETHERNET -> "Ethernet"
        NetworkKind.CELL_5G -> "5G"; NetworkKind.CELL_4G -> "4G"
        NetworkKind.CELL_3G -> "3G (slow)"; NetworkKind.CELL_2G -> "2G (very slow)"
        NetworkKind.OFFLINE -> "No internet"; NetworkKind.UNKNOWN -> "Mobile data"
    }

    enum class Rating { EXCELLENT, GOOD, WEAK, UNKNOWN }

    /** Plain rating from SDK stats. Loss % + jitter ms; no fake MOS. */
    fun rate(lossPercent: Float, jitterMs: Float): Rating = when {
        lossPercent < 0f || jitterMs < 0f -> Rating.UNKNOWN
        lossPercent <= 1f && jitterMs <= 30f -> Rating.EXCELLENT
        lossPercent <= 5f && jitterMs <= 80f -> Rating.GOOD
        else -> Rating.WEAK
    }

    fun ratingLabel(r: Rating): String = when (r) {
        Rating.EXCELLENT -> "Excellent / চমৎকার"
        Rating.GOOD -> "Good / ভালো"
        Rating.WEAK -> "Weak network / নেটওয়ার্ক দুর্বল"
        Rating.UNKNOWN -> "Measuring… / মাপা হচ্ছে…"
    }
}

data class CallQualityStats(
    val rating: Quality.Rating = Quality.Rating.UNKNOWN,
    val lossPercent: Float = -1f, val jitterMs: Float = -1f,
    val codec: String = "",
)
