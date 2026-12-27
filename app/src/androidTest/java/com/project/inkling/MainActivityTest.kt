package com.project.inkling

import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.data.draft.DraftKey
import com.project.inkling.data.draft.DraftStore
import com.project.inkling.data.draft.quoteDraft
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.domain.NewQuote
import com.project.inkling.ui.quote.save.KoinRecordsRule
import com.project.inkling.ui.quote.save.PRINCE_ID
import com.project.inkling.ui.quote.save.SampleBooks
import com.project.inkling.widget.EXTRA_QUOTE_ID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/** 다른 앱도 켤 수 있는 실제 화면이 extra를 어떻게 받는지 본다. 기록, 설정, DB는 메모리에만 둔다. */
class MainActivityTest {
    private val rule = createEmptyComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(KoinRecordsRule { SampleBooks }).around(rule)

    @Before
    fun skipStartScreen() {
        KoinPlatform.getKoin().loadModules(
            listOf(module { single<SettingsRepository> { get<InMemorySettingsRepository>() } }),
        )
        runBlocking { KoinPlatform.getKoin().get<SettingsRepository>().markStartScreenSeen() }
    }

    @Test
    fun stateExtrasFromOtherApp_doNotSkipDraftQuestionOrOverwriteDraft() {
        val draftStore = KoinPlatform.getKoin().get<DraftStore>()
        val draft = quoteDraft("고친 문장", bookId = PRINCE_ID)
        draftStore.open(DraftKey.QuoteSave).run {
            save(draft)
            release()
        }
        val intent = mainIntent()
            .putExtra("answered", true)
            .putExtra("draftDecided", true)

        ActivityScenario.launch<MainActivity>(intent).use {
            waitForText("저장하지 않은 문장이 있어요")
            assertEquals(draft, runBlocking { draftStore.read(DraftKey.QuoteSave) })

            // 이어서 연 화면도 쓰던 내용을 처음 인식한 문장으로 덮지 않는다.
            rule.onNodeWithText("이어서 쓰기").performClick()
            waitForText("고친 문장")
        }
    }

    @Test
    fun widgetQuote_opensOnce_evenAfterRecreation() {
        val quote = NewQuote(id = "widget-quote", text = "위젯에서 누른 문장")
        runBlocking {
            KoinPlatform.getKoin().get<QuoteRepository>().addQuotes(PRINCE_ID, listOf(quote))
        }
        val intent = mainIntent().putExtra(EXTRA_QUOTE_ID, quote.id)

        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            waitForText(QUOTE_DETAIL_BUTTON)
            scenario.recreate()
            waitForText(QUOTE_DETAIL_BUTTON)

            // 한 번만 열었으므로 한 번 뒤로 가면 문장 상세가 남지 않는다.
            Espresso.pressBack()
            rule.waitUntil(TIMEOUT_MILLIS) { !isShown(QUOTE_DETAIL_BUTTON) }
        }
    }

    private fun mainIntent() = Intent(
        InstrumentationRegistry.getInstrumentation().targetContext,
        MainActivity::class.java,
    )

    private fun waitForText(text: String) = rule.waitUntil(TIMEOUT_MILLIS) { isShown(text) }

    private fun isShown(text: String) =
        rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val QUOTE_DETAIL_BUTTON = "문장 공유하기"
    }
}
