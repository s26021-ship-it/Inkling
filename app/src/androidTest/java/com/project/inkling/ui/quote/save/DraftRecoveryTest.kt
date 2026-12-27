package com.project.inkling.ui.quote.save

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
import com.project.inkling.data.draft.BookRegisterDraft
import com.project.inkling.data.draft.Draft
import com.project.inkling.data.draft.DraftKey
import com.project.inkling.data.draft.DraftStore
import com.project.inkling.data.draft.ReviewDraft
import com.project.inkling.data.draft.ReviewValues
import com.project.inkling.data.draft.quoteDraft
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.bookshelf.add.BookRegisterRoute
import com.project.inkling.ui.bookshelf.review.ReviewRoute
import com.project.inkling.ui.navigation.InklingApp
import com.project.inkling.ui.theme.InklingTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/** 남아 있는 내용을 이어서 쓸지 묻는 창. DB는 메모리에만 둔다. */
class DraftRecoveryTest {
    private val rule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(KoinRecordsRule { SampleBooks }).around(rule)

    private val draftStore get() = KoinPlatform.getKoin().get<DraftStore>()

    /** 화면을 닫지 않고 앱이 꺼진 것처럼 내용을 남긴다. */
    private fun <T : Draft> leaveDraft(key: DraftKey<T>, draft: T) {
        val session = draftStore.open(key)
        session.save(draft)
        session.release()
    }

    private fun setContent(content: @Composable () -> Unit) {
        rule.runOnUiThread { rule.activity.applyAppWindowSettings() }
        rule.setContent { InklingTheme { content() } }
    }

    private fun setDirectInput() = setContent {
        DirectInputRoute(PRINCE_ID, null, {}, {}, { _, _ -> }, {}, {})
    }

    private fun isShown(text: String) =
        rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun waitForText(text: String) = rule.waitUntil(TIMEOUT_MILLIS) { isShown(text) }

    private fun waitUntilGone(text: String) = rule.waitUntil(TIMEOUT_MILLIS) { !isShown(text) }

    private fun clickText(text: String) = rule.onNodeWithText(text).performClick()

    @Test
    fun directInput_dialogStaysUntilAnswered_thenContinues() {
        leaveDraft(DraftKey.DirectInput, quoteDraft("쓰던 문장", bookId = "demian"))
        setDirectInput()
        waitForText(RESTORE_TITLE)
        rule.onNodeWithText("이어서 쓸까요? 새로 쓰면 쓰던 내용은 지워져요.").assertIsDisplayed()

        Espresso.pressBack()
        rule.onNodeWithText(RESTORE_TITLE).assertIsDisplayed()
        rule.onNode(isDialog()).performTouchInput { click(Offset(1f, 1f)) }
        rule.onNodeWithText(RESTORE_TITLE).assertIsDisplayed()

        clickText("이어서 쓰기")
        waitUntilGone(RESTORE_TITLE)
        rule.onNodeWithText("쓰던 문장").assertIsDisplayed()
        rule.onNodeWithText("데미안").assertIsDisplayed()
    }

    @Test
    fun directInput_startNew_isEmptyAndFocused() {
        leaveDraft(DraftKey.DirectInput, quoteDraft("쓰던 문장"))
        setDirectInput()
        waitForText(RESTORE_TITLE)

        clickText("새로 쓰기")

        waitUntilGone(RESTORE_TITLE)
        rule.onNodeWithText("쓰던 문장").assertDoesNotExist()
        rule.onAllNodes(hasSetTextAction())[0].assertIsFocused()
    }

    @Test
    fun review_continues() {
        val saved = ReviewValues(ReadingStatus.WANT, null, null, null, null)
        leaveDraft(
            DraftKey.review(PRINCE_ID),
            ReviewDraft(PRINCE_ID, saved, saved.copy(review = "쓰던 감상"), false),
        )
        setContent { ReviewRoute(bookId = PRINCE_ID, onClose = {}) }
        waitForText(RESTORE_TITLE)

        clickText("이어서 쓰기")

        waitUntilGone(RESTORE_TITLE)
        rule.onNodeWithText("쓰던 감상").assertExists()
    }

