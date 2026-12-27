package com.project.inkling.ui.quote

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.CloseFixturesRule
import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.RecordTestFixture
import com.project.inkling.data.repository.sampleNewBook
import com.project.inkling.data.repository.sampleNewQuote
import com.project.inkling.data.repository.toBook
import com.project.inkling.data.repository.toQuote
import com.project.inkling.ui.quote.list.QUOTE_LIST_TAG
import com.project.inkling.ui.quote.list.QuoteListContent
import com.project.inkling.ui.quote.list.QuoteListRoute
import com.project.inkling.ui.quote.list.QuoteListViewModel
import com.project.inkling.ui.theme.InklingTheme
import java.time.Instant
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** DB의 문장을 화면을 내리는 만큼 나눠 읽는지 본다. */
class QuoteListPagingTest {
    private val rule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(CloseFixturesRule()).around(rule)

    private var shownViewModel: QuoteListViewModel? = null

    // DB를 닫기 전에 목록을 읽는 일을 멈춘다.
    @After
    fun stopReading() {
        shownViewModel?.viewModelScope?.cancel()
    }

    @Test
    fun scrollingDown_readsSixtyMoreEachTime() {
        val quotes = List(QUOTE_COUNT) { index ->
            sampleNewQuote("$index").toQuote("book", Instant.parse("2026-12-10T00:00:00Z"))
        }
        val book = sampleNewBook("book").toBook(Instant.EPOCH)
        val fixture = RecordTestFixture(InitialRecords(listOf(book), quotes))
        val viewModel = QuoteListViewModel(SavedStateHandle(), fixture.quotes)
        shownViewModel = viewModel
        rule.setContent {
            InklingTheme {
                QuoteListRoute(
                    onBack = {},
                    onQuoteClick = {},
                    onCaptureClick = {},
                    viewModel = viewModel,
                )
            }
        }
        viewModel.awaitRows(3)

        viewModel.expandGroup("month-2026-12")
        viewModel.awaitRows(60)
        rule.waitForIdle()
        assertEquals(60, viewModel.rowCount())

        rule.onNodeWithTag(QUOTE_LIST_TAG).performScrollToIndex(55)
        viewModel.awaitRows(120)
        rule.waitForIdle()
        assertEquals(120, viewModel.rowCount())

        rule.onNodeWithTag(QUOTE_LIST_TAG).performScrollToIndex(115)
        viewModel.awaitRows(QUOTE_COUNT)
    }

    private fun QuoteListViewModel.awaitRows(count: Int) {
        rule.waitUntil(timeoutMillis = 10_000) { rowCount() == count }
    }

    private fun QuoteListViewModel.rowCount(): Int {
        val content = uiState.value.content as? QuoteListContent.Content ?: return 0
        return content.groups.sumOf { it.quotes.size }
    }

    private companion object {
        const val QUOTE_COUNT = 130
    }
}
