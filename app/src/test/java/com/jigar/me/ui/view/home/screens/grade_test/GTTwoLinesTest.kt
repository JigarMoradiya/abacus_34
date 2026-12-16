package com.jigar.me.ui.view.home.screens.grade_test

import org.junit.Assert.assertEquals
import org.junit.Test

/** The certificate line and the start-page reminder split long texts in two at the space nearest the middle. */
class GTTwoLinesTest {
    @Test
    fun splitsAtTheSpaceNearestTheMiddle() {
        assertEquals(listOf("Solve it by yourself.", "No help from grown-ups."), GTCertificatePainter.twoLines("Solve it by yourself. No help from grown-ups."))
    }

    @Test
    fun textWithoutSpacesSplitsAtTheMiddleLetter() {
        assertEquals(listOf("自己独立完成，", "不要大人帮忙。"), GTCertificatePainter.twoLines("自己独立完成，不要大人帮忙。"))
    }

    @Test
    fun shortTextStaysOneLine() {
        assertEquals(listOf("A"), GTCertificatePainter.twoLines("A"))
    }
}
