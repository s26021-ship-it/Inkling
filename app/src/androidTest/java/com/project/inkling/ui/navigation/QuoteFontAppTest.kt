package com.project.inkling.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.font.FontFamily
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.di.MemoryRecordsRule
import com.project.inkling.domain.QuoteFont
import com.project.inkling.ui.component.textLayout
import com.project.inkling.ui.format.toInklingQuoteTypeface
import com.project.inkling.ui.settings.passDoubleTapTime
import com.project.inkling.ui.theme.InklingTheme
import com.project.inkling.ui.theme.NotoSerifKrFontFamily
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/** 저장한 문장 글꼴이 앱 화면까지 이어지는지 본다. debug 견본 데이터를 쓰고 설정은 메모리에만 둔다. */
class QuoteFontAppTest {
    private val memorySettings = module {
        single<SettingsRepository> { get<InMemorySettingsRepository>() }
    }

    private val rule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MemoryRecordsRule(memorySettings)).around(rule)

    @Test
    fun changingFont_changesOnlyQuoteAndKeepsScreenAndInput() {
        val settings = KoinPlatform.getKoin().get<SettingsRepository>()
        runBlocking { settings.markStartScreenSeen() }
        var widgetQuoteId by mutableStateOf<String?>(QUOTE_ID)
        rule.setContent {
            InklingTheme {
                InklingApp(widgetQuoteId, onWidgetQuoteHandled = { widgetQuoteId = null })
            }
        }
        startEditingQuote()
        quoteField(QUOTE_PART).performTextInput(TYPED_TEXT)
        assertEquals(NotoSerifKrFontFamily, quoteField(TYPED_TEXT).fontFamily())

        // 마지막에는 기본 글꼴로 되돌린다.
        (QuoteFont.entries.drop(1) + QuoteFont.DEFAULT).forEach { quoteFont ->
            runBlocking { settings.setQuoteFont(quoteFont) }
            rule.waitForIdle()

            // 고치던 글로 칸을 찾으므로 화면이나 입력이 사라지면 여기서 실패한다.
            quoteField(TYPED_TEXT).assertIsFocused()
            assertEquals(
                quoteFont.toInklingQuoteTypeface().fontFamily,
                quoteField(TYPED_TEXT).fontFamily(),
            )
            assertEquals(
                NotoSerifKrFontFamily,
                rule.onNodeWithText(EDIT_TITLE, useUnmergedTree = true).fontFamily(),
            )
        }
    }

    @Test
    fun choosingFontInSettings_keepsSettingsOpenAndChangesHomeQuotes() {
        val settings = KoinPlatform.getKoin().get<SettingsRepository>()
        runBlocking { settings.markStartScreenSeen() }
        rule.setContent {
            InklingTheme { InklingApp(widgetQuoteId = null, onWidgetQuoteHandled = {}) }
        }
        waitForText(HOME_TEXT)
        val newFont = QuoteFont.GOWUN_BATANG.toInklingQuoteTypeface().fontFamily
        assertFalse(newFont in shownFontFamilies())

        rule.onNodeWithContentDescription(SETTINGS_TITLE).performClick()
        waitForText("문장 글꼴")
        rule.onNodeWithText("문장 글꼴").performScrollTo().performClick()
        rule.passDoubleTapTime()
        rule.onNode(hasText("고운바탕") and isSelectable()).performScrollTo().performClick()
        rule.waitUntil(TIMEOUT_MILLIS) {
            rule.onAllNodes(isSelectable()).fetchSemanticsNodes().isEmpty()
        }

        rule.onNodeWithText(SETTINGS_TITLE).assertIsDisplayed()
        rule.onNodeWithText("고운바탕").assertIsDisplayed()
        rule.onNodeWithContentDescription("뒤로").performClick()
        waitForText(HOME_TEXT)
        assertTrue(newFont in shownFontFamilies())

        runBlocking { settings.setQuoteFont(QuoteFont.DEFAULT) }
        rule.waitForIdle()
        assertFalse(newFont in shownFontFamilies())
    }

    private fun shownFontFamilies(): Set<FontFamily?> {
        val texts = rule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true,
        )
        return List(texts.fetchSemanticsNodes().size) { texts[it].fontFamily() }.toSet()
    }

    // 문장 상세 → 더보기 → 문장 고치기 → 문장을 눌러 고치기
    private fun startEditingQuote() {
        waitForText("문장 공유하기")
        rule.onNodeWithContentDescription("문장 더보기").performClick()
        waitForText(EDIT_TITLE)
        rule.onNodeWithText(EDIT_TITLE).performClick()
        waitForText("저장하기")
        rule.onNodeWithText(QUOTE_PART, substring = true).performClick()
        rule.waitUntil(TIMEOUT_MILLIS) {
            rule.onAllNodes(hasSetTextAction() and hasText(QUOTE_PART, substring = true))
                .fetchSemanticsNodes().size == 1
        }
    }

    private fun quoteField(text: String) =
        rule.onNode(hasSetTextAction() and hasText(text, substring = true))

    private fun SemanticsNodeInteraction.fontFamily(): FontFamily? =
        textLayout().layoutInput.style.fontFamily

    private fun waitForText(text: String) = rule.waitUntil(TIMEOUT_MILLIS) {
        rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val QUOTE_ID = "sample-quote-demian-2"
        const val QUOTE_PART = "나오려고 투쟁한다"
        const val TYPED_TEXT = "쓰던 글"
        const val EDIT_TITLE = "문장 고치기"
        const val HOME_TEXT = "최근에 모은 문장"
        const val SETTINGS_TITLE = "내 정보"
    }
}
