package com.project.inkling.ui.capture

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

class FakePageImage : PageImage {
    var isReleased = false
        private set

    override fun release() {
        isReleased = true
    }
}

class FakePageRecognizer(private val result: suspend () -> BookPage?) : PageRecognizer {
    constructor(page: BookPage?) : this({ page })

    var readCount = 0
        private set

    override suspend fun recognize(image: PageImage): BookPage? {
        readCount++
        return result()
    }
}
