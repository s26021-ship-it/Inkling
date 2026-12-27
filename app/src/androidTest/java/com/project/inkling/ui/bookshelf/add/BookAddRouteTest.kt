package com.project.inkling.ui.bookshelf.add

import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.draft.createInMemoryDraftDatabase
import com.project.inkling.data.draft.inMemoryDraftStore
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.data.repository.InMemoryBookRepository
import com.project.inkling.data.repository.InMemoryRecordStore
import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.InitialRecordsProvider
import com.project.inkling.domain.BookSearchOutcome
import com.project.inkling.domain.BookSearchResult
import com.project.inkling.domain.CurrentTime
import com.project.inkling.ui.theme.InklingTheme
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Route가 일회성 이동을 한 번만 부르고, 뒤로 가기를 쓰던 내용에 따라 처리하는지 확인한다. */
class BookAddRouteTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val draftDatabase = createInMemoryDraftDatabase()
    private val currentTime = object : CurrentTime {
        override fun now(): Instant = Instant.parse("2026-12-23T03:00:00Z")

        override fun zone(): ZoneId = ZoneId.of("Asia/Seoul")
    }
    private val books: BookRepository = InMemoryBookRepository(
        InMemoryRecordStore(
            initialRecordsProvider = object : InitialRecordsProvider {
                override fun createInitialRecords() = InitialRecords()
            },
            applicationScope = repositoryScope,
        ),
        currentTime,
    )
    private val search = object : BookSearchRepository {
        override suspend fun search(query: String) =
            BookSearchOutcome.Found(listOf(BookSearchResult("데미안", "헤르만 헤세")))
    }

    private val addedIds = mutableListOf<String>()
    private val selectedIds = mutableListOf<String>()
    private var backCount = 0
    private var fallThroughBackCount = 0

    @After
    fun tearDown() {
        repositoryScope.cancel()
        draftDatabase.close()
    }

    private fun setRegister(): BookRegisterViewModel {
        lateinit var viewModel: BookRegisterViewModel
        rule.runOnUiThread {
            viewModel = BookRegisterViewModel(
                initialTitle = "",
                savedStateHandle = SavedStateHandle(),
                bookRepository = books,
                bookSearchRepository = search,
                draftStore = inMemoryDraftStore(draftDatabase, currentTime),
            )
            // Route가 가로채지 않은 뒤로 가기가 여기로 온다.
            rule.activity.onBackPressedDispatcher.addCallback(
                object : OnBackPressedCallback(true) {
                    override fun handleOnBackPressed() {
                        fallThroughBackCount++
                    }
                },
            )
        }
        rule.setContent {
            InklingTheme {
                BookRegisterRoute(
                    initialTitle = "",
                    onBack = { backCount++ },
                    onOpenBook = {},
                    onBookAdded = { addedIds += it },
                    viewModel = viewModel,
                )
            }
        }
        return viewModel
    }

    private fun write(viewModel: BookRegisterViewModel) {
        rule.runOnUiThread {
            viewModel.uiState.value.fields.title.setTextAndPlaceCursorAtEnd("달빛 서재")
            viewModel.uiState.value.fields.author.setTextAndPlaceCursorAtEnd("홍길동")
        }
        rule.waitForIdle()
    }

    private fun pressSystemBack() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    @Test
    fun systemBack_fallsThroughWhenClean_andAsksWhenDirty() {
        val viewModel = setRegister()

        pressSystemBack()
        assertEquals(1, fallThroughBackCount)

        write(viewModel)
        pressSystemBack()
        rule.onNodeWithText("계속 쓰기").assertExists()
        assertEquals(1, fallThroughBackCount)
        assertEquals(0, backCount)

        rule.onNodeWithText("나가기").performClick()
        rule.waitForIdle()
        assertEquals(1, backCount)
    }

    @Test
    fun addedBook_isReportedOnce() {
        val viewModel = setRegister()
        write(viewModel)

        rule.onNodeWithText("책장에 추가하기").performClick()
        rule.waitUntil { addedIds.isNotEmpty() }
        rule.onNodeWithText("책장에 추가하기").performClick()
        rule.waitForIdle()

        assertEquals(1, addedIds.size)
    }

    @Test
    fun selectedBook_isReportedOnce() {
        lateinit var viewModel: BookAddViewModel
        rule.runOnUiThread {
            viewModel = BookAddViewModel(true, SavedStateHandle(), books, search)
        }
        rule.setContent {
            InklingTheme {
                BookAddRoute(
                    isSelecting = true,
                    onBack = {},
                    onOpenBook = {},
                    onBookSelected = { selectedIds += it },
                    onRegisterClick = {},
                    viewModel = viewModel,
                )
            }
        }
        rule.runOnUiThread {
            viewModel.uiState.value.query.setTextAndPlaceCursorAtEnd("데미안")
            viewModel.submitSearch()
        }
        rule.waitUntil {
            rule.onAllNodesWithContentDescription("데미안 선택")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        rule.onNodeWithContentDescription("데미안 선택").performClick()
        rule.waitUntil { selectedIds.isNotEmpty() }
        rule.waitForIdle()

        assertEquals(1, selectedIds.size)
    }
}
