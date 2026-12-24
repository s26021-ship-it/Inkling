package com.project.inkling.ui.capture

import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

class FakeCaptureSource(private val page: BookPage?) : CaptureSource {
    override val viewfinderLineWidths: List<Int> = listOf(100)

    var readCount = 0
        private set

    override suspend fun recognizedPage(): BookPage? {
        readCount++
        return page
    }
}

class LateCaptureSource(private val arrival: Deferred<BookPage?>) : CaptureSource {
    override val viewfinderLineWidths: List<Int> = emptyList()

    override suspend fun recognizedPage(): BookPage? = arrival.await()
}
