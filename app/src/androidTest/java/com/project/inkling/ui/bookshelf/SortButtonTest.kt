package com.project.inkling.ui.bookshelf

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.project.inkling.domain.BookSort
import com.project.inkling.ui.bookshelf.list.BookListScreen
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 정렬 버튼의 눌림 표시가 글자 앞에서 잘리지 않고 옆 칩과도 겹치지 않는지 본다. */
class SortButtonTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun pressArea_startsBeforeText_withoutTouchingChip() {
        rule.setContent {
            InklingTheme {
                BookListScreen(
                    uiState = listContent().copy(sort = BookSort.RATING_HIGH),
                    onAddBookClick = {},
                    onBookClick = {},
                    onTabSelected = {},
                    onStatusFilterSelected = {},
                    onShowAllClick = {},
                    onSortClick = {},
                    onSortSelected = {},
                    onSortSheetDismissed = {},
                )
            }
        }

        val button = rule.onNodeWithText("별점순").assertHeightIsAtLeast(44.dp)
        val buttonBounds = button.getUnclippedBoundsInRoot()
        val textLeft =
            rule.onNodeWithText("별점순", useUnmergedTree = true).getUnclippedBoundsInRoot().left
        val chip = rule.onNode(hasText("읽고 싶은") and isSelectable()).getUnclippedBoundsInRoot()

        assertEquals(4f, (textLeft - buttonBounds.left).value, 0.5f)
        assertTrue(chip.right <= buttonBounds.left || chip.bottom <= buttonBounds.top)
    }
}
