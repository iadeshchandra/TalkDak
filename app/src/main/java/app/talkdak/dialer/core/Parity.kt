package app.talkdak.dialer.core

/** Whole-app parity helpers — pure logic, unit-tested. Local only:
 *  favourites, speed dial, block list and DND never leave the phone. */

data class Favourite(val name: String, val number: String)

object Parity {
    fun digits(number: String): String = number.filter { it.isDigit() }

    /** Last-9-digits match so +880 / 0 prefixes compare equal. */
    fun sameNumber(a: String, b: String): Boolean {
        val da = digits(a); val db = digits(b)
        if (da.isEmpty() || db.isEmpty()) return false
        return da.takeLast(9) == db.takeLast(9)
    }

    fun isBlocked(number: String, blocked: List<String>): Boolean =
        blocked.any { sameNumber(it, number) }

    /** DND or block list silences SIP incoming; emergency callbacks are
     *  never blocked (999/112 etc. always ring). */
    fun shouldSilence(number: String, dnd: Boolean, blocked: List<String>): Boolean {
        if (EmergencyNumbers.isEmergency(number)) return false
        return dnd || isBlocked(number, blocked)
    }

    fun toggleFavourite(list: List<Favourite>, fav: Favourite): List<Favourite> =
        if (list.any { sameNumber(it.number, fav.number) })
            list.filterNot { sameNumber(it.number, fav.number) }
        else list + fav

    fun isFavourite(list: List<Favourite>, number: String): Boolean =
        list.any { sameNumber(it.number, number) }

    /** T9: 2=ABC … 9=WXYZ. Query digits match name letters or number. */
    fun t9Encode(name: String): String = name.uppercase().map { c ->
        when (c) {
            in "ABC" -> '2'; in "DEF" -> '3'; in "GHI" -> '4'; in "JKL" -> '5'
            in "MNO" -> '6'; in "PQRS" -> '7'; in "TUV" -> '8'; in "WXYZ" -> '9'
            else -> ' '
        }
    }.joinToString("")

    fun t9Matches(name: String, number: String, query: String): Boolean {
        val q = query.filter { it.isDigit() }
        if (q.isEmpty()) return name.contains(query, ignoreCase = true)
        return t9Encode(name).replace(" ", "").contains(q) ||
            digits(number).contains(q)
    }

    /** Speed dial: keys 2–9 (1 = voicemail convention, kept free). */
    fun speedDialNumber(map: Map<String, String>, key: String): String? =
        if (key in listOf("2","3","4","5","6","7","8","9")) map[key] else null

    enum class LogFilter { ALL, MISSED, INCOMING, OUTGOING }

    fun logMatches(status: String, incoming: Boolean, filter: LogFilter): Boolean =
        when (filter) {
            LogFilter.ALL -> true
            LogFilter.MISSED -> status == "missed" || status == "failed" || status == "blocked"
            LogFilter.INCOMING -> incoming
            LogFilter.OUTGOING -> !incoming
        }
}
