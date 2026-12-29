package com.project.inkling.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.project.inkling.domain.QuoteFont
import com.project.inkling.ui.component.InklingSheet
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
        onQuoteFontClick = { events += "quoteFont" },
        onQuoteFontSelected = { events += "select ${it.id}" },
        onQuoteFontSheetDismiss = { events += "dismissQuoteFont" },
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
            "알림", "오전 8:00", "화면", "본명조", "앱 정보", "1.0.0 (견본)", "기록 관리",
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
        listOf(
            "알림 시간", "문장 글꼴", "이용약관", "개인정보 처리방침",
            "백업 파일 만들기", "백업 파일 가져오기", "모든 기록 지우기",
        ).forEach { rule.onNodeWithText(it).performScrollTo().performClick() }

        assertEquals(
            listOf(
                "back", "toggle false", "time", "quoteFont", "terms", "privacy",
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
        listOf("오늘의 문장 알림", "알림 시간", "문장 글꼴", "이용약관", "모든 기록 지우기")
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

    /** 설정 행을 두 번 누르면 두 번째 탭이 막 올라온 시트에 닿는다. */
    @Test
    fun quoteFontSheet_ignoresTapsRightAfterOpening() {
        setScreen(SampleSettingsContent.copy(isQuoteFontSheetOpen = true))

        fontRow("고운바탕").performClick()
        rule.onNodeWithContentDescription("닫기").performClick()
        rule.onNode(isDialog()).performTouchInput { click(topCenter) }

        fontRow("고운바탕").assertIsDisplayed()
        rule.runOnIdle { assertEquals(emptyList<String>(), events) }

        rule.passDoubleTapTime()
        fontRow("고운바탕").performClick()
        rule.runOnIdle { assertEquals(listOf("select gowun_batang", "dismissQuoteFont"), events) }
    }

    /** TalkBack의 선택은 손가락이 아니라 접근성 동작으로 온다. */
    @Test
    fun quoteFontSheet_acceptsAccessibilityClickRightAfterOpening() {
        setScreen(SampleSettingsContent.copy(isQuoteFontSheetOpen = true))

        fontRow("고운바탕").performSemanticsAction(SemanticsActions.OnClick)

        rule.runOnIdle { assertEquals(listOf("select gowun_batang", "dismissQuoteFont"), events) }
    }

    @Test
    fun quoteFontSheet_savesOnlyFirstChoiceAndCloses() {
        setScreen(SampleSettingsContent.copy(isQuoteFontSheetOpen = true))
        rule.passDoubleTapTime()

        fontRow("본명조").assertIsSelected()
        val anotherRow = fontRow("고운바탕").assertIsNotSelected()
        rule.mainClock.autoAdvance = false
        anotherRow.performClick()
        fontRow("고운돋움").performClick()
        rule.mainClock.autoAdvance = true

        rule.runOnIdle { assertEquals(listOf("select gowun_batang", "dismissQuoteFont"), events) }
    }

    @Test
    fun quoteFontSheet_closesWithoutSavingTheSameFont() {
        setScreen(SampleSettingsContent.copy(isQuoteFontSheetOpen = true))
        rule.passDoubleTapTime()

        fontRow("본명조").performClick()

        rule.runOnIdle { assertEquals(listOf("dismissQuoteFont"), events) }
    }

    @Test
    fun quoteFontRows_areReadByNameOnlyAndTallEnough() {
        rule.setContent {
            SizedContent(width = 350.dp) { QuoteFontContent(QuoteFont.DEFAULT, onFontClick = {}) }
        }

        rule.onAllNodes(isSelectable()).assertCountEquals(QuoteFont.entries.size)
        rule.onNodeWithText("책을 덮어도 문장은 남는다.", useUnmergedTree = true).assertDoesNotExist()
        FONT_NAMES.forEach { name ->
            assertTrue(name, fontRow(name).getUnclippedBoundsInRoot().height >= 64.dp)
        }
    }

    @Test
    fun quoteFontSheet_scrollsToLastRowAtNarrowWidthWithLargestFont() {
        var chosen: QuoteFont? = null
        rule.setContent {
            InklingTheme {
                InklingSheet(title = "문장 글꼴", onDismissRequest = {}) {
                    // 시트는 별도 창이라 바깥에서 바꾼 폭과 글꼴 배율을 따르지 않는다.
                    val density = LocalDensity.current.density
                    CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                        QuoteFontContent(
                            selectedFont = QuoteFont.DEFAULT,
                            onFontClick = { chosen = it },
                            modifier = Modifier.width(280.dp),
                        )
                    }
                }
            }
        }

        FONT_NAMES.forEach { name ->
            fontRow(name).performScrollTo().assertIsDisplayed()
            assertTrue(name, rule.onNodeWithText(name, useUnmergedTree = true).showsWholeText())
        }
        fontRow(FONT_NAMES.last()).performClick()

        rule.runOnIdle { assertEquals(QuoteFont.NANUM_PEN, chosen) }
    }

    // 설정 행에도 지금 글꼴의 이름이 있어 고를 수 있는 줄만 찾는다.
    private fun fontRow(name: String) = rule.onNode(hasText(name) and isSelectable())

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

    private companion object {
        val FONT_NAMES = listOf("본명조", "본고딕", "나눔명조", "고운바탕", "고운돋움", "나눔손글씨 펜")
    }
}
