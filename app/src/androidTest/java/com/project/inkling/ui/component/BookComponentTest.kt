package com.project.inkling.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.project.inkling.ui.theme.InklingColors
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BookComponentTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun outerSizes_matchFigma() {
        val components = listOf<Triple<String, Int, @Composable (Modifier) -> Unit>>(
            Triple("검색 결과 행", 84) {
                BookRow("데미안", "헤르만 헤세", null, BookRowState.OnShelf {}, it, "민음사, 2000")
            },
            Triple("선택 행", 60) {
                BookRow("데미안", "헤르만 헤세", null, BookRowState.Selectable(true) {}, it)
            },
            Triple("책 선택 칸", 60) { BookSelectField("데미안", "저자", null, {}, it, "98쪽") },
            Triple("빈 책 선택 칸", 60) { BookSelectField(null, "", null, {}, it) },
            Triple("독서 요약", 128) { ReadingSummary("완독", "11.2–11.20", 3, {}, it, 19) },
            Triple("접힌 책 정보", 48) { BookInfoSection(false, {}, it) },
            Triple("상태 행", 52) { StatusRow("완독", selected = true, onClick = {}, modifier = it) },
            Triple("책 띠", 88) { BookBand("데미안", "저자", null, TextFieldState("9"), {}, it) },
            Triple("빈 책 띠", 88) { BookBand(null, "", null, TextFieldState(), {}, it) },
            Triple("어두운 책 띠", 88) { DarkBookBand("데미안", "저자", null, "98쪽", {}, it) },
            Triple("날짜 묶음", 66) {
                InklingDateRangeField("2026.11.02", "2026.11.20", {}, {}, it)
            },
            Triple("색 고르기", 124) { ColorPalette(null, {}, {}, it) },
            Triple("별점 입력", 40) { RatingInput(9, {}, it) },
        )
        rule.setContent {
            SizedContent(350.dp) {
                Column {
                    components.forEach { (name, _, component) -> component(Modifier.testTag(name)) }
                }
            }
        }

        val mismatches = components.mapNotNull { (name, expected, _) ->
            val measured = tagBounds(name).height.value
            "$name: Figma $expected, 측정 $measured".takeIf { abs(measured - expected) > 1f }
        }
        assertEquals(emptyList<String>(), mismatches)
    }

    @Test
    fun bookCard_keepsCoverRatioAndIsReadAsOne() {
        rule.setContent {
            SizedContent(103.33.dp) {
                BookCard("데미안", "헤르만 헤세", null, 9, "완독", 3, {}, Modifier.testTag("card"))
            }
        }

        // 표지 156 + 12 + 제목 20 + 4 + 정보 20
        assertNear(212.dp, tagBounds("card").height)
        listOf("데미안", "5점 만점에 4.5점", "문장 3").forEach { text ->
            rule.onNodeWithTag("card").assert(hasMergedText(text))
        }
    }

    @Test
    fun bookCard_withoutRatingShowsStatusAndHidesZeroQuotes() {
        rule.setContent {
            SizedContent(103.33.dp) { BookCard("달빛 서재", "", null, 0, "읽고 싶은", 0, {}) }
        }

        rule.onNodeWithText("읽고 싶은").assertExists()
        rule.onNodeWithText("문장 0", substring = true).assertDoesNotExist()
    }

    @Test
    fun bookCard_atLargeFont_movesQuoteCountToNextLine() {
        rule.setContent {
            SizedContent(80.dp, fontScale = 2f) {
                BookCard("데미안", "", null, 9, "완독", 3, {})
            }
        }

        val quoteCount = unmerged("문장 3")
        assertTrue(quoteCount.showsWholeText())
        assertTrue(
            quoteCount.getUnclippedBoundsInRoot().top >=
                unmerged("5점 만점에 4.5점").getUnclippedBoundsInRoot().bottom - 1.dp,
        )
    }

    @Test
    fun bookRow_actionAndBookAreSeparateTargets() {
        var bookClicks = 0
        var actionClicks = 0
        rule.setContent {
            SizedContent(350.dp) {
                BookRow(
                    title = "데미안",
                    author = "",
                    coverColor = null,
                    state = BookRowState.Action("추가", { actionClicks++ }, { bookClicks++ }),
                )
            }
        }

        rule.onNodeWithText("추가").performClick()
        rule.runOnIdle { assertEquals(0 to 1, bookClicks to actionClicks) }
        rule.onNodeWithText("데미안").performClick()
        rule.runOnIdle { assertEquals(1 to 1, bookClicks to actionClicks) }

        rule.onNodeWithText("추가").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ContentDescription,
                listOf("데미안 추가"),
            ),
        )
        rule.onNodeWithText("저자 정보 없음").assertExists()
        assertNear(58.dp, rule.onNodeWithText("추가").getUnclippedBoundsInRoot().width)
        assertNear(36.dp, rule.onNodeWithText("추가").getUnclippedBoundsInRoot().height)
    }

    @Test
    fun bookRow_atLargeFont_putsActionBelowText() {
        rule.setContent {
            SizedContent(280.dp, fontScale = 2f) {
                BookRow("데미안", "헤르만 헤세", null, BookRowState.OnShelf {})
            }
        }

        val mark = unmerged("책장에 있음")
        assertTrue(mark.showsWholeText())
        assertTrue(
            mark.getUnclippedBoundsInRoot().top >=
                unmerged("헤르만 헤세").getUnclippedBoundsInRoot().bottom,
        )
    }

    @Test
    fun selectableRows_areRadioButtons() {
        rule.setContent {
            SizedContent(350.dp) {
                Column {
                    BookRow("데미안", "", null, BookRowState.Selectable(true) {})
                    StatusRow("완독", selected = true, onClick = {})
                }
            }
        }

        listOf("데미안", "완독").forEach { text ->
            rule.onNodeWithText(text).assertIsSelected().assert(hasRole(Role.RadioButton))
        }
    }

    @Test
    fun ratingInput_tapsDragsAndReturnsToZero() {
        var rating by mutableIntStateOf(0)
        rule.setContent {
            SizedContent(350.dp) {
                Box(Modifier.padding(horizontal = 50.dp)) { RatingInput(rating, { rating = it }) }
            }
        }
        val input = rule.onNodeWithContentDescription("별점")

        input.performTouchInput { click(centerLeft.copy(x = 210.dp.toPx())) }
        rule.runOnIdle { assertEquals(9, rating) }
        input.performTouchInput { click(centerLeft.copy(x = 230.dp.toPx())) }
        rule.runOnIdle { assertEquals(10, rating) }

        input.performTouchInput {
            down(center)
            moveBy(center.copy(x = -60.dp.toPx(), y = 0f))
            moveTo(centerLeft.copy(x = -20.dp.toPx()))
            up()
        }
        rule.runOnIdle { assertEquals(0, rating) }
        input.assertTouchHeightIsEqualTo(48.dp)
    }

    @Test
    fun ratingInput_isAdjustableByAccessibilityServices() {
        var rating by mutableIntStateOf(9)
        rule.setContent { SizedContent(350.dp) { RatingInput(rating, { rating = it }) } }
        val input = rule.onNodeWithContentDescription("별점")

        input.assertRangeInfoEquals(ProgressBarRangeInfo(4.5f, 0f..5f, steps = 9))
        input.performSemanticsAction(SemanticsActions.SetProgress) { it(3.2f) }

        rule.runOnIdle { assertEquals(6, rating) }
        input.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "5점 만점에 3.0점"),
        )
    }

    @Test
    fun ratingInput_arrowKeysMoveHalfPoint() {
        var rating by mutableIntStateOf(1)
        rule.setContent { SizedContent(350.dp) { RatingInput(rating, { rating = it }) } }
        val input = rule.onNodeWithContentDescription("별점")
        input.requestFocus()
        input.assertIsFocused()

        input.performKeyInput {
            pressKey(Key.DirectionRight)
            pressKey(Key.DirectionRight)
        }
        rule.runOnIdle { assertEquals(3, rating) }

        input.performKeyInput { repeat(5) { pressKey(Key.DirectionLeft) } }
        rule.runOnIdle { assertEquals(0, rating) }
        input.assertIsFocused()
    }

    @Test
    fun ratingInput_doesNotBlockVerticalScroll() {
        var rating by mutableIntStateOf(4)
        rule.setContent {
            SizedContent(350.dp) {
                Column(
                    Modifier
                        .height(200.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Box(Modifier.height(150.dp))
                    RatingInput(rating, { rating = it })
                    Box(Modifier.height(400.dp))
                }
            }
        }
        val input = rule.onNodeWithContentDescription("별점")
        val before = input.getUnclippedBoundsInRoot().top

        input.performTouchInput { swipeUp(startY = centerY, endY = centerY - 100.dp.toPx()) }

        assertTrue(input.getUnclippedBoundsInRoot().top < before - 40.dp)
        rule.runOnIdle { assertEquals(4, rating) }
    }

    @Test
    fun ratingInput_shrinksToFitNarrowWidth() {
        rule.setContent {
            SizedContent(200.dp) { RatingInput(9, {}, Modifier.testTag("rating")) }
        }

        assertNear(200.dp, tagBounds("rating").width)
    }

    @Test
    fun readingSummary_breaksPeriodOnlyAfterDash() {
        val screens = listOf(350.dp to 1f, 320.dp to 1f, 280.dp to 1f, 280.dp to 1.2f, 280.dp to 2f)
        var screen by mutableStateOf(screens.first())
        var period by mutableStateOf("")
        rule.setContent {
            SizedContent(screen.first, screen.second) {
                ReadingSummary("읽고 싶은", period, 128, {}, periodDays = 39)
            }
        }

        screens.forEach { newScreen ->
            rule.runOnIdle {
                screen = newScreen
                period = "2026.11.12–2026.12.20"
            }
            val lines = unmerged(period).visibleLines()
            assertTrue(
                "$newScreen $lines",
                lines == listOf("2026.11.12–", "2026.12.20") || lines == listOf(period),
            )
            assertTrue("$newScreen", unmerged("읽고 싶은").visibleLines().size == 1)

            rule.runOnIdle { period = "2026.11.20까지" }
            assertEquals("$newScreen", listOf(period), unmerged(period).visibleLines())
        }
    }

    @Test
    fun readingSummary_shortPeriod_splitsCellsInHalf() {
        rule.setContent {
            SizedContent(350.dp) { ReadingSummary("완독", "11.2–11.20", 3, {}, periodDays = 19) }
        }

        assertNear(16.dp, unmerged("11.2–11.20").getUnclippedBoundsInRoot().left)
        assertEquals(1, unmerged("11.2–11.20").visibleLines().size)
        // 안쪽 폭 318dp의 가운데에 세로선 1dp가 있고, 모은 문장은 그 12dp 뒤에서 시작한다.
        val quotesLeft = 16.dp + (318.dp - 1.dp) / 2 + 1.dp + 12.dp
        listOf("모은 문장", "3개").forEach { text ->
            assertNear(quotesLeft, unmerged(text).getUnclippedBoundsInRoot().left)
        }
    }

    @Test
    fun readingSummary_statusRowIsOneButton() {
        var fontScale by mutableStateOf(1f)
        var clicks = 0
        rule.setContent {
            SizedContent(350.dp, fontScale) {
                ReadingSummary("완독", "11.2–11.20", 3, { clicks++ }, periodDays = 19)
            }
        }
        val button = rule.onNode(hasRole(Role.Button))

        listOf(1f, 2f).forEachIndexed { index, newFontScale ->
            rule.runOnIdle { fontScale = newFontScale }
            button.assert(hasMergedText("독서 상태")).assert(hasMergedText("완독"))
            val label = button.fetchSemanticsNode().config[SemanticsActions.OnClick].label
            assertEquals("독서 상태 바꾸기", label)
            val bounds = button.getUnclippedBoundsInRoot()
            assertNear(350.dp, bounds.width)
            assertTrue("$bounds", bounds.height >= 48.dp)
            assertTrue(unmerged("완독").showsWholeText())

            // 알약이 아닌 라벨 쪽을 눌러도 된다.
            button.performTouchInput { click(topLeft.copy(x = 4f, y = centerY)) }
            rule.runOnIdle { assertEquals(index + 1, clicks) }
        }
    }

    @Test
    fun readingSummary_pressIsShownOnlyInsidePill() {
        rule.setContent {
            SizedContent(350.dp) { ReadingSummary("읽고 싶은", "없음", 0, {}) }
        }
        val button = rule.onNode(hasRole(Role.Button))
        fun pixels() = button.captureToImage().toPixelMap()
        val before = pixels()
        val pillColor = InklingColors().action.primary
        val middle = before.height / 2
        val pillLeft = (0 until before.width).first { before[it, middle] == pillColor }
        val pillRight = (0 until before.width).last { before[it, middle] == pillColor }
        // 글과 아이콘이 없는 알약 위쪽 줄에서 본다.
        val pillSpot = (pillLeft + pillRight) / 2 to middle - 14 * 2

        // 알약에서 먼 라벨 쪽을 눌러도 알약에 표시된다.
        button.performTouchInput { down(topLeft.copy(x = 4f, y = centerY)) }
        rule.waitUntil(5_000) {
            pixels()[pillSpot.first, pillSpot.second].luminance() > pillColor.luminance() + 0.01f
        }

        val pressed = pixels()
        (0 until before.width).filter { it !in pillLeft - 2..pillRight + 2 }.forEach { x ->
            (0 until before.height).forEach { y ->
                assertEquals("알약 밖 $x, $y", before[x, y], pressed[x, y])
            }
        }
    }

    @Test
    fun readingSummary_at390dpScreen_keepsLongestPeriodOnOneLine() {
        val period = "2026.11.12–2026.12.20"
        rule.setContent {
            SizedContent(350.dp) {
                ReadingSummary("완독", period, 3, {}, Modifier.testTag("summary"), periodDays = 39)
            }
        }

        assertEquals(listOf(period), unmerged(period).visibleLines())
        assertTrue(unmerged(period).showsWholeText())
        assertEquals(listOf("완독"), unmerged("완독").visibleLines())
        assertNear(128.dp, tagBounds("summary").height)
    }

    // 폭이 350dp면 긴 날짜도 한 줄이라, 두 줄이 되는 좁은 화면의 폭으로 본다.
    @Test
    fun readingSummary_twoLinePeriod_keepsLabelsLevelAndPadding() {
        var period by mutableStateOf("11.2–11.20")
        rule.setContent {
            SizedContent(300.dp) {
                ReadingSummary("완독", period, 3, {}, Modifier.testTag("summary"), periodDays = 19)
            }
        }
        val labels = listOf("읽은 기간 19일", "모은 문장")
        fun labelTops() = labels.map { unmerged(it).getUnclippedBoundsInRoot().top.value }
        fun bottomSpace() = tagBounds("summary").bottom -
            unmerged(period).getUnclippedBoundsInRoot().bottom
        val oneLineTop = labelTops().first()
        val oneLineBottomSpace = bottomSpace()
        assertNear(128.dp, tagBounds("summary").height)

        rule.runOnIdle { period = "2026.11.12–2026.12.20" }

        assertEquals(2, unmerged(period).visibleLines().size)
        assertNear(152.dp, tagBounds("summary").height)
        labelTops().forEach { assertEquals(oneLineTop, it, 1f) }
        assertNear(oneLineBottomSpace, bottomSpace())
        assertNear(
            unmerged("3개").getUnclippedBoundsInRoot().top,
            unmerged(period).getUnclippedBoundsInRoot().top,
        )
    }

    @Test
    fun longTitles_showUpToThreeLinesOnlyAtLargeFont() {
        val title = "참을 수 없는 존재의 가벼움과 무거움에 대한 아주 긴 이야기 ".repeat(3).trim()
        var fontScale by mutableStateOf(1f)
        rule.setContent {
            SizedContent(280.dp, fontScale) {
                Column {
                    Box(Modifier.width(80.dp).testTag("card")) {
                        BookCard(title, "", null, 0, "완독", 0, {})
                    }
                    Box(Modifier.testTag("field")) { BookSelectField(title, "", null, {}) }
                }
            }
        }
        fun titleLines(tag: String) = rule
            .onNode(hasText(title) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
            .textLayout().lineCount
        assertEquals(1 to 2, titleLines("card") to titleLines("field"))

        rule.runOnIdle { fontScale = 2f }

        assertEquals(3 to 3, titleLines("card") to titleLines("field"))
    }

    @Test
    fun darkBookBand_keepsDateOnOneLine() {
        val screens = listOf(350.dp to 1f, 320.dp to 1f, 280.dp to 1f, 280.dp to 1.29f, 280.dp to 2f)
        var screen by mutableStateOf(screens.first())
        val detail = "1098쪽 · 2026년 11월 12일에 밑줄"
        rule.setContent {
            SizedContent(screen.first, screen.second) {
                DarkBookBand("데미안", "헤르만 헤세", null, detail, {}, Modifier.testTag("band"))
            }
        }
        assertNear(88.dp, tagBounds("band").height)

        screens.forEach { newScreen ->
            rule.runOnIdle { screen = newScreen }
            val lines = unmerged(detail).visibleLines()
            assertTrue("$newScreen $lines", lines.any { "2026년 11월 12일" in it })
            assertTrue("$newScreen $lines", unmerged(detail).showsWholeText())
        }
    }

    @Test
    fun readingSummary_atLargeFont_stacksCells() {
        var fontScale by mutableStateOf(1f)
        rule.setContent {
            SizedContent(280.dp, fontScale) {
                ReadingSummary("완독", "11.2–11.20", 3, {}, periodDays = 19)
            }
        }
        assertNear(
            unmerged("읽은 기간 19일").getUnclippedBoundsInRoot().top,
            unmerged("모은 문장").getUnclippedBoundsInRoot().top,
        )
        assertTrue(
            unmerged("완독").getUnclippedBoundsInRoot().left >=
                unmerged("독서 상태").getUnclippedBoundsInRoot().right,
        )

        rule.runOnIdle { fontScale = 2f }

        assertTrue(
            unmerged("완독").getUnclippedBoundsInRoot().top >=
                unmerged("독서 상태").getUnclippedBoundsInRoot().bottom,
        )
        assertTrue(
            unmerged("모은 문장").getUnclippedBoundsInRoot().top >=
                unmerged("11.2–11.20").getUnclippedBoundsInRoot().bottom,
        )
        assertTrue(unmerged("읽은 기간 19일").showsWholeText())
    }

    @Test
    fun bookInfo_announcesExpansionAndHidesEmptyDetails() {
        var isExpanded by mutableStateOf(false)
        rule.setContent {
            SizedContent(280.dp, fontScale = 2f) {
                BookInfoSection(
                    isExpanded = isExpanded,
                    onExpandedChange = { isExpanded = it },
                    publisher = "",
                    publishYear = 2000,
                )
            }
        }
        val header = rule.onNodeWithText("책 정보")
        header.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "접힘"))

        header.performClick()

        header.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "펼쳐짐"))
        rule.onNodeWithText("출판사").assertDoesNotExist()
        assertTrue(unmerged("발행 연도").showsWholeText())
        assertTrue(unmerged("2000년").showsWholeText())
    }

    @Test
    fun bookBand_bookAndPageAreSeparateTargets() {
        var bookClicks = 0
        val pageState = TextFieldState()
        rule.setContent {
            SizedContent(350.dp) { BookBand(null, "", null, pageState, { bookClicks++ }) }
        }

        rule.onNodeWithText("책을 골라주세요").performClick()
        val page = rule.onNode(hasSetTextAction())
        page.performClick()
        page.performTextInput("92")
        rule.runOnIdle {
            assertEquals(1, bookClicks)
            assertEquals("92", pageState.text.toString())
        }

        page.performTextInput("9999")
        page.performTextReplacement("구십")
        rule.runOnIdle { assertEquals("92", pageState.text.toString()) }
        assertNear(72.dp, page.getUnclippedBoundsInRoot().width)
        assertNear(48.dp, page.getUnclippedBoundsInRoot().height)
    }

    @Test
    fun emptyBookBand_showsWholeGuideAtNarrowWidth() {
        var fontScale by mutableStateOf(1f)
        rule.setContent {
            SizedContent(280.dp, fontScale) { BookBand(null, "", null, TextFieldState(), {}) }
        }

        listOf(1f, 1.29f, 2f).forEach { scale ->
            rule.runOnIdle { fontScale = scale }
            listOf("책을 골라주세요", "고르면 저장할 수 있어요").forEach { text ->
                assertTrue("$text, 글꼴 $scale", unmerged(text).showsWholeText())
            }
        }
    }

    @Test
    fun bookBand_atLargeFont_putsPageBelowBook() {
        rule.setContent {
            SizedContent(280.dp, fontScale = 2f) {
                BookBand("데미안", "헤르만 헤세", null, TextFieldState("12345"), {})
            }
        }

        val page = rule.onNode(hasSetTextAction())
        assertTrue(
            page.getUnclippedBoundsInRoot().top >=
                unmerged("헤르만 헤세").getUnclippedBoundsInRoot().bottom,
        )
        assertTrue(page.showsWholeText())
    }

    @Test
    fun colorPalette_fitsNarrowWidthAndReducesColumnsAtLargeFont() {
        var fontScale by mutableStateOf(1f)
        rule.setContent {
            SizedContent(280.dp, fontScale) { ColorPalette(null, {}, {}) }
        }
        assertTrue(rule.onNodeWithText("종이").getUnclippedBoundsInRoot().right <= 281.dp)
        assertNear(topOf("네이비"), topOf("종이"))
        assertTrue(topOf("아이보리") > topOf("종이"))

        rule.runOnIdle { fontScale = 2f }

        assertTrue(topOf("종이") > topOf("네이비"))
        assertTrue(rule.onNodeWithText("직접").getUnclippedBoundsInRoot().right <= 281.dp)
    }

    @Test
    fun colorPalette_selectsPaletteOrCustomColor() {
        val navy = InklingColors().card.navy.background
        var selected by mutableStateOf(navy)
        var customClicks = 0
        rule.setContent {
            SizedContent(350.dp) {
                ColorPalette(selected, { selected = it }, { customClicks++ })
            }
        }
        rule.onNodeWithText("네이비").assertIsSelected().assert(hasRole(Role.RadioButton))

        rule.onNodeWithText("빨강").performClick()
        rule.onNodeWithText("빨강").assertIsSelected()
        rule.onNodeWithText("직접").performClick()
        rule.runOnIdle {
            assertEquals(1, customClicks)
            selected = InklingColors().text.secondary
        }

        rule.onNodeWithText("직접").assertIsSelected()
    }

    @Test
    fun visibleNumbers_useSameDigitsInEveryLanguage() {
        rule.setContent {
            ArabicDigitsContent {
                SizedContent(350.dp) {
                    Column {
                        BookCard("데미안", "", null, 9, "완독", 12, {})
                        ReadingSummary("완독", "11.2–11.20", 3, {}, periodDays = 19)
                        BookInfoSection(true, {}, publishYear = 2000, pageCount = 240)
                    }
                }
            }
        }

        listOf("문장 12", "읽은 기간 19일", "3개", "2000년", "240쪽").forEach { text ->
            unmerged(text).assertExists()
        }
    }

    private fun unmerged(text: String) = rule.onNodeWithText(text, useUnmergedTree = true)

    private fun topOf(text: String): Dp = rule.onNodeWithText(text).getUnclippedBoundsInRoot().top

    private fun tagBounds(tag: String): DpRect =
        rule.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    private fun hasMergedText(expected: String) = SemanticsMatcher("읽는 글에 '$expected'가 있음") { node ->
        node.config[SemanticsProperties.Text].any { it.text == expected }
    }

    private fun assertNear(expected: Dp, actual: Dp) =
        assertEquals(expected.value, actual.value, 1f)
}
