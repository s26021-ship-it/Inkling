package com.project.inkling.ui.component

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageInputTest {
    @Test
    fun acceptsUpToFiveDigits() {
        listOf("", "9", "12345").forEach { assertTrue(it, isPageInput(it)) }
    }

    @Test
    fun rejectsLongerOrNonDigitText() {
        listOf("123456", "98쪽", "-1", "1.5", "٣").forEach { assertFalse(it, isPageInput(it)) }
    }
}
