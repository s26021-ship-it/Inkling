package com.project.inkling.ui.quote.save

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import com.project.inkling.data.repository.RecordsRepository
import com.project.inkling.ui.settings.passDoubleTapTime
import com.project.inkling.ui.theme.InklingTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.koin.mp.KoinPlatform

private const val KEYBOARD_TIMEOUT_MILLIS = 5_000L

class QuoteSaveRouteTest {
    private val rule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(KoinRecordsRule { SampleBooks }).around(rule)

    private val calls = mutableListOf<String>()
    private var savedQuoteCount = 0
    private lateinit var keyboard: WindowInsets
    private lateinit var settledKeyboard: WindowInsets

    @OptIn(ExperimentalLayoutApi::class)
    private fun setContent(content: @Composable () -> Unit) {
        rule.runOnUiThread { rule.activity.applyAppWindowSettings() }
        rule.setContent {
            keyboard = WindowInsets.ime
            settledKeyboard = WindowInsets.imeAnimationTarget
            InklingTheme { content() }
        }
    }

    // 테스트 규칙은 키보드를 기다리지 않는다. 스크롤한 뒤에 올라오면 누를 버튼이 가려진다.
    private fun waitForKeyboard() {
        rule.waitUntil(KEYBOARD_TIMEOUT_MILLIS) {
            val height = keyboard.getBottom(rule.density)
            height > 0 && height == settledKeyboard.getBottom(rule.density)
        }
    }

    private fun setQuoteSave(
        quotes: List<String> = listOf("첫 문장"),
        initialBookId: String? = PRINCE_ID,
    ) = setContent {
        QuoteSaveRoute(
            args = QuoteSaveArgs(quotes, initialBookId),
            addedBookId = null,
            onAddedBookConsumed = {},
            onBack = { calls += "back" },
            onSaved = { bookId, quoteIds ->
                savedQuoteCount = quoteIds.size
                calls += "saved:$bookId"
            },
            onAddBook = { calls += "addBook" },
        )
    }

    private fun setDirectInput() = setContent {
        DirectInputRoute(
            initialBookId = PRINCE_ID,
            addedBookId = null,
            onAddedBookConsumed = {},
            onClose = { calls += "close" },
            onSaved = { _, _ -> calls += "saved" },
            onAddBook = { calls += "addBook" },
            onCamera = { calls += "camera" },
        )
    }

    private fun text(text: String) = rule.onNodeWithText(text)

    private fun quoteField() = rule.onAllNodes(hasSetTextAction())[0]

    private fun SemanticsNodeInteraction.assertTouchTargetAtLeast48() {
        val node = fetchSemanticsNode()
        val minimum = with(rule.density) { 48 * density }
        assertTrue("높이 ${node.touchBoundsInRoot.height}", node.touchBoundsInRoot.height >= minimum - 1)
        assertTrue("폭 ${node.touchBoundsInRoot.width}", node.touchBoundsInRoot.width >= minimum - 1)
    }

    @Test
    fun save_isDisabledUntilBookIsPickedFromSheet() {
        setQuoteSave(initialBookId = null)
        text("저장하기").assertIsNotEnabled()

        text("책을 골라주세요").performClick()
        rule.passDoubleTapTime()
        text("데미안").performClick()

        text("어떤 책의 문장인가요?").assertDoesNotExist()
        text("저장하기").assertIsEnabled().performClick()
        rule.waitForIdle()
        assertEquals(listOf("saved:demian"), calls)
        assertEquals(1, savedQuoteCount)
    }

    @Test
    fun back_asksBeforeLeaving() {
        setQuoteSave()

        Espresso.pressBack()
        text("지금 나가면 쓴 내용이 저장되지 않아요.").assertIsDisplayed()
        text("계속 쓰기").performClick()
        text("지금 나가면 쓴 내용이 저장되지 않아요.").assertDoesNotExist()
        assertTrue(calls.isEmpty())

        rule.onNodeWithContentDescription("뒤로").performClick()
        text("나가기").performClick()
        rule.waitForIdle()
        assertEquals(listOf("back"), calls)
    }

    @Test
    fun camera_withoutInput_opensImmediately() {
        setDirectInput()

        text("사진으로 인식").performClick()

        rule.waitForIdle()
        assertEquals(listOf("camera"), calls)
    }

