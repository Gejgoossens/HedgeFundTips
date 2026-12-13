package app.hedgefundtips.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinksTest {
    @Test
    fun onlyHttpAndHttpsLinksAreOpened() {
        assertTrue(isWebLink("https://finance.example.com/news/abc"))
        assertTrue(isWebLink("HTTP://example.com"))
        assertTrue(isWebLink(" https://example.com/a "))
        assertFalse(isWebLink("intent://scan/#Intent;scheme=zxing;end"))
        assertFalse(isWebLink("javascript:alert(1)"))
        assertFalse(isWebLink("file:///sdcard/x"))
        assertFalse(isWebLink("/relative/path"))
        assertFalse(isWebLink(""))
        assertFalse(isWebLink("https://exa mple.com"))
    }
}
