package app.talkdak.dialer.core

/** User-selectable call screen themes. Saved on device, applies to
 *  incoming + in-call. Elder mode keeps the theme, stops the motion. */
enum class CallTheme {
    AURORA, EMERALD_PULSE, SUNSET_GLASS, MINIMAL_DARK;

    fun labelEn(): String = when (this) {
        AURORA -> "Aurora"
        EMERALD_PULSE -> "Emerald Pulse"
        SUNSET_GLASS -> "Sunset Glass"
        MINIMAL_DARK -> "Minimal Dark"
    }

    fun labelBn(): String = when (this) {
        AURORA -> "অরোরা"
        EMERALD_PULSE -> "এমারল্ড পালস"
        SUNSET_GLASS -> "সানসেট গ্লাস"
        MINIMAL_DARK -> "মিনিমাল ডার্ক"
    }

    /** Minimal Dark is still by design: calm + battery friendly. */
    val animated: Boolean get() = this != MINIMAL_DARK

    companion object {
        fun fromStorage(v: String?): CallTheme =
            entries.firstOrNull { it.name == v } ?: EMERALD_PULSE
    }
}
