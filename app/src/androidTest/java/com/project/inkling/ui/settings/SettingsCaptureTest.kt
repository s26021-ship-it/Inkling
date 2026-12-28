package com.project.inkling.ui.settings

import android.app.UiAutomation
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingTheme
import java.time.LocalTime
import org.junit.AfterClass
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test

/**
 * Figma와 나란히 비교할 화면을 시스템 바까지 찍는다. 평소 계측 테스트에서는 건너뛴다.
 *
 * `-e capture true -e prefix <이름>`으로 실행하면 [CAPTURE_DIRECTORY]에 PNG를 남긴다.
 * 찍는 동안 방향은 세로로 고정하고 끝나면 푼다. `-e landscape true`면 이 Activity만 가로로 요청한다.
 */
class SettingsCaptureTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val arguments = InstrumentationRegistry.getArguments()

    @Before
    fun requireCaptureRun() {
        assumeTrue(arguments.getString("capture") == "true")
    }

    @Test
    fun capture8_1461() = capture("8-1461", SampleSettingsContent, scrollsToEnd = true)

    @Test
    fun capture66_3038() = capture(
        "66-3038",
        SampleSettingsContent.copy(isNotificationPermitted = false),
        scrollsToEnd = true,
    )

    @Test
    fun capture12_2050() = capture(
        "12-2050",
        SampleSettingsContent.copy(deleteDialog = DeleteRecordsDialog(quoteCount = 48)),
    )

    @Test
    fun captureTimeSheet() = capture(
        "time-sheet",
        SampleSettingsContent.copy(timePickerTime = LocalTime.of(8, 0)),
    )

    @Test
    fun captureToast() = capture(
        "toast",
        SampleSettingsContent.copy(
            toast = SettingsToast(id = 1, SettingsMessage(R.string.settings_preparing)),
        ),
    )

    private fun capture(name: String, uiState: SettingsUiState, scrollsToEnd: Boolean = false) {
        if (arguments.getString("landscape") == "true") requestLandscape()
        rule.runOnUiThread {
            val systemBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            rule.activity.enableEdgeToEdge(systemBarStyle, systemBarStyle)
        }
        rule.setContent {
            InklingTheme { SettingsScreen(uiState, SettingsActions()) }
        }
        val prefix = arguments.getString("prefix") ?: "base"
        takeScreenshot("${prefix}_$name")
        if (scrollsToEnd) {
            // 아래 시스템 영역에 가려지지 않는지 보려고 끝까지 민다.
            repeat(SWIPES_TO_END) { rule.onRoot().performTouchInput { swipeUp() } }
            takeScreenshot("${prefix}_${name}_end")
        }
    }

    private fun requestLandscape() {
        rule.runOnUiThread {
            rule.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        rule.waitUntil(ROTATION_TIMEOUT_MILLIS) {
            rule.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        }
    }

    private fun takeScreenshot(name: String) {
        rule.waitForIdle()
        // 창이 열리는 동작과 시스템 바가 화면에 반영될 때까지 기다린다.
        Thread.sleep(SETTLE_MILLIS)
        shell("mkdir -p $CAPTURE_DIRECTORY")
        shell("screencap -p $CAPTURE_DIRECTORY/$name.png")
    }

    // 출력을 끝까지 읽어야 명령이 끝난 것이다.
    private fun shell(command: String) {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    companion object {
        // 화면이 열리기 전에 방향을 고정해야 찍는 도중에 돌아가지 않는다.
        @BeforeClass
        @JvmStatic
        fun freezeRotation() {
            if (InstrumentationRegistry.getArguments().getString("capture") != "true") return
            setRotation(UiAutomation.ROTATION_FREEZE_0)
        }

        @AfterClass
        @JvmStatic
        fun releaseRotation() {
            if (InstrumentationRegistry.getArguments().getString("capture") != "true") return
            setRotation(UiAutomation.ROTATION_FREEZE_0)
            setRotation(UiAutomation.ROTATION_UNFREEZE)
        }

        private fun setRotation(rotation: Int) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.setRotation(rotation)
        }

        private const val CAPTURE_DIRECTORY = "/data/local/tmp/inkling25"
        private const val ROTATION_TIMEOUT_MILLIS = 5_000L
        private const val SWIPES_TO_END = 4
        private const val SETTLE_MILLIS = 1_000L
    }
}
