package app.talkdak.dialer

import app.talkdak.dialer.core.AccentTheme
import app.talkdak.dialer.core.AvatarStyle
import app.talkdak.dialer.core.DialpadStyle
import app.talkdak.dialer.core.HomeTabOrder
import org.junit.Assert.*
import org.junit.Test

class CustomizationTest {
    @Test fun storageRoundtripAndFallback() {
        AccentTheme.entries.forEach { assertEquals(it, AccentTheme.fromStorage(it.name)) }
        DialpadStyle.entries.forEach { assertEquals(it, DialpadStyle.fromStorage(it.name)) }
        AvatarStyle.entries.forEach { assertEquals(it, AvatarStyle.fromStorage(it.name)) }
        HomeTabOrder.entries.forEach { assertEquals(it, HomeTabOrder.fromStorage(it.name)) }
        assertEquals(AccentTheme.EMERALD, AccentTheme.fromStorage(null))
        assertEquals(AccentTheme.EMERALD, AccentTheme.fromStorage("junk"))
        assertEquals(DialpadStyle.CLASSIC, DialpadStyle.fromStorage("junk"))
        assertEquals(AvatarStyle.CLASSIC, AvatarStyle.fromStorage(null))
        assertEquals(HomeTabOrder.CLASSIC, HomeTabOrder.fromStorage(""))
    }
    @Test fun everyTabOrderHasAllFiveTabsOnce() {
        HomeTabOrder.entries.forEach { assertTrue(it.name, HomeTabOrder.isValid(it.tabs)) }
        assertFalse(HomeTabOrder.isValid(listOf("DIALPAD")))
        assertFalse(HomeTabOrder.isValid(
            listOf("DIALPAD", "DIALPAD", "CALLLOG", "ACCOUNTS", "SETTINGS")))
        assertFalse(HomeTabOrder.isValid(
            listOf("DIALPAD", "CONTACTS", "CALLLOG", "ACCOUNTS", "JUNK")))
    }
    @Test fun accentsDistinctAndLabelled() {
        assertEquals(5, AccentTheme.entries.size)
        assertEquals(5, AccentTheme.entries.map { it.darkArgb }.toSet().size)
        assertEquals(5, AccentTheme.entries.map { it.lightArgb }.toSet().size)
        AccentTheme.entries.forEach {
            assertTrue(it.labelEn().isNotBlank()); assertTrue(it.labelBn().isNotBlank())
        }
    }
}
