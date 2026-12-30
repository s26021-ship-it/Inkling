package com.project.inkling.ui.component

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.project.inkling.domain.QuoteFont
import com.project.inkling.ui.format.toInklingQuoteTypeface
import com.project.inkling.ui.theme.InklingColors
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingQuoteTheme
import com.project.inkling.ui.theme.InklingTheme
import com.project.inkling.ui.theme.InklingTypography
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class QuoteComponentTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun outerHeights_matchFigma() {
        val oneLine = "눈에 보이지 않아."
        val twoLines = "새는 알에서 나오려고 투쟁한다.\n알은 세계이다."
        val thought = "나를 가두던 껍질을 깨야 새로운 내가\n된다는 말. 지금 나한테 필요한 문장."
        val components = listOf<Triple<String, Int, @Composable (Modifier) -> Unit>>(
            Triple("한 줄", 94) { QuoteRow(oneLine, it, page = "9쪽") },
            Triple("두 줄", 122) { QuoteRow(twoLines, it, page = "9쪽") },
            Triple("한 줄, 더보기", 98) { QuoteRow(oneLine, it, page = "9쪽", onMoreClick = {}) },
            Triple("두 줄, 더보기", 126) { QuoteRow(twoLines, it, page = "9쪽", onMoreClick = {}) },
            Triple("두 줄, 메모, 더보기", 202) {
                QuoteRow(twoLines, it, page = "9쪽", thought = thought, onMoreClick = {})
            },
            Triple("최근 문장 행", 116) {
                RecentQuoteRow(twoLines, "데미안", "", null, "12월 18일", {}, it)
            },
            Triple("담은 문장 행", 44) { PickedQuoteRow(1, oneLine, {}, {}, it) },
            Triple("기록 칸", 76) { RecordTile(InklingIcons.Books, "12권", "올해 읽은 책", {}, it) },
            Triple("문장과 책 카드", 186) {
                QuoteWithBookCard(TextFieldState(twoLines), false, {}, "", it) {
                    BookBand("데미안", "헤르만 헤세", null, TextFieldState("98"), {})
                }
            },
            Triple("생각 메모", 112) { ThoughtMemo(TextFieldState(), it) },
            Triple("공유 카드", 350) { ShareCard(twoLines, "데미안", InklingColors().bg.brand, it) },
        )
        rule.setContent {
            SizedContent(350.dp) {
                Column {
                    components.forEach { (name, _, component) -> component(Modifier.testTag(name)) }
                }
            }
        }

        val mismatches = components.mapNotNull { (name, expected, _) ->
            val measured = rule.onNodeWithTag(name).getUnclippedBoundsInRoot().height.value
            "$name: Figma $expected, 측정 $measured".takeIf { abs(measured - expected) > 1f }
        }
        assertEquals(emptyList<String>(), mismatches)
    }

    @Test
    fun quoteRow_moreButtonIs48dpAndSeparateFromRow() {
        var rowClicks = 0
        var moreClicks = 0
        rule.setContent {
            SizedContent(350.dp) {
                QuoteRow("눈에 보이지 않아.", onClick = { rowClicks++ }, onMoreClick = { moreClicks++ })
            }
        }
        val more = rule.onNodeWithContentDescription("문장 더보기")

        assertNear(48.dp, more.getUnclippedBoundsInRoot().height)
        more.performTouchInput { click(topLeft.copy(x = 2.dp.toPx(), y = 2.dp.toPx())) }
        rule.runOnIdle { assertEquals(0 to 1, rowClicks to moreClicks) }

        rule.onNodeWithText("눈에 보이지 않아.").performClick()
        rule.runOnIdle { assertEquals(1 to 1, rowClicks to moreClicks) }
    }

    @Test
    fun quoteRow_longSourceKeepsPageAndDate() {
        val source = "아주 긴 이름의 저자, 『아주 긴 제목을 가진 책의 이름』"
        var fontScale by mutableStateOf(1f)
        rule.setContent {
            SizedContent(280.dp, fontScale) {
                QuoteRow("문장", source = source, page = "98쪽", date = "11월 12일", onMoreClick = {})
            }
        }
        assertTrue(unmerged(source).textLayout().isLineEllipsized(0))
        assertTrue(unmerged("98쪽").showsWholeText() && unmerged("11월 12일").showsWholeText())

        rule.runOnIdle { fontScale = 2f }

        assertTrue(unmerged("98쪽").showsWholeText() && unmerged("11월 12일").showsWholeText())
        assertTrue(
            unmerged("98쪽").getUnclippedBoundsInRoot().top >=
                unmerged(source).getUnclippedBoundsInRoot().bottom - 1.dp,
        )
    }

    @Test
    fun pickedQuoteRow_stackedRowsKeep48dpTargets() {
        val removed = mutableListOf<Int>()
        val clicked = mutableListOf<Int>()
        rule.setContent {
            SizedContent(350.dp) {
                Column {
                    (1..3).forEach { number ->
                        PickedQuoteRow(number, "문장 $number", { clicked += number }, { removed += number })
                    }
                }
            }
        }
        val remove = rule.onNodeWithContentDescription("2번 문장 빼기")

        remove.assertTouchHeightIsEqualTo(48.dp)
        assertNear(350.dp, remove.getUnclippedBoundsInRoot().right)
        remove.performClick()
        rule.onNodeWithText("문장 2").performClick()

        rule.runOnIdle {
            assertEquals(listOf(2), removed)
            assertEquals(listOf(2), clicked)
        }
    }

    @Test
    fun pickedQuoteRow_followsQuoteFont() {
        val typeface = QuoteFont.NANUM_PEN.toInklingQuoteTypeface()
        rule.setContent {
            SizedContent(350.dp) {
                InklingQuoteTheme(typeface) { PickedQuoteRow(1, "담은 문장", {}, {}) }
            }
        }

        assertEquals(
            typeface.fontFamily,
            unmerged("담은 문장").textLayout().layoutInput.style.fontFamily,
        )
    }

    @Test
    fun numberBadge_growsWithFont() {
        var fontScale by mutableStateOf(1f)
        rule.setContent {
            SizedContent(280.dp, fontScale) { NumberBadge(12, Modifier.testTag("badge")) }
        }
        val badge = rule.onNodeWithTag("badge")
        assertNear(22.dp, badge.getUnclippedBoundsInRoot().height)
        assertNear(22.dp, badge.getUnclippedBoundsInRoot().width)

        rule.runOnIdle { fontScale = 2f }

        assertTrue(badge.getUnclippedBoundsInRoot().height > 35.dp)
        assertTrue(rule.onNodeWithText("12").showsWholeText())
    }

    @Test
    fun quoteCard_readingAndEditingDrawTheSamePixels_inEveryFont() {
        val quote = "『네 장미』를 그토록 「소중하게」 만든 건… 네가 장미에게 들인 시간이야—\n\n빈 줄 다음"
        val quoteState = TextFieldState(quote)
        var isEditing by mutableStateOf(false)
        var quoteFont by mutableStateOf(QuoteFont.DEFAULT)
        rule.setContent {
            SizedContent(350.dp) {
                InklingQuoteTheme(quoteFont.toInklingQuoteTypeface()) {
                    QuoteWithBookCard(
                        quoteState = quoteState,
                        isEditing = isEditing,
                        onEditRequest = {},
                        placeholder = "",
                        modifier = Modifier.testTag("card"),
                    ) {}
                }
            }
        }

        val readings = QuoteFont.entries.map { font ->
            rule.runOnUiThread {
                quoteFont = font
                isEditing = false
            }
            rule.waitForIdle()
            assertEquals(
                font.toInklingQuoteTypeface().fontFamily,
                rule.onNodeWithText(quote).textLayout().layoutInput.style.fontFamily,
            )
            val reading = rule.onNodeWithTag("card").captureToImage().asAndroidBitmap()

            rule.mainClock.autoAdvance = false
            rule.runOnUiThread { isEditing = true }
            rule.mainClock.advanceTimeByFrame()
            rule.mainClock.advanceTimeByFrame()
            rule.onNode(hasSetTextAction()).assertExists()
            val editing = rule.onNodeWithTag("card").captureToImage().asAndroidBitmap()
            rule.mainClock.autoAdvance = true

            assertSamePixelsExceptCursor(font.id, reading, editing)
            reading
        }
        readings.forEachIndexed { index, reading ->
            readings.drop(index + 1).forEach { other -> assertFalse(reading.sameAs(other)) }
        }
    }

    // 진해지는 테두리를 뺀 안쪽에서는 커서 한 줄만 달라야 한다.
    private fun assertSamePixelsExceptCursor(name: String, reading: Bitmap, editing: Bitmap) {
        assertEquals(name, reading.width to reading.height, editing.width to editing.height)
        val inset = 16
        val changedColumns = (inset until reading.width - inset).filter { x ->
            (inset until reading.height - inset).any { y ->
                reading.getPixel(x, y) != editing.getPixel(x, y)
            }
        }
        val changedWidth = changedColumns.lastOrNull()?.let { it - changedColumns.first() + 1 } ?: 0
        assertTrue("$name: 바뀐 열 $changedColumns", changedWidth <= 6)
    }

    @Test
    fun quoteCard_startsEditingWithFocus() {
        var isEditing by mutableStateOf(false)
        rule.setContent {
            SizedContent(350.dp) {
                QuoteWithBookCard(TextFieldState("문장"), isEditing, { isEditing = true }, "") {}
            }
        }

        val quote = rule.onNodeWithText("문장")
        assertEquals(
            "문장 고치기",
            quote.fetchSemanticsNode().config[SemanticsActions.OnClick].label,
        )
        quote.performClick()

        rule.onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun underlinedQuote_keepsLineSpaceAtLargeFont() {
        rule.setContent {
            SizedContent(280.dp, fontScale = 2f) {
                UnderlinedQuote("첫 줄\n\n셋째 줄", UnderlinedQuoteStyle.Card, Modifier.testTag("quote"))
            }
        }
        val quote = rule.onNodeWithTag("quote")
        val layout = quote.textLayout()

        assertEquals(3, layout.lineCount)
        assertTrue(quote.showsWholeText())
        val trimmed = quote.getUnclippedBoundsInRoot().height.value * 2
        assertEquals(layout.size.height * (1 - 4f / 36f / 3), trimmed, 3f)
    }

    /** 글자는 폭의 절반 넘게 이어지지 않으므로, 그렇게 긴 가로선이 있으면 밑줄이다. */
    @Test
    fun quotes_haveNoUnderline() {
        val quote = "네 장미를 그토록 소중하게\n네가 장미에게 들인 시간이야."
        val height = 100
        var isEditing by mutableStateOf(false)
        rule.setContent {
            SizedContent(280.dp) {
                Column {
                    UnderlinedQuoteStyle.entries.forEach { style ->
                        Box(
                            Modifier
                                .testTag(style.name)
                                .background(InklingColors().bg.brand)
                                .padding(16.dp),
                        ) { UnderlinedQuote(quote, style) }
                    }
                    QuoteWithBookCard(
                        quoteState = remember { TextFieldState(quote) },
                        isEditing = isEditing,
                        onEditRequest = {},
                        placeholder = "",
                        modifier = Modifier.height(height.dp).testTag("card"),
                    ) {}
                }
            }
        }

        UnderlinedQuoteStyle.entries.forEach { style ->
            val quoteHeight =
                rule.onNodeWithTag(style.name).getUnclippedBoundsInRoot().height.value.toInt()
            assertLinesNear(emptyList(), horizontalLines(style.name, from = 0, until = quoteHeight))
        }
        listOf(false, true).forEach { newIsEditing ->
            rule.runOnIdle { isEditing = newIsEditing }
            assertLinesNear(emptyList(), horizontalLines("card", from = 6, until = height - 6))
        }
    }

    @Test
    fun bookBand_hasOneDividerInsideCardAndBorderOnItsOwn() {
        rule.setContent {
            SizedContent(350.dp) {
                Column {
                    QuoteWithBookCard(
                        quoteState = remember { TextFieldState("새는 알에서\n나오려고 투쟁한다") },
                        isEditing = false,
                        onEditRequest = {},
                        placeholder = "",
                        modifier = Modifier.testTag("card"),
                    ) {
                        BookBand("데미안", "헤르만 헤세", null, TextFieldState("98"), {})
                    }
                    BookBand(
                        title = "데미안",
                        author = "헤르만 헤세",
                        coverColor = null,
                        pageState = TextFieldState("98"),
                        onBookClick = {},
                        modifier = Modifier.testTag("alone"),
                        shape = InklingTheme.shapes.lg,
                    )
                }
            }
        }

        // 카드 테두리 1dp와 띠 88dp 위에 선이 있다.
        val cardHeight = rule.onNodeWithTag("card").getUnclippedBoundsInRoot().height.value
        assertLinesNear(
            listOf(cardHeight - 89),
            horizontalLines("card", from = 6, until = cardHeight.toInt() - 6),
        )
        assertLinesNear(listOf(0f, 87f), horizontalLines("alone", from = 0, until = 88))
    }

    /** 홈이 두 칸의 높이를 맞추는 방식이다. 안에 BoxWithConstraints가 있으면 여기서 죽는다. */
    @Test
    fun recordTile_worksInIntrinsicHeightAtAnyFontScale() {
        var fontScale by mutableStateOf(1f)
        rule.setContent {
            SizedContent(280.dp, fontScale) {
                Row(Modifier.height(IntrinsicSize.Max)) {
                    RecordTile(InklingIcons.Books, "12권", "올해 읽은 책", {}, Modifier.testTag("tile"))
                }
            }
        }
        val tile = rule.onNodeWithTag("tile")
        fun left(text: String) = unmerged(text).getUnclippedBoundsInRoot().left
        assertNear(76.dp, tile.getUnclippedBoundsInRoot().height)
        assertNear(68.dp, left("12권"))

        rule.runOnIdle { fontScale = 2f }

        assertNear(68.dp, left("12권"))
        assertTrue(tile.getUnclippedBoundsInRoot().height >= 76.dp)
        listOf("12권", "올해 읽은 책").forEach { assertTrue(unmerged(it).showsWholeText()) }
    }

    // 폭 320dp 화면의 홈에서 두 칸을 가로로 놓는 가장 큰 글꼴이다.
    @Test
    fun recordTiles_sideBySideAtLargestFont_showWholeText() {
        rule.setContent {
            SizedContent(280.dp, fontScale = 1.29f) {
                Row(
                    modifier = Modifier.height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val tileModifier = Modifier.weight(1f).fillMaxHeight()
                    RecordTile(
                        InklingIcons.Books, "12권", "올해 읽은 책", {}, tileModifier.testTag("books"),
                    )
                    RecordTile(
                        InklingIcons.Quote, "1280개", "모은 문장", {}, tileModifier.testTag("quotes"),
                    )
                }
            }
        }

        val books = rule.onNodeWithTag("books").getUnclippedBoundsInRoot()
        assertNear(134.dp, books.width)
        assertNear(books.height, rule.onNodeWithTag("quotes").getUnclippedBoundsInRoot().height)
        listOf("12권", "올해 읽은 책", "1280개", "모은 문장").forEach { text ->
            assertTrue(text, unmerged(text).showsWholeText())
        }
    }

    @Test
    fun thoughtMemo_growsByWholeNoteLines() {
        var fontScale by mutableStateOf(1f)
        val state = TextFieldState("하나\n둘\n셋\n넷")
        rule.setContent {
            SizedContent(280.dp, fontScale) { ThoughtMemo(state, Modifier.testTag("memo")) }
        }
        val memo = rule.onNodeWithTag("memo")
        assertNear(144.dp, memo.getUnclippedBoundsInRoot().height)

        rule.runOnIdle { fontScale = 2f }

        val textHeight = memo.textLayout().size.height / 2f
        assertEquals(textHeight + 16f, memo.getUnclippedBoundsInRoot().height.value, 1f)
    }

    @Test
    fun shareCard_shrinksLongQuoteAndIgnoresFontScale() {
        val quote = "새는 알에서 나오려고 투쟁한다. 알은 세계이다. ".repeat(3).trim()
        rule.setContent {
            SizedContent(280.dp, fontScale = 2f) {
                ShareCard(
                    quote = quote,
                    source = "헤르만 헤세, 『데미안』 98쪽",
                    background = InklingColors().card.navy.background,
                    modifier = Modifier.testTag("card"),
                )
            }
        }

        val card = rule.onNodeWithTag("card").getUnclippedBoundsInRoot()
        assertNear(280.dp, card.width)
        assertNear(350.dp, card.height)
        assertTrue(unmerged(quote).showsWholeText())
        assertTrue(unmerged(quote).textLayout().layoutInput.style.fontSize.value < 24f)
    }

    @Test
    fun shareCard_fitsLongQuoteInEveryFont() {
        val quote = "『새는 알에서』 「나오려고」 투쟁한다… 알은 세계이다— " +
            "새는 알에서 나오려고 투쟁한다. 알은 세계이다. ".repeat(2).trim()
        var quoteFont by mutableStateOf(QuoteFont.DEFAULT)
        rule.setContent {
            SizedContent(280.dp) {
                InklingQuoteTheme(quoteFont.toInklingQuoteTypeface()) {
                    ShareCard(
                        quote = quote,
                        source = "헤르만 헤세, 『데미안』 98쪽",
                        background = InklingColors().card.navy.background,
                        modifier = Modifier.testTag("card"),
                    )
                }
            }
        }

        QuoteFont.entries.forEach { font ->
            rule.runOnIdle { quoteFont = font }

            assertNear(350.dp, rule.onNodeWithTag("card").getUnclippedBoundsInRoot().height)
            assertTrue(font.id, unmerged(quote).showsWholeText())
            assertEquals(
                font.toInklingQuoteTypeface().fontFamily,
                unmerged(quote).textLayout().layoutInput.style.fontFamily,
            )
        }
    }

    @Test
    fun shareCard_shortensThoughtBeforeQuote() {
        val thought = "나를 가두던 껍질을 깨야 새로운 내가 된다는 말. ".repeat(6).trim()
        var quote by mutableStateOf("새는 알에서 나오려고 투쟁한다.")
        rule.setContent {
            SizedContent(280.dp) {
                ShareCard(quote, "데미안", InklingColors().card.navy.background, thought = thought)
            }
        }
        assertEquals(3, unmerged(thought).textLayout().lineCount)

        // 문장을 한 어절씩 늘리며 생각이 줄어드는 동안 문장이 잘리지 않는지 본다.
        val thoughtLineCounts = mutableListOf<Int>()
        var isQuoteCut = false
        for (repeatCount in 1..40) {
            rule.runOnIdle { quote = "투쟁하는 새는 ".repeat(repeatCount).trim() }
            val thoughtLines = unmerged(thought).textLayout().lineCount
            isQuoteCut = !unmerged(quote).showsWholeText()
            thoughtLineCounts += thoughtLines
            if (isQuoteCut) {
                assertEquals("문장이 잘릴 때 생각의 줄 수", 1, thoughtLines)
                break
            }
        }

        assertTrue(isQuoteCut)
        assertEquals(listOf(3, 2, 1), thoughtLineCounts.distinct())
    }

    @Test
    fun shareCard_breaksLinesOnlyAtSpaces() {
        val quote = "나를 가두던 껍질을 깨야 새로운 내가 된다는 말.\n지금 나한테 필요한 문장."
        val thought = "나를 가두던 껍질을 깨야 새로운 내가 된다는 말. 지금 나한테 꼭 필요한 문장."
        val source = "앙투안 드 생텍쥐페리, 『아주 긴 제목을 가진 어린 왕자 이야기』 98쪽"
        rule.setContent {
            SizedContent(280.dp) {
                ShareCard(quote, source, InklingColors().card.navy.background, thought = thought)
            }
        }

        listOf(quote, thought, source).forEach { text ->
            val lines = unmerged(text).visibleLines()
            assertTrue("$lines", lines.size > 1 && unmerged(text).showsWholeText())
            assertEquals(text.split(' ', '\n'), lines.flatMap { it.split(' ') })
        }
        assertTrue(unmerged(quote).visibleLines().any { it.endsWith("말.") })
    }

    @Test
    fun shareCard_breaksInsideWordLongerThanLine() {
        val longWord = "띄어쓰기없이이어지는아주긴글"
        val texts = listOf(
            "문장" + longWord.repeat(2),
            "생각" + longWord.repeat(4),
            "출처" + longWord.repeat(4),
        )
        rule.setContent {
            SizedContent(280.dp) {
                ShareCard(
                    quote = texts[0],
                    source = texts[2],
                    background = InklingColors().card.navy.background,
                    modifier = Modifier.testTag("card"),
                    thought = texts[1],
                )
            }
        }

        val card = rule.onNodeWithTag("card").getUnclippedBoundsInRoot()
        assertNear(350.dp, card.height)
        assertTrue("${unmerged(texts[0]).visibleLines()}", unmerged(texts[0]).showsWholeText())
        texts.forEach { text ->
            val bounds = unmerged(text).getUnclippedBoundsInRoot()
            assertTrue(
                "$card, $bounds",
                bounds.left >= card.left + 28.dp && bounds.right <= card.right - 28.dp,
            )
            val layout = unmerged(text).textLayout()
            assertTrue(layout.lineCount > 1)
            assertTrue(
                (0 until layout.lineCount).joinToString { line ->
                    "${layout.getLineLeft(line)}..${layout.getLineRight(line)}/${layout.size.width}"
                },
                (0 until layout.lineCount).all { line ->
                    layout.getLineLeft(line) >= -1f &&
                        layout.getLineRight(line) <= layout.size.width + 1f
                },
            )
        }
    }

    @Test
    fun shareCard_keepsFigmaSampleLines() {
        val quote = "새는 알에서\n나오려고 투쟁한다.\n알은 세계이다."
        rule.setContent {
            SizedContent(280.dp) {
                ShareCard(quote, "헤르만 헤세, 『데미안』 98쪽", InklingColors().card.navy.background)
            }
        }

        assertEquals(quote.lines(), unmerged(quote).visibleLines())
        val style = unmerged(quote).textLayout().layoutInput.style
        assertEquals(InklingTypography().quoteDetail.fontSize, style.fontSize)
        assertNear(
            (InklingTypography().quoteDetail.lineHeight.value * 3).dp,
            unmerged(quote).getUnclippedBoundsInRoot().height,
        )
    }

    @Test
    fun quoteDetails_startFromRightInRightToLeftLayout() {
        val source = "헤르만 헤세"
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                SizedContent(350.dp) {
                    QuoteRow("문장", Modifier.testTag("row"), source = source, date = "2026년 11월 12일")
                }
            }
        }

        val row = rule.onNodeWithTag("row", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val sourceBounds = unmerged(source).getUnclippedBoundsInRoot()
        val dateBounds = unmerged("2026년 11월 12일").getUnclippedBoundsInRoot()
        assertTrue("$row, $sourceBounds", row.right - sourceBounds.right <= 24.dp)
        assertTrue("$sourceBounds, $dateBounds", dateBounds.right < sourceBounds.left)
    }

    @Test
    fun recentQuoteRow_showsUpToFourLinesOnlyAtLargeFont() {
        val short = "가장 중요한 것은\n눈에 보이지 않아."
        val long = "네 장미를 그토록 소중하게 만든 건 네가 장미에게 들인 시간이야. ".repeat(4).trim()
        var fontScale by mutableStateOf(1f)
        rule.setContent {
            SizedContent(280.dp, fontScale) {
                Column {
                    listOf(short, long).forEach { quote ->
                        RecentQuoteRow(quote, "어린 왕자", "", null, "12월 18일", {})
                    }
                }
            }
        }
        assertEquals(2, unmerged(long).textLayout().lineCount)

        rule.runOnIdle { fontScale = 2f }

        assertTrue(unmerged(short).showsWholeText())
        assertEquals(4, unmerged(long).textLayout().lineCount)
    }

    @Test
    fun quoteDetails_showSeparatorOnlyBetweenItemsOnTheSameLine() {
        val details = listOf("헤르만 헤세, 『데미안』", "98쪽", "2026년 11월 12일")
        var screen by mutableStateOf(350.dp to 1f)
        rule.setContent {
            SizedContent(screen.first, screen.second) {
                QuoteRow("문장", source = details[0], page = details[1], date = details[2])
            }
        }

        listOf(350.dp to 1f, 280.dp to 1f, 280.dp to 2f, 200.dp to 2f).forEach { newScreen ->
            rule.runOnIdle { screen = newScreen }
            val tops = details.map { unmerged(it).getUnclippedBoundsInRoot().top }
            val sameLinePairs = tops.zipWithNext().count { (first, second) -> first == second }
            val separators = rule
                .onAllNodes(hasTestTag(DETAIL_SEPARATOR_TAG), useUnmergedTree = true)
                .fetchSemanticsNodes().count { it.layoutInfo.isPlaced }
            assertEquals("$newScreen", sameLinePairs, separators)
        }
    }

    @Test
    fun longQuoteTexts_showTwoLinesOnlyAtLargeFont() {
        val source = "아주 긴 이름의 저자, 『아주 긴 제목을 가진 책의 이름』 ".repeat(2).trim()
        val quote = "네 장미를 그토록 소중하게 만든 건 네가 장미에게 들인 시간이야. ".repeat(3).trim()
        var fontScale by mutableStateOf(1f)
        rule.setContent {
            SizedContent(280.dp, fontScale) {
                Column {
                    QuoteRow("문장", source = source, page = "98쪽", date = "2026년 11월 12일")
                    PickedQuoteRow(1, quote, {}, {})
                }
            }
        }
        fun lineCounts() = listOf(source, quote).map { unmerged(it).textLayout().lineCount }
        assertEquals(listOf(1, 1), lineCounts())

        rule.runOnIdle { fontScale = 2f }

        assertEquals(listOf(2, 2), lineCounts())
    }

    @Test
    fun thoughtMemo_inLimitedHeight_noteLinesFollowScrolledText() {
        rule.setContent {
            SizedContent(350.dp) {
                ThoughtMemo(
                    state = remember { TextFieldState() },
                    modifier = Modifier.height(90.dp).testTag("memo"),
                )
            }
        }

        rule.onNode(hasSetTextAction()).performTextInput("하나\n둘\n셋\n넷")

        // 글 자리는 11~85dp이고 끝까지 밀려 있다. 노트 선은 글줄 아래 1dp다.
        assertLinesNear(listOf(22f, 54f), horizontalLines("memo", from = 6, until = 84))
    }

    @Test
    fun emptyThoughtMemo_movesPlaceholderToCursorWhenFocused() {
        rule.setContent {
            SizedContent(350.dp) {
                ThoughtMemo(remember { TextFieldState() }, Modifier.testTag("memo"))
            }
        }
        // 펜(17~33dp)과 들여 쓴 글(41dp부터) 사이는 비어 있다. 글이 왼쪽으로 옮겨 오면 채워진다.
        fun hasTextBesidePen(): Boolean {
            val bitmap = rule.onNodeWithTag("memo").captureToImage().asAndroidBitmap()
            val background = bitmap.getPixel(24, 24)
            return (68..80).any { x -> (24..80).any { y -> bitmap.getPixel(x, y) != background } }
        }
        assertFalse(hasTextBesidePen())

        rule.onNode(hasSetTextAction()).performClick()

        assertTrue(hasTextBesidePen())
    }

    @Test
    fun quoteDetails_keepDateAndBookTitleWhole() {
        val date = "2026년 11월 12일"
        val source = "헤르만 헤세, 『데미안』"
        val title = "참을 수 없는 존재"
        val screens = listOf(350.dp to 1f, 320.dp to 1f, 280.dp to 1f, 280.dp to 2f)
        var screen by mutableStateOf(screens.first())
        rule.setContent {
            SizedContent(screen.first, screen.second) {
                Column {
                    QuoteRow("문장", source = source, page = "98쪽", date = date, onMoreClick = {})
                    RecentQuoteRow("문장", title, "", null, "2026년 12월 18일", {})
                }
            }
        }

        screens.forEach { newScreen ->
            rule.runOnIdle { screen = newScreen }
            listOf(date, "2026년 12월 18일").forEach { text ->
                assertEquals("$newScreen", listOf(text), unmerged(text).visibleLines())
                assertTrue("$newScreen $text", unmerged(text).showsWholeText())
            }
            if (newScreen.second == 1f) {
                listOf(source, title).forEach { text ->
                    assertTrue("$newScreen $text", unmerged(text).showsWholeText())
                }
            }
        }
    }

    private fun unmerged(text: String) = rule.onNodeWithText(text, useUnmergedTree = true)

    /** 폭의 절반 넘게 이어진 가로선의 세로 자리(dp). 붙은 줄은 하나로 묶는다. */
    private fun horizontalLines(tag: String, from: Int, until: Int): List<Float> {
        val bitmap = rule.onNodeWithTag(tag).captureToImage().asAndroidBitmap()
        val background = bitmap.getPixel(24, 24)
        val rows = (from * 2 until until * 2).filter { y ->
            var run = 0
            (4 until bitmap.width - 4).any { x ->
                run = if (bitmap.getPixel(x, y) == background) 0 else run + 1
                run > bitmap.width / 2
            }
        }
        return rows.filter { it - 1 !in rows }.map { it / 2f }
    }

    private fun assertLinesNear(expected: List<Float>, actual: List<Float>) = assertTrue(
        "기대 $expected, 실제 $actual",
        expected.size == actual.size &&
            expected.zip(actual).all { (first, second) -> abs(first - second) <= 2f },
    )

    private fun assertNear(expected: Dp, actual: Dp) =
        assertEquals(expected.value, actual.value, 1f)
}
