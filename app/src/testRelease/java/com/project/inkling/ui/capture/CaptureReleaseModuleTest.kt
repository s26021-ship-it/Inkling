package com.project.inkling.ui.capture

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.koin.dsl.koinApplication

class CaptureReleaseModuleTest {
    @Test
    fun releaseBuild_recognizesNothingAndShowsNoSample() = runTest {
        val koinApplication = koinApplication { modules(captureModule) }
        val source = koinApplication.koin.get<CaptureSource>()

        assertNull(source.recognizedPage())
        assertEquals(emptyList<Int>(), source.viewfinderLineWidths)
        koinApplication.close()
    }
}
