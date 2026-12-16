package com.jigar.me.ui.view.home.screens.grade_test

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Test

/** The ⓘ popup marks its key words with **…** in every language: they are shown bold and coloured, the markers never. */
class GTHighlightTest {
    private val style = SpanStyle(color = Color.Blue, fontWeight = FontWeight.ExtraBold)

    @Test fun markedWordsGetTheStyleAndLoseTheMarkers() {
        val t = gtHighlight("The child must **solve the test alone**. Grown-ups may help.", style)
        assertEquals("The child must solve the test alone. Grown-ups may help.", t.text)
        assertEquals(1, t.spanStyles.size)
        val span = t.spanStyles[0]
        assertEquals("solve the test alone", t.text.substring(span.start, span.end))
        assertEquals(style, span.item)
    }

    @Test fun textWithoutMarkersStaysPlain() {
        val t = gtHighlight("Plain line.", style)
        assertEquals("Plain line.", t.text)
        assertEquals(0, t.spanStyles.size)
    }

    @Test fun twoMarkedPartsBothGetTheStyle() {
        val t = gtHighlight("**A** and **B**", style)
        assertEquals("A and B", t.text)
        assertEquals(listOf("A", "B"), t.spanStyles.map { t.text.substring(it.start, it.end) })
    }

    @Test fun aMarkerWithoutItsPartnerIsDroppedAndNothingIsStyled() {
        val t = gtHighlight("Broken **line", style)
        assertEquals("Broken line", t.text)
        assertEquals(0, t.spanStyles.size)
    }
}
