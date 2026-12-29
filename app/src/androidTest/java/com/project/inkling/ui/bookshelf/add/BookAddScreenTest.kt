package com.project.inkling.ui.bookshelf.add

import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.project.inkling.domain.BookSearchFailure
import com.project.inkling.domain.BookSearchResult
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BookAddScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val addEvents = mutableListOf<BookAddEvent>()
    private val registerEvents = mutableListOf<BookRegisterEvent>()

    private val books = listOf(
        FoundBook("1", BookSearchResult("데미안", "헤르만 헤세", "민음사", 2000), "shelf"),
        FoundBook("2", BookSearchResult("페스트", "", "문학동네", 2013)),
    )

    private val shownIds = mutableListOf<String>()

    private fun setAdd(search: BookSearchState, isSelecting: Boolean = false) = rule.setContent {
        InklingTheme {
            BookAddScreen(
                uiState = BookAddUiState(TextFieldState("데미안"), isSelecting, search),
                onEvent = ::recordAdd,
            )
        }
    }

    private fun registerState(title: String = "", author: String = "") = BookRegisterUiState(
        fields = BookRegisterFields(
            title = TextFieldState(title),
            author = TextFieldState(author),
            publisher = TextFieldState(),
            pageCount = TextFieldState(),
        ),
        searchQuery = TextFieldState(),
        canSave = title.isNotBlank() && author.isNotBlank(),
    )

    private fun setRegister(uiState: BookRegisterUiState) = rule.setContent {
        InklingTheme {
            BookRegisterScreen(uiState = uiState, onEvent = ::recordRegister)
        }
    }

    // 줄이 보일 때 나는 이벤트는 누른 일이 아니라서 따로 모은다.
    private fun recordAdd(event: BookAddEvent) {
        if (event is BookAddEvent.ResultShow) shownIds += event.foundBookId else addEvents += event
    }

    private fun recordRegister(event: BookRegisterEvent) {
        if (event is BookRegisterEvent.ResultShow) {
            shownIds += event.foundBookId
        } else {
            registerEvents += event
        }
    }

    @Test
    fun shelfBook_opensDetail_otherBookIsAdded() {
        setAdd(BookSearchState.Results("데미안", books))

        rule.onNodeWithText("검색 결과 2건").assertIsDisplayed()
        rule.onNodeWithText("저자 정보 없음").assertIsDisplayed()
        rule.onNodeWithText("책장에 있음").performClick()
        rule.onNodeWithContentDescription("페스트 추가").performClick()

        assertEquals(
            listOf(BookAddEvent.ShelfBookClick("shelf"), BookAddEvent.BookAction("2")),
            addEvents,
        )
    }

    @Test
    fun smallRowButtons_have48dpTouchHeight() {
        setAdd(BookSearchState.Results("데미안", books))

        rule.onNodeWithContentDescription("페스트 추가").assertTouchHeightIsEqualTo(48.dp)
    }

    @Test
    fun selectingMode_offersSelectForEveryBook() {
        setAdd(BookSearchState.Results("데미안", books), isSelecting = true)

        rule.onNodeWithText("민음사, 2000 · 책장에\u00A0있음").assertIsDisplayed()
        rule.onAllNodesWithText("선택").assertCountEquals(2)
        rule.onNodeWithContentDescription("데미안 선택").performClick()

        assertEquals(listOf(BookAddEvent.BookAction("1")), addEvents)
        assertEquals(listOf("1", "2"), shownIds)
    }

    @Test
    fun noResults_passesQueryToRegister() {
        setAdd(BookSearchState.NoResults("달빛 서재"))

        rule.onNodeWithText("‘달빛 서재’ 검색 결과가 없어요").assertIsDisplayed()
        rule.onNodeWithText("직접 등록하기").performClick()

        assertEquals(listOf(BookAddEvent.Register("달빛 서재")), addEvents)
    }

    @Test
    fun searching_isOnePoliteLine() {
        setAdd(BookSearchState.Searching("데미안"))

        rule.onNodeWithText("책을 찾고 있어요")
            .assertIsDisplayed()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.LiveRegion,
                    LiveRegionMode.Polite,
                ),
            )
    }

    @Test
    fun failure_offersRetryAndRegister() {
        setAdd(BookSearchState.Failed("데미안", BookSearchFailure.OFFLINE))

        rule.onNodeWithText("인터넷에 연결되어 있지 않아요").assertIsDisplayed()
        rule.onNodeWithText("다시 시도").assertTouchHeightIsEqualTo(48.dp).performClick()
        rule.onNodeWithText("직접 등록하기").performClick()

        assertEquals(
            listOf(BookAddEvent.RetrySearch, BookAddEvent.Register("데미안")),
            addEvents,
        )
    }

    @Test
    fun partialResults_showAtLeastCount_reason_andAttribution() {
        setAdd(
            BookSearchState.Results(
                query = "데미안",
                books = books,
                isComplete = false,
                failure = BookSearchFailure.OTHER,
            ),
        )

        rule.onNodeWithText("검색 결과 2건 이상").assertIsDisplayed()
        rule.onNodeWithText("책을 불러오지 못했어요").assertExists()
        rule.onNodeWithText("책 정보: 국립중앙도서관 OpenAPI · 일부 표지와 소개: 카카오").assertExists()
        rule.onNodeWithText("다시 시도").performClick()

        // 실패한 뒤에는 목록 끝에 있어도 저절로 받지 않는다.
        assertEquals(listOf(BookAddEvent.RetrySearch), addEvents)
    }

    @Test
    fun rejectedKey_hasNoRetry() {
        setAdd(
            BookSearchState.Results("데미안", books, false, BookSearchFailure.UNAVAILABLE),
        )

        rule.onNodeWithText("다시 시도").assertDoesNotExist()
    }

    @Test
    fun shortList_requestsTheNextPageOnlyWhenThereIsOne() {
        var search by mutableStateOf(BookSearchState.Results("데미안", books))
        rule.setContent {
            InklingTheme {
                BookAddScreen(
                    uiState = BookAddUiState(TextFieldState("데미안"), search = search),
                    onEvent = ::recordAdd,
                )
            }
        }
        rule.waitForIdle()
        assertEquals(emptyList<BookAddEvent>(), addEvents)

        rule.runOnIdle { search = search.copy(isComplete = false) }
        rule.waitForIdle()

        assertTrue(BookAddEvent.ResultsEndReach in addEvents)
    }

    @Test
    fun searchResults_offerRetry_forFailureAndPartialResults() {
        var search by mutableStateOf<BookSearchState>(
            BookSearchState.Failed("페스트", BookSearchFailure.OFFLINE),
        )
        rule.setContent {
            InklingTheme {
                BookRegisterScreen(
                    uiState = registerState().copy(search = search),
                    onEvent = ::recordRegister,
                )
            }
        }
        rule.onNodeWithText("인터넷에 연결되어 있지 않아요").assertIsDisplayed()
        rule.onNodeWithText("다시 시도").assertTouchHeightIsEqualTo(48.dp).performClick()

        rule.runOnIdle {
            search = BookSearchState.Results("페스트", books, false, BookSearchFailure.OTHER)
        }
        rule.onNodeWithText("책을 불러오지 못했어요").assertExists()
        rule.onNodeWithText("다시 시도").performClick()

        assertEquals(
            listOf(BookRegisterEvent.RetrySearch, BookRegisterEvent.RetrySearch),
            registerEvents,
        )
    }

    @Test
    fun nextPage_isRequestedOnlyNearTheEnd() {
        val manyBooks = List(60) { index ->
            FoundBook("$index", BookSearchResult("책 $index", "저자"))
        }
        setAdd(BookSearchState.Results("책", manyBooks, isComplete = false))
        rule.waitForIdle()
        assertEquals(emptyList<BookAddEvent>(), addEvents)

        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(58)
        rule.waitForIdle()

        assertTrue(BookAddEvent.ResultsEndReach in addEvents)
    }

    @Test
    fun backButton_hasDescriptionAnd48dpTouchArea() {
        setAdd(BookSearchState.Idle)

        rule.onNodeWithContentDescription("뒤로")
            .assertTouchWidthIsEqualTo(48.dp)
            .assertTouchHeightIsEqualTo(48.dp)
            .performClick()

        assertEquals(listOf(BookAddEvent.Back), addEvents)
    }

    @Test
    fun searchField_isInline_andSearchesOnImeAction() {
        setRegister(registerState())

        // 검색창과 제목, 저자, 출판사, 총 쪽수가 모두 입력 칸이다. 검색창은 바텀시트를 열지 않는다.
        val inputs = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetText))
        inputs.assertCountEquals(5)
        inputs[0].performClick()
        inputs[0].performTextInput("데미안")
        inputs[0].performImeAction()

        assertEquals(listOf(BookRegisterEvent.Search), registerEvents)
    }

    @Test
    fun emptyForm_showsGuideAndDisabledSubmit() {
        setRegister(registerState())

        rule.onNodeWithText("제목과 저자를 쓰면 추가할 수 있어요").assertExists()
        rule.onNodeWithText("책장에 추가하기").assertIsNotEnabled()
    }

    @Test
    fun sameBook_showsTwoActions() {
        setRegister(
            registerState("데미안", "헤르만 헤세").copy(
                sameBook = SameBook("shelf", "데미안", "헤르만 헤세", "민음사", null, 3),
            ),
        )

        rule.onNodeWithText("헤르만 헤세, 민음사 · 문장 3개").assertExists()
        rule.onNodeWithText("있는 책 보기").performClick()
        rule.onNodeWithText("새로 추가").performClick()

        assertEquals(
            listOf(BookRegisterEvent.OpenSameBook("shelf"), BookRegisterEvent.Add),
            registerEvents,
        )
    }

    @Test
    fun fetchedCover_hidesPalette_andColorButtonHas48dpTouchHeight() {
        setRegister(
            registerState("페스트", "알베르 카뮈").copy(coverColor = null, isCoverFetched = true),
        )

        rule.onNodeWithText("표지 색").assertDoesNotExist()
        rule.onNodeWithText("도서관에 표지가 없는 책이에요").assertExists()
        rule.onNodeWithText("색 표지로 바꾸기")
            .assertTouchHeightIsEqualTo(48.dp)
            .performClick()

        assertEquals(listOf(BookRegisterEvent.UseColorCover), registerEvents)
    }

    @Test
    fun leaveDialog_offersLeaveAndKeepWriting() {
        setRegister(registerState("달빛", "홍").copy(isLeaveDialogShown = true))

        rule.onNodeWithText("계속 쓰기").performClick()
        rule.onNodeWithText("나가기").performClick()

        assertEquals(
            listOf(BookRegisterEvent.KeepWriting, BookRegisterEvent.Leave),
            registerEvents,
        )
    }

    @Test
    fun searchResults_selectingResultSendsResultSelect() {
        val uiState = registerState().copy(search = BookSearchState.Results("페스트", books))
        rule.setContent {
            InklingTheme {
                BookRegisterScreen(uiState = uiState, onEvent = ::recordRegister)
            }
        }

        rule.onNodeWithText("책 정보: 국립중앙도서관 OpenAPI · 일부 표지와 소개: 카카오").assertExists()
        rule.onNodeWithContentDescription("페스트 선택").performClick()
        rule.waitForIdle()

        assertEquals(listOf(BookRegisterEvent.ResultSelect("2")), registerEvents)
    }

    @Test
    fun whileResultsAreShown_bottomButtonsAreHidden() {
        setRegister(
            registerState("데미안", "헤르만 헤세").copy(
                search = BookSearchState.Results("페스트", books),
            ),
        )

        rule.onNodeWithText("책장에 추가하기").assertDoesNotExist()
    }

    @Test
    fun whileResultsAreShown_sameBookButtonsAreHidden() {
        setRegister(
            registerState("데미안", "헤르만 헤세").copy(
                sameBook = SameBook("shelf", "데미안", "헤르만 헤세", "민음사", null, 3),
                search = BookSearchState.Results("페스트", books),
            ),
        )

        rule.onNodeWithText("새로 추가").assertDoesNotExist()
        rule.onNodeWithText("있는 책 보기").assertDoesNotExist()
    }

    @Test
    fun selectingAResult_clearsTheSearchFieldFocus() {
        setRegister(registerState().copy(search = BookSearchState.Results("페스트", books)))
        val searchField = rule.onNode(hasSetTextAction())
        searchField.performClick()
        searchField.assertIsFocused()

        rule.onNodeWithContentDescription("페스트 선택").performClick()

        searchField.assertIsNotFocused()
    }

    @Test
    fun whileTheSearchHasNoResults_bottomButtonsAreHidden() {
        setRegister(
            registerState("데미안", "헤르만 헤세").copy(search = BookSearchState.NoResults("없는 책")),
        )

        rule.onNodeWithText("책장에 추가하기").assertDoesNotExist()
    }
}
