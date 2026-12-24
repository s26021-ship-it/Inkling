package com.project.inkling.ui.capture

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.ui.theme.InklingTheme
import java.io.File
import org.junit.Rule
import org.junit.Test

/** Figma와 비교할 다섯 상태와 긴 제목, 문장이 많은 상태를 시스템 바까지 포함해 PNG로 남긴다. */
class CaptureScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun capture(name: String, content: @Composable () -> Unit) {
        rule.runOnUiThread { rule.activity.enableAppEdgeToEdge() }
        rule.setContent { InklingTheme(content) }
        rule.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // 시트와 시스템 바가 그려지는 것은 Compose가 기다려 주지 않는다.
        SystemClock.sleep(SETTLE_MILLIS)
        val outputPath = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        val directory = outputPath?.let(::File) ?: instrumentation.targetContext.filesDir
        File(directory, "$name.png").outputStream().use { stream ->
            instrumentation.uiAutomation.takeScreenshot()
                .compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
    }

    @Composable
    private fun Capture(host: CaptureTestHost, isCameraAvailable: Boolean = true) {
        CaptureRoute(
            onClose = {},
            onPageRecognized = {},
            onChooseBook = {},
            onManualInput = {},
            onOpenSettings = {},
            isCameraAvailable = isCameraAvailable,
            viewModel = host.captureViewModel,
        )
    }

    @Composable
    private fun Underline(host: CaptureTestHost) {
        UnderlineRoute(
            onBack = {},
            onRetake = {},
            onSave = { _, _, _ -> },
            viewModel = host.underlineViewModel,
        )
    }

    @Test
    fun capture() {
        val host = CaptureTestHost(bookTitle = "어린 왕자")
        capture("7-434") { Capture(host) }
    }

    @Test
    fun noPermission() {
        val host = CaptureTestHost()
        capture("107-3704") { Capture(host, isCameraAvailable = false) }
    }

    @Test
    fun underline() {
        val host = CaptureTestHost()
        val text = SamplePage.text
        // 메인 스레드에서 만들어야 견본 페이지를 바로 읽어 누르기가 반영된다.
        rule.runOnUiThread {
            host.underlineViewModel.onTextTapped(0)
            host.underlineViewModel.onTextTapped(text.indexOf("네 장미"))
        }
        capture("7-554") { Underline(host) }
    }

    @Test
    fun underlineEmpty() {
        val host = CaptureTestHost()
        capture("93-3088") { Underline(host) }
    }

    @Test
    fun recognitionFailed() {
        // 배경은 견본 페이지가 있는 뷰파인더이고 글만 읽지 못한다.
        val host = CaptureTestHost(
            source = object : CaptureSource {
                override val viewfinderLineWidths = SampleViewfinderLineWidths

                override suspend fun recognizedPage(): BookPage? = null
            },
        )
        host.captureViewModel.onShutterClick()
        capture("8-1677") { Capture(host) }
    }

    @Test
    fun longTitle() {
        val host = CaptureTestHost(bookTitle = "아주 긴 제목의 책은 한 줄에서 말줄임해요")
        capture("x-long-title") { Capture(host) }
    }

    @Test
    fun manyQuotesAndLeaveDialog() {
        val host = CaptureTestHost()
        rule.runOnUiThread {
            sentenceRanges(SamplePage.text).forEach { span ->
                host.underlineViewModel.onSentenceToggled(span)
            }
            host.underlineViewModel.onExitRequested(UnderlineExit.BACK)
        }
        capture("x-leave-dialog") { Underline(host) }
    }

    private companion object {
        const val SETTLE_MILLIS = 1_500L
    }
}
