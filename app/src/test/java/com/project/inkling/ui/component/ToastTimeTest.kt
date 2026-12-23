package com.project.inkling.ui.component

import org.junit.Assert.assertEquals
import org.junit.Test

class ToastTimeTest {
    @Test
    fun remaining_countsDownToDeadline() {
        val deadline = toastDeadlineMillis(nowMillis = 1_000, timeoutMillis = 5_000)

        assertEquals(3_000L, remainingToastMillis(deadline, nowMillis = 3_000))
    }

    @Test
    fun remaining_isZeroAfterDeadline() {
        assertEquals(0L, remainingToastMillis(6_000, nowMillis = 9_000))
    }

    @Test
    fun deadline_doesNotOverflowWhenTimeoutIsUnlimited() {
        assertEquals(Long.MAX_VALUE, toastDeadlineMillis(1_000, timeoutMillis = Long.MAX_VALUE))
    }
}
