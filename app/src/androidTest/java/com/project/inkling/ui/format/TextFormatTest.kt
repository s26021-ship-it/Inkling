package com.project.inkling.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.component.ArabicDigitsContent
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TextFormatTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun statusLabels_matchFigma() = assertTexts(
        "읽고 싶은" to { stringResource(ReadingStatus.WANT.labelRes) },
        "읽는 중" to { stringResource(ReadingStatus.READING.labelRes) },
        "완독" to { stringResource(ReadingStatus.FINISHED.labelRes) },
        "중단" to { stringResource(ReadingStatus.STOPPED.labelRes) },
    )

    @Test
    fun publication_joinsOnlyKnownParts() = assertTexts(
        "민음사, 2000" to { publicationText("민음사", 2000) },
        "민음사" to { publicationText("민음사", null) },
        "2000" to { publicationText(" ", 2000) },
        null to { publicationText(null, null) },
        null to { publicationText("", null) },
    )

    @Test
    fun source_omitsMissingAuthorAndPage() = assertTexts(
        "98쪽" to { pageText(98) },
        "헤르만 헤세, 『데미안』" to { quoteSourceText("데미안", "헤르만 헤세") },
        "『데미안』" to { quoteSourceText("데미안", "") },
        "헤르만 헤세, 『데미안』 98쪽" to { shareSourceText("데미안", "헤르만 헤세", 98) },
        "헤르만 헤세, 『데미안』" to { shareSourceText("데미안", "헤르만 헤세", null) },
        "『데미안』 98쪽" to { shareSourceText("데미안", "", 98) },
    )

    @Test
    fun readingPeriod_coversEveryCombination() {
        val start = LocalDate.of(2026, 11, 2)
        val end = LocalDate.of(2026, 11, 20)
        assertTexts(
            "2026.11.2–2026.11.20" to { readingPeriodText(start, end) },
            "2026.11.2부터" to { readingPeriodText(start, null) },
            "2026.11.20까지" to { readingPeriodText(null, end) },
            "없음" to { readingPeriodText(null, null) },
            "2025.12.20–2026.1.5" to {
                readingPeriodText(LocalDate.of(2025, 12, 20), LocalDate.of(2026, 1, 5))
            },
        )
    }

    @Test
    fun numbers_useSameDigitsInEveryLanguage() {
        var texts = emptyList<String?>()
        rule.setContent {
            ArabicDigitsContent {
                texts = listOf(pageText(98), publicationText("민음사", 2000))
            }
        }

        rule.runOnIdle { assertEquals(listOf("98쪽", "민음사, 2000"), texts) }
    }

    private fun assertTexts(vararg cases: Pair<String?, @Composable () -> String?>) {
        val actual = mutableListOf<String?>()
        rule.setContent {
            val texts = cases.map { (_, text) -> text() }
            actual.clear()
            actual.addAll(texts)
        }
        rule.runOnIdle { assertEquals(cases.map { it.first }, actual) }
    }
}
