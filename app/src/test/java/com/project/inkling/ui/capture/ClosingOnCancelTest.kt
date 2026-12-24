package com.project.inkling.ui.capture

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ClosingOnCancelTest {
    private class Resource : AutoCloseable {
        var closeCount = 0

        override fun close() {
            closeCount++
        }
    }

    private val resource = Resource()
    private lateinit var deliver: (Resource) -> Unit
    private var received: Resource? = null

    private suspend fun await() {
        received = awaitClosingOnCancel { onSuccess, _ -> deliver = onSuccess }
    }

    @Test
    fun delivered_isHandedOverOpen() = runTest {
        launch { await() }
        runCurrent()

        deliver(resource)
        runCurrent()

        assertEquals(resource, received)
        assertEquals(0, resource.closeCount)
    }

    @Test
    fun deliveredAfterCancel_isClosed() = runTest {
        val job = launch { await() }
        runCurrent()
        job.cancel()

        deliver(resource)
        runCurrent()

        assertEquals(1, resource.closeCount)
    }

    @Test
    fun cancelledBetweenDeliveryAndResume_isClosed() = runTest {
        val job = launch(StandardTestDispatcher(testScheduler)) { await() }
        runCurrent()
        deliver(resource)

        job.cancel()
        runCurrent()

        assertEquals(null, received)
        assertEquals(1, resource.closeCount)
    }
}
