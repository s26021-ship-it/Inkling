package com.project.inkling.ui.bookshelf

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.project.inkling.domain.BookSort
import com.project.inkling.ui.bookshelf.detail.BookDetailActions
import com.project.inkling.ui.bookshelf.detail.BookDetailOverlay
import com.project.inkling.ui.bookshelf.detail.BookDetailScreen
import com.project.inkling.ui.bookshelf.detail.BookDetailUiState
import com.project.inkling.ui.bookshelf.detail.EditBookScreen
import com.project.inkling.ui.bookshelf.list.BookListScreen
import com.project.inkling.ui.bookshelf.list.BookListUiState
import com.project.inkling.ui.bookshelf.review.DatePickerContent
import com.project.inkling.ui.bookshelf.review.DateTarget
import com.project.inkling.ui.bookshelf.review.ReviewScreen
import com.project.inkling.ui.bookshelf.review.ReviewUiState
import com.project.inkling.ui.theme.InklingTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BookshelfScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<Any?>()

    private fun setContent(content: @Composable () -> Unit) {
        rule.setContent { InklingTheme { content() } }
    }

    @Composable
    private fun List(state: BookListUiState) {
        BookListScreen(
            uiState = state,
            onAddBookClick = { events += "add" },
            onBookClick = { events += it },
            onTabSelected = { events += it },
            onStatusFilterSelected = { events += it },
            onShowAllClick = { events += "showAll" },
            onSortClick = { events += "sort" },
            onSortSelected = { events += it },
            onSortSheetDismissed = { events += "dismiss" },
        )
    }

    @Composable
    private fun Review(state: ReviewUiState) {
        ReviewScreen(
            uiState = state,
            onCloseRequest = { events += "close" },
            onStatusSelected = { events += it },
            onStarsChange = { events += it },
            onDateClick = { events += it },
            onDateSelected = { _, date -> events += date },
            onDialogDismissed = { events += "keep" },
            onExitConfirmed = { events += "exit" },
            onSaveClick = { events += "save" },
        )
    }

    @Test
    fun emptyShelf_offersFirstBook() {
        setContent { List(BookListUiState.Empty) }

        rule.onNodeWithText("첫 책 추가하기").performClick()

        assertEquals(listOf<Any?>("add"), events)
    }

    @Test
    fun noResult_keepsSearchAndChips() {
        setContent { List(listContent().copy(books = emptyList())) }

        rule.onNodeWithText("조건에 맞는 책이 없어요").assertIsDisplayed()
        rule.onNode(hasSetTextAction()).assertIsDisplayed()
        rule.onNodeWithText("전체").assertIsDisplayed()
        rule.onNodeWithText("검색어나 독서 상태를 바꿔보세요.").assertIsDisplayed()

        rule.onNodeWithText("전체 책 보기").performClick()

        assertEquals(listOf<Any?>("showAll"), events)
    }

    @Test
    fun showAllWhileSearching_leavesTheSearchField() {
        setContent { List(listContent().copy(books = emptyList())) }
        rule.onNode(hasSetTextAction()).performClick().assertIsFocused()

        rule.onNodeWithText("전체 책 보기").performClick()

        // 포커스가 남으면 키보드도 남아 돌아온 목록을 가린다.
        rule.onNode(hasSetTextAction()).assertIsNotFocused()
        assertEquals(listOf<Any?>("showAll"), events)
    }

    @Test
    fun addButton_isDescribedAndLargeEnough() {
        setContent { List(listContent()) }

        rule.onNodeWithContentDescription("책 추가")
            .assertTouchWidthIsEqualTo(48.dp)
            .assertTouchHeightIsEqualTo(48.dp)
    }

    @Test
    fun sortSheet_reportsChoice() {
        setContent { List(listContent().copy(isSortSheetVisible = true)) }

        rule.onNodeWithText("별점 낮은 순").performClick()
        rule.waitForIdle()

        assertEquals(BookSort.RATING_LOW, events.first())
    }

    @Test
    fun statusSheet_guidesOnlyFinishedRow() {
        setContent {
            BookDetailScreen(
                uiState = detail(overlay = BookDetailOverlay.STATUS),
                navigation = noNavigation,
                actions = BookDetailActions(),
            )
        }

        val guide = hasText("다 읽은 날이 비어 있으면 오늘로 채워져요")
        rule.onAllNodes(guide).assertCountEquals(1)
        rule.onNode(guide and isSelectable()).assert(hasText("완독"))
    }

    @Test
    fun moreSheet_opensDeleteDialog() {
        var state by mutableStateOf<BookDetailUiState>(detail(overlay = BookDetailOverlay.MORE))
        setContent {
            BookDetailScreen(
                uiState = state,
                navigation = noNavigation,
                actions = BookDetailActions(
                    onOverlayChange = { state = detail(overlay = it) },
                    onDeleteConfirmed = { events += "delete" },
                ),
            )
        }

        rule.onNodeWithText("책장에서 삭제하기").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("삭제하기").performClick()

        assertEquals(listOf<Any?>("delete"), events)
    }

    @Test
    fun moreSheet_dragBackWhileClosing_keepsRowsAlive() {
        var overlay by mutableStateOf(BookDetailOverlay.MORE)
        setContent {
            BookDetailScreen(
                uiState = detail(overlay = overlay),
                navigation = noNavigation,
                actions = BookDetailActions(onOverlayChange = { overlay = it }),
            )
        }
        rule.waitForIdle()

        dragSheetBackWhileClosing(tap = "책장에서 삭제하기")
        rule.onNodeWithText("책장에서 삭제하기").performClick()

        rule.waitForIdle()
        assertEquals(BookDetailOverlay.DELETE_CONFIRM, overlay)
    }

    @Test
    fun moreSheet_closeAfterDragBack_dropsChoice() {
        var overlay by mutableStateOf(BookDetailOverlay.MORE)
        setContent {
            BookDetailScreen(
                uiState = detail(overlay = overlay),
                navigation = noNavigation,
                actions = BookDetailActions(onOverlayChange = { overlay = it }),
            )
        }
        rule.waitForIdle()

        dragSheetBackWhileClosing(tap = "책장에서 삭제하기")
        rule.onNodeWithContentDescription("닫기").performClick()

        rule.waitForIdle()
        assertEquals(BookDetailOverlay.NONE, overlay)
    }

    // 고른 뒤 시트가 내려가는 중에 다시 끌어올린다.
    private fun dragSheetBackWhileClosing(tap: String) {
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText(tap).performClick()
        rule.mainClock.advanceTimeBy(100)
        rule.onNodeWithText("책 더보기").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 600f, durationMillis = 100)
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText(tap).assertIsDisplayed()
    }

    @Test
    fun savedStateWithManyQuotes_composesLazily() {
        val many = List(40) { index ->
            demianQuotes.first().copy(
                id = "$index",
                text = "문장 $index",
                isJustSaved = index == 0,
            )
        }
        setContent {
            BookDetailScreen(
                uiState = detail(quotes = many).copy(savedQuoteCount = 1),
                navigation = noNavigation,
                actions = BookDetailActions(),
            )
        }

        rule.onNodeWithText("밑줄 친 문장").assertIsDisplayed()
        rule.onNodeWithText("문장 39").assertDoesNotExist()
    }

    @Test
    fun savedOneQuote_showsNextActions() {
        setContent {
            BookDetailScreen(savedDetail(false), noNavigation, BookDetailActions())
        }

        rule.onNodeWithText("생각 남기기").assertIsDisplayed()
        rule.onNodeWithText("공유하기").assertIsDisplayed()
    }

    @Test
    fun savedSeveralQuotes_hideNextActions() {
        setContent { BookDetailScreen(savedDetail(true), noNavigation, BookDetailActions()) }

        rule.onNodeWithText("생각 남기기").assertDoesNotExist()
    }

    @Test
    fun noRecord_offersFirstActions() {
        setContent {
            BookDetailScreen(
                uiState = detail(noRecordBook, emptyList()),
                navigation = noNavigation.copy(
                    onAddQuoteClick = { events += "quote" },
                    onEditReviewClick = { events += "review" },
                ),
                actions = BookDetailActions(),
            )
        }

        rule.onNodeWithText("첫 문장 찍기").performClick()
        rule.onNodeWithText("감상 기록하기").performClick()

        assertEquals(listOf<Any?>("quote", "review"), events)
    }

    @Test
    fun backWithChanges_asksViewModel() {
        setContent { Review(reviewContent().copy(hasChanges = true)) }

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        assertEquals(listOf<Any?>("close"), events)
    }

    @Test
    fun datePicker_blocksEndBeforeStart() {
        setContent { Picker(DateTarget.END) }

        rule.onNodeWithContentDescription("2026년 11월 1일").assertIsNotEnabled()
        rule.onNodeWithContentDescription("2026년 11월 2일").assertIsEnabled().performClick()
        rule.onNodeWithText("날짜 지우기").performClick()

        assertEquals(listOf<Any?>(LocalDate.of(2026, 11, 2), null), events)
    }

    @Test
    fun datePicker_keepsMonthAfterRestore() {
        val tester = StateRestorationTester(rule)
        tester.setContent { InklingTheme { Picker(DateTarget.END) } }
        rule.onNodeWithContentDescription("다음 달").performClick()

        tester.emulateSavedInstanceStateRestore()

        rule.onNodeWithText("12월").assertIsDisplayed()
    }

    @Composable
    private fun Picker(target: DateTarget) {
        DatePickerContent(
            target = target,
            startDate = LocalDate.of(2026, 11, 2),
            endDate = LocalDate.of(2026, 11, 20),
            today = LocalDate.of(2026, 11, 24),
            onDateSelected = { events += it },
        )
    }

    @Test
    fun narrowLargeFont_keepsActionsReachable() {
        setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then
                    DeviceConfigurationOverride.FontScale(2f),
            ) {
                Review(reviewContent())
            }
        }

        rule.onNodeWithText("기록 저장하기").assertIsDisplayed()
        rule.onNodeWithText("/ 2000", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun editBook_disablesSaveWithoutTitle() {
        setContent {
            EditBookScreen(editContent(title = "").copy(canSave = false), {}, {}, {}, {}, {}, {})
        }

        rule.onNodeWithText("저장하기").assertIsNotEnabled()
    }
}
