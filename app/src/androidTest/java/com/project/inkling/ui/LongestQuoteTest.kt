package com.project.inkling.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import com.project.inkling.data.backup.MAX_BOOK_INFO_LENGTH
import com.project.inkling.data.backup.MAX_NAME_LENGTH
import com.project.inkling.data.backup.MAX_TEXT_LENGTH
import com.project.inkling.ui.bookshelf.demian
import com.project.inkling.ui.bookshelf.detail.BookHeader
import com.project.inkling.ui.bookshelf.review.ReviewBook
import com.project.inkling.ui.bookshelf.review.ReviewScreen
import com.project.inkling.ui.bookshelf.reviewContent
import com.project.inkling.ui.home.HomeContentFixture
import com.project.inkling.ui.home.HomeQuote
import com.project.inkling.ui.home.HomeScreen
import com.project.inkling.ui.quote.detail.QuoteDetailContent
import com.project.inkling.ui.quote.detail.QuoteDetailSamples
import com.project.inkling.ui.quote.detail.QuoteDetailScreen
import com.project.inkling.ui.quote.detail.QuoteThoughtState
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Rule
import org.junit.Test

/** 가져올 수 있는 가장 긴 글이 글자마다 줄을 바꿔도 화면 높이가 Compose의 한도를 넘지 않는지 본다. */
class LongestQuoteTest {
    @get:Rule
    val rule = createComposeRule()

    private val longestName = lines(MAX_NAME_LENGTH)
    private val longestText = lines(MAX_TEXT_LENGTH)
    private val halfText = lines(MAX_TEXT_LENGTH / 2)
    private var screen by mutableStateOf<@Composable () -> Unit>({})

    @Test
    fun homeAndDetail_canDrawTheLongestQuote() {
        draw { Home() }
        rule.onNodeWithContentDescription("내 정보").assertIsDisplayed()

        listOf(
            longestText to null,
            halfText to halfText,
            "가" to lines(MAX_TEXT_LENGTH - 1),
        ).forEach { (text, thought) ->
            rule.runOnIdle { screen = { Detail(text, thought) } }

            rule.onNodeWithText("문장 공유하기").assertIsDisplayed()
        }
    }

    @Test
    fun bookInfoAndReview_canDrawTheLongestBook() {
        draw { BookInfo() }
        rule.onNodeWithText("책 정보").assertExists()

        rule.runOnIdle { screen = { Review() } }

        rule.onNodeWithText("독서 상태").assertExists()
    }

    private fun draw(content: @Composable () -> Unit) {
        screen = content
        rule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 3.5f, fontScale = 2f),
            ) {
                InklingTheme { screen() }
            }
        }
    }

    // 줄바꿈만 있으면 빈 글로 보고 그리지 않는 칸이 있어 끝에 한 글자를 둔다.
    private fun lines(length: Int) = "\n".repeat(length - 1) + "가"

    @Composable
    private fun Home() {
        val dailyQuote = HomeContentFixture.dailyQuote!!
        HomeScreen(
            uiState = HomeContentFixture.copy(
                dailyQuote = dailyQuote.copy(quote = dailyQuote.quote.withLongestTexts()),
                recentQuotes = HomeContentFixture.recentQuotes.map { it.withLongestTexts() },
            ),
            onOtherQuoteClick = {},
            onQuoteClick = {},
            onShareClick = {},
            onProfileClick = {},
            onBooksClick = {},
            onAllQuotesClick = {},
            onCaptureClick = {},
        )
    }

    private fun HomeQuote.withLongestTexts() =
        copy(text = longestText, bookTitle = longestName, author = longestName)

    @Composable
    private fun Detail(text: String, thought: String?) {
        val sample = QuoteDetailSamples.withThought
        QuoteDetailScreen(
            uiState = sample.copy(
                content = (sample.content as QuoteDetailContent.Content).copy(
                    text = text,
                    bookTitle = longestName,
                    author = longestName,
                    thought = if (thought == null) {
                        QuoteThoughtState.Write(TextFieldState())
                    } else {
                        QuoteThoughtState.Read(thought, date = null)
                    },
                ),
            ),
            onBack = {},
            onMoreClick = {},
            onMoreDismiss = {},
            onEditClick = {},
            onShareClick = {},
            onCopyClick = {},
            onDeleteClick = {},
            onBookClick = {},
            onQuoteClick = {},
            onThoughtFocusLost = {},
            onToastDismiss = {},
        )
    }

    /** 책 상세의 첫 항목. 출판사, ISBN, 소개는 백업 검사가 줄바꿈을 공백으로 바꾼 뒤에 그려진다. */
    @Composable
    private fun BookInfo() {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            BookHeader(
                book = demian.copy(
                    title = longestName,
                    author = longestName,
                    publisher = "가".repeat(MAX_NAME_LENGTH),
                    isbn = "9788937460449",
                    description = "가".repeat(MAX_BOOK_INFO_LENGTH - 13),
                ),
                quoteCount = 1,
                isInfoExpanded = true,
                onInfoExpandedChange = {},
                onStatusClick = {},
            )
        }
    }

    @Composable
    private fun Review() {
        ReviewScreen(
            uiState = reviewContent().copy(
                book = ReviewBook(longestName, longestName, longestName, null),
                review = TextFieldState(longestText),
            ),
            onCloseRequest = {},
            onStatusSelected = {},
            onStarsChange = {},
            onDateClick = {},
            onDateSelected = { _, _ -> },
            onDialogDismissed = {},
            onExitConfirmed = {},
            onSaveClick = {},
        )
    }
}
