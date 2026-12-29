package com.project.inkling.ui.quote.save

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BookPickerContentTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    // 책이 높이보다 많아도 목록을 스크롤하지 않고 누를 수 있다.
    @Test
    fun addBookRow_staysBelowTheList_withoutScrolling() {
        var clickCount = 0
        val books = List(20) { PickableBookUiState("$it", "책 $it", "저자") }
        rule.setContent {
            InklingTheme {
                Column(Modifier.height(320.dp)) {
                    BookPickerContent(
                        uiState = BookPickerUiState(TextFieldState(), false, books),
                        selectedBookId = null,
                        onBookClick = {},
                        onAddBookClick = { clickCount++ },
                    )
                }
            }
        }

        rule.onNodeWithText("새 책 추가하기").assertIsDisplayed().performClick()

        assertEquals(1, clickCount)
    }

    // 검색창이 스크롤 목록 안에 있으면 커서를 둘 때 생기는 스크롤이 시트를 키보드 뒤로 끌어내린다.
    // 이 시험은 배치만 본다. 키보드 위에 남는지는 기기에서 확인한다.
    @Test
    fun searchField_isOutsideTheScrollingList() {
        rule.setContent {
            InklingTheme {
                Column(Modifier.height(640.dp)) {
                    BookPickerContent(
                        uiState = BookPickerUiState(TextFieldState(), false, emptyList()),
                        selectedBookId = null,
                        onBookClick = {},
                        onAddBookClick = {},
                    )
                }
            }
        }

        rule.onNode(hasSetTextAction() and hasAnyAncestor(hasScrollAction())).assertDoesNotExist()
        rule.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    // 검색어를 지우면 목록이 검색에서 남았던 책에 머물지 않고 처음부터 보인다.
    @Test
    fun clearingTheSearch_showsTheFirstBookAgain() {
        val allBooks = List(30) { PickableBookUiState("$it", "책 $it", "저자") }
        var books by mutableStateOf(allBooks)
        rule.setContent {
            InklingTheme {
                Column(Modifier.height(640.dp)) {
                    BookPickerContent(
                        uiState = BookPickerUiState(TextFieldState(), false, books),
                        selectedBookId = null,
                        onBookClick = {},
                        onAddBookClick = {},
                    )
                }
            }
        }

        rule.runOnIdle { books = listOf(allBooks[20]) }
        rule.onNodeWithText("책 20").assertIsDisplayed()
        rule.runOnIdle { books = allBooks }

        rule.onNodeWithText("책 0").assertIsDisplayed()
    }
}
