package com.project.inkling.ui.navigation

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performSemanticsAction
import com.project.inkling.data.backup.BackupReadResult
import com.project.inkling.data.backup.BackupRepository
import com.project.inkling.data.backup.DeviceBackupRepository
import com.project.inkling.data.backup.backupOf
import com.project.inkling.data.backup.sampleBook
import com.project.inkling.data.backup.sampleQuote
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.di.MemoryRecordsRule
import com.project.inkling.domain.ReadingRecord
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.domain.readingRecord
import com.project.inkling.ui.component.motionTestConfig
import com.project.inkling.ui.settings.FakeDocumentPicker
import com.project.inkling.ui.theme.InklingTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/** 책 상세와 문장 목록에서 지운 문장의 되돌리기가 다른 화면까지 따라오고, 다른 토스트와 겹치지 않는지 본다. */
class QuoteDeletionUndoTest {
    private val rule = createAndroidComposeRule<ComponentActivity>(motionTestConfig(scale = 1f))

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MemoryRecordsRule(pickedBackupModule)).around(rule)

    private lateinit var stacks: AppStacks
    private val documentPicker = FakeDocumentPicker()

    private val toast = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)

    @Test
    fun deletedInBookDetail_canBeUndoneOnAnotherScreen() {
        openBookDetail()
        deleteQuoteInBookDetail()
        assertOnlyToast(DELETED)

        rule.runOnUiThread { stacks.navigator.back() }
        waitForText("최근에 모은 문장")
        assertOnlyToast(DELETED)
        rule.onNodeWithText("되돌리기").performClick()

        rule.waitForIdle()
        rule.onAllNodes(toast).assertCountEquals(0)
        assertTrue(isVisible(BOOK_QUOTE_ID))
    }

    @Test
    fun deletedFromTheQuoteList_followsToTheListAndHome() {
        showApp()
        push(AppKey.QuoteList())
        waitForText(LISTED_QUOTE)
        rule.onNodeWithText(LISTED_QUOTE).performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("문장 더보기").performClick()
        rule.onNodeWithText("삭제하기").performClick()

        waitForText("최신순")
        assertOnlyToast(DELETED)
        rule.runOnUiThread { stacks.navigator.back() }
        waitForText("최근에 모은 문장")
        assertOnlyToast(DELETED)
        rule.onNodeWithText("되돌리기").performClick()

        rule.waitForIdle()
        assertTrue(isVisible(LISTED_QUOTE_ID))
    }

    @Test
    fun statusChangedWhilePending_leavesOnlyTheStatusToast() {
        openBookDetail()
        deleteQuoteInBookDetail()

        changeStatus("읽는 중")

        assertOnlyToast(STATUS_CHANGED)
        assertFalse(canRestore(BOOK_QUOTE_ID))
    }

    @Test
    fun endDateFilledWhilePending_leavesOnlyItsToastAndCanBeUndone() {
        val emptyRecord = ReadingRecord(ReadingStatus.FINISHED, startDate = null, endDate = null)
        runBlocking { books().restoreReadingRecord(BOOK_ID, emptyRecord) }
        openBookDetail()
        deleteQuoteInBookDetail()

        changeStatus("완독")

        assertOnlyToast(END_DATE_FILLED)
        assertFalse(canRestore(BOOK_QUOTE_ID))
        assertNotNull(runBlocking { books().getBook(BOOK_ID) }!!.endDate)

        rule.onNodeWithText("되돌리기").performClick()
        rule.waitUntil(TIMEOUT_MILLIS) {
            runBlocking { books().getBook(BOOK_ID) }!!.readingRecord == emptyRecord
        }
    }

    @Test
    fun statusChangedWhilePending_replacesTheToastAtOnce() {
        openBookDetail()
        deleteQuoteInBookDetail()
        val toastBounds = rule.onNode(toast).fetchSemanticsNode().boundsInRoot
        assertTrue(isToastDrawn(toastBounds))
        openStatusSheet()

        rule.mainClock.autoAdvance = false
        chooseStatus("읽는 중")
        advanceUntil { isShown(STATUS_CHANGED) }

        // 새 토스트는 이제 막 올라오기 시작해 보이지 않는다. 보이는 것이 있으면 앞 토스트다.
        assertFalse(isToastDrawn(toastBounds))
        rule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        assertTrue(isToastDrawn(toastBounds))
    }

    @Test
    fun expiredToast_stillMovesAway() {
        openBookDetail(toastMillis = 3_000)
        deleteQuoteInBookDetail()
        val toastBounds = rule.onNode(toast).fetchSemanticsNode().boundsInRoot

        rule.mainClock.autoAdvance = false
        // 내려가는 토스트는 읽어 주지 않으므로, 의미 정보가 사라진 때가 움직이기 시작한 때다.
        advanceUntil { rule.onAllNodes(toast).fetchSemanticsNodes().isEmpty() }

        assertTrue(isToastDrawn(toastBounds))
        rule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        assertFalse(isToastDrawn(toastBounds))
    }

    @Test
    fun sameStatusChosenWhilePending_keepsTheUndo() {
        openBookDetail()
        deleteQuoteInBookDetail()

        changeStatus("완독")

        assertOnlyToast(DELETED)
        assertTrue(canRestore(BOOK_QUOTE_ID))
    }

    @Test
    fun deletedWhileTheStatusToastIsShown_leavesOnlyTheDeletedToast() {
        openBookDetail()
        changeStatus("읽는 중")
        assertOnlyToast(STATUS_CHANGED)

        deleteQuoteInBookDetail()
        assertOnlyToast(DELETED)
        assertNothingLeftAfterDismissing()
        assertFalse(canRestore(BOOK_QUOTE_ID))
        assertEquals(ReadingStatus.READING, runBlocking { books().getBook(BOOK_ID)?.status })
    }

    @Test
    fun anotherQuoteEditedWhilePending_keepsOnlyTheDeletedToast() {
        openBookDetail()
        deleteQuoteInBookDetail()
        openQuoteDetail(EDITED_QUOTE_ID)

        saveInEditor(EDITED_QUOTE_ID)

        assertOnlyToast(DELETED)
        assertNothingLeftAfterDismissing()
    }

    @Test
    fun anotherQuoteDeletedWhileTheEditedToastIsShown_leavesOnlyTheDeletedToast() {
        openBookDetail()
        openQuoteDetail(EDITED_QUOTE_ID)
        saveInEditor(EDITED_QUOTE_ID)
        assertOnlyToast(EDITED)

        openQuoteDetail(BOOK_QUOTE_ID)
        rule.onNodeWithContentDescription("문장 더보기").performClick()
        rule.onNodeWithText("삭제하기").performClick()
        rule.waitUntil(TIMEOUT_MILLIS) { !isVisible(BOOK_QUOTE_ID) }

        assertEquals(EDITED_QUOTE_ID, (stacks.navigator.top as AppKey.QuoteDetail).quoteId)
        assertOnlyToast(DELETED)
        assertNothingLeftAfterDismissing()
    }

    @Test
    fun bookDeletedWhilePending_closesTheToast() {
        openBookDetail()
        deleteQuoteInBookDetail()

        rule.onNodeWithContentDescription("책 더보기").performClick()
        rule.onNodeWithText("책장에서 삭제하기").performClick()
        rule.onNodeWithText("삭제하기").performClick()

        waitForText("별점순")
        rule.onAllNodes(toast).assertCountEquals(0)
    }

    @Test
    fun allRecordsDeletedWhilePending_closesTheToast() {
        openBookDetail()
        deleteQuoteInBookDetail()
        push(AppKey.Settings())
        waitForText("모든 기록 지우기")

        clickEvenIfCovered("모든 기록 지우기")
        rule.onNodeWithText("삭제하기").performClick()

        rule.waitUntil(TIMEOUT_MILLIS) { stacks.navigator.top == AppKey.Home }
        rule.waitForIdle()
        rule.onAllNodes(toast).assertCountEquals(0)
    }

    @Test
    fun backupImportedWhilePending_closesTheToastAndKeepsTheQuote() {
        openBookDetail()
        deleteQuoteInBookDetail()
        push(AppKey.Settings())
        waitForText("백업 파일 가져오기")

        clickEvenIfCovered("백업 파일 가져오기")
        waitForText("백업 파일을 가져올까요?")
        rule.onNodeWithText("가져오기").performClick()
        waitForText("책 0권과 문장 1개를 가져왔어요")

        rule.runOnUiThread { stacks.navigator.back() }
        rule.waitForIdle()
        assertFalse(isShown("되돌리기"))
        assertTrue(isVisible(BOOK_QUOTE_ID))
    }

    private fun showApp(toastMillis: Long = Long.MAX_VALUE) {
        val timeout = FixedTimeout(toastMillis)
        rule.setContent {
            CompositionLocalProvider(
                LocalAccessibilityManager provides timeout,
                LocalActivityResultRegistryOwner provides documentPicker,
            ) {
                InklingTheme { InklingNavDisplay(rememberAppStacks().also { stacks = it }) }
            }
        }
        waitForText("최근에 모은 문장")
    }

    private fun openBookDetail(toastMillis: Long = Long.MAX_VALUE) {
        showApp(toastMillis)
        push(AppKey.BookDetail(BOOK_ID, emptyList()))
        rule.waitUntil(TIMEOUT_MILLIS) {
            rule.onAllNodes(hasContentDescription("책 더보기")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun push(key: AppKey) = rule.runOnUiThread {
        stacks.navigator.push(stacks.navigator.top, key)
    }

    private fun deleteQuoteInBookDetail() {
        // 아래에 문장이 더 있는 첫 문장을 위로 올려, 화면 아래의 토스트가 버튼을 덮지 않게 한다.
        rule.onNode(hasScrollToKeyAction()).performScrollToKey("quote-$BOOK_QUOTE_ID")
        val moreButton = rule.onAllNodes(hasContentDescription("문장 더보기")).onFirst()
        rule.onAllNodes(toast).fetchSemanticsNodes().forEach { shownToast ->
            val moreBottom = moreButton.fetchSemanticsNode().boundsInRoot.bottom
            assertTrue("$moreBottom", moreBottom <= shownToast.boundsInRoot.top)
        }
        moreButton.performClick()
        rule.onNodeWithText("삭제하기").performClick()
        rule.waitUntil(TIMEOUT_MILLIS) { !isVisible(BOOK_QUOTE_ID) }
        rule.waitForIdle()
    }

    private fun changeStatus(label: String) {
        openStatusSheet()
        chooseStatus(label)
        rule.waitForIdle()
    }

    private fun openStatusSheet() {
        rule.onNode(hasScrollToKeyAction()).performScrollToKey("header")
        rule.onNode(hasContentDescription("독서 상태", substring = true)).performClick()
        rule.waitForIdle()
    }

    private fun chooseStatus(label: String) {
        rule.onNode(hasText(label) and isSelectable()).performClick()
    }

    /** [bounds]가 토스트의 어두운 바탕으로 덮였는지. 시트는 다른 창이라 찍히지 않는다. */
    private fun isToastDrawn(bounds: Rect): Boolean {
        val list = rule.onNode(hasScrollToKeyAction())
        val area = bounds.translate(-list.fetchSemanticsNode().boundsInRoot.topLeft)
        val pixels = list.captureToImage().toPixelMap()
        val rows = area.top.toInt()..minOf(area.bottom.toInt(), pixels.height - 1)
        val columns = area.left.toInt().coerceAtLeast(0)..minOf(area.right.toInt(), pixels.width - 1)
        val darkCount = rows.sumOf { y -> columns.count { x -> pixels[x, y].luminance() < 0.3f } }
        return darkCount > rows.count() * columns.count() / 2
    }

    private fun isShown(text: String): Boolean =
        rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun advanceUntil(isReached: () -> Boolean) {
        repeat(MAX_FRAMES) {
            if (isReached()) return
            rule.mainClock.advanceTimeByFrame()
            Thread.sleep(2)
        }
        error("기다린 상태가 되지 않았다")
    }

    private fun openQuoteDetail(quoteId: String) {
        push(AppKey.QuoteDetail(quoteId))
        rule.waitForIdle()
        waitForText("문장 공유하기")
    }

    // 입력 칸을 누르지 않고 그대로 저장해 키보드가 올라오지 않는다.
    private fun saveInEditor(quoteId: String) {
        push(AppKey.QuoteEdit(quoteId))
        rule.waitForIdle()
        waitForText("저장하기")
        clickEvenIfCovered("저장하기")
        rule.waitUntil(TIMEOUT_MILLIS) { stacks.navigator.top is AppKey.QuoteDetail }
    }

    // 하단 버튼은 되돌리기 토스트에 덮일 수 있어 좌표를 누르지 않는다.
    private fun clickEvenIfCovered(text: String) {
        rule.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun assertNothingLeftAfterDismissing() {
        rule.onNode(toast).performSemanticsAction(SemanticsActions.Dismiss)
        rule.waitForIdle()
        rule.onAllNodes(toast).assertCountEquals(0)
    }

    private fun assertOnlyToast(text: String) {
        rule.waitForIdle()
        rule.onAllNodes(toast).assertCountEquals(1)
        rule.onNode(toast and hasAnyDescendant(hasText(text)), useUnmergedTree = true)
            .assertExists()
    }

    private fun waitForText(text: String) = rule.waitUntil(TIMEOUT_MILLIS) { isShown(text) }

    private fun quotes() = KoinPlatform.getKoin().get<QuoteRepository>()

    private fun books() = KoinPlatform.getKoin().get<BookRepository>()

    private fun isVisible(quoteId: String): Boolean =
        runBlocking { quotes().observeQuote(quoteId).first() != null }

    private fun canRestore(quoteId: String): Boolean =
        runBlocking { quotes().restoreQuote(quoteId) }

    /** 토스트 시간을 정한다. 대부분은 느린 기기에서도 먼저 끝나지 않게 제한을 두지 않는다. */
    private class FixedTimeout(private val timeoutMillis: Long) : AccessibilityManager {
        override fun calculateRecommendedTimeoutMillis(
            originalTimeoutMillis: Long,
            containsIcons: Boolean,
            containsText: Boolean,
            containsControls: Boolean,
        ): Long = timeoutMillis
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val SETTLE_MILLIS = 400L
        const val MAX_FRAMES = 1_000
        const val DELETED = "문장을 삭제했어요"
        const val STATUS_CHANGED = "읽는 중으로 바꿨어요"
        const val END_DATE_FILLED = "다 읽은 날을 오늘로 채웠어요"
        const val EDITED = "고쳤어요"
        const val BOOK_ID = "sample-book-demian"

        // 쪽수순으로 책의 첫 문장이다.
        const val BOOK_QUOTE_ID = "sample-quote-demian-1"
        const val EDITED_QUOTE_ID = "sample-quote-demian-3"
        const val LISTED_QUOTE_ID = "sample-quote-little-prince-1"
        const val LISTED_QUOTE = "가장 중요한 것은 눈에 보이지 않아."
    }
}

// 고른 파일의 내용만 정해 두고, 더하는 일은 앱의 저장소가 한다.
private val pickedBackupModule = module {
    single<BackupRepository> {
        val repository = DeviceBackupRepository(androidContext(), get(), get())
        object : BackupRepository by repository {
            override suspend fun readBackup(documentUri: String) = BackupReadResult.Ready(
                backupOf(
                    books = listOf(sampleBook("sample-book-demian")),
                    quotes = listOf(sampleQuote("sample-quote-demian-1", "sample-book-demian")),
                ),
            )
        }
    }
}