    @Test
    fun camera_withInput_asksFirst() {
        setDirectInput()
        quoteField().performTextInput("쓰던 문장")
        rule.waitForIdle()

        text("사진으로 인식").performClick()
        text("계속 쓰기").performClick()
        text("직접 입력").assertIsSelected()
        assertTrue(calls.isEmpty())

        text("사진으로 인식").performClick()
        text("나가기").performClick()
        rule.waitForIdle()
        assertEquals(listOf("camera"), calls)
    }

    @Test
    fun sheet_addBook_closesThenCallsBack() {
        setContent {
            BookPickerSheet(
                selectedBookId = null,
                onBookSelected = { calls += "selected:$it" },
                onAddBookClick = { calls += "addBook" },
                onDismissRequest = { calls += "dismiss" },
            )
        }

        rule.passDoubleTapTime()
        text("새 책 추가하기").performClick()

        rule.waitForIdle()
        assertEquals(listOf("dismiss", "addBook"), calls)
    }

    @Test
    fun sheet_select_callsSelectedThenDismiss() {
        setContent {
            BookPickerSheet(
                selectedBookId = PRINCE_ID,
                onBookSelected = { calls += "selected:$it" },
                onAddBookClick = {},
                onDismissRequest = { calls += "dismiss" },
            )
        }
        text("어린 왕자").assertIsSelected()
        rule.passDoubleTapTime()

        text("변신").performClick()

        rule.waitForIdle()
        assertEquals(listOf("selected:metamorphosis", "dismiss"), calls)
    }

    @Test
    fun sheet_ignoresTapRightAfterOpening() {
        setContent {
            BookPickerSheet(
                selectedBookId = PRINCE_ID,
                onBookSelected = { calls += "selected:$it" },
                onAddBookClick = {},
                onDismissRequest = { calls += "dismiss" },
            )
        }

        // "책 선택"을 두 번 누른 두 번째 탭이다.
        text("변신").performClick()
        rule.waitForIdle()
        assertTrue(calls.isEmpty())

        rule.passDoubleTapTime()
        text("변신").performClick()
        rule.waitForIdle()
        assertEquals(listOf("selected:metamorphosis", "dismiss"), calls)
    }

    @Test
    fun sheet_withoutBooks_showsEmptyState() {
        runBlocking { KoinPlatform.getKoin().get<RecordsRepository>().clearAllRecords() }
        setContent {
            BookPickerSheet(
                selectedBookId = null,
                onBookSelected = {},
                onAddBookClick = {},
                onDismissRequest = {},
            )
        }

        text("아직 담은 책이 없어요").assertIsDisplayed()
        text("제목이나 저자").assertDoesNotExist()
    }

    @Test
    fun edit_focusesAgainAfterFocusWasCleared() {
        setQuoteSave()
        text("고치기").performClick()
        quoteField().assertIsFocused()

        // 책 띠를 누르면 포커스를 푼다.
        text("어린 왕자").performClick()
        rule.passDoubleTapTime()
        rule.onNodeWithContentDescription("닫기").performClick()
        rule.waitForIdle()

        text("고치기").performClick()
        quoteField().assertIsFocused()
    }

    @Test
    fun removeQuote_showsToast_andUndoRestores() {
        setQuoteSave(quotes = listOf("하나", "둘"))

        rule.onNodeWithContentDescription("1번 문장 빼기").performClick()

        text("인식된 문장").assertIsDisplayed()
        text("저장하기").assertIsDisplayed()
        text("되돌리기").performClick()
        text("문장 2개 저장하기").assertIsDisplayed()
        assertEquals(1, rule.onAllNodesWithText("하나").fetchSemanticsNodes().size)
    }

    @Test
    fun removeQuote_clearsFocusFromOtherQuote() {
        setQuoteSave(quotes = listOf("하나", "둘", "셋"))
        text("하나").performClick()
        rule.onAllNodes(hasSetTextAction() and isFocused()).assertCountEquals(1)
        waitForKeyboard()

        // 화면 밖 입력 칸에 포커스가 남으면 창이 밀려 올라가거나 내려간다.
        rule.onNodeWithContentDescription("3번 문장 빼기").performScrollTo().performClick()

        rule.onNodeWithContentDescription("3번 문장 빼기").assertDoesNotExist()
        rule.onAllNodes(hasSetTextAction() and isFocused()).assertCountEquals(0)
    }

