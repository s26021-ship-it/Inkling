package com.project.inkling.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.component.SizedContent
import com.project.inkling.ui.component.showsWholeText
import com.project.inkling.ui.component.textLayout
import com.project.inkling.ui.theme.InklingTheme
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<String>()
    private val actions = SettingsActions(
        onBackClick = { events += "back" },
        onNotificationToggle = { events += "toggle $it" },
        onOpenNotificationSettings = { events += "openSettings" },
        onNotificationTimeClick = { events += "time" },
        onPickerTimeChange = { events += "pick $it" },
        onPickerTimeConfirm = { events += "confirmTime" },
        onTermsClick = { events += "terms" },
        onPrivacyPolicyClick = { events += "privacy" },
        onCreateBackup = { events += "createBackup" },
        onImportBackup = { events += "importBackup" },
        onDeleteRecordsClick = { events += "delete $it" },
        onDeleteRecordsConfirm = { events += "confirmDelete" },
        onDeleteRecordsDismiss = { events += "dismissDelete" },
    )

    private fun setScreen(uiState: SettingsUiState) = rule.setContent {
        InklingTheme { SettingsScreen(uiState, actions) }
    }

    @Test
    fun loading_showsOnlyTopBar() {
        setScreen(SettingsUiState.Loading)

        rule.onNodeWithText("내 정보").assertIsDisplayed()
        rule.onNodeWithText("기록 관리").assertDoesNotExist()
    }

    @Test
    fun content_showsRowsWithoutProfileAndLogout() {
        setScreen(SampleSettingsContent)

        listOf(
            "12권", "48개", "14개", "올해 읽은 책", "모은 문장", "이번 달 문장",
            "알림", "오전 8:00", "앱 정보", "1.0.0 (견본)", "기록 관리",
        ).forEach { rule.onNodeWithText(it).assertExists() }
        rule.onNodeWithText("오늘의 문장 알림").assertIsOn()
        rule.onNodeWithText("로그아웃").assertDoesNotExist()
        rule.onNodeWithText("계정").assertDoesNotExist()
        rule.onNodeWithText("기기 설정에서 알림이 꺼져 있어요").assertDoesNotExist()
    }

    @Test
    fun content_rowsReportCallbacks() {
        setScreen(SampleSettingsContent)

        rule.onNodeWithContentDescription("뒤로").performClick()
        rule.onNodeWithText("오늘의 문장 알림").performClick()
        listOf("알림 시간", "이용약관", "개인정보 처리방침", "백업 파일 만들기", "백업 파일 가져오기", "모든 기록 지우기")
            .forEach { rule.onNodeWithText(it).performScrollTo().performClick() }

        assertEquals(
            listOf(
                "back", "toggle false", "time", "terms", "privacy",
                "createBackup", "importBackup", "delete 48",
            ),
            events,
        )
    }

    @Test
    fun permissionOff_hidesTimeRowAndOpensDeviceSettings() {
        setScreen(SampleSettingsContent.copy(isNotificationPermitted = false))

        rule.onNodeWithText("알림 시간").assertDoesNotExist()
        rule.onNodeWithText("오늘의 문장 알림").assertIsOff().performClick()
        rule.onNodeWithText("설정 열기").performClick()

        assertEquals(listOf("openSettings", "openSettings"), events)
    }

    @Test
    fun touchTargets_areAtLeast48dp() {
        setScreen(SampleSettingsContent)

        rule.onNodeWithContentDescription("뒤로").assertTouchHeight()
        listOf("오늘의 문장 알림", "알림 시간", "이용약관", "모든 기록 지우기")
            .forEach { rule.onNodeWithText(it).performScrollTo().assertTouchHeight() }
    }

    @Test
    fun permissionNotice_isVisually44dpWith48dpTouchTarget() {
        setScreen(SampleSettingsContent.copy(isNotificationPermitted = false))
        val notice = rule.onNodeWithText("설정 열기")

        notice.assertTouchHeight()
        val visibleHeight = notice.fetchSemanticsNode().size.height / rule.density.density
        assertEquals(44f, visibleHeight, 1f)
    }

    @Test
    fun deleteDialog_showsCountAndReportsButtons() {
        setScreen(SampleSettingsContent.copy(deleteDialog = DeleteRecordsDialog(quoteCount = 48)))

        rule.onNodeWithText("모든 기록을 지울까요?").assertIsDisplayed()
        rule.onNodeWithText("모은 문장 48개와 책 기록이 모두 삭제돼요.\n되돌릴 수 없어요.").assertExists()
        rule.onNodeWithText("취소").performClick()
        rule.onNodeWithText("삭제하기").performClick()

        assertEquals(listOf("dismissDelete", "confirmDelete"), events)
    }

    @Test
    fun deleteDialog_disablesButtonsWhileClearing() {
        setScreen(
            SampleSettingsContent.copy(
                deleteDialog = DeleteRecordsDialog(quoteCount = 48, isClearing = true),
            ),
        )

        rule.onNodeWithText("취소").assertIsNotEnabled()
        rule.onNodeWithText("삭제하기").assertIsNotEnabled()
    }

    @Test
    fun timeSheet_stepsAndConfirms() {
        setScreen(SampleSettingsContent.copy(timePickerTime = LocalTime.of(8, 0)))

        rule.onNodeWithText("8시").assertIsDisplayed()
        rule.onNodeWithText("00분").assertIsDisplayed()
        rule.onNodeWithContentDescription("1시간 늘리기").assertTouchHeight().performClick()
        rule.onNodeWithContentDescription("5분 줄이기").performClick()
        rule.onNodeWithText("오후").assertTouchHeight().performClick()
        rule.onNodeWithText("이 시간으로 바꾸기").performClick()

        assertEquals(listOf("pick 09:00", "pick 08:55", "pick 20:00", "confirmTime"), events)
    }

    @Test
    fun narrowWidthWithLargestFont_keepsLongValuesWhole() {
        rule.setContent {
            SizedContent(width = 320.dp, fontScale = 2f) {
                SettingsScreen(
                    uiState = SampleSettingsContent.copy(
                        finishedBookCount = 1234,
                        quoteCount = 123456,
                        isNotificationPermitted = false,
                    ),
                    actions = actions,
                    modifier = Modifier.height(700.dp),
                )
            }
        }

        listOf("1234권", "123456개", "올해 읽은 책").forEach { text ->
            val node = rule.onNodeWithText(text, useUnmergedTree = true)
            assertTrue(text, node.showsWholeText())
        }
        listOf("기기 설정에서 알림이 꺼져 있어요", "설정 열기", "개인정보 처리방침", "모든 기록 지우기").forEach { text ->
            val node = rule.onNodeWithText(text, useUnmergedTree = true)
            assertTrue(text, node.showsWholeText())
        }
    }

    @Test
    fun summaryCard_neverSplitsCountAcrossLines() {
        var fontScale by mutableStateOf(1f)
        rule.setContent {
            SizedContent(width = 280.dp, fontScale = fontScale) {
                SettingsSummaryCard(
                    finishedBookCount = 1234,
                    quoteCount = 1234,
                    monthlyQuoteCount = 14,
                )
            }
        }

        listOf(1f, 1.15f, 1.29f).forEach { scale ->
            rule.runOnIdle { fontScale = scale }
            listOf("1234권", "1234개", "14개").forEach { text ->
                val node = rule.onNodeWithText(text, useUnmergedTree = true)
                assertEquals("$text, 글꼴 $scale", 1, node.textLayout().lineCount)
            }
        }
    }

    private fun SemanticsNodeInteraction.assertTouchHeight(): SemanticsNodeInteraction {
        val touchHeight = fetchSemanticsNode().touchBoundsInRoot.height / rule.density.density
        assertTrue("누르는 높이 ${touchHeight}dp", touchHeight >= 47.9f)
        return this
    }
}
