package com.project.inkling.ui.bookshelf.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.project.inkling.domain.CoverColor
import com.project.inkling.ui.bookshelf.demian
import com.project.inkling.ui.component.BookCoverSize
import com.project.inkling.ui.component.SizedContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BookHeaderTest {
    @get:Rule
    val rule = createComposeRule()

    private var book by mutableStateOf(demian.copy(coverColor = CoverColor.DEFAULT_MANUAL))

    @Test
    fun cover_startsWithTallTextAndShortTextIsCentered() {
        rule.setContent {
            SizedContent(350.dp) {
                Box(Modifier.testTag("header").background(Color.White)) {
                    BookHeader(book, 3, false, {}, {})
                }
            }
        }

        rule.runOnIdle { book = book.copy(title = "아주 긴 제목이 두 줄을 넘겨 세 줄까지 이어지는 책") }

        assertEquals(0f, coverTop(), 1f)
        assertEquals(0f, textTop(), 1f)

        rule.runOnIdle {
            book = book.copy(title = "데미안", publisher = null, publishYear = null, rating = null)
        }

        assertEquals(0f, coverTop(), 1f)
        val coverHeight = BookCoverSize.Large.height.value
        assertEquals(textTop(), coverHeight - textBottom(), 1f)
        assertTrue(textTop() > 1f)
    }

    private fun textTop() = rule.onNodeWithText(book.title).getUnclippedBoundsInRoot().top.value

    private fun textBottom() = rule.onNode(hasContentDescription("독서 상태", substring = true))
        .getUnclippedBoundsInRoot().bottom.value

    /** 표지는 읽는 이름이 없어 그림에서 찾는다. 모서리를 피해 표지 가운데 세로줄을 위에서부터 본다. */
    private fun coverTop(): Float {
        val pixels = rule.onNodeWithTag("header").captureToImage().toPixelMap()
        val x = (BookCoverSize.Large.width.value * DENSITY / 2).toInt()
        return (0 until pixels.height).first { pixels[x, it] != Color.White } / DENSITY
    }

    private companion object {
        // SizedContent의 밀도.
        const val DENSITY = 2f
    }
}
