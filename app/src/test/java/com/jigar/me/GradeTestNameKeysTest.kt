package com.jigar.me

import com.jigar.me.ui.view.home.screens.grade_test.GTName
import com.jigar.me.ui.view.home.screens.grade_test.GTNameKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The app's own small name keyboard (owner 2026-12-11): the same rules and examples as the iOS GradeTestTests. */
class GradeTestNameKeysTest {
    private fun typeAll(keys: List<GTNameKey>, start: String = ""): String = keys.fold(start) { t, k -> GTName.type(t, k) }
    private fun letters(s: String) = s.map { GTNameKey.Letter(it) }

    @Test fun firstLetterCapitalRestSmall() = assertEquals("Aarav", typeAll(letters("AARAV")))

    @Test fun capitalAfterSpace() = assertEquals("Aarav Mo", typeAll(listOf(GTNameKey.Space) + letters("MO"), "Aarav"))

    @Test fun noSpaceOrSymbolFirst() {
        assertEquals("", typeAll(listOf(GTNameKey.Space)))
        assertEquals("", typeAll(listOf(GTNameKey.Hyphen)))
        assertEquals("", typeAll(listOf(GTNameKey.Apostrophe)))
    }

    @Test fun noDoubleSpaceOrSymbol() {
        assertEquals("Aarav ", typeAll(listOf(GTNameKey.Space), "Aarav "))
        assertEquals("Anne-", typeAll(listOf(GTNameKey.Hyphen), "Anne-"))
        assertEquals("Anne ", typeAll(listOf(GTNameKey.Hyphen), "Anne "))
    }

    @Test fun capitalAfterHyphenAndApostrophe() {
        assertEquals("Anne-M", typeAll(listOf(GTNameKey.Hyphen, GTNameKey.Letter('M')), "Anne"))
        assertEquals("D'S", typeAll(listOf(GTNameKey.Apostrophe, GTNameKey.Letter('S')), "D"))
    }

    @Test fun twentyAtMost() =
        assertEquals("Abcdefghijklmnopqrst", typeAll(listOf(GTNameKey.Letter('U'), GTNameKey.Space), "Abcdefghijklmnopqrst"))

    @Test fun deleteTakesLastCharacter() {
        assertEquals("Aara", typeAll(listOf(GTNameKey.Delete), "Aarav"))
        assertEquals("", typeAll(listOf(GTNameKey.Delete)))
    }

    @Test fun globeTypesNothing() = assertEquals("Aarav", typeAll(listOf(GTNameKey.Globe), "Aarav"))

    @Test fun languagesNotWrittenInAToZStartOnThePhoneKeyboard() {
        listOf("ru", "ja", "th", "ar", "zh", "ko", "hi").forEach { assertTrue(it, GTName.startsOnPhoneKeyboard(it)) }
        listOf("en", "fr", "es", "pt", "tr", "de", "id", "vi").forEach { assertFalse(it, GTName.startsOnPhoneKeyboard(it)) }
    }
}
