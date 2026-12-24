package com.project.inkling.ui.component

import org.junit.Assert.assertEquals
import org.junit.Test

class RatingTest {
    @Test
    fun leftHalfOfEachStarIsHalfPoint() {
        val starStarts = listOf(0f, 50f, 100f, 150f, 200f)

        assertEquals(listOf(1, 3, 5, 7, 9), starStarts.map { ratingAt(it + 5f) })
        assertEquals(listOf(2, 4, 6, 8, 10), starStarts.map { ratingAt(it + 35f) })
    }

    @Test
    fun outsideOfStarsIsClamped() {
        assertEquals(0, ratingAt(-1f))
        assertEquals(10, ratingAt(500f))
    }

    @Test
    fun gapBelongsToTheStarBeforeIt() {
        assertEquals(2, ratingAt(45f))
    }

    @Test
    fun textAlwaysHasOneDecimal() {
        assertEquals(listOf("0.0", "0.5", "4.5", "5.0"), listOf(0, 1, 9, 10).map(::ratingText))
    }

    private fun ratingAt(x: Float): Int = ratingAt(x, totalWidth = 240f, gap = 10f)
}
