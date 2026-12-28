package com.project.inkling.data.cover

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverSizeTest {
    @Test
    fun largestKnownLibraryCover_isAllowed_butTooManyPixelsAreNot() {
        assertTrue(isCoverSizeAllowed(width = 4879, height = 7016))
        assertFalse(isCoverSizeAllowed(width = 10_000, height = 5_001))
        assertFalse(isCoverSizeAllowed(width = 1, height = 1))
    }
}
