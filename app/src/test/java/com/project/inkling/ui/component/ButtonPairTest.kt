package com.project.inkling.ui.component

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ButtonPairTest {
    @Test
    fun equalWidth_dependsOnTheLongerButton() {
        assertTrue(fits(ButtonPairStyle.EqualWidth, start = 40, end = 100))
        assertFalse(fits(ButtonPairStyle.EqualWidth, start = 40, end = 101))
        assertFalse(fits(ButtonPairStyle.EqualWidth, start = 101, end = 40))
    }

    @Test
    fun fillEnd_dependsOnTheSumOfBothButtons() {
        assertTrue(fits(ButtonPairStyle.FillEnd, start = 40, end = 160))
        assertFalse(fits(ButtonPairStyle.FillEnd, start = 41, end = 160))
    }

    private fun fits(style: ButtonPairStyle, start: Int, end: Int) = fitsSideBySide(
        style = style,
        startTextWidth = start,
        endTextWidth = end,
        gap = 8,
        totalWidth = 208,
    )
}
