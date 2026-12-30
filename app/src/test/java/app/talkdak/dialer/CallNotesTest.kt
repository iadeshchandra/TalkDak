package app.talkdak.dialer

import app.talkdak.dialer.core.CallNotes
import org.junit.Assert.*
import org.junit.Test

class CallNotesTest {
    @Test fun tagsCleanedAndCapped() {
        assertEquals(listOf("Family", "Work"), CallNotes.cleanTags(" Family, work ,Family,,"))
    }
    @Test fun toggleTag() {
        assertEquals(listOf("Work"), CallNotes.toggleTag(listOf("Family", "Work"), "family"))
        assertEquals(listOf("Family", "Work"), CallNotes.toggleTag(listOf("Family"), "Work"))
    }
    @Test fun callbackMath() {
        assertEquals(1_900_000L, CallNotes.callbackAt(1_000_000L, 15))
        assertTrue(CallNotes.isDue(100L, 100L)); assertFalse(CallNotes.isDue(0L, 100L))
    }
}
