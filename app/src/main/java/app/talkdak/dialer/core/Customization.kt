package app.talkdak.dialer.core

/** Attractive + customizable, all on-device, no account, no server.
 *  Every choice persists locally and falls back safely on junk storage. */

/** App accent. ARGB values; dark = bright on navy, light = deep on paper. */
enum class AccentTheme(val darkArgb: Long, val lightArgb: Long) {
    EMERALD(0xFF34D399, 0xFF059669),
    OCEAN(0xFF38BDF8, 0xFF0369A1),
    VIOLET(0xFFA78BFA, 0xFF6D28D9),
    SUNSET(0xFFFB923C, 0xFFC2410C),
    ROSE(0xFFFB7185, 0xFFBE123C);

    fun labelEn(): String = when (this) {
        EMERALD -> "Emerald"; OCEAN -> "Ocean"; VIOLET -> "Violet"
        SUNSET -> "Sunset"; ROSE -> "Rose"
    }
    fun labelBn(): String = when (this) {
        EMERALD -> "এমারল্ড"; OCEAN -> "সাগর"; VIOLET -> "বেগুনি"
        SUNSET -> "সূর্যাস্ত"; ROSE -> "গোলাপি"
    }
    companion object {
        fun fromStorage(v: String?): AccentTheme =
            entries.firstOrNull { it.name == v } ?: EMERALD
    }
}

enum class DialpadStyle {
    CLASSIC, ROUND, GLASS;
    fun labelEn(): String = when (this) {
        CLASSIC -> "Classic"; ROUND -> "Round"; GLASS -> "Glass"
    }
    fun labelBn(): String = when (this) {
        CLASSIC -> "ক্লাসিক"; ROUND -> "গোল"; GLASS -> "কাচ"
    }
    companion object {
        fun fromStorage(v: String?): DialpadStyle =
            entries.firstOrNull { it.name == v } ?: CLASSIC
    }
}

enum class AvatarStyle {
    CLASSIC, GRADIENT, RING, SQUARE;
    fun labelEn(): String = when (this) {
        CLASSIC -> "Classic"; GRADIENT -> "Gradient"
        RING -> "Ring"; SQUARE -> "Square"
    }
    fun labelBn(): String = when (this) {
        CLASSIC -> "ক্লাসিক"; GRADIENT -> "গ্রেডিয়েন্ট"
        RING -> "রিং"; SQUARE -> "চারকোণা"
    }
    companion object {
        fun fromStorage(v: String?): AvatarStyle =
            entries.firstOrNull { it.name == v } ?: CLASSIC
    }
}

/** Home tab order presets. Every preset lists all five tabs exactly once,
 *  so no tab can ever be hidden or duplicated by a bad stored value. */
enum class HomeTabOrder(val tabs: List<String>) {
    CLASSIC(listOf("DIALPAD", "CONTACTS", "CALLLOG", "ACCOUNTS", "SETTINGS")),
    CALLS_FIRST(listOf("CALLLOG", "DIALPAD", "CONTACTS", "ACCOUNTS", "SETTINGS")),
    PEOPLE_FIRST(listOf("CONTACTS", "DIALPAD", "CALLLOG", "ACCOUNTS", "SETTINGS")),
    ACCOUNTS_FIRST(listOf("ACCOUNTS", "DIALPAD", "CALLLOG", "CONTACTS", "SETTINGS"));

    fun labelEn(): String = when (this) {
        CLASSIC -> "Classic"; CALLS_FIRST -> "Calls first"
        PEOPLE_FIRST -> "People first"; ACCOUNTS_FIRST -> "Accounts first"
    }
    fun labelBn(): String = when (this) {
        CLASSIC -> "ক্লাসিক"; CALLS_FIRST -> "কল আগে"
        PEOPLE_FIRST -> "মানুষ আগে"; ACCOUNTS_FIRST -> "অ্যাকাউন্ট আগে"
    }
    companion object {
        fun fromStorage(v: String?): HomeTabOrder =
            entries.firstOrNull { it.name == v } ?: CLASSIC
        /** Invariant guard used by tests: 5 unique known tabs. */
        fun isValid(tabs: List<String>): Boolean =
            tabs.size == 5 && tabs.toSet().size == 5 &&
                tabs.all { it in CLASSIC.tabs }
    }
}