    @Test
    fun backOnLeaveDialog_keepsWriting() {
        setQuoteSave()
        Espresso.pressBack()
        text("계속 쓰기").assertIsDisplayed()

        Espresso.pressBack()

        text("계속 쓰기").assertDoesNotExist()
        text("저장하기").assertIsDisplayed()
        assertTrue(calls.isEmpty())
    }

    @Test
    fun addedBook_isConsumedOnce() {
        var addedBookId by mutableStateOf<String?>("demian")
        setContent {
            QuoteSaveRoute(
                args = QuoteSaveArgs(listOf("첫 문장"), PRINCE_ID),
                addedBookId = addedBookId,
                onAddedBookConsumed = {
                    calls += "consumed"
                    addedBookId = null
                },
                onBack = {},
                onSaved = { _, _ -> },
                onAddBook = {},
            )
        }

        text("데미안").assertIsDisplayed()
        assertEquals(listOf("consumed"), calls)
    }

    @Test
    fun emptyDirectInput_doesNotInterceptBack() {
        setDirectInput()
        rule.waitForIdle()
        assertFalse(rule.activity.onBackPressedDispatcher.hasEnabledCallbacks())

        quoteField().performTextInput("쓰던 문장")
        rule.waitForIdle()

        assertTrue(rule.activity.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun directInput_focusesQuoteOnlyOnFirstEntry() {
        val restoration = StateRestorationTester(rule)
        rule.runOnUiThread { rule.activity.applyAppWindowSettings() }
        restoration.setContent {
            InklingTheme {
                DirectInputRoute(PRINCE_ID, null, {}, {}, { _, _ -> }, {}, {})
            }
        }
        // 남은 내용이 있는지 확인한 뒤에 커서를 둔다.
        rule.waitUntil(KEYBOARD_TIMEOUT_MILLIS) {
            rule.onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().isNotEmpty()
        }
        quoteField().assertIsFocused()

        // 책 시트를 열었다 닫아도, 화면을 다시 만들어도 커서를 다시 가져오지 않는다.
        text("어린 왕자").performClick()
        Espresso.pressBack()
        rule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()

        rule.onAllNodes(hasSetTextAction() and isFocused()).assertCountEquals(0)
    }

    @Test
    fun restoredQuote_doesNotTakeFocusForItsThought() {
        setQuoteSave(quotes = listOf("하나", "둘", "셋"))
        rule.onAllNodesWithText("생각 남기기")[0].performClick()
        rule.onAllNodes(hasSetTextAction() and isFocused()).assertCountEquals(1)

        rule.onNodeWithContentDescription("1번 문장 빼기").performScrollTo().performClick()
        text("되돌리기").performClick()
        rule.waitForIdle()

        rule.onAllNodes(hasSetTextAction() and isFocused()).assertCountEquals(0)
    }

    @Test
    fun addThought_alignsWithQuoteAtLargeFont() {
        setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                QuoteSaveRoute(
                    QuoteSaveArgs(listOf("하나", "둘"), PRINCE_ID), null, {}, {}, { _, _ -> }, {},
                )
            }
        }

        val quoteLeft = text("하나").fetchSemanticsNode().boundsInRoot.left
        val actionLeft = rule.onAllNodesWithText("생각 남기기")[0]
            .fetchSemanticsNode().boundsInRoot.left

        assertEquals(quoteLeft, actionLeft, 1f)
    }

    @Test
    fun smallActions_haveTouchTargetsOf48dp() {
        setQuoteSave(quotes = listOf("하나", "둘"))

        rule.onNodeWithContentDescription("뒤로").assertTouchTargetAtLeast48()
        rule.onNodeWithContentDescription("1번 문장 빼기").assertTouchTargetAtLeast48()
        rule.onAllNodesWithText("생각 남기기")[0].assertTouchTargetAtLeast48()
        text("하나").assertTouchTargetAtLeast48()

        rule.onNodeWithContentDescription("2번 문장 빼기").performClick()
        text("고치기").assertTouchTargetAtLeast48()
    }

    @Test
    fun segments_haveTouchTargetsOf48dp() {
        setDirectInput()

        text("사진으로 인식").assertTouchTargetAtLeast48()
        text("직접 입력").assertTouchTargetAtLeast48()
    }
}
