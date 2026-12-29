package com.project.inkling.ui.quote

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.project.inkling.data.DeviceCurrentTime
import com.project.inkling.data.repository.InMemoryBookRepository
import com.project.inkling.data.repository.InMemoryQuoteRepository
import com.project.inkling.data.repository.InMemoryRecordStore
import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.InitialRecordsProvider
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.data.repository.UpdateResult
import com.project.inkling.domain.Book
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.Quote
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.quote.detail.QuoteDetailRoute
import com.project.inkling.ui.quote.detail.QuoteDetailViewModel
import com.project.inkling.ui.quote.edit.QuoteEditRoute
import com.project.inkling.ui.quote.edit.QuoteEditViewModel
import com.project.inkling.ui.theme.InklingTheme
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 메모리 저장소로 만든 ViewModel을 Route에 넘겨 저장과 이동의 순서를 확인한다. */
class QuoteRouteTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val time = DeviceCurrentTime()
    private val store = InMemoryRecordStore(
        initialRecordsProvider = object : InitialRecordsProvider {
            override fun createInitialRecords() = InitialRecords(
                books = listOf(sampleBook),
                quotes = listOf(sampleQuote("plain", null), sampleQuote("thought", "남긴 생각")),
            )
        },
        applicationScope = applicationScope,
    )
    private val quotes = InMemoryQuoteRepository(store, time)
    private val books = InMemoryBookRepository(store, time)
    private val lifecycleOwner = TestLifecycleOwner()

    // 이동 콜백이 불린 순간에 저장돼 있던 생각을 함께 남긴다.
    private val events = mutableListOf<String>()

    private fun thoughtOf(quoteId: String): String? =
        runBlocking { quotes.observeQuote(quoteId).first()?.quote?.thought }

    private fun setRoute(content: @Composable () -> Unit) {
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                InklingTheme(content)
            }
        }
    }

    private fun setDetail(quoteId: String, quotes: QuoteRepository = this.quotes) {
        val viewModel = rule.runOnUiThread {
            QuoteDetailViewModel(quoteId, quotes, time, applicationScope)
        }
        fun record(name: String) {
            events += "$name ${thoughtOf(quoteId)}"
        }
        setRoute {
            QuoteDetailRoute(
                quoteId = quoteId,
                onBack = { record("back") },
                onEditQuote = { record("edit") },
                onShareQuote = { record("share") },
                onBookClick = { record("book") },
                onQuoteClick = { record("quote") },
                onDeleted = { record("deleted") },
                viewModel = viewModel,
            )
        }
    }

    private fun writeThought(text: String) {
        rule.onNode(hasSetTextAction()).performScrollTo().performTextInput(text)
        rule.waitForIdle()
    }

    private fun hasBackCallback(): Boolean =
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.hasEnabledCallbacks() }

    @Test
    fun topBarBack_savesBeforeLeaving() {
        setDetail("plain")
        writeThought("새 생각")

        rule.onNodeWithContentDescription("뒤로").performClick()

        rule.runOnIdle { assertEquals(listOf("back 새 생각"), events) }
    }

    @Test
    fun systemBack_isTakenOnlyWithADraftAndSavesBeforeLeaving() {
        setDetail("plain")
        rule.waitForIdle()
        assertFalse(hasBackCallback())
        writeThought("새 생각")
        assertTrue(hasBackCallback())

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        rule.runOnIdle { assertEquals(listOf("back 새 생각"), events) }
    }

    @Test
    fun editFromTheHeader_opensTheEditor() {
        setDetail("thought")

        rule.onNodeWithText("고치기").performClick()

        rule.waitUntil { events.isNotEmpty() }
        rule.runOnIdle { assertEquals(listOf("edit 남긴 생각"), events) }
    }

    @Test
    fun editFromTheSheet_savesTheDraftFirst() {
        setDetail("plain")
        writeThought("새 생각")

        rule.onNodeWithContentDescription("문장 더보기").performClick()
        rule.onNodeWithText("문장 고치기").performClick()

        rule.waitUntil(timeoutMillis = 5_000) { events.isNotEmpty() }
        rule.runOnIdle { assertEquals(listOf("edit 새 생각"), events) }
    }

    @Test
    fun edit_waitsUntilTheDraftIsStored() {
        val gate = CompletableDeferred<Unit>()
        val slowQuotes = object : QuoteRepository by quotes {
            override suspend fun updateThought(quoteId: String, thought: String?): UpdateResult {
                gate.await()
                return quotes.updateThought(quoteId, thought)
            }
        }
        setDetail("plain", slowQuotes)
        writeThought("새 생각")

        rule.onNodeWithContentDescription("문장 더보기").performClick()
        rule.onNodeWithText("문장 고치기").performClick()
        rule.runOnIdle { assertEquals(emptyList<String>(), events) }

        gate.complete(Unit)
        rule.waitUntil { events.isNotEmpty() }
        rule.runOnIdle { assertEquals(listOf("edit 새 생각"), events) }
    }

    @Test
    fun share_savesBeforeLeaving() {
        setDetail("plain")
        writeThought("새 생각")

        rule.onNodeWithText("문장 공유하기").performClick()

        rule.runOnIdle { assertEquals(listOf("share 새 생각"), events) }
    }

    @Test
    fun onStop_savesAndKeepsTheInput() {
        setDetail("plain")
        writeThought("새 생각")

        rule.runOnUiThread { lifecycleOwner.moveTo(Lifecycle.State.CREATED) }
        rule.waitForIdle()

        assertEquals("새 생각", thoughtOf("plain"))
        rule.onNode(hasSetTextAction()).assertExists()
    }

    @Test
    fun editRoute_savesBeforeReportingSaved() {
        val viewModel = rule.runOnUiThread {
            QuoteEditViewModel("thought", SavedStateHandle(), quotes, books)
        }
        setRoute {
            QuoteEditRoute(
                quoteId = "thought",
                onBack = { events += "back" },
                onSaved = { events += "saved ${thoughtOf("thought")}" },
                onChooseBook = {},
                viewModel = viewModel,
            )
        }
        rule.onNode(hasSetTextAction() and hasText("남긴 생각"))
            .performTextReplacement("고친 생각")

        rule.onNodeWithText("저장하기").performClick()

        rule.runOnIdle { assertEquals(listOf("saved 고친 생각"), events) }
    }

    @Test
    fun deleteFromTheSheet_savesTheDraftBeforeAskingToDelete() {
        setDetail("plain")
        writeThought("새 생각")

        rule.onNodeWithContentDescription("문장 더보기").performClick()
        rule.onNodeWithText("삭제하기").performClick()

        rule.runOnIdle { assertEquals(listOf("deleted 새 생각"), events) }
    }
}

private class TestLifecycleOwner : LifecycleOwner {
    private val registry = LifecycleRegistry.createUnsafe(this).apply {
        currentState = Lifecycle.State.RESUMED
    }

    override val lifecycle: Lifecycle
        get() = registry

    fun moveTo(state: Lifecycle.State) {
        registry.currentState = state
    }
}

private val createdAt = Instant.parse("2026-12-01T00:00:00Z")

private val sampleBook = Book(
    id = "book",
    title = "책",
    author = "저자",
    source = BookSource.LIBRARY,
    status = ReadingStatus.READING,
    createdAt = createdAt,
    updatedAt = createdAt,
)

private fun sampleQuote(id: String, thought: String?) = Quote(
    id = id,
    bookId = "book",
    text = "문장 $id",
    thought = thought,
    createdAt = createdAt,
    updatedAt = createdAt,
)
