package io.github.murtazanasir.speakr

import io.github.murtazanasir.speakr.ui.look.OwnTexts
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnTextsTest {
    @Test
    fun anOlderTextOfTheEditorIsNoChangeFromOutside() {
        val texts = OwnTexts()
        listOf("a", "ab", "abc").forEach(texts::sent)
        assertTrue(texts.comesBack("ab"))
        assertTrue(texts.comesBack("abc"))
    }

    @Test
    fun aTextFromOutsideIsApplied() {
        val texts = OwnTexts()
        texts.sent("a")
        assertFalse(texts.comesBack("from the server"))
        assertTrue(texts.comesBack("a"))
        assertFalse("a later reset to the same text", texts.comesBack("a"))
    }
}