    @Test
    fun bookRegister_continues() {
        leaveDraft(
            DraftKey.BookRegister,
            BookRegisterDraft("draft-book", "쓰던 책", "쓰던 저자", "", "", null, null),
        )
        setContent {
            BookRegisterRoute(initialTitle = "", onBack = {}, onOpenBook = {}, onBookAdded = {})
        }
        waitForText(RESTORE_TITLE)

        clickText("이어서 쓰기")

        waitUntilGone(RESTORE_TITLE)
        rule.onNode(hasSetTextAction() and hasText("쓰던 책")).assertExists()
    }

    @Test
    fun appStart_continue_opensQuoteSave() {
        startAppWithDraft()
        waitForText(UNSAVED_TITLE)
        rule.onNodeWithText("이어서 쓸까요? 버리면 되돌릴 수 없어요.").assertIsDisplayed()
        Espresso.pressBack()
        rule.onNodeWithText(UNSAVED_TITLE).assertIsDisplayed()

        clickText("이어서 쓰기")

        waitForText("고친 문장")
        rule.onNodeWithText("인식된 문장").assertIsDisplayed()
        rule.onNodeWithText(UNSAVED_TITLE).assertDoesNotExist()
    }

    @Test
    fun appStart_discard_deletesDraft() {
        startAppWithDraft()
        waitForText(UNSAVED_TITLE)
        assertNotNull(storedQuote())

        clickText("버리기")

        waitUntilGone(UNSAVED_TITLE)
        rule.waitUntil(TIMEOUT_MILLIS) { storedQuote() == null }
        assertNull(storedQuote())
    }

    @Test
    fun appStart_beforeStartScreenIsSeen_doesNotAsk() {
        startAppWithDraft(isStartScreenSeen = false)
        waitForText(START_BUTTON)
        assertStaysHidden(UNSAVED_TITLE)

        clickText(START_BUTTON)

        waitForText(UNSAVED_TITLE)
    }

    @Test
    fun appStart_asksOnlyAfterWidgetQuoteIsHandled() {
        var widgetQuoteId by mutableStateOf<String?>("missing-quote")
        startAppWithDraft(widgetQuoteId = { widgetQuoteId })
        assertStaysHidden(UNSAVED_TITLE)

        rule.runOnUiThread { widgetQuoteId = null }

        waitForText(UNSAVED_TITLE)
    }

    /** DB를 읽는 일은 화면이 멈춘 것으로 기다릴 수 없어, 창이 뜰 만한 시간 동안 지켜본다. */
    private fun assertStaysHidden(text: String) {
        val deadline = SystemClock.uptimeMillis() + HIDDEN_CHECK_MILLIS
        while (SystemClock.uptimeMillis() < deadline) {
            rule.onNodeWithText(text).assertDoesNotExist()
            Thread.sleep(50)
        }
    }

    private fun storedQuote() = runBlocking { draftStore.read(DraftKey.QuoteSave) }

    private fun startAppWithDraft(
        isStartScreenSeen: Boolean = true,
        widgetQuoteId: () -> String? = { null },
    ) {
        // 실제 설정 파일을 바꾸지 않도록 메모리 설정을 쓴다.
        KoinPlatform.getKoin().loadModules(
            listOf(
                module { single<SettingsRepository> { get<InMemorySettingsRepository>() } },
            ),
        )
        if (isStartScreenSeen) {
            runBlocking {
                KoinPlatform.getKoin().get<SettingsRepository>().markStartScreenSeen()
            }
        }
        leaveDraft(DraftKey.QuoteSave, quoteDraft("고친 문장", bookId = PRINCE_ID))
        // 위젯 문장을 처리했다고 알려도 테스트가 값을 비울 때까지 남겨 둔다.
        setContent { InklingApp(widgetQuoteId = widgetQuoteId(), onWidgetQuoteHandled = {}) }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val HIDDEN_CHECK_MILLIS = 1_500L
        const val START_BUTTON = "시작하기"
        const val RESTORE_TITLE = "쓰던 내용이 있어요"
        const val UNSAVED_TITLE = "저장하지 않은 문장이 있어요"
    }
}
