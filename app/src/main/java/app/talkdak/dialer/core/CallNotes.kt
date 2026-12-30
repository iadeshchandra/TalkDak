package app.talkdak.dialer.core

/** Call notes/tags + callback reminders: local only, no server, no custody.
 *  Competitor gap (business dialers charge for disposition/tags/callback
 *  scheduling): TalkDak gives it free, on-device. */
object CallNotes {
    val SUGGESTED_TAGS = listOf("Family", "Work", "Important", "Follow up", "Payment")
    /** Suggested tags always use canonical casing ("work" -> "Work",
     *  "follow up" -> "Follow up"); custom tags keep the user's casing. */
    fun canonicalTag(tag: String): String =
        SUGGESTED_TAGS.firstOrNull { it.equals(tag.trim(), true) } ?: tag.trim()
    fun cleanTags(raw: String): List<String> =
        raw.split(",").map { canonicalTag(it) }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }.take(6)
    fun toggleTag(tags: List<String>, tag: String): List<String> =
        if (tags.any { it.equals(tag, true) }) tags.filterNot { it.equals(tag, true) }
        else (tags + canonicalTag(tag)).take(6)
    /** Reminder choices in minutes; tomorrow 9am handled by caller date math. */
    val REMINDER_MINUTES = listOf(15, 60, 180)
    fun callbackAt(nowMs: Long, minutes: Int): Long = nowMs + minutes * 60_000L
    fun isDue(callbackAtMs: Long, nowMs: Long): Boolean =
        callbackAtMs > 0 && callbackAtMs <= nowMs
}
