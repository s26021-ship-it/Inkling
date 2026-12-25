package com.project.inkling.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 좁은 폭과 글꼴 200%에서 줄이 띄어쓰기 자리에서만 바뀌는지 본다. */
class ComponentLineBreakTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun barTitles_breakAtSpaces() {
        setNarrowContent {
            InklingTopBar(
                title = "모은 문장 저장",
                navigationIcon = {},
                trailing = { InklingTopBarText("다시 찍기") },
            )
            InklingLargeTopBar("모은 문장들 전체 보기")
            InklingDarkTopBar("손으로 밑줄 긋는 화면", navigationIcon = {})
        }

        assertBreaksAtSpaces("모은 문장 저장")
        assertBreaksAtSpaces("모은 문장들 전체 보기")
        assertBreaksAtSpaces("손으로 밑줄 긋는 화면")
    }

    @Test
    fun guideTexts_breakAtSpaces() {
        setNarrowContent {
            InklingSectionHeader("최근에 모은 문장", actionText = "전체", onActionClick = {})
            InklingEmptyState(
                icon = InklingIcons.Books,
                title = "아직 담은 책이 없어요",
                description = "읽었거나 읽고 있는 책을 담아보세요.",
                action = InklingButtonAction("여기에서 첫 책 추가하기", onClick = {}),
            )
        }

        assertBreaksAtSpaces("최근에 모은 문장")
        assertBreaksAtSpaces("아직 담은 책이 없어요")
        assertBreaksAtSpaces("읽었거나 읽고 있는 책을 담아보세요.")
        assertBreaksAtSpaces("여기에서 첫 책 추가하기")
    }

    @Test
    fun readOnlyQuotes_breakAtSpaces() {
        val quote = "그는 오래도록 창밖을 바라보았다."
        rule.setContent {
            InklingTheme {
                Column(Modifier.requiredWidth(300.dp)) {
                    RecentQuoteRow("$quote 최근", "데미안", "헤르만 헤세", null, "", onClick = {})
                    QuoteRow("$quote 이 문장을 모았다.", thought = "$quote 그 모습이 오래 남았다.")
                    UnderlinedQuoteStyle.entries.forEach { style ->
                        UnderlinedQuote("$quote ${style.name}", style)
                    }
                }
            }
        }

        assertBreaksAtSpaces("$quote 최근")
        assertBreaksAtSpaces("$quote 이 문장을 모았다.")
        assertBreaksAtSpaces("$quote 그 모습이 오래 남았다.")
        UnderlinedQuoteStyle.entries.forEach { assertBreaksAtSpaces("$quote ${it.name}") }
    }

    @Test
    fun labels_breakAtSpaces() {
        setNarrowContent {
            InklingToggleMenuRow(
                icon = InklingIcons.Bell,
                label = "오늘의 문장 알림",
                checked = true,
                onCheckedChange = {},
            )
            InklingSegmentedControl(
                options = listOf(
                    InklingOption("사진으로 인식", InklingIcons.Camera),
                    InklingOption("직접 입력", InklingIcons.Pen),
                ),
                selectedIndex = 0,
                onOptionSelected = {},
            )
            InklingTextField(
                state = TextFieldState(),
                label = "제목",
                placeholder = "제목",
                errorMessage = "제목이 비어 있으면 책을 저장할 수 없어요",
            )
        }

        assertBreaksAtSpaces("오늘의 문장 알림")
        assertBreaksAtSpaces("사진으로 인식")
        assertBreaksAtSpaces("제목이 비어 있으면 책을 저장할 수 없어요")
    }

    @Test
    fun wordLongerThanWidth_wrapsWithoutLosingLetters() {
        val longWord = "띄어쓰기없이아주길게이어지는제목이에요"
        setNarrowContent { InklingSectionHeader(longWord) }

        val layout = layoutOf(longWord)
        assertTrue(layout.lineCount > 1)
        assertEquals(longWord.length, layout.getLineEnd(layout.lineCount - 1))
        (0 until layout.lineCount).forEach {
            assertTrue(layout.getLineRight(it) <= layout.size.width + 1)
        }
    }

    private fun setNarrowContent(content: @Composable () -> Unit) = rule.setContent {
        DeviceConfigurationOverride(
            DeviceConfigurationOverride.ForcedSize(DpSize(280.dp, 1_600.dp)) then
                DeviceConfigurationOverride.FontScale(2f),
        ) {
            InklingTheme { Column { content() } }
        }
    }

    private fun assertBreaksAtSpaces(text: String) {
        val layout = layoutOf(text)
        assertTrue("'$text'의 줄이 바뀌지 않아 확인할 수 없다", layout.lineCount > 1)
        val lines = (0 until layout.lineCount).map {
            text.substring(layout.getLineStart(it), layout.getLineEnd(it))
        }
        val brokenLines = lines.dropLast(1).filterNot { it.last().isWhitespace() }
        assertEquals("단어 중간에서 줄이 바뀐다: $lines", emptyList<String>(), brokenLines)
    }

    private fun layoutOf(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
                check(getLayout(results))
            }
        return results.single()
    }
}
