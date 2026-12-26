package com.project.inkling.ui.quote

import android.graphics.Color
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.ui.quote.detail.QuoteDetailSample
import com.project.inkling.ui.quote.detail.QuoteDetailSamples
import com.project.inkling.ui.quote.edit.QuoteEditContent
import com.project.inkling.ui.quote.edit.QuoteEditSamples
import com.project.inkling.ui.quote.edit.QuoteEditScreen
import com.project.inkling.ui.quote.list.QuoteListDeletedSample
import com.project.inkling.ui.quote.list.QuoteListSample
import com.project.inkling.ui.quote.list.QuoteListSamples
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Figma 비교 캡처용이다. `captureScreen=<화면 ID>`를 줄 때만 그 화면을 띄운 채 기다려
 * `adb screencap`으로 찍게 한다. `captureScroll=end`는 맨 아래까지 내린 모습이고,
 * `captureFocus=thought|quote`는 생각이나 문장 칸에 키보드를 띄운 모습이다.
 *
 * 테스트 시계와 테스트용 입력기를 쓰는 Compose 규칙 대신 Activity를 바로 띄워 실제 키보드가 올라온다.
 */
class QuoteScreenCaptureTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun showScreenForCapture() {
        val arguments = InstrumentationRegistry.getArguments()
        val screenId = arguments.getString("captureScreen")
        assumeTrue(screenId != null)
        val screen: @Composable () -> Unit = when (screenId) {
            "8-1153" -> ({ QuoteListSample(QuoteListSamples.list) })
            "66-2697" -> ({ QuoteListDeletedSample() })
            "8-1010" -> ({ QuoteDetailSample(QuoteDetailSamples.withThought) })
            "107-3485" -> ({ QuoteDetailSample(QuoteDetailSamples.withoutThought) })
            "107-3403" -> ({ EditableEditSample() })
            "8-1881" -> ({ QuoteDetailSample(QuoteDetailSamples.more) })
            else -> error("모르는 화면 ID: $screenId")
        }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val lightBars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                activity.enableEdgeToEdge(
                    statusBarStyle = lightBars,
                    navigationBarStyle = lightBars,
                )
                activity.actionBar?.hide()
                activity.window.setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
                )
                activity.setContent(content = screen)
            }
            settle()
            if (arguments.getString("captureScroll") == "end") scrollToEnd()
            when (arguments.getString("captureFocus")) {
                null -> Unit
                "thought" -> tap { it.isEditable && (screenId != "107-3403" || it.has("나를")) }
                "quote" -> tap { it.has("새는 알에서") }
                else -> error("captureFocus는 thought나 quote다.")
            }
            settle()
            SystemClock.sleep(CAPTURE_WAIT_MILLIS)
        }
    }

    // 문장을 눌러 고치기로 바뀌는 것까지 보이게 상태를 갖는다.
    @Composable
    private fun EditableEditSample() {
        var uiState by remember { mutableStateOf(QuoteEditSamples.edit) }
        InklingTheme {
            QuoteEditScreen(
                uiState = uiState,
                onBack = {},
                onEditQuoteRequest = {
                    val content = uiState.content as QuoteEditContent.Content
                    uiState = uiState.copy(content = content.copy(isEditingQuote = true))
                },
                onChooseBook = {},
                onSave = {},
                onKeepEditing = {},
                onLeave = {},
            )
        }
    }

    private fun settle() {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(SETTLE_MILLIS)
    }

    private fun scrollToEnd() {
        val display = instrumentation.targetContext.resources.displayMetrics
        val x = display.widthPixels / 2
        val from = display.heightPixels * 7 / 10
        val to = display.heightPixels * 2 / 10
        repeat(SCROLL_SWIPES) {
            shell("input swipe $x $from $x $to 100")
            settle()
        }
    }

    private fun tap(matches: (AccessibilityNodeInfo) -> Boolean) {
        val bounds = Rect().also(waitForNode(matches)::getBoundsInScreen)
        shell("input tap ${bounds.centerX()} ${bounds.centerY()}")
    }

    // 접근성 트리는 화면이 그려진 뒤에도 잠시 비어 있을 수 있다.
    private fun waitForNode(matches: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo {
        val deadline = SystemClock.uptimeMillis() + NODE_TIMEOUT_MILLIS
        while (SystemClock.uptimeMillis() < deadline) {
            instrumentation.uiAutomation.rootInActiveWindow?.find(matches)?.let { return it }
            SystemClock.sleep(NODE_POLL_MILLIS)
        }
        error("누를 칸을 찾지 못했다.")
    }

    private fun AccessibilityNodeInfo.has(part: String): Boolean =
        text?.contains(part) == true

    private fun AccessibilityNodeInfo.find(
        matches: (AccessibilityNodeInfo) -> Boolean,
    ): AccessibilityNodeInfo? {
        if (matches(this)) return this
        return (0 until childCount).firstNotNullOfOrNull { getChild(it)?.find(matches) }
    }

    // 명령이 끝날 때까지 출력을 읽어 기다린다.
    private fun shell(command: String) {
        val output = instrumentation.uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    private companion object {
        const val SETTLE_MILLIS = 1_000L
        const val NODE_TIMEOUT_MILLIS = 5_000L
        const val NODE_POLL_MILLIS = 100L
        const val SCROLL_SWIPES = 4
        const val CAPTURE_WAIT_MILLIS = 20_000L
    }
}
